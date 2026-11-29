fn peak_rss_kb() -> u64 {
    std::fs::read_to_string("/proc/self/status").unwrap_or_default()
        .lines().find(|l| l.starts_with("VmHWM")).and_then(|l| l.split_whitespace().nth(1))
        .and_then(|v| v.parse().ok()).unwrap_or(0)
}
fn main() {
    let mb = 512usize;
    let src="/tmp/pv_big.bin"; let enc="/tmp/pv_big.enc"; let dec="/tmp/pv_big.dec";
    {
        use std::io::Write;
        let mut f=std::io::BufWriter::new(std::fs::File::create(src).unwrap());
        let chunk=vec![0xABu8;1<<20];
        for _ in 0..mb { f.write_all(&chunk).unwrap(); }
    }
    let t=std::time::Instant::now();
    pbvault::encrypt_file(src, enc, b"big-file-test-password", 64*1024, 3).unwrap();
    let te=t.elapsed().as_secs_f64();
    let t=std::time::Instant::now();
    pbvault::decrypt_file(enc, dec, b"big-file-test-password").unwrap();
    let td=t.elapsed().as_secs_f64();
    println!("{mb} MiB 加密 {te:.1}s ({:.0} MB/s)  解密 {td:.1}s ({:.0} MB/s)  峰值内存 {} MB",
        mb as f64/te, mb as f64/td, peak_rss_kb()/1024);
    for p in [src,enc,dec] { let _=std::fs::remove_file(p); }
}
