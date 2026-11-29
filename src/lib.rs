//! pbvault 核心：分块双 AEAD 文件加密。
//! 格式见文件头；密码经 Argon2id 派生主密钥，HKDF 分离出各用途子钥。

use std::fs::File;
use std::io::{BufReader, BufWriter, Read, Write};
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::Mutex;

use aes_gcm::aead::generic_array::GenericArray;
use aes_gcm::aead::{Aead, AeadInPlace, KeyInit, Payload};
use aes_gcm::{Aes256Gcm, Nonce as AesNonce};
use argon2::{Algorithm, Argon2, Params, Version};
use chacha20poly1305::XChaCha20Poly1305;
use chacha20poly1305::XNonce;
use hkdf::Hkdf;
use hmac::{Hmac, Mac};
use sha2::Sha512;
use subtle::ConstantTimeEq;
use zeroize::Zeroize;

type HmacSha512 = Hmac<Sha512>;

const MAGIC: &[u8; 4] = b"PBE1";
const VERSION: u8 = 2;
const CHUNK: usize = 1 << 20; // 1 MiB
const HEADER_PREFIX: usize = 96;
const HEADER_LEN: usize = 128;
const TAG_OVERHEAD: usize = 32; // 两层各 16 字节 tag
const SALT_LEN: usize = 32;
const NONCE_PREFIX: usize = 24;

static PROGRESS: AtomicU64 = AtomicU64::new(0);
static LAST_ERROR: Mutex<String> = Mutex::new(String::new());

fn fail(msg: &str, code: i32) -> i32 {
    *LAST_ERROR.lock().unwrap() = msg.to_string();
    code
}

fn random_bytes(buf: &mut [u8]) -> Result<(), i32> {
    getrandom::getrandom(buf).map_err(|_| 1)
}

struct Keys {
    chacha: [u8; 32],
    aes: [u8; 32],
    commit: [u8; 32],
    filemac: [u8; 32],
    nonce_prefix: [u8; NONCE_PREFIX],
}

impl Drop for Keys {
    fn drop(&mut self) {
        self.chacha.zeroize();
        self.aes.zeroize();
        self.commit.zeroize();
        self.filemac.zeroize();
    }
}

fn derive(password: &[u8], salt: &[u8], m_kib: u32, t: u32, p: u32) -> Result<Keys, i32> {
    let params = Params::new(m_kib, t, p, Some(32)).map_err(|_| 2)?;
    let argon = Argon2::new(Algorithm::Argon2id, Version::V0x13, params);
    let mut master = [0u8; 32];
    argon
        .hash_password_into(password, salt, &mut master)
        .map_err(|_| 2)?;

    let hk = Hkdf::<Sha512>::new(None, &master);
    let mut k = Keys {
        chacha: [0; 32],
        aes: [0; 32],
        commit: [0; 32],
        filemac: [0; 32],
        nonce_prefix: [0; NONCE_PREFIX],
    };
    hk.expand(b"pbvault/v1/chacha", &mut k.chacha).map_err(|_| 2)?;
    hk.expand(b"pbvault/v1/aes", &mut k.aes).map_err(|_| 2)?;
    hk.expand(b"pbvault/v1/commit", &mut k.commit).map_err(|_| 2)?;
    hk.expand(b"pbvault/v1/filemac", &mut k.filemac).map_err(|_| 2)?;
    hk.expand(b"pbvault/v1/nonce", &mut k.nonce_prefix).map_err(|_| 2)?;
    master.zeroize();
    Ok(k)
}

fn put_u32(b: &mut [u8], off: usize, v: u32) {
    b[off..off + 4].copy_from_slice(&v.to_be_bytes());
}
fn put_u64(b: &mut [u8], off: usize, v: u64) {
    b[off..off + 8].copy_from_slice(&v.to_be_bytes());
}
fn get_u32(b: &[u8], off: usize) -> u32 {
    u32::from_be_bytes(b[off..off + 4].try_into().unwrap())
}
fn get_u64(b: &[u8], off: usize) -> u64 {
    u64::from_be_bytes(b[off..off + 8].try_into().unwrap())
}

