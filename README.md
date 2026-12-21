# Memento

> **Capture your thoughts, effortlessly.**  
> 灵感，即刻留存。

Memento 是一款基于 TensorFlow Lite / LiteRT 的 Android 原生、离线优先的实时语音便签应用。中文普通话优先，兼顾英文；打开即说，识别文字逐步呈现，结束后自动保存为本地便签。

> **当前状态：Phase 14 · Looseleaf 手绘纸本 UI；物理 ARM64 真机、真人直接麦克风、真实耗电与最终验收仍未关闭**  
> Phase 0–7 已交付可构建工程、离线本地识别、Room 便签、完整 UI、异常恢复、离线集成验证与 **Release 1.0.0**；Phase 8 把真实语料扩到 30 中文 + 20 英文 FLEURS（90 片段）；Phase 9 补充 SEAME 20 段自然句内中英混说（确认自然混说不可用）与 6 段真实 crowd noise 40 段混合评估；Phase 10 启用可选原始录音保存（WAV）；Phase 11 验证可选早期首窗（默认关闭，实时首字 1.27–1.43s→0.81–0.97s，P95 ≤ 500ms 未达）；Phase 12 修复流式跨窗重复 token（`金金属`、`利利用`），90 片段复测 zh base CER **6.41%**、en base WER **10.68%**；Phase 13 按 Refactoring UI 重构为「纸上留声」；Phase 14 按用户指定的 **Looseleaf** 手绘组件库推倒重来：鼠尾草绿桌面、纸张/便利贴、LXGW WenKai 手写楷体、手绘抖动墨线、胶带、荧光笔高亮、马克笔橙麦克风圆章，不改变业务逻辑/测试语义。**仍未解决：物理 ARM64 真机直接语音、真人直接对麦克风演示、真实耗电/发热/蓝牙/音频焦点、低内存设备风险、首字延迟未达 ≤500ms、Release APK 为 debug-key 本地签名、SenseVoice 许可证复核。** 所有识别均为真实本地模型，不存在模拟识别或伪造便签。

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

方案 A 已确认；ASR 运行时（LiteRT 2.1.6）、SenseVoice 模型与 Feature 管线已在 Phase 3 接入正式 App，模型由构建任务从 `.tools/models` 打包（不入库）；不擅自更换为 ONNX / 云端 / 系统语音识别。

## Phase 3 · 本地 ASR 推理与流式识别（引擎完成）

- 新增 `speech/preprocessing`（纯 Kotlin Kaldi fbank + LFR(7,6) + CMVN）、`speech/decoder`（CTC 贪心解码 + tokens 还原/标点/CJK 空格处理）、`speech/inference`（LiteRT `Interpreter.runSignature`，`sv_63/125/250/500` 分桶）、`speech/engine`（统一 `AsrEngine`、1 s tick × 3.7 s 尾部窗口、稳定前缀合并、partial/final、错误恢复、性能统计）与 `speech/model`（APK assets 模型安装）。
- **真实模型端到端验证**（Android 16 / API 36 x86_64 模拟器，LiteRT 2.1.6，4 线程）：`SenseVoiceEngineAndroidTest` `OK (1 test)，11.349 s`；两段连续会话：
  - 3.48 s CosyVoice 中文：最终文本与 Phase 1 参考归一化 **CER 0%**；4 窗口，feature 142 ms，inference 1,392 ms，RTF 0.4408；
  - 10.38 s FLEURS 普通话：最终文本归一化 **CER 0%**；11 窗口，feature 348 ms，inference 3,548 ms，RTF 0.3753。
- 特征一致性：Kotlin fbank 对 Phase 1 Python/kaldi-native-fbank 参考的最大绝对误差 **1.94e-4**；LFR+CMVN 最大绝对误差 **2.79e-5**（`cosyvoice_zh.wav`，55,680 samples → 346 fbank / 58 LFR 帧）。
- 覆盖 partial/final 更新（增量结果在 `StateFlow` 中逐步出现）、两段会话状态/统计重置、推理失败保留 confirmed 文本并可开始新会话、模型缺失/初始化失败、停止/释放与关闭状态。
- 模型打包：`python phase1/fetch_models.py` 后，Gradle `syncAsrAssets` 将 `.tools/models/sensevoice-small/` 的 `sensevoice_small_q8.tflite`、`tokens.txt`、`cmvn.json` 复制为 `assets/asr/`；带模型 debug APK 约 **298 MB**（模型不入库）。未拉取模型时 APK 不含 ASR 资源，引擎返回 `MODEL_UNAVAILABLE`。
- Phase 3 交付时尚未接入录音页；该接线已在 Phase 5 完成。尚未在 ARM64 物理设备上验证性能/内存；SenseVoice 上游许可证需发布前复核。复现与细节见 [phase3/README.md](phase3/README.md) 与 [docs/MODEL_INTEGRATION.md](docs/MODEL_INTEGRATION.md)。

## Phase 4 · 数据库与便签系统（业务模块完成）

- **数据层**：`data/entity/NoteEntity`（`notes` 表：id、title、content、audioPath、createdAt、updatedAt、duration、language）、`data/dao/NoteDao`、`data/database/AppDatabase`（`memento.db`，v1，schema 导出到 [app/schemas/com.memento.data.database.AppDatabase/1.json](app/schemas/com.memento.data.database.AppDatabase/1.json)）、`data/repository/NoteRepositoryImpl`、`AppDataContainer`。
- **领域层**：`domain/model/Note`、`HistoryGroup/HistorySection`、`domain/repository/NoteRepository`；用例 `NoteAutoSaver`、`EditNoteUseCase`、`DeleteNoteUseCase`、`SearchNotesUseCase`、`ObserveRecentNotesUseCase`、`ObserveHistoryUseCase`、`NoteTitleGenerator`。
- **行为**：`NoteAutoSaver` 首次非空进度创建一条便签、后续与最终结果更新同一 id（不重复创建）；空白进度不覆盖草稿；失败返回 `Result.failure` 并保留 id 可重试；`finish` 写入最终文本/时长/更新时间。`EditNoteUseCase` 保留 createdAt 并更新 updatedAt；`TitleGenerator` 从首句生成标题（最多 24 个 code point）；删除便签时 best-effort 清理受管 `audioPath` 文件；历史按本地创建日期分组为今天/昨天/更早；搜索为标题+正文字面子串（ASCII 大小写不敏感、`%`/`_` 不当通配符）。
- **真实验证（Phase 4 当时）**：JVM 单元测试新增 31 个，总数 **82/82 通过**；Android 真实 Room/SQLite 测试 `NoteDatabaseAndroidTest` **9/9 通过（0.903 s）**，覆盖全字段 CRUD、Flow 反应、排序/limit、搜索、编辑、自动保存落库、历史分组、受管音频清理、24 路并发插入，以及文件数据库关闭→重开→读取→编辑→再次重开的持久化。Phase 5 最终版相关结果见 Phase 5 与本阶段测试命令。
- **后续接线（已在 Phase 5 完成）**：周期自动保存调度、编辑器防抖自动保存、首页/历史/搜索/详情/设置 UI 与删除全部数据现已接入；详见下方 Phase 5。
- 当前数据库版本 1，尚无迁移路径；后续 schema 变更必须提供显式 `Migration` 并增加 migration 测试（不使用破坏性重建）。可选原始音频保存尚未启用。
- 详细设计见 [docs/DATABASE_SCHEMA.md](docs/DATABASE_SCHEMA.md)，测试记录见 [docs/TEST_REPORT.md](docs/TEST_REPORT.md) §14。

## Phase 5 · 完整 UI 与 ViewModel 接线

| 首页 | 实时录音 | 搜索 | 设置 |
|---|---|---|---|
| ![首页](docs/screenshots/phase5-home.png) | ![实时录音](docs/screenshots/phase5-recording-live.png) | ![搜索](docs/screenshots/phase5-search.png) | ![设置](docs/screenshots/phase5-settings.png) |

