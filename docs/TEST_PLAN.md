# Memento · 测试计划

> 每个阶段都必须执行测试并在 `docs/TEST_REPORT.md` 记录真实结果。本计划随阶段推进补充用例。

## 1. 测试层级

| 层级 | 工具 | 覆盖内容 |
|---|---|---|
| 静态检查 | Gradle / Kotlin 编译、Android Lint | 工程可编译、资源与 Manifest 合法、明显静态问题 |
| 单元测试 | JUnit 4（`app/src/test`） | 纯 Kotlin 逻辑：路由、后续的解码器、文本拼接、Repository 等 |
| 仪器 / UI 测试 | AndroidX Test + Compose UI Test（`app/src/androidTest`） | 真实 Activity 启动、导航、后续的权限与录音/数据库流程 |
| 构建与产物检查 | `assembleDebug`、`apkanalyzer` / `aapt2` | APK 生成、包信息、权限列表（确认无 INTERNET） |
| 手工 / 模拟器验收 | API 36 模拟器（Pixel 7） | 安装、启动、截图、页面导航、断网行为 |

模拟器：`memento_api36`（Pixel 7 设备模板，实际配置 720×1280、320dpi、4 核、2GB RAM；Android 16 / API 36 / x86_64 / google_apis），工作区自包含的 `ANDROID_AVD_HOME`，WHPX 加速。

## 2. Phase 0 测试用例

| 编号 | 用例 | 方法 | 预期 |
|---|---|---|---|
| P0-B1 | 工程构建 | `:app:assembleDebug` | BUILD SUCCESSFUL，生成 `app/build/outputs/apk/debug/app-debug.apk` |
| P0-U1 | 便签详情路由包含 ID | `MementoDestinationTest.noteDetailRouteEmbedsTheNoteId` | `createRoute(42L) == "note/42"` |
| P0-U2 | 路由参数声明正确 | `MementoDestinationTest.noteDetailRouteDeclaresItsArgument` | `note/{noteId}` |
| P0-U3 | 所有路由唯一 | `MementoDestinationTest.allRoutesAreUnique` | 无重复路由 |
| P0-U4 | 主路由集合完整 | `MementoDestinationTest.primaryRoutesContainEveryEntryPage` | home/recording/history/search/settings |
| P0-I1 | 首页为起始页且入口齐全 | `MementoNavigationTest.homeIsTheStartDestination` | 首页可见，麦克风/搜索/历史/设置入口可见 |
| P0-I2 | 麦克风 → 录音占位 → 返回 | `microphoneButtonOpensRecordingAndBackReturnsHome` | 进入“实时录音”，返回首页 |
| P0-I3 | 搜索 → 搜索占位 → 返回 | `searchButtonOpensSearchAndBackReturnsHome` | 进入“搜索”，返回首页 |
| P0-I4 | 历史 → 历史占位 → 返回 | `historyButtonOpensHistoryAndBackReturnsHome` | 进入“历史记录”，返回首页 |
| P0-I5 | 设置 → 设置占位 → 返回 | `settingsButtonOpensSettingsAndBackReturnsHome` | 进入“设置”，返回首页 |
| P0-I6 | 四个主入口可连续往返 | `everyPrimaryDestinationCanBeOpenedSequentially` | 每次返回后首页仍可交互 |
| P0-M1 | 安装到模拟器 | `adb install -r app-debug.apk` | Success |
| P0-M2 | 启动应用 | `am start` + `dumpsys activity` | 前台 Activity 为 `com.memento.app/.MainActivity`，进程存活 |
| P0-M3 | 首页视觉检查 | 截图核对 | 米白背景、深灰文字、暖棕麦克风按钮、留白与间距符合规范，无裁切/溢出 |
| P0-M4 | 真机式点击导航 | `input tap` / uiautomator / Compose 测试 | 首页四个入口均能进入对应占位页并返回 |
| P0-M5 | 权限与离线边界 | 检查打包后的 APK 权限 | 无任何权限（无 INTERNET、无 RECORD_AUDIO） |
| P0-M6 | Lint 检查 | `:app:lintDebug` | 无 error（warning 需逐条确认） |

