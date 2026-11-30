# 第三方依赖清单

由 `Cargo.lock` 生成，供审计与 SBOM 参考。

| crate | 版本 |
|---|---|
| `aead` | 0.5.2 |
| `aes` | 0.8.4 |
| `aes-gcm` | 0.10.3 |
| `argon2` | 0.5.3 |
| `base64ct` | 1.8.3 |
| `blake2` | 0.10.6 |
| `block-buffer` | 0.10.4 |
| `bytes` | 1.12.2 |
| `cesu8` | 1.1.0 |
| `cfg-if` | 1.0.5 |
| `chacha20` | 0.9.1 |
| `chacha20poly1305` | 0.10.1 |
| `cipher` | 0.4.4 |
| `combine` | 4.6.9 |
| `cpufeatures` | 0.2.17 |
| `crypto-common` | 0.1.7 |
| `ctr` | 0.9.2 |
| `digest` | 0.10.7 |
| `generic-array` | 0.14.7 |
| `getrandom` | 0.2.17 |
| `ghash` | 0.5.1 |
| `hkdf` | 0.12.4 |
| `hmac` | 0.12.1 |
| `inout` | 0.1.4 |
| `jni` | 0.21.1 |
| `jni-sys` | 0.3.1 |
| `jni-sys` | 0.4.1 |
| `jni-sys-macros` | 0.4.1 |
| `libc` | 0.2.191 |
| `log` | 0.4.35 |
| `memchr` | 2.8.3 |
| `opaque-debug` | 0.3.1 |
| `password-hash` | 0.5.0 |
| `pbkdf2` | 0.12.2 |
| `pbvault` | 0.1.0 |
| `poly1305` | 0.8.0 |
| `polyval` | 0.6.2 |
| `proc-macro2` | 1.0.107 |
| `quote` | 1.0.47 |
| `rand_core` | 0.6.4 |
| `same-file` | 1.0.6 |
| `sha2` | 0.10.9 |
| `subtle` | 2.6.1 |
| `syn` | 2.0.119 |
| `thiserror` | 1.0.69 |
| `thiserror-impl` | 1.0.69 |
| `typenum` | 1.20.1 |
| `unicode-ident` | 1.0.27 |
| `universal-hash` | 0.5.1 |
| `version_check` | 0.9.5 |
| `walkdir` | 2.5.1 |
| `wasi` | 0.11.1+wasi-snapshot-preview1 |
| `winapi-util` | 0.1.11 |
| `windows-link` | 0.2.1 |
| `windows-sys` | 0.45.0 |
| `windows-sys` | 0.61.2 |
| `windows-targets` | 0.42.2 |
| `windows_aarch64_gnullvm` | 0.42.2 |
| `windows_aarch64_msvc` | 0.42.2 |
| `windows_i686_gnu` | 0.42.2 |
| `windows_i686_msvc` | 0.42.2 |
| `windows_x86_64_gnu` | 0.42.2 |
| `windows_x86_64_gnullvm` | 0.42.2 |
| `windows_x86_64_msvc` | 0.42.2 |
| `zeroize` | 1.9.2 |
| `zeroize_derive` | 1.5.0 |

合计 **66** 个 crate（含间接依赖）。

直接依赖见 `Cargo.toml`；加密相关：`argon2`、`chacha20poly1305`、`aes-gcm`、`hkdf`、`hmac`、`sha2`、`subtle`、`zeroize`、`getrandom`。