- **录音页**（`presentation/recording`）：显式权限说明 → 系统授权 → 自动开始；真实 `AudioRecord`（16 kHz/PCM16/20 ms 块）通过无丢弃回调队列按序送入 SenseVoice，偏流式显示 confirmed/partial 文字，计时与波形来自真实样本/RMS；结束会排空音频、`finishSession`、自动保存，并在保存成功后进入详情。支持模型不可用、权限拒绝、处理错误、保存失败重试等状态；周期每 1.5 s 保存已确认文字（若存在），崩溃/强制停止后可恢复草稿。
- **首页**（`HomeViewModel`）：最近记录来自 Room Flow（最多 5 条横向卡片），点击进入详情；工具栏搜索、历史、设置入口全部接入真实页面。
- **便签详情/编辑**（`NoteDetailViewModel`）：可编辑标题/正文，450 ms 防抖自动保存；离开时 `flushPendingSave` 不丢最后输入；复制、真实删除（带确认）与删除后返回；不存在/加载中状态。
- **历史**（`HistoryViewModel`）：Room → 今天/昨天/更早分组、组内创建时间倒序；空状态。
- **搜索**（`SearchViewModel`）：输入后 120 ms 防抖查询标题+正文，结果高亮匹配关键词；空查询提示、无结果状态、结果进入详情。
- **设置**（`SettingsViewModel`）：识别语言（自动/中文/English）持久化到本地 SharedPreferences，下一次录音生效；删除全部便签（确认 + 真实删除，含受管音频清理）；模型状态、推理运行时、版本、隐私声明。无网络权限。
- **工程接线**：`MementoApp` 创建 `AppDataContainer`（Room + `RecognitionPreferences`），`MementoNavHost` 按目的地创建 ViewModel；`PlaceholderScreen` 与占位字符串已移除。
- **真实验证**：模拟器（Android 16/API 36/x86_64）手动真实录音：权限流程 → 实时识别界面 → 结束保存 → 详情；真实进程强制停止后草稿（周期自动保存）在重启后仍显示于首页。自动化：JVM 86/86、`NoteDatabaseAndroidTest` 9/9、`MementoUiFlowTest` 3/3、`MementoNavigationTest` 6/6。
- **未完成 / 限制**：可选原始音频保存未启用；物理 ARM64 设备的长时间录音、内存与功耗尚未验证；SenseVoice 上游许可证需发布前复核；模拟器无音频输入时模型可能输出单个语气词（如“被”“。”），这是真实模型行为而非模拟结果。

## Phase 6 · 模块集成与离线端到端验证

- **异常中断恢复**：`RecordingViewModel` 观察真实 `AudioRecorder` 状态与引擎状态；AudioRecord 读取失败、权限中途撤销或 ASR 窗口失败时，自动收尾（排空已入队音频、`finishSession`、保存已确认文字）。已确认文字非空时进入详情；完全无确认文字的中断会话显示错误态且不伪造空便签。
- **可测试接缝**：`RecordingViewModel` 新增可注入的 `engineFactory` / `recorderFactory`（生产默认仍是真实 `SenseVoiceAndroidRuntime` 与 `AudioRecorder.android`）。测试用 WAV PCM 输入适配器仅替换 AudioRecord 这一层；识别仍由真实 SenseVoice 模型执行，自动保存/Room/Flow 全部走生产代码。
- **真实录音路径**：`realAudioRecord_productionRecorderPathRecordsAndSavesNote` 使用真实 `AudioRecord` + 真实 ViewModel/引擎/Room，在模拟器近静音输入下录音 3 秒并保存（真实模型输出标点/单字，不伪造）；`MementoRecordingUiAndroidTest` 从真实 `MainActivity` 点击麦克风、授权、等待“正在聆听”、停止、进入 NoteDetail，验证 UI→ViewModel→音频→引擎→Room 全链路。
- **离线验证**：在模拟器开启飞行模式（`airplane_mode_on=1`）后运行 `RecordingPipelineAndroidTest`（7/7，19.762s）与 `MementoRecordingUiAndroidTest`（1/1，9.83s），全部通过；应用 manifest 不申请 `INTERNET` 权限（测试显式断言）。测试结束恢复飞行模式关闭（`0`）。
- **真实识别回归**（真实模型，测试音频为 Phase 1 已有真实录音）：
  - 中文 CosyVoice 片段经生产 ViewModel→AudioRecorder→引擎→NoteAutoSaver→Room→Home/History/Search：**CER 0.0**，录音时长 3480 ms，只生成 1 条便签。
  - 英文 FLEURS `fleurs_en_01`（CC-BY-4.0，仅测试资产）经同一链路：**WER 5.26%**（参考文本自动模式 Phase 1 全片段结果），录音时长 10560 ms。
  - AudioRecord 读取失败（夹具在结尾返回 -1）→ 自动恢复并保存同一中文结果（CER 0.0）。
  - 引擎在确认文字后模拟失败 → 自动调用 `finishSession` 并保存“已确认的恢复文字”。
  - 模型不可用 → Error/ModelUnavailable，不创建便签，不启动录音器。
- **测试资产**：新增 `app/src/androidTest/assets/phase6/fleurs_en_01.wav` 与 `expectations.json`；FLEURS 英文片段仅用于测试，来源/署名见 [test asset README](app/src/androidTest/assets/phase6/README.md) 与 [phase6/README.md](phase6/README.md)。
- **未完成 / 限制**：真实麦克风语音质量（本机模拟器无宿主音频输入）与物理 ARM64 长时性能/内存/功耗仍属 Phase 7；测试 WAV 输入不能替代最终真机中文/英文/中英混合演示；SenseVoice 上游许可证需发布前复核。

## Phase 7 · 性能优化、验收测试与 Release APK

| 5 分 24 秒实时录音（Release） | 自动保存后的详情 |
|---|---|
| ![长录音](docs/screenshots/phase7-long-recording.png) | ![长录音详情](docs/screenshots/phase7-long-detail.png) |

- **长会话内存优化**：`SenseVoiceStreamingEngine` 在滑窗处理后压缩不再需要的旧音频；缓冲以绝对采样位置维护，时间戳不变。5 分钟音频会话保留样本峰值 **74,880 samples（约 4.68s）**，而非整段 4,800,000 samples。Native/PSS 的主要占用来自模型与推理运行时。
- **Release APK**：`app/build/outputs/apk/release/app-release.apk`，**285,580,186 bytes**，SHA-256 `a8d1e7f1b32ce1c5efd1dfba1eae6e9787f0225952fd31fa5fd1dc06d070b8e8`，versionName **1.0.0** / versionCode 2，R8 `isMinifyEnabled=true` + `isShrinkResources=true`。**当前用 Android Debug keystore 签名，仅适合本地安装验收；生产分发前必须替换为私有 release keystore。** 模型以 stored 方式打包（不压缩），manifest 无 `INTERNET`。
- **Release 冒烟**：本机 Android 16 x86_64 模拟器上安装并启动、真实录音 14s 后保存到详情；再次真实 UI 录音 **05:24** 后自动保存成功，无崩溃/OOM。录制末尾 `dumpsys cpuinfo` 进程约 **47%**（32% user + 15% kernel，采样），PSS 约 **1.25 GB**；电池 100%→100%、25℃（模拟器电池不反映真实耗电）。
- **长会话引擎测试**（`PerformanceLongSessionAndroidTest`）：300s 真实录音重复音频、真实模型；准备 368 ms（缓存命中）、初始化 3,816 ms、处理 wall 115,645 ms、进程 CPU 124,475 ms、RTF **0.3611**、300 窗口；初始化后 PSS 1,350,917 KB，会话结束 1,119,673 KB（Native 约 1.02 GB）。
- **准确率**（`Phase7AccuracyAndroidTest`，真实 Android 流式引擎）：中文基础 6 段 **CER 7.21%**（Phase 1 桌面全片段 3.13%）；英文基础 4 段 **WER 5.21%**；语速派生 0.85×/1.15×：中文 4 段 CER 3.57%、英文 6 段 WER 7.04%；白噪声 10dB/5dB：中文 4 段 CER 8.13%、英文 6 段 WER 12.72%；构造中英连续段（中文句+静音+英文句）联合 CER 8.25%/WER 13.64%，两种语言均出现但丢失英文开头 “And so my”，自然句内混说未测试。
- **未达成/风险**：应用 PSS 约 1.2–1.35 GB，低内存手机有被系统回收风险；首次输出非空文本位于音频 1s 处（Phase 1 真实模拟约 1.19s），**未达 P95 ≤500ms 目标**；中文流式结果有跨窗重复（如“金金属”“方方式”），来自现有滑窗拼装；耗电无法在模拟器测量；未在物理 ARM64 上验证真实麦克风语音。详见 [phase7/README.md](phase7/README.md)。

