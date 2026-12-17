# Memento · ASR 模型集成说明

> 状态：**Phase 3 完成引擎；Phase 5 完成录音页与 `AudioRecorder` → 引擎 → 自动保存接线；Phase 6 完成离线端到端集成验证**。方案 A——SenseVoice-Small Q8 LiteRT（分桶 CTC + 滑窗）——已接入正式 `:app` 模块：LiteRT Android 2.1.6 是 `implementation` 运行时，模型通过构建期生成的 `assets/asr/` 打包，Kotlin 端实现完整的 fbank/LFR/CMVN → 推理 → CTC 解码 → 稳定前缀合并链路。录音页通过无丢弃 `onChunk` 回调队列驱动引擎、显示 confirmed/partial 与真实音量，并在停止时自动保存。Phase 6 在飞行模式下使用真实模型与生产 ViewModel/自动保存/Room 回归中文（CER 0.0）与英文（WER 5.26%）真实录音，并验证 AudioRecord/引擎中途失败自动保存已确认文字。物理 ARM64 设备上的性能/内存/长时会话、真实麦克风语音质量与许可证复核仍待 Phase 7/发布前完成。

## 1. 模型来源、版本、哈希、许可证与放置位置

| 项 | 值 |
|---|---|
| 模型 | SenseVoice-Small Q8 LiteRT（`Luigi/sensevoice-litert` 转换；上游 `FunAudioLLM/SenseVoiceSmall`） |
| 文件 | `sensevoice_small_q8.tflite` 257,388,128 B；`tokens.txt` 315,894 B；`cmvn.json` 23,220 B |
| SHA-256 | 模型 `555d53c6948d4c3ef22e45760690bc479d1402e2c4e23e4db54cc69160726a60`；tokens `f449eb28dc567533d7fa59be34e2abca8784f771850c78a47fb731a31429a1dc`；cmvn `44e455d337799ff516dfb05137dc55ba020c0c3300c4e098856cf03b46c74f47`（完整表见 `phase1/models/README.md`） |
| 来源与获取 | `python phase1/fetch_models.py` 下载到 `.tools/models/sensevoice-small/`（git-ignored） |
| APK 放置 | 构建时 Gradle `syncAsrAssets` 复制到 `app/build/generated/asrAssets/asr/`，再进入 APK `assets/asr/`；**不在 `app/src/main/assets` 入库** |
| 运行时文件 | 首次使用复制到 `context.filesDir/asr/sensevoice_small_q8.tflite`（257 MB，一次复制，带版本标记）；tokens/cmvn 每次从 assets 读取 |
| 许可证 | 转换仓库标注 Apache-2.0；**上游是 FunASR MODEL_LICENSE v1.1（自定义）**，要求署名/保留模型名并有使用条款；发布前仍需项目负责人/法务复核（MODEL_REPORT §7、§9） |

带模型的 debug APK 约 **298 MB**；未下载模型时构建仍可完成，但 APK 无 `assets/asr/`，引擎在准备阶段返回 `MODEL_UNAVAILABLE`（不会伪造识别）。

## 2. 打包方式与运行时依赖

- `app/build.gradle.kts`：`implementation(com.google.ai.edge.litert:litert:2.1.6)`；`syncAsrAssets` Sync 任务依赖 `.tools/models/sensevoice-small`，`preBuild` 依赖该任务。
- LiteRT AAR 包含 `arm64-v8a`、`armeabi-v7a`、`x86_64` 的 `libLiteRt.so`；本机模拟器为 x86_64，ARM 真机未测。
- 选择 2.1.6 的原因：2.4.x 的 Kotlin 元数据（2.4）高于项目 Kotlin 2.2.21 编译器可读范围；2.1.6 满足 SenseVoice “LiteRT >= 2.1.6” 且可编译。
- 模型文件在 APK 内以未压缩（stored）形式存在（zip `file_size == compress_size`），但安装/加载路径使用文件复制 + `Interpreter(File, Options)`；不使用 `openFd`。
- 后台/线程：`SenseVoiceStreamingEngine` 的 suspend 方法经 `Mutex` 串行化，并在注入的 `CoroutineDispatcher`（默认 `Dispatchers.Default`）上执行特征与推理；Android 文件复制在 `prepare()` 的 IO dispatcher 上执行。

## 3. 输入预处理链路

