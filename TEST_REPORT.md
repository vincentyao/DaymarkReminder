# Daymark Reminder — 自测报告

日期：2026-12-24  
应用版本：1.0.0 (source project; APK not built in this environment)

## A. 已执行的自动化逻辑测试

执行方式：

```bash
kotlinc app/src/main/java/com/daymark/reminder/domain/ReminderDomain.kt \
  app/src/test/java/com/daymark/reminder/domain/ReminderDomainSelfTest.kt \
  -include-runtime -d /tmp/reminder-domain-tests.jar
java -jar /tmp/reminder-domain-tests.jar
```

结果：**24 / 24 PASS**。

| ID | 测试用例 | 结果 |
|---|---|---|
| DOM-01 | 当天新建事项初始状态为待完成 | PASS |
| DOM-02 | 截止时间已经过去，但当天尚未结束，仍不算跨日未完成 | PASS |
| DOM-03 | 日期进入第二天后，昨天未完成事项变为未完成 | PASS |
| DOM-04 | 已完成事项跨日后仍保持已完成 | PASS |
| DOM-05 | 不能在事项所属日期之后补完成 | PASS |
| DOM-06 | 可以在事项所属当天标记完成 | PASS |
| DOM-07 | 跨日不创建第二天的重复事项 | PASS |
| DOM-08 | 当前月统计包含当天仍待完成的事项 | PASS |
| DOM-09 | 未完成事项按用户输入的分类汇总 | PASS |
| DOM-10 | 已完成与未完成数量正确分离 | PASS |
| DOM-11 | 当前月环比按上月相同日序范围比较 | PASS |
| DOM-12 | 上月天数不足时，比较窗口截到上月最后一天 | PASS |
| DOM-13 | 查看历史月份时，按两个完整月份比较 | PASS |
| DOM-14 | 完成数量增加百分比计算正确（75 → 86） | PASS |
| DOM-15 | 未完成数量减少百分比计算正确（18 → 14） | PASS |
| DOM-16 | 上月数量为 0 时不发生除零 | PASS |
| DOM-17 | 空白事项名称和分类被拒绝 | PASS |
| DOM-18 | 事项名称超过 120 字符被拒绝 | PASS |
| DOM-19 | 分类超过 40 字符被拒绝 | PASS |
| DOM-20 | 空月份总数和完成率为 0 | PASS |
| DOM-21 | 月末当天创建事项会被计入当月 | PASS |
| DOM-22 | 当前日期之后的事项不进入本月实时统计 | PASS |
| DOM-23 | 已完成事项不会进入未完成分类统计 | PASS |
| DOM-24 | 当天 23:59 仍未跨日时，事项状态仍为待完成 | PASS |

## B. 已执行的静态检查

| ID | 检查项 | 结果 |
|---|---|---|
| STA-01 | 必需的 Android 工程文件均存在 | PASS |
| STA-02 | Manifest 与 drawable/style XML 均可解析 | PASS |
| STA-03 | Manifest 不声明 INTERNET 权限 | PASS |
| STA-04 | 通知权限与开机后重设提醒权限声明存在 | PASS |
| STA-05 | Gradle bootstrap 与测试 shell 脚本通过 `sh -n` | PASS |
| STA-06 | 应用 SDK 配置与主要业务逻辑代码标记存在 | PASS |

## C. Android 端验收测试（未执行）

以下测试必须在成功构建 APK 并安装到 Android 设备/模拟器后执行。当前环境缺少 Android SDK、ADB、模拟器和可用的 Gradle 下载网络，所以这些项目均不能标记为通过。

| ID | Android 端测试用例 | 结果 | 未验证原因 |
|---|---|---|---|
| AND-01 | APK 可成功构建、签名并安装 | NOT RUN | 没有 Android SDK / Gradle |
| AND-02 | 飞行模式下可启动和使用全部核心功能 | NOT RUN | 没有 APK / 设备 |
| AND-03 | 新增待办并重启应用，数据仍存在 | NOT RUN | SQLite Android 集成未执行 |
| AND-04 | 编辑标题、分类和截止时间后保存正确 | NOT RUN | UI 交互未执行 |
| AND-05 | 时间选择器不允许选择其他日期 | NOT RUN | UI 交互未执行 |
| AND-06 | 完成事项后首页和月报同步更新 | NOT RUN | UI + 数据库联调未执行 |
| AND-07 | 跨日后历史记录显示未完成且不生成次日副本 | NOT RUN | 设备日期切换未执行 |
| AND-08 | 历史页月份切换、状态过滤和分类过滤正常 | NOT RUN | UI 交互未执行 |
| AND-09 | 柱状图数量与上月/本月统计一致 | NOT RUN | UI 渲染未执行 |
| AND-10 | 圆环图比例与已完成/未完成数量一致 | NOT RUN | UI 渲染未执行 |
| AND-11 | 导出 JSON 后可重新导入恢复数据 | NOT RUN | SAF 文件操作未执行 |
| AND-12 | 截止时间到达后收到本地通知 | NOT RUN | 通知/AlarmManager 未执行 |
| AND-13 | 重启手机后当天未来提醒会重新注册 | NOT RUN | BootReceiver 未执行 |
| AND-14 | Android 13+ 拒绝通知权限时应用仍可正常记事 | NOT RUN | 权限交互未执行 |

## D. 构建尝试记录

执行 `./gradlew assembleDebug`。结果：**BLOCKED / 未构建**；当前容器在访问 `services.gradle.org` 时 DNS 解析失败（`Could not resolve host`），并且本身没有 Android SDK、ADB 或模拟器。没有生成 `app-debug.apk`。

## 验收结论

**未达到“全部通过才算完成”的标准。**

当前仅能确认核心业务逻辑测试 24/24 通过。Android 工程源码已生成，但 APK 构建和所有 Android 端测试尚未完成。当前不能声明项目完成，也不能提供一个真实可安装的 APK。
