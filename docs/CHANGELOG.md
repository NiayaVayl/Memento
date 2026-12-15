# Changelog

本文件记录 Memento 每个阶段的用户可见变化、工程变更与重要修复。格式参考 Keep a Changelog。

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
