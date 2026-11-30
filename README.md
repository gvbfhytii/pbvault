# pbvault

Android 本地文件加密工具。**不联网、零权限、原件加密**，一条密码保护你的文件。

![size](https://img.shields.io/badge/APK-546%20KB-blue) ![license](https://img.shields.io/badge/license-GPL--3.0-green) ![platform](https://img.shields.io/badge/Android-8.0%2B-brightgreen)

中文 · [English](README.en.md)

## 它是什么

一个把文件变成密文的手机 App。选中文件 → 输密码 → 得到一个 `.pbv` 文件；再选它、输同一个密码 → 还原。

- **不联网**：没有 `INTERNET` 权限，物理上无法上传你的文件
- **零后台**：没有 Service、没有定时任务，关掉就完全停止
- **单文件**：546 KB，无广告、无统计、无第三方 SDK

## 界面

支持 **8 种语言**：简体中文、English、日本語、한국어、Español、Français、Deutsch、Русский。
标题栏右上角切换，界面文案与运行日志同步切换，选择会被记住。


<img src="docs/main.jpg" width="300" alt="pbvault 主界面">

极光背景会缓慢漂移；卡片是毛玻璃，按下去有高光反馈。密码框旁边是显隐开关，下面四个短条是强度指示。

## 使用教程

### 加密

1. 打开 pbvault，点「选择文件」
2. 在系统文件选择器里选中要加密的文件
3. 输入密码（建议 12 位以上，界面会显示强度条）
4. 再输一遍确认
5. 点「加密」→ 选择保存位置
6. 得到一个 `原文件名.pbv`

### 解密

1. 点「选择文件」，选 `.pbv` 文件
2. 输入当时设置的密码
3. 点「解密」→ 选择保存位置
4. 如果密码错误或文件被改动过，解压会**直接失败**，不会产出半截文件

### 注意事项

- **密码不可找回**。忘记密码 = 文件永久无法解密，没有任何后门
- 加密后建议删除原文件（App 不会替你删）
- 大文件（>1 GB）建议插电操作，分块加密需要持续读写

## 底层实现

### 加密流程

```
用户密码
  │
  ├─ Argon2id（内存 64 MiB，迭代 3 轮，并行度 4）
  │     产出 32 字节主密钥
  │
  └─ HKDF-SHA512 派生 5 把子密钥
        ├─ k_salt    ：文件盐
        ├─ k_nonce   ：nonce 前缀（96 位）
        ├─ k_auth    ：头部认证
        ├─ k_mac     ：文件级 HMAC
        └─ k_header  ：头部加密
```

每个 1 MiB 数据块的加密：

```
明文档
  │
  ├─ XChaCha20-Poly1305（k_nonce + 块计数器）→ 第一层密文
  │
  └─ AES-256-GCM（同一把密钥派生的子钥）    → 第二层密文
        └─ AAD = 块序号 ‖ 总块数 ‖ 文件标识
```

**为什么要串两层 AEAD**：任何一层被攻破，另一层仍然提供机密性和完整性。代价是约 2 倍 CPU，在手机上实测 1 MiB/s 左右。

### 文件格式

```
┌─────────────────────────────────┐
│ magic  "PBE1"          4 字节   │
│ version                1 字节   │
│ header_len             2 字节   │
│ 加密头（k_header 加密）可变      │
│   内含：文件名、原始大小、盐、   │
│        分块大小、块数            │
├─────────────────────────────────┤
│ 块 1：XChaCha 密文 + 16B tag    │
│       AES-GCM  密文 + 16B tag   │
│ 块 2：…                         │
│ …                               │
├─────────────────────────────────┤
│ 文件 MAC（HMAC-SHA256，32 字节） │
└─────────────────────────────────┘
```

- 文件头用独立密钥加密，**元信息也是密的**（看不出原文件名和大小）
- 每块的 AAD 绑定块序号，**块被重排或删除会被发现**
- 末尾 HMAC 覆盖整个标签流，防止尾部截断

### 代码结构

| 文件 | 职责 |
|---|---|
| `src/lib.rs` | 全部加密逻辑，JNI 导出 `encrypt` / `decrypt` / `progress` |
| `app/java/.../Vault.java` | 调用 native、管理流式读写、进度回调 |
| `app/java/.../MainActivity.java` | 界面、文件选择（SAF）、密码输入、强度提示 |
| `app/java/.../GlassCard.java` | 玻璃拟态卡片（模糊 + 描边 + 高光） |
| `app/java/.../AuroraView.java` | 极光背景（多层径向渐变缓慢漂移） |
| `app/java/.../StrengthView.java` | 密码强度条（熵值估算） |

### 为什么用 Rust

- 密钥只在 native 堆里存在，**不进入 Java 堆**（避免被 dump）
- 内存可以在用完后 `zeroize` 清零
- 加密原语全部来自经过审计的 crate（`argon2`、`chacha20poly1305`、`aes-gcm`、`hkdf`）

## 开发过程

| 阶段 | 做了什么 | 遇到的问题 |
|---|---|---|
| v1.0 | 界面骨架 + 单文件加密 | SAF 返回的 URI 不能直接给 native 用，改成先写缓存再拷回 |
| v2.0 | 流式分块（1 MiB） | 一次性读整个文件导致大文件 OOM，改为逐块读写 + 进度回调 |
| v2.1 | 双 AEAD + 头部加密 + 尾部 HMAC | 输出流用 `"w"` 模式会截断，必须用 `"wt"` |
| v2.1 | 玻璃 UI | `setBackgroundBlurRadius` 不在公开 SDK 里，用反射调用并做版本兜底 |

**构建方式**：不用 Gradle（在手机上编译 Gradle 太慢），改成手工流水线：

```bash
cargo build --release --target aarch64-linux-android
javac --release 8 -classpath android.jar -d build/classes app/java/**/*.java
d8 --release --min-api 28 --lib android.jar --output build build/classes/**/*.class
aapt2 link -o base.apk --manifest app/AndroidManifest.xml -I android.jar
zip -j base.apk classes.dex lib/arm64-v8a/libpbvault.so
apksigner sign --ks release.jks base.apk
```

## 仓库约定

`.gitignore` 已排除：编译产物（`target/`、`app/build/`）、APK、**所有签名密钥（`*.jks`）**、本地 SDK 路径。
签名密钥一旦泄露，任何人都能发布冒名更新，**永远不要提交**。

## 体积构成

| 部分 | 大小 |
|---|---|
| Rust 加密核心（arm64） | 约 300 KB |
| Java 界面 + 资源 | 约 250 KB |
| 合计 APK | **546 KB** |

（对比：同类加密 App 通常 8–30 MB，主要差在广告 SDK 和图片资源）

## 更新日志

### v1.4 —— 修复 v1.3 启动闪退

v1.3 的 APK 打包时复用了旧的 `classes.dex`，与新的 `libpbvault.so` 不匹配，启动即崩溃。
本版重新编译 dex，并补上两处遗漏：

- 多语言界面真正进入 APK（v1.2/v1.3 的包内 dex 实际是旧版）
- 新增崩溃处理器：未捕获异常写入 `Download/pbvault/crash-<时间戳>.txt`

加密逻辑与文件格式未改动，v1.2/v1.3 加密的文件均可正常解密。

### v1.3 —— 依赖升级与 CI 补强

- `hkdf` 0.12 → 0.13、`sha2` 0.10 → 0.11、`hmac` 0.12 → 0.13、`getrandom` 0.2 → 0.4
- 适配 API 变化：`getrandom::fill`、HMAC 改用 `digest::KeyInit`
- 移除未使用的 `pbkdf2` 依赖，clippy 警告清零
- CI 新增 `cargo test` 与回归测试步骤（此前只跑 audit/clippy）
- **加密逻辑与文件格式未改动**，与 v1.2 互通

### v1.1 —— 修复 nonce 复用

安全修复：AES-256-GCM 层的 nonce 原先由固定前缀构成，**所有数据块共用同一个 nonce**。
这会导致同密钥下 GCM 的密钥流复用，可被用于恢复明文与伪造数据块。

修复方式：AES nonce 改为 `前缀[0..4] ‖ 块序号(8 字节)`，保证每块唯一。
同时：

- 头部 MAC 覆盖范围从 96 字节扩大到完整 128 字节（原先 `plain_len` 高 4 字节未被认证）
- 解密时校验 Argon2 参数上限，防止恶意文件触发内存耗尽
- Argon2 并行度统一为 4（此前代码实际为 1，与文档不符）
- 文件格式版本号提升到 2，**v1 文件无法用 v1.1 解密**（无历史用户，故不保留兼容）

### v1.0 —— 首个版本

本地文件加密，双 AEAD 分块，546 KB。

## 审计就绪（审计前准备工作）

按 [OSTIF 最佳实践指南](https://github.com/ostif-org/best-practices-guide) 逐项准备：

| 项目 | 位置 | 状态 |
|---|---|---|
| 私密漏洞报告通道 | `SECURITY.md` + GitHub Security Advisories | ✅ |
| 响应与披露时间线 | `SECURITY.md` → Response policy | ✅ |
| 威胁模型（含已知限制） | `SECURITY.md` → Threat model | ✅ |
| 依赖审计（RustSec） | `.github/workflows/security.yml` | ✅ |
| 静态检查（clippy） | 同上 | ✅ |
| 依赖自动更新 | `.github/dependabot.yml` | ✅ |
| OpenSSF Scorecard | `.github/workflows/scorecard.yml` | ✅ |
| 第三方依赖清单 / SBOM 基础 | `DEPENDENCIES.md` | ✅ |
| 回归测试 | `src/bin/vaulttest.rs` | ✅ |
| 可复现构建说明 | 本文「开发过程 → 构建」 | ⚠️ 未验证位级一致 |
| 第三方审计 | — | ❌ 尚未 |

## 安全声明

- 个人项目，**未经第三方安全审计**
- 使用标准原语，但实现可能存在缺陷
- 不要用于保护性命攸关的数据
- 密码无法找回

## 许可

[GPL-3.0](LICENSE) —— 可以自由使用、修改、分发，但衍生作品必须同样开源。