实现：`speech/preprocessing/KaldiFbank.kt` + `SenseVoiceFrontend.kt`，与 `phase1/sensevoice_tflite.py` 一致：

1. 输入：16 kHz、单声道、归一化 Float32（`AudioRecorder` 输出），内部乘 32768 还原 PCM16 量级。
2. 帧：25 ms / 10 ms，`snip_edges=true`，帧数 = `1 + (samples - 400) / 160`（不足 400 samples 为 0 帧）；400 点 Hamming 窗（`0.54 - 0.46 cos(2πi/(N-1))`）。
3. 每帧：去 DC 均值 → 预加重 0.97（原地从尾到头，首样本 `x0 -= 0.97*x0`）→ 乘窗 → 512 点 FFT（未归一化）→ power spectrum（`|X|²`）→ 80 mel 滤波器（20–8000 Hz）。
4. **实际 mel 配置**：`kaldi_native_fbank 1.24.0` 的 `is_librosa=false`，即使 Slaney 相关字段默认为 true 也不会生效；实际使用经典 Kaldi mel 尺度 `1127·ln(1+f/700)`、无 Slaney 面积归一化、FFT bin 0..255。此点通过 JVM 对 Python 参考的特征测试确认。
5. log fbank：`ln(max(mel_energy, FLT_EPSILON))`，`FLT_EPSILON = 1.1920929e-7`。
6. LFR(7,6)：首帧复制 3 次作为左 padding；每 6 帧取 7 帧（560 维）；最后一个窗口不足时重复最后一个真实 fbank 帧。
7. CMVN：`(lfr + shift) * scale`（560 维，来自官方 `cmvn.json`）。
8. Padding：LFR 帧数不足模型桶大小时，输入 `args_0` 由 `TfliteSenseVoiceModelRunner` 零填充到 `sv_63/125/250/500` 桶，`args_1` 传真实帧数；模型输出前 4 行 prompt + `真实帧数` 行。

特征对齐（2026-12-16，`cosyvoice_zh.wav`，55,680 samples → 346 fbank / 58 LFR 帧）：

| 比较 | 最大绝对误差 | 测试阈值 |
|---|---:|---:|
| fbank（346×80）vs Phase 1 Python `kaldi_native_fbank` | **1.94e-4** | 5e-4 |
| LFR+CMVN（58×560）vs Phase 1 Python | **2.79e-5** | 1e-3 |

## 4. 张量契约与推理

实现：`speech/inference/TfliteSenseVoiceModelRunner.kt`；多签名：

| 签名 | 输入 `args_0` / `args_1` / `args_2` / `args_3` | 输出 `output_0` |
|---|---|---|
| `sv_63` | `f32[1,63,560]` / `i32[1]` 真实帧数 / `i32[1]` 语言 / `i32[1]` 文本正则 | `f32[1,67,25055]` |
| `sv_125` | `f32[1,125,560]` / 同上 | `f32[1,129,25055]` |
| `sv_250` | `f32[1,250,560]` / 同上 | `f32[1,254,25055]` |
| `sv_500` | `f32[1,500,560]` / 同上 | `f32[1,504,25055]` |

- 语言 id：auto 0、zh 3、en 4、yue 7、ja 11、ko 12；文本正则 withitn 14 / woitn 15。`AsrEngineConfig` 默认使用 `auto` + `withitn`。
- 选择最小可容纳帧数的桶；当前 3.7 s 流式窗口最多 62 LFR 帧，实际使用 `sv_63`。
- 调用 `Interpreter.allocateTensors()`；每次 `runSignature(mapOf("args_0".."args_3"), mapOf("output_0"), "sv_<bucket>")`，并把输入 padding 行零填充。输入/输出数组按桶缓存复用（不是线程安全的，引擎已用 `Mutex` 串行化）。
- 输出 `[1,LFR+4,25055]` 在 runner 内逐行 argmax（严格大于，保持首最大值），只返回 `IntArray(LFR+4)`，避免引擎持有 25k 维 logits。

## 5. 解码与词表

`speech/decoder/SenseVoiceDecoder.kt`：