fn build_header(m_kib: u32, t: u32, p: u32, salt: &[u8], nonce_prefix: &[u8], total: u64, plain: u64) -> [u8; HEADER_LEN] {
    let mut h = [0u8; HEADER_LEN];
    h[0..4].copy_from_slice(MAGIC);
    h[4] = VERSION;
    h[5] = 1; // flags: 带 key commitment
    put_u32(&mut h, 8, m_kib);
    put_u32(&mut h, 12, t);
    put_u32(&mut h, 16, p);
    h[24..24 + SALT_LEN].copy_from_slice(salt);
    h[56..56 + NONCE_PREFIX].copy_from_slice(nonce_prefix);
    put_u32(&mut h, 80, CHUNK as u32);
    put_u64(&mut h, 84, total);
    put_u64(&mut h, 92, plain);
    h
}

fn header_mac(key: &[u8; 32], header: &[u8]) -> [u8; 32] {
    let mut mac = <HmacSha512 as Mac>::new_from_slice(key).unwrap();
    mac.update(b"pbvault/v2/header");
    mac.update(header);
    let out = mac.finalize().into_bytes();
    let mut r = [0u8; 32];
    r.copy_from_slice(&out[..32]);
    r
}

fn chunk_nonce(prefix: &[u8; NONCE_PREFIX], index: u64) -> ([u8; 24], [u8; 12]) {
    let mut n = [0u8; 24];
    n[..16].copy_from_slice(&prefix[..16]);
    n[16..].copy_from_slice(&index.to_be_bytes());
    // AES-GCM 的 nonce 必须每块不同：前 4 字节取前缀，后 8 字节放块序号
    let mut a = [0u8; 12];
    a[..4].copy_from_slice(&prefix[..4]);
    a[4..].copy_from_slice(&index.to_be_bytes());
    (n, a)
}

fn chunk_aad(prefix: &[u8], index: u64, total: u64, len: u64) -> Vec<u8> {
    let mut aad = Vec::with_capacity(HEADER_PREFIX + 24);
    aad.extend_from_slice(&prefix[..HEADER_PREFIX]);
    aad.extend_from_slice(&index.to_be_bytes());
    aad.extend_from_slice(&total.to_be_bytes());
    aad.extend_from_slice(&len.to_be_bytes());
    aad
}

fn encrypt_chunk(
    cc: &XChaCha20Poly1305,
    ag: &Aes256Gcm,
    nonce_prefix: &[u8; NONCE_PREFIX],
    header: &[u8],
    index: u64,
    total: u64,
    len: usize,
    buf: &mut [u8],
) -> Result<(), i32> {
    let (xn, an) = chunk_nonce(nonce_prefix, index);
    let mut aad = [0u8; HEADER_PREFIX + 24];
    aad[..HEADER_PREFIX].copy_from_slice(&header[..HEADER_PREFIX]);
    aad[HEADER_PREFIX..HEADER_PREFIX + 8].copy_from_slice(&index.to_be_bytes());
    aad[HEADER_PREFIX + 8..HEADER_PREFIX + 16].copy_from_slice(&total.to_be_bytes());
    aad[HEADER_PREFIX + 16..].copy_from_slice(&(len as u64).to_be_bytes());
    let aad = &aad[..];
    let _ = len;
    // 第一层：ChaCha 原地加密，tag 收到缓冲尾部
    let tag1 = cc
        .encrypt_in_place_detached(XNonce::from_slice(&xn), aad, &mut buf[..CHUNK])
        .map_err(|_| -2)?;
    buf[CHUNK..CHUNK + 16].copy_from_slice(tag1.as_slice());
    // 第二层：AES 原地加密（含第一层的 tag）
    let tag2 = ag
        .encrypt_in_place_detached(AesNonce::from_slice(&an), aad, &mut buf[..CHUNK + 16])
        .map_err(|_| -2)?;
    buf[CHUNK + 16..CHUNK + 32].copy_from_slice(tag2.as_slice());
    Ok(())
}

