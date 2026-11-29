use pbvault::{encrypt_impl, decrypt_impl};

fn roundtrip(size: usize) -> Result<(), String> {
    let mut plain = vec![0u8; size];
    for (i, b) in plain.iter_mut().enumerate() { *b = (i * 31 % 251) as u8; }
    let mut enc = Vec::new();
    encrypt_impl(&plain[..], size as u64, &mut enc, b"correct horse battery", 8192, 1)
        .map_err(|e| format!("加密失败 {e}"))?;
    let mut dec = Vec::new();
    decrypt_impl(&enc[..], &mut dec, b"correct horse battery")
        .map_err(|e| format!("解密失败 {e}"))?;
    if dec != plain { return Err(format!("数据不一致 {}", size)); }
    Ok(())
}

fn main() {
    for size in [1usize, 100, 1024*1024 - 1, 1024*1024, 1024*1024 + 1, 3*1024*1024 + 7] {
        match roundtrip(size) {
            Ok(_) => println!("{:10} 字节  OK", size),
            Err(e) => println!("{:10} 字节  {}", size, e),
        }
    }
    // 错误密码
    let plain = vec![7u8; 2048];
    let mut enc = Vec::new();
    encrypt_impl(&plain[..], 2048, &mut enc, b"right-password", 8192, 1).unwrap();
    let mut dec = Vec::new();
    println!("错误密码 → {}", if decrypt_impl(&enc[..], &mut dec, b"wrong-password").is_err() {"被拒绝 OK"} else {"没拦住 BAD"});
    // 篡改密文
    let mut bad = enc.clone();
    let n = bad.len();
    bad[n/2] ^= 0x01;
    let mut dec2 = Vec::new();
    println!("篡改密文 → {}", if decrypt_impl(&bad[..], &mut dec2, b"right-password").is_err() {"被拒绝 OK"} else {"没拦住 BAD"});
}
