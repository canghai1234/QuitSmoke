# QuitSmoke界面实拍

> 本文是 **2.0.0 原型**的历史截图。2.1.2（v3.2 重构）的真实模拟器截图见 [screenshots-v3](screenshots-v3/) 与 [README](../README.md)。

以下截图均来自 **Android 13（API 33）x86_64 模拟器**，由应用在 `1080 × 2280`、`420 dpi` 竖屏下真实运行截取，未使用合成设计稿。除引导与深色主题外，演示数据由 `DemoDataSeederTest` 写入：一个已经走了 120 多天的计划、最近一次吸烟在 6 天前、16+ 次烟瘾记录（含抵抗、吸烟和待补充）、多个心愿、身体感受、呼吸与徽章。

截图仅用于展示界面，演示数据都是虚构的。

## 四个主入口

| 今日 | 应对 | 足迹 | 成长 |
| --- | --- | --- | --- |
| ![今日](screenshots/home.png) | ![应对](screenshots/rescue.png) | ![足迹](screenshots/journal.png) | ![成长](screenshots/growth.png) |

### 今日 · 向下滚动

![今日下半部分](screenshots/home_lower.png)

展示今日打卡、预计节省与少吸支数、留给自己的话、最近成就。

## 核心页面

| 数据趋势 | 阶段报告 | 身体恢复 |
| --- | --- | --- |
| ![数据趋势](screenshots/insights.png) | ![阶段报告](screenshots/reports.png) | ![身体恢复](screenshots/health.png) |

| 心愿清单 | 成就徽章 | 身体感受 |
| --- | --- | --- |
| ![心愿清单](screenshots/goals.png) | ![成就徽章](screenshots/achievements.png) | ![身体感受](screenshots/health_journal.png) |

| 烟瘾记录 | 无烟计划 | 设置 |
| --- | --- | --- |
| ![烟瘾记录](screenshots/craving_history.png) | ![无烟计划](screenshots/plan.png) | ![设置](screenshots/settings.png) |

## 系统集成与数据

| 每日提醒 | 桌面小组件设置 | 备份与恢复 |
| --- | --- | --- |
| ![每日提醒](screenshots/reminder.png) | ![桌面小组件](screenshots/widgets.png) | ![备份与恢复](screenshots/backup.png) |

由 `AlarmManager` 在测试时间 13:18 送达的系统通知（通知渠道 `daily`，每天至多一条）：

<img src="screenshots/reminder_notification.png" alt="系统通知栏中的QuitSmoke提醒" width="340" />

## 底部表单

| 添加心愿 | 打卡编辑（深色） |
| --- | --- |
| ![添加心愿](screenshots/goal_sheet.png) | ![打卡编辑](screenshots/checkin_sheet_dark.png) |

## 深色主题

深色主题不是简单的颜色反转：背景为 `#0F1714`，表面为 `#17231F`，强调色改为更明亮的杏色与鼠尾草绿，Hero 也换成更柔和的松绿渐变。

| 今日（深色） | 设置（深色） | 呼吸练习（深色） |
| --- | --- | --- |
| ![今日深色](screenshots/home_dark.png) | ![设置深色](screenshots/settings_dark.png) | ![呼吸练习深色](screenshots/breathing_dark.png) |

| 应对（深色） |
| --- |
| ![应对深色](screenshots/rescue_dark.png) |

## 首次引导

| 封面 | 起点 | 习惯 | 理由 |
| --- | --- | --- | --- |
| ![引导封面](screenshots/onboarding.png) | ![选择起点](screenshots/onboarding_start.png) | ![吸烟习惯](screenshots/onboarding_habit.png) | ![戒烟理由](screenshots/onboarding_reason.png) |

## 复现方式

```powershell
# 需要 API 33 模拟器/真机已连接
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb install -r app\build\outputs\apk\androidTest\debug\app-debug-androidTest.apk
adb shell am instrument -w -e class com.quitsmook.app.data.DemoDataSeederTest#seedRichDemo `
  -e seedDemo true com.quitsmook.app.test/androidx.test.runner.AndroidJUnitRunner
```

`DemoDataSeederTest` 是可选测试夹具；正常测试运行时会被跳过。它只应在测试设备/模拟器上使用，因为它会清空当前应用数据。
