# 清息 · QuitSmook Android 原生版

将原 Qt 5.12 / QML 戒烟应用 **QuitSmook** 完整迁移为 Android 原生应用。新版使用 **Kotlin + Jetpack Compose + Material 3**，保留原项目的核心能力、本地 SQLite 数据结构和旧版 JSON 备份格式；界面与信息架构全部重做，产品体验名改为「清息」。

> 原项目 `C:\Qt\Project\QuitSmook` 保持不变，本仓库是独立的 Android 原生工程，包名仍为 `com.quitsmook.app`，版本 `2.0.0`（versionCode 20000）。

> **迭代说明（2026-12-25）**：当前代码、APK 与下方截图仍是 **2.0.0 原型**，对应第一轮 Qt→原生迁移。复盘中确认其功能与交互存在结构性负担，已将重构方案写入 [产品设计文档 v3.2](docs/PRODUCT_DESIGN.md) 与 [交互设计文档 v3.2](docs/INTERACTION_DESIGN.md)：导航改为「今天 / 足迹 / 改变 / 我的 + 全局烟瘾来了」，重做首页、打卡、应对与复吸模型。v3 新增参考戒烟军团/QuitNow 的激励设计（清息成长树、今日一小步）、完整烟瘾来袭统计、5 类实时桌面小工具、展示模式，并把折叠屏/大屏适配提前到 P0。v3.1 将**健康恢复地图升为 P0（F15）**：47 条主体健康内容 + 2 条安全提示，全部带证据等级、来源与边界，详见 [健康恢复数据字典](docs/HEALTH_RECOVERY_DATA.md)。**v3.2 调整**：取消离线后援留言；**呼吸练习改为「我的 → 应对偏好」中的默认关闭开关**，不再是默认入口；「烟瘾来了」打开新的烟瘾来袭页，按**常见吸烟场景**和**目前今天已抽支数**给场景建议并记入分布统计。**2.1 重构尚未在代码中实现**，当前产物仍应作为原型与测试基线。

## 当前 2.0.0 原型界面（非 2.1 重构目标）

| 今日 | 应对 | 足迹 |
| --- | --- | --- |
| ![今日](docs/screenshots/home.png) | ![应对](docs/screenshots/rescue.png) | ![足迹](docs/screenshots/journal.png) |

| 成长 | 数据趋势 | 身体恢复 |
| --- | --- | --- |
| ![成长](docs/screenshots/growth.png) | ![数据趋势](docs/screenshots/insights.png) | ![身体恢复](docs/screenshots/health.png) |

| 心愿清单 | 成就徽章 | 引导 |
| --- | --- | --- |
| ![心愿清单](docs/screenshots/goals.png) | ![成就徽章](docs/screenshots/achievements.png) | ![引导](docs/screenshots/onboarding.png) |

更多截图（深色主题、阶段报告、设置、底部表单等）见 [docs/SCREENSHOTS.md](docs/SCREENSHOTS.md)。

## 这次改造做了什么

- **UI 完全重做**：暖纸白背景、松绿主色、落日杏与蜂蜜金点缀，中文宋体大标题 + 无衬线正文，大圆角卡片、章节式排版和 Canvas 有机装饰；浅色 / 深色两套完整色板，跟随系统或手动切换。
- **信息架构重做**：5 个底部 Tab 收敛为「今日 / 应对 / 足迹 / 成长」4 个情绪化入口；设置移到右上角；成长页作为数据、心愿、健康、成就的统一入口。
- **原生交互重做**：Compose 自适应表单、原生日期/时间选择器、系统文件选择器、底部表单、实时呼吸圆点、自绘趋势柱、环形进度、原生通知与桌面小组件。
- **核心功能完整保留**：4 步引导、无烟计时与预计节省、烟瘾应对/呼吸/记录、每日打卡与日记、月历补录、身体恢复时间轴、身体感受、心愿优先级分配、60 枚成就徽章、区间趋势、周报/月报/年报、每日提醒、三种小组件、JSON 导出/恢复/本地快照。
- **旧版数据可直接迁移**：继续使用原版 `quitsmook.db` 的 v1 SQLite 表结构、偏好键名与 JSON 快照结构（`app=QuitSmook`, `version=1`, `schema=1` + SHA-256 完整性校验）。在旧版「设置 → 备份与恢复」导出完整 JSON，然后在清息的引导页或「设置 → 备份与恢复 → 从文件恢复」中选择它即可。
- **隐私与离线**：不申请网络权限，无账号、云同步、统计或广告；关闭系统云备份；数据全部保存在本机，备份仅由用户通过系统文件选择器显式导出。

