# pbvault

Android 本地文件加密工具。**不联网、零权限、单文件加密**，用一条密码保护你的文件。

- APK 仅 546 KB，无广告、无统计、无后台服务
- 加密在 Rust 原生层完成，密钥不经过 Java 层堆内存
- 密码遗失 = 数据无法恢复（这是设计，不是缺陷）

## 加密设计

```
密码
 └─ Argon2id（64 MiB 内存 / 3 轮迭代）
     └─ HKDF-SHA512 × 5（分别派生：盐、nonce 前缀、认证密钥、文件 MAC 密钥、头部密钥）
         └─ 每条数据块：XChaCha20-Poly1305 → AES-256-GCM（双 AEAD 串联）
```

| 参数 | 取值 |
|---|---|
| 分块大小 | 1 MiB |
| nonce | 96 位前缀 + 64 位块计数器 |
| AAD | 绑定块序号、总块数、文件标识 |
| 完整性 | 逐块 AEAD 标签 + 文件级 HMAC-SHA256 标签流 |
| 头部 | 独立密钥加密，隐藏文件元信息 |

设计取舍：**单遍加密**，不做多轮迭代（32 轮那种是营销话术，不增加实际安全性）；不做可否认加密卷。

## 功能

- 加密 / 解密任意文件
- 大文件流式处理（1 MiB 分块，内存占用恒定）
- 解压前完整性校验，篡改会被拒绝
- 玻璃拟态 UI（极光背景 + 模糊卡片 + 触点高光）
- 深色模式、横竖屏自适应

## 构建

不依赖 Gradle，手工流水线：

```bash
# 1. Rust 核心 → aarch64-linux-android
cargo build --release --target aarch64-linux-android

# 2. Java 界面 → dex
javac --release 8 -classpath $ANDROID_JAR -d build/classes app/java/**/*.java
d8 --release --min-api 28 --lib $ANDROID_JAR --output build build/classes/**/*.class

# 3. 打包 + 签名
aapt2 link -o base.apk --manifest app/AndroidManifest.xml -I $ANDROID_JAR
zip -j base.apk build/classes.dex lib/arm64-v8a/libpbvault.so
apksigner sign --ks release.jks base.apk
```

依赖：Rust 工具链（含 `aarch64-linux-android` target）、Android SDK build-tools（`aapt2` / `d8` / `apksigner`）、JDK 17+。

## 目录

```
src/lib.rs             加密核心（JNI 导出）
src/bin/bench.rs       性能基准
app/java/.../Vault.java      加解密调度
app/java/.../MainActivity.java  UI 与交互
app/java/.../GlassCard.java    玻璃卡片组件
app/java/.../AuroraView.java   极光背景
```

## 安全声明

- 个人项目，**未经第三方安全审计**
- 算法组合使用行业标准原语，但实现可能有缺陷
- 不要用于保护性命攸关的数据
- 密码无法找回：忘记密码 = 文件永久丢失

## 许可

见 [LICENSE](LICENSE)。