## Phase 8 · 最终验收补测（固定语料扩展、主机麦克风与线程探测）

![主机麦克风真实采集测试](docs/screenshots/phase8-host-mic-live.png)

- **30 中文 + 20 英文真实 FLEURS 语料**（2–11s，CC-BY-4.0，测试专用）：`Phase8CorpusAndroidTest` 共评估 **90 个片段**（30 zh/20 en 基础 + 6 zh/4 en 语速派生 + 6 zh/4 en 白噪声派生 + 20 个构造中英连续段），使用真实 Android 流式引擎。实测：中文基础 CER **7.60%**、英文基础 WER **11.96%**、中文语速 CER 12.99%、英文语速 WER 8.12%、中文白噪声 CER 10.01%、英文白噪声 WER 18.23%、构造 mixed20 CER 8.25%/WER 14.62%；首次非空输出全部在音频 1,000ms，RTF 0.247–0.360，测试耗时 263.192s。
- **构造 mixed 与噪声的边界**：20 个 mixed 是“整句中文 + 静音 + 整句英文”的真实录音拼接，**不是自然句内语码转换**；噪声为合成高斯白噪声，不是录音环境噪声；语速为线性重采样。数量上覆盖了计划建议的 30/20/20/10/10，但混合/噪声的“自然真实性”仍未满足最终演示要求。
- **线程探测**（`EngineThreadTuningAndroidTest`，1/2/4 线程）：PSS 约 1.32–1.35GB、Native 约 1.02GB，减少线程数没有有意义的内存节省；关闭引擎后 PSS 可回落到约 191–194MB。生产默认仍使用 4 线程；内存风险保留。
- **主机麦克风试验**：模拟器以 `-allow-host-audio` 启动（不加 `-no-audio`），主机播放真实 WAV，Android 真实麦克风/权限/引擎/自动保存链路收到音频并产生实时文本；但回采转录严重失真（如 cosyvoice 得到“我号会落的衣果할요”“我come朋6.”，三片段合并得到“我机号合作做的比我还还好哟was a big.”）。这证明真实输入链路可以工作，但音频回采质量不能用于验收；仍需物理真机直接对麦克风说话。详见 [phase8/README.md](phase8/README.md)。
- **复现**：`python phase8/fetch_fleurs_corpus.py --zh 30 --en 20` 流式获取 FLEURS；随后 `am instrument -e class com.memento.accuracy.Phase8CorpusAndroidTest`（约 4.4 分钟）。测试资产仅进入 test APK（最终测试 APK 18,640,271 bytes），不进入 release APK。
- **最终验收仍未关闭**：无物理 ARM64 真机、无真人直接对麦克风的中文/英文/中英混合演示；自然句内混说未测；真实环境噪声/耗电/发热/耳机/蓝牙/来电/音频焦点未测；PSS 1.2–1.35GB 低内存风险；首次输出 ~1s 未达 P95 ≤500ms；Release APK 为 debug-key 本地签名；SenseVoice 许可证需发布前复核。

## Phase 9 · 自然中英混说（SEAME）与真实环境噪声评估

- **自然句内中英混说**：`phase9/fetch_seame.py` 从 SEAME dev（`AudioLLMs/seame_dev_man`）取 20 段句内混说真实录音（2–8s）；`Phase9CodeSwitchAndroidTest` 在真实 Android 引擎上评估：整体 CER **33.59%**、中文部分 CER **41.76%**、英文部分 WER **61.63%**，17/20 片段同时输出中英文，语言检测 zh 15 / en 2 / yue 3，平均 RTF 0.4859，测试 62.445s。结论：**自然句内中英混说不可用**——这与 Phase 1 记录的“单窗口只转写一种语言”风险一致（英文词被音译、丢弃或拼写损坏，如 "iTouch"→"i touchuch"、"project"→"projectject"、"bak-kut-teh"→"巴骨得啦"）。
- **真实环境噪声**：`phase9/fetch_noise.py` 取 6 段真实 ambient crowd noise（CC 标注），与 10 中文 + 10 英文 FLEURS 按 10dB/5dB SNR 混合；`Phase9RealNoiseAndroidTest` 40 段实测：中文 10dB CER **11.45%**、英文 10dB WER **13.84%**、中文 5dB CER **13.79%**、英文 5dB WER **18.61%**，平均 RTF 0.2797，测试 95.694s。与无噪基础集（7.60%/11.96%）相比噪声下准确率下降。
- 两组测试资产仅进入 test APK（`assets/phase9/`，约 4.4MB；测试 APK 最终 23,246,405 bytes），release 1.0.0 不变（285,580,186 bytes，SHA-256 `a8d1e7f1…`）。无生产代码改动。
- 复现与来源：见 [phase9/README.md](phase9/README.md)；资产来源 SEAME dev（Lyu et al. 2010，研究用途）、ambient noise（CC）、FLEURS（CC-BY-4.0），均仅测试使用。
- **仍未关闭**：物理 ARM64 真机、真人直接对麦克风演示、真实耗电/发热/耳机/蓝牙/来电/音频焦点、低内存设备风险（PSS ~1.2–1.35GB）、首次输出约 1s（未达 P95≤500ms）、Release APK debug-key 本地签名、SenseVoice 许可证复核。

## Phase 10 · 可选原始录音保存（WAV）与验收收尾

- **设置开关**：设置 → 录音 →「保存原始录音」（默认关闭，`memento_settings/save_audio`），点击即时持久化，下一段录音生效。
- **WAV 写入**：`speech/audio/PcmWavWriter.kt`（纯 Kotlin + `java.io`）把 `AudioRecorder` 每块 20ms 音频同步追加写入 `filesDir/audio/recording_<ts>.wav`（16kHz mono PCM16，标准 44 字节 RIFF 头）；每 1.5s 自动保存 tick 回写 RIFF/data 长度，进程被杀后的残留 WAV 仍可播放；写入失败不中断识别，录音页显示「原始录音写入失败」。
- **与便签绑定**：周期 `saveProgress` / 最终 `finish` / `retrySave` 携带 `audioPath`；保存失败可重试时保留已 finalize 的 WAV 与路径；无确认文字的异常中断不建便签并删除部分 WAV；`CleanupOrphanAudioUseCase` 在新录音开始且开关开启时清理 `filesDir/audio` 中未被引用的孤立 WAV。
- **详情播放**：`NoteDetailScreen` 在有 `audioPath` 且文件存在时显示「原始录音 · WAV · 16 kHz」卡片与播放/停止按钮，使用系统 `MediaPlayer` 真实播放，播完/出错/离开释放；失败 Toast。
- **删除**：删除单条便签沿用 `NoteRepositoryImpl` 受管目录清理；设置页“删除全部便签”逐条删除同样清理 WAV。
- **验证**：JVM **92/92**（新增 `PcmWavWriterTest` 3、`CleanupOrphanAudioUseCaseTest` 3）；`MementoUiFlowTest` 4/4；`RecordingPipelineAndroidTest` 12/12；`NoteDatabaseAndroidTest` 9/9；`MementoNavigationTest` 6/6；联合回归 **31/31**；`MementoRecordingUiAndroidTest` 单独 1/1；`SenseVoiceEngineAndroidTest` 1/1；`AudioRecorderAndroidTest` 1/1；Lint 0 errors/8 warnings。
- **手动实测**：Debug 真实录音 19.4s → `recording_1797666815808.wav` 620,588 bytes（`file`: WAV audio, LE, 16-bit, mono, 16000 Hz, PCM），DB `audioPath` 指向该文件，详情页播放/停止切换正常，删除便签后 DB 行与 WAV 均清除；Release（R8）开启开关后真实录音 13s，详情显示并可播放原始录音，无崩溃。
- **产物**：Release 1.0.0 重新构建 **285,584,338 bytes**，SHA-256 `41af8f5fa888233de3d8694c7d6db2981d0219a741a92b9f62f3363d734adf33`（仍 debug key 本地签名）；Debug 298,900,765 bytes；test APK 23,246,405 bytes。
- **已知问题**：`MementoRecordingUiAndroidTest` 与其他 Compose 测试同进程运行时出现 Compose idling 超时（单独运行 1/1 通过）。
- 复现与细节见 [phase10/README.md](phase10/README.md)；截图 `docs/screenshots/phase10-*.png`。
- **仍未关闭**：物理 ARM64 真机、真人直接对麦克风演示、真实耗电/发热/耳机/蓝牙/来电/音频焦点、低内存设备风险（PSS ~1.2–1.35GB）、首次输出约 1s（未达 P95≤500ms）、中文跨窗重复、Release debug-key 签名、SenseVoice 许可证复核；自然句内中英混说已确认为模型限制。

