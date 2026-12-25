# 本地模型集成

人声检测使用 Silero VAD，语音转写使用 SenseVoice-Small Q8 与 LiteRT。Silero 与关键词编码模型 BGE 共用 ONNX Runtime。三个模型随 APK 打包，全程离线运行。

## 1. 模型来源、版本、哈希、许可证与放置位置

| 项 | 值 |
|---|---|
| 模型 | SenseVoice-Small Q8 LiteRT（`Luigi/sensevoice-litert` 转换；上游 `FunAudioLLM/SenseVoiceSmall`） |
| 文件 | `sensevoice_small_q8.tflite` 257,388,128 B；`tokens.txt` 315,894 B；`cmvn.json` 23,220 B |
| SHA-256 | 模型 `555d53c6948d4c3ef22e45760690bc479d1402e2c4e23e4db54cc69160726a60`；tokens `f449eb28dc567533d7fa59be34e2abca8784f771850c78a47fb731a31429a1dc`；cmvn `44e455d337799ff516dfb05137dc55ba020c0c3300c4e098856cf03b46c74f47`（完整表见 `benchmarks/models/README.md`） |
| 来源与获取 | `python scripts/fetch_models.py` 下载到 `.tools/models/sensevoice-small/`（git-ignored） |
| APK 放置 | 构建时 Gradle `syncAsrAssets` 复制到 `app/build/generated/asrAssets/asr/`，再进入 APK `assets/asr/`；**不在 `app/src/main/assets` 入库** |
| 运行时文件 | 首次使用复制到 `context.filesDir/asr/sensevoice_small_q8.tflite`（257 MB，一次复制，带版本标记）；tokens/cmvn 每次从 assets 读取 |
| 许可证 | 转换仓库标注 Apache-2.0；**上游是 FunASR MODEL_LICENSE v1.1（自定义）**，要求署名/保留模型名并有使用条款；发布前仍需项目负责人/法务复核（MODEL_REPORT §7、§9） |

缺少 SenseVoice 必需文件时仍可构建，语音引擎会在准备阶段返回 `MODEL_UNAVAILABLE`。

## 2. 打包方式与运行时依赖

- `app/build.gradle.kts`：`implementation(com.google.ai.edge.litert:litert:2.1.6)`；`syncAsrAssets` Sync 任务依赖 `.tools/models/sensevoice-small`，`preBuild` 依赖该任务。
- LiteRT AAR 包含 `arm64-v8a`、`armeabi-v7a`、`x86_64` 的 `libLiteRt.so`；本机模拟器为 x86_64。ARM64 设备做过[固定音频回放](../benchmarks/results/boundary/README.md)，真实麦克风长会话仍待验证。
- 选择 2.1.6 的原因：2.4.x 的 Kotlin 元数据（2.4）高于项目 Kotlin 2.2.21 编译器可读范围；2.1.6 满足 SenseVoice “LiteRT >= 2.1.6” 且可编译。
- 模型文件在 APK 内以未压缩（stored）形式存在（zip `file_size == compress_size`），但安装/加载路径使用文件复制 + `Interpreter(File, Options)`；不使用 `openFd`。
- 后台/线程：`SenseVoiceStreamingEngine` 的 suspend 方法经 `Mutex` 串行化，并在注入的 `CoroutineDispatcher`（默认 `Dispatchers.Default`）上执行特征与推理；Android 文件复制在 `prepare()` 的 IO dispatcher 上执行。

## 3. 输入预处理链路

实现：`speech/preprocessing/KaldiFbank.kt` + `SenseVoiceFrontend.kt`，与 `benchmarks/sensevoice_tflite.py` 一致：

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

## 6. 人声检测与流式拼接

