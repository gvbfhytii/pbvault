# pbvault

Android 本地文件加密工具：Argon2id 派生 + XChaCha20-Poly1305 → AES-256-GCM 双 AEAD，
1 MiB 分块，AAD 绑定块序号/总块数，文件级 HMAC 校验。零权限、不联网、546 KB。

## 结构

```
src/lib.rs            Rust 核心（加密/解密/分块/密钥派生）
src/bin/              基准与测试程序
app/                  Android 壳（Kotlin 编译，Java 源码）
app/java/...          UI 与 JNI 包装
```

## 构建

需要 Rust（aarch64-linux-android target）、Android SDK build-tools、apksigner。
构建脚本见 app/build.sh（手工流水线，不依赖 Gradle）。

## 安全说明

自用工具，未经第三方审计；密码遗失无法恢复。
