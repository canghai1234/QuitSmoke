# 构建与验证记录

验证日期：2026-12-25（Asia/Shanghai）

## 1. 验证环境

| 项目 | 实际使用 |
| --- | --- |
| 主机 | Windows 11 amd64 |
| JDK | Eclipse Temurin `17.0.21.1+2` |
| Gradle | `8.11.1`（复用 `AuthOne/build/tooling/gradle-8.11.1`）与工程 wrapper `8.9` 均验证 |
| Android Gradle Plugin | `8.7.3` |
| Kotlin / Compose | Kotlin `2.0.21`；Compose BOM `2024.10.01`；Material 3 |
| Android SDK | Platform 35、Build-Tools 35.0.0、Platform-Tools |
| 设备 | Android 13（API 33）x86_64 官方默认系统镜像的模拟器，WHPX 加速，冷启动 |
| 屏幕 | `1080 × 2280`、`420 dpi`、竖屏；模拟器时区设为 `Asia/Shanghai` |
| 应用 | `com.quitsmook.app`，`2.0.0`（versionCode `20000`），minSdk `26`，target/compile `35` |

## 2. 构建产物

最终执行（Gradle 8.11.1）：

```text
gradle --no-daemon assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug
BUILD SUCCESSFUL
```

- Debug APK：`app/build/outputs/apk/debug/app-debug.apk`，大小 **18,012,653 字节**；交付副本为 [QingXi-2.0.0-debug.apk](../dist/QingXi-2.0.0-debug.apk)。
- SHA-256：`ad0efde5507ce022ee0333ecfaf6907afbcf5e5f2912d5add27d35713796139a`。
- 调试签名，仅用于试用与验收。
- Android Lint：**0 errors，23 warnings**（报告 `app/build/reports/lint-results-debug.html`）。警告主要是 API 31+ 的小组件 `targetCell*` 属性、RemoteViews 初始预览占位文字、竖屏锁定，以及 UI 模块化建议等，不影响构建与运行。
- 权限（`aapt dump permissions`）：`POST_NOTIFICATIONS`、`RECEIVE_BOOT_COMPLETED`，以及 AndroidX 自动生成的包内动态接收器权限；**没有 `INTERNET`、存储、定位、相机等权限**。
- Gradle wrapper：`.toolchain/gradle-8.9-bin.zip` 放入本地缓存后，`.\gradlew.bat --version` 返回 Gradle 8.9；`.\gradlew.bat --offline --no-daemon testDebugUnitTest` 返回 `BUILD SUCCESSFUL`，证明标准 wrapper 入口可用。

## 3. 自动化测试

### 3.1 JVM 单元测试：8 / 8 通过

| 测试类 | 用例数 | 覆盖 |
| --- | --- | --- |
| `BackupCodecTest` | 4 | 与 Qt `QJsonDocument::Compact` 一致的键排序/UTF-8/转义/数字格式、SHA-256 已知向量 |
| `FormattingTest` | 4 | 金额千分位、时长、数字时钟、星期与问候 |

结果文件：`app/build/test-results/testDebugUnitTest/TEST-*.xml`，0 failures / 0 errors。

### 3.2 设备仪器测试：OK (8 tests)

由于本机 Gradle 的 UTP 结果收集步骤报 `Failed to receive the UTP test results`，我改为**直接安装同一测试 APK 并用 `adb shell am instrument` 执行**。命令及结果：

```powershell
adb shell am instrument -w -r `
  com.quitsmook.app.test/androidx.test.runner.AndroidJUnitRunner
# OK (8 tests)
```

`QuitRepositoryInstrumentedTest` 的 **6 个用例全部通过**：

1. `onboardingCheckinAndCravingAccounting` — 引导、初始档案、首次评估徽章、快速打卡、烟瘾“吸烟 2 支”写入当天吸烟记录、烟瘾“抵抗成功”计入抵抗率、打卡总支数 5 与差额 3、超额校验与删除回滚。
2. `validationAndBreathingHealthFlows` — 输入校验、呼吸时长入统计、健康评分留空/保存/拒绝未来日期。
3. `goalAllocationFollowsCompletedFirstThenPriority` — 优先级 1 的心愿先获全额，剩余分配给下一顺位；未攒够不能完成；完成后计入 `reward` 徽章并排在 active 前面。
4. `backupRoundTripAndTamperDetection` — 覆盖式恢复、日记/健康/心愿/节省数据还原；篡改一个字符后的备份被 SHA-256 拒绝且原数据不变。
5. `plannedSessionAndRestartKeepHistory` — 未来起点进入准备期、初始金额为 0、重复引导/非法重启被拒绝。
6. `importsBackupExportedByOriginalQtCode` — **使用原 Qt 代码实际导出的备份**恢复，校验中文引号、斜杠、换行、标签 JSON、偏好键、时长、打卡心情、健康与心愿，再导出并核对九张业务表行数未被改写（徽章数因重新评估可合理增加）。

另外 2 个是可选夹具，未传 `-e seedDemo true` / `-e setupReminder true` 时由 `Assume` 跳过：

- `DemoDataSeederTest#seedRichDemo`（截图演示数据）
- `ReminderFixtureTest#scheduleNextMinute`（提醒端到端测试）

