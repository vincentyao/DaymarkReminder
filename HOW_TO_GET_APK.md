# 如何拿到 Daymark Reminder APK

本工程现在附带 GitHub Actions 云端构建配置：`.github/workflows/build-apk.yml`。
构建产物是用于验收和安装测试的 debug APK，不是 Play Store 发布包。

## 方式 A：不在本机安装 Android SDK（推荐）

1. 解压 `DaymarkReminder-android-source.zip`。
2. 在 GitHub 创建一个 **Private** repository（例如 `daymark-reminder`）。不要选 Public。
3. 用 GitHub Desktop 登录 GitHub：<https://desktop.github.com/>。
4. 在 GitHub Desktop 选择 `File -> Add Local Repository...`，选择解压出来的 `DaymarkReminder` 文件夹。如果提示不是 Git 仓库，选择创建仓库。
5. 点击 `Publish repository`，确认仓库为 Private。
6. 打开 GitHub 仓库网页，进入 `Actions`。如果出现启用 Actions 的提示，点击启用。
7. 选择左侧 `Build Android APK` 工作流，点击 `Run workflow`。
8. 等待工作流运行结束。只有运行结果显示绿色成功，且 `Verify APK was produced` 与 `Upload installable debug APK` 两步通过，才算构建成功。
9. 打开这次成功的 workflow run 页面，在底部 `Artifacts` 下载 `DaymarkReminder-debug-apk`，解压后得到 `app-debug.apk`。
10. 把 APK 传到 Android 手机并安装。Android 可能要求允许当前文件管理器/浏览器“安装未知应用”。

注意：源码会上传到你自己的 GitHub 私有仓库；不要使用公开仓库。GitHub Actions 会在云端下载 Android SDK 和 Gradle 依赖。

## 方式 B：完全不上传源码，在 Mac 本机编译

1. 安装 Android Studio：<https://developer.android.com/studio>。
2. 解压源码 ZIP，在 Android Studio 选择 `Open`，打开 `DaymarkReminder` 文件夹。
3. 在 SDK Manager 安装 Android SDK Platform 36 和 Build-Tools 36.0.0；按提示接受 SDK licenses。
4. 等待 Gradle Sync 完成。若 Android Studio 询问 Gradle JDK，选择 JDK 17 或 Android Studio 自带的兼容 JDK。
5. 选择 `Build -> Build Bundle(s) / APK(s) -> Build APK(s)`。
6. APK 输出位置：`app/build/outputs/apk/debug/app-debug.apk`。

Android 官方说明：debug APK 在构建成功后已使用 debug key 签名，可直接安装到设备进行测试：<https://developer.android.com/build/building-cmdline>。

## 安装后验收

先不要把它当成正式完成版本。安装后按随附的 `TEST_REPORT.md` 的 Android 端用例逐项检查，并记录 PASS/FAIL。尤其要实际测试：

- 飞行模式下新增、编辑、查看历史和统计；
- 强制结束并重新打开 App 后，任务数据仍在；
- 把系统日期临时调到第二天，前一天未完成事项归为未完成且不复制到今天；
- 到达截止时间后能收到本地通知；
- 重启手机后当天未来的提醒仍然有效；
- JSON 导出后清空测试数据，再导入并核对记录；
- 图表数值和历史列表数量一致。

建议先用测试数据验收，不要先放入重要的个人待办。验收通过前请勿卸载应用或清除应用数据。
