# Memento

> **Capture your thoughts, effortlessly.**  
> 灵感，即刻留存。

Memento 是一款基于 TensorFlow Lite / LiteRT 的 Android 原生、离线优先的实时语音便签应用。中文普通话优先，兼顾英文；打开即说，识别文字逐步呈现，结束后自动保存为本地便签。

> **当前状态：Phase 0 · 项目初始化（已完成，含 UI 质感升级）**  
> 本阶段交付可构建的工程骨架、设计系统、基础首页与导航框架。**真实的音频采集、TFLite 推理、流式识别、Room 数据库与完整便签功能尚未实现**，将严格按 Phase 1 → Phase 7 逐步接入。当前不存在任何模拟识别或伪造便签。

![Memento Phase 0 首页](docs/screenshots/phase0-home.png)

## Phase 0 完成内容

- Kotlin + Jetpack Compose + Gradle Kotlin DSL + Version Catalog 工程，可成功执行 `:app:assembleDebug`。
- 固定暖光设计系统：暖米白 `#F6F3ED`、深灰 `#34332F`、低饱和暖棕 `#B69A7C`（及可读性派生色），集中管理颜色 / 字体 / 间距 / 圆角 / 动效 token。
- **精致字体**：Instrument Serif 品牌词 + 子集化 Noto Serif SC 编辑感标题（SIL OFL 1.1，许可证随包）；正文与控件使用系统无衬线，动态内容永不受子集限制。
- **基础首页**：Instrument Serif `Memento.` 字标、衬线日期、柔和圆形搜索按钮、30sp 衬线主问题、140dp 暖棕渐变麦克风按钮（径向柔光 + 3.2s 呼出细环 + 0.94 弹簧按压 + 轻触感）、带星芒的暖白空状态卡片、悬浮胶囊历史 / 设置入口。
- **线性图标**：自绘圆头描边麦克风、搜索、历史、设置、返回图标与四角星芒，保持统一的 1.8dp 笔触。
- **克制动效**：首屏错峰入场、导航淡入 + 短滑 + 微缩放、占位页轨道圆点 22s 慢旋转、按钮按压弹簧与触感反馈；所有参数集中在 `Motion.kt`。
- Compose Navigation 导航框架：Home / Recording / History / Search / Settings / NoteDetail 六个路由、NoteDetail 的 `Long` 参数解析。
- 非 Home 页面为如实标注的“即将接入”占位页，不伪造录音 / 识别 / 便签数据。
- 单元测试 4 个、Compose 导航仪器测试 6 个、Android Lint 检查、模拟器安装启动与截图验证（结果见 [TEST_REPORT](docs/TEST_REPORT.md)）。
- Manifest 不声明 `INTERNET`、`RECORD_AUDIO` 等任何权限；关闭自动备份与设备迁移。

## UI 质感升级（本轮）

1. **字体**：拉丁品牌词使用 Instrument Serif，中文主问题 / 标题 / 日期 / 诗性文案使用 Noto Serif SC Regular / Medium / SemiBold；完整字体约 25 MB，`scripts/build_fonts.py` 将三档字重实例化并子集化到 UI 字符集（每档约 138 KB），字体与 SIL OFL 许可证随应用打包。
2. **排版层次**：主问题 30sp / 42sp 行高 SemiBold；副文案系统 Sans 14sp、字距 +0.7sp；日期衬线 Medium 13sp、字距 +0.7sp；分区标题与空状态文案使用衬线，形成“编辑感标题 + 清晰系统正文”的对比。
3. **交互**：麦克风与图标按钮按压弹簧缩放、阴影 / 色调变化与轻触感；底部入口为悬浮胶囊 dock，按压时底色、文字颜色与缩放同步过渡。
4. **动效**：首屏 0–390ms 错峰淡入上移（只播一次）、麦克风呼出细环、导航短滑 + 微缩放转场、占位页星芒轨道慢旋转；不使用随机或伪造识别的动画。

完整规范见 [docs/UI_DESIGN.md](docs/UI_DESIGN.md)。

## 技术栈与版本矩阵

| 项 | 版本 |
|---|---|
| 语言 | Kotlin 2.2.21 |
| UI | Jetpack Compose（BOM 2025.12.01 · Compose UI 1.10.0 · Material 3 1.4.0） |
| 字体 | Instrument Serif（品牌词）+ Noto Serif SC 子集 400/500/600（展示标题）+ 系统 Sans（正文 / 控件）；SIL OFL 1.1 |
| 架构 | 单 Activity + Compose Navigation，目标 MVVM + Repository + StateFlow |
| 构建 | Android Gradle Plugin 8.13.2 · Gradle 8.14.3 · Gradle Kotlin DSL |
| SDK | compileSdk / targetSdk 36 · minSdk 26（Android 8.0）· Build-Tools 36.1.0 |
| 依赖 | Navigation Compose 2.9.7 · Lifecycle 2.9.4 · Activity Compose 1.12.2 · Core KTX 1.17.0 · Coroutines 1.10.2 |
| 音频 | `AudioRecord`（Phase 2 接入） |
| 模型运行时 | TensorFlow Lite / LiteRT `Interpreter`（Phase 1 锁定版本） |
| 持久化 | Room + SQLite（Phase 4 接入） |
| 构建 JDK | JDK 17–24（本机以 JDK 21 验证；编译目标 JVM 17） |

