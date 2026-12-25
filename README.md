# QuitSmoke Android 原生版 2.1.2

把原 Qt 5.12 / QML 戒烟应用 **QuitSmook** 迁移为纯离线的 Android 原生应用（Kotlin + Jetpack Compose + Material 3），软件名 **QuitSmoke**。原项目 `C:\Qt\Project\QuitSmook` 保持不变，本工作区是独立 Android 工程。2.1.2 的 applicationId 为 `quitsmoke.canghai.space`；源码 namespace、旧备份 JSON 的 `app=QuitSmook`、内部类名与既有数据库兼容标识保留，以继续支持旧数据与旧备份迁移。

> **当前交付：2.1.2（versionCode 21200）**，按 [产品设计 v3.2](docs/PRODUCT_DESIGN.md)、[交互设计 v3.2](docs/INTERACTION_DESIGN.md)、[健康恢复数据字典 v1.0](docs/HEALTH_RECOVERY_DATA.md) 重构，并补齐首轮交付的宽屏、小工具、长按退出、引导页加密恢复与提醒事件细节。实机验证范围与未覆盖的边界以 [docs/VERIFICATION.md](docs/VERIFICATION.md) 为准。2.0.0 原型的视觉记录保留在 [docs/DESIGN.md](docs/DESIGN.md)。

## 界面实拍（Android 13、1080 × 2280）

| 两步引导 | 今天（首屏） | 烟瘾来袭 · 记录 | 烟瘾来袭 · 建议 |
| --- | --- | --- | --- |
| ![引导](docs/screenshots-v3/01-onboarding.png) | ![今天](docs/screenshots-v3/03-today.png) | ![烟瘾来袭](docs/screenshots-v3/05-craving-intake.png) | ![场景建议](docs/screenshots-v3/06-craving-advice.png) |

| 足迹 | 改变 | 烟瘾分布 | 健康恢复地图 |
| --- | --- | --- | --- |
| ![足迹](docs/screenshots-v3/07-footprints-calendar.png) | ![改变](docs/screenshots-v3/10-change.png) | ![烟瘾分布](docs/screenshots-v3/09-craving-distribution.png) | ![健康地图](docs/screenshots-v3/11-health-map.png) |

| 我的 | 小工具设置 | 展示模式 | 桌面计时小工具 |
| --- | --- | --- | --- |
| ![我的](docs/screenshots-v3/13-me.png) | ![小工具](docs/screenshots-v3/14-widgets-gallery.png) | ![展示模式](docs/screenshots-v3/12-display.png) | ![桌面小工具](docs/screenshots-v3/15-home-widget-chronometer.png) |

宽屏与小工具实拍：[宽屏足迹日历 + 当天记录双栏](docs/screenshots-v3/17-wide-footprints-calendar-detail.png) · [宽屏健康恢复地图列表 + 详情双栏](docs/screenshots-v3/18-wide-health-map-detail.png) · [宽屏「我的」双栏](docs/screenshots-v3/19-wide-me.png) · [单实例浅色主题小工具](docs/screenshots-v3/20-widget-light-theme.png) · [小工具长按后的重配置入口](docs/screenshots-v3/22-widget-longpress-reconfigure.png) · [桌面 W1/W2/W5 同时展示](docs/screenshots-v3/21-home-widgets.png)

所有截图均来自本轮真实运行的 API 33 x86_64 模拟器，演示过程：完成两步引导 → 「没抽」→ 打开「烟瘾来了」→ 选择强度 3、压力/焦虑 → 记下并看建议 → 「还是抽了」2 支 → 回到今天核对今日总数。截图没有合成设计稿。

> 截图取自 2.1.0 / 2.1.1 的实机运行记录，因此截图中仍可见旧品牌文字「清息」与旧的入口文案；2.1.2 已把全部界面可见品牌改为 **QuitSmoke**，但本轮没有重拍每一张截图。功能与布局相同，品牌差异以安装后的 2.1.2 为准。

## v3.2 重构落地内容

### 导航与引导