## Phase 11 · 首字输出延迟诊断（早期首窗）

- **问题**：默认 `stride=1000ms`、`window=3700ms`、`guard=700ms`，首个窗口需等音频 1s 才解码；P95 ≤ 500 ms 未达。
- **实现**：`AsrEngineConfig.earlyFirstWindowMs: Int = 0`（默认关闭，不改变生产行为）与 `earlyFirstWindowSamples`；`SenseVoiceStreamingEngine` 启用时先在 `earlyFirstWindowMs` 解码一次 provisional 首窗，随后回到 `strideSamples` 网格（1s、2s…），后续窗口/提交/最终转写与基线一致。JVM 新增 2 个测试，总数 **94/94**。
- **结果**（`Phase11FirstOutputLatencyAndroidTest`，AVD x86_64，6 段 FLEURS）：
  - 加速喂入：**OK，93.639 s**；500/800/900 ms 首次非空音频时间分别 500/800/900 ms；最终文本与基线一致；RTF 0.3834→0.4182–0.4254。
  - 实时 20ms 节拍：**OK，110.712 s**；默认首字墙钟 **1269–1427 ms**（音频 1000 ms + 推理约 0.27–0.43 s）；500 ms 早期首窗 **814–970 ms**。
  - 早期首窗首段 partial 很短/不稳定（`Okay.`/`Yeah.`/`.`/`The cabbbage.`），只改善出现时间，不提升首窗内容质量。
- **结论**：早期首窗把首字从 ~1.3 s 降到 ~0.9 s，**仍未达到 P95 ≤ 500 ms**；默认保持关闭，是否启用需产品/真机决策，未擅自更换技术路线。
- **回归**：联合回归 **31/31**（70.74 s）；Lint 0 errors / 8 warnings；Release 未重建（仍为 Phase 10 的 285,584,338 bytes，SHA-256 `41af8f5f…`）。
- 复现与细节见 [phase11/README.md](phase11/README.md)。
- **仍未关闭**：物理 ARM64 真机/真人直接麦克风、真实耗电/发热/低内存、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核、`MementoRecordingUiAndroidTest` 同进程 idling 超时（单独通过）。

## Phase 12 · 跨窗重复 token 修复（流式拼装去重）

- **问题**：`zh_02` 出现 `…当然也是金金属。`、`zh_05` 出现 `…得到有效利利用时…`；逐窗口日志显示边界 token 在上一窗口提交后，下一窗口因时间戳漂移落到 cutoff 之后被再次追加。
- **修复**：`SenseVoiceTranscriptAssembler.commitRange` 对候选 token 前缀去重——与已提交最后 token 文本相同且 `startSec - lastCommitted.endSec <= 0.2s` 时丢弃，更远的同文本 token 保留。窗口解码/partial/最终窗口逻辑不变。
- **测试**：JVM 新增 2 个（边界重复丢弃、更远同文本保留），总数 **96/96**；新增 `Phase12DuplicateDiagnosticAndroidTest` 逐窗口诊断。
- **复测**：诊断 25.182 s（`zh_02` `…金属。`、`zh_05` `…有效利用时…`）；`Phase8CorpusAndroidTest` 90 片段 375.89 s：zh base CER **6.41%**（前 7.60%）、en base WER **10.68%**（前 11.96%）、zh speed 10.10%、en speed 6.34%、zh noise 10.01%、en noise 14.08%、mixed20 CER 6.67%/WER 13.31%；`Phase9CodeSwitch` 整体 CER 33.43%（前 33.59%）、英文 WER 61.63%；`Phase9RealNoise` zh10dB 10.22%、en10dB 13.19%、zh5dB 12.77%、en5dB 18.27%；联合回归 **31/31**；Lint 0 errors / 8 warnings。
- **产物**：Release 重新构建 **285,584,338 bytes**，SHA-256 `2a0c750e11b5418726b9518d9b71ae0f82e872505952a6f567c63d7a936a0f24`（仍 debug key）；Debug 298,900,765 bytes；test 23,246,405 bytes。
- 复现与细节见 [phase12/README.md](phase12/README.md)。
- **仍未关闭**：物理 ARM64 真机/真人直接麦克风、真实耗电/发热/低内存、P95 ≤ 500ms 首字延迟（Phase 11 早期首窗默认关闭）、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核、`MementoRecordingUiAndroidTest` 同进程 idling 超时（单独通过）。

## Phase 13 · UI 视觉重构（「纸上留声」）

- **设计方向**：Memento 是一本随手记下灵感的私人纸本——象牙纸底 + 极淡暖光 + 确定性纸纹；近黑暖墨正文；铜色只作装饰与主控件；首页麦克风「印章」是全页唯一强焦点。
- **参考**：`edisonmbli/refactoring-ui-skill`（Refactoring UI）按 Workflow C/D 审计；遵循其「现有设计系统优先」原则翻译为 Compose token，不引入 Tailwind、不改业务逻辑/导航/权限/测试语义。
- **色板**：`Background #F5F0E6`、`Surface #FFFDF8`、`Beige #EDE4D5`、`PrimaryText #2C2924`、`SecondaryText #6B6357`（5.2:1）、`SecondaryTextDeep #575046`（7.0:1）、`AccentDeep #7B5C3E`（5.4:1）、`Error #A34E47`、`Success #4F7058`；`Accent #B08E6A` 仅装饰。
- **系统化**：新增 `MementoElevation` 五档（Flat/Contact/Raised/Floating/Overlay）、4dp 步进 token（Space2、SmallCorner、RuleWidth、RecentCardWidth、InputHeight、PrimaryButtonHeight、ControlSize 等）与 `Index`/`Quote`/`Timer`/`NoteTitle`/`ReadingBody` 字体角色。
- **新组件**：`Paper.kt`（`PaperBackground` / `paperSurface()` / `BronzeRule` / `EditorialLabel` / `ruledPaper` / `PaperDivider` / `SealDisc`）。
- **页面**：首页重写为纸本封面（左侧编辑式页眉、「纸上留声」眉题 + 主问题 + 麦克风印章、带铜边索引卡、静默底栏）；二级页面顶栏左对齐 + 短铜线；`NoteCard` 索引卡；`EmptyState` 纸面化；录音稿/详情正文 17sp/29sp 横线纸；设置/搜索/历史标题加铜线并归位离散间距；字体子集重新生成（charset 357）。
- **验证**：JVM **96/96**；Lint **0 errors / 8 warnings**；联合回归 **31/31**（64.778 s）；其余设备测试 **3/3**（27.253 s）；截图走查 Home/历史/详情/搜索/设置/录音页（`docs/screenshots/ui-redesign-*.png`）。
- **产物**：Release 重新构建 **285,591,510 bytes**，SHA-256 `f7aa62951332dd24c36734d4a31dfde0ec5d31151874536fa5084abe832b0a46`（debug key）；Debug 298,901,557 bytes；test 23,246,405 bytes。
- 细节与审计表见 [phase13/README.md](phase13/README.md)。
- **仍未关闭**：物理 ARM64 真机/真人直接麦克风、真实耗电/发热/低内存、P95 ≤ 500ms 首字、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核；未做深色模式。

