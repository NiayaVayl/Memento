# Changelog

本文件记录 Memento 每个阶段的用户可见变化、工程变更与重要修复。格式参考 Keep a Changelog。

## [Unreleased] - 2026-12-17 · Phase 4 数据库与便签系统

### Added

- 领域层：`Note`、`HistoryGroup/HistorySection`、`NoteRepository` 契约；`NoteAutoSaver`、`EditNoteUseCase`、`DeleteNoteUseCase`、`SearchNotesUseCase`、`ObserveRecentNotesUseCase`、`ObserveHistoryUseCase`、`NoteTitleGenerator`。
- 数据层：`NoteEntity`（notes 表）、`NoteDao`、`AppDatabase`（`memento.db` v1）、`NoteRepositoryImpl`/映射、`AppDataContainer`；Room schema 导出 `app/schemas/com.memento.data.database.AppDatabase/1.json`。
- Room 2.7.2 + KSP 2.2.21-2.0.5 依赖与 KSP schema 导出配置。
- 自动保存：首次非空进度创建一条便签、后续/最终结果更新同一 id；空白进度不覆盖草稿；失败保留草稿 id 可重试；结束时空内容回退默认标题且不丢已保存文本；自动标题取首句（最多 24 code point）。
- 编辑/删除/搜索/历史：编辑保留 createdAt、更新 updatedAt；删除时 best-effort 清理受管音频文件；标题+正文搜索（ASCII 大小写不敏感、`%`/`_` 字面匹配）；历史按本地创建日期分为今天/昨天/更早；最近记录按 updatedAt 倒序。
- 测试：新增 31 个 JVM 用例（总数 82/82）和 9 个真实 Room/SQLite instrumentation 用例（`NoteDatabaseAndroidTest`，9/9，0.903 s）。

### Changed

- README、ARCHITECTURE、DATABASE_SCHEMA、TEST_PLAN、TEST_REPORT、DEVELOPMENT_LOG 同步 Phase 4 实现与测试；`DATABASE_SCHEMA.md` 从待编写占位改为实际 schema/DAO/Repository/用例说明。

### Verification

- 真实数据库测试覆盖：全字段 CRUD、Flow 反应、排序/limit、搜索、编辑、自动保存真实落库、历史分组、受管音频清理、24 路并发插入、文件数据库关闭/重开持久化。
- 最终构建 `:app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug` 成功；JVM 82/82；Lint 0 errors / 8 warnings（版本更新提示 + 既有 ObsoleteSdkInt）。
- Debug APK 298,034,212 bytes（含模型资产；SHA-256 `cff56f577452945a798f6c159a437709b082612da7218207f53c89afab48749f`）；测试 APK 1,503,785 bytes。

### Not yet done / risks

- 录音 ViewModel 的周期性 `saveProgress` 调度、编辑器防抖自动保存、首页/录音页/详情/历史/搜索/设置 UI 接线和删除确认属 Phase 5；当前数据库模块尚未被 UI 使用。
- 数据库 v1 尚无迁移路径；后续 schema 变更需显式 Migration + migration 测试（未启用破坏性重建）。
- 搜索未使用 FTS/中文分词（当前为字面子串）；可选原始音频保存未启用；物理音频清理仅以测试文件验证。
- Phase 1/2 记录的模拟器导航测试 `ActivityScenario`/ANR 联跑问题仍在；Phase 4 真实 Room 测试单独运行通过。

## [Unreleased] - 2026-12-16 · Phase 3 本地 ASR 推理与流式识别

### Added

