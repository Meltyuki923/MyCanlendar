# AGENTS.md

## 项目定位

MyCanlendar 是一个只给作者本人使用的本地优先 Android 日历应用。核心体验是：
打开就看到月历与今天的安排；单击日期查看当天待办，双击日期在“设置待办”小窗口中快速记录。

完整需求、取舍以及版本边界见 [第一版决策记录](docs/decisions-mycanlendar.md) 和 [第二版决策记录](docs/decisions-mycanlendar-v2.md)。
改功能前先读它；`README.md` 面向使用者，本文件面向修改代码的代理和开发者。

## 技术栈与范围

- Kotlin 2.3、Jetpack Compose、Material 3、Room、ViewModel
- Kizitonwose Calendar Compose 负责月历网格
- AlarmManager + BroadcastReceiver + WorkManager 负责提醒
- Android 16 专用：`minSdk = 36`，`targetSdk = 36`，JDK 17
- 第一版不接入网络、系统日历、云同步、搜索、小组件、农历或节假日
- 项目是 MIT；不要复制 GPL 等不兼容许可证的代码进仓库

## 常用命令

在项目根目录运行，始终使用 Gradle Wrapper：

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
```

- SDK 路径在未提交的 `local.properties` 中配置；不要把该文件提交到 Git。
- 构建/测试结果要以实际命令输出为准；没有运行过的检查必须明确说“未验证”。
- 调试 APK 在 `app/build/outputs/apk/debug/app-debug.apk`，不要提交构建产物。

## 目录职责

- `domain/`：纯 JVM 逻辑（草稿、重复规则、提醒计划），**不要引入 Android API**，以便 JVM 测试。
- `data/`：Room entities、DAO、数据库和 `EventRepository`。所有写操作通过 Repository。
- `reminders/`：AlarmManager、PendingIntent、通知、系统广播接收器和 WorkManager。
- `ui/`：Compose 页面、ViewModel、主题、日期格式化。不要直接在 Composable 里写数据库。
- `app/schemas/`：Room 导出的 JSON schema，数据库变更时随之更新并提交。

## 日历与数据的不变规则

- 定时日程存 UTC epoch millis；全天日程存 `epochDay`，`endDate` 是**包含**的。
- 重复规则：每天、每周、每月、每年；只支持“永不结束”或“截止日期（包含）”。
- 重复实例的定位键是 `eventId + occurrenceDateEpochDay`；例外表存被跳过的实例。
- “仅此次”编辑：向例外表添加该实例，并新建一个 `recurrenceType = NONE`、`seriesId = 原系列 id` 的独立事件。
- “整个系列”编辑：更新原事件和它的提醒；之前创建的独立覆盖实例保留。
- “删除整个系列”：删除原事件及所有 `seriesId` 指向它的覆盖事件；不要留下孤儿。
- 每月不存在的日期（如 2 月 31 日）跳过，不做月末钳制；2 月 29 日只在闰年出现。
- `RecurrenceEngine` 与 `ReminderPlanBuilder` 是核心纯函数；改重复或提醒逻辑必须补单元测试。
- 定时提醒：相对开始时间提前分钟数；全天提醒：相对开始日期的天数 + 当天分钟数（默认 540 = 09:00）。
- 提醒计划：默认未来 90 天、最多 250 个 alarm、按触发时间排序；WorkManager 每天刷新，系统广播和 App 恢复时重排。
- Room 数据库升级必须增加版本、写 migration，并保留/更新 schema；禁止用破坏性重建替代迁移。

## UI 行为约定

- 整个 App 只有一个主页，没有底部“今天 / 日历”页签，也没有单独的“今天”页面。
- 主页从上到下：两行日期头与“回到今天”、周标题、月历、提醒权限提示（如缺权限）、当天待办列表；**不要**把快速输入框或 FAB 常驻在主页面。
- 顶部只显示一次日期：第一行是 `formatPickerDate(selectedDate)`（如 `2026年12月25日`），第二行同一行依次是 `formatWeekday(selectedDate)`（如 `星期五`）和当天数量；不要再保留月历下面的日期头，也不要显示 `MyCanlendar` 小标签。
- 打开时默认选中今天；滑到其他月份时自动选择该月同号日期（不存在则月末）。
- 月历只显示当前月份日期；前后月份的 cell 留空、不可点击（`MonthDay` 对非 `MonthDate` 返回空 Box）。
- **单击**日期：只选中该日期并在下方显示当天待办，不打开任何弹窗、不聚焦输入框。
- **双击**日期：选中该日期并弹出 `NewTodoDialog` 小窗口。必须用 `combinedClickable(onClick, onDoubleClick)`；不要用普通 clickable 再自行判断双击。
- `NewTodoDialog` 收起状态：标题输入（“填写标题”）、取消、保存；“详细”必须放在窗口**右上角**（与“设置待办”标题同一行），底部只留取消/保存。直接保存只填标题时，使用 `newSimpleTodoDraft(date, title)`：单日全天、**无时间、无提醒**。
- 点右上角“详细”：选项在**同一个小窗口内**展开（不是跳转到整页），按钮文字变成“收起”，可折叠回只有标题的状态。标题保留；收起只隐藏详细区，不丢弃已填的详细设置（用独立的 `detailsExpanded` 控制显示，`details` 状态保留）。
- 展开详细时用 `newDetailedTodoDraft(date, now, title)` 初始化：时间仍是下一个整点开始、持续 1 小时，但**提醒列表必须为空**（不默认“提前 15 分钟”）；切到“全天”时若原本没有提醒也必须保持空。需要时用户可以手动“添加提醒”；编辑已有待办时保留原有提醒。
- 编辑已有待办的 `EventEditorScreen` 必须允许系统返回键：`DialogProperties(dismissOnBackPress = true)`；返回直接放弃未保存修改并回到主页。嵌套的日期/时间/提醒选择框应先由各自弹窗消费返回键，不能同时关闭编辑页。
- 左滑待办卡片：用 `SwipeToDeleteEventCard` 露出右侧“删除”按钮，点按钮才请求删除。普通待办显示确认框；重复待办显示“仅此次 / 整个系列 / 取消”。确认/范围选择由 `MyCanlendarApp` 的 `pendingDelete` 流程统一处理。
- 有待办的日期显示浅色圆形背景 + 小圆点；今天未选中时为主色描边；选中日期为主色实心圆。
- 所有重复日程点击先弹出“仅此次 / 整个系列”选择；单次日程直接进编辑。
- 用户可见文字放在 `res/values/strings.xml`；不要在 Composable 中硬编码新的界面文案。
- 主题跟随系统深浅色，支持 Android 12+ 动态取色；继续使用 Material 3。

## 权限与隐私

- 只声明需要的权限：通知、精确提醒、开机广播。
- 通知权限和“闹钟和提醒”权限由首页提示卡片引导；不要把权限拒绝当成崩溃处理。
- 本地数据保存在 Room 的 `mycanlendar.db`；系统自动备份只包含数据库。
- 不添加网络权限、统计、广告或远程同步，除非用户明确同意。
- 不提交 Token、签名文件、`keystore.properties`、`local.properties`、日志或 APK。

## 完成标准与工作方式

- 修改前先读相关代码和决策记录；保持改动聚焦，不顺手重构无关模块。
- 完成后至少运行受影响的单元测试；提交前运行 `testDebugUnitTest` 和 `lintDebug`，必要时运行 `assembleDebug`。
- 新逻辑优先提取成 `domain/` 的纯函数并写 JVM 测试；不要为让测试通过而削弱断言。
- 涉及数据库、通知、权限或重复日程的改动要在模拟器/真机上手动走关键流程；未验证就明确说明。
- 不声称做过没做过的验证；最终汇报写清修改、命令结果、已知限制和后续步骤。
- Git：`main` 保持可构建；提交信息用 Conventional Commits；不强制推送、不改写已共享历史。
- 改动后同步更新文档：
  - 构建/命令/环境 → 本文件与 README
  - 数据模型或重复/提醒规则 → 本文件、迁移、测试、schema
  - 用户可见功能 → README，并视需要更新决策记录
  - 新限制或已知问题 → README 或本文件

## 当前验证状态

- JVM 单元测试覆盖重复日期、例外、全天范围、夏令时、提醒计划和草稿验证。
- `lintDebug` 已通过；详细警告可在 `app/build/reports/lint-results-debug.html` 查阅。
- 2026-12-24 已在 Android 16（API 36）Pixel 7 模拟器上验证：快速新建、月历滑动、回到今天、重复日程的仅此次/整个系列、全天多日、多个提醒、自定义提醒、权限引导、定时通知、强停持久化和重启后提醒恢复。
- 2026-12-24 用户确认已在 Android 16 真机上成功运行 0.1.0 App。
- 2026-12-24 已在同一 Android 16 模拟器上验证 0.2.1：单页布局、隐藏前后月份、顶部统一日期、单击选中、双击设置待办小窗口、只填标题保存为全天无提醒、详细设置同窗口展开并保存定时带提醒、左滑显示删除、普通/重复待办删除确认、权限提示。
- 2026-12-24 已在同一 Android 16 模拟器上验证 0.2.2：两行日期头、详细入口右上角与“收起”、详细默认无提醒、切到全天无提醒、手动添加提醒、编辑保留原有提醒、编辑页系统返回键（含未保存修改丢弃、嵌套选择器逐层返回）。
- 0.2.x 尚未在真机上验证；系统自动备份恢复与 WorkManager 24 小时周期实际触发也尚未演练。详细结果见决策记录与验证报告。

## 防复发检查表

| 规则 | 由什么拦住 |
|---|---|
| 主页不出现常驻快速输入区；单击只选中，双击才打开 `NewTodoDialog` | 旧 `TodayScreen` / `MonthScreen` / 快速输入代码已删除，`CalendarHomeScreen` 是唯一入口；`MonthDay` 用 `combinedClickable`；本文件 UI 约定 + 模拟器截图 |
| 只填标题的保存结果必须是无时间、无提醒的单日全天待办 | `newSimpleTodoDraft` 是唯一入口；`EventDraftTest.simpleTodoDraftIsSingleDayAllDayWithoutReminder` + 模拟器数据库查询 |
| 新建待办默认无提醒（含全天切换）；详细在右上角且可收起 | `newDetailedTodoDraft` 唯一入口 + `EventDraftTest.detailedTodoDraftKeepsTimedDefaultsButStartsWithNoReminder` + `NewTodoDialog` 的 `detailsExpanded`/`收起`；模拟器 UI 与数据库查询 |
| 编辑已有待办时系统返回键可返回，直接丢弃未保存修改 | `EventEditorScreen` 的 `dismissOnBackPress = true`；模拟器逐层返回与未保存修改丢弃复验 |
| 左滑不能直接删除；必须点删除再由用户确认（重复日程先选范围） | `SwipeToDeleteEventCard` 只回调 `onDeleteRequest`；`MyCanlendarApp.pendingDelete` 统一弹窗；模拟器复验（暂未自动化） |
| 月历不能显示前后月份日期 | `MonthDay` 对非 `MonthDate` 直接返回空 Box；模拟器截图（暂未自动化） |
