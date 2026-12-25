# QuitSmoke 2.2.0（V4）构建与验证记录

验证日期：2026-12-25（Asia/Shanghai）。当前交付 **2.2.0**（versionCode 22000）：V4 交互/视觉重做、长期烟瘾模型修正、重新开始状态机修复。规格见 [V4_REDESIGN.md](V4_REDESIGN.md)；当前界面实拍见 `docs/screenshots-v4/`。本文末尾的 2.1.2 / V3.2 记录是历史，不代表当前主界面。

## V4.1 环境与最终构建

| 项目 | 实际使用 |
| --- | --- |
| 主机 / 系统 | Windows 11 amd64；模拟器 API 33 x86_64（WHPX，emulator 31.3.15） |
| JDK / Gradle | Temurin `17.0.21.1+2`；Gradle `8.11.1` |
| Android | compile/target 35，minSdk 26；AGP 8.7.3；Kotlin 2.0.21；Compose BOM 2024.10.01 |
| 应用 | applicationId `quitsmoke.canghai.space`，label `QuitSmoke`，versionName **2.2.0**，versionCode **22000**；RSA4096 release 签名 |
| 屏幕 | 默认 `1080×2280 @420dpi`；宽屏验收 `2400×1600 @420dpi`（约 914dp 宽），测后 `wm size reset` |

```text
gradle --no-daemon assembleDebug assembleRelease assembleDebugAndroidTest testDebugUnitTest lintDebug
BUILD SUCCESSFUL
JVM unit tests: 12/12 通过（BackupCodec 4 + BackupCrypto 4 + Formatting 4）
Lint: 0 errors, 45 warnings
Instrumentation: OK (11 tests) — 9 执行通过，2 可选跳过（seedRichDemo / scheduleNextMinute）
```

- 本地 release APK：`dist/QuitSmoke-2.2.0-release.apk`，**11,746,196 字节**，SHA-256 `7F25BC0B918978EC7BBBFFEC1E2BC194BFF7D988900B6B94BE88C78ACD3D6603`（dist 不入库）。
- `aapt dump badging`：`package: name='quitsmoke.canghai.space' versionCode='22000' versionName='2.2.0'`，label `QuitSmoke`。
- `apksigner verify --print-certs`：**Verifies**；Signer #1 SHA-256 `3bc3f27d4c9a9c464b55802017f1a2715819c45ffb5ade06d8f1944c88218fab`，DN `CN=quitsmoke.canghai.space`。

## V4.2 重新开始：3 条新增回归测试与旧用例

`RestartPlanInstrumentedTest`（仪器测试）：

1. `restartMovesRecordsAfterNewStartAndKeepsHistory`：active 在 `newStart=now-10s` 重新开始。验证旧尝试 `endTs=newStart`、新 active `startTs=newStart`；`newStart` 之后的烟瘾事件与今日 checkin 改挂新 session；`overview.anchor` 为新 session 内最后吸烟时间 `now-5s`（而非错误地停在 newStart）；`totalCravings=1` 保留。该用例在修复前会因 anchor 仍为 newStart 而失败。
2. `restartFromPlannedPlanStartsNowInsteadOfFailing`：未来出发的准备计划，在 now 重新开始。旧实现必然报错；新实现取消准备计划、开启 active=now；旧 session 状态 ended。
3. `restartRejectsFutureAndEarlierThanCurrentAttempt`：晚于 now / 早于当前 active 起点的 T 均失败，当前 active 状态不变。
4. 原 `plannedSessionAndRestartKeepHistory` 回归仍通过：准备中的计划不允许回填到过去的日期，必须用现在开始；active 的未来时间校验仍拒绝。
5. 此前 2.1.x 的 test 套件仍全绿（`OK (11 tests)` 包括 2 个既有可选跳过）。

状态机与实现细节见 [V4_REDESIGN.md](V4_REDESIGN.md) 第 5 节；实现位于 `data/QuitRepository.kt::restartQuitSession`。

## V4.3 最终 APK / 模拟器上的真实流程

