use std::time::Instant;

fn main() {
    let mb = 64usize;
    let data: Vec<u8> = (0..mb * 1024 * 1024).map(|i| (i % 251) as u8).collect();
    let src = "/tmp/pv_bench.bin";
    let enc = "/tmp/pv_bench.enc";
    let dec = "/tmp/pv_bench.dec";
    std::fs::write(src, &data).unwrap();

    let t0 = Instant::now();
    pbvault::encrypt_file(src, enc, b"bench-password-123", 64 * 1024, 3).unwrap();
    let te = t0.elapsed().as_secs_f64();

    let t1 = Instant::now();
    pbvault::decrypt_file(enc, dec, b"bench-password-123").unwrap();
    let td = t1.elapsed().as_secs_f64();

    let back = std::fs::read(dec).unwrap();
    assert_eq!(back.len(), data.len());
    println!("{mb} MiB  加密 {:.2}s ({:.0} MB/s)  解密 {:.2}s ({:.0} MB/s)",
        te, mb as f64 / te, td, mb as f64 / td);
    let _ = std::fs::remove_file(src);
    let _ = std::fs::remove_file(enc);
    let _ = std::fs::remove_file(dec);
}
