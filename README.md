# Memento

> **Capture your thoughts, effortlessly.**  
> 灵感，即刻留存。

Memento 是一款基于 TensorFlow Lite / LiteRT 的 Android 原生、离线优先的实时语音便签应用。中文普通话优先，兼顾英文；打开即说，识别文字逐步呈现，结束后自动保存为本地便签。

> **当前状态：Phase 2 · 音频采集（AudioRecorder 模块完成；下一步 Phase 3 推理与流式识别）**  
> Phase 0 已交付可构建工程、设计系统、首页与导航；Phase 1 已完成真实 TFLite/LiteRT 推理与 Android 互操作验证，项目负责人已确认方案 A：**SenseVoice-Small Q8 LiteRT（257 MB，分桶 CTC + 滑窗）**（见 [docs/MODEL_REPORT.md](docs/MODEL_REPORT.md)）；Phase 2 已落地独立 `speech/audio` 模块（真实 `AudioRecord`、PCM16 分块、5 s 环形缓冲、音量检测、权限与生命周期）。**录音页 UI 与运行时权限请求接线、生产 ASR 集成、Room 数据库与完整便签功能尚未实现**；当前不存在任何模拟识别或伪造便签。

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
- Manifest 仅声明 `RECORD_AUDIO`（Phase 2 随真实 AudioRecord 加入，运行时申请与权限引导在 Phase 5 录音页接线）；不声明 `INTERNET` 等权限；关闭自动备份与设备迁移。

## UI 质感升级（Phase 0 迭代）

1. **字体**：拉丁品牌词使用 Instrument Serif，中文主问题 / 标题 / 日期 / 诗性文案使用 Noto Serif SC Regular / Medium / SemiBold；完整字体约 25 MB，`scripts/build_fonts.py` 将三档字重实例化并子集化到 UI 字符集（每档约 138 KB），字体与 SIL OFL 许可证随应用打包。
2. **排版层次**：主问题 30sp / 42sp 行高 SemiBold；副文案系统 Sans 14sp、字距 +0.7sp；日期衬线 Medium 13sp、字距 +0.7sp；分区标题与空状态文案使用衬线，形成“编辑感标题 + 清晰系统正文”的对比。
3. **交互**：麦克风与图标按钮按压弹簧缩放、阴影 / 色调变化与轻触感；底部入口为悬浮胶囊 dock，按压时底色、文字颜色与缩放同步过渡。
4. **动效**：首屏 0–390ms 错峰淡入上移（只播一次）、麦克风呼出细环、导航短滑 + 微缩放转场、占位页星芒轨道慢旋转；不使用随机或伪造识别的动画。

完整规范见 [docs/UI_DESIGN.md](docs/UI_DESIGN.md)。

## Phase 1 · ASR 模型验证（已完成，方案 A 已确认）

真实音频（5 段 FLEURS 普通话 + 3 段 FLEURS 英文 + JFK 演讲 + CosyVoice 中文 + 1 段构造中英混合）、真实 TFLite/LiteRT 推理，桌面与 Android 模拟器均已完成；完整数据与决策请求见 [docs/MODEL_REPORT.md](docs/MODEL_REPORT.md)，复现方式见 [phase1/README.md](phase1/README.md)。

| 候选（实测） | 大小 | 中文 CER | 英文 WER | 流式 RTF（主机，1 s tick） | Android | 结论 |
|---|---:|---:|---:|---:|---|---|
| Whisper-Tiny INT8 | 41.1 MB | 29.29% | 10.62% | 0.927（5 s 窗） | ✅ LiteRT 2.1.6 token 一致 | 中文太差；英文优先备选 |
| Whisper-Base INT8 | 77.0 MB | 31.49% | 6.73% | 1.808（同上，追不上） | 同架构未单独测 | 中文仍太差 |
| **SenseVoice-Small Q8** | **257.4 MB** | **3.13%** | **5.77%** | **0.206（3.7 s 窗）** | ✅ LiteRT 2.1.6 token 一致（`sv_63` 推理 564 ms） | **✅ 方案 A 已确认，生产首选** |
| Whisper-Small（DocWolle，4 段 smoke） | 248.7 MB | 14.29% / 17.39%（两段） | 0% / 5.26%（两段） | 未测 | 未测 | 仅作对照，不推荐（[结果](phase1/results/whisper_small_smoke.md)） |