- 紧凑屏：底部「今天 / 足迹 / 改变 / 我的」四处 + 中央「烟瘾来了」；宽度 ≥600dp 自动改为左侧 NavigationRail + 同款全局动作。移除竖屏锁。
- 两步引导：起点（现在 / 过去 / 未来）→ 吸烟习惯估算。健康、无注册、无联网。引导页底部只恢复**旧版明文备份**，先警示再校验、导入前自动保留本机快照；2.1 加密备份在进入应用后经「我的 → 备份与恢复」恢复。

### 今天 / 自动重计时

- 首屏先问「今天抽了吗？」；「没抽」一键无烟签到；「抽了」只问今天总支数，细节折叠为可选。已记录后显示今日状态、修改入口与 5 秒撤销。
- 选「还是抽了」后自动把无烟起点重置为当下，并显示「计时从 HH:mm 重新开始；累计无烟日与成长阶段都还在」。不出现「连续打卡」式惩罚性主展示。
- 新顶部 Hero：当前计时 / 累计天数、成长阶段、下一健康节点与进度。其下为今日一小步（最多换 3 个，可做/可跳过）、累计无烟、预计节省与少吸、成长与心愿的叙述式入口。

### 烟瘾来袭（F03）

- 默认**不呼吸**。先选强度（1–5，可不选）和主场景（16 个常见场景 + 自定义），并自动带入、允许修改「本次之前今天已抽 N 支」。
- 主按钮「记下，看看建议」保存后进入建议/结果态；底部次级「只记一下」和「已经抽了？如实记一下」。结果可选「缓过来了 / 还是抽了 / 稍后再补」，稍后可补结果；提供 5 秒撤销。
- 「还是抽了」只问本次支数 E：本次之前今天已抽 N 支 → 记下后今天共 N+E 支；同一条记录不能重复加。今日吸烟支数低于已记录吸烟事件时不能静默减少，会提示先到足迹修改。今日总数由打卡/烟瘾记录统一派生。
- 「更多细节（可选）」复用完整烟瘾表单（诱因、应对、心情、时长、发生时间、强度后测等）。旧记录无场景/数量字段时按未记录处理，不伪造为 0。
- 呼吸练习只在「我的 → 应对偏好」开关打开后，于烟瘾来袭的**建议态**显示可选入口「呼吸练习 · 约90秒」；默认关闭。关闭时在该流程不出现。未实现离线后援留言（取消而非隐藏）。

### 足迹 / 改变

- 足迹：月历（无烟 / 吸烟 / 未记录）、补记与修改当天记录、烟瘾列表（筛选/编辑/旧记录兼容）、日记搜索；烟瘾列表入口到完整统计。
- 改变：叙事式上周回顾、9 级QuitSmoke成长树（只升不降，峰值覆盖累计无烟日与本次无烟天数，复吸不降）、今日一小步、单「现在的心愿」与候选/已完成清单、下一健康节点、7 天节奏、近 30 天烟瘾摘要。
- 心愿：一次只突出一个当前心愿；其他为候选；进度按「预计节省」估算，不是实际账户余额；有完成态并可添加/编辑/移除。
- 没有上线 L3 参考分位（需要经审校的内置分位数据）；只在有数据时陈述自我对照与阶段对照，不显示无依据的「超过百分之多少」。

### 烟瘾分布（F10）

7 / 30 / 90 天 / 全部范围。三段：分布（24×7 热力图 + 格子详情、高频时段、强度）、场景与方法（主场景排行、抵抗率、方法效果）、结果与趋势（结果构成、当天已抽分布及中位数、本次支数、8 周抵抗率、时长、事实性观察）。抵抗率/方法效果在已知结果样本 ≥3 时才显示比例，否则「样本少」；未填结果不计入分母，旧数据缺失显示「未记录」。

### 健康恢复地图（F15）

- 49 条内容全部内置：16 个时间轴节点、12 个癌种、17 条长期/情境、2 条过渡体验、2 条安全提示；内容版本 `1.0.0-draft`，状态 `pending_medical_review`。
- 搜索、分组筛选、状态与证据等级（A/B/C）、来源、边界说明、底部详情。状态只按当前无烟时钟的 elapsed 计算；不显示健康分或恢复百分比。每页展示「待医学审校的内部草案」与「不替代医生建议」。