fn decrypt_chunk(
    cc: &XChaCha20Poly1305,
    ag: &Aes256Gcm,
    nonce_prefix: &[u8; NONCE_PREFIX],
    header: &[u8],
    index: u64,
    total: u64,
    len: usize,
    buf: &mut [u8],
) -> Result<usize, i32> {
    let (xn, an) = chunk_nonce(nonce_prefix, index);
    let mut aad = [0u8; HEADER_PREFIX + 24];
    aad[..HEADER_PREFIX].copy_from_slice(&header[..HEADER_PREFIX]);
    aad[HEADER_PREFIX..HEADER_PREFIX + 8].copy_from_slice(&index.to_be_bytes());
    aad[HEADER_PREFIX + 8..HEADER_PREFIX + 16].copy_from_slice(&total.to_be_bytes());
    aad[HEADER_PREFIX + 16..].copy_from_slice(&(len as u64).to_be_bytes());
    let aad = &aad[..];
    // 反向：先验 AES tag，再验 ChaCha tag，任何一层失败都返回错误
    let (body, tag2) = buf[..CHUNK + TAG_OVERHEAD].split_at_mut(CHUNK + 16);
    ag.decrypt_in_place_detached(
        AesNonce::from_slice(&an),
        aad,
        body,
        GenericArray::from_slice(tag2),
    )
    .map_err(|_| -3)?;
    let (inner, tag1) = body.split_at_mut(CHUNK);
    cc.decrypt_in_place_detached(XNonce::from_slice(&xn), aad, inner, GenericArray::from_slice(tag1))
        .map_err(|_| -3)?;
    Ok(len)
}

pub fn encrypt_file(input: &str, output: &str, password: &[u8], m_kib: u32, t: u32) -> Result<(), i32> {
    let file = File::open(input).map_err(|_| fail("打不开源文件", -1))?;
    let plain_len = file.metadata().map_err(|_| -1)?.len();
    let out = File::create(output).map_err(|_| fail("无法创建输出文件", -1))?;
    encrypt_impl(file, plain_len, out, password, m_kib, t)
}

/// 从任意可读流加密；plain_len 必须已知（用于头部和 AAD）。
pub fn encrypt_impl<R: Read, W: Write>(
    mut file: R,
    plain_len: u64,
    out_file: W,
    password: &[u8],
    m_kib: u32,
    t: u32,
) -> Result<(), i32> {
    let total = ((plain_len + CHUNK as u64 - 1) / CHUNK as u64).max(1);

    let mut salt = [0u8; SALT_LEN];
    random_bytes(&mut salt)?;
    let mut nonce_prefix = [0u8; NONCE_PREFIX];
    random_bytes(&mut nonce_prefix)?;

    let keys = derive(password, &salt, m_kib, t, 4)?;
    let header = build_header(m_kib, t, 4, &salt, &nonce_prefix, total, plain_len);
    let mac = header_mac(&keys.commit, &header);

    let mut out = BufWriter::with_capacity(CHUNK, out_file);
    out.write_all(&header).map_err(|_| -1)?;
    out.write_all(&mac).map_err(|_| -1)?;

    let cc = XChaCha20Poly1305::new((&keys.chacha).into());
    let ag = Aes256Gcm::new((&keys.aes).into());
    let mut fmac = <HmacSha512 as Mac>::new_from_slice(&keys.filemac).unwrap();
    fmac.update(&header);
    fmac.update(&mac);

    let lanes = std::thread::available_parallelism()
        .map(|n| n.get())
        .unwrap_or(4)
        .clamp(1, 4);
    let mut bufs: Vec<Vec<u8>> = (0..lanes).map(|_| vec![0u8; CHUNK + TAG_OVERHEAD]).collect();

    PROGRESS.store(0, Ordering::Relaxed);
    let mut index = 0u64;
    while index < total {
        let n = ((total - index) as usize).min(lanes);
        let mut lens = [0usize; 4];
        for k in 0..n {
            let idx = index + k as u64;
            let want = if idx + 1 == total {
                (plain_len - idx * CHUNK as u64) as usize
            } else {
                CHUNK
            };
            lens[k] = want;
            let buf = &mut bufs[k];
            buf[..CHUNK].iter_mut().for_each(|b| *b = 0);
            file.read_exact(&mut buf[..want]).map_err(|_| -1)?;
        }

        std::thread::scope(|s| {
            for (k, buf) in bufs.iter_mut().take(n).enumerate() {
                let idx = index + k as u64;
                let len = lens[k];
                let cc = &cc;
                let ag = &ag;
                let np = &nonce_prefix;
                let hd = &header[..];
                s.spawn(move || encrypt_chunk(cc, ag, np, hd, idx, total, len, buf));
            }
        });

        for k in 0..n {
            let rec = &bufs[k][..CHUNK + TAG_OVERHEAD];
            out.write_all(rec).map_err(|_| -1)?;
            fmac.update(&rec[CHUNK..]);
            PROGRESS.fetch_add(lens[k] as u64, Ordering::Relaxed);
        }
        index += n as u64;
    }

    let fm = fmac.finalize().into_bytes();
    out.write_all(&fm).map_err(|_| -1)?;
    out.flush().map_err(|_| -1)?;
    for b in bufs.iter_mut() {
        b.zeroize();
    }
    Ok(())
}

