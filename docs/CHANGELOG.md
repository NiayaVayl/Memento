# Changelog

本文件记录 Memento 每个阶段的用户可见变化、工程变更与重要修复。格式参考 Keep a Changelog。

## [Unreleased] - 2026-12-15 · UI 质感升级（Phase 0 迭代）

### Added

- 品牌与展示字体：Instrument Serif（拉丁品牌词）+ Noto Serif SC 子集（400 / 500 / 600，中文 / 拉丁编辑感标题），均为 SIL OFL 1.1；许可证随 APK 打包在 `assets/licenses/`。
- `scripts/build_fonts.py` 可复现字体管线：下载上游变量字体、实例化三档字重、按 `strings.xml` 字符集子集化并同步许可证（每档约 138 KB，完整字体约 25 MB）。
- `Fonts.kt`、`Motion.kt`、`MementoTextStyles` 与新增颜色 token（`AccentLight`、`AccentShade`、`SurfaceWarm`、`RimLight`、`Transparent`）。
- 自绘 1.8dp 圆头线性图标：麦克风、搜索、历史、设置、返回与四角星芒。
- 首页一次性错峰入场、麦克风呼出细环（3.2s）+ 静态径向柔光、按压弹簧缩放 / 阴影收拢 / 轻触感、图标按钮弹簧按压、悬浮底部 Dock 与按压反馈。
- 占位页轨道环 + 暖白圆盘 + 星芒装饰与 22s 环绕圆点；转场加入 0.985 → 1 微缩放与更长减速曲线。

### Changed

- 首页排版升级：Instrument Serif `Memento.` 字标、衬线日期、30sp 衬线主问题、14sp 宽字距副文案、18sp 衬线分区标题、衬线空状态文案；正文 / 控件继续使用系统 Sans。
- 主视觉与尺寸调整：麦克风按钮 136 → 140dp、光晕舞台 164 → 168dp、顶栏 56 → 64dp；新增 56dp 悬浮入口与 112dp 占位页装饰。
- 图标按钮由 Material `IconButton` 改为柔和圆形自绘按钮（暖白半透明底 + 发丝描边 + 轻暖阴影 + 弹簧按压）。
- 导航转场更新为 340ms 进入 / 200ms 退出，`MementoMotion.Emphasized` / `Standard` 曲线。

### Fixed

- 字体下载源不稳定：脚本增加镜像回退（ghfast / gh-proxy）与文件完整性校验，避免把未完成的字体缓存当作完整文件。

## [0.1.0] - 2026-12-15 · Phase 0 项目初始化

### Added

- 可构建的 Android 原生工程骨架：Kotlin 2.2.21、Jetpack Compose、Gradle Kotlin DSL、Version Catalog、Gradle Wrapper 8.14.3。
- 设计系统 `core/designsystem`：暖米白色板与派生可读色、系统字体排版、间距 / 圆角 / 触控尺寸 token、Material 3 固定 Light 主题。
- 基础首页 `HomeScreen`：Memento 品牌词、当天日期、搜索入口、欢迎文案、136dp 麦克风按钮（2.4s 轻呼吸光晕）、最近记录空状态、历史 / 设置入口。
- 导航框架 `MementoNavHost`：Home / Recording / History / Search / Settings / NoteDetail 路由，淡入 + 短距离滑动页面过渡；除 Home 外均为如实标注的占位页。
- 自适应应用图标（暖棕底 + 圆角 M 字标）与 monochrome 版本。
- `MementoIconButton`、`PlaceholderScreen`、`TestTags` 等基础组件与测试语义常量。
- 单元测试 `MementoDestinationTest`（4 个用例）与 Compose 导航仪器测试 `MementoNavigationTest`（6 个用例）。
- 文档：README、PRD 摘要、ARCHITECTURE、UI_DESIGN、TEST_PLAN、TEST_REPORT、DEVELOPMENT_LOG、CHANGELOG，以及 MODEL_REPORT / MODEL_INTEGRATION / DATABASE_SCHEMA 的待办骨架。
- `scripts/build.sh`：在 Git Bash / MSYS2 下通过直接调用 JVM 启动器绕过 `gradlew` 类路径问题，并使用项目内 `.gradle-home` 等隔离目录。

### Changed

- 构建时固定 `buildToolsVersion = "36.1.0"`，与已安装 SDK 对齐，避免自动下载 Build-Tools 35。
- 关闭系统自动备份与设备迁移（`allowBackup=false` + backup / data extraction rules），符合本地隐私定位。

### Security / Privacy

- Manifest 不声明 `INTERNET`、`RECORD_AUDIO` 等任何权限（Phase 0 尚无音频采集）。
- 核心功能未接入任何云端 ASR 或系统 `SpeechRecognizer`；界面不展示任何伪造识别结果或假便签。

### Known limitations

- 实时录音、TFLite / LiteRT 推理、Room 数据库与完整便签功能尚未实现（按计划在 Phase 1–5 完成）。
- 芯片 / 性能只在模拟器环境验证；尚未在实体设备上测试。
- Android Studio 自带 JBR 25 高于 Gradle 8.14.3 支持范围，需要手动指定 JDK 17–24 作为 Gradle JDK。
