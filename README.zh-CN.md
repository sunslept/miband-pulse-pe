<div align="center">

# MiBand Pulse — Privacy Edition（隐私版）

**面向 Android 的小米手环健康分析应用。健康历史加密保存在本机，产品统计遥测和自动版本轮询已移除。**

[English](README.md) · [繁體中文](README.zh-TW.md) · [上游源码](https://github.com/chiehmin/miband-pulse)

</div>

---

## 功能

MiBand Pulse PE 连接你的小米账号，将 Mi Fitness 支持的健康记录直接同步到 Android 手机，并保留上游核心分析算法和四个主要页面：

- **Today（今日）**：每日健康概览、睡眠、心率、夜间 HRV、血氧、压力和呼吸频率。
- **Trends（趋势）**：历史基线、长期变化和趋势比较。
- **Activity（活动）**：运动记录、训练负荷和体能估算。
- **Settings（设置）**：小米账号、同步控制、偏好设置和本地数据管理。

分析指标包括 Recovery（恢复）、Strain（负荷）、ACWR（急慢性负荷比）、VO₂ Max 和 Fitness Age（体能年龄）。具体指标取决于手环型号以及小米云端实际提供的数据。

## 隐私与安全

- **健康数据库加密**：Android 使用 SQLCipher 加密本地 SQLite 数据库。
- **数据库密钥保护**：随机生成的 256 位数据库口令由 SQLite 插件保存在 Android Keystore 保护的加密偏好存储中。
- **安全迁移旧数据**：首次运行时检查原有明文 SQLite 数据库，使用另一把 Android Keystore 密钥通过 AES-256-GCM 创建加密恢复备份，再转换为 SQLCipher 并验证。只有验证成功后才删除临时恢复副本；转换失败时会尝试恢复原数据库。
- **禁止系统备份**：数据库、登录凭证和 SQLCipher 口令均排除在 Android 云备份和设备迁移之外。临时迁移快照位于 Android 的 no-backup 目录。
- **小米凭证加密**：小米登录凭证和稳定设备标识使用 Android Keystore 与 AES-256-GCM 加密。
- **网络限制**：小米请求限定为 HTTPS 和明确的小米/Mi 域名白名单，禁止明文 HTTP。
- **不收集产品使用统计**：Android 包使用无操作统计模块替代上游 Analytics 实现，不包含 Umami Cloud、Cloudflare Worker 回退传输及安装/日活事件上报。
- **不自动检查版本**：应用不会在后台自动访问 GitHub 检查新版本。
- **彻底删除本机数据**：设置页面提供独立的完整删除操作，可删除本机健康数据库、迁移恢复副本、数据库口令、小米登录凭证和稳定设备标识。该操作不会删除小米账号或小米云端的数据。

小米账号登录和健康云同步仍需要网络连接。天气/高温补偿是可选功能，只有用户主动开启时才可能请求粗略位置。

## 仅支持 Android

本 Fork 仅以 Android 应用为目标。iOS 构建、浏览器应用、自托管服务器、Docker 部署以及上游发布/更新渠道均不属于本项目范围。

Android 应用 ID 为 `dev.cmwang.mibandpulse.pe`，因此会与原版 MiBand Pulse 并列安装，不会覆盖或直接升级原版应用。

## 本地构建

需要 Node.js 24、Java 21、Android SDK 36 及对应的 SDK Platform / Build Tools。

```bash
npm ci
npm run build:mobile
npm run cap:sync:android -w @miband-pulse/mobile
cd packages/mobile/android
./gradlew assembleDebug
```

生成的 Debug APK 位于：

```
packages/mobile/android/app/build/outputs/apk/debug/app-debug.apk
```

### 持久 Release 签名（可选）

GitHub Actions 也可以生成正式签名的 Release APK，但需要你自己创建并长期保管 Android 签名密钥。**只创建一次，妥善离线备份，切勿把 keystore 提交到 Git：**

```powershell
keytool -genkeypair -v -keystore miband-pulse-pe-release.jks -alias miband-pulse-pe -keyalg RSA -keysize 2048 -validity 10000
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\miband-pulse-pe-release.jks")) | Set-Clipboard
```

在仓库的 **Settings → Secrets and variables → Actions** 中添加以下四个 Repository secrets：

- `ANDROID_KEYSTORE_BASE64`：上面复制的 Base64 内容。
- `ANDROID_KEYSTORE_PASSWORD`：keystore 密码。
- `ANDROID_KEY_ALIAS`：`miband-pulse-pe`（或你创建时使用的别名）。
- `ANDROID_KEY_PASSWORD`：密钥密码。

配置完成后，CI 才会额外构建并上传 `miband-pulse-pe-android-release-signed`。今后每次发布都必须使用**同一份 keystore 和 alias**；丢失或更换密钥后，已安装的正式签名版本将无法原位升级。未配置这些 Secrets 时，CI 只会生成用于测试的 Debug APK，不是长期发布包。

`privacy/android` 分支的 GitHub Actions 会运行单元测试、构建 Android APK、检查统计传输标识是否进入安装包，并在 Android 模拟器中注入旧版明文 SQLite 测试数据库，启动应用后验证数据库已不再是明文 SQLite 文件。

[查看 Android CI 和构建产物](https://github.com/sunslept/miband-pulse-pe/actions)

## 署名与许可证

本项目修改自 [chiehmin/miband-pulse](https://github.com/chiehmin/miband-pulse)。

上游原作者版权：**Chieh-Min Wang（chiehmin）**。上游项目采用 **Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International（CC BY-NC-SA 4.0）** 许可证。本 Fork 保留原有署名和许可证，修改内容也以相同许可证发布；该许可证不允许商业使用。

完整许可文本见 [LICENSE](LICENSE)。本 Fork 是独立的社区修改版，并非小米官方应用，也不是上游项目的官方发布版本。

指标公式及上游技术背景可参阅 [上游 Metrics & Algorithms Wiki](https://github.com/chiehmin/miband-pulse/wiki/Metrics-and-Algorithms)。