pub fn decrypt_file(input: &str, output: &str, password: &[u8]) -> Result<(), i32> {
    let file = File::open(input).map_err(|_| fail("打不开加密文件", -1))?;
    let out = File::create(output).map_err(|_| fail("无法创建输出文件", -1))?;
    decrypt_impl(file, out, password)
}

pub fn decrypt_impl<R: Read, W: Write>(file: R, out_file: W, password: &[u8]) -> Result<(), i32> {
    let mut file = BufReader::with_capacity(CHUNK, file);
    let mut header = [0u8; HEADER_LEN];
    file.read_exact(&mut header).map_err(|_| fail("文件头损坏", -3))?;
    if &header[0..4] != MAGIC {
        return Err(fail("不是 pbvault 文件", -3));
    }
    if header[4] != VERSION {
        return Err(fail("版本不支持", -3));
    }
    let m_kib = get_u32(&header, 8);
    let t = get_u32(&header, 12);
    let p = get_u32(&header, 16);
    let salt = &header[24..24 + SALT_LEN];
    let nonce_prefix: [u8; NONCE_PREFIX] = header[56..56 + NONCE_PREFIX].try_into().unwrap();
    if !(8 * 1024..=(1 << 20)).contains(&m_kib) || !(1..=32).contains(&t) || !(1..=8).contains(&p) {
        return Err(fail("文件头参数超出允许范围", -3));
    }
    let total = get_u64(&header, 84);
    let plain_len = get_u64(&header, 92);
    if total == 0 || total > (1 << 40) || plain_len > total.saturating_mul(CHUNK as u64) {
        return Err(fail("文件头长度字段异常", -3));
    }

    let keys = derive(password, salt, m_kib, t, p)?;

    let mut mac_stored = [0u8; 32];
    file.read_exact(&mut mac_stored).map_err(|_| fail("文件头损坏", -3))?;
    let expect = header_mac(&keys.commit, &header);
    if expect.ct_eq(&mac_stored).unwrap_u8() != 1 {
        return Err(fail("密码错误或文件被篡改", -3));
    }

    let cc = XChaCha20Poly1305::new((&keys.chacha).into());
    let ag = Aes256Gcm::new((&keys.aes).into());
    let mut fmac = <HmacSha512 as Mac>::new_from_slice(&keys.filemac).unwrap();
    fmac.update(&header);
    fmac.update(&mac_stored);

    let mut out = BufWriter::with_capacity(CHUNK, out_file);
    let lanes = std::thread::available_parallelism()
        .map(|n| n.get())
        .unwrap_or(4)
        .clamp(1, 4);
    let mut bufs: Vec<Vec<u8>> = (0..lanes).map(|_| vec![0u8; CHUNK + TAG_OVERHEAD]).collect();

    PROGRESS.store(0, Ordering::Relaxed);
    let mut index = 0u64;
    while index < total {
        let n = ((total - index) as usize).min(lanes);
        let mut lens = [0usize; 4];
        for k in 0..n {
            let idx = index + k as u64;
            lens[k] = if idx + 1 == total {
                (plain_len - idx * CHUNK as u64) as usize
            } else {
                CHUNK
            };
            file.read_exact(&mut bufs[k][..CHUNK + TAG_OVERHEAD])
                .map_err(|_| fail("数据被截断", -3))?;
        }
        for k in 0..n {
            fmac.update(&bufs[k][CHUNK..CHUNK + TAG_OVERHEAD]);
        }

        let oks: Vec<bool> = std::thread::scope(|s| {
            let handles: Vec<_> = bufs
                .iter_mut()
                .take(n)
                .enumerate()
                .map(|(k, buf)| {
                    let idx = index + k as u64;
                    let len = lens[k];
                    let cc = &cc;
                    let ag = &ag;
                    let np = &nonce_prefix;
                    let hd = &header[..];
                    s.spawn(move || decrypt_chunk(cc, ag, np, hd, idx, total, len, buf).is_ok())
                })
                .collect();
            handles.into_iter().map(|h| h.join().unwrap_or(false)).collect()
        });
        if oks.iter().any(|ok| !ok) {
            return Err(fail("密码错误或文件被篡改", -3));
        }

        for k in 0..n {
            out.write_all(&bufs[k][..lens[k]]).map_err(|_| -1)?;
            PROGRESS.fetch_add(lens[k] as u64, Ordering::Relaxed);
        }
        index += n as u64;
    }

    let mut fm_stored = [0u8; 64];
    file.read_exact(&mut fm_stored).map_err(|_| fail("文件不完整", -3))?;
    let fm = fmac.finalize().into_bytes();
    if fm.as_slice().ct_eq(&fm_stored).unwrap_u8() != 1 {
        return Err(fail("文件完整性校验失败", -3));
    }
    out.flush().map_err(|_| -1)?;
    drop(out);
    for b in bufs.iter_mut() {
        b.zeroize();
    }
    Ok(())
}