### 2.1 UI 质感升级测试项（2026-12-15）

| 编号 | 用例 | 方法 | 预期 |
|---|---|---|---|
| P0-UI1 | 字体资产完整 | 列出 `res/font/` 与 `assets/licenses/` | 4 个 TTF + 2 份 OFL 文本；Noto 三档字重可加载 |
| P0-UI2 | 字体字符覆盖 | Python fontTools 检查 cmap | Noto 三档覆盖 `strings.xml` 全部字符（缺失 0）；Instrument 仅用于拉丁品牌词 |
| P0-UI3 | 字体打包进 APK | 检查 APK zip 条目 | `res/font/*.ttf` 与 `assets/licenses/*.txt` 存在 |
| P0-UI4 | 字体与排版渲染 | 模拟器截图核对 | 品牌词、中文衬线标题、日期、空状态、占位页标题均正常渲染，无豆腐块 / 错位 |
| P0-UI5 | 动效下功能回归 | 安装新 APK 后运行 `adb shell am instrument` | 6 个导航仪器测试全部通过，入场 / 无限装饰动画不阻塞测试 |
| P0-UI6 | 按压 / 触感微交互 | 模拟器点击麦克风、搜索、历史、设置、返回 | 页面跳转正常、无崩溃；按压态缩放与色调切换生效 |
| P0-UI7 | 布局无溢出 | 720×1280 下截图检查 | 首页与占位页内容完整显示，无裁切、重叠或台阶错位 |
| P0-UI8 | 构建 / 单元 / Lint 回归 | `assembleDebug`、`testDebugUnitTest`、`lintDebug` | 构建成功；4/4 单元测试通过；Lint 0 error |

## 3. 后续阶段测试重点（提前约定）

### Phase 1 · ASR 模型验证

- 模型文件格式与元数据、输入/输出张量形状与类型、采样率/特征/归一化要求。
- 桌面端真实推理；中文普通话、英文、中英混合音频；流式状态支持与 partial/final 能力。
- 模型许可证、文件大小、内存占用、单帧/实时率（RTF）性能；TFLite / LiteRT Interpreter 兼容性。
- 若不合格：输出 `MODEL_REPORT.md` 风险报告，提交技术路线决策，不擅自替换。

**Phase 1 执行记录（2026-12-15）**：已完成，见 [docs/MODEL_REPORT.md](MODEL_REPORT.md) 与 `phase1/README.md`。
- 候选调研：TensorFlowASR（无官方中文权重）、Qwen3-ASR-0.6B（794/960 MB，未实测）、Nemotron-3.5-ASR-Streaming-0.6B（约 1.26 GB 真流式，未实测）、Whisper-Tiny/Base（已实测）、Whisper-Small DocWolle（4 段 smoke）、SenseVoice-Small Q8（已实测，推荐）。
- 桌面实测：Whisper-Tiny/Base、SenseVoice-Small 的真实 TFLite/LiteRT 推理；5 段 FLEURS 普通话 + 3 段 FLEURS 英文 + JFK + CosyVoice + 1 段构造混合；CER/WER、时延、RTF、RSS。
- 流式实测：非原生模型按 1 s tick 分窗模拟（SenseVoice 3.7 s 窗 RTF 0.206；Whisper-Tiny 0.927、Base 1.808）。
- Android：LiteRT 2.1.6（仅 androidTest）兼容性测试 3/3 通过，SenseVoice `sv_63` 与 Whisper-Tiny 输出 token 与桌面完全一致。
- 已知差距（方案 A 已于 2026-12-15 确认，持续跟踪）：SenseVoice 非原生流式、单窗中英混合弱、上游许可证自定义、内存开销和 ARM64 真机性能未验证；结论见 MODEL_REPORT §1、§7。

### Phase 2 · 音频采集

- 真实 `AudioRecord` 16kHz 单声道 PCM16 采集（按 Phase 1 模型要求最终确定参数）。
- 权限授予 / 拒绝 / 永久拒绝；麦克风被占用与异常；开始/停止/释放；UI 线程不阻塞；PCM 分块正确性与音量检测。

