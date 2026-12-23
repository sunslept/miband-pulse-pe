<div align="center">

# MiBand Pulse — Privacy Edition（隱私版）

**專為 Android 打造的小米穿戴裝置健康分析 App。健康歷史資料在本機加密保存，產品使用統計與自動版本輪詢已移除。**

[English](README.md) · [简体中文](README.zh-CN.md) · [上游原始碼](https://github.com/chiehmin/miband-pulse)

</div>

---

## 功能

MiBand Pulse PE 連接你的小米帳號，將 Mi Fitness 支援的健康紀錄直接同步到 Android 手機，並保留上游核心分析演算法與四個主要頁面：

- **Today（今日）**：每日健康概覽、睡眠、心率、夜間 HRV、血氧、壓力與呼吸頻率。
- **Trends（趨勢）**：歷史基準、長期變化與趨勢比較。
- **Activity（活動）**：運動紀錄、訓練負荷與體能估算。
- **Settings（設定）**：小米帳號、同步控制、偏好設定與本機資料管理。

分析指標包括 Recovery（恢復）、Strain（負荷）、ACWR（急慢性負荷比）、VO₂ Max 與 Fitness Age（體能年齡）。實際可用項目取決於手環型號及小米雲端提供的資料。

## 隱私與安全

- **健康資料庫加密**：Android 使用 SQLCipher 加密本機 SQLite 資料庫。
- **資料庫金鑰保護**：隨機產生的 256 位元資料庫密碼由 SQLite 外掛程式保存在 Android Keystore 保護的加密偏好設定中。
- **安全遷移舊資料**：首次執行時會檢查原有明文 SQLite 資料庫，使用另一把 Android Keystore 金鑰透過 AES-256-GCM 建立加密復原備份，再轉換為 SQLCipher 並驗證。只有驗證成功後才會刪除暫存復原副本；轉換失敗時會嘗試還原原始資料庫。
- **排除系統備份**：資料庫、登入憑證與 SQLCipher 密碼均排除在 Android 雲端備份與裝置轉移之外。暫存遷移快照放在 Android 的 no-backup 目錄。
- **小米憑證加密**：小米登入憑證與穩定裝置識別碼使用 Android Keystore 和 AES-256-GCM 加密。
- **網路限制**：小米請求限定為 HTTPS 及明確的小米/Mi 網域白名單，並禁止明文 HTTP。
- **不收集產品使用統計**：Android 套件以無操作統計模組取代上游 Analytics 實作，不包含 Umami Cloud、Cloudflare Worker 備援傳輸及安裝/每日活躍事件回報。
- **不自動檢查版本**：App 不會在背景自動連線 GitHub 檢查新版本。
- **完整刪除本機資料**：設定頁提供獨立的完整刪除功能，可刪除本機健康資料庫、遷移復原副本、資料庫密碼、小米登入憑證及穩定裝置識別碼。此操作不會刪除小米帳號或小米雲端資料。

小米帳號登入和健康雲端同步仍需要網路連線。天氣/高溫補償是選用功能，只有使用者主動啟用時才可能要求粗略位置。

## 僅支援 Android

本 Fork 僅以 Android App 為目標。iOS 建置、瀏覽器應用程式、自架伺服器、Docker 部署及上游發佈/更新管道均不在本專案範圍內。

Android App ID 為 `dev.cmwang.mibandpulse.pe`，因此會與原版 MiBand Pulse 並列安裝，不會覆蓋或直接升級原版 App。

## 本機建置

需要 Node.js 24、Java 21、Android SDK 36 及對應的 SDK Platform / Build Tools。

```bash
npm ci
npm run build:mobile
npm run cap:sync:android -w @miband-pulse/mobile
cd packages/mobile/android
./gradlew assembleDebug
```

產生的 Debug APK 位於：

```
packages/mobile/android/app/build/outputs/apk/debug/app-debug.apk
```

### 持續使用的 Release 簽章（選用）

GitHub Actions 也可以產生正式簽章的 Release APK，但需要你自行建立並長期保管 Android 簽章金鑰。**只建立一次，妥善離線備份，切勿將 keystore 提交到 Git：**

```powershell
keytool -genkeypair -v -keystore miband-pulse-pe-release.jks -alias miband-pulse-pe -keyalg RSA -keysize 2048 -validity 10000
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$PWD\miband-pulse-pe-release.jks")) | Set-Clipboard
```

在儲存庫的 **Settings → Secrets and variables → Actions** 中新增以下四個 Repository secrets：

- `ANDROID_KEYSTORE_BASE64`：上方複製的 Base64 內容。
- `ANDROID_KEYSTORE_PASSWORD`：keystore 密碼。
- `ANDROID_KEY_ALIAS`：`miband-pulse-pe`（或建立時使用的別名）。
- `ANDROID_KEY_PASSWORD`：金鑰密碼。

設定完成後，CI 才會額外建置並上傳 `miband-pulse-pe-android-release-signed`。未來每次發佈都必須使用**同一份 keystore 和 alias**；遺失或更換金鑰後，已安裝的正式簽章版本將無法原位升級。未設定這些 Secrets 時，CI 只會產生用於測試的 Debug APK，不是長期發佈套件。

`privacy/android` 分支的 GitHub Actions 會執行單元測試、建置 Android APK、檢查統計傳輸標記是否進入安裝套件，並在 Android 模擬器中注入舊版明文 SQLite 測試資料庫；啟動 App 後確認資料庫已不再是明文 SQLite 檔案。

[查看 Android CI 與建置產物](https://github.com/sunslept/miband-pulse-pe/actions)

## 署名與授權

本專案修改自 [chiehmin/miband-pulse](https://github.com/chiehmin/miband-pulse)。

上游原作者版權：**Chieh-Min Wang（chiehmin）**。上游專案採用 **Creative Commons Attribution-NonCommercial-ShareAlike 4.0 International（CC BY-NC-SA 4.0）** 授權。本 Fork 保留原有署名與授權，修改內容也以相同授權發布；該授權不允許商業使用。

完整授權文字請參閱 [LICENSE](LICENSE)。本 Fork 是獨立的社群修改版本，並非小米官方 App，也不是上游專案的官方發佈版本。

指標公式與上游技術背景可參閱 [上游 Metrics & Algorithms Wiki](https://github.com/chiehmin/miband-pulse/wiki/Metrics-and-Algorithms)。
