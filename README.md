# WalletDeck（卡包管理 · 纯离线 Android 原生应用）

专为 **小米 14（Android 14 / HyperOS，120Hz LTPO 高刷）** 打造的纯离线银行卡包管理应用，参考 Apple Wallet 叠放与 3D 翻转交互。

## 核心特性
- **100% 零网络权限**：`AndroidManifest.xml` 中彻底移除 `INTERNET`、`ACCESS_NETWORK_STATE`、`ACCESS_WIFI_STATE`，且关闭云备份 (`allowBackup="false"`)。
- **隐私安全隔离**：使用 Room 本地数据库存储卡片元数据；自定义卡面图经 Android Photo Picker 选取并自动按 **1.586:1** 居中裁剪，仅存储于应用私有目录 `context.filesDir/card_backgrounds/`。
- **生物识别 + 防截屏**：接入 `androidx.biometric:biometric`，支持指纹/面容解锁与后台切回自动锁定，内置 `FLAG_SECURE` 开关防止截屏与多任务预览泄露。
- **Apple Wallet 层叠交互 & 3D 翻转**：120Hz 弹性弹簧动画 (`spring()`)、点击置顶展开、下方滑出快捷操作栏（3D 翻转背面、编辑、排序、删除）；背面支持磁条阴影、敏感信息隐藏切换、账单/还款日、年费规则、返现权益备忘、绑定平台标签及一键拨打/复制客服电话。
- **SAF 加密换机备份**：使用 Storage Access Framework 导出/导入 **AES-256-GCM + PBKDF2** 加密 JSON 备份（内嵌自定义卡面 Base64 图片），无需任何存储权限。

---

## 本地编译打包 APK 说明

### 前置依赖
- **JDK 17**（例如 Eclipse Temurin 17 或 Android Studio 内置 JBR 17）
- **Android SDK 34**（`platforms;android-34` 与 `build-tools;34.0.0`）

### 方式一：Android Studio 直接打开（推荐）
1. 使用 Android Studio（Ladybug / Koala 及以上）打开 `WalletDeck` 目录。
2. 等待 Gradle 8.7 自动同步完成。
3. 点击菜单 **Build -> Build Bundle(s) / APK(s) -> Build APK(s)**，或连接小米 14（开启 USB 调试）直接运行。

### 方式二：命令行编译（macOS / Linux）
```bash
# 1. 确认已安装 JDK 17 与 Gradle（或通过 Android Studio 生成 gradlew）
export ANDROID_HOME="$HOME/Library/Android/sdk"

# 如果尚未生成 gradlew，可执行一次：
gradle wrapper --gradle-version 8.7

# 2. 编译 Debug APK
./gradlew assembleDebug

# 产物路径：
# app/build/outputs/apk/debug/app-debug.apk
```

### 验证 APK 零网络权限
```bash
"$ANDROID_HOME/build-tools/34.0.0/aapt2" dump permissions app/build/outputs/apk/debug/app-debug.apk
```
输出中仅包含 `android.permission.USE_BIOMETRIC` 等本地权限，绝不包含 `android.permission.INTERNET`。

### 方式三：GitHub Actions 自动云端打包
将本项目推送至 GitHub 仓库后，内置工作流 `.github/workflows/build-apk.yml` 会自动：
1. 使用 JDK 17 + Android SDK + Gradle 8.7 编译 `app-debug.apk`；
2. 自动运行 `aapt2 dump permissions` 审计零网络权限；
3. 在 Actions 页面输出可下载的 `WalletDeck-debug-apk` 安装包，传输至小米 14 离线安装即可。
