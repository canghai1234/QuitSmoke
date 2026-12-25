# QuitSmoke 2.2.0 — 把戒烟支持放回「今天」

纯离线的 Android 原生戒烟应用（Kotlin + Jetpack Compose + Material 3）。原 Qt 工程 `C:\Qt\Project\QuitSmook` 保持不变；本工作区是独立 Android 工程。软件名 **QuitSmoke**，applicationId `quitsmoke.canghai.space`，源码 namespace 与旧备份兼容标识仍为 `com.quitsmook.app` / `QuitSmook`。

> **当前交付：2.2.0（versionCode 22000），V4 交互与视觉重做。**
> 规格见 [docs/V4_REDESIGN.md](docs/V4_REDESIGN.md)。上一版 V3.2 设计文档、截图与验证记录只作为历史保留，不再代表当前界面。测试过程与限制见 [docs/VERIFICATION.md](docs/VERIFICATION.md)。

## 为什么重做

- **烟瘾不是只在头几天。** 前几周戒断反应可能更密，但之后仍会被压力、场景和习惯触发；几周、几个月甚至更久之后也会回来。V4 把这一点写进 Today、烟瘾流程和经历页，烟瘾入口永远在主路径上。
- **功能太多，主行动被淹没。** V4 主导航只剩「今天 / 经历 / 我的」三个 tab + 中央「烟瘾来了」。成长树、今日一小步、心愿、49 条健康地图、5 类小工具、展示模式退出主路径，全部收进「我的 → 更多工具」。
- **重置计划有结构性缺陷。** V4 重写 `restartQuitSession`：结束当前这一次、开启新的一次、迁移新起点之后的记录、保留历史与累计无烟日、正确处理准备期/过去/未来时间；见下文与 [docs/V4_REDESIGN.md](docs/V4_REDESIGN.md) 第 5 节。

## 界面实拍（Android 13 · 1080 × 2280）

| 今天（未记录） | 今天（已记无烟） | 烟瘾来了 · 记下此刻 |
| --- | --- | --- |
| ![今天](docs/screenshots-v4/01-today.png) | ![今天已记录](docs/screenshots-v4/02-today-checked.png) | ![烟瘾记录](docs/screenshots-v4/03-craving-intake.png) |

| 烟瘾来了 · 建议 | 经历 | 我的 |
| --- | --- | --- |
| ![烟瘾建议](docs/screenshots-v4/04-craving-advice.png) | ![经历](docs/screenshots-v4/05-journey.png) | ![我的](docs/screenshots-v4/06-me.png) |

| 更多工具 | 无烟计划 | 重新开始 |
| --- | --- | --- |
| ![更多工具](docs/screenshots-v4/07-more.png) | ![计划](docs/screenshots-v4/08-plan.png) | ![重新开始](docs/screenshots-v4/09-restart.png) |

截图来自本机 API 33 x86_64 模拟器、最终 2.2.0 debug 构建的真实运行：完成引导 →「没抽」→「烟瘾来了」选强度 3、压力/焦虑 → 记下 →「缓过来了」→ 经历/我的/更多工具/计划/重新开始。未做设计稿合成。

## V4 主路径（每天只需要这些）

### 今天

- 首屏：**累计无烟日**（无记录时显示「刚刚起步」，不显示让人泄气的 0）；「这一次 · 已走多久」；有数据时才有「少吸约 X 支 · 按你的估算省下 ¥Y」。
- 「今天抽了吗？」→ `没抽` / `抽了`；抽了可填今天的总支数，已记录可修改，保存后 5 秒可撤销。
- 抽了之后：**只重置「这一次」计时，累计无烟日、烟瘾和日记不消失**；不把「归零」当惩罚。旧的无烟起点与重新开始逻辑均已统一到 V4（见下文）。
- 固定文案与入口：**「烟瘾可能在几周或几个月后突然回来。这很常见，不代表前功尽弃。」**
- 准备期：只显示出发日期/倒计时与计划/提醒入口，不显示今日抽没抽。

### 烟瘾来了（中央动作）