- `speech/preprocessing`：纯 Kotlin Kaldi fbank + 官方 LFR(7,6) + CMVN；`CmvnJsonParser`。
- `speech/decoder`：`SenseVoiceTokens` 解析、CTC 贪心解码（去重/去 blank/过滤特殊 token）、60 ms token 时间戳、语言标签识别、▁→空格/CJK 空格清理。
- `speech/inference`：`SenseVoiceModelRunner` 契约与 `TfliteSenseVoiceModelRunner`（LiteRT `Interpreter.runSignature`，按帧数选 `sv_63/125/250/500`，输入/输出 buffer 复用、行级 argmax）。
- `speech/engine`：统一 `AsrEngine` 接口、状态/错误、`RecognitionResult(confirmedText, partialText, isFinal)`、性能统计、1 s tick × 3.7 s 尾部窗口调度、0.7 s 右上下文保护的稳定前缀合并、异常保留 confirmed 文本、生命周期与多段会话。
- `speech/model`：`SenseVoiceAndroidRuntime` 从 APK `assets/asr/` 安装 257 MB 模型到内部存储（一次复制、版本标记），读取 tokens/cmvn 并组装引擎；缺模型报告 `MODEL_UNAVAILABLE`。
- Gradle `syncAsrAssets` 任务将 `.tools/models/sensevoice-small/` 的模型/tokens/cmvn 复制到生成 assets；LiteRT 2.1.6 从 `androidTest` 提升为正式 `implementation` 依赖。
- `phase3/` 验证资料：`make_fixtures.py`、特征/音频测试夹具、`phase3/README.md`。
- 测试：新增 23 个 JVM 用例（`KaldiFbankTest` 5、`SenseVoiceDecoderTest` 6、`SenseVoiceTranscriptAssemblerTest` 6、`SenseVoiceStreamingEngineTest` 6），JVM 总数 **51/51**；新增 `SenseVoiceEngineAndroidTest` 真实模型设备端 E2E。

### Findings

- 特征一致性（cosyvoice_zh，55,680 samples → 346 fbank / 58 LFR 帧）：Kotlin fbank 对 Phase 1 Python 参考最大绝对误差 **1.94e-4**；LFR+CMVN **2.79e-5**。
- 设备端真实模型测试（Android 16 / API 36 / x86_64，LiteRT 2.1.6，4 线程）：`OK (1 test)，11.349 s`。两段连续会话最终转写对 Phase 1 参考归一化 **CER 0%**：CosyVoice 3.48 s → 4 窗口、feature 142 ms、inference 1,392 ms、RTF 0.4408；FLEURS zh_01 10.38 s → 11 窗口、feature 348 ms、inference 3,548 ms、RTF 0.3753。
- 带模型 debug APK 约 **298 MB**（模型 257 MB，未入库；构建前需 `python phase1/fetch_models.py`）。

### Changed

- README、ARCHITECTURE、MODEL_REPORT、MODEL_INTEGRATION、TEST_PLAN/TEST_REPORT、DEVELOPMENT_LOG 同步 Phase 3 实现与实测；`MODEL_INTEGRATION.md` 已从占位清单补全为实际集成说明。

### Not yet done / risks

- `AudioRecorder` → 引擎的实时会话接线与录音页 UI 仍是 Phase 5/6；当前仅在测试中以 20 ms 分块驱动引擎。
- 未在 ARM64 物理设备上测性能/峰值内存/长时间会话；无 VAD、音频按会话完整保留在内存中。
- SenseVoice 上游 FunASR MODEL_LICENSE 仍需发布前复核；完整仪器套件的导航用例仍有模拟器 ActivityScenario/ANR 稳定性问题，Phase 3 引擎测试单独运行通过。

## [Unreleased] - 2026-12-15 · Phase 2 音频采集

### Added

- `speech/audio` 独立音频采集模块：16 kHz 单声道 PCM16、20 ms 分块、5 s 环形缓冲、RMS/峰值/DBFS 音量、`StateFlow<AudioRecorderState>` 与 `SharedFlow<AudioChunk>`、权限检查、停止/释放/错误状态。
- `AudioInput` / `AudioInputFactory` 抽象与 Android `AudioRecord` 实现；生产入口 `AudioRecorder.android(context)`，采集循环运行在 IO dispatcher，不阻塞调用线程。
- Manifest 新增 `RECORD_AUDIO`（仅此权限；无 `INTERNET`）。
- 24 个 JVM 音频单元测试（`AudioConfigTest` 5、`AudioRecorderTest` 8、`PcmAudioTest` 6、`PcmRingBufferTest` 5）；`AudioRecorderAndroidTest` 真实 `AudioRecord` 冒烟测试（需麦克风与运行时权限）。
- 实测：Android 16 API 36 x86_64 模拟器开启宿主音频后，真实 `AudioRecord` 采集 5 个分块 / 1,600 samples，输入近静音（RMS -91.3 ~ -77.5 dBFS），验证开始、读取、停止与释放；流程见 `docs/TEST_REPORT.md` §12。

