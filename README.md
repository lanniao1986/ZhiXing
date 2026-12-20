<div align="center">

<img src="docs/screenshots/home.jpg" width="230" alt="知行 · 首页" />

# 知行 ZhiXing

**不只是记录时间，而是在你刷手机的时候，轻轻把你拉回来。**

本地优先的 Android 原生时间管理 + 主动行为干预应用  
Kotlin · Jetpack Compose · Room · Hilt · 无需账号 · 零联网权限

[![Platform](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-3DDC84?flat-square&logo=android&logoColor=white)](#快速开始)
[![Kotlin](https://img.shields.io/badge/Kotlin-1.9.24-7F52FF?flat-square&logo=kotlin&logoColor=white)](#技术栈)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?flat-square&logo=jetpackcompose&logoColor=white)](#技术栈)
[![Version](https://img.shields.io/badge/Version-1.2.0-35B8A4?flat-square)](#版本)
[![No Internet](https://img.shields.io/badge/Permission-INTERNET%20not%20requested-6B7280?flat-square)](#隐私与权限)

</div>

---

## 这是什么

**知行**是一款「本地优先」的 Android 个人时间管理与主动行为干预应用。它把 **每日计划 → 行为守护 → 及时干预 → 作息闹钟 → 统计复盘 → 成长积分** 收进同一个应用里，所有数据只存在手机本地的 SQLite 数据库，不需要注册账号，也没有申请网络权限。

市面上的屏幕时间工具和待办应用大多只做「记录」：告诉你今天刷了多久，然后呢？知行的设计原则是——

> **Do not simply track, but intervene.** 不只统计，更要干预。

当你连续刷抖音、哔哩哔哩或游戏达到阈值（默认 5 分钟），吉祥物「小知」会**直接浮在当前应用上方**，挡住屏幕问你一句：「已经刷了 5 分钟抖音啦」。主按钮 **「关掉抖音，去学习」** 会收起娱乐应用并把你送到知行今日计划（或你设定的学习目标应用）；次按钮 **「再刷 5 分钟」** 则给你一个体面的缓冲，到点仍在刷会立刻再次提醒。

「知」是看清自己的时间去了哪，「行」是在看清之后做出一点不一样的选择。

## 核心闭环

```mermaid
flowchart LR
    A["🎯 目标设定"] --> B["🗓️ 每日 / 每周计划"]
    B --> C["👁️ 行为守护<br/>UsageStats 会话切分"]
    C --> D{"连续使用娱乐应用<br/>达到阈值？"}
    D -- "否" --> C
    D -- "是" --> E["💬 小知悬浮提醒"]
    E -- "关掉 · 去学习" --> F["今日计划 / 学习目标应用"]
    E -- "再刷 N 分钟" --> G["延后计时 · 到点仍在刷则再次提醒"]
    G --> E
    F --> H["📊 全天时间账本 + 统计"]
    H --> I["🌱 积分 · 成就 · 每日复盘"]
    I --> A
    B --> J["⏰ 作息闹钟 / 睡眠锁"]
    J --> H
```

## 界面预览

| 首页 | 计划 · 周视图 | 统计 · 全天账本 | 成长 |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/home.jpg" width="210" alt="首页"> | <img src="docs/screenshots/plan-week.jpg" width="210" alt="计划周视图"> | <img src="docs/screenshots/stats.jpg" width="210" alt="统计"> | <img src="docs/screenshots/growth.jpg" width="210" alt="成长"> |
| **计划 · 日视图** | **作息小窝** | **娱乐超时悬浮提醒** | **设置 · 干预规则** |
| <img src="docs/screenshots/plan-day.jpg" width="210" alt="计划日视图"> | <img src="docs/screenshots/rhythm.jpg" width="210" alt="作息"> | <img src="docs/screenshots/intervention-overlay.jpg" width="210" alt="悬浮提醒"> | <img src="docs/screenshots/settings.jpg" width="210" alt="设置"> |

## 功能特性

### 🗓️ 计划：一周安排一眼看清
- **24 小时时间轴**：点空白格即可新建任务，按最近的 15 分钟吸附（半点虚线与刻度可见）；支持拖动改时，任务详情可开始专注、完成、顺延、编辑或删除。
- **周视图**：周一到周日 7 张日期卡，直接看到每天几项、预计多久、完成多少；任意一天可快捷「＋ 添加」，点卡片进入当天时间轴；空着的一周可一键「沿用上周」，只填充还没安排的日子。
- **统一的新建任务表单**：首页与计划页共用同一个 `TaskCreateForm`——安排日期（今天 / 明天 / 后天 / 之后几天）、开始时间（24h 时钟选择器 + 5 分钟步进）、预计时长、分类、优先级、关联目标都在保存前选好，不再出现「没设过却出现的时间」。
- **目标管理**：为任务关联学习 / 运动等目标，周视图顶部显示目标数。

### 👁️ 行为守护与主动干预
- **守护条件自检**：使用情况访问、通知、悬浮提醒、电池优化、前台服务 5 项条件逐条引导，全部就绪显示 `5/5 · 守护进行中`。
- **会话切分**：基于 UsageStats 识别前台应用，同一应用内跳页不切碎、锁屏结束、跨午夜正确切分，按会话落库。
- **提醒名单**：从已安装应用里多选添加，每个应用各自拥有一条规则（首次提醒 5 分钟 / 每 10 分钟重复 / 延后 5 分钟，可按应用修改），可单独开关或「取消提醒」。
- **悬浮提醒卡片**：`TYPE_APPLICATION_OVERLAY` 全屏遮罩卡片，吞掉底层点击——避免一边看提示一边继续刷。支持「关掉 ●●，去学习」直接打开你选定的**学习目标应用**（未设置时回到知行今日计划页）；未授权悬浮窗时自动降级为带按钮的高优先级通知。
- **延后与幂等**：「再刷 N 分钟」期间静默，到点仍在刷立即再次提醒并累计时长；提醒 / 延后 / 转学习等事件流水幂等写入，重复点击不会重复计数。
- **国产 ROM 兼容**：针对 vivo OriginOS 后台冻结（cgroup freeze）给出「允许后台耗电」引导；轮询在 IO 协程中执行，不占主线程；后台拉起 Activity 采用「先拉起再收起悬浮窗」满足可见窗口要求。

### ⏰ 作息：闹钟与睡眠锁
- **起床 / 睡觉闹钟**：`setAlarmClock` 精确闹钟 + 全屏响铃页，延后次数与警告阈值可调，延后达上限会弹出「小知提醒你」警告框。
- **睡眠锁**：确认睡觉后启动前台锁定服务，到起床时间前不显示解锁按钮；来电 / 通话期间通过系统音频模式（无需电话权限）自动让出通话界面，挂断后自动拉回。
- **显式退出通道**：锁定页底部「长按这里 3 秒可退出睡眠锁」，确认后立即解除并停止服务，不会被意外困住。
- **睡眠记录**：睡觉 / 起床自动写入睡眠会话，成为统计页「全天时间账本」的一部分。

### 📊 统计：把一天的时间算清楚
- **全天时间账本**：以「今天已过去的时间」为总账——**睡眠 + 各分类应用使用 + 专注 + 闲置（没玩手机的时间）**，没玩手机的日子也能看清时间去了哪。
- **可视化**：今日概览四宫格、时间分布环形图（含合计校验的图例）、近 7 / 14 天学习与娱乐趋势柱状图、应用使用排行、干预行为统计。

### 🌱 成长：让每一次坚持被看见
- 成长积分与等级进度、7 个动态成就徽章、每日复盘五问（emoji 评分 + 三个小问题）、积分流水与历史复盘；完成任务、写复盘都会即时入账且幂等防重复。

### 🔒 隐私与上架合规
- **首启隐私同意页**：未勾选「同意并继续」按钮保持置灰；可先阅读《隐私政策》《权限使用说明》（支持系统返回键回到同意页）；「不同意，退出应用」直接退出。
- **随时撤回**：设置页「隐私与合规」可查看全文、联网说明，并一键「撤回同意并退出」——同时停止监控、睡眠锁、取消闹钟并解除锁定。
- **未同意即不运行**：监控服务、睡眠锁、开机恢复、闹钟接收器均检查同意状态。
- **零联网**：未申请 `INTERNET` 权限，无任何第三方 SDK、无广告、无统计上报；`allowBackup="false"`。
- **权限精简**：仅 9 项权限（见下文），已移除 `READ_PHONE_STATE`、`REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`、`QUERY_ALL_PACKAGES` 三项敏感 / 高风险权限。
- **发布包**：正式签名 + R8 混淆与资源收缩，release APK 约 1.4 MB；上架材料见 `store/`。

### 🎨 视觉
- 原创「清新可爱」视觉系统：薄荷奶绿主色 + 粉彩点缀、大圆角卡片、明暗双主题；吉祥物「小知」（奶油团子 + 小芽 + 腮红）由 Canvas 绘制，出现在首页、成长、空状态、响铃、锁屏与悬浮卡片中。
- 自适应应用图标（Android 13+ 单色主题图标）与通知栏小图标均为小知轮廓。

## 技术栈

| 项目 | 选择 | 版本 |
| ---- | ---- | ---- |
| 语言 | Kotlin | 1.9.24 |
| UI | Jetpack Compose + Material 3 | BOM 2024.06.00 |
| 架构 | MVVM + Repository + Hilt | Hilt 2.51.1 |
| 数据库 | Room + SQLite（15 张表，含 v1→v2 迁移） | 2.6.1 |
| 异步 | Coroutines + Flow | 1.8.1 |
| 构建 | AGP / Gradle / KSP | 8.5.2 / 8.7 / 1.9.24-1.0.20 |
| SDK | minSdk 26 / targetSdk 35 | Android 8.0 – 15 |

## 架构与目录

```
app/src/main/java/com/zhixing/app/
├── MainActivity.kt / ZhiXingApplication.kt   入口、隐私同意门卫、深链
├── ui/
│   ├── theme/          ZXColors 粉彩色板、明暗主题、圆角/字重体系
│   ├── components/     通用组件库（CuteCard / PillButton / StepperRow / …）+ 吉祥物 Mascot
│   ├── home/ plan/ rhythm/ statistics/ growth/ monitor/ settings/ alarm/
│   │                   七个页面 + 现代 ViewModel（StateFlow 单向数据流）
│   └── privacy/        隐私政策正文、首启同意页、文档页
├── navigation/         底部 5 入口（首页/计划/作息/统计/成长）+ 二级页（行为守护/设置）
├── monitor/            UsageProbe / SessionStore / MonitorService / InterventionEngine /
│                       InterventionOverlay / InterventionReceiver / BootReceiver
├── alarm/              AlarmScheduler / AlarmReceiver（精确闹钟 + 全屏意图）
├── lock/               SleepLockService / SleepLockActivity / SleepLockAccessibilityService
├── core/
│   ├── model/          Entities.kt（13 张表）+ SleepEntities.kt（2 张表）+ StatsProjections
│   ├── database/       ZhiXingDatabase + 4 个 DAO
│   ├── common/         DateUtils / AppCategorizer / PrivacyPrefs
│   └── designsystem/
├── data/repository/    ZhiXingRepository（统一数据出口，预留 AI 扩展）
└── di/                 DatabaseModule（Hilt）
store/                  上架材料：隐私政策、权限说明与审核材料
docs/                   开发日志、README 截图
```

**分层**：UI（Compose）→ ViewModel（StateFlow）→ Repository → Room DAO；后台监控 `MonitorService` 与 `InterventionEngine` 只通过 Repository 落库，和 UI 共用同一份数据与幂等规则。所有异步状态更新采用「先算局部变量，再 `_uiState.update { it.copy(...) }` 原子合并」，避免 Room Flow 回流被旧值覆盖。

## 快速开始

### 环境要求
- JDK 17
- Android SDK Platform 35 + Build-Tools
- 设备 / 模拟器 Android 8.0（API 26）及以上

### 构建

```bash
git clone https://github.com/lanniao1986/ZhiXing.git
cd ZhiXing
./gradlew assembleDebug            # 调试包：app/build/outputs/apk/debug/app-debug.apk
```

国内网络环境：`settings.gradle.kts` 与 `gradle-wrapper.properties` 已配置阿里云 / 腾讯云镜像，无需额外代理。

**Release 构建（可选，自签名）**：仓库不包含签名密钥。如需构建 release 包，请自行生成密钥库并在项目根目录创建 `keystore.properties`（已被 `.gitignore` 忽略）：

```properties
storeFile=keystore/zhixing-release.jks
storePassword=你的口令
keyAlias=你的别名
keyPassword=你的口令
```

```bash
./gradlew assembleRelease          # 正式包：R8 混淆 + 资源收缩 + 签名
./gradlew assembleStaging          # 预发布验证包：同签名同混淆，包名加 .staging，可与调试包并存
```

> 离线环境可加 `--offline --no-daemon`。若仅修改调试功能，使用 `assembleDebug` 即可，debug 包默认用调试签名。

### 安装到设备

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### 首次使用需要开启的系统能力

| 能力 | 用途 | 入口 |
| ---- | ---- | ---- |
| 使用情况访问（`PACKAGE_USAGE_STATS`） | 识别前台应用、切分会话 | 设置 → 行为守护 |
| 通知（`POST_NOTIFICATIONS`） | 常驻守护通知、提醒通知、闹钟 | 首次启动 / 行为守护 |
| 悬浮窗（`SYSTEM_ALERT_WINDOW`） | 在娱乐应用上方弹出小知卡片 | 行为守护 |
| 精确闹钟（`SCHEDULE_EXACT_ALARM`） | 起床 / 睡觉闹钟准点响铃（拒绝时自动降级） | 作息 |
| 无障碍服务（可选） | 仅用于睡眠锁期间拦截按键，不读取屏幕内容 | 作息 → 锁屏按键拦截 |
| 忽略电池优化（只读查询） | 引导把知行加入系统后台白名单 | 行为守护 / 作息 |

**国产 ROM 提示（以 vivo X300 / OriginOS Android 15 实测为例）**
- 系统「设置 → 电池 → 后台耗电管理 → 知行」请选 **「允许后台耗电」**（「智能控制」会在锁屏后冻结进程，导致监控停摆），并允许自启动。
- 若 `adb install` 被纯净模式拦截，可在手机上确认安装，或临时关闭纯净模式后重试。
- 通知栏图标由系统缓存，升级后如仍显示旧图标，重启手机即可刷新。

## 隐私与权限

**权限清单（共 9 项，均与核心功能一一对应）**

| 权限 | 用途 |
| ---- | ---- |
| `PACKAGE_USAGE_STATS` | 前台应用识别与会话切分（需在系统设置中手动授权） |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_SPECIAL_USE` | 行为守护与睡眠锁前台服务 |
| `POST_NOTIFICATIONS` | 守护通知、干预通知、闹钟通知 |
| `SYSTEM_ALERT_WINDOW` | 娱乐超时悬浮提醒卡片 |
| `RECEIVE_BOOT_COMPLETED` | 开机恢复守护与闹钟 |
| `SCHEDULE_EXACT_ALARM` | 作息闹钟准点触发 |
| `VIBRATE` / `WAKE_LOCK` | 提醒震动、响铃点亮屏幕 |

**数据去向**：所有数据保存在应用私有目录（Room / SQLite 与 SharedPreferences），不申请网络权限、不集成统计 / 广告 / 推送 SDK，不向任何第三方提供数据。卸载即清除。

完整文案见 [`store/隐私政策.md`](store/隐私政策.md) 与 [`store/权限说明与审核材料.md`](store/权限说明与审核材料.md)。开发者：曦 · 联系邮箱：[zx_8623@163.com](mailto:zx_8623@163.com)。

## 版本

| 版本 | 内容 |
| ---- | ---- |
| **v1.2.0**（versionCode 3） | 首个公开版本：完成阶段一至十三全部功能；首启隐私同意与撤回、权限精简至 9 项、睡眠锁显式退出、R8 + 正式签名发布配置。Release APK 约 1.4 MB，见仓库 **Releases**。 |
| v1.1.0（versionCode 2） | 通知栏小知图标；首页与计划页统一新建任务表单（可选日期与开始时间）。 |
| v1.0.x（versionCode 1） | 阶段一至十一：工程基础、时间轴、监控与干预、统计与成长、作息闹钟与睡眠锁、周计划、全天时间账本。 |

## 已知限制

- 睡眠锁为**应用级全屏锁定**，不是设备管理员 / Device Owner 级锁定；紧急通话与系统紧急功能始终可用，来电 / 通话时自动让出。
- 无障碍服务为可选能力，仅用于睡眠锁按键拦截，不读取屏幕内容，可随时关闭；关闭后锁屏仍可通过返回键 / HOME 键后由看门狗拉回。
- 真实来电让出锁屏的逻辑已按系统音频模式实现，但尚未用真实来电做自动化回归。
- 不同厂商 ROM 的后台策略差异较大，长时间后台守护依赖系统电池白名单（见上文提示）。
- 尚未实现数据备份 / 导出与多设备同步（本地优先的取舍）。

## 开发日志

完整的阶段记录、踩坑与真机验收明细见 [`docs/开发日志.md`](docs/开发日志.md)——包括 vivo X300 上后台冻结（cgroup freeze）的定位、后台启动限制的处理、R8 下状态竞态的修复过程等。

## 路线图

- [ ] 专注计时（番茄钟）页面落地
- [ ] 逐日时间账本趋势（含睡眠 / 闲置的历史曲线）
- [ ] 周计划模板复用与更灵活的重复任务
- [ ] 基于本地结构化数据的 AI 洞察与个性化干预建议（可选、默认关闭）
- [ ] 本地备份 / 导出（加密文件，不经过服务器）

## 许可与声明

- 本仓库当前**未声明开源许可证**（All rights reserved）。如需以 MIT / Apache-2.0 等方式开源，可在仓库根目录添加 `LICENSE` 文件。
- 知行是自律辅助工具，不替代系统级家长控制或医疗建议；是否使用睡眠锁、提醒强度多大，都由你自己决定。
- 签名密钥（`keystore/`、`keystore.properties`）仅保存在作者本地，**绝不入库**；丢失后将无法更新已发布的应用，请妥善备份。

<div align="center">

**知是看清，行是改变。愿你的时间，都花在想去的地方。**

</div>