**Phase 2 执行记录（2026-12-15）**：`speech/audio` 模块已完成，详见 [docs/TEST_REPORT.md](TEST_REPORT.md) §12。
- JVM 单元测试 28/28 通过（新增 24 个音频用例：AudioConfig、AudioRecorder、PcmAudio、PcmRingBuffer），覆盖 PCM 归一化、RMS/峰值/dBFS、环形缓冲、分块顺序、权限拒绝、SecurityException、初始化失败、读取失败、重复启动与停止/释放/重启。
- 真实 AudioRecord：Android 16 API 36 x86_64 模拟器（宿主音频开启）`AudioRecorderAndroidTest` 通过，采集 5 个分块 / 1,600 samples，输入近静音，验证开始、读取、停止与释放；物理麦克风语音内容、麦克风占用/来电打断/音频焦点、权限引导 UI 仍待 Phase 3/5/6 真机与录音页验收。
- 静态检查：Lint 0 errors / 5 warnings（沿用既有警告）；Debug 构建设备 APK 与测试 APK 成功。

### Phase 3 · 推理与流式识别

- 真实 Interpreter 加载与推理；连续语音多段处理；partial 实时更新；final 稳定性；不重复拼接。
- 异常恢复、连续多段录音、性能统计（加载耗时、每帧推理耗时、RTF、峰值内存）。

**Phase 3 执行记录（2026-12-16）**：详见 [docs/TEST_REPORT.md](TEST_REPORT.md) §13 与 [docs/MODEL_INTEGRATION.md](MODEL_INTEGRATION.md)。
- 特征：Kotlin fbank/LFR/CMVN 对 Phase 1 Python 参考的最大绝对误差分别为 1.94e-4 / 2.79e-5（真实 3.48 s 片段，346 fbank / 58 LFR 帧）。
- JVM：新增 23 个、总计 **51/51** 通过，覆盖解码、滑窗合并（不重复拼接）、引擎调度、partial/final、两段会话、异常保留 confirmed 与恢复、模型不可用、关闭/释放。
- 设备端：`SenseVoiceEngineAndroidTest` 用真实 SenseVoice TFLite 模型（APK assets）在 Android 16 x86_64 模拟器上 `OK (1 test)`；两段真实中文片段最终转写归一化 CER 0%，并记录每窗口特征/推理耗时与 RTF。
- 未完成：`AudioRecorder`→引擎接线、录音页 UI、ARM64 真机性能/峰值内存/长时间会话；完整仪器套件导航用例的模拟器稳定性问题仍存。

### Phase 4 · 数据库与便签

- Room 建表/迁移；自动保存；编辑自动保存；删除；按日期分组；标题+正文搜索；空状态；并发写入。
- 重启 App 后数据仍在；不丢字；删除后可预期。

### Phase 5–7 · UI / 集成 / 性能与验收

- 全链路：真实麦克风 → 本地识别 → 实时文字 → 自动保存 → 历史/详情/编辑/删除/搜索。
- 中英文识别质量、断网（飞行模式）完整流程、连续多段录音、低端性能、内存与耗电。
- 最终 APK 安装启动与人工验收演示。

**Phase 4 执行记录（2026-12-17）**：详见 [docs/TEST_REPORT.md](TEST_REPORT.md) §14 与 [docs/DATABASE_SCHEMA.md](DATABASE_SCHEMA.md)。
- JVM：新增 31 个领域用例，总计 **82/82** 通过，覆盖标题提取、自动保存同一行/空白草稿/失败重试/新会话、编辑使用例、删除用例、历史分组（含时区边界）、搜索 trim/大小写/字面 `%`/`_`、最近记录 limit。
- Android 真实 Room/SQLite：`NoteDatabaseAndroidTest` **9/9 通过（0.903 s）**，覆盖 CRUD、Flow 反应、排序/limit、搜索、编辑、自动保存落库、历史分组、受管音频清理、24 并发 insert、文件数据库关闭/重开持久化。
- 构建/Lint：`BUILD SUCCESSFUL`；Lint 0 errors / 8 warnings（既有依赖版本提示 + ObsoleteSdkInt）；debug APK 298,034,212 bytes（含模型），测试 APK 1,503,785 bytes。
- 未完成：UI/ViewModel 接线、周期保存调度、编辑防抖、Room 迁移（v1 尚无迁移）、FTS、可选原始音频保存；完整仪器套件导航用例的模拟器稳定性问题仍在。