### 3.3 用原 Qt 代码生成的真实备份验证

为了不只是在“自己的编码器/解码器”之间自证，我用 Qt 5.12.3 `mingw73_64` 和 MinGW 7.3 把原项目的 `database.cpp`、`backupmanager.cpp` 原样编译成一个控制台夹具（只用于验证，不属于交付工程；相关临时工具目录已在验收后清理），写入含中文、引号、换行、斜杠、标签 JSON 的真实数据，并调用原 `BackupManager::save` 导出：

- 原 Qt 生成的 JSON：`app=QuitSmook`, `version=1`, `schema=1`，10 张表。
- 原 Qt 计算的 `sha256`：`9dbde148e21b591a9dd54f54a76f9852462c5b72c8ba1f83929a6985de627bef`。
- 独立 Python 对同样 `data` 做排序、紧凑 UTF-8 编码后计算 SHA-256，与原 Qt 的 `sha256` **完全一致**。
- 该真实备份已作为 `app/src/androidTest/assets/legacy-qt-backup.json` 纳入仪器测试，成功被 Android 原生 `QuitRepository.importBackup` 导入。

这直接验证了迁移最关键的一环：**旧版 Qt 导出 → 新版原生恢复**，而不是只验证新版自己的格式。

## 4. 真实界面 / 交互验证（API 33 模拟器）

### 4.1 首次启动与引导