> **Android Studio 用户请注意**：Android Studio 自带的 JBR 25 高于 Gradle 8.14.3 支持的 JDK 范围（17–24）。请在 *Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK* 中选择 JDK 17–24（推荐 21）。

## 环境要求

- JDK 17–24（命令行构建验证使用 JetBrains Runtime 21）。
- Android SDK：Platform 36、Build-Tools 36.1.0、Platform-Tools（`adb`）。
- 可选：Android 模拟器（系统镜像 `system-images;android-36;google_apis;x86_64`）或实体设备（Android 8.0+）。
- 依赖仓库：项目 `settings.gradle.kts` 优先使用阿里云镜像，`google()` / `mavenCentral()` / `gradlePluginPortal()` 作为回退；Gradle Wrapper 从华为云镜像获取 8.14.3（见 `gradle/wrapper/gradle-wrapper.properties`），可按注释切换为官方地址。

## 构建

首次构建需要联网下载依赖；构建完成后核心功能离线运行。

### Windows · Git Bash / MSYS2（本机验证方式）

```bash
export JAVA_HOME="D:/path/to/jdk-21"
./scripts/build.sh :app:assembleDebug
```

`scripts/build.sh` 直接通过 JVM 启动 Gradle Wrapper（绕过 MSYS 下 `gradlew` 的类路径转义问题），并把 `.gradle-home`、`.tmp`、`.android-home` 指向项目内部，避免污染全局目录。构建产物：

```text
app/build/outputs/apk/debug/app-debug.apk
app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
```

Linux / macOS 直接使用 `./gradlew :app:assembleDebug`。

**字体资产**：子集字体与许可证已提交，普通构建无需重新生成。若 UI 新增了中文文案并希望继续使用衬线显示，可在有 `fonttools` 的 Python 3 环境中运行 `python scripts/build_fonts.py`（脚本从 Google Fonts 拉取源文件并带镜像回退）；未覆盖字符会按系统字体回退，不会乱码。

### Windows · CMD / PowerShell

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-21"
.\gradlew.bat :app:assembleDebug
```

> 本机 Git Bash 中直接执行 `./gradlew` 会因 MSYS 路径转换报 `Unable to access jarfile`；请使用 `scripts/build.sh` 或 `gradlew.bat`。

### 安装与启动（模拟器 / 真机）

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.memento.app/.MainActivity
```

模拟器（本机工作区自包含 AVD）：

```bash
export ANDROID_AVD_HOME="$PWD/.avd-home"
export ANDROID_EMULATOR_HOME="$PWD/.android-home"
export ANDROID_USER_HOME="$PWD/.android-home"
/d/Android/Sdk/emulator/emulator.exe -avd memento_api36 \
  -no-window -no-audio -no-boot-anim -no-snapshot \
  -gpu swiftshader_indirect -memory 2048 -cores 4 -no-metrics
```

## 测试

```bash
export JAVA_HOME="D:/path/to/jdk-21"

# 单元测试 + 构建
./scripts/build.sh :app:testDebugUnitTest :app:assembleDebug

# Android Lint
./scripts/build.sh :app:lintDebug

# 仪器测试（本机环境用 adb 直接运行；Gradle connected 任务的 UTP 宿主问题见 TEST_REPORT）
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
```

- 单元测试：`MementoDestinationTest`（4 个用例）。
- 仪器测试：`MementoNavigationTest`（6 个用例，在真实 `MainActivity` 上验证首页与四个入口的往返导航）。
- 完整测试设计与结果见 [docs/TEST_PLAN.md](docs/TEST_PLAN.md) 与 [docs/TEST_REPORT.md](docs/TEST_REPORT.md)。

## 工程结构