- `tokens.txt` 逐行解析为 `id → SentencePiece piece`（`▁` 表示词边界）。
- 前 4 行为 prompt：从中识别 `<|zh|>`、`<|en|>`、`<|yue|>`、`<|ja|>`、`<|ko|>`、`<|zh/en|>`、`<|en/zh|>` 作为 `detectedLanguage`（仅信息，不改变识别文本）。
- 语音行从第 5 行开始：CTC 贪心——相邻重复合并，丢弃 blank 0；过滤 `<s>`、`</s>`、`<unk>` 与 `<|...|>` 特殊 token。
- 每个 token 的时间：`speechFrameIndex × 60 ms`；超出 prompt 后一帧一行。
- 文本渲染：`▁`→空格，移除特殊标签与 `<unk>/<s></s>`，压缩空白，移除 CJK 字符之间以及 CJK 字符/标点与空格之间的空格（中文与英文相邻时不保留空格，与 Phase 1 Python `merge_cjk_spaces` 一致；英文单词间保留空格）。
- `RecognitionResult(confirmedText, partialText, isFinal, detectedLanguage)`；`text` 在 confirmed 与 partial 均为 ASCII 字母数字边界时补一个空格，其余直接拼接。

## 6. 流式状态机与防重复拼接

`SenseVoiceStreamingEngine` + `SenseVoiceTranscriptAssembler`：

- 配置（`AsrEngineConfig`）：16 kHz；`windowDurationMs=3700`；`strideDurationMs=1000`；`rightContextGuardMs=700`；要求 `window > stride + guard` 以保证无缺口；输入会话音频先完整累计在内存中（当前实现）。
- 状态：`Uninitialized → Initializing → Ready → Listening → Ready`；异常 → `Error(code,message)`；`close()` → `Released`（终态）。
- 实时调用：`startSession()` 重置音频缓冲、结果、性能；`acceptAudio(samples)` 追加 20 ms 级分块，当累计长度跨过 1 s tick 时取尾部 `min(3.7 s, 已有音频)` 窗口执行推理；返回/更新 `results` StateFlow；`finishSession()` 处理剩余尾部并返回 final。
- token 时间：解码器相对时间 + 窗口绝对起点（秒）。`rightContextGuard` 下：
  - 仅当新窗口结束 > 3.7 s（进入滑动阶段）时，从**前一个窗口**提交 `start ≤ 前窗 end − 0.7 s` 的 token；
  - 提交截止时间单调递增，已提交 token 不再重写；下一个 tick 从上个窗口提交下一个 1 s 区间，因此不会重复拼接；
  - `partialText` = 最新窗口时间戳 > 当前提交截止的 token 渲染；短音频（<3.7 s）在 finish 前不提交，只在 finish 时一次性提交最终窗口，避免短片段被多个短窗口过早固化；
  - `finishSession`：若最后一个常规窗口正好结束于音频末尾，直接提交该窗口剩余 token；否则执行一个结束于音频末尾的最终窗口，并用前一个窗口补齐 `[提交截止, 最终窗口起点)` 的间隙，然后提交最终窗口剩余 token；异常时只把最后一次 `confirmedText` 作为 final 返回并清除 partial。
- 没有原生模型状态，没有 VAD；静音 tick 仍会推理；音频按会话保留在内存中（16 kHz float32 ≈ 64 KB/s，长录音的内存优化留待后续）。

## 7. 加载、异常处理、释放与多段会话

- `SenseVoiceAndroidRuntime.prepare(context, …)`（IO dispatcher）：检查/复制模型、读取 tokens/cmvn、构造 frontend/decoder/模型工厂。`createEngine()` 进一步构造引擎（尚未 `initialize()`）。
- `initialize()`：在引擎 dispatcher 上创建 `TfliteSenseVoiceModelRunner`（打开 Interpreter 并 `allocateTensors`）；模型缺失/无法打开映射 `MODEL_UNAVAILABLE`，其他失败 `INITIALIZATION_FAILED`；可重试；关闭后返回 `RELEASED`。
- `startSession()`：未初始化 `NOT_INITIALIZED`；已有会话 `SESSION_ACTIVE`；成功进入 `Listening` 并重置结果/统计。
- `acceptAudio()`：无会话时设置 `Error` 并返回当前结果；模型/特征异常时保留 `confirmedText`、清空 `partialText`、设置 `Error(INFERENCE_FAILED/FEATURE_EXTRACTION_FAILED)` 并停止本会话处理；`finishSession()` 返回只含已确认文本的 final；之后可以 `startSession()` 重新开始。
- `finishSession()`：正常完成时重置音频缓冲、assembler 与 `Listening` 状态，保留最终结果与性能统计；`startSession()` 才清空统计/结果。
- `close()`：幂等；关闭 Interpreter、清空缓冲/合并器、进入 `Released`；之后 `initialize/startSession` 返回 `RELEASED`，`acceptAudio/finishSession` 返回当前结果（final）。
- 测试覆盖：JVM 使用假 runner 验证初始化幂等、未初始化/无会话拒绝、窗口 tick、两段会话重置、推理失败保留 confirmed 并恢复、`MODEL_UNAVAILABLE`、关闭后拒绝；`SenseVoiceEngineAndroidTest` 在模拟器上使用真实模型连续运行两段。