## Phase 14 · Looseleaf 手绘纸本 UI

- **背景**：用户对 Phase 13「纸上留声」不满意，指定参考 **Looseleaf**（<https://kevintngo.github.io/looseleaf/>，PickUI 收录，React 手绘版 shadcn/ui，MIT）并允许推倒重来。Memento 为原生 Compose，只取其设计系统（纸张 stock、墨线抖动、marker 填充、胶带、旋转、阴影），用 Compose Canvas 自行实现，不引入 Web 代码。
- **意象**：桌面上的便签本——鼠尾草绿桌面 `#A8C8BB`→`#93B4A7` + 暗角 + 确定性纸纹；纸张 `#F8F5EE`/`#FBF6E9`/`#F8F2DE`/`#DCC8A3`/`#FBF8F1`；便利贴五色（黄/绿/橙/蓝/粉）+ 胶带 + 小角度倾斜；主墨 `#2A2420`（14.1:1）、软墨 `#4A423B`（9.0:1）、铅笔 `#5A554E`（6.8:1）；马克笔橙 `#DF6B3C`、橙褐字 `#A4502A`（5.1:1）、高亮 `#F8DC4C`、红毡 `#C2412D`、绿毡 `#3B7A4B`、蓝墨 `#2C4F9E`。
- **字体**：**LXGW WenKai**（霞鹜文楷，SIL OFL 1.1）Regular/Medium 子集（161,508 / 161,480 B）用于静态界面文案；动态用户内容（便签标题/正文/录音稿）仍用系统 Sans；移除 Noto Serif SC。
- **新组件**：`Sketch.kt`（`DeskBackground`、`deskSurface`、`SketchSheet`、`sketchSurface`、`sketchCircleSurface`、`TapeStrip`、`StickyNote`、`HighlightedText`、`SketchRule`、`SketchUnderline`、`ruledSheet`、`SketchDivider`、`SketchTag`）；抖动由确定性 `Random(seed)` 生成，不闪烁。
- **页面**：Home 为绿色桌面 + 贴胶带黄色便利贴（标签/问题/手绘下划线/马克笔橙麦克风圆章）+ 五色便利贴横滑最近记录 + 纸片胶囊 dock；Recording 横线本录音稿 + 马克笔橙波形；NoteDetail 整页手绘纸片；Settings 分组纸片卡；Search 纸片搜索框；History/Search 手绘纸张卡。
- **验证**：JVM **96/96**；Lint **0 errors / 8 warnings**；联合回归 **31/31**（77.007 s）；截图 `docs/screenshots/ui-sketch-*.png`（Home/历史/详情/设置/搜索/录音页）。
- **产物**：Release 重新构建 **285,464,161 bytes**，SHA-256 `f947e2a697266b13f7688fffaff8732fe21394d1ac6f41e3e1b817379924ba11`（debug key）。
- 细节与过程见 [phase14/README.md](phase14/README.md)。
- **仍未关闭**：物理 ARM64 真机/真人直接麦克风、真实耗电/发热/低内存、P95 ≤ 500ms 首字、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核；未做深色模式。

## Phase 2 · 音频采集（AudioRecorder 模块完成）

- 新增独立 `com.memento.speech.audio` 模块：16 kHz 单声道 PCM16、20 ms 分块（320 samples）、5 s 环形缓冲（80,000 samples）、RMS/峰值/dBFS 音量检测、`StateFlow` 状态与 `SharedFlow` 音频块、显式权限检查与生命周期（Idle / Recording / Error / Released）。
- `AudioRecorder` 通过 `AudioInputFactory`/`AudioInput` 与 Android 解耦，生产入口 `AudioRecorder.android(context)` 使用真实 `AudioRecord`（MIC）；采集循环运行在注入的 IO dispatcher，不阻塞 UI。Android 适配器只在 `RECORD_AUDIO` 已授予时启动。
- 单元测试新增 **24 个**（AudioConfig 5、AudioRecorder 8、PcmAudio 6、PcmRingBuffer 5），覆盖 PCM 归一化、音量、环形缓冲、分块顺序、权限拒绝、初始化失败、读取失败、重复启动、停止/重启与释放；JVM 单元测试总数 28 个，全部通过。
- 真实设备链路：`AudioRecorderAndroidTest` 在开启宿主音频的 Android 16 模拟器上通过真实 `AudioRecord` 采集到 5 个分块（1,600 samples），并验证停止与释放；输入近静音（RMS -120 ~ -78 dBFS，峰值 2.44e-4），物理设备的语音内容、麦克风占用、来电打断与音频焦点切换仍待 Phase 6 真机验证。
- Manifest 新增 `RECORD_AUDIO`；Phase 5 已接入运行时权限引导、拒绝后的系统设置入口与真实录音页。物理设备的语音内容、麦克风占用、来电打断与音频焦点切换仍待 Phase 6 真机验证。

## 技术栈与版本矩阵

| 项 | 版本 |
|---|---|
| 语言 | Kotlin 2.2.21 |
| UI | Jetpack Compose（BOM 2025.12.01 · Compose UI 1.10.0 · Material 3 1.4.0） |
| 字体 | Instrument Serif（品牌词）+ Noto Serif SC 子集 400/500/600（展示标题）+ 系统 Sans（正文 / 控件）；SIL OFL 1.1 |
| 架构 | 单 Activity + Compose Navigation，MVVM + Repository + StateFlow；`domain` / `data` / `speech` / `presentation` 全链路已接线；每个目的地由 `MementoNavHost` 创建对应 ViewModel |
| 构建 | Android Gradle Plugin 8.13.2 · Gradle 8.14.3 · Gradle Kotlin DSL |
| SDK | compileSdk / targetSdk 36 · minSdk 26（Android 8.0）· Build-Tools 36.1.0 |
| 依赖 | Navigation Compose 2.9.7 · Lifecycle 2.9.4 · Activity Compose 1.12.2 · Core KTX 1.17.0 · Coroutines 1.10.2 |
| 音频 | `AudioRecord`：Phase 2 `speech/audio` 模块（16 kHz 单声道 PCM16、20 ms 分块、5 s 环形缓冲、RMS/峰值 dBFS）；Phase 5 录音页与权限引导已接线；无丢弃 `onChunk` 回调队列保证推理期间不丢音频 |
| 模型运行时 | **LiteRT Android 2.1.6（`implementation`）**：SenseVoice-Small Q8 TFLite，`sv_63/125/250/500` 签名；桌面参考 Python LiteRT 2.4.1；模型由 `.tools/models/` 构建时复制进 APK `assets/asr/`（未入库） |
| ASR 引擎（Phase 3） | 纯 Kotlin Kaldi fbank/LFR/CMVN + CTC 解码 + 滑窗稳定前缀合并；1 s tick / 3.7 s 窗口 / 0.7 s 右上下文保护；partial/final `StateFlow` + 性能统计；模型缺失可报告 `MODEL_UNAVAILABLE` |
| ASR 选型（Phase 1） | SenseVoice-Small Q8 LiteRT（方案 A，257 MB，CTC 分桶）；对照：Whisper-Tiny/Base INT8（LiteRT 社区） |
| 持久化 | **Room 2.7.2 + SQLite（KSP 2.2.21-2.0.5 生成）**：`memento.db` v1，`app/schemas/.../1.json`；`NoteDao`/`NoteRepositoryImpl`/`AppDataContainer`；Phase 5 已接入录音周期自动保存、编辑防抖、删除全部便签、历史/搜索/最近记录 Flow |
| 界面（Phase 5） | 首页最近记录（横向卡片）、录音页（权限/实时识别/真实音量波形/倒计时/周期保存/错误重试）、便签详情编辑（450 ms 防抖自动保存、复制、删除确认）、历史（今天/昨天/更早）、实时搜索（120 ms 防抖、匹配高亮）、设置（语言偏好持久化、删除全部便签、模型/版本/隐私） |
| 程序设置 | `RecognitionPreferences`（SharedPreferences）：识别语言 `auto / zh / en`，仅本地存储，下一次录音生效 |
| 构建 JDK | JDK 17–24（本机以 JDK 21 验证；编译目标 JVM 17） |
| 发布（Phase 7） | Release **1.0.0**（versionCode 2）：R8 minify + resource shrinking；`app-release.apk` 285,580,186 bytes；本地验收使用 Android debug keystore 签名（生产前替换）；模型 stored；无 INTERNET |