extern "C" {
    fn dup(fd: i32) -> i32;
    fn mlock(addr: *const std::ffi::c_void, len: usize) -> i32;
    fn prctl(option: i32, arg2: u64, arg3: u64, arg4: u64, arg5: u64) -> i32;
}

fn harden() {
    unsafe {
        // PR_SET_DUMPABLE = 4，关掉 core dump
        prctl(4, 0, 0, 0, 0);
    }
}

pub fn lock_pages(buf: &[u8]) {
    unsafe {
        let _ = mlock(buf.as_ptr() as *const std::ffi::c_void, buf.len());
    }
}

// ---------- JNI ----------

use jni::objects::{JClass, JString};
use jni::sys::{jint, jlong};
use jni::JNIEnv;

fn to_string(env: &mut JNIEnv, s: &JString) -> Result<String, i32> {
    env.get_string(s).map(|v| v.into()).map_err(|_| -1)
}

#[no_mangle]
pub extern "system" fn Java_com_wangzhenhua_pbvault_Vault_encrypt(
    mut env: JNIEnv,
    _cls: JClass,
    input: JString,
    output: JString,
    password: JString,
    mem_kib: jint,
    iters: jint,
) -> jint {
    harden();
    let path_in = match to_string(&mut env, &input) { Ok(v) => v, Err(c) => return c };
    let path_out = match to_string(&mut env, &output) { Ok(v) => v, Err(c) => return c };
    let mut pass = match to_string(&mut env, &password) { Ok(v) => v, Err(c) => return c };
    let mem = mem_kib.clamp(8 * 1024, 1024 * 1024) as u32;
    let t = iters.clamp(1, 32) as u32;
    let r = encrypt_file(&path_in, &path_out, pass.as_bytes(), mem, t);
    pass.zeroize();
    match r {
        Ok(()) => 0,
        Err(c) => c,
    }
}

#[no_mangle]
pub extern "system" fn Java_com_wangzhenhua_pbvault_Vault_decrypt(
    mut env: JNIEnv,
    _cls: JClass,
    input: JString,
    output: JString,
    password: JString,
) -> jint {
    harden();
    let path_in = match to_string(&mut env, &input) { Ok(v) => v, Err(c) => return c };
    let path_out = match to_string(&mut env, &output) { Ok(v) => v, Err(c) => return c };
    let mut pass = match to_string(&mut env, &password) { Ok(v) => v, Err(c) => return c };
    let r = decrypt_file(&path_in, &path_out, pass.as_bytes());
    pass.zeroize();
    match r {
        Ok(()) => 0,
        Err(c) => c,
    }
}