### 桌面小工具（5 类）

- W1 静默计时：`Chronometer` 实时走秒 + 当前阶段/第 N 天；W2 健康与收获；W3 快捷行动（烟瘾来了 / 今天没抽）；W4 成长激励（阶段、今日一小步、**当前心愿进度**、下一阶段、固定鼓励句）；W5 烟瘾雷达（近 7 天次数、抵抗率、最常见场景）。
- **每实例独立设置**：从桌面长按小工具 → 铅笔（重新配置）进入 `WidgetConfigActivity`，单独选择跟随系统 / 浅色 / 深色和隐私模式；没有单独设置时使用「我的 → 桌面小工具」里的全局默认值。隐私模式隐藏金额与少吸、今日一小步、具体场景；所有小工具始终不显示日记、个人理由、心愿名称。
- **刷新**：事件（打卡、烟瘾等保存时）→ 打开应用开始/刷新数据 → 本地午夜 Alarm（`WidgetMidnightReceiver`）→ 系统周期 → 手动刷新按钮；`Chronometer` 实时走秒。`WidgetConfigStore` 按 widget id 存储，删除小工具时清理。
- API 33 模拟器真实 Launcher 上已固定全部 5 类并显示；W1 验证实时走秒，W1 的单实例浅色主题已通过重配置保存并视觉验证；W2、W4、W5 及 W3 均已截图或界面读取确认渲染，W4 的心愿进度条/下一阶段等新增字段可见。没有做不同尺寸的专门布局，尺寸由 Launcher 拉伸适配。

### 展示模式 / 加密备份

- 展示模式：三主题（松绿品牌 / 暖纸日光 / 墨夜床头）、可配置模块、默认只显示计时 + 成长 + 健康下一步；金额、累计天数、烟瘾摘要、今日一小步、个人理由、心愿名称全部主动开启才显示。全屏、点击显示控制、横屏/宽屏左右双栏。防误触开启时「长按退出」**需按住 1.2 秒**才退出；普通点击只提示不退出；屏幕阅读器可通过语义动作打开确认框。已实测短按不退出、按住 1.5 秒退回 Today。
- 默认加密备份：AES-256-GCM + PBKDF2-HMAC-SHA256（21 万次、随机 16 字节盐、12 字节 IV），整个头部作为 GCM AAD。口令 ≥12 位、重复输入、不保存。导入可识别加密备份；错误口令、篡改、截断、超大、版本不支持都保持原数据不变。旧版明文 JSON 先隐私警示，再显示摘要确认；恢复前自动创建本机快照并单事务导入，恢复后刷新提醒、小工具与展示偏好。保留本地自动快照最多 5 份、回滚与清空全部。
- 加密实现与错误路径已有 JVM 单测；模拟器上实测：导出口令加密文件 → 错误口令被拒绝 → 正确口令解密摘要 → 确认覆盖恢复成功（本地快照 1→2）。2.1.1 起（现 2.1.2）**引导页也能恢复加密备份**：选择文件 → 输入口令 → 显示备份时间与记录数摘要 → 确认覆盖后进入 Today；旧版明文仍先显示风险警示。
- 提醒：本地提醒增加「成长阶段庆祝」开关（默认关），普通打卡提醒在已打卡日跳过；已开启的周日回顾、里程碑/周年、心愿达成、阶段事件在已打卡日仍可发，但同一日由 `last_notified_date` 限流为至多一条（多个事件当天仍合并成一条）；通知隐私模式继续隐藏具体内容。相关逻辑已编译并通过旧提醒夹具/测试，本轮未等待真实通知到点。

## 技术结构与构建