> **Android Studio 用户请注意**：Android Studio 自带的 JBR 25 高于 Gradle 8.14.3 支持的 JDK 范围（17–24）。请在 *Settings → Build, Execution, Deployment → Build Tools → Gradle → Gradle JDK* 中选择 JDK 17–24（推荐 21）。

## 环境要求

- JDK 17–24（命令行构建验证使用 JetBrains Runtime 21）。
- Android SDK：Platform 36、Build-Tools 36.1.0、Platform-Tools（`adb`）。
- 可选：Android 模拟器（系统镜像 `system-images;android-36;google_apis;x86_64`）或实体设备（Android 8.0+）。
- Python 3.12 + `phase1/requirements.txt`（Phase 1 验证脚本与模型获取）；运行 `python phase1/fetch_models.py` 将 SenseVoice/Whisper 模型下载到 `.tools/models/`（约 375 MB，不提交）。**构建带本地识别能力的 APK 前必须执行此命令**；模型文件通过 Gradle `syncAsrAssets` 进入 APK，缺失时构建仍可完成但识别引擎会报告 `MODEL_UNAVAILABLE`。
- 依赖仓库：项目 `settings.gradle.kts` 优先使用阿里云镜像，`google()` / `mavenCentral()` / `gradlePluginPortal()` 作为回退；Gradle Wrapper 从华为云镜像获取 8.14.3（见 `gradle/wrapper/gradle-wrapper.properties`），可按注释切换为官方地址。

## 构建

首次构建需要联网下载依赖；构建完成后核心功能离线运行。

### Windows · Git Bash / MSYS2（本机验证方式）

```bash
export JAVA_HOME="D:/path/to/jdk-21"
./scripts/build.sh :app:assembleDebug
# 本地验收 Release（R8 + resource shrink，debug keystore 签名）
./scripts/build.sh :app:assembleRelease
```

`scripts/build.sh` 直接通过 JVM 启动 Gradle Wrapper（绕过 MSYS 下 `gradlew` 的类路径转义问题），并把 `.gradle-home`、`.tmp`、`.android-home` 指向项目内部，避免污染全局目录。构建产物：

```text
app/build/outputs/apk/debug/app-debug.apk
app/build/outputs/apk/release/app-release.apk   # 1.0.0 / versionCode 2，本机构建 285,580,186 bytes
app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
```

> Release 的签名当前指向 Android debug keystore（见 `app/build.gradle.kts` 的 `signingConfig = signingConfigs.getByName("debug")`），只用于本地安装与验收；生产发布前必须替换为私有 release keystore 并保管好密码/密钥。`:app:assembleRelease` 仍会触发 `syncAsrAssets`，因此需要先执行 `python phase1/fetch_models.py` 才有识别模型。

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

- 单元测试：`MementoDestinationTest`（4）+ Phase 2 音频模块（`AudioConfigTest` 5、`AudioRecorderTest` 9、`PcmAudioTest` 6、`PcmRingBufferTest` 5）+ Phase 3 ASR 模块（`KaldiFbankTest` 5、`SenseVoiceDecoderTest` 6、`SenseVoiceTranscriptAssemblerTest` 6、`SenseVoiceStreamingEngineTest` 6）+ Phase 4/5 领域模块（`NoteTitleGeneratorTest` 6、`NoteAutoSaverTest` 8、`EditNoteUseCaseTest` 4、`NoteUseCasesTest` 5、`ObserveHistoryUseCaseTest` 6、`SearchNotesUseCaseTest` 3、`DeleteAllNotesUseCaseTest` 2），共 **86 个**，全部通过。
- 仪器测试：`MementoNavigationTest`（6 个用例，在真实 `MainActivity` 上验证首页与 Recording/Search/History/Settings 四个真实页面的往返）。`MementoUiFlowTest`（3 个用例，真实 Room 种子数据 + 真实 Compose 页面）：首页最近记录、历史分组、实时搜索与详情打开；编辑防抖自动保存并通过离开 flush 落库、重开验证、删除；语言偏好持久化与删除全部便签。Phase 7 最终一次回归（引擎缓冲优化后）：UI flow **3/3（15.98 s）**、导航 **6/6（16.604 s）**、Room **9/9（0.621 s）**、离线管线 **7/7（21.479 s）**、离线录音 UI **1/1（11.33 s）**。另保留 `AudioRecorderAndroidTest`（真实 `AudioRecord` 采集冒烟，需麦克风与运行时权限，未授权时跳过）：
  ```bash
  adb shell pm grant com.memento.app android.permission.RECORD_AUDIO
  adb shell pm grant com.memento.app.test android.permission.RECORD_AUDIO
  adb shell am instrument -w -r \
    -e class com.memento.speech.audio.AudioRecorderAndroidTest \
    com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
  ```
- Phase 1 兼容性测试：`Phase1TfliteCompatTest`（3 个用例，需先按 [phase1/README.md](phase1/README.md) 推送模型/向量并以 `-e class com.memento.app.asr.Phase1TfliteCompatTest` 运行；未推送时用例自动跳过）。实测结果：SenseVoice `sv_63` 加载 4,579 ms / 推理 564 ms / token 一致；Whisper-Tiny 加载 302 ms / encode 485 ms / decode 2,374 ms / token 一致。
- Phase 3 真实模型测试：`SenseVoiceEngineAndroidTest`（先拉取模型并构建带 `assets/asr/` 的 debug APK；未打包模型时自动跳过）。实测 `OK (1 test)，11.349 s`，两条真实中文片段最终转写归一化 CER 0%：
  ```bash
  adb -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk
  adb -s emulator-5556 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
  adb -s emulator-5556 shell am instrument -w -r \
    -e class com.memento.speech.engine.SenseVoiceEngineAndroidTest \
    com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
  ```
- Phase 4/5 真实数据库测试：`NoteDatabaseAndroidTest`（真实 Room/SQLite；CRUD、Flow、搜索、自动保存、历史、并发、文件数据库重开持久化；Phase 5 最终版实测 **9/9，1.238 s**）：
  ```bash
  adb -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk
  adb -s emulator-5556 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
  adb -s emulator-5556 shell am instrument -w -r \
    -e class com.memento.data.NoteDatabaseAndroidTest \
    com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
  ```
- Phase 5 界面流程测试：`MementoUiFlowTest`（真实 Room 种子 + 真实页面，3 个用例）与 `MementoNavigationTest`（6 个用例）：
  ```bash
  adb -s emulator-5556 shell am instrument -w -r \
    -e class com.memento.app.MementoUiFlowTest \
    com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
  # 导航测试前撤销麦克风权限，避免 Recording 页面自动开始本地模型初始化
  adb -s emulator-5556 shell pm revoke com.memento.app android.permission.RECORD_AUDIO
  adb -s emulator-5556 shell am instrument -w -r \
    -e class com.memento.app.MementoNavigationTest \
    com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
  ```
- 真实录音链路手工验证（Android 16 模拟器，无宿主音频输入）：授权后自动准备/聆听、实时 partial/final 与真实音量（近静音时波形保持低位）、结束保存并进入详情；记录过程中 `sqlite3` 查询到周期保存的草稿（同一 note id），`am force-stop` 后重开 App 首页仍显示该草稿。无音频输入时真实模型可能只输出“被/。”等单字，不构成假识别。
- Phase 6 集成测试：`RecordingPipelineAndroidTest`（7 个用例；真实引擎 + 生产 ViewModel + WAV 输入适配器，覆盖中文/英文、读取失败恢复、引擎失败恢复、模型不可用、真实 AudioRecord、无 INTERNET）与 `MementoRecordingUiAndroidTest`（1 个用例；真实 UI + 真实 AudioRecord/引擎/自动保存）：
  ```bash
  # 使用完成构建并安装的 debug app APK 与 test APK；集成测试会自行授予 RECORD_AUDIO
  adb -s emulator-5556 shell cmd connectivity airplane-mode enable
  adb -s emulator-5556 shell am instrument -w -r \
    -e class com.memento.integration.RecordingPipelineAndroidTest \
    com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
  adb -s emulator-5556 shell am instrument -w -r \
    -e class com.memento.app.MementoRecordingUiAndroidTest \
    com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
  adb -s emulator-5556 shell cmd connectivity airplane-mode disable
  ```
  离线实测：管线 **7/7（19.762 s）**；录音 UI **1/1（9.83 s）**。测试资产 `fleurs_en_01.wav` 来自 Google FLEURS（CC-BY-4.0），仅用于测试。