- 开场文案明确「烟瘾可以在任何阶段回来——几周后、几个月后也会。它不代表前功尽弃。」
- 只保留两个可选字段：强度 1–5、主场景（16 个 + 自定义，首屏 8 个 +「更多场景」）。不再出现「今天之前已抽 N 支」的 stepper 与 N+E 算式。
- 主按钮「记下这一刻」→ 建议态；次按钮「只记一下」直接离开。建议态显示一行摘要 + 两条具体小行动，不要求全做；有个人理由时显示一句引用。
- 结果：`缓过来了` / `还是抽了` / `稍后再说`；「还是抽了」只问这一次几支（1–500），今日合计自动维护；确认页 5 秒可撤销。
- 呼吸练习默认关闭；只有用户在「我的」打开开关后，建议态才出现「可选：呼吸练习 · 约 90 秒」，不会自动开始。

### 经历

- 最近 14 天圆点节奏（无烟 / 抽了 / 未记）+ 一句事实总结。
- 三个数字：累计无烟日、扛过的烟瘾、扛过率（至少 3 条已知结果才显示；否则「— / 记录还少」）。
- 固定解释块 **「烟瘾不是只在头几天」**：戒断反应前几周可能更密，但烟瘾不会按进度表消失；几周、几个月甚至更久之后仍可能回来。若当前尝试第 14 天后有烟瘾记录，追加一条事实提示。
- 最常见主场景只在记录 ≥3 次时显示，不伪造排名或比例。
- 只显示**下一个**健康节点（+ 完整健康参考入口），不显示健康分/恢复百分比；标注「待医学审校」与群体参考边界。
- 底部可选链接：全部记录、烟瘾分布；它们是详细工具，不再占主导航。

### 我的

- 计划卡（整卡进入计划）。
- 本地提醒；外观（跟随系统 / 浅色 / 深色）；烟瘾来袭时的呼吸练习开关与说明。
- 备份与恢复；更多工具；版本、纯离线与健康内容边界；清除全部应用记录（确认后回到引导，同时取消提醒并清空小工具实例配置/提醒状态）。

### 更多工具（全部退出主路径，不删除能力）

「我的 → 更多工具」底部 sheet：

- 详细记录与日记（旧足迹：月历、日记、烟瘾记录修改）
- 烟瘾分布（24×7、场景、方法、趋势）
- 健康恢复地图（49 条，待医学审校）
- 成长与心愿（9 级成长树、今日一小步、心愿清单）
- 桌面小工具（5 类与每实例设置）
- 展示模式（全屏展示与长按退出）

这些工具不参与首屏、不主动推广、不出现在主导航；新用户不必知道它们的存在。

## 重新开始计划：V4 怎么修

旧实现只「结束旧 session + 插入新 session」，其他表仍指向旧 session；准备期重新开始必然失败（`startTs >= oldStart` 与 `startTs <= now` 对未来起点互相排斥）；旧计划页同时存在「修改起点保存」和「重新开始」两个入口。

V4 的统一入口：**无烟计划 → 重新开始 → 选择日期/时间（或「用现在这一刻」）→ 确认**。

- 运行中：`当前起点 <= T <= now`；旧尝试 `end_ts=T, status=ended`；新尝试 `start= T, status=active`；同一事务。
- 准备期：只可从现在开始（允许时间选择器 2 分钟精度容差）；取消准备计划并马上开始新的一次，不再报「时间无效」；回填到更早的过去日期会明确拒绝。
- 不允许与更早结束的尝试重叠；T 晚于现在或早于当前运行中起点都拒绝，旧状态不变。
- 把 T 之后的 `smoking_logs`、`cravings`、`breathing_sessions` 改挂到新尝试；`checkins.date >= T 的本地日期` 改挂新尝试。这样新尝试的 `lastSmoked`、anchor 与最近记录一致。
- 不删除：历史尝试、累计无烟日、烟瘾记录、日记、备份、旧徽章与成长峰值；新增的「重新开始」不再与「清除全部记录」混淆。
- 清除全部：删除数据/设置、取消提醒、清掉提醒的 `last_notified_date` 与小工具每实例配置，并回到引导。
- 回归测试在 `app/src/androidTest/java/com/quitsmook/app/data/RestartPlanInstrumentedTest.kt`。