/// 直接吃文件描述符（SAF 的 content Uri 走这条路，不依赖 /proc）。
#[no_mangle]
pub extern "system" fn Java_com_wangzhenhua_pbvault_Vault_encryptFd(
    mut env: JNIEnv,
    _cls: JClass,
    in_fd: jint,
    out_fd: jint,
    password: JString,
    plain_len: jlong,
    mem_kib: jint,
    iters: jint,
) -> jint {
    harden();
    let mut pass = match to_string(&mut env, &password) { Ok(v) => v, Err(c) => return c };
    let (fi, fo) = unsafe { (dup(in_fd), dup(out_fd)) };
    if fi < 0 || fo < 0 {
        return fail("无法复制文件描述符", -1);
    }
    let file = unsafe { <File as std::os::unix::io::FromRawFd>::from_raw_fd(fi) };
    let out = unsafe { <File as std::os::unix::io::FromRawFd>::from_raw_fd(fo) };
    let mem = mem_kib.clamp(8 * 1024, 1024 * 1024) as u32;
    let t = iters.clamp(1, 32) as u32;
    let r = encrypt_impl(file, plain_len.max(0) as u64, out, pass.as_bytes(), mem, t);
    pass.zeroize();
    match r { Ok(()) => 0, Err(c) => c }
}

#[no_mangle]
pub extern "system" fn Java_com_wangzhenhua_pbvault_Vault_decryptFd(
    mut env: JNIEnv,
    _cls: JClass,
    in_fd: jint,
    out_fd: jint,
    password: JString,
) -> jint {
    harden();
    let mut pass = match to_string(&mut env, &password) { Ok(v) => v, Err(c) => return c };
    let (fi, fo) = unsafe { (dup(in_fd), dup(out_fd)) };
    if fi < 0 || fo < 0 {
        return fail("无法复制文件描述符", -1);
    }
    let file = unsafe { <File as std::os::unix::io::FromRawFd>::from_raw_fd(fi) };
    let out = unsafe { <File as std::os::unix::io::FromRawFd>::from_raw_fd(fo) };
    let r = decrypt_impl(file, out, pass.as_bytes());
    pass.zeroize();
    match r { Ok(()) => 0, Err(c) => c }
}

#[no_mangle]
pub extern "system" fn Java_com_wangzhenhua_pbvault_Vault_progress(_env: JNIEnv, _cls: JClass) -> jlong {
    PROGRESS.load(Ordering::Relaxed) as jlong
}

#[no_mangle]
pub extern "system" fn Java_com_wangzhenhua_pbvault_Vault_lastError(mut env: JNIEnv, _cls: JClass) -> jni::sys::jstring {
    let msg = LAST_ERROR.lock().unwrap().clone();
    env.new_string(msg).map(|s| s.into_raw()).unwrap_or(std::ptr::null_mut())
}

#[cfg(test)]
mod tests {
    use super::*;

    fn roundtrip(len: usize) {
        let dir = std::env::temp_dir();
        let src = dir.join(format!("pv_in_{len}.bin"));
        let enc = dir.join(format!("pv_enc_{len}.bin"));
        let dec = dir.join(format!("pv_dec_{len}.bin"));
        let mut data = vec![0u8; len];
        for (i, b) in data.iter_mut().enumerate() { *b = (i * 31 % 251) as u8; }
        std::fs::write(&src, &data).unwrap();

        encrypt_file(src.to_str().unwrap(), enc.to_str().unwrap(), b"correct horse battery", 8 * 1024, 1).unwrap();
        decrypt_file(enc.to_str().unwrap(), dec.to_str().unwrap(), b"correct horse battery").unwrap();
        let back = std::fs::read(&dec).unwrap();
        assert_eq!(back, data, "长度 {len} 往返不一致");

        // 错误密码必须失败
        assert!(decrypt_file(enc.to_str().unwrap(), dec.to_str().unwrap(), b"wrong password").is_err());

        // 篡改一个字节必须失败
        let mut evil = std::fs::read(&enc).unwrap();
        let mid = evil.len() / 2;
        evil[mid] ^= 0xFF;
        std::fs::write(&enc, &evil).unwrap();
        assert!(decrypt_file(enc.to_str().unwrap(), dec.to_str().unwrap(), b"correct horse battery").is_err());
    }

    #[test]
    fn roundtrip_small() { roundtrip(1); }
    #[test]
    fn roundtrip_one_chunk() { roundtrip(1 << 20); }
    #[test]
    fn roundtrip_multi_chunk() { roundtrip(3 * (1 << 20) + 723); }
}