**Phase 5 执行记录（2026-12-17）**：详见 [docs/TEST_REPORT.md](TEST_REPORT.md) §15。
- JVM：**86/86**（新增 AudioRecorder `onChunk` 1、标题标点 1、DeleteAllNotes 2）。
- Android：`NoteDatabaseAndroidTest` **9/9（1.238 s）**、`MementoUiFlowTest` **3/3（20.930 s）**、`MementoNavigationTest` **6/6（22.787 s）**（导航测试前撤销 RECORD_AUDIO）。
- 手动真实链路：授权 → 本地识别 → 实时文本/真实音量波形 → 停止保存 → 详情；录音中 DB 周期草稿与 force-stop 后恢复通过；最终版界面在 360×640dp 模拟器截图复核。
- 构建/Lint：最终 `assembleDebug + assembleDebugAndroidTest + testDebugUnitTest + lintDebug` 成功；Lint 0 errors / 8 warnings；Debug APK 298,568,269 bytes（含模型，SHA-256 `68aa1e92…`）；测试 APK 1,527,544 bytes。
- 未完成：可选原始音频、物理 ARM64 长时性能/内存、SenseVoice 许可复核、完整联合仪器套件；模拟器无音频输入时真实模型可能输出单字/标点。

**Phase 6 执行记录（2026-12-17）**：详见 [docs/TEST_REPORT.md](TEST_REPORT.md) §16 与 [phase6/README.md](../phase6/README.md)。
- 新增可注入引擎/录音器接缝与中断自动收尾；不改变生产默认实现。
- 新增 `RecordingPipelineAndroidTest` 7 个用例与 `MementoRecordingUiAndroidTest` 1 个用例；英文 FLEURS 夹具仅测试用（CC-BY-4.0）。
- 飞行模式下（`airplane_mode_on=1`）：管线 **7/7（19.762 s）**、录音 UI **1/1（9.83 s）**；随后关闭飞行模式（`0`）。
- 最终回归：Room 9/9（0.387 s）、UI flow 3/3（13.545 s）、导航 6/6（14.379 s，撤销麦克风权限）；JVM 86/86；Lint 0 errors / 8 warnings。
- 指标：中文 CER 0.0（CosyVoice，3480 ms）；英文 WER 5.26%（FLEURS en_01，10560 ms）；读取失败恢复 CER 0.0；引擎失败恢复已确认文字；真实 AudioRecord 保存 3008 ms 便签。最终 Debug APK 298,646,669 bytes（SHA-256 `4d691506…`），测试 APK 1,918,361 bytes。
- 未完成：真实麦克风语音/物理 ARM64、长时/耗电、混合/噪声测试集、完整联合仪器套件；原始音频保存与 SenseVoice 许可证复核。

**Phase 7 执行记录（2026-12-17）**：详见 [docs/TEST_REPORT.md](TEST_REPORT.md) §17 与 [phase7/README.md](../phase7/README.md)。
- 新增长会话性能测试 `PerformanceLongSessionAndroidTest`（5 分钟真实音频，真实模型）与精度测试 `Phase7AccuracyAndroidTest`（6 中文 + 4 英文真实录音 + 10 语速派生 + 10 白噪声派生 + 1 构造中英连续段）。
- 性能（1/1，120.226 s）：准备 368ms、init 3,816ms、300s 音频 wall 115,645ms、进程 CPU 124,475ms、RTF 0.3611、缓冲峰值 74,880 samples；PSS 1,350,917→1,119,673KB。
- 精度（1/1，131.502 s）：zh base CER 7.21%、en base WER 5.21%、zh speed CER 3.57%、en speed WER 7.04%、zh noise CER 8.13%、en noise WER 12.72%、构造混合 CER 8.25%/WER 13.64%。
- Release 1.0.0（versionCode 2，R8 minify/shrink，debug keystore 本地签名）：`app-release.apk` 285,580,186 bytes，SHA-256 `a8d1e7f1…`；真实 UI 录音 14s 保存通过、5 分 24 秒连续录音保存通过（PSS ~1.25GB，末尾 CPU 采样 47%，电池 100%→100% 不具代表性）。
- 最终回归：JVM 86/86；Lint 0 errors/8 warnings；Room 9/9（0.621 s）；UI flow 3/3（15.98 s）；离线管线 7/7（21.479 s）；离线录音 UI 1/1（11.33 s）；导航 6/6（16.604 s）。
- 未完成验收项：物理 ARM64 真机、真实麦克风中文/英文/中英混合、真实环境噪声、自然句内混说、固定 30/20/20/10/10 语料、真实耗电、低内存设备；P95 ≤500ms 首字延迟未达（首次输出约 1s）；SenseVoice 许可证未复核；Release APK 为本地 debug-key 签名。