其他候选（Qwen3-ASR-0.6B 793.9 MB/959.6 MB `.litertlm`、Nemotron-3.5-ASR-Streaming-0.6B 约 1.26 GB 真流式、TensorFlowASR 无官方中文权重）均只完成调研，未下载/未实测，原因与数据见报告。

**项目负责人决策（2026-12-15）**：选择 **方案 A（推荐）**——采用 **SenseVoice-Small Q8 LiteRT**，以分桶 CTC + 滑窗更新 + 逐窗语言检测实现流式识别。方案 B（Nemotron 原生流式）与方案 C（Qwen3-ASR-0.6B）保留为后续可重新评估的备选。

后续按方案 A 执行，并在 Phase 3/7 持续跟踪以下已确认风险：非原生流式（窗口级 partial 合并/去重）、单窗中英混合只能转写一种语言、上游 FunASR MODEL_LICENSE 需完成许可复核、257 MB 体积与较高内存开销。识别运行时仍坚持 TFLite/LiteRT，不引入 ONNX、云端或系统语音识别替代。

方案 A 已确认并进入 Phase 2；ASR 运行时、模型与 Feature 管线仍将在 Phase 3 接入正式 App（当前未接入）；不擅自更换为 ONNX / 云端 / 系统语音识别。

## Phase 2 · 音频采集（AudioRecorder 模块完成）

- 新增独立 `com.memento.speech.audio` 模块：16 kHz 单声道 PCM16、20 ms 分块（320 samples）、5 s 环形缓冲（80,000 samples）、RMS/峰值/dBFS 音量检测、`StateFlow` 状态与 `SharedFlow` 音频块、显式权限检查与生命周期（Idle / Recording / Error / Released）。
- `AudioRecorder` 通过 `AudioInputFactory`/`AudioInput` 与 Android 解耦，生产入口 `AudioRecorder.android(context)` 使用真实 `AudioRecord`（MIC）；采集循环运行在注入的 IO dispatcher，不阻塞 UI。Android 适配器只在 `RECORD_AUDIO` 已授予时启动。
- 单元测试新增 **24 个**（AudioConfig 5、AudioRecorder 8、PcmAudio 6、PcmRingBuffer 5），覆盖 PCM 归一化、音量、环形缓冲、分块顺序、权限拒绝、初始化失败、读取失败、重复启动、停止/重启与释放；JVM 单元测试总数 28 个，全部通过。
- 真实设备链路：`AudioRecorderAndroidTest` 在开启宿主音频的 Android 16 模拟器上通过真实 `AudioRecord` 采集到 5 个分块（1,600 samples），并验证停止与释放；输入近静音（RMS -120 ~ -78 dBFS，峰值 2.44e-4），物理设备的语音内容、麦克风占用、来电打断与音频焦点切换仍待 Phase 3/5/6 真机验证。
- Manifest 新增 `RECORD_AUDIO`；运行时权限请求 UI、拒绝后的设置引导与录音页将在 Phase 5 接线，当前首页麦克风仍进入占位页，尚未开始识别。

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
| 音频 | `AudioRecord`：Phase 2 `speech/audio` 模块（16 kHz 单声道 PCM16、20 ms 分块、5 s 环形缓冲、RMS/峰值 dBFS）；录音页与权限引导在 Phase 5 接线 |
| 模型运行时 | 已确认生产模型路线：SenseVoice-Small Q8 LiteRT（分桶 CTC + 滑窗）；桌面验证 LiteRT Python 2.4.1，Android 兼容性测试 LiteRT 2.1.6（仅 androidTest）；生产运行时待 Phase 3 接入（正式 APK 尚未包含） |
| ASR 选型（Phase 1） | SenseVoice-Small Q8 LiteRT（方案 A，257 MB，CTC 分桶）；对照：Whisper-Tiny/Base INT8（LiteRT 社区） |
| 持久化 | Room + SQLite（Phase 4 接入） |
| 构建 JDK | JDK 17–24（本机以 JDK 21 验证；编译目标 JVM 17） |

