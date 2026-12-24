# MyCanlendar

一个**只给自己用、本地优先**的 Android 日历应用。

整个 App 只有一个主页：月历和当天安排在同一个页面里。点击日期后，光标会直接落到快速输入框，输入标题即可记下当天的待办。

| 单页主页 | 有日程的日期 | 详细设置 |
|---|---|---|
| ![单页主页](docs/screenshots/home.png) | ![有日程的日期](docs/screenshots/home-marked.png) | ![详细设置](docs/screenshots/editor.png) |

## 第二版改动

- 移除“今天 / 日历”底部双页签，月历和当天安排合并到唯一的主页
- 点击月历中的日期：下方显示当天待办列表，并自动聚焦该日期的快速输入框
- 在快速输入框输入标题、点“保存”即可记录当天待办；需要完整设置时点“详细设置”
- 有待办的日期显示**浅色圆形背景 + 小圆点**；选中日期仍为主色实心圆
- 打开 App 默认选中今天，顶部保留“回到今天”

## 当前功能

- **单页主页**：月份标题、月历、选中日期、快速输入、当天待办列表
- **快速记录**：点击日期 → 自动聚焦输入框 → 输入标题 → 保存
- **详细设置**：快速输入框中的标题会带入完整表单，可设置时间、全天、重复和提醒
- **日程管理**：新建、编辑、删除；可在本地保存
- **全天日程**：支持单日和多日；默认在开始当天 09:00 提醒
- **重复日程**：每天、每周、每月、每年；可“永不结束”或“到指定日期”
- **重复日程的修改范围**：点击一次重复日程时，可选择“仅此次”或“整个系列”
- **多个提醒**：定时日程默认提前 15 分钟，可选准时、提前 5 / 15 / 30 / 60 分钟或自定义；全天日程默认当天 09:00
- **尽量准点的提醒**：AlarmManager 精确提醒；重启、时间或时区变化后重新安排
- **提醒滚动规划**：一次规划未来 90 天、最多 250 个提醒，WorkManager 每天刷新，保证“永不结束”的重复日程也能继续提醒
- **数据**：Room 本地数据库；开启 Android 系统自动备份；当前版本不联网

## 当前状态

版本 `0.2.0`：第二版的单页布局、点击日期快速记录和日期标记已完成，并在 Android 16 模拟器上验证。`0.1.0` 已由用户在 Android 16 真机上确认成功运行；`0.2.0` 尚未在真机上验证。

当前版本**不包含**：农历和节假日、系统日历同步、云同步、手动导入导出、搜索、桌面小组件、通知里的“稍后提醒”。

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

首次使用提醒时，在主页里的提示卡片中依次允许：

1. 通知
2. “闹钟和提醒”（精确提醒权限）

否则 App 仍可正常使用，但提醒可能不显示或被系统延迟。

## 使用说明

- **主页**：打开后默认选中今天，显示当前月份的月历和今天的安排。
- **切换月份**：左右滑动月历；会自动选中新月份的同号日期（当月没有该日则选月末）。“回到今天”跳回今天。
- **快速记录**：点击具体日期后，下方显示当天待办列表，并自动聚焦“记下 X 月 X 日的待办…”输入框；输入标题后点“保存”或按键盘完成键即可创建。新日程默认从下一个整点开始，持续 1 小时，提前 15 分钟提醒。
- **详细设置**：输入框中已经输入的标题会带入完整表单；也可以直接点“详细设置”打开空白的新建表单。
- **编辑**：点击任意待办卡片即可编辑。重复日程会先询问范围：
  - **仅此次**：只为这一次创建独立修改，其他重复日期不受影响
  - **整个系列**：修改原始重复系列；之前单独改过的日期保持独立
- **删除整个系列**：会同时删除原始系列和之前单独修改过的那些日期

## 项目结构

```text
app/src/main/java/com/meltyuki/mycanlendar/
├── data/          Room 实体、DAO、数据库、Repository
├── domain/        纯 Kotlin 的日程草稿、重复规则和提醒计划计算
├── reminders/     AlarmManager 调度、通知、开机/时间变化接收器、WorkManager
├── ui/            Compose 单页、ViewModel、编辑器、主题和文案格式
└── MainActivity.kt / MyCanlendarApplication.kt / AppContainer.kt

app/src/test/java/.../domain/   JVM 单元测试
app/schemas/                    Room 导出的数据库 schema
docs/decisions-mycanlendar.md   第一版需求与设计决策
docs/decisions-mycanlendar-v2.md 第二版决策记录
docs/verification/              验证命令、结果和截图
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
- `.\gradlew.bat assembleDebug`：生成 0.2.0 调试 APK
- Android 16（API 36）Pixel 7 模拟器：验证了唯一主页、点击日期自动聚焦、快速保存、浅色底 + 圆点标记、详细设置带入标题、月份滑动与回到今天、权限提示卡片，以及已有待办进入编辑器

完整需求与首轮验证见 [docs/decisions-mycanlendar.md](docs/decisions-mycanlendar.md)；第二版记录见 [docs/decisions-mycanlendar-v2.md](docs/decisions-mycanlendar-v2.md)；验证命令、结果和截图见 [docs/verification/2026-12-24.md](docs/verification/2026-12-24.md) 与 [docs/verification/2026-12-24-v2.md](docs/verification/2026-12-24-v2.md)。

0.2.0 尚未在物理 Android 16 手机上验证；系统自动备份的换机恢复和 WorkManager 的 24 小时周期任务也尚未实际演练。调试 APK 使用 Android 调试签名，正式长期使用前应配置自己的 release 签名密钥。

## 许可证

MIT，详见 [LICENSE](LICENSE)。