- 最终 debug 构建安装 API 33 模拟器，清数据后完成两步引导 → Today 初始（累计无烟 / 刚刚起步 / 今天抽了吗 / 烟瘾卡）→「没抽」→ 今日无烟 + 5 秒撤销入口 → 中央「烟瘾来了」→ 强度 3、压力/焦虑 → 建议态两条小行动 →「缓过来了」→ 经历页（14 天圆点、1 天无烟、1 次扛过、记录少时不显示比例）→ 我的 → 更多工具 sheet → 无烟计划 → 重新开始 sheet → 确认 → 显示「第 2 次尝试」「新的尝试已经开始。过去的一切都还在。」与历史行。
- 本地最终 **release** APK 单独安装（先卸载 debug 与 test 包）：启动成功，`dumpsys package` 显示 versionName 2.2.0 / versionCode 22000；完成两步引导进入 Today（「累计无烟 / 刚刚起步 / 今天抽了吗」）。
- 最终 Journey 截图（`docs/screenshots-v4/05-journey.png`）已按「已知结果 ≥3 才显示比例」重新拍摄；1 条记录显示「— / 记录还少」。健康节点卡片使用 detail 字段（修复了标题与摘要重复）。
- 宽屏验收：`wm size 2400x1600`（约 914dp 宽）下，Journey 显示左侧 rail（今天/经历/我的 + 底部「烟瘾来了」）与居中可读宽度内容（≤760dp）；截图 `docs/screenshots-v4/wide-journey.png`。测后恢复 `1080×2280`。
- 全部 V4 截图是真实运行截屏，路径 `docs/screenshots-v4/01-today.png` … `09-restart.png`；没有合成设计稿。
- 主路径：V3→V4 的旧功能退入「我的 → 更多工具」：详细记录/日记、烟瘾分布、健康恢复地图、成长与心愿、桌面小工具、展示模式；旧路由 `change`/`growth` 归一化到 journey，`rescue` 归一化到 craving，旧小工具的 `change` intent 仍能落到新经历页。

## V4.4 V4 未重新逐项验证（不得声称）

- 旧「更多工具」的详细页面仍可进入、可编译；V4 没有重新做旧统计/健康地图旧布局/成长与心愿/5 类小工具/展示模式的逐项视觉或功能验收；它们沿用 V3.2 记录，V4 只重新验收入口与主导航退出。
- 提醒到点、通知权限/免打扰/厂商后台、午夜小工具 alarm 实际触发：本轮未等真实到点；本轮重新验证的是清除全部时取消提醒并清除 `last_notified_date`。
- 未做真实折叠屏/铰链避让；宽屏只在模拟器验证 rail 与居中宽度，未声称所有旧双栏页面在 V4 重新通过。
- 健康数据仍为 49 条内部草案、`pending_medical_review`；没有健康分/恢复百分比/L3 分位。真实用户长期效果与临床有效性未评估。

## V4.5 GitHub Actions 与自动 Release

- V4 代码与首版文档提交：`fefe9ef`（`feat: V4 quit-smoking redesign and restart plan fix`），已推送 `master`。
- Actions run **51807118869**：<https://github.com/canghai1234/QuitSmoke/actions/runs/51807118869>，`completed / success`（run_number 3）。工作流使用 `ubuntu-latest` + JDK17 + Android SDK 35，运行 `testDebugUnitTest`、`lintDebug`、`assembleRelease`、`apksigner verify --print-certs`（通过），并上传 artifact/Release。
- 自动 Release：**v2.2.0-build3**，<https://github.com/canghai1234/QuitSmoke/releases/tag/v2.2.0-build3>，发布于 2026-12-25T15:33:42Z。资产：
  - `QuitSmoke-2.2.0-build3.apk`，**11,746,176 字节**，SHA-256 `9a769415d4acd0ae91032f45f5d1ce626d69a982cb0d68da280f06ee62671c0e`；
  - `SHA256SUMS.txt`。
- 本地 release APK 与 CI APK hash/字节数不同属正常（重新构建 zip 时间戳）；两者同为 `quitsmoke.canghai.space` release key 签名。CI 的 apksigner 校验步骤已通过。
- 以后每次 push 到 master 仍会自动创建一个新 `v2.2.0-buildN` Release；仅文档提交使用 `[skip ci]` 时不会触发。

---

# 附录：QuitSmoke 2.1.2 / V3.2 历史验证记录（非当前 V4 界面）

验证日期：2026-12-25（Asia/Shanghai）。当前交付是 **2.1.2**：软件名改为 **QuitSmoke**，applicationId 改为 `quitsmoke.canghai.space`，并改用同名的 release 签名 key。2.1.1 的宽屏双栏、小工具每实例配置/午夜刷新/五类实机固定、展示模式 1.2 秒长按退出、引导页加密备份恢复、提醒事件限流均包含在本交付中（第 3 节为 2.1.1 的实测记录）。