- Phase 7 性能/精度测试（不可混入常规快速单测；长会话约 2 分钟、精度约 2 分钟）：
  ```bash
  # 5 分钟音频长会话（真实模型，缓冲上界/RTF/CPU/PSS）
  adb -s emulator-5556 shell am instrument -w -r \
    -e class com.memento.performance.PerformanceLongSessionAndroidTest \
    com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
  # 6 中文 + 4 英文 + 10 语速派生 + 10 噪声派生 + 1 构造混合段
  adb -s emulator-5556 shell am instrument -w -r \
    -e class com.memento.accuracy.Phase7AccuracyAndroidTest \
    com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
  # 结果在 logcat：Phase7Perf / Phase7Accuracy
  ```
  实测：长会话 **1/1（120.226 s）**、精度 **1/1（131.502 s）**；精度汇总：zh_base CER **7.21%**、en_base WER **5.21%**、zh_speed CER **3.57%**、en_speed WER **7.04%**、zh_noise CER **8.13%**、en_noise WER **12.72%**。
- Phase 8 验收补测（真实 FLEURS 扩展语料）：
  ```bash
  python phase8/fetch_fleurs_corpus.py --zh 30 --en 20
  adb -s emulator-5556 shell am instrument -w -r \
    -e class com.memento.accuracy.Phase8CorpusAndroidTest \
    com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
  # 线程探测（诊断；每次先 force-stop，传入 -e threads 1/2/4）
  adb -s emulator-5556 shell am instrument -w -r \
    -e class com.memento.performance.EngineThreadTuningAndroidTest -e threads 2 \
    com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
  ```
  实测：`Phase8CorpusAndroidTest` **1/1（263.192 s）**，90 个片段（30 中文 + 20 英文基础、各 10 语速/白噪声派生、20 构造连续混合）；中文基础 CER **7.60%**、英文基础 WER **11.96%**、中文语速 CER **12.99%**、英文语速 WER **8.12%**、中文白噪声 CER **10.01%**、英文白噪声 WER **18.23%**、构造 mixed20 CER 8.25%/WER 14.62%；首次输出全部在音频 1000ms。测试 APK 18,640,271 bytes（仅测试资产；release APK 不变）。线程探测 PSS 1.32–1.35GB，降低线程数无有意义内存收益。主机麦克风回采能收到音频但转录质量不可接受；详见 [phase8/README.md](phase8/README.md)。