```text
Memento/
├── app/
│   ├── build.gradle.kts
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml
│       │   ├── java/com/memento/
│       │   │   ├── app/                    # MainActivity、MementoApp、导航
│       │   │   │   └── navigation/         # MementoDestination、MementoNavHost
│       │   │   ├── core/
│       │   │   │   ├── common/             # TestTags
│       │   │   │   └── designsystem/       # theme（Color/Type/Fonts/Motion/Dimens）、component
│       │   │   └── presentation/
│       │   │       ├── common/             # PlaceholderScreen
│       │   │       └── home/               # HomeScreen
│       │   ├── assets/licenses/            # Instrument Serif / Noto Serif SC OFL 文本
│       │   └── res/                        # 字符串、主题、自绘图标、字体、备份规则
│       ├── test/                           # JUnit 单元测试
│       └── androidTest/                    # Compose 导航仪器测试
├── docs/
│   ├── PRD.md
│   ├── ARCHITECTURE.md
│   ├── UI_DESIGN.md
│   ├── MODEL_REPORT.md
│   ├── MODEL_INTEGRATION.md
│   ├── DATABASE_SCHEMA.md
│   ├── TEST_PLAN.md
│   ├── TEST_REPORT.md
│   ├── DEVELOPMENT_LOG.md
│   ├── CHANGELOG.md
│   └── screenshots/
├── gradle/
│   ├── libs.versions.toml
│   └── wrapper/
├── scripts/
│   ├── build.sh                            # Git Bash / MSYS2 构建入口
│   └── build_fonts.py                      # 字体子集化与许可证同步
├── writing-block.md                        # 原始项目开发方案
├── README.md
└── build.gradle.kts · settings.gradle.kts · gradle.properties
```

> 当前代码都在单 `:app` 模块内按目标分层包组织；`domain` / `data` / `speech` 等包将在 Phase 1–4 随真实功能创建，设计理由见 [ARCHITECTURE](docs/ARCHITECTURE.md)。

## 文档索引

| 文档 | 内容 |
|---|---|
| [writing-block.md](writing-block.md) | 原始完整项目开发方案与任务书 |
| [docs/PRD.md](docs/PRD.md) | 产品需求摘要、页面、约束与验收标准 |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | 架构原则、包结构、导航、版本矩阵、阶段门禁 |
| [docs/UI_DESIGN.md](docs/UI_DESIGN.md) | 颜色 / 字体搭配与子集化 / 排版 / 首页布局 / 动效系统 / 无障碍 |
| [docs/MODEL_REPORT.md](docs/MODEL_REPORT.md) | ASR 模型选型与验证门槛（待 Phase 1 填写结论） |
| [docs/MODEL_INTEGRATION.md](docs/MODEL_INTEGRATION.md) | 模型集成说明（待 Phase 1/3） |
| [docs/DATABASE_SCHEMA.md](docs/DATABASE_SCHEMA.md) | 数据库设计（待 Phase 4） |
| [docs/TEST_PLAN.md](docs/TEST_PLAN.md) | 各阶段测试计划 |
| [docs/TEST_REPORT.md](docs/TEST_REPORT.md) | Phase 0 测试结果与环境记录 |
| [docs/DEVELOPMENT_LOG.md](docs/DEVELOPMENT_LOG.md) | 阶段决策、问题与解决过程 |
| [docs/CHANGELOG.md](docs/CHANGELOG.md) | 版本变更记录 |

## 阶段路线

| 阶段 | 内容 | 状态 |
|---|---|---|
| Phase 0 | 项目初始化：工程、构建、设计系统、首页、导航、Git（含 UI 质感升级） | ✅ 已完成 |
| Phase 1 | ASR 模型验证：格式 / 张量 / 许可证 / 中文 / 英文 / 混说 / 流式 / 性能 | ⏳ 下一步 |
| Phase 2 | 音频采集：权限、`AudioRecord`、PCM、分块、缓冲、音量、生命周期 | 待开始 |
| Phase 3 | TFLite / LiteRT 推理与流式识别：加载、预处理、partial/final、异常恢复、性能统计 | 待开始 |
| Phase 4 | 数据库与便签系统：Room、自动保存、编辑、删除、历史、搜索 | 待开始 |
| Phase 5 | 完整 UI 与交互动效 | 待开始 |
| Phase 6 | 模块集成与端到端验收 | 待开始 |
| Phase 7 | 性能优化、APK 与最终报告 | 待开始 |

**Phase 1 的模型验证（含风险报告）通过并经项目负责人确认前，不进入 Phase 2/3 的完整开发。**

## 工程约束

- 语音识别必须在设备本地由 TensorFlow Lite / LiteRT `Interpreter` 执行；禁止云端 ASR API、禁止系统 `SpeechRecognizer` 冒充、禁止模拟识别结果。
- 音频采集使用 `AudioRecord`；持久化使用 Room + SQLite；不阻塞主线程。
- 核心流程必须离线可用；录音数据不上传；不申请 `INTERNET` 权限。
- 每阶段：分析 → 计划 → 开发 → 测试 → 修复 → 更新文档 → 汇报。
- 若候选模型不满足 TFLite 兼容性、中文能力或流式要求：先输出模型风险报告，不擅自更换技术路线。

## 设计语言

温润、克制、高级的 Apple 风格：暖米白背景、深灰文字、低饱和暖棕强调色、大量留白、统一 8dp 节奏、24dp 页面边距、20dp 卡片圆角与 28dp 胶囊圆角。完整规范见 [docs/UI_DESIGN.md](docs/UI_DESIGN.md)。