[Silero VAD v6.2](https://github.com/snakers4/silero-vad/tree/v6.2) 采用 MIT 许可。运行 `python scripts/fetch_models.py` 下载并校验 16 kHz 模型，构建时打包为 `assets/asr/silero_vad_16k_op15.onnx`。许可见 `assets/licenses/Silero-VAD-MIT.txt`。

- `SpeechGate` 只检查新增采样。每帧 512 点（32 ms），保留 64 点上下文和模型状态。连续两帧概率 ≥ 0.70 时开始识别，进入语音后以 0.35 为维持阈值。会话间清空状态。检测器不可用时退回去直流分量后的 RMS 检查（阈值 0.002），此时抑制底噪的能力较弱。
- `SenseVoiceStreamingEngine` 默认每秒检查一次，取最近至多 3.7 秒的音频直接计算特征。末字距上一窗口末尾不足 320 ms 时允许补一次识别。持续静音会跳过特征提取和转写，保留 400 ms 起音缓冲。录音文件独立写入，静音部分照常保留。
- 录音页启用首段预览。首次解码前，每个 1 秒窗口走到 640 ms 时检查一次人声，累计检测到至少 6 帧人声才尝试提前转写。预览与常规识别共用检测状态，每个采样只送入检测器一次。预览仅更新临时文字，不进入拼接器。用户在预览后立即暂停或停止，仍会按原有规则处理末窗。
- `SenseVoiceTranscriptAssembler` 按绝对时间拼接。进入滑窗后，逐步确认前一窗口中距末尾至少 700 ms 的词元。遇到静音则一次性确认前一窗剩余内容，恢复说话时继续追加。停止时只处理尚未检查的音频，静音尾段不会触发空窗重识别。
- 录音页通过 `AsrEngineConfig.alignPreview` 启用接缝校正。确认步骤完成后，`PreviewBoundary` 核对相邻窗口的词元与时间，证据不足时沿用原预览。`RecordingViewModel` 只把 `previewSuffix` 交给界面，草稿仍读取 `confirmedText`，最终转写仍由 `finishSession()` 生成。关闭该配置并重新构建即可[回退](../benchmarks/results/boundary/README.md)。
- `AsrPerformanceStats` 分别记录实际转写窗口数、跳过的静音窗口数和检测耗时。实时率按检测、特征和推理总耗时除以完整音频时长计算。

## 7. 加载、异常处理、释放与多段会话

- `SenseVoiceAndroidRuntime.prepare(context, …)`（IO dispatcher）：检查/复制模型、读取 tokens/cmvn、构造 frontend/decoder/模型工厂。`createEngine()` 进一步构造引擎（尚未 `initialize()`）。
- `initialize()`：在引擎 dispatcher 上创建 `TfliteSenseVoiceModelRunner`（打开 Interpreter 并 `allocateTensors`）；模型缺失/无法打开映射 `MODEL_UNAVAILABLE`，其他失败 `INITIALIZATION_FAILED`；可重试；关闭后返回 `RELEASED`。
- `startSession()`：未初始化 `NOT_INITIALIZED`；已有会话 `SESSION_ACTIVE`；成功进入 `Listening` 并重置结果/统计。
- `acceptAudio()`：无会话时设置 `Error` 并返回当前结果；模型/特征异常时保留 `confirmedText`、清空 `partialText`、设置 `Error(INFERENCE_FAILED/FEATURE_EXTRACTION_FAILED)` 并停止本会话处理；`finishSession()` 返回只含已确认文本的 final；之后可以 `startSession()` 重新开始。
- `finishSession()`：正常完成时重置音频缓冲、assembler 与 `Listening` 状态，保留最终结果与性能统计；`startSession()` 才清空统计/结果。
- `close()`：幂等；关闭 Interpreter 和人声检测器、清空缓冲/合并器、进入 `Released`；之后 `initialize/startSession` 返回 `RELEASED`，`acceptAudio/finishSession` 返回当前结果（final）。
- 测试覆盖：JVM 使用假 runner 验证初始化幂等、未初始化/无会话拒绝、窗口 tick、两段会话重置、推理失败保留 confirmed 并恢复、`MODEL_UNAVAILABLE`、关闭后拒绝；`SenseVoiceEngineAndroidTest` 在模拟器上使用真实模型连续运行两段。

## 8. 运行和性能

语音引擎在后台处理音频块，使用滑窗更新转写。模拟器的实测延迟、内存和准确率见[模型报告](MODEL_REPORT.md)。

## 9. 模型不可用/错误处理

- APK 未打包模型时，`prepare()` 返回 `ModelUnavailableException`；引擎/调用方应展示“识别模型不可用”的真实错误状态，绝不返回伪造文字。
- 推理/特征异常：保留 `confirmedText`、清空 `partialText`、发布 `AsrEngineState.Error`；`finishSession()` 仍能返回已确认部分，调用方可从新的 `startSession()` 重试。
- 不申请 `INTERNET`；识别、特征、解码、模型加载全部本地完成。

## 10. 长便签关键词

运行 `python scripts/fetch_title_model.py` 获取量化 BGE-small-zh-v1.5、词表和 ONNX Runtime Android 1.22.0。[脚本](../scripts/fetch_title_model.py)和 APK 的 `assets/title/` 沿用旧名。当前模型用于给候选关键词评分，长便签由用户自行决定是否添加标题。

1. [KeywordIndexer](../app/src/main/java/com/memento/data/title/KeywordIndexer.kt) 在应用可见且不处于录音页时串行读取待处理便签，优先处理当前详情。等待 650 ms 后再次核对正文和版本。
2. [KeywordExtractor](../app/src/main/java/com/memento/domain/usecase/KeywordExtractor.kt) 按全文提取候选。[BgeEncoder](../app/src/main/java/com/memento/data/title/BgeEncoder.kt) 编码段落和候选词，提取器结合相关度、主题覆盖和语义去重选择标签。
3. 模型不可用时先用规则提取，后续可重试。后台结果只更新关键词和索引状态，不改写标题、正文、录音关联和编辑时间。

详见[候选规则与验收样本](KEYWORD_INDEX.md)和[写入冲突保护](DATABASE_SCHEMA.md)。