## 1. 环境

| 项目 | 实际使用 |
| --- | --- |
| 主机 | Windows 11 amd64 |
| JDK | Eclipse Temurin `17.0.21.1+2`（工作区 `.toolchain/java`） |
| Gradle | `8.11.1`（`AuthOne/build/tooling/gradle-8.11.1`） |
| Android Gradle Plugin | `8.7.3`；Kotlin `2.0.21`；Compose BOM `2024.10.01` |
| SDK | 工作区 `.android-sdk`：Platform 35（platform-35_r02 解压）、Build-Tools 35.0.0、Platform-Tools 35 |
| 模拟器 | Android 13（API 33）`google_apis/x86_64` 系统镜像（x86_64-33_r17）；WHPX 加速；emulator `31.3.15.0`（D 盘已安装版本；37.4.5 在本机 WHPX 启动后退出，改用 31.3.15） |
| 屏幕 | 默认 `1080×2280 @420dpi` 竖屏；大屏测试 `1600×1200 @240dpi`（约 1067dp 宽）；测后用 `wm size reset; wm density reset` 还原 |
| 应用 | applicationId `quitsmoke.canghai.space`，label `QuitSmoke`，versionName `2.1.2`，versionCode `21200`，minSdk 26，target/compile 35；**release 签名**（keyAlias `quitsmoke.canghai.space`，RSA 4096，PKCS12） |

## 2. 最终构建结果

```text
gradle --no-daemon assembleRelease assembleDebug assembleDebugAndroidTest testDebugUnitTest lintDebug
BUILD SUCCESSFUL
```

| 检查 | 结果 |
| --- | --- |
| `assembleRelease`（签名） | 通过；APK Signature Scheme v2 验证通过，1 个 signer |
| `assembleDebug` | 通过（最终源码） |
| `assembleDebugAndroidTest` | 通过 |
| `testDebugUnitTest` | **12/12 通过**：BackupCodecTest 4、BackupCryptoTest 4、FormattingTest 4 |
| `lintDebug` | **0 errors，45 warnings**（新增警告主要来自小工具预览文案、Android 属性及旧提醒代码，不阻断） |
| 最终安装包 | `dist/QuitSmoke-2.1.2-release.apk`，**11,680,660 字节** |
| SHA-256 | `DF18CFBC80B6879597966210F998B2611F49150F8EF18FA92761A4C17CE8843B` |
| `aapt dump badging` | `package: name='quitsmoke.canghai.space' versionCode='21200' versionName='2.1.2'`；`application-label:'QuitSmoke'`；launchable-activity `com.quitsmook.app.MainActivity` |
| 签名证书 | `apksigner verify --print-certs`：v2 scheme true，Number of signers 1；DN `CN=quitsmoke.canghai.space, OU=QuitSmoke, O=quitsmoke.canghai.space, L=Shanghai, ST=Shanghai, C=CN`；证书 SHA-256 `3bc3f27d4c9a9c464b55802017f1a2715819c45ffb5ade06d8f1944c88218fab` |
| 已安装包核对 | `dumpsys package quitsmoke.canghai.space`：versionName 2.1.2 / versionCode 21200 / minSdk 26 / targetSdk 35 |

仪器测试（最终 APK）：

```text
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r quitsmoke.canghai.space.test/androidx.test.runner.AndroidJUnitRunner
=> Time: 0.721 / OK (8 tests)
```

8 项中 6 项执行通过，2 项可选（seedRichDemo、ReminderFixtureTest.scheduleNextMinute）报告 `-4` 跳过。旧 Qt 真实备份导入、旧数据校验、备份篡改检测仍通过。仪器测试会重置应用数据。由于 release/debug 签名不同，验证流程是先安装 release 做品牌/启动实测，再用 `adb uninstall` 卸载 release 后安装 debug+androidTest 运行仪器测试。

### 2.1 2.1.2 品牌与签名实测