> **Android Studio 用户请注意**：Android Studio 自带的 JBR 25 高于 Gradle 8.14.3 支持的 JDK 范围（17–24）。请在 *Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK* 中选择 JDK 17–24（推荐 21）。

## 环境要求

- JDK 17–24（命令行构建验证使用 JetBrains Runtime 21）。
- Android SDK：Platform 36、Build-Tools 36.1.0、Platform-Tools（`adb`）。
- 可选：Android 模拟器（系统镜像 `system-images;android-36;google_apis;x86_64`）或实体设备（Android 8.0+）。
- 可选（仅 Phase 1 验证脚本）：Python 3.12 + `phase1/requirements.txt`；模型由 `python phase1/fetch_models.py` 下载到 `.tools/models/`（约 375 MB，不提交）。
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

- 单元测试：`MementoDestinationTest`（4 个用例）+ Phase 2 音频模块（`AudioConfigTest` 5、`AudioRecorderTest` 8、`PcmAudioTest` 6、`PcmRingBufferTest` 5），共 **28 个**，全部通过。
- 仪器测试：`MementoNavigationTest`（6 个用例，在真实 `MainActivity` 上验证首页与四个入口的往返导航）。另新增 `AudioRecorderAndroidTest`（真实 `AudioRecord` 采集冒烟，需麦克风与运行时权限，未授权时跳过）：
  ```bash
  adb shell pm grant com.memento.app android.permission.RECORD_AUDIO
  adb shell pm grant com.memento.app.test android.permission.RECORD_AUDIO
  adb shell am instrument -w -r \
    -e class com.memento.speech.audio.AudioRecorderAndroidTest \
    com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
  ```
- Phase 1 兼容性测试：`Phase1TfliteCompatTest`（3 个用例，需先按 [phase1/README.md](phase1/README.md) 推送模型/向量并以 `-e class com.memento.app.asr.Phase1TfliteCompatTest` 运行；未推送时用例自动跳过）。实测结果：SenseVoice `sv_63` 加载 4,579 ms / 推理 564 ms / token 一致；Whisper-Tiny 加载 302 ms / encode 485 ms / decode 2,374 ms / token 一致。
- Android 兼容性测试依赖 LiteRT 2.1.6 **仅存在于 `androidTest`**，正式 APK 不包含 ASR 运行时。
- 完整测试设计与结果见 [docs/TEST_PLAN.md](docs/TEST_PLAN.md)、[docs/TEST_REPORT.md](docs/TEST_REPORT.md) 与 [docs/MODEL_REPORT.md](docs/MODEL_REPORT.md)。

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
│       │   │   ├── speech/audio/           # AudioRecorder、PCM、分区缓冲、音量、权限（Phase 2）
│       │   │   └── presentation/
│       │   │       ├── common/             # PlaceholderScreen
│       │   │       └── home/               # HomeScreen
│       │   ├── assets/licenses/            # Instrument Serif / Noto Serif SC OFL 文本
│       │   └── res/                        # 字符串、主题、自绘图标、字体、备份规则
│       ├── test/                           # JUnit 单元测试
│       └── androidTest/                    # Compose 导航测试 + Phase 1 LiteRT + Phase 2 真实录音测试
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
├── phase1/                                 # Phase 1 模型验证：脚本、测试音频、实测结果
│   ├── README.md
│   ├── whisper_tflite.py / sensevoice_tflite.py
│   ├── benchmark.py / benchmark_sensevoice.py / streaming_sim.py
│   ├── fetch_models.py / make_android_vectors.py
│   ├── audio/ · results/ · android_vectors/ · models/ · android/
├── scripts/
│   ├── build.sh                            # Git Bash / MSYS2 构建入口
│   ├── build_fonts.py                      # 字体子集化与许可证同步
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
| [docs/MODEL_REPORT.md](docs/MODEL_REPORT.md) | **Phase 1 ASR 模型选型与验证报告（实测数据、风险与已确认的方案 A）** |
| [phase1/README.md](phase1/README.md) | Phase 1 复现步骤、模型获取、Android 兼容性测试说明 |
| [docs/MODEL_INTEGRATION.md](docs/MODEL_INTEGRATION.md) | 模型集成说明（方案 A 已确认；正式集成于 Phase 3 完成） |
| [docs/DATABASE_SCHEMA.md](docs/DATABASE_SCHEMA.md) | 数据库设计（待 Phase 4） |
| [docs/TEST_PLAN.md](docs/TEST_PLAN.md) | 各阶段测试计划 |
| [docs/TEST_REPORT.md](docs/TEST_REPORT.md) | Phase 0–2 测试结果、环境记录与已知问题 |
| [docs/DEVELOPMENT_LOG.md](docs/DEVELOPMENT_LOG.md) | 阶段决策、问题与解决过程 |
| [docs/CHANGELOG.md](docs/CHANGELOG.md) | 版本变更记录 |

