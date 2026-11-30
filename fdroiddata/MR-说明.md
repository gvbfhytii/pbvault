# 提交 F-Droid 时需要做的事

## 1. 前置条件检查

| 要求 | 状态 |
|---|---|
| 开源许可证 | ✅ GPL-3.0 |
| 无专有依赖 | ✅ 全部 Rust/Java，无闭源 SDK |
| 无广告/追踪 | ✅ |
| 无网络权限 | ✅（也是卖点） |
| 源码可取到对应版本 | ✅ tag `v1.2` |
| **可复现构建** | ⚠️ 未验证 |

## 2. 流程

1. 在 gitlab.com 注册账号
2. Fork `fdroid/fdroiddata`
3. 新建 `metadata/com.wangzhenhua.pbvault.yml`（内容见 `metadata.yml`）
4. 提交 Merge Request，标题：`New app: pbvault (com.wangzhenhua.pbvault)`
5. 在 MR 描述里说明：非 Gradle 构建，构建步骤已写在 Builds 段；如构建机缺 Rust 工具链请在 review 中告知

## 3. 预期障碍

**最大问题：构建环境。**

F-Droid 的构建机默认没有 Rust 交叉编译工具链和 Android NDK 的 rust target。
`sudo:` 段可以安装 cargo，但 *版本与 target 是否可用* 需要维护者实测。

两条路：

**A. 保留现有构建方式**，在 MR 里和 F-Droid 维护者沟通，按他们的构建机调整 `build:` 步骤。
**B. 改造成 Gradle**，用 `cargo-ndk` + `externalNativeBuild`，这是 F-Droid 最认可的路径，但需要额外工作量。

## 4. 建议

先做 B 的一小步：把 `cargo build` 封装进 Gradle 任务，其他（javac/d8/aapt2）交给标准 Android 构建。
这样 F-Droid 那边几乎零适配成本，也更容易通过"可复现构建"检查。