完整状态机、失败分支与验收清单见 [docs/V4_REDESIGN.md](docs/V4_REDESIGN.md)。

## 视觉变化

- 不再用深绿大 Hero、衬线大标题、大卡片层层堆叠；全局无衬线，纸色背景，更大留白、细分隔与更少层级。
- 每屏最多 1–2 个 Surface；一屏只一个实心主按钮；次要操作为描边或文字按钮。
- 手机底部：三个 tab + 中间悬浮陶土橙「烟瘾来了」；Tab 行给按钮留出真实空位，不遮挡「经历」。宽屏（≥600dp）左侧 88dp 导航轨；宽屏内容最多 760dp 居中，避免长行文本。
- 二级页（计划、提醒、备份、更多工具内页）隐藏底部 dock，只保留左上返回。
- 文案避免羞辱、成败二元与无依据百分比；健康内容不展示未审校恢复分或百分比。

## 技术结构与构建

- Kotlin 2.0.21，Compose BOM 2024.10.01，Material 3，Navigation Compose 2.8.4，AGP 8.7.3；compile/target 35，minSdk 26。
- V4 UI：`app/src/main/java/com/quitsmook/app/ui/v4/`（`V4Home`、`V4Journey`、`V4Me`、`V4Craving`、`V4Plan`、`V4Common`）；导航 `ui/AppNavigation.kt`。旧 `ui/v3/` 与 `ui/screens/` 保留给「更多工具」和备份兼容。
- SQLite `quitsmook.db` 表结构未破坏；V3 额外数据仍在 `settings` 表键值中；旧备份 JSON 仍可导入。每实例小工具配置仍在 `widget_instance_config` SharedPreferences（设备本地，不随备份迁移）。
- 数据与分析：`data/V3Models.kt`（场景、建议、健康解析等）、`data/CravingAnalytics.kt`、`data/BackupCrypto.kt`、`assets/health_recovery.json`（49 条，`1.0.0-draft`，`pending_medical_review`）。
- 小工具：`widget/WidgetUpdater.kt` + 5 个 provider + `WidgetActionReceiver` + `WidgetConfigActivity`/`WidgetConfigStore` + `WidgetRefreshScheduler`/`WidgetMidnightReceiver`（旧功能，入口在「更多工具」）。

```powershell
# 本机已恢复的临时工具链中：
$env:JAVA_HOME="$PWD\.toolchain\java\jdk-17.0.21.1+2"
$env:ANDROID_HOME="$PWD\.android-sdk"; $env:ANDROID_SDK_ROOT=$env:ANDROID_HOME
$env:GRADLE_USER_HOME="$PWD\.gradle-home"; $env:ANDROID_USER_HOME="$PWD\.android-user"
$env:GRADLE_USER_HOME="$PWD\.gradle-home"
& 'C:\Users\china\Desktop\tools\AuthOne\build\tooling\gradle-8.11.1\bin\gradle.bat' --no-daemon assembleDebug assembleRelease testDebugUnitTest lintDebug
```

- 需要 Android SDK Platform 35、Build-Tools 35.0.0、JDK 17。`gradle.properties` 已启用 AndroidX。
- 本地 release APK：`dist/QuitSmoke-2.2.0-release.apk`（dist 不入库）；signed release 需要本地 `signing/` 与 `keystore.properties`（已 gitignore）。

## 签名与 GitHub Actions 自动 Release

