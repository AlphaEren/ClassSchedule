<div align="center">

# ClassSchedule 课表

**一个轻量、好看、注重隐私的 Android 课表应用**
教务导入 · 截图识别 · 今日页 · 上课提醒 · 桌面小部件 · 多课表

[![Release](https://img.shields.io/github/v/release/AlphaEren/ClassSchedule?style=flat-square&label=release&color=4F7CFF)](https://github.com/AlphaEren/ClassSchedule/releases/latest)
[![License](https://img.shields.io/badge/license-MIT-green?style=flat-square)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84?style=flat-square&logo=android&logoColor=white)](#)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.3-7F52FF?style=flat-square&logo=kotlin&logoColor=white)](#)
[![Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)](#)

[**下载最新版**](https://github.com/AlphaEren/ClassSchedule/releases/latest) · [功能](#功能) · [截图](#截图) · [构建](#快速开始) · [隐私](#隐私)

</div>

| 课表 | 今日 | 课表管理 |
|:---:|:---:|:---:|
| <img src="docs/screenshots/home.webp" width="230"> | <img src="docs/screenshots/today.webp" width="230"> | <img src="docs/screenshots/timetables.webp" width="230"> |
| `‹ 第N周 ›` 单步 + 左右滑动翻周 | 下一节课、今日课程、明日预告 | 多课表 / 多学期，历史自动归档 |

| 导出与分享 | 提醒与全局设置 |
|:---:|:---:|
| <img src="docs/screenshots/export.webp" width="230"> | <img src="docs/screenshots/settings.webp" width="230"> |
| 长图、CSV、JSON、`.ics`、分享口令 | 上课提醒、深色模式、英文界面 |

## 功能

### 课表

- **翻周**：标题 `‹ 第N周 ›` 单步切换，课表区域左右滑动一页一周；顶栏可上下收起，内容区更高
- **课程展示**：多时间段分组、单双周、跨节次、真实冲突左右平分并标三角；同门课程同一颜色，不同课程颜色不重复
- **非本周**：默认淡显 + 带边框的「非本周」标签，可一键隐藏非本周课程
- **空课表**：未导入时显示引导卡片，可导入教务、手动添加或直接载入示例课表
- **外观**：约 20 项可调（格子样式、透明度、节次行高、留白、周六日、模糊等），在课表设置里实时预览
- **主题**：浅色 / 深色 / 跟随系统

### 课程管理

- 手动添加、编辑、删除课程；多时间段、单双周、备注（支持「仅本周」和「所有周」两套独立备注）
- 长按课表空格子，直接按该格星期 / 节次新建课程
- 课程详情展示「共 x 周 · 已上 y 周 · 剩 z 周」进度
- 课程列表支持搜索、按星期筛选

### 导入

- **学校教务导入**：内置浏览器登录后自动识别，5 级管线
  `接口抓包 → 课表格子 → 指定容器 → 表格网格 → 位置聚类`
  一次拿到全学期课程、精确节次、单双周、当前周与开学日期；识别不出自动重试「查询 / 我的课表」
- **图片识别**：选择课表截图，ML Kit 中文 OCR 离线识别（实验功能，导入前可核对列表，原文可展开）
- **文件导入**：Excel / CSV、JSON 备份、HTML 网页源码
- **文本导入**：粘贴 CSV 文本、JSON 备份或分享口令

### 今日与提醒

- **今日页**：下一节课（含倒计时）、今日课程、明日预告；点课程直达编辑
- **上课提醒**：课前系统通知，提前 5 / 10 / 15 / 30 分钟可选；支持发送测试通知；开机、时区 / 时间变更后自动重排
- **桌面小部件**：「今日课程」与「下一节课」（显示当前 / 下一节、时间、地点与倒计时）
- **导出与分享**：课表长图、保存到相册、CSV、JSON 备份、`.ics` 日历文件、分享口令（`CS1:` 前缀，粘贴到导入页即可）

### 多课表与数据

- 多课表 / 多学期管理：新建空白课表、复制、重命名、删除、切换到任意一份
- 手动导入新课表时旧内容自动存入历史（最多保留 20 份），随时切回复用
- 本地 JSON 存储 + 自动从旧版本迁移；所有数据只保存在设备上，卸载即删除

### 语言

- 简体中文 / English / 跟随系统，设置即时生效

## 快速开始

环境要求：**JDK 17**、**Android SDK 36**，构建脚本使用仓库内的 `gradlew`。

```bash
git clone https://github.com/AlphaEren/ClassSchedule.git
cd ClassSchedule

# 本地 Android SDK 路径
echo "sdk.dir=/path/to/Android/Sdk" > local.properties
```

```bash
./gradlew :app:assembleDebug      # 调试包
./gradlew :app:testDebugUnitTest  # 单元测试（51 个用例）
./gradlew :app:assembleRelease    # 发布包（R8 + 资源压缩）
```

> `release.jks`、`local.properties`、`PROGRESS.md`、`snapshots/` 已加入 `.gitignore`，不会入库。
> 发布包只包含 `arm64-v8a` 与 `x86_64`，Android 8.0（API 26）及以上可安装。

## 工程结构

```
app/src/main/java/com/lorat/classschedule/
├── data/                 # 模型 / 仓库 / 导入解析 / OCR / 日历 / 分享口令 / 提醒 / 日志
│   ├── TimetableExtractor.kt   # 网页 / JSON → 课表模型（5 级识别管线）
│   ├── OcrTimetable.kt         # 截图 OCR → 课表
│   ├── ScheduleRepository.kt   # 课表读写与多课表存储（JSON）
│   ├── TodayAgenda.kt          # 今日 / 明日 / 下一节课
│   ├── IcsIo.kt                # .ics 日历导出
│   ├── ShareCode.kt            # CS1: 分享口令编解码
│   ├── ClassReminder.kt        # 上课提醒通知与 AlarmManager 调度
│   └── AppLog.kt               # 本地脱敏日志
├── ui/
│   ├── components/             # AppUI 统一组件（顶部栏、卡片、按钮、输入框）
│   ├── timetable/              # 课表主页、格子、日期栏、课表管理
│   ├── today/                  # 今日页
│   ├── course/                 # 课程列表 / 编辑 / 详情
│   ├── imports/                # 导入页（CSV / JSON / 图片 / 文本）
│   ├── settings/               # 全局设置、课表设置、上课时间
│   ├── webimport/              # 学校教务导入流程
│   ├── NetSniffer.kt           # 内置浏览器抓包脚本
│   └── TimetableImage.kt       # 课表长图渲染 / 保存相册
├── widget/               # 桌面小部件（RemoteViews）
├── i18n/                 # 中文 → English 文案映射
└── theme/                # 主题与深色模式

tools/js-harness/         # 不用模拟器的识别回归（无头 Chrome + 脱敏样例）
docs/                     # 参考文档与 README 截图
```

## 教务导入原理

1. 内置 WebView 打开学校教务页面，用户自己登录；
2. 注入抓包脚本收集 XHR / 页面 HTML；
3. `TimetableExtractor.kt` 按顺序尝试 5 种识别方式：
   - **接口抓包**：XHR 返回 JSON，按字段别名解析课程、节次、周次、当前周与开学日期；
   - **课表格子 / 指定容器 / 表格网格**：定位课表表格并提取单元格（课程名 / 教师 / 周次 / 教室）；
   - **位置聚类**：没有标准表格时按文字坐标归纳行列；
4. 结果写入本地 JSON，之后每次打开静默更新；手动导入会把旧课表存入历史。

**导入失败排查**：优先用 `tools/js-harness` 在电脑上复现，区分「没抓到数据」还是「抓到但解析规则不匹配」。
提 issue 时请附**脱敏后**的 JSON / 截图，不要带真实学号、姓名、校名、教室号。

## 图片识别（OCR）

- 基于 ML Kit 中文 OCR，完全离线；
- 使用词级坐标、表头星期行、节次刻度切行带、同格多课拆分；无节次刻度时按纵坐标聚类兜底；
- 目前为实验功能，结果受截图分辨率与排版影响，导入前请核对识别列表。

## 识别回归（tools/js-harness）

把识别 JS 注入 `cases/*.html`，用无头 Chrome 跑一遍并打印识别结果，无需模拟器。

```powershell
cd tools/js-harness
powershell -ExecutionPolicy Bypass -File .\run.ps1
powershell -ExecutionPolicy Bypass -File .\run.ps1 -filter "b_*"
```

10 个用例覆盖：标准表格、卡片网格、jwglxt、非课表、竖排节次、无表头、一格多课、XHR 数据、教务 SaaS、kbpro SPA。
详细期望见 [`tools/js-harness/README.md`](tools/js-harness/README.md)。

## 隐私

- 教务导入与应用使用全部在本机完成，不上传账号密码与课表；
- 数据以 JSON 保存在 App 私有目录，卸载即删除；
- 本地日志只写文件、不联网，不记录课程名 / 老师 / 地点，网址会做脱敏（去掉查询串）；
- 问题反馈 / 日志中不包含学校与个人信息；收集问题用例时请自行脱敏；
- `release.jks` 与任何密钥都不会入库。

## 构建与发布

- 版本号：语义化 `MAJOR.MINOR.PATCH`，1.0 之前为 `0.x.y`；`versionCode` 每次发布 +1；
- 流程：单测 → release 装机自测 → 改 `app/build.gradle.kts` → commit（中文）→ `git tag vX.Y.Z` →
  push → `gh release create` 附 `app-release.apk`；
- Release 说明按「新增 / 优化 / 修复」分组；R8 + 资源压缩已开启（keep 规则见 `app/proguard-rules.pro`）。

## 贡献

- 新功能 `feature/*`，修复 `fix/*`，发布准备 `release/*`；
- 提交信息用中文，写清楚改了什么；
- 适配新教务系统时请同时补 `tools/js-harness` 用例和脱敏样例；
- PR 前跑一遍 `:app:testDebugUnitTest`。

## 常见问题

- **导入后课程挤在一起**：多半是节次字段没识别到，可在「上课时间」里手动调整节次时间；
- **周次偏移**：部分系统周次位图第 0 位是开学前那一周，需要忽略；
- **跨节识别成单节**：检查教务系统的节次时间字段是否与识别规则匹配；
- **日志在哪**：`/sdcard/Android/data/com.lorat.classschedule/files/logs/`，按天保存最近 7 天。

## 许可证

[MIT](LICENSE) © 2026 AlphaEren

感谢 WakeUp 课程表在 UI / 交互上的启发；OCR 基于 Google ML Kit 中文识别。