- `strings.xml` 的 `app_name`、Manifest 的 5 个小工具 label、界面可见的「清息」品牌文字均改为 **QuitSmoke**（包括引导按钮「进入QuitSmoke」、小组件画廊、展示模式脚注、后台通知默认标题等）；旧包名/旧备份格式中的技术标识 `QuitSmook` 保留用于旧数据兼容。
- 在 API 33 模拟器上安装 `dist/QuitSmoke-2.1.2-release.apk` 成功；`am start -n quitsmoke.canghai.space/com.quitsmook.app.MainActivity` 启动并完成两步引导：页面显示「进入QuitSmoke」→ 进入 Today（显示日期与「从 12月25日 14:03 起」）；logcat 无 FATAL。截图保存在会话记录，未另加文档截图。
- 签名配置见 `app/build.gradle.kts`：`signingConfigs.create("release")` 读取 [keystore.properties](../keystore.properties)，`storeFile=signing/quitsmoke.canghai.space.jks`，`keyAlias=quitsmoke.canghai.space`，`buildTypes.release.signingConfig` 使用它。keystore 与口令随工程交付，请离线备份；丢失后无法以同一签名覆盖升级。
- 因为 applicationId 与签名均改变，旧 `com.quitsmook.app` 数据不共享：旧用户需在原应用导出备份，再在新包引导页或「我的 → 备份与恢复」导入；新包首次安装是空数据。

## 3. 2.1.1 新增项的实测

### 3.1 宽屏（≥840dp）双栏与状态保持

- 在 `1600×1200 @240dpi` 下，从主界面/路由打开：
  - **足迹**：左侧月历、右侧「当天记录」；两列独立滚动，显示图例和已选 25 日详情。截图 `docs/screenshots-v3/17-wide-footprints-calendar-detail.png`。
  - **健康恢复地图**：左侧可搜索/分组列表、右侧条目详情（时间、证据、来源、边界）；点选「心率和脉搏开始回落」后右侧显示完整详情。截图 `docs/screenshots-v3/18-wide-health-map-detail.png`。
  - **我的**：左侧计划/成长/陪伴/偏好/备份，右侧离线声明、版本与清空全部；截图 `docs/screenshots-v3/19-wide-me.png`。
  - 左侧 NavigationRail 持续存在；Display 展示模式为左右双栏（前一轮已验证）。
- **状态保持**：在健康地图宽屏下选中一个节点 → `wm size reset; wm density reset` 回到 `1080×2280`，界面仍在同一页且同一选中节点以底部 sheet 显示（`rememberSaveable` 的 selectedId 保留）。宽屏足迹的双栏与窄屏单列由同一状态源渲染。
- 未接入 WindowManager `FoldingFeature` 铰链物理避让；无真实折叠屏/平板设备。Today/Change 在宽屏仍是侧轨 + 单列，不是双栏。

### 3.2 小工具

- 在本轮新建的 API 33 AVD 默认 Launcher 上，通过「我的 → 桌面小工具 → 添加到桌面」实际固定 **全部 5 类**：
  - W1 静默计时（2×2）连续走秒；
  - W2 健康与收获（4×2，启动初期显示下一节点、进度、预计节省/少吸）；
  - W3 快捷行动（显示「烟瘾来了？先记一下。」与两按钮；Launcher 按可用网格放为 3×2）；
  - W4 成长激励（阶段、今日一小步、**现在的心愿/进度条**、下一阶段、固定鼓励句；首次验收实例为 4×3，之后 `targetCellHeight` 调回 2，未在最终文案变更后重新固定一个 4×2 实例）；
  - W5 烟瘾雷达（2×2，无数据时显示空态；已把过长空态标题缩短为「本周还没有烟瘾」并在最终源码中修正；截图 `docs/screenshots-v3/21-home-widgets.png`）。