- `adb shell pm clear com.quitsmook.app` 后启动，Android 12+ 启动画面（清息图标）→ 4 步引导封面。
- 通过 `adb shell input tap` 使用真实触控依次点击：开始我的无烟计划 → 起点（默认“就从现在开始”）→ 继续 → 继续 → 开启无烟生活。
- 每一步均能进入下一步，最终完成引导后直接呈现「今日」主页；日期、计划起点与当前时刻一致。
- 引导中日期/时间选择器、输入框与标签在模拟器上渲染正常（见 [引导四步截图](SCREENSHOTS.md#首次引导)）。

### 4.2 今日

- 演示数据主页显示：已坚持 6 天、时/分/秒实时递增（两次截图间从 `01时37分04秒` 前进到后续秒数）、下一节点「循环与肺功能」43%、预计节省约 `¥3,174`、少吸约 `2,539` 支、最近成就 25/60。
- 向下滚动后点击「今天无烟」，卡片即时变为「今天是无烟日」并显示「连续无烟打卡 6 天 · 累计记录 98 天」。再次进入应用该记录仍在。
- 顶栏问候语随设备时区/小时变化（UTC 时区显示“早上好”，切换 Asia/Shanghai 后显示“中午好”）。

### 4.3 足迹与打卡表单

- 「足迹」月历正确渲染：今天 12 月 25 日有描边，12 月 1–24 日中无烟为绿底绿点、吸烟为杏底橙点、漏打为空白；12 月 26–31 日灰显不可点。
- 点「记录今天」/已打卡后的「编辑这一天的记录」打开 Material 3 底部表单，渲染标题、今天无烟/有吸烟、心情五档、烟瘾强度五档、日记、保存与删除。
- 在表单中点心情「还不错」→「保存修改」，表单关闭，当日详情标题变为「这一天，选择了无烟」；未出现崩溃或状态错乱。
- 从首页切到足迹、再切回今日的状态互相一致（同一 ViewModel / SQLite 数据源）。

### 4.4 应对与呼吸

- 进入「应对」显示 3 种节律胶囊（默认舒缓 4·6）和圆点“慢下来 / 跟随圆点呼吸”。
- 点「开始呼吸练习」后圆点按呼吸阶段动画；约 4 秒后观察到“呼气 / 2 秒”，顶部“已陪自己 mm:ss”递增；按钮切换为「暂停」「结束并记录」。
- 点「暂停」后立即出现“继续练习”，计时停止在 00:08；再点「结束并记录」，练习保存（`breathing_sessions` 行数随后在备份统计中增加），界面回到「开始呼吸练习」。呼吸中/暂停/深色截图见 [截图页面](SCREENSHOTS.md#深色主题)。

### 4.5 主题与设置

- 设置 → 外观 → 点「深色」：整页立即切换为完整深色主题，状态栏/导航栏图标变为浅色；切换到「今日」「应对」「足迹」后保持一致。
- 再点「浅色」切回浅色；重新冷启动应用后，主题设置保持（存储于 SQLite `settings.themeMode`）。
- 设置页 Hero 显示当前计划与已坚持时间，各设置入口均可点；无引用缺失或崩溃。

### 4.6 系统提醒端到端

在真实设备模拟器上通过 UI 打开提醒开关并保存后，`dumpsys alarm` 中出现了：

```text
RTC_WAKEUP ... com.quitsmook.app
tag=*walarm*:com.quitsmook.app/.system.ReminderReceiver
```

随后用 `ReminderFixtureTest` 把提醒时间设置为下一个整分钟（13:18），测得：

- 13:17:57 设置并保存，`dumpsys alarm` 显示 `origWhen=2026-12-25 13:18:00.000`。
- 13:18:02.933 系统启动应用进程处理 `ReminderReceiver` 广播；`dumpsys notification --noredact` 出现 `NotificationRecord(pkg=com.quitsmook.app id=104 channel=daily)`，文本为「今天也照顾好自己。」（自定义文案、隐私模式关闭）。
- 随后 `dumpsys alarm` 自动重排下一次为 **2026-12-26 13:18:00**，符合“每天一次”的设定。
- 通知渠道 `daily` 名称为「每日提醒」；通知的 `contentIntent` 指向 MainActivity 且带 route，extra 逻辑已接入。
- 系统通知栏截图见 [reminder_notification.png](screenshots/reminder_notification.png)。

### 4.7 系统文件选择器导出

- 从「设置 → 备份与恢复」点「导出完整备份」，成功拉起系统 DocumentsUI 的保存页面；建议文件名形如 `QuitSmook_20261225_050627.json`，保存位置为 Downloads。
- 点 SAVE 后，`/sdcard/Download/` 出现 31,902 字节的 JSON 文件。
- 独立解析确认 `app=QuitSmook`, `version=1`, `schema=1`，`data` 恰有原版 10 张表；对 `data` 做独立 Python 规范 JSON 哈希与文件里的 `sha256` 一致。
- 导出 JSON 拉回本机保存在 `artifacts/exported-backup.json`（被 `.gitignore` 忽略）；应用内“从文件恢复”的读取/确认/仓库导入逻辑与仪器测试、旧备份导入测试共用同一代码路径，但系统文件选择器的**导入 UI 路径**本身未做自动化点击（见限制）。

## 5. 结论与诚实边界

### 已验证

- 原生工程可在当前工具链完整编译、打包 debug APK、安装到 Android 13 x86_64 模拟器并冷启动。
- JVM 8 个单测通过；6 个数据层仪器测试通过；真实 Qt 备份导入通过；Lint 0 errors。
- 4 步引导、今日、应对呼吸、足迹月历、打卡编辑/保存、主题切换、设置、提醒的调度/送达/重排、系统文件选择器导出 均通过实际模拟器操作验证。
- 所有 README 引用的截图均来自模拟器实拍（共 28 张，见 [SCREENSHOTS.md](SCREENSHOTS.md)）。

### 未验证 / 需真机验收

- **实体 Android 手机 / 厂商 ROM**：只用了官方 Android 13 x86_64 模拟器；小米/华为/OPPO/vivo 等后台管制、通知权限二次确认、自启动与准确送达未实测。
- **桌面小组件真实宿主**：三种 provider、RemoteViews 生成和更新入口已实现并随应用更新；但本次没有在系统 Launcher 上实际拖拽添加和逐按钮点击三种组件，尺寸/刷新节奏依赖启动器。需按 [MIGRATION.md](MIGRATION.md#6-逐项验收清单建议真机执行) 验收。
- **系统文件选择器导入 UI**：导出选择器已验证；导入仓库、文件读取与校验、真实 Qt 备份恢复已通过测试验证，但未在真机上完整点按“从文件恢复→DocumentsUI→选择→确认”流程。
- **Android 8–12、14–15 及平板/折叠屏**：只验证 API 33 手机竖屏；Activity 固定竖屏，折叠屏/横屏适配不在本次范围。
- **极大数据量与长时间后台**：只在约百条级演示数据上验证；原版的数万条数据、跨月/年边界性能未压测。
- **正式发布签名**：当前产物为 debug 签名，正式分发前应配置 release signing；仓库里没有包含任何生产密钥。

## 6. 可复现命令

```powershell
# 环境变量（路径按本机调整；本工作区可用 AuthOne 的 Gradle 或工程 wrapper）
$env:JAVA_HOME = "<JDK 17>"
$env:ANDROID_HOME = "<Android SDK containing platform 35 and build-tools 35.0.0>"

# 构建 + 单测 + lint
.\gradlew.bat assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug

# 安装并运行设备测试
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb install -r app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
adb shell am instrument -w -r com.quitsmook.app.test/androidx.test.runner.AndroidJUnitRunner

# 可选：写入截图/演示数据（会清空当前应用数据）
adb shell am instrument -w -r -e class com.quitsmook.app.data.DemoDataSeederTest#seedRichDemo `
  -e seedDemo true com.quitsmook.app.test/androidx.test.runner.AndroidJUnitRunner
```