**Phase 8 验收补测执行记录（2026-12-17）**：详见 [docs/TEST_REPORT.md](TEST_REPORT.md) §18 与 [phase8/README.md](../phase8/README.md)。
- 通过 `phase8/fetch_fleurs_corpus.py` 获取 30 中文 + 20 英文 FLEURS test 真实录音（2–11s，CC-BY-4.0，PCM16 0.9 峰值归一化）；仅测试资产。
- `Phase8CorpusAndroidTest`：**1/1，263.192 s**，90 片段；zh base CER 7.60%、en base WER 11.96%、zh speed CER 12.99%、en speed WER 8.12%、zh noise CER 10.01%、en noise WER 18.23%、constructed mixed20 CER 8.25%/WER 14.62%；首次输出均 1000ms。
- `EngineThreadTuningAndroidTest`：1/2/4 线程 PSS 1.32–1.35GB、Native ~1.02GB；线程数减少无有意义内存收益。
- 主机麦克风回采试验：真实 AudioRecord 路径可收到主机播放音频，但转录严重失真（3 组结果见 TEST_REPORT §18），仅证明输入链路可用，不能替代真机真人语音验收。
- 最终验收缺口不变：物理 ARM64 真机、真人直接麦克风中文/英文/中英混说、自然句内混说、真实环境噪声、真实耗电/发热/耳机/蓝牙/音频焦点、低内存设备与许可证复核；Release 1.0.0 仍为 debug-key 本地签名。

**Phase 9 补测执行记录（2026-12-17）**：详见 [docs/TEST_REPORT.md](TEST_REPORT.md) §19 与 [phase9/README.md](../phase9/README.md)。
- 自然句内中英混说：`Phase9CodeSwitchAndroidTest` **1/1，62.445 s**，SEAME dev 20 段真实录音；整体 CER 33.59%、中文 CER 41.76%、英文 WER 61.63%、17/20 同时输出中英文、lang zh 15/en 2/yue 3、mean RTF 0.4859 → 自然混说不可用。
- 真实环境噪声：`Phase9RealNoiseAndroidTest` **1/1，95.694 s**，40 段（10 zh + 10 en × 10dB/5dB，6 段真实 crowd noise）；zh10dB CER 11.45%、en10dB WER 13.84%、zh5dB CER 13.79%、en5dB WER 18.61%、mean RTF 0.2797。
- 资产仅测试：assets/phase9（4.4MB）；test APK 23,246,405 bytes；Debug 298,362,836 bytes；Release 1.0.0 未重建（285,580,186 bytes，SHA-256 `a8d1e7f1…`）。JVM 86/86、Lint 0 errors/8 warnings。
- 未关闭：物理 ARM64 真机、真人直接麦克风、真实耗电/发热/耳机/蓝牙/音频焦点、低内存设备、首次输出约 1s、Release debug-key 签名、SenseVoice 许可证复核；自然句内混说已确认为模型能力限制。

