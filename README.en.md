# pbvault

Local file encryption for Android. **No network, no permissions, nothing leaves your phone.**

![size](https://img.shields.io/badge/APK-546%20KB-blue) ![license](https://img.shields.io/badge/license-GPL--3.0-green) ![platform](https://img.shields.io/badge/Android-8.0%2B-brightgreen)

[中文](README.md) · English

## What it is

An app that turns a file into ciphertext. Pick a file → enter a password → get a `.pbv` file.
Pick that file later, enter the same password, get the original back.

- **No network**: the app does not hold the `INTERNET` permission, so uploading your files is not merely "disabled" — it is impossible
- **No background work**: no services, no scheduled jobs; closing the app stops everything
- **A single 546 KB APK**: no ads, no analytics, no third-party SDKs

## Screens

Eight languages are built in: 简体中文, English, 日本語, 한국어, Español, Français, Deutsch, Русский.
Switch from the top-right of the title bar; both UI text and runtime logs follow, and the choice is remembered.


<img src="docs/main.jpg" width="300" alt="pbvault main screen">

The aurora background drifts slowly; cards are frosted glass with a press highlight.
The eye icon toggles password visibility, and the four short bars below it show password strength.

## Usage

### Encrypt

1. Open pbvault and tap **Select file**
2. Choose the file in the system picker
3. Enter a password (12+ characters recommended; a strength bar is shown)
4. Confirm the password
5. Tap **Encrypt**, then choose where to save
6. You get `<original-name>.pbv`

### Decrypt

1. Tap **Select file** and pick a `.pbv` file
2. Enter the password you set
3. Tap **Decrypt**, then choose where to save
4. If the password is wrong or the file was modified, decryption **fails outright** — no partial output is written to your chosen destination

### Notes

- **The password cannot be recovered.** Forget it and the file is gone; there is no backdoor
- Delete the original yourself after encrypting — the app does not do it for you
- For files over 1 GB, keep the phone charging: chunked encryption means sustained I/O

## How it works

### Key derivation

```
User password
  │
  ├─ Argon2id  (64 MiB memory, 3 iterations, parallelism 4)
  │     → 32-byte master key
  │
  └─ HKDF-SHA512 → five purpose-bound subkeys
        ├─ k_chacha  : XChaCha20-Poly1305 key
        ├─ k_aes     : AES-256-GCM key
        ├─ k_commit  : header key commitment
        ├─ k_filemac : file-level HMAC key
        └─ k_nonce   : nonce prefix
```

### Per-chunk encryption

```
Plaintext chunk (1 MiB)
  │
  ├─ XChaCha20-Poly1305  (24-byte nonce: 16-byte prefix ‖ 8-byte chunk index)
  │
  └─ AES-256-GCM         (12-byte nonce: 4-byte prefix ‖ 8-byte chunk index)
        └─ AAD = header[0..96] ‖ chunk index ‖ chunk count ‖ plaintext length
```

**Why two AEAD layers**: if either construction is broken, the other still provides
confidentiality and integrity. The cost is roughly 2× CPU — measured at about 1 MiB/s
on a mid-range phone.

### File format

```
┌──────────────────────────────────┐
│ magic  "PBE1"           4 bytes  │
│ version                 1 byte   │
│ flags                   1 byte   │
│ Argon2 params          12 bytes  │
│ salt                   32 bytes  │
│ nonce prefix           24 bytes  │
│ chunk size              4 bytes  │
│ chunk count             8 bytes  │
│ plaintext length        8 bytes  │
│ (header is 128 bytes total)      │
├──────────────────────────────────┤
│ header MAC (HMAC-SHA512/256)     │
├──────────────────────────────────┤
│ chunk 1: XChaCha ct+tag → AES ct+tag │
│ chunk 2: …                       │
├──────────────────────────────────┤
│ file MAC (HMAC-SHA512, 64 bytes) │
└──────────────────────────────────┘
```

- The chunk count and plaintext length live in the authenticated header, so truncation
  and reordering are detected
- `AAD` binds every chunk to its index and to the file's total chunk count — a chunk
  cannot be moved to another position or another file
- A final HMAC over the whole tag stream catches tail truncation

### Source layout

| File | Responsibility |
|---|---|
| `src/lib.rs` | All cryptography; exports `encrypt`/`decrypt`/`progress` over JNI |
| `src/bin/vaulttest.rs` | Regression tests: multi-size round trips, wrong password, tampered ciphertext |
| `app/java/.../Vault.java` | Native calls, streaming I/O, progress callbacks |
| `app/java/.../MainActivity.java` | UI, SAF file picking, password entry |
| `app/java/.../GlassCard.java` | Frosted-glass card (blur + stroke + highlight) |
| `app/java/.../AuroraView.java` | Aurora background (layered radial gradients) |
| `app/java/.../StrengthView.java` | Password strength meter (entropy estimate) |

### Why Rust

- Key material lives only in native memory and never enters the Java heap
- Keys are `zeroize`d on drop
- Primitives come from audited crates: `argon2`, `chacha20poly1305`, `aes-gcm`, `hkdf`, `hmac`, `sha2`, `subtle`
- `prctl(PR_SET_DUMPABLE, 0)` blocks core dumps
- SAF file descriptors are passed straight to Rust, so plaintext is never staged in app storage

## Development log

| Stage | Work | Problems hit |
|---|---|---|
| v1.0 | UI shell + single-file encryption | SAF URIs cannot be handed to native code; switched to writing through a cache file, then copying |
| v2.0 | 1 MiB chunked streaming | Reading whole files caused OOM; switched to per-chunk read/write with progress |
| v2.1 | Dual AEAD, encrypted header, tail HMAC | `"w"` mode truncation corrupted output; must use `"wt"` |
| v2.1 | Frosted-glass UI | `setBackgroundBlurRadius` is not in the public SDK; used reflection with a version fallback |

**Build without Gradle** (Gradle is far too slow to run on-device):

```bash
cargo build --release --target aarch64-linux-android
javac --release 8 -classpath android.jar -d build/classes app/java/**/*.java
d8 --release --min-api 28 --lib android.jar --output build build/classes/**/*.class
aapt2 link -o base.apk --manifest app/AndroidManifest.xml -I android.jar
zip -j base.apk classes.dex lib/arm64-v8a/libpbvault.so
apksigner sign --ks release.jks base.apk
```

## Changelog

### v1.1 — nonce reuse fix

Security fix: the AES-256-GCM layer derived its nonce from a fixed prefix only, so
**every chunk shared the same AES nonce**. Reusing a GCM nonce under one key destroys
its security guarantees: keystream reuse leaks plaintext relationships and the GHASH
authentication key can be recovered, allowing forgeries.

Fixed by deriving the AES nonce as `prefix[0..4] ‖ chunk_index`, unique per chunk.
Also in this release:

- Header MAC now covers the full 128-byte header (previously the top 4 bytes of
  `plaintext length` were unauthenticated)
- Decryption validates Argon2 parameter bounds, preventing memory-exhaustion DoS
- Argon2 parallelism set to 4 consistently (the code previously used 1 while the docs said 4)
- File format bumped to version 2; **v1 files cannot be decrypted by v1.1**
  (no public users at the time, so no compatibility path was kept)

### v1.0 — first release

Local file encryption with dual-AEAD chunking, 546 KB.

## Repository conventions

`.gitignore` excludes build output (`target/`, `app/build/`), APKs, **all signing keys
(`*.jks`)**, and local SDK paths. A leaked signing key lets anyone ship a malicious
update under the same identity — **never commit one**.

## APK size breakdown

| Part | Size |
|---|---|
| Rust crypto core (arm64) | ~300 KB |
| Java UI + resources | ~250 KB |
| **Total APK** | **546 KB** |

(Comparable encryption apps are usually 8–30 MB, mostly ad SDKs and image assets.)

## Security statement

- A personal project, **not audited by a third party**
- Standard primitives are used, but the implementation may still be flawed
- Do not use it for life-critical data
- A lost password means lost data, permanently

## License

[GPL-3.0](LICENSE) — free to use, modify and redistribute, provided derivative works
are released under the same license.