- **每实例配置**：长按 W1 出现缩放手柄与右下角铅笔（重配置）→ 点铅笔打开 `WidgetConfigActivity`，标题显示「小工具设置 · 静默计时」；选择「浅色」→ 保存并应用 → 桌面该 W1 变为暖纸浅色背景/深色文字，其他小工具不受影响。截图 `docs/screenshots-v3/20-widget-light-theme.png`。`requestPinAppWidget` 在本机 Launcher 上不会自动弹出该配置页，但长按铅笔入口实测可用（`WidgetConfigActivity` 也已在清单注册，部分 Launcher 添加时会自动弹出）。
- **主题/隐私**：`applyTheme` 为 5 个布局设置浅色文本色、`widget_bg_light`，W3 另换 ghost 按钮背景。隐私模式逻辑：W2 隐藏金额/少吸、W4 隐藏今日小步、W5 隐藏具体场景；W4 心愿只显示进度不显示名称。隐私开关的每实例视觉组合未逐项验证。
- **午夜刷新**：`dumpsys alarm` 已看到 `RTC_WAKEUP ... tag=*walarm*:com.quitsmook.app.widget.MIDNIGHT_REFRESH`，时间对应当地次日 00:00（`setAndAllowWhileIdle`，不要求 exact-alarm 权限）。未实际等到午夜观察刷新。`WidgetUpdater.updateAll` 结束时重新排下一晚；事件、打开应用、手动刷新、系统 30min 周期仍会更新静态内容。
- 删除实例通过各 provider 的 `onDeleted` 清理 `WidgetConfigStore` 中的 `widget_<id>` 条目（代码复核，未逐实例删除验证）。
- W4 的 `targetCellHeight` 调回 2 后未再次实机固定；W5 的标题缩短后未再次固定。两者只影响显示尺寸/占位文本，最终 `assembleDebug` 与 `lint` 均通过。

### 3.3 展示模式：1.2 秒长按退出

- 以自定义 `pointerInput` 实现：按下后 1200ms 内抬手仅视为短按（Toast「按住 1.2 秒退出展示」，留在展示模式）；超过 1200ms 且仍按住则调用退出。
- 实测：进入展示 → 点屏幕显示「设置 / 长按退出」→ 短按「长按退出」后仍停留展示 → 再次点屏幕后长按 1.5 秒 → 返回 Today。
- 无障碍语义 onClick 仍提供「退出展示模式，显示确认」确认框；防误触设置项标签改为「防误触 · 长按 1.2 秒退出」。
- 未做折叠铰链检测或逐状态真机矩阵；Display 左右双栏在宽屏已验证（2.1.0/前次截图 `12-display.png`）。

### 3.4 引导页加密/旧明文恢复

- 在 2.1.1 实际安装包上：导出加密备份 `QuitSmook_20261225_134037.qxbackup`（口令 17 位）→ `pm clear` → 启动两步引导 → 点「已有旧版明文备份？从本地恢复」选择该加密文件 → 出现「输入备份口令」sheet → 输入正确口令 → 出现摘要（备份时间 2026年12月25日 13:40；打卡 0、烟瘾 0、心愿 0、健康感受 0、呼吸 0 条）→「覆盖并恢复」→ 进入 Today 且计划起点恢复为 13:36。
- 引导页旧版明文路径：先显示「导入旧版明文备份？」风险警示，确认后显示摘要，再确认恢复（代码与统一流程已接入；本轮未另外生成明文文件做一轮 UI 复测）。
- 错误口令路径沿用 2.1.0 的验证：错误口令/损坏/篡改保持原数据不变。

### 3.5 提醒事件

- 提醒页增加「成长阶段庆祝」开关（`notifyStage`，默认关），`QuitRepository.saveSettings` 允许该键。
- `notifyNow`：先检查 `last_notified_date == 今日`，同日不再发第二条；普通提醒若已打卡跳过；但周日回顾、里程碑/周年、心愿达成、成长阶段事件（开启时）在已打卡日仍可发，多个事件同一天仍只合并成一条；通知隐私模式保持隐藏具体内容。
- 阶段庆祝使用 `stageLastNotified` 基线，首次开启不会追发旧阶段；仅在成长峰值阶段上升时作为事件候选。已编译、Lint 通过、既有提醒夹具测试未回归（旧可选夹具为 `-4` 跳过）。**没有**等待真实通知到点做端到端验证。

## 4. 2.1.0 已实测且仍有效的核心流程

以下在上一轮 2.1.0（同一功能代码基础）于 API 33 模拟器实点并截图，仍保留在 `docs/screenshots-v3/`：

- 两步引导、Today「今天抽了吗？」、无烟签到、烟瘾来袭（强度 3、压力/焦虑）→建议态（默认关闭呼吸时不出现呼吸入口）→「还是抽了」2 支→`N+E` 说明→Today 总数 2 支与计时重锚。
- 足迹日历/烟瘾列表、烟瘾分布三段、改变成长树/今日小步/心愿入口、健康地图窄屏底部详情。
- 展示模式配置与全屏；加密备份导出、错误口令拒绝、正确口令摘要恢复；本地快照数 1→2。
- JVM 单测 12 项与仪器测试 `OK (8 tests)`；Lint 轮次 0 errors。