- Kotlin `2.0.21`，Compose BOM `2024.10.01`，Material 3，Navigation Compose `2.8.4`，AGP `8.7.3`；`compileSdk/targetSdk 35`，`minSdk 26`。
- 持久化：原生 SQLite `quitsmook.db`（旧表结构未破坏）；v3.2 新字段主要存入旧 `settings` 表（烟瘾 extras、成长峰值、每日小步、展示配置、小工具偏好），所以旧 JSON 备份格式无需改表即可覆盖新数据。每实例小工具设置单独存于 `widget_instance_config` SharedPreferences（设备本地，不随备份迁移）。
- 新 UI 位于 `app/src/main/java/com/quitsmook/app/ui/v3/`：`TodayV3`、`CravingV3`、`FootprintsV3`、`ChangeV3`、`MeV3`、`CravingStatsV3`、`HealthMapV3`、`WishlistV3`、`DisplayV3`、`WidgetGalleryV3`、`BackupV3`、`V3Onboarding`。旧 `ui/screens` 只保留从新界面仍可达的计划、提醒、旧版设置页兼容；新导航可直达其余功能。
- 数据与分析：`data/V3Models.kt`（场景/建议、成长阶段、每日一小步、健康恢复解析）、`data/CravingAnalytics.kt`、`data/BackupCrypto.kt`、`assets/health_recovery.json`。
- 小工具：`widget/WidgetUpdater.kt` + 5 个 provider + `WidgetActionReceiver` + `WidgetConfigActivity` / `WidgetConfigStore` + `WidgetRefreshScheduler` / `WidgetMidnightReceiver` + 新布局 `widget_compact/summary/quick/growth/urge.xml`。
- 构建：

```powershell
# 本工作区中使用已安装的 JDK17 与 Gradle：
gradle --no-daemon assembleDebug
```

