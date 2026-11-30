# Security Policy

## Reporting a vulnerability

Please **do not open a public issue** for security problems.
Email instead, or use GitHub's private reporting:
**Security → Report a vulnerability** (repository **Security** tab).

Please include:

- affected version (APK version or commit hash)
- platform / Android version
- a description of the issue and, if possible, a proof of concept
- whether the issue affects confidentiality, integrity, or availability

You will get an acknowledgement within a few days. This is a single-maintainer
project, so please allow reasonable time before public disclosure.

## Response policy

| Stage | Target |
|---|---|
| Acknowledgement of report | within 3 days |
| Initial assessment (severity, affected versions) | within 7 days |
| Fix released for confirmed high/critical issues | within 30 days |
| Public disclosure | coordinated with the reporter, default 90 days after the fix ships |

- Reports are handled privately through GitHub Security Advisories.
- A CVE will be requested for confirmed vulnerabilities that affect released versions.
- Credit is given in the advisory unless the reporter prefers to stay anonymous.
- There is no bug bounty: this is an unfunded personal project.

## Threat model

### In scope

- **Attacker with the encrypted file but not the password** — must not learn
  plaintext, filename, or plaintext length.
- **Attacker able to modify the encrypted file** — must be detected; the app must
  refuse to output plaintext.
- **Attacker with the unlocked phone but no root** — should not read key material
  from the Java heap (keys live in native memory only).

### Out of scope (known limitations)

| Limitation | Why |
|---|---|
| Rooted / compromised device | An attacker with root can read process memory, hook the app, or capture the password |
| Memory forensics while the app is running | Keys are in RAM by necessity during an operation |
| Keyboard / screen recording malware | The password is typed on a device that may be compromised |
| Password strength | The app uses Argon2id, but a weak password is still weak |
| Physical coercion | No deniable encryption, no duress password |
| Traffic analysis | Not applicable: the app has no network access |

## Cryptographic design summary

```
password --Argon2id(64 MiB, t=3, p=4, 32-byte random salt)--> master key
                                                             |
              HKDF-SHA512 (5 purpose-bound labels) ----------+
                                                             |
   per chunk: plaintext --XChaCha20-Poly1305--> --AES-256-GCM--> ciphertext
   AAD = header[0..96] || chunk index || chunk count || chunk length
   nonce (XChaCha)  = prefix[0..16] || chunk index      (24 bytes)
   nonce (AES-GCM)  = prefix[0..4]  || chunk index      (12 bytes)
```

- Version 2 format (v1.1+). Version 1 files are not compatible.
- Per-chunk AEAD tags plus a file-level HMAC-SHA512 over the tag stream.
- Header is authenticated with HMAC-SHA512/256 using a dedicated subkey.

## History

| Version | Note |
|---|---|
| v1.0 | first release |
| v1.1 | fixed AES-GCM nonce reuse (all chunks shared one AES nonce); header MAC now covers the full 128-byte header; KDF parameter bounds validated |