**2.1 重构方案**：竞品研究、产品定位、用户任务、新版业务模型、激励体系与 **15 项 P0** 范围见 [产品设计文档 v3.2](docs/PRODUCT_DESIGN.md)；自适应导航、线框、烟瘾来袭页、场景/数量统计、小工具、展示模式、健康恢复地图、状态机、文案与任务验收见 [交互设计文档 v3.2](docs/INTERACTION_DESIGN.md)；健康内容、证据等级、来源与 UI 取数见 [健康恢复数据字典 v1.0](docs/HEALTH_RECOVERY_DATA.md)（**内容为待医学审校的草案**）。旧版产品文档归档在 [docs/archive/](docs/archive/)（v1、v2 均保留）。文档中的「参考分位」是需医学/内容审校、可关闭的可选功能，未审校时只显示自我对照与成长阶段。

当前 2.0.0 原型的记录见 [docs/DESIGN.md](docs/DESIGN.md)、[docs/MIGRATION.md](docs/MIGRATION.md)、[docs/VERIFICATION.md](docs/VERIFICATION.md)。

## 功能地图

| 入口 | 功能 |
| --- | --- |
| 今日 | 实时无烟计时、准备期倒计时、下一恢复里程碑、烟瘾/呼吸快捷卡、今日打卡、预计节省与少吸支数、个人理由笺、最近徽章、设置 |
| 应对 | 3 种呼吸节律、动态呼吸圆、呼吸自动保存、90 秒陪伴计时、理由与洞察、烟瘾结果记录、编辑/删除、最近记录、全部记录与筛选 |
| 足迹 | 月历、无烟/吸烟/未记录状态、补记/编辑/删除打卡、当天烟瘾/呼吸摘要、日记搜索、连续无烟统计 |
| 成长 | 累计节省 Hero、数据趋势（7/30/90/365 天 × 烟瘾/心情/吸烟/省钱）、打卡习惯、烟瘾触发与应对胜率、阶段报告、心愿清单、身体恢复时间轴、身体感受、成就徽章 |
| 设置 | 计划、起点与基准、戒烟理由、重新开始、主题、每日提醒、桌面小组件、导出/恢复/自动快照、清空全部记录 |

## 技术栈与工程结构

- Kotlin `2.0.21`，Jetpack Compose BOM `2024.10.01`，Material 3，Navigation Compose `2.8.4`
- Android Gradle Plugin `8.7.3`，Gradle `8.9`（仓库内提供 wrapper），JDK 17
- `compileSdk 35` / `targetSdk 35` / `minSdk 26`（Android 8.0+）
- 持久化：原生 `SQLiteOpenHelper`，数据库 `quitsmook.db`，未引入 Room 等注解处理器；逻辑层与 UI 解耦
- 无第三方图表、网络、图片加载库；除 AndroidX / Kotlin 外没有运行时依赖

```text
app/src/main/
├─ java/com/quitsmook/app/
│  ├─ MainActivity.kt / QuitSmokeApp.kt
│  ├─ data/          # 模型、SQLite、兼容原版公式的统计引擎、业务仓库、备份编解码
│  ├─ system/        # 本地提醒、AlarmManager 广播、开机/时区重排
│  ├─ widget/        # 三种 RemoteViews 桌面小组件
│  └─ ui/
│     ├─ AppViewModel.kt / AppNavigation.kt
│     ├─ components/ # 卡片、按钮、标签、评分、底部表单、徽章与环形进度
│     ├─ screens/    # 引导、今日、应对、足迹、成长及全部二级页面
│     └─ theme/      # 全量色彩、字体、形状与深色主题
├─ res/              # 主题、图标、小组件布局与 provider 配置
└─ assets/           # 沿用原版的 milestones.json 与 badges.json
app/src/test/        # 纯 JVM 单测：规范 JSON、SHA-256、格式化
app/src/androidTest/ # 数据逻辑仪器测试 + 可选演示数据生成器
docs/                # 设计、迁移、验证与截图
```