## 阶段路线

| 阶段 | 内容 | 状态 |
|---|---|---|
| Phase 0 | 项目初始化：工程、构建、设计系统、首页、导航、Git（含 UI 质感升级） | ✅ 已完成 |
| Phase 1 | ASR 模型验证：格式 / 张量 / 许可证 / 中文 / 英文 / 混说 / 流式 / 性能 | ✅ 已完成，方案 A 已确认 |
| Phase 2 | 音频采集：权限、`AudioRecord`、PCM、分块、缓冲、音量、生命周期 | ✅ AudioRecorder 模块完成；真机麦克风语音/打断场景与 UI 接线待补 |
| Phase 3 | TFLite / LiteRT 推理与流式识别：加载、预处理、partial/final、异常恢复、性能统计 | ⏳ 下一步 |
| Phase 4 | 数据库与便签系统：Room、自动保存、编辑、删除、历史、搜索 | 待开始 |
| Phase 5 | 完整 UI 与交互动效 | 待开始 |
| Phase 6 | 模块集成与端到端验收 | 待开始 |
| Phase 7 | 性能优化、APK 与最终报告 | 待开始 |

**Phase 1 选型已确认（方案 A，见 [docs/MODEL_REPORT.md](docs/MODEL_REPORT.md) §1.6）；Phase 2 `AudioRecorder` 模块已完成并验证真实 `AudioRecord` 数据采集，下一步按方案 A 进入 Phase 3 的 Android 特征、流式推理与合并器集成。**

## 工程约束

- 语音识别必须在设备本地由 TensorFlow Lite / LiteRT `Interpreter` 执行；禁止云端 ASR API、禁止系统 `SpeechRecognizer` 冒充、禁止模拟识别结果。
- 音频采集使用 `AudioRecord`；持久化使用 Room + SQLite；不阻塞主线程。
- 核心流程必须离线可用；录音数据不上传；不申请 `INTERNET` 权限。
- 每阶段：分析 → 计划 → 开发 → 测试 → 修复 → 更新文档 → 汇报。
- 若候选模型不满足 TFLite 兼容性、中文能力或流式要求：先输出模型风险报告，不擅自更换技术路线。

## 设计语言

温润、克制、高级的 Apple 风格：暖米白背景、深灰文字、低饱和暖棕强调色、大量留白、统一 8dp 节奏、24dp 页面边距、20dp 卡片圆角与 28dp 胶囊圆角。完整规范见 [docs/UI_DESIGN.md](docs/UI_DESIGN.md)。