## 5. 未完成 / 未验证（不声称完成）

- **真实折叠屏/铰链**：无 WindowManager `FoldingFeature` 检测或分屏/铰链避让；Today/Change 宽屏单列，未做逐页双栏；仅宽屏与回缩状态在模拟器实测。
- **小工具**：W4 最终目标尺寸与 W5 文案修正后未再次固定；隐私模式每实例视觉组合、深浅主题在 W2–W5 的全组合、不同尺寸专门布局未逐项实测；午夜 Alarm 只确认已排程，未等到点；`requestPinAppWidget` 在本机 Launcher 不自动启动配置页（长按铅笔可用）。
- **提醒**：通知到点/免打扰/权限/厂商 ROM 后台未端到端复测；提醒页没有把「更多提醒」折叠成下拉（仍平铺）；阶段庆祝事件逻辑只经过编译与代码审查。
- **真机矩阵**：跨时区/夏令时、长时间后台、超大备份性能、不同 ROM、Google Play 等商店上传签名与公开分发流程仍未做。当前 APK 已用随工程交付的 `quitsmoke.canghai.space` release key 签名（不是商店上传凭据）。
- **参考分位**：L3 仍故意不上线（没有经审校的内置分位数据）。

## 6. 结论

2.1.2 在 2.1.1 功能补齐（宽屏双栏、全部 5 类小工具实机固定与每实例重配置、午夜 Alarm 排程、1.2 秒长按退出、引导页加密备份恢复、提醒事件开关与每日限流）之上，完成对外名称 **QuitSmoke**、applicationId `quitsmoke.canghai.space` 与同名 release 签名；`apksigner` 验证通过，新 applicationId 于 API 33 模拟器安装启动并完成引导。构建、12 项 JVM 单测、8 项仪器测试报告 `OK`、Lint 0 errors 均通过。第 5 节仍列出未验证边界，不应被理解为全部 P0 已逐项验收。

## 7. GitHub 仓库、Actions 自动构建与首次 Release

- 仓库：<https://github.com/canghai1234/QuitSmoke>（`master`）。工作流：[.github/workflows/android-release.yml](../.github/workflows/android-release.yml)。
- 首次自动运行：run `51798612759`，<https://github.com/canghai1234/QuitSmoke/actions/runs/51798612759>；状态 **success**（2026-12-25T14:19Z 排队，14:25:04Z 完成）。Job `160136336392` 的 13 个业务步骤全部成功：checkout、JDK 17、Android SDK 35、keystore 解码、版本读取、`testDebugUnitTest lintDebug`、`assembleRelease`、`apksigner verify --print-certs`、上传 workflow artifact、生成 tag/title、发布 Release。
- 首个自动 Release：**v2.1.2-build1**，<https://github.com/canghai1234/QuitSmoke/releases/tag/v2.1.2-build1>；资产 `QuitSmoke-2.1.2-build1.apk`（11,680,640 字节）与 `SHA256SUMS.txt`，Release 自动生成 notes。GitHub 构建的 APK SHA-256：`1ad1e6798ce4c3ae436cf31f982d85d0818ac49a68f1b1c67ac86cd06886031c`（与本地构建 APK 的 hash 不同属正常：zip 时间戳/重新构建导致；两者均由同一 `quitsmoke.canghai.space` release key 签名，workflow 的 apksigner verify 步骤已通过）。
- Actions 签名秘密已配置但不在仓库/日志：`QUITSMOKE_KEYSTORE_BASE64`、`QUITSMOKE_KEYSTORE_PASSWORD`（Repositories → Secrets and variables → Actions）。workflow 解码临时 keystore 并从 secret 写 `keystore.properties`；keyAlias 固定 `quitsmoke.canghai.space`。
- 触发规则：push `master`/`main`、push `v*` tag、手动 `workflow_dispatch`。分支/手动运行发布 `v<version>-build<run_number>`，tag 运行发布该 tag；每次运行都会执行单元测试 + Lint + 签名 Release，并上传 artifact 与 Release assets。文档提交后再次 push 预计会产生下一个 `v2.1.2-build2` Release；以 [releases/latest](https://github.com/canghai1234/QuitSmoke/releases/latest) 为准。