- LiteRT 2.1.6 自 Phase 3 起是 **正式 `implementation` 依赖**（模型推理运行时）；Phase 1 的兼容性测试继续复用同一依赖。Room 2.7.2 是 Phase 4 起的正式 `implementation` 依赖（KSP 生成）。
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
│       │   │   ├── domain/
│       │   │   │   ├── model/              # Note、HistoryGroup/HistorySection
│       │   │   │   ├── repository/         # NoteRepository 契约
│       │   │   │   └── usecase/            # NoteAutoSaver、Edit/Delete/Search/History/Recent、TitleGenerator
│       │   │   ├── data/
│       │   │   │   ├── entity/             # NoteEntity（notes 表）
│       │   │   │   ├── dao/                # NoteDao
│       │   │   │   ├── database/           # AppDatabase（memento.db v1）
│       │   │   │   ├── preferences/        # RecognitionPreferences（语言偏好）
│       │   │   │   ├── repository/         # NoteRepositoryImpl、映射
│       │   │   │   └── AppDataContainer.kt
│       │   │   ├── speech/
│       │   │   │   ├── audio/              # AudioRecorder、PCM、环形缓冲、音量、权限（Phase 2）
│       │   │   │   ├── preprocessing/      # Kaldi fbank、LFR、CMVN（Phase 3）
│       │   │   │   ├── decoder/            # CTC 贪心解码、tokens、文本清理（Phase 3）
│       │   │   │   ├── inference/          # LiteRT Interpreter 封装与分桶签名（Phase 3）
│       │   │   │   ├── engine/             # AsrEngine、滑窗合并、partial/final、异常（Phase 3）
│       │   │   │   └── model/              # APK assets 模型安装与运行时组装（Phase 3）
│       │   │   └── presentation/
│       │   │       ├── common/             # MementoTopBar、NoteCard、EmptyState、Formatters
│       │   │       ├── home/               # HomeScreen、HomeViewModel
│       │   │       ├── recording/          # RecordingScreen、RecordingViewModel（真实录音/识别/周期保存）
│       │   │       ├── note/               # NoteDetailScreen、NoteDetailViewModel（防抖编辑/复制/删除）
│       │   │       ├── history/            # HistoryScreen、HistoryViewModel
│       │   │       ├── search/             # SearchScreen、SearchViewModel
│       │   │       └── settings/           # SettingsScreen、SettingsViewModel
│       │   ├── assets/licenses/            # Instrument Serif / Noto Serif SC OFL 文本
│       │   └── res/                        # 字符串、主题、自绘图标、字体、备份规则
│       ├── test/                           # JUnit 单元测试（86 个）
│       └── androidTest/                    # 导航 + Phase 1 LiteRT + Phase 2 录音 + Phase 3 引擎 + Phase 4 Room + Phase 5 UI flow + Phase 6 集成/离线 + Phase 7 精度/长会话 + Phase 8 扩展语料/线程探测（assets/phase6、phase7、phase8）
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
├── phase3/                                 # Phase 3 特征/引擎验证夹具与说明
│   ├── README.md
│   └── make_fixtures.py
├── phase6/                                 # Phase 6 集成/离线验证说明与复现命令
├── phase7/                                 # Phase 7 精度/性能/Release 说明、实测结果与限制
├── phase8/                                 # Phase 8 验收补测：FLEURS 扩展语料、主机麦克风与线程探测
├── phase9/                                 # Phase 9 自然中英混说（SEAME）与真实环境噪声评估
├── phase10/                                # Phase 10 可选原始录音保存（WAV）与验收收尾
├── phase11/                                # Phase 11 首字输出延迟诊断（早期首窗）
├── phase12/                                # Phase 12 跨窗重复 token 修复（流式拼装去重）
├── phase13/                                # Phase 13 UI 视觉重构（「纸上留声」· Refactoring UI 约束）
├── phase14/                                # Phase 14 Looseleaf 手绘纸本 UI（推翻 Phase 13）
├── app/schemas/                            # Room 导出 schema（v1，用于后续迁移）
├── scripts/
│   ├── build.sh                            # Git Bash / MSYS2 构建入口
│   ├── build_fonts.py                      # 字体子集化与许可证同步
├── writing-block.md                        # 原始项目开发方案
├── README.md
└── build.gradle.kts · settings.gradle.kts · gradle.properties
```

> 当前代码都在单 `:app` 模块内按目标分层包组织；`speech`、`domain`、`data`、`presentation` 均已落地并接线，设计理由见 [ARCHITECTURE](docs/ARCHITECTURE.md)。

## 文档索引

| 文档 | 内容 |
|---|---|
| [writing-block.md](writing-block.md) | 原始完整项目开发方案与任务书 |
| [docs/PRD.md](docs/PRD.md) | 产品需求摘要、页面、约束与验收标准 |
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | 架构原则、包结构、导航、版本矩阵、阶段门禁 |
| [docs/UI_DESIGN.md](docs/UI_DESIGN.md) | 颜色 / 字体搭配与子集化 / 排版 / 首页布局 / 动效系统 / 无障碍 |
| [docs/MODEL_REPORT.md](docs/MODEL_REPORT.md) | **Phase 1 ASR 模型选型与验证报告（实测数据、风险与已确认的方案 A）** |
| [phase1/README.md](phase1/README.md) | Phase 1 复现步骤、模型获取、Android 兼容性测试说明 |
| [phase3/README.md](phase3/README.md) | Phase 3 特征对齐、流式引擎设计、模型打包与真实模型验证 |
| [phase6/README.md](phase6/README.md) | Phase 6 模块集成、异常恢复、离线端到端验证与复现命令 |
| [phase7/README.md](phase7/README.md) | Phase 7 Release 1.0.0、精度评测、长会话/CPU/内存实测与未完成验收项 |
| [phase8/README.md](phase8/README.md) | Phase 8 最终验收补测：30 中文/20 英文 FLEURS、90 片段评测、主机麦克风与线程探测 |
| [phase9/README.md](phase9/README.md) | Phase 9 自然中英混说（SEAME 20 段）与真实环境噪声（40 段）评估结果与复现 |
| [phase10/README.md](phase10/README.md) | Phase 10 可选原始录音保存（WAV）、详情播放、删除/孤儿清理与验证结果 |
| [phase11/README.md](phase11/README.md) | Phase 11 首字输出延迟诊断（早期首窗）：实现、结果、限制与复现 |
| [phase12/README.md](phase12/README.md) | Phase 12 跨窗重复 token 修复：定位、去重规则、复测与产物 |
| [phase13/README.md](phase13/README.md) | Phase 13 UI 视觉重构（「纸上留声」）：设计方向、Refactoring UI 审计表、改动与验证 |
| [phase14/README.md](phase14/README.md) | Phase 14 Looseleaf 手绘纸本 UI：推翻过程、设计系统、改动与验证 |
| [docs/MODEL_INTEGRATION.md](docs/MODEL_INTEGRATION.md) | 模型集成说明（Phase 3 已按方案 A 实现：预处理/张量/解码/滑窗/错误/性能） |
| [docs/DATABASE_SCHEMA.md](docs/DATABASE_SCHEMA.md) | **Phase 4/5 数据库设计：notes 表、DAO/Repository 契约、自动保存/编辑/删除/历史/搜索、Phase 5 调度接线与验证记录** |
| [docs/TEST_PLAN.md](docs/TEST_PLAN.md) | 各阶段测试计划（含 Phase 5 执行记录） |
| [docs/TEST_REPORT.md](docs/TEST_REPORT.md) | Phase 0–11 测试结果、环境记录与已知问题 |
| [docs/DEVELOPMENT_LOG.md](docs/DEVELOPMENT_LOG.md) | 阶段决策、问题与解决过程 |
| [docs/CHANGELOG.md](docs/CHANGELOG.md) | 版本变更记录 |

## 阶段路线

| 阶段 | 内容 | 状态 |
|---|---|---|
| Phase 0 | 项目初始化：工程、构建、设计系统、首页、导航、Git（含 UI 质感升级） | ✅ 已完成 |
| Phase 1 | ASR 模型验证：格式 / 张量 / 许可证 / 中文 / 英文 / 混说 / 流式 / 性能 | ✅ 已完成，方案 A 已确认 |
| Phase 2 | 音频采集：权限、`AudioRecord`、PCM、分块、缓冲、音量、生命周期 | ✅ 模块完成；Phase 5 已接入权限/录音页；真机麦克风语音/打断场景待 Phase 6 |
| Phase 3 | TFLite / LiteRT 推理与流式识别：加载、预处理、partial/final、异常恢复、性能统计 | ✅ 引擎完成，真实模型端到端验证通过 |
| Phase 4 | 数据库与便签系统：Room、自动保存、编辑、删除、历史、搜索 | ✅ 业务模块完成；真实 Room 测试通过 |
| Phase 5 | 完整 UI 与交互动效 | ✅ 全部页面与 ViewModel 接线完成；真实录音/保存/恢复已验证 |
| Phase 6 | 模块集成与端到端验收 | ✅ 真实录音/识别/保存链路与离线集成测试完成 |
| Phase 7 | 性能优化、APK 与最终报告 | ⚠️ Release 1.0.0、模拟器精度/长会话/离线回归完成；物理真机真实麦克风/耗电验收待补测 |
| Phase 8 | 最终验收补测（非原计划新增阶段） | ⚠️ 30 中文/20 英文 FLEURS + 90 片段补测完成；主机麦克风仅验证输入链路；真机直接语音、自然混说、真实噪声/耗电仍未关闭 |
| Phase 9 | 自然中英混说与真实噪声评估（非原计划新增阶段） | ⚠️ SEAME 20 段句内混说（整体 CER 33.59%，不可用）与真实 crowd noise 40 段评估完成；真机/真人/耗电/许可证仍未关闭 |
| Phase 10 | 可选原始录音保存与验收收尾（非原计划新增阶段） | ✅ 设置开关/WAV 写入/详情播放/删除与孤儿清理完成；JVM 92/92、联合仪器 31/31；真机/真人/耗电/许可证仍未关闭 |
| Phase 11 | 首字输出延迟诊断（非原计划新增阶段） | ⚠️ 早期首窗默认关闭；实时首字 1.27–1.43s→0.81–0.97s，最终转写一致；P95 ≤ 500ms 仍未达成 |
| Phase 12 | 跨窗重复 token 修复（非原计划新增阶段） | ✅ 边界重复 token 去重；zh base CER 6.41%、en base WER 10.68%；JVM 96/96、联合 31/31；Release 已重建 |
| Phase 13 | UI 视觉重构（非原计划新增阶段） | ✅ 「纸上留声」纸纹/暖光/AA 色板/铜线/横线纸/索引卡；JVM 96/96、联合 31/31、设备测试 3/3；Release 已重建 |
| Phase 14 | Looseleaf 手绘纸本 UI（非原计划新增阶段） | ✅ 桌面绿/纸张/便利贴/胶带/手绘墨线/荧光笔/LXGW WenKai；JVM 96/96、联合 31/31；Release 已重建 |

**Phase 1 选型已确认（方案 A）；Phase 2–7 已完成真实测试与 Release 1.0.0。Phase 8 扩展语料至 30 中文/20 英文 FLEURS 并完成 90 片段评测；Phase 9 补测自然句内中英混说与真实环境噪声。结论：**自然句内中英混说在 SenseVoice-Small 上不可用（20 段 SEAME 整体 CER 33.59%、英文 WER 61.63%，17/20 部分输出中英文但错误严重）**；真实 crowd noise 下 10dB zh CER 11.45%/en WER 13.84%，5dB 13.79%/18.61%，可用但准确率下降。项目仍未满足最终验收的全部条件：缺少物理 ARM64 真机、真人直接对麦克风的中文/英文演示、真实耗电/低内存设备验证，且 SenseVoice 许可证仍需发布前复核、自然混说需在最终报告中明确为模型限制。详见 `phase9/README.md`、README 顶部与 `docs/TEST_REPORT.md` §19，不应宣称项目已完全通过最终验收。**

## 工程约束

- 语音识别必须在设备本地由 TensorFlow Lite / LiteRT `Interpreter` 执行；禁止云端 ASR API、禁止系统 `SpeechRecognizer` 冒充、禁止模拟识别结果。
- 音频采集使用 `AudioRecord`；持久化使用 Room + SQLite；不阻塞主线程。
- 核心流程必须离线可用；录音数据不上传；不申请 `INTERNET` 权限。
- 每阶段：分析 → 计划 → 开发 → 测试 → 修复 → 更新文档 → 汇报。
- 若候选模型不满足 TFLite 兼容性、中文能力或流式要求：先输出模型风险报告，不擅自更换技术路线。

## 设计语言

温润、克制、高级的 Apple 风格：暖米白背景、深灰文字、低饱和暖棕强调色、大量留白、统一 8dp 节奏、24dp 页面边距、20dp 卡片圆角与 28dp 胶囊圆角。完整规范见 [docs/UI_DESIGN.md](docs/UI_DESIGN.md)。
