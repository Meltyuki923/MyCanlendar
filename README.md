# MyCanlendar

一个**只给自己用、本地优先**的 Android 日历应用。

整个 App 只有一个主页：顶部显示当前选中日期，下方是月历和当天待办。单击日期查看当天；双击日期弹出“设置待办”小窗口。

| 单页主页 | 有待办的日期 | 左滑显示删除 |
|---|---|---|
| ![单页主页](docs/screenshots/home.png) | ![有待办的日期](docs/screenshots/home-marked.png) | ![左滑显示删除](docs/screenshots/swipe-delete.png) |

| 设置待办小窗口 | 详细设置（同一窗口展开） |
|---|---|
| ![设置待办小窗口](docs/screenshots/new-todo.png) | ![详细设置](docs/screenshots/editor.png) |

## 第二版改动

- 移除“今天 / 日历”底部页签，月历和当天安排合并到唯一主页
- 日期统一显示在顶部：例如 `2026年12月25日 星期五`；月历下方不再重复显示日期
- 月历只显示当前月份的日期，前后月份的位置留空
- 单击日期：只选中日期并显示当天待办
- 双击日期：弹出“设置待办”小窗口，日期使用被双击的那天
- 小窗口默认只有标题输入、“详细”和“保存”；不点“详细”直接保存，会创建**当天全天、无提醒**的待办
- 点“详细”后，在**同一个小窗口内**展开完整设置：全天、起止日期时间、重复、多个提醒
- 有待办的日期显示**浅色圆形背景 + 小圆点**；选中日期为主色实心圆
- 待办卡片左滑：露出“删除”；点击后普通待办先确认，重复待办选择“仅此次 / 整个系列”

## 当前功能

- **单页主页**：完整日期、当月月历、当天待办列表
- **设置待办小窗口**：标题、详细设置、保存
- **全天/定时待办**：支持单日和多日全天；定时日程支持起止日期时间
- **重复日程**：每天、每周、每月、每年；可“永不结束”或“到指定日期”
- **重复日程的修改范围**：点击一次重复日程时，可选择“仅此次”或“整个系列”
- **多个提醒**：定时日程默认提前 15 分钟，可选准时、提前 5 / 15 / 30 / 60 分钟或自定义；全天日程默认当天 09:00
- **尽量准点的提醒**：AlarmManager 精确提醒；重启、时间或时区变化后重新安排
- **提醒滚动规划**：一次规划未来 90 天、最多 250 个提醒，WorkManager 每天刷新，保证“永不结束”的重复日程也能继续提醒
- **数据**：Room 本地数据库；开启 Android 系统自动备份；当前版本不联网

## 当前状态

版本 `0.2.1`：根据真机使用反馈修正后的第二版已完成，并在 Android 16 模拟器上验证。`0.1.0` 已由用户在 Android 16 真机上确认成功运行；`0.2.x` 尚未在真机上验证。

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

- **单页主页**：打开时默认选中今天；顶部显示完整日期和当天待办数量。
- **切换月份**：左右滑动月历；会自动选中新月份的同号日期（当月没有该日则选月末）。“回到今天”跳回今天。
- **单击日期**：选中该日期，主页下方显示当天的待办。
- **双击日期**：弹出“设置待办”小窗口。填写标题后直接点“保存”，会保存为当天全天、无提醒的待办。
- **详细设置**：在“设置待办”小窗口点“详细”，同一窗口会展开全天、起止日期时间、重复和提醒设置；默认是“下一个整点开始、持续 1 小时、提前 15 分钟提醒”，可以逐项修改。已输入的标题会保留。
- **左滑删除**：向左滑动待办卡片，露出“删除”；点击后：
  - 普通待办：确认后删除
  - 重复待办：选择“仅此次 / 整个系列”后删除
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
├── ui/            Compose 单页、设置待办小窗口、完整编辑器、左滑删除、主题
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

- `.\gradlew.bat testDebugUnitTest`：26 个 JVM 单元测试
- `.\gradlew.bat lintDebug`：通过
- `.\gradlew.bat assembleDebug`：生成 0.2.1 调试 APK
- Android 16（API 36）Pixel 7 模拟器：验证了单页结构、隐藏前后月份日期、顶部日期统一、单击选中、双击小窗口、只填标题保存为无时间/无提醒的全天待办、点“详细”在同一窗口展开并保存定时带提醒待办、左滑显示删除并确认、重复待办删除范围选择、权限提示

完整需求与首轮验证见 [docs/decisions-mycanlendar.md](docs/decisions-mycanlendar.md)；第二版记录见 [docs/decisions-mycanlendar-v2.md](docs/decisions-mycanlendar-v2.md)；验证命令、结果和截图见 [docs/verification/2026-12-24.md](docs/verification/2026-12-24.md) 与 [docs/verification/2026-12-24-v2.md](docs/verification/2026-12-24-v2.md)。

0.2.x 尚未在物理 Android 16 手机上验证；系统自动备份的换机恢复和 WorkManager 的 24 小时周期任务也尚未实际演练。调试 APK 使用 Android 调试签名，正式长期使用前应配置自己的 release 签名密钥。

## 许可证

MIT，详见 [LICENSE](LICENSE)。
