<div align="center">

<img src="docs/screenshots/logo.png" width="112" alt="Todo">

# Todo

**新拟态风格（Neumorphism）的 Android 每日待办清单**

Kotlin 2.2 · Jetpack Compose · Room · 纯本地存储 · 零权限

![release](https://img.shields.io/github/v/release/aliezXDD/Todo?label=release&color=2ea44f)
![Android](https://img.shields.io/badge/Android-12%2B%20(API%2031)-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)
![Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.02.01-4285F4?logo=jetpackcompose&logoColor=white)
![Room](https://img.shields.io/badge/Room-2.7.2-3DDC84?logo=android&logoColor=white)
![License](https://img.shields.io/badge/License-MIT-yellow.svg)

[**下载最新 APK**](https://github.com/aliezXDD/Todo/releases/latest) ｜ [功能](#功能) ｜ [截图](#截图) ｜ [项目说明](#项目说明) ｜ [更新日志](#更新日志)

</div>

---

因为网上待办软件功能太繁杂、页面不清晰所以自己做了一个，只有待办、预设、备注、统计这些常用功能，下面是AI出来的软件操作、项目相关readme，希望大家用得开心ヾ(≧▽≦*)o

只把「每天列清单 → 打勾完成 → 看完成率怎么变」这一件事做好的待办应用：每天一份清单，常用的事存成预设一键取用，一条全局备注随手记，统计页看最近 30 天的完成率和高频词。

界面是完整的新拟态风格 —— 凸起的卡片、凹陷的输入框、按下去会陷进去的按钮，浅色深色各一套，光影全部用 Canvas 自绘。所有数据只存在手机上，应用**不申请任何权限**（`AndroidManifest.xml` 里没有一条 `<uses-permission>`，连网络权限都没有）。

## 功能

| 模块 | 说明 |
| --- | --- |
| **今日待办** | 勾选完成、按住 `≡` 拖动排序、点条目改内容或删除。设了「截止日期」的条目到期前作为**预留**留在清单里、**不计入完成数**，到截止日当天才与今日待办同等对待 |
| **预设** | 常用待办存成预设：单击编辑、双击直接加为今日待办、长按多选批量添加，支持搜索过滤 |
| **备注** | 全局一条、不随日期清空，关闭面板自动保存 |
| **完成统计** | 最近 30 天柱状图 / 折线图一键切换（没设待办的那天**断开**，不落到 0%）；图下方一张**高频词**卡片，统计已完成待办里最常出现的词；再往下四张卡片：平均完成率、累计完成数、连续全部完成、累计全部完成 |
| **数据管理** | 设置 → 数据管理：把**预设、完成统计、备注**导出成一个 JSON 文件，或从备份导入（导入前逐项列出会被覆盖成什么，可随时取消） |
| **回收站** | 30 天前的待办自动归档（**连截止日期一起留着**），可还原回原日期、或还原成预留待办，也可永久删除（二次确认） |
| **头像** | 首页进度卡右侧可放一张自己的图，用系统相册选择器挑（**不需要相册权限**），挑完可拖动、缩放裁成正方形 |
| **主题** | 跟随系统 / 浅色 / 深色 |

## 常用操作

| 想做的事 | 怎么做 |
| --- | --- |
| 加一条今日待办 | 今日卡片右上角的 `+`；或双击预设页的某条预设 |
| 一条待办写好几行 | 输入框里回车就是**换行**（不是提交）；超过 4 行后框内自己上下滑动，面板高度不变，加完点「添加待办」 |
| 顺手加个截止日期 | 添加面板里点「选择日期」，可以从日历挑也可以手输；加完日期自动清空，方便连着录 |
| 一次加好几条 | 长按预设进入多选，勾选后一次全部添加 |
| 写备注 | 今日卡片右上角那排图标里中间的铅笔 |
| 回看往日清单 | 最左边那颗日历图标（「历史」），按日期从新到旧，保留最近 30 天 |
| 还原删掉的待办 | 设置 → 回收站；长按任意条目可多选批量还原，截止日期会一起回来 |
| 换手机 / 备份 | 设置 → 数据管理 → 导出数据；新设备同一页「导入数据」选那个 JSON |

## 截图

> 每张图**左侧浅色、右侧深色**。

**今日待办**：进度环 + 当天清单 + 底部导航

<img src="docs/screenshots/home-light-dark.jpg" width="420" alt="今日待办">

**添加待办**：面板下半排是「预设选择 ｜ 手动输入」两档，也可以顺手设截止日期；手动输入一有内容，右边那颗按钮就直接变成「添加待办」

<img src="docs/screenshots/addsheet-light-dark.jpg" width="420" alt="添加待办">

**完成统计**：柱状图 / 折线图可切换，没有待办的那天折线断开；下面是词云，再后面是四张累计卡片

<img src="docs/screenshots/stats-light-dark.jpg" width="420" alt="完成统计">

**预设**：常用待办存下来，单击改、双击加、长按多选

<img src="docs/screenshots/presets-light-dark.jpg" width="420" alt="预设">

**备注**：全局一条，关窗即存

<img src="docs/screenshots/note-light-dark.jpg" width="420" alt="备注">

**回收站**：按原日期分组，可还原、也可永久删除

<img src="docs/screenshots/recyclebin-light-dark.jpg" width="420" alt="回收站">

**数据管理**：导出 / 导入预设、统计、备注

<img src="docs/screenshots/datamanagement-light-dark.jpg" width="420" alt="数据管理">

**设置**：主题切换、数据管理、回收站、版本信息

<img src="docs/screenshots/settings-light-dark.jpg" width="420" alt="设置">

**按压反馈**：凸起 → 凹陷是连续过渡，不是透明度或缩放

<img src="docs/screenshots/press-dark.gif" width="270" alt="按压反馈">

## 数据与时间规则

- **一天从凌晨 4 点开始**：00:00–03:59 记在「昨天」，熬夜打卡不会把清单算到新的一天。
- **自动归档**：应用启动时、跨过凌晨 4 点、以及每日定时任务都会补齐统计，并把 **30 天前**的待办移入回收站；回收站里超过 30 天的记录一并清掉（所以一条待办最多可回溯 60 天）。
- **统计是快照**：每日统计写进数据库后不再被重算（归档只补缺失的日子），所以清理待办不会让历史数字变小；只有「最近 30 天」的图表窗口和数据管理导出会随保留期收缩。
- **数据全在本机**：Room（待办、预设、回收站、每日统计）+ DataStore（主题、备注、归档日期）。没有账号，也没有云同步。

## 项目说明

### 技术栈

| 项 | 版本 / 说明 |
| --- | --- |
| 语言 / UI | Kotlin 2.2.10、Jetpack Compose（BOM 2026.02.01）、Material 3 |
| 架构 | 单模块分层 `data` / `domain` / `ui` / `worker` / `util`，业务放在 UseCase |
| 依赖注入 | Hilt 2.59（含 hilt-work） |
| 本地存储 | Room 2.7.2（KSP）、DataStore Preferences 1.1.1 |
| 后台任务 | WorkManager 2.9.0（每日归档） |
| 其他 | Navigation Compose、Coroutines / Flow、`sh.calvin.reorderable` 2.4.0（拖拽排序） |
| 构建 | AGP 9.2.1、Gradle 9.4.1、JDK 17、compileSdk / targetSdk 36、minSdk 31 |

### 目录结构

```
app/src/main/java/com/todo/
├── MainActivity.kt              # 单 Activity，启动闪屏与系统栏
├── TodoApp.kt                   # Application：Hilt 入口 + 启动归档 + 跨天维护
├── data/
│   ├── local/                   # Room 实体 / DAO / 数据库 / DataStore
│   ├── backup/                  # 备份文件的编解码（JSON）
│   └── repository/              # 待办、预设、回收站、统计四个仓库
├── domain/
│   ├── model/                   # 领域模型（含 isDeferred 等规则）
│   └── usecase/                 # 增删改、排序、归档、清理、统计、导入导出
├── ui/
│   ├── component/               # 拟态基础组件（卡片、按钮、弹窗、Toast…）
│   ├── navigation/              # 底部导航与 NavGraph
│   ├── screen/                  # 待办 / 统计 / 预设 / 回收站 / 设置 / 历史 / 数据管理
│   └── theme/                   # 颜色、字体、形状、光影参数、动画参数
├── util/                        # 日期工具（逻辑日）、词云分词、常量
└── worker/                      # 每日归档定时任务
```

### 拟态是怎么画的

- 光影全部用 Compose `Canvas` 自绘（偏移 + `BlurMaskFilter` 模糊），没有引入任何第三方拟态 UI 库。
- 全站统一圆角 **18dp**（勾选框这类小方块用 6dp 的 `Marker`，否则会被 Compose 收敛成正圆）。
- 凸起 = 左上高光 + 右下投影，凹陷 = 反向路径裁剪出的内阴影；按压是「凸起 → 凹陷」的连续过渡。
- 浅色模式下高光只给一档克制的量（纯白在浅灰底上会显脏），深色模式才用更亮的描边；弹窗面板统一用纯黑投影，避免右下角泛出一圈蓝光。

### 构建

需要 JDK 17+ 与 Android SDK Platform 36。

```bash
# 调试包
./gradlew assembleDebug        # Windows: gradlew.bat assembleDebug

# 正式包（需先配置签名，否则产物未签名）
./gradlew assembleRelease
```

发布签名从 **`local.properties`**（已被 `.gitignore` 忽略）或同名环境变量读取：

```properties
RELEASE_STORE_FILE=../todo-release.jks
RELEASE_STORE_PASSWORD=******
RELEASE_KEY_ALIAS=******
RELEASE_KEY_PASSWORD=******
```

到 [Releases](https://github.com/aliezXDD/Todo/releases/latest) 下载 APK 直接安装，要求 **Android 12（API 31）及以上**；后续版本与旧版同一签名，**可以直接覆盖安装并保留数据**。

## 更新日志

完整说明见 [Releases](https://github.com/aliezXDD/Todo/releases)。

### v1.5.0（2026-11-28）

- 待办**支持多行**：回车只换行，超过 4 行框内自己上下滑动；去掉「回车即添加」
- 添加面板的按钮排到内容下方，与编辑面板逐行对齐（标题 → 输入框 → 截止日期 → 按钮）
- 历史页与待办保留期都从 7 天改为 **30 天**
- 统计页修好「某天一条待办都没有却画在 0%」的问题：那天直接断开
- 图表下方新增**词云**（铺满整块、同色系深浅），图表高度收窄一档
- 新增设置 → **数据管理**：导出 / 导入预设 + 完成统计 + 备注
- 回收站**连截止日期一起存**（数据库升到 v3），还原时按原语义还原、超期会提示已放到今天
- 浅色模式补回左上高光、弹窗暗影改纯黑

### v1.4.4（2026-11-07）

首页「往日记录」收进今日卡片右上角（历史 / 备注 / 添加）；添加时可直接设截止日期；界面日期统一成 `2026.11.7` 点分写法；修掉主色按钮按下发暗、卡片高亮被切平等问题。

### v1.4.3（2026-10-13）

新增**头像**（可换图、可恢复默认）；截止日当天起不再算预留、与今日待办并列计数；修掉预留到期那天的统计缺行。

### v1.4.2（2026-09-27）

新增**截止日期**（期限内为预留、不计入任何一天的统计）；备注面板可下滑关闭、键盘弹起不再抖；添加面板改为「预设选择 / 手动输入」两档。

### 更早版本

v1.0 – v1.4.1：拟态组件体系、每日统计与图表、预设、回收站、备注、主题切换等逐步成型，并把「一天」统一到凌晨 4 点。

## 已知限制

- 仅支持竖屏，界面按竖屏排版。
- 没有云同步：换机靠数据管理导出的 JSON（不含待办本身，只含预设、统计、备注）。
- release 构建未开启代码压缩（`isMinifyEnabled = false`）。

## 许可证

本项目基于 [MIT License](LICENSE) 开源，Copyright © 2026 aliezXDD。
