# Daymark Reminder (Android)

一款纯本地 Android 待办与月度复盘应用。没有账号、后端、云同步或网络权限。

## 已实现的范围

- 今日待办：新增、编辑、删除、完成；事项有自定义分类。
- 截止时间：通过 Android 系统时间选择器选择时分；日期固定为创建/编辑时的当天，不提供跨天日期。
- 跨日规则：未完成事项在 `dueDate < today` 时显示为“未完成”；不会复制到第二天。昨天未完成的记录会保留在原日期。
- 完成规则：只能在事项所属当天完成；过了当天后，历史未完成项不能补标为完成。
- 本地提醒：通过 `AlarmManager.setAndAllowWhileIdle` 创建本地提醒；无需联网。Android 13+ 需要允许通知。
- 历史：按月份查看所有、已完成、未完成明细，可按自定义分类过滤，并按分类分组。
- 统计：已完成、未完成数量、完成率；自定义分类的未完成数量；柱状图、圆环图、上月对比和增减百分比。
- 备份：通过 Android 文件选择器导出/导入 JSON。
- 数据库：SQLite，位于应用私有目录。

## 环比口径

- 查看当前月份时：本月 1 日到今天，与上月 1 日到对应日比较。若上月没有对应日，则使用上月最后一天。
- 查看历史月份时：所选整月与前一个完整月份比较。
- 当前月“未完成”包含当天仍在等待完成的事项，以及之前日期已经错过的事项。列表状态分别显示“待完成 / 已超时 / 未完成”。
- 上月数量为 0 时不计算百分比，显示“新增 N 项”；避免除以零。

## 更容易的 APK 获取方式

本工程已包含 GitHub Actions 云端 APK 构建工作流，详细步骤见 [HOW_TO_GET_APK.md](HOW_TO_GET_APK.md)。可以将源码放入自己的 GitHub **Private** 仓库，然后在 Actions 中运行 `Build Android APK`，从成功的运行记录下载 `DaymarkReminder-debug-apk`。也可以使用 Android Studio 在本机直接构建。

## 构建

要求：Android Studio、JDK 17、Android SDK Platform 36；首次构建需要联网下载 Gradle 和 AndroidX/Maven 依赖。

```bash
./gradlew assembleDebug
```

Windows：

```bat
gradlew.bat assembleDebug
```

成功后 APK 路径：

```text
app/build/outputs/apk/debug/app-debug.apk
```

设备最低版本：Android 8.0 / API 26。

## 当前构建与验证状态

本次制作环境没有 Android SDK、Gradle、ADB 或 Android 模拟器，且无法解析外网下载域名。因此无法在此环境生成 APK，也无法完成设备安装、页面交互、SQLite 持久化和真实通知的端到端验证。不要把本项目当前状态视为 APK 已验收。

已使用本机 Kotlin 编译器独立编译并运行 `ReminderDomainSelfTest`：24/24 项通过。测试只覆盖日期状态、跨日规则、月度窗口、分类统计和环比计算，不等同于 Android UI/数据库/通知运行测试。

## 提醒时效说明

提醒使用非精确的 idle-friendly 系统闹钟，不申请 Android 的“精确闹钟”特殊访问权限。系统省电策略可能导致通知晚于设定分钟到达；应用内截止时间和跨日状态仍以设备本地日期/时间计算。
