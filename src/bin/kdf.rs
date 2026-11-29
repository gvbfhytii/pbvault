use std::time::Instant;
fn main() {
    for (m, t) in [(64u32, 3u32), (256, 4)] {
        let t0 = Instant::now();
        let mut out = [0u8; 32];
        let params = argon2::Params::new(m * 1024, t, 1, Some(32)).unwrap();
        let a = argon2::Argon2::new(argon2::Algorithm::Argon2id, argon2::Version::V0x13, params);
        a.hash_password_into(b"pw", &[7u8; 32], &mut out).unwrap();
        println!("Argon2id {m} MiB t={t}: {:.0} ms", t0.elapsed().as_secs_f64() * 1000.0);
    }
}
