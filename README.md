# MyCanlendar

一个**只给自己用、本地优先**的 Android 日历应用。

核心体验很简单：打开就看到今天的安排；点一下“＋”，输入标题就能快速记一条日程。

| 今天 | 日历 | 新建日程 |
|---|---|---|
| ![今天页](docs/screenshots/today.png) | ![日历页](docs/screenshots/calendar.png) | ![新建日程](docs/screenshots/editor.png) |

## 当前功能

- **今天优先首屏**：今天日期、今日安排、明显的“记一条日程”按钮
- **月历**：周一开始，可左右滑动月份，点击日期查看当天安排；有日程的日期带圆点
- **日程管理**：新建、编辑、删除；可在本地保存
- **全天日程**：支持单日和多日；默认在开始当天 09:00 提醒
- **重复日程**：每天、每周、每月、每年；可“永不结束”或“到指定日期”
- **重复日程的修改范围**：点击一次重复日程时，可选择“仅此次”或“整个系列”
- **多个提醒**：定时日程默认提前 15 分钟，可选准时、提前 5 / 15 / 30 / 60 分钟或自定义；全天日程默认当天 09:00
- **尽量准点的提醒**：AlarmManager 精确提醒；重启、时间或时区变化后重新安排
- **提醒滚动规划**：一次规划未来 90 天、最多 250 个提醒，WorkManager 每天刷新，保证“永不结束”的重复日程也能继续提醒
- **数据**：Room 本地数据库；开启 Android 系统自动备份；第一版不联网

## 当前状态

版本 `0.1.0`，第一版 MVP 已实现，已在 Android 16 模拟器上完成一轮功能验证；用户随后确认已在 Android 16 真机上成功运行。

第一版**不包含**：农历和节假日、系统日历同步、云同步、手动导入导出、搜索、桌面小组件、通知里的“稍后提醒”。

## 环境要求

- JDK 17
- Android SDK Platform 36、Build-Tools 36.0.0
- 项目自带 Gradle Wrapper，不需要单独安装 Gradle
- 目标设备：Android 16（`minSdk = 36`，`targetSdk = 36`）

在另一台电脑上克隆后，创建不提交的 `local.properties`，指向本机 Android SDK：

```properties
sdk.dir=C\:\\Android\\Sdk
```

## 构建与检查

Windows PowerShell：

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
```

调试 APK 输出：

```text
app/build/outputs/apk/debug/app-debug.apk
```

安装到已连接的设备或模拟器：

```powershell
adb install -r .\app\build\outputs\apk\debug\app-debug.apk
```

首次使用提醒时，在“今天”页的提示卡片里依次允许：

1. 通知
2. “闹钟和提醒”（精确提醒权限）

否则 App 仍可正常使用，但提醒可能不显示或被系统延迟。

## 使用说明

- **今天**：打开后直接查看今天的安排；点“记一条日程”快速新建。
- **日历**：左右滑动切换月份，点击日期查看当天安排；点“回到今天”跳回今天。
- **编辑**：点击任意日程即可编辑。重复日程会先询问范围：
  - **仅此次**：只为这一次创建独立修改，其他重复日期不受影响
  - **整个系列**：修改原始重复系列；之前单独改过的日期保持独立
- **删除整个系列**：会同时删除原始系列和之前单独修改过的那些日期

## 项目结构

```text
app/src/main/java/com/meltyuki/mycanlendar/
├── data/          Room 实体、DAO、数据库、Repository
├── domain/        纯 Kotlin 的日程草稿、重复规则和提醒计划计算
├── reminders/     AlarmManager 调度、通知、开机/时间变化接收器、WorkManager
├── ui/            Compose 页面、ViewModel、主题和文案格式
└── MainActivity.kt / MyCanlendarApplication.kt / AppContainer.kt

app/src/test/java/.../domain/   JVM 单元测试
app/schemas/                    Room 导出的数据库 schema
docs/decisions-mycanlendar.md   需求与设计决策记录
```

推荐先读 [AGENTS.md](AGENTS.md)，了解修改这个项目时必须遵守的规则。

## 数据与时间规则

- 定时日程保存为 UTC 时间戳；全天日程保存为本地日期（`epochDay`，结束日期包含当天）。
- 重复日程按设备当前时区的本地钟表时间展开；例如每天 09:00 在夏令时切换后仍然是 09:00。
- “每月 31 日”在只有 30 天的月份自动跳过；“每年 2 月 29 日”在非闰年自动跳过。
- 提醒和编辑异常按 `eventId + occurrenceDateEpochDay` 定位单次重复实例。
- 修改重复日程的“仅此次”会创建一个独立事件，并把原始重复实例加入例外表；删除整个系列会一起清理这些独立事件。
- 提醒计划只计算未来 90 天内的触发；每日 WorkManager 和 App 恢复前台时都会重新计算。

## 验证

当前已运行：

- `.\gradlew.bat testDebugUnitTest`：25 个 JVM 单元测试
- `.\gradlew.bat lintDebug`：通过
- `.\gradlew.bat assembleDebug`：生成调试 APK
- Android 16（API 36）Pixel 7 模拟器：已安装并验证新建/编辑/删除、重复日程的“仅此次 / 整个系列”、全天多日日程、多个提醒、权限引导、定时通知、强制停止后的数据持久化，以及重启后的提醒恢复

已在 Android 16 物理手机上成功运行（2026-12-24 用户确认）。尚未在真机上逐项复验全部流程，也尚未实际演练系统自动备份的换机恢复和 WorkManager 的 24 小时周期任务。调试 APK 使用 Android 调试签名，正式长期使用前应配置自己的 release 签名密钥。

完整需求与首轮验证见 [docs/decisions-mycanlendar.md](docs/decisions-mycanlendar.md)；最近一次复验的命令、结果和截图见 [docs/verification/2026-12-24.md](docs/verification/2026-12-24.md)。

## 许可证

MIT，详见 [LICENSE](LICENSE)。