Android SDK Platform 35 与 Build-Tools 35.0.0 必需。本轮交付的是 **release 签名 APK**（本工作区 `dist/QuitSmoke-2.1.2-release.apk`，不发到 git）；每次推送到 `master` / `main` 或推送 `v*` tag，GitHub Actions 会自动编译并发布到 [GitHub Releases](https://github.com/canghai1234/QuitSmoke/releases/latest)（SHA-256 见 [docs/VERIFICATION.md](docs/VERIFICATION.md)）。

Release 签名：`applicationId = quitsmoke.canghai.space`，keyAlias = `quitsmoke.canghai.space`（证书 CN 同名），证书 SHA-256 `3BC3F27D4C9A9C464B55802017F1A2715819C45FFB5ADE06D8F1944C88218FAB`。签名配置在本地 [signing/quitsmoke.canghai.space.jks](signing/quitsmoke.canghai.space.jks)，口令与使用说明见 [signing/README-SIGNING.txt](signing/README-SIGNING.txt) 和 [keystore.properties](keystore.properties)。**keystore、口令和本地 dist APK 均不提交到 git**；请离线备份 keystore，以后覆盖升级必须继续使用同一把 key。

```powershell
adb install -r dist\QuitSmoke-2.1.2-release.apk
adb shell am start -n quitsmoke.canghai.space/com.quitsmook.app.MainActivity
```

## 测试

```powershell
gradle --no-daemon testDebugUnitTest lintDebug
gradle --no-daemon assembleDebug assembleDebugAndroidTest assembleRelease
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r quitsmoke.canghai.space.test/androidx.test.runner.AndroidJUnitRunner
```

本轮新增 `BackupCryptoTest`（加密往返、错误口令、篡改密文/头部、短口令与垃圾文件）；纯 JVM 单测共 12 项；仪器测试报告 `OK (8 tests)`（6 执行通过、2 可选跳过）；Lint 0 errors / 45 warnings。完整的构建、单测、模拟器流程、截图与限制见 [docs/VERIFICATION.md](docs/VERIFICATION.md)。

## GitHub Actions 自动构建与 Release

工作流：[.github/workflows/android-release.yml](.github/workflows/android-release.yml)。

- 触发：push 到 `master` / `main`、push `v*` tag、或手动 `workflow_dispatch`。
- 流程：`ubuntu-latest` + JDK 17 + Android SDK Platform 35 / Build-Tools 35 → 从 `QUITSMOKE_KEYSTORE_BASE64`、`QUITSMOKE_KEYSTORE_PASSWORD` 两个 Actions Secrets 还原 release keystore 并生成临时 `keystore.properties` → `testDebugUnitTest`、`lintDebug` → `assembleRelease` → `apksigner verify` → 上传 workflow artifact → 创建 GitHub Release。
- Release tag：分支/手动构建为 `v2.1.2-build<run_number>`（每次 push 产生一个新 Release，不会覆盖上次）；推送 `v*` tag 时使用该 tag。Release 资产：`QuitSmoke-<version>-build<run>.apk` 和 `SHA256SUMS.txt`，另附 GitHub 自动生成的 release notes。
- Secrets：`QUITSMOKE_KEYSTORE_BASE64`（`signing/quitsmoke.canghai.space.jks` 的 base64，单行）、`QUITSMOKE_KEYSTORE_PASSWORD`（PKCS12 的 store/key 共用口令）。keyAlias 固定为 `quitsmoke.canghai.space`，keyPassword 与 storePassword 相同，均在 workflow 内设置。secrets 不会出现在日志/仓库中。
- 首次自动发布：[v2.1.2-build1](https://github.com/canghai1234/QuitSmoke/releases/tag/v2.1.2-build1)（Actions run [51798612759](https://github.com/canghai1234/QuitSmoke/actions/runs/51798612759) 全部步骤成功）；latest Release 见 [Releases](https://github.com/canghai1234/QuitSmoke/releases/latest)。

## 隐私与边界

- 不申请 `INTERNET`；无账号、云同步、广告、统计 SDK、在线内容或网络库。所有数据仅在本机私有目录；只有用户显式通过系统文件选择器导出的文件才离开应用。关闭系统云备份。
- 健康恢复内容为**内部草案、待医学审校**，仅为群体参考，不构成诊断、治疗、用药或筛查建议；有症状、用药、孕期或筛查问题请问医生。
- 计时、节省、少吸、心愿进度都是估算；成长阶段是鼓励机制，不是健康评分。没有 L3 参考分位，因为尚未有经审校的本地数据。
- 本轮交付 APK 使用 `quitsmoke.canghai.space` release key 签名；这是新生成并随工程交付的签名 key，不是 Google Play / 应用商店上传凭据。正式公开分发前请用受保护的方式管理 keystore 与口令。

## 仍未完成 / 未验证（必须知悉）

- **F14 折叠屏**：宽屏已实现并实测底部→侧轨、足迹日历+详情双栏、健康地图列表+详情双栏、「我的」双栏、展示模式双栏；窗口从 1600×1200 缩回 1080×2280 时健康地图选中节点仍保留（`rememberSaveable`）。**尚未**接入 Jetpack WindowManager 的 `FoldingFeature`/铰链物理避让，也没有真实折叠屏/平板设备；Today/Change 在宽屏仍单列（不做目录式改动），不声称所有页面都是双栏。
- **小工具**：5 类已在模拟器默认 Launcher 固定并显示；W2–W5 的浅色主题/隐私模式视觉组合、不同尺寸的专门适配、以及午夜 Alarm 实际到点后的刷新未逐项验收（午夜 Alarm 已通过 `dumpsys alarm` 确认排到下一个本地午夜）。每个新固定小工具在该 Launcher 上未自动弹出配置页，但长按 → 铅笔重配置已实测可用；每实例设置存在本机、不随备份迁移。
- **提醒**：阶段庆祝开关、事件在已打卡日仍可发、同日一条的限制已接入并编译；本轮未在真机/模拟器里等真实通知到点做端到端验证，也未测各厂商 ROM 的省电限制；旧的 2.0 提醒页布局（更多提醒没有单独折叠成下拉）未重排。
- **真机矩阵未覆盖**：跨时区/夏令时、长时间后台、不同 ROM 通知、超大备份性能、真实折叠屏与正式公开发布流程。本轮 APK 已使用随工程交付的 release key 签名，但不是商店上传签名。
- **参考分位**：L3 仍故意不上线（没有经审校的内置分位数据）；L3 缺失是正确的门禁行为，不是遗漏。

这些问题不会被截图或文档掩盖；完整实测过程、结果和未测项在 [docs/VERIFICATION.md](docs/VERIFICATION.md) 中逐条记录。