## 构建

环境要求：JDK 17、Android SDK Platform 35、Build-Tools 35.0.0（以及 platform-tools）。设置 `JAVA_HOME` 与 `ANDROID_HOME` 后：

```powershell
.\gradlew.bat assembleDebug
```

如果本机已有可用的 Gradle 8.9+（例如 `C:\Users\china\Desktop\tools\AuthOne\build\tooling\gradle-8.11.1\bin\gradle.bat`），也可以直接：

```powershell
gradle assembleDebug
```

产物位于 `app/build/outputs/apk/debug/app-debug.apk`；已整理的调试安装包位于 [dist/QingXi-2.0.0-debug.apk](dist/QingXi-2.0.0-debug.apk)。

安装到已连接的设备或模拟器：

```powershell
adb install -r dist\QingXi-2.0.0-debug.apk
adb shell am start -n com.quitsmook.app/.MainActivity
```

## 测试

```powershell
# 纯 JVM 单元测试（8 项）
.\gradlew.bat testDebugUnitTest

# 编译并安装仪器测试 APK
.\gradlew.bat assembleDebug assembleDebugAndroidTest
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb install -r app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk

# 直接在设备上运行数据层仪器测试
adb shell am instrument -w -r com.quitsmook.app.test/androidx.test.runner.AndroidJUnitRunner
```

本机可以使用真实 Android 模拟器（API 33 x86_64）进行验证；具体结果与限制记录在 [docs/VERIFICATION.md](docs/VERIFICATION.md)。

## 旧版备份恢复步骤

1. 在原 Qt 版本中打开「设置 → 备份与恢复」，导出完整备份 JSON 到旧手机可访问的位置。
2. 把 JSON 文件传到新手机或本机。
3. 打开清息：如果是首次启动，在第 4 步点击「已经有旧版备份？从本地 JSON 恢复」；如果已有数据，进入「设置 → 备份与恢复 → 从文件恢复」。
4. 选择文件，核对恢复提示，确认后应用会先创建本地快照，再校验 `app/version/schema`、数据表数量、字段和 SHA-256，之后在事务中替换当前数据。
5. 如果文件被截断、被修改或来自不兼容版本，应用会拒绝导入并保持原数据不变。

注意：旧版应用私有目录中的 `quitsmook.db` 不能被 Android 新版直接读取（系统沙箱限制），必须先从旧版导出 JSON。新旧签名一般不同，覆盖安装前请先备份；推荐先卸载旧调试版或按其说明迁移。

## 已验证与待验证

已在 API 33 x86_64 模拟器上完成构建、冷启动、4 步引导、首页一键打卡、打卡表单保存、呼吸练习开始/暂停/结束、深浅主题切换、提醒调度/送达/重排、系统文件选择器导出；8 项 JVM 单测、6 项数据层仪器测试（含**用原 Qt 代码实际导出并导入**的真实备份测试）通过，Lint 0 errors。完整记录见 [docs/VERIFICATION.md](docs/VERIFICATION.md)。

仍需在真实设备上确认的项目：

- 厂商 ROM 对通知、后台任务、开机重排和精确度的差异；
- 不同启动器下三种桌面小组件的实际尺寸、点击跳转与刷新延迟；
- 系统备份/换机时的手动 JSON 文件选择器交互；
- 长时间后台恢复、跨时区/夏令时边界与极大数据量的实际性能；
- 正式分发前的签名密钥与 release 构建配置。

## 说明与边界

- 计时、金额、营养/健康时间轴都是估算，不构成医疗建议；健康说明沿用原版参考来源（WHO、NHS、CDC）并保留免责声明。需要帮助时，请联系当地戒烟门诊或医生。
- 成就徽章与恢复时间轴是自我鼓励工具，不应成为新的压力来源；漏记、复吸和重新开始都不会抹去既有记录。
- 当前交付的 APK 使用调试签名，仅用于安装试用与验收；长期分发前请配置并妥善保管自己的正式签名密钥。