### Changed

- 项目负责人确认 Phase 1 方案 A（SenseVoice-Small Q8 LiteRT，分桶 CTC + 滑窗）；README/ARCHITECTURE/MODEL_REPORT/MODEL_INTEGRATION 状态同步。
- 录音页 UI、运行时权限请求弹窗与设置引导仍属 Phase 5；当前 App 首页麦克风继续进入占位页，不会开始录音或识别。
- 尚未验证：物理设备麦克风语音内容、麦克风被占用、来电打断、音频焦点变化与真实硬件上的权限拒绝流程。

## [Unreleased] - 2026-12-15 · 选型确认与提交规范

### Changed

- 项目负责人确认采用 **方案 A**：SenseVoice-Small Q8 LiteRT（分桶 CTC + 滑窗）；方案 B（Nemotron 原生流式）与方案 C（Qwen3-ASR-0.6B）保留为后续备选；Phase 2 音频采集启动。
- Git 提交信息统一采用 **约定式提交（Conventional Commits）**：`类型(范围): 中文描述`；此前 3 条提交已改写为 `chore(init)`、`feat(ui)`、`test(asr)` 前缀（内容与树对象不变），并修正了 Phase 1 提交正文中的字面 `\n` 转义。

## [Unreleased] - 2026-12-15 · Phase 1 ASR 模型验证

### Added

- `phase1/` 可复现验证套件：Whisper-Tiny/Base 与 SenseVoice-Small 的桌面 LiteRT 推理（预处理、解码、计时、内存）、真实音频 benchmark、分窗流式模拟、Android 向量生成。
- 11 段真实测试音频（5 段 FLEURS 普通话、3 段 FLEURS 英文、JFK 演讲、CosyVoice 中文 prompt、1 段构造中英混合）与来源/许可说明（FLEURS CC-BY-4.0 等）。
- 模型获取脚本 `phase1/fetch_models.py` 与 `phase1/models/README.md`（URL、字节数、SHA-256、许可与仅调研候选）。
- Android 兼容性测试 `Phase1TfliteCompatTest`（仅 `androidTest` 引入 LiteRT 2.1.6）：在 Android 16 模拟器上验证 SenseVoice `sv_63` 与 Whisper-Tiny `encode`/`decode`，token 与桌面 LiteRT Python 2.4.1 完全一致（3/3 通过）。
- 完整 [`docs/MODEL_REPORT.md`](MODEL_REPORT.md)：候选调研、实测精度/时延/RTF/内存、流式与混合语言差距、许可证记录与选型决策请求。

### Findings

- Whisper-Tiny/Base（41/77 MB）英文可用，但中文 CER 约 29–31%（宏平均），不作为中文优先主模型；分窗流式在 5 s 窗/1 s 步进下 Base 追不上实时。
- **SenseVoice-Small Q8（257 MB）** 中文 CER 3.13%、英文 WER 5.77%，速度明显更快（分窗流式 RTF 0.206）；推荐首选，但非原生流式、单窗中英混合只能转写一种语言、上游许可证为自定义 FunASR MODEL_LICENSE（需确认）、内存开销较高。
- Qwen3-ASR-0.6B（约 794 MB/960 MB）、Nemotron-3.5-ASR-Streaming-0.6B（约 1.26 GB，真流式）仅完成调研；TensorFlowASR 官方无中文预训练权重；未用 ONNX/云端/系统识别替代。

### Changed

- README 与相关文档同步 Phase 1 结果、待确认事项与复现方式；正式 App 仍未接入 ASR 运行时或模型。
- 后续 Git 提交信息统一使用中文；此前的提交信息已改写为中文（内容不变）。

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