## 8. 实测性能（模拟器，非手机）

设备：AVD `memento_api36`，Android 16 / API 36 / x86_64，2 GB，4 核；LiteRT 2.1.6，4 线程；debug APK 含模型；`SenseVoiceEngineAndroidTest` 实测 `OK (1 test)，11.349 s`（含模型从 assets 复制到内部存储、Interpreter 加载与两段识别）。

| 片段 | 时长 | 窗口数 | 特征耗时 | 推理耗时 | RTF | 最终文本归一化 CER vs Phase 1 |
|---|---:|---:|---:|---:|---:|---:|
| cosyvoice_zh | 3.48 s | 4 | 142 ms | 1,392 ms | 0.4408 | 0%（“希望你以后能够做的比我还好哟。”） |
| fleurs_zh_01 | 10.38 s | 11 | 348 ms | 3,548 ms | 0.3753 | 0% |

- `windowCount` 包含末尾 final 窗口；统计不含模型复制/加载和音频 I/O；模拟器 x86_64 数据不代表 ARM64 手机。
- Phase 1 主机 RSS 增量约 +1.2 GB（Python 进程观测）；Phase 3 尚未测 Android 峰值内存/长时间会话/功耗。模型加载无单独计时（E2E 总耗时 11.349 s；Phase 1 Phase1TfliteCompatTest 初次加载约 4.58 s）。
- 完整导航 + 音频 + 引擎测试的联合仪器运行仍受模拟器 `ActivityScenario`/ANR 稳定性问题影响；Phase 3 引擎测试单独运行通过。

## 9. 模型不可用/错误处理

- APK 未打包模型时，`prepare()` 返回 `ModelUnavailableException`；引擎/调用方应展示“识别模型不可用”的真实错误状态，绝不返回伪造文字。
- 推理/特征异常：保留 `confirmedText`、清空 `partialText`、发布 `AsrEngineState.Error`；`finishSession()` 仍能返回已确认部分，调用方可从新的 `startSession()` 重试。
- 不申请 `INTERNET`；识别、特征、解码、模型加载全部本地完成。

## 10. 剩余工作与限制

- Phase 5 已完成：`AudioRecorder.onChunk` → 无界队列 → `RecordingViewModel` 顺序喂给引擎；录音页展示 `confirmedText/partialText`、真实音量、错误与权限/设置引导；1.5 s 周期自动保存与停止最终保存已接入 Room（模拟器 force-stop 草稿恢复已验证）。
- Phase 6 已完成：飞行模式下真实 SenseVoice 经生产 ViewModel/AudioRecorder/自动保存/Room 处理真实中文/英文 WAV（CER 0.0 / WER 5.26%）；AudioRecord 读取失败与引擎中途失败自动保存已确认文字；model-unavailable 不创建便签；真实 AudioRecord + UI 录制到详情链路通过。测试接缝仅替换 `AudioInput`，不伪造识别。
- Phase 7 剩余：带真实麦克风语音的端到端质量验收（中文/英文/中英混合）、物理 ARM64 长时间会话/峰值内存/功耗、蓝牙/有线耳机与来电/音频焦点场景、固定大规模测试集、音频保存可选功能、Release APK。
- 发布前：SenseVoice 上游许可证复核；ARM64 真机性能、峰值内存、功耗与长时间会话；VAD/滚动缓冲/窗口并行等优化；更全面的真实语料与自然中英语码转换评测。
- 模型本身仍非原生流式，且单窗只选择一种语言；当前实现遵循 Phase 1 确认的滑窗路线和已记录风险。