- 仓库：<https://github.com/canghai1234/QuitSmoke>。工作流：[.github/workflows/android-release.yml](.github/workflows/android-release.yml)。
- 触发：push `master`/`main`、push `v*` tag、`workflow_dispatch`。每次 push 编译并自动创建一个新 Release；分支/手动构建 tag 为 `v2.2.0-build<run_number>`，tag push 用该 tag。资产：`QuitSmoke-<version>-build<run>.apk` + `SHA256SUMS.txt`。
- 流程：JDK 17 + Android SDK Platform 35/Build-Tools 35 → 从 `QUITSMOKE_KEYSTORE_BASE64`、`QUITSMOKE_KEYSTORE_PASSWORD` 还原 keystore → `testDebugUnitTest`、`lintDebug` → `assembleRelease` → `apksigner verify` → artifact → Release。Secrets 已在仓库配置，不会进入仓库/日志。
- Release 签名：`applicationId = quitsmoke.canghai.space`，keyAlias/证书 CN = `quitsmoke.canghai.space`，证书 SHA-256 `3BC3F27D4C9A9C464B55802017F1A2715819C45FFB5ADE06D8F1944C88218FAB`。keystore、口令与本地 dist 均不提交；升级必须继续使用同一把 key。
- 启动：`adb shell am start -n quitsmoke.canghai.space/com.quitsmook.app.MainActivity`。
- 旧应用数据不自动共享（applicationId 曾从 `com.quitsmook.app` 改为 `quitsmoke.canghai.space`）；旧版可用导出备份，在引导页或「我的 → 备份与恢复」导入。

## 测试

```powershell
gradle --no-daemon testDebugUnitTest lintDebug
gradle --no-daemon assembleDebug assembleDebugAndroidTest assembleRelease
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r quitsmoke.canghai.space.test/androidx.test.runner.AndroidJUnitRunner
```

V4 最终本地结果：JVM 单测 12/12；Lint **0 errors / 45 warnings**；仪器测试 **OK (11 tests)**（9 通过 + 2 可选跳过；其中新增 3 条重新开始回归测试）。最终 release APK 的哈希、GitHub Actions run、验收清单与限制见 [docs/VERIFICATION.md](docs/VERIFICATION.md)。

GitHub Actions 已构建并发布 **v2.2.0-build3**（run 51807118869，success）：<https://github.com/canghai1234/QuitSmoke/releases/tag/v2.2.0-build3>；资产 `QuitSmoke-2.2.0-build3.apk` 与 `SHA256SUMS.txt`。本地 signed APK 仍可从 `dist/QuitSmoke-2.2.0-release.apk` 安装（不入库）。

## 隐私与边界

- 不申请 `INTERNET`；无账号、云同步、广告、统计 SDK、在线内容或网络库。数据仅在本机私有目录；只有用户显式通过系统文件选择器导出的文件才离开应用；关闭系统云备份。
- 健康恢复内容为**内部草案、待医学审校**，只是群体参考，不构成诊断、治疗、用药或筛查建议；有症状、用药、孕期或筛查问题请问医生。V4 不显示健康分或恢复百分比。
- 计时、节省、少吸、心愿进度都是估算；成长阶段旧机制是鼓励，不是健康评分。没有 L3 参考分位（没有经审校的内置数据）。
- **尚未真机/折叠屏验证**：V4 只在 API 33 x86_64 模拟器验收：默认 1080×2280 与宽屏 2400×1600（约 914dp）检查了侧轨/居中的可读宽度；没有 WindowManager 铰链避让，也没有真实平板/折叠屏。旧「更多工具」中的双栏页面、小工具 5 类、展示模式与提醒到点行为来自 V3.2 验收，V4 没有重新逐项验收。
- **提醒/小工具/备份旧功能**：功能保留且编译通过，但本轮主要验收集中在 V4 主路径与重新开始；未重新等待真实提醒/午夜 alarm 到点、未重测每个旧工具的所有主题/隐私组合。旧版完整实测明细见 [docs/VERIFICATION.md](docs/VERIFICATION.md)。这些问题不会被截图或文档掩盖。

## 相关文档

- [V4 交互与视觉重做 / 完整功能地图 / 重置状态机](docs/V4_REDESIGN.md)
- [验证记录](docs/VERIFICATION.md)
- [健康恢复数据字典 v1.0](docs/HEALTH_RECOVERY_DATA.md)
- [V3.2 历史产品设计](docs/PRODUCT_DESIGN.md) · [V3.2 历史交互设计](docs/INTERACTION_DESIGN.md)（历史，不再代表当前 V4）
- [签名说明](signing/README-SIGNING.txt)