**Phase 10 补测执行记录（2026-12-19）**：详见 [docs/TEST_REPORT.md](TEST_REPORT.md) §20 与 [phase10/README.md](../phase10/README.md)。
- 可选原始录音保存：设置开关默认关闭；开启后 `filesDir/audio/recording_<ts>.wav`（16kHz mono PCM16）随录音同步写入、周期回写头、`audioPath` 入库、详情页 `MediaPlayer` 播放、删除便签/删除全部/孤儿清理。
- 验证：JVM 92/92（新增 `PcmWavWriterTest` 3、`CleanupOrphanAudioUseCaseTest` 3）；`MementoUiFlowTest` 4/4；`RecordingPipelineAndroidTest` 12/12（含 5 个音频保存/恢复/重试用例）；`NoteDatabaseAndroidTest` 9/9；`MementoNavigationTest` 6/6；联合回归 31/31；`MementoRecordingUiAndroidTest` 单独 1/1；`SenseVoiceEngineAndroidTest` 1/1；`AudioRecorderAndroidTest` 1/1；Lint 0 errors/8 warnings。
- 手动：Debug 真实录音 19.4s 生成 620,588 bytes 合法 WAV（`file`: WAV audio, LE, 16-bit, mono, 16000 Hz, PCM），详情可播放，删除后 DB 与 WAV 均清理；Release 开启开关后录音 13s 可显示并播放原始录音，无崩溃。
- 产物：Release 285,584,338 bytes（SHA-256 `41af8f5f…`）、Debug 298,900,765 bytes、test 23,246,405 bytes。
- 未关闭：物理 ARM64 真机/真人直接麦克风、真实耗电/低内存、首次输出约 1s、自然混说不可用、debug-key 签名、许可证复核；`MementoRecordingUiAndroidTest` 与其他 Compose 测试同进程时出现 idling 超时（单独通过）。

**Phase 11 补测执行记录（2026-12-19）**：详见 [docs/TEST_REPORT.md](TEST_REPORT.md) §21 与 [phase11/README.md](../phase11/README.md)。
- 早期首窗诊断：新增 `AsrEngineConfig.earlyFirstWindowMs`（默认 0，不改变生产行为）；JVM 新增 2 个测试，总数 **94/94**。
- `Phase11FirstOutputLatencyAndroidTest`：加速喂入 **OK，93.639 s**（6 段，500/800/900 ms 最终转写与基线完全一致）；实时节奏 **OK，110.712 s**（默认首字 1269–1427 ms，500 ms 早期首窗 814–970 ms）。
- 联合回归 **31/31**（70.74 s）；Lint 0 errors / 8 warnings。Release 未重建。
- 结论：早期首窗可将首字从 ~1.3 s 降至 ~0.9 s，但 P95 ≤ 500 ms 仍未达成；默认关闭，未擅自更换技术路线。

**Phase 12 补测执行记录（2026-12-19）**：详见 [docs/TEST_REPORT.md](TEST_REPORT.md) §22 与 [phase12/README.md](../phase12/README.md)。
- 跨窗重复修复：`SenseVoiceTranscriptAssembler.commitRange` 增加 0.2s 边界重复 token 判定；JVM 新增 2 个测试，总数 **96/96**。
- `Phase12DuplicateDiagnosticAndroidTest`：修复前 zh_02 “金金属”、zh_05 “利利用”；修复后重复消失（25.182 s）。
- `Phase8CorpusAndroidTest`（90 片段）：zh base CER 6.41%（前 7.60%）、en base WER 10.68%（前 11.96%）；`Phase9CodeSwitch` 整体 CER 33.43%（前 33.59%）；`Phase9RealNoise` zh10dB 10.22%（前 11.45%）。
- 联合回归 31/31；Lint 0 errors / 8 warnings。

**Phase 14 补测执行记录（2026-12-21）**：详见 [docs/TEST_REPORT.md](TEST_REPORT.md) §24 与 [phase14/README.md](../phase14/README.md)。
- 用户指定 Looseleaf 手绘组件库并允许推倒重来；先尝试的深色玻璃版（未提交）已 stash 为 `glass-attempt-phase14`，恢复 Phase 13 基线后整体重写为手绘纸本。
- 验证：JVM **96/96**；Lint **0 errors / 8 warnings**；联合回归 **31/31**（77.007 s）；截图 `docs/screenshots/ui-sketch-*.png`。
- 产物：Release **285,464,161 bytes**，SHA-256 `f947e2a6…`（debug key）。
- 未关闭：物理 ARM64 真机/真人直接麦克风、真实耗电/低内存、P95 ≤ 500ms 首字、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核；未做深色模式。
