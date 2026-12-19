# Memento · ASR 模型选型与验证报告（Phase 1）

- **阶段**：Phase 1 · ASR 模型验证
- **日期**：2026-12-15
- **结论状态**：**真实推理与 Android 互操作验证已完成；项目负责人已于 2026-12-15 确认采用方案 A：SenseVoice-Small Q8 LiteRT（分桶 CTC + 滑窗）。Phase 2 音频模块与 Phase 3 ASR 引擎均已实现；Phase 3 真实模型端到端测试通过（模拟器，两条真实中文片段归一化 CER 0%）。Phase 6 完成离线端到端集成；Phase 7 测得 300s 音频 RTF 0.3611、PSS 约 1.2–1.35GB、首次输出约 1s；Phase 8 扩展到 30 段真实中文（CER 7.60%）/20 段真实英文（WER 11.96%）；Phase 9 用 20 段 SEAME 自然句内中英混说真实录音测得整体 CER 33.59%、英文 WER 61.63%（确认单窗单语言模型无法可靠处理自然混说），并用 6 段真实 crowd noise 混合 40 段测得 10dB 中文 CER 11.45%/英文 WER 13.84%、5dB 13.79%/18.61%；Phase 10 启用可选原始录音保存（WAV）；Phase 11 验证可选早期首窗可把实时首字延迟从约 1.27–1.43 s 降至约 0.81–0.97 s 且不改变最终转写（默认关闭，P95 ≤ 500 ms 仍未达成）；Phase 12 修复流式跨窗重复 token（0.2s 边界去重），90 片段复测 zh base CER 6.41%、en base WER 10.68%，自然句内混说整体 CER 33.43%/英文 WER 61.63% 仍不可用。物理真机/真人直接麦克风演示/真实耗电与许可证验收仍未完成。风险按 §7、§12–16 持续跟踪。**
- **原则**：没有凭模型名称、仓库说明或宣传直接下结论；下列所有“实测”数字都来自本仓库 `phase1/` 脚本或 Android 仪器测试的真实运行。

## 1. 结论摘要

1. **真实 TFLite / LiteRT 推理已跑通**：
   - Whisper-Tiny INT8（41.1 MB）与 Whisper-Base INT8（77.0 MB）：真实 `encode` / `decode` 推理 + BPE 解码，在真实中文、英文、混合音频上完成评测；Whisper-Tiny 另在 Android 16 模拟器上完成 LiteRT Interpreter 互操作测试（输出 token 与桌面完全一致）。
   - **SenseVoice-Small Q8**（257.4 MB，动态 INT8，CTC 分桶）：真实 kaldi fbank → LFR → CMVN → `sv_63/125/250/500` 推理 → CTC 解码；桌面与 Android 模拟器均完成，Android 输出 19 个 CTC token 与桌面完全一致。
2. **质量 / 速度 / 体积对比**（本机 CPU，4 线程 XNNPACK；中文 6 段、英文 4 段真实人声，宏平均）：

   | 模型 | 大小 | 中文 CER | 英文 WER | 单片段推理（本机） | 分窗流式 RTF（本机） | 结论 |
   |---|---:|---:|---:|---:|---:|---|
   | Whisper-Tiny INT8 | 41.1 MB | 29.29% | 10.62% | 1.10–5.44 s | 0.927（5 s 窗 / 1 s 步进） | 体积小、英文可用；**中文太差**，不建议作为中文优先主模型 |
   | Whisper-Base INT8 | 77.0 MB | 31.49% | 6.73% | 2.41–8.92 s | 1.808（同上，追不上实时） | 英文更好；中文仍太差，流式开销大 |
   | **SenseVoice-Small Q8** | **257.4 MB** | **3.13%** | **5.77%** | **0.19–1.21 s** | **0.206（3.7 s 窗 / 1 s 步进）** | **推荐首选**；速度快、中英文质量明显更好；非原生流式，需滑窗 + 合并 |
   | Whisper-Small（DocWolle，仅 4 段 smoke） | 248.7 MB | 14.29% / 17.39%（两段） | 0% / 5.26%（两段） | 2.45–3.36 s | 未测 | 输出繁体、需 OpenCC；不如 SenseVoice；仅作对照 |
   | Qwen3-ASR-0.6B LiteRT（仅调研） | 793.9 MB `.tflite` / 959.6 MB `.litertlm` | 未实测（上游宣称强中文） | 未实测 | 未测 | 5 s 滑窗（LiteRT-LM Omni） | Apache-2.0，但体积/内存过重；计划中已提示不能当轻量首选 |
   | Nemotron-3.5-ASR-Streaming-0.6B LiteRT（仅调研） | 约 1.22–1.30 GB（CPU/NPU/GPU 组合） | 未实测（官方卡未列中文准确率） | 未实测 | 未测 | **原生流式 320 ms chunk**；发布方实测 RTF 0.13–0.28、峰值内存约 2.6 GB | 唯一原生流式候选；体积与内存对便签应用过重，需要原生 runner/NDK |
   | TensorFlowASR（仅调研） | 需自行训练/导出 | 无官方中文预训练权重 | 官方仅英文/越南语示例 | 未测 | 框架支持流式 TFLite | **不构成可直接验证的候选模型** |

3. **中英混合的实测差距**：所有模型在**单个 30 s / 单语言窗口**内都不能可靠转写“中文句 + 英文句”的混合输入。Whisper-Tiny/Base 自动模式会把中文部分翻译/幻觉成英文（例如 Base 输出 “I hope you can do better than me.”），强制语言模式只能转写其中一种；SenseVoice 在 auto/zh 下只输出中文部分，在 en 下只输出英文部分。分窗模拟中，SenseVoice 的逐窗自动语言检测能在连续语音中由 zh 切到 en，但这只能处理**分段/顺序**的中英切换，**句内自然语码转换**仍是未解决风险。
4. **流式能力**：没有一个轻量候选是原生流式。Whisper 固定 30 s 窗口；SenseVoice 是 3.8/7.5/15/30 s 分桶 CTC；LiteRT 官方 ASR 示例也明确说明其支持的模型均非流式，而是用重叠窗口。SenseVoice 在 1 s 步进、3.7 s 尾部窗口下本机流式 RTF 约 **0.206**，首个非空部分结果出现在模拟时间约 **1.19 s**（窗口 1 s + 推理 189 ms）；Whisper-Tiny 为 0.927（勉强跟上），Whisper-Base 为 1.808（追不上）。这些是**主机 CPU** 数据；手机端性能与真实流式合并已在 Phase 3 以模拟器 + 真实模型进一步验证（见 §11），ARM64 真机性能/内存仍待验证。
5. **Android 兼容性已实测**：在 Android 16 / API 36 x86_64 模拟器（AVD `memento_api36`）上，通过 **LiteRT Android 2.1.6**（`com.google.ai.edge.litert:litert`，仅 `androidTest` 依赖）：
   - SenseVoice-Small Q8：`sv_63` 加载 **4,579 ms**、推理 **564 ms**、19 token 与桌面一致；
   - Whisper-Tiny INT8：加载 **302 ms**、`encode` **485 ms**、贪心 `decode` **2,374 ms**、24 token 与桌面一致；
   - 3 个兼容性测试全部通过（`OK (3 tests)`，8.5 s）。这些测试使用桌面预计算特征/梅尔并以同一套 token 对照，验证的是**模型 + Interpreter + 张量签名兼容性**；完整 Android 前端、流式状态与性能仍属 Phase 3。
6. **项目负责人决策（2026-12-15）**：选择 **方案 A（推荐）**——采用 **SenseVoice-Small Q8 LiteRT**，接受“分桶 CTC + 滑窗更新 + 逐窗语言检测”的流式实现、257 MB 模型与较高内存开销，并在 Phase 3 设计 partial/final 合并、跨窗去重与语言切换策略。许可证复核仍需在发布前完成；风险持续记录于 §7。
   - 保留备选（不在本轮执行）：**方案 B** Nemotron-3.5-ASR-Streaming-0.6B LiteRT（原生流式，约 1.26 GB、约 2.6 GB 峰值内存，中文准确率待独立验证）；**方案 C** Qwen3-ASR-0.6B LiteRT（约 794 MB/960 MB，LiteRT-LM Omni，5 s 滑窗，Apache-2.0）。
   - 决策后仍坚持 TFLite/LiteRT 本地推理路线；不以 ONNX / 云端 / 系统语音识别替换。

## 2. 验证环境与方法

| 项 | 值 |
|---|---|
| 桌面验证 | Windows 11（10.0.26200），Python 3.12.4，`ai-edge-litert==2.4.1`（XNNPACK CPU，4 线程），`tokenizers==0.23.3`，`kaldi-native-fbank==1.24.0`，`opencc-python-reimplemented==0.1.7` |
| 模型文件 | 存于工作区 `.tools/models/`（git-ignored）；获取方式、字节数与 SHA-256 见 [`phase1/models/README.md`](../phase1/models/README.md) 与 [`phase1/fetch_models.py`](../phase1/fetch_models.py) |
| Android 验证 | AVD `memento_api36`，Android 16 / API 36 / x86_64，720×1280，4 核；LiteRT Android 2.1.6（`org.tensorflow.lite.Interpreter` 兼容 API + XNNPACK）；测试类 `Phase1TfliteCompatTest` |
| 测试音频 | 11 段：5 段 FLEURS 普通话 + 3 段 FLEURS 英文 + JFK 英文演讲 + CosyVoice 中文 prompt + 1 段构造混合（中文真实录音 + 0.35 s 静音 + 英文真实录音）。来源与许可见 [`phase1/audio/SOURCES.md`](../phase1/audio/SOURCES.md) |
| 参考文本 | FLEURS 测试集参考转写、CosyVoice 官方示例 prompt、JFK 公开演讲文本；混合片段参考为两段参考文本的拼接；**不是自然语码转换** |
| 预处理 | SenseVoice：`kaldi_native_fbank`（25/10 ms、Hamming、80 bins、dither 0、能量下限 0、snip_edges）+ 官方 `apply_lfr(7,6)` + `cmvn.json` 560 维 shift/scale；Whisper：16 kHz 单声道、30 s 零填充、80-bin Whisper log-mel（n_fft=400、hop=160、Slaney mel、log10 归一化） |
| 解码 | Whisper：`encode`/`decode` 贪心，128-token 上下文、causal mask；SenseVoice：对 4 个 prompt 行 + 有效帧行做 argmax，去连续重复、去 blank（id 0），`tokens.txt` BPE/SentencePiece 还原 |
| 指标 | 中文 CER（NFKC、小写、去标点/空格、字符编辑距离/参考字符数）；英文 WER（去标点、按空格分词、词编辑距离/参考词数）；宏平均 = 各片段等权，语料级 = 总编辑数/总参考长度。SenseVoice 使用 `withitn`（带逆文本正则，数字/标点）；Whisper 直接输出。Whisper-Small 额外用 OpenCC `t2s` 做繁转简后评分 |
| 计时 | 桌面为重复 2 次取最小总时延；`RTF_clip` = 总时延/片段时长，`RTF_30s` = 总时延/30 s 窗口；流式模拟见 §5.3。**主机 CPU 数据不代表手机性能** |

### 2.1 样本规模说明

本轮是 Phase 1 的选型级验证，不是大规模基准：中文 6 段（含 1 段 3.48 s、5 段 8.3–15.4 s）、英文 4 段（8.8–11.5 s）、混合 1 段（14.83 s）、Whisper-Small 仅 4 段 smoke。结论足够区分候选路线，但不能替代 Phase 7 的更大规模 CER/WER 评测。

## 3. 候选模型研究与验证记录

### 3.1 TensorFlowASR

- 来源：[TensorSpeech/TensorFlowASR](https://github.com/TensorSpeech/TensorFlowASR)（Apache-2.0；仓库在 2026-12 仍有更新）。官方文档 [`docs/tutorials/tflite.md`](https://github.com/TensorSpeech/TensorFlowASR/blob/main/docs/tutorials/tflite.md)、`examples/inferences/streaming_tflite.py`、`live_streaming_tflite.py` 表明框架支持导出 TFLite 以及分块流式推理（有 chunk 几何元数据、Flex delegate 说明）。
- **中文预训练模型**：官方 README 的 Pretrained Models 只链接 examples 结果（LibriSpeech、Common Voice 英文、Vivos/VietBud500 越南语）；仓库 `examples/datasets` 仅包含 librispeech、vietbud500、vivos，**未发现官方中文权重**。
- 社区中文作品（如 `ponder-lab/TensorflowASR`、`Z-yq/TensorflowASR`）提供 AISHELL-1 中文流式模型（StreamingConformerCTC / ChunkConformer 等，约 10–15M 参数，宣称 CER 约 6–11%），但：① 非官方仓库，权重经百度网盘分发；② 仅中文（无英文/混合预训练）；③ 未提供可直接使用的双语 TFLite 产物，需要自行训练/导出与验证。
- **结论**：没有可立即验证的中英双语 TFLite 预训练产物；若走此路线需要自行训练或导出（超出 Phase 1 范围且周期/风险高）。不作为首选；保留为“若必须 Apache-2.0 流式 TFLite，可立项训练/导出的长期方向”。

### 3.2 Qwen3-ASR

- 来源：[litert-community/Qwen3-ASR-0.6B](https://huggingface.co/litert-community/Qwen3-ASR-0.6B)（LiteRT 社区转换；Apache-2.0）。
- 格式与体积：`qwen3_asr_0.6b_5s_i8.tflite` **793.93 MB**；`qwen3_asr_0.6b_5s_i8.litertlm` **959.63 MB**；FP32 3.13 GB；另有 SoC 专用 NPU 文件 1.88–2.19 GB。模型卡另列 1.7B 版本（[litert-community/Qwen3-ASR-1.7B](https://huggingface.co/litert-community/Qwen3-ASR-1.7B)）。
- 运行时：`.litertlm` 需要 **LiteRT-LM Omni**（`OmniEngine`/`omni_runner`，Bazel/NDK）；独立 `.tflite` 需要 LiteRT SDK 的 encode/decode 路径；5 秒固定音频窗口，长音频使用 2.5–3.0 s 步进的重叠窗口（模型卡称最长 30 s 滑窗）。
- 架构：Whisper 风格 128-bin log-mel 前端 + 音频 encoder + 28 层 Qwen3 自回归 LM（每 5 s 窗口）+ 词表 tokenizer；模型卡建议 3–4 GB 可用内存。
- 许可证：Apache-2.0（继承自 `Qwen/Qwen3-ASR-0.6B`）。
- **本轮未下载/未实测**：计划第 20 节已明确提示约 794 MB 的社区 INT8 文件不能直接视为轻量级首选；且需要 LiteRT-LM Omni 或额外解码器，桌面与 Android 集成成本高。按第 21 节“先 TFLite、再中文、再英文、最后体积速度”的原则，它先满足格式与语言覆盖，但体积/内存明显不满足便签应用默认门槛；如选它需项目负责人批准超大体积与运行时方案。

### 3.3 其他轻量候选

#### A. Whisper-Tiny / Whisper-Base（LiteRT 社区，INT8）— 已实测

- 来源：[litert-community/whisper-tiny](https://huggingface.co/litert-community/whisper-tiny)、[litert-community/whisper-base](https://huggingface.co/litert-community/whisper-base)；模型卡许可证 Apache-2.0；上游 `openai/whisper`。
- 文件：`whisper_tiny_30s_i8.tflite` 41,116,288 B；`whisper_base_30s_i8.tflite` 77,012,960 B（INT8 动态范围量化）；另有 FP32 基线 151 MB / 290 MB。
- 接口：`encode(args_0 float32[1,80,3000] → output_0 float32[1,1500,D])`，D=384（tiny）/512（base）；`decode(args_0 encoder hidden, args_1 int32[1,128] token ids, args_2 float32[1,1,128,128] causal mask → output_0 float32[1,128,51865] logits)`。开始/结束 token：50258 / 50257；词表由 OpenAI Whisper `tokenizer.json`（51,865 项）还原。
- 流式：固定 30 s encoder-decoder；LiteRT 官方 ASR 示例 README 明确写到其支持的模型都不是流式模型，而是重叠窗口；我们按 5 s 尾部窗口 + 1 s 步进实测（见 §5.3）。
- 许可证：模型卡 Apache-2.0（需与上游 OpenAI Whisper 的许可一并保留）。
- 结论：**体积小、英文识别很好、易部署**；但中文 CER 约 30%（宏平均），无法满足“中文普通话优先”；只建议作为英文优先/极低存储的备选。

#### B. Whisper-Small（DocWolle，transcribe-translate）— 仅 smoke

- 来源：[DocWolle/whisper_tflite_models](https://huggingface.co/DocWolle/whisper_tflite_models)，`whisper-small-transcribe-translate.tflite` **248,684,440 B**；license MIT；上游 openai/whisper。
- 接口：`serving_transcribe(input_features float32[1,80,3000] → sequences int32[1,451])`，整图包含 450 步生成循环；`serving_default` / `serving_translate` 同签名。无需语言/任务输入参数，模型自动预测语言（4 个 smoke 样本中英文均正确）。
- 实测（仅 4 段 smoke，OpenCC `t2s` 评分；见 `phase1/results/whisper_small_smoke.md`）：JFK 英文 WER 0%；FLEURS en_01 WER 5.26%；CosyVoice 中文 CER 14.29%（“做得/做的”“哟/呦”）；FLEURS zh_01 CER 17.39%（“偏张” vs “篇章”，2 处共 4 字）；每段 2.45–3.36 s。输出为**繁体中文**，产品化需加 OpenCC 繁转简。
- 结论：比 Tiny/Base 中文好，但仍明显不如 SenseVoice，且更慢、更大；仅作对照，不推荐。

#### C. SenseVoice-Small Q8 LiteRT（动态 INT8、CTC 分桶）— 已实测，推荐首选

- 来源：[Luigi/sensevoice-litert](https://huggingface.co/Luigi/sensevoice-litert)（转换自 [FunAudioLLM/SenseVoiceSmall](https://huggingface.co/FunAudioLLM/SenseVoiceSmall)）。
- 文件：`sensevoice_small_q8.tflite` **257,388,128 B**；`tokens.txt` 315,894 B；`cmvn.json` 23,220 B。量化：`dynamic_wi8_afp32`（dynamic int8 权重 + fp32 激活），转换说明称 int4 版本 CER 约 21% 已放弃。
- 接口：签名 `sv_63 / sv_125 / sv_250 / sv_500`（最多约 3.8 / 7.5 / 15 / 30 s）；`args_0` f32 `[1,T,560]` LFR(7,6) + CMVN fbank；`args_1` i32 `[1]` 真实 LFR 帧数；`args_2` i32 `[1]` 语言（auto 0、zh 3、en 4、yue 7、ja 11、ko 12）；`args_3` i32 `[1]` 文本正则（withitn 14、woitn 15）；输出 CTC logits `[1,T_bucket+4,25055]`（前 4 行 prompt，blank=0，有效行 = 实际帧数 + 4，每行 60 ms）。
- 前端：`kaldi_native_fbank`（25/10 ms、Hamming、80 bins、20 Hz–8 kHz、dither 0、snip_edges、波形 ×32768、预加重 0.97、去直流）+ LFR(7,6) + `cmvn.json`（shift/scale，560 维）。官方 frontend 的 `WavFrontend` 代码与本实现一一对应。
- 许可证：**转换仓库标签 Apache-2.0，但上游模型卡为 `other / model-license`（FunASR MODEL_LICENSE v1.1）**。该协议允许使用、复制、修改、分享，要求署名并保留模型名称，含使用限制与免责声明；**不是标准 Apache-2.0/MIT，投入生产前必须确认分发合规**。
- 结论：目前唯一在本轮实测中同时具备**强中文、良好英文、可接受速度与中等体积**的 TFLite 候选；但非原生流式、单窗混合语言弱、上游许可证需确认、内存开销高（桌面 RSS 增量约 1.2 GB，需在 Android 上继续测量）。**推荐为首选，但以项目负责人确认上述风险为前提。**

#### D. Nemotron-3.5-ASR-Streaming-0.6B LiteRT — 仅调研（真流式备选）

- 官方 LiteRT 社区仓库：[litert-community/nemotron-3.5-asr-streaming-0.6b](https://huggingface.co/litert-community/nemotron-3.5-asr-streaming-0.6b)（OpenMDW License Agreement 1.1；模型源 `nvidia/nemotron-3.5-asr-streaming-0.6b`）。另有社区 q4-mix 版本 [Luigi/nemotron-asr-litert](https://huggingface.co/Luigi/nemotron-asr-litert)（663 MB，NVIDIA Open Model License，INT4 encoder 需要 LiteRT-Next `CompiledModel`，经典 Interpreter 参考 CPU kernel 无法分配）。
- 官方文件：`nemotron_asr_mel.tflite` 0.96 MB、`pre` 18.4 MB、`conformer_f16_cpu` **1,217.29 MB**、`decoder_i8` 24.27 MB（CPU 组合约 **1.26 GB**）；NPU 组合约 1.22 GB；GPU 约 1.30 GB；FP32 conformer 2.35 GB。
- 流式架构：cache-aware FastConformer + RNN-T，lookahead 3、**320 ms chunk**（每块带 attention/conv caches 输入输出）；支持 40 个语言区域，含 zh、en、ja、ko 等；需要原生 C runner（`nemotron_stream_runner.cc` + NDK/LiteRT C API）；Python 也提供示例但使用 float32 文件。
- 发布方性能（官方卡）：Galaxy S26 CPU 中位 40.2 ms/chunk、RTF 0.128、峰值内存约 2.65 GB；Pixel 11 Pro CPU 70.3 ms/chunk、RTF 0.278、峰值约 2.64 GB；NPU 25.4 ms/chunk。官方卡准确率表包含 LibriSpeech、FLEURS 德/法/俄/日，**未列中文准确率**（因此中文能力在本报告中没有独立实测证据）。
- 结论：若“原生流式”是硬性要求，它是唯一现有、真正流式且 TFLite/LiteRT 原生的中文候选，但约 1.26 GB 文件、2.6 GB 内存、需要 native runner，与“轻量便签应用”的默认产品定位冲突；本轮未下载/实测，需项目负责人批准后才投入验证。

#### E. 其他仅记录、未选的候选

- **X-ASR zh-en Zipformer2（Luigi/xasr-litert）**：295 MB q8 OCTAV，离线 zipformer2 transducer（中英 + 标点），但为社区转换、仓库许可标签 Apache-2.0、上游许可需核查，需要自定义 transducer 解码器；未实测。
- **sherpa-onnx（ONNX）**：支持流式中文（如 Streaming Zipformer WenetSpeech），但运行时是 ONNX Runtime，**不符合“必须 TFLite / LiteRT Interpreter”的技术约束**，不得用它替代本路线。
- **Moonshine-Tiny（LiteRT）**：英文模型（litert-community/moonshine-tiny，约 5 s 窗口），不满足中文优先，未测。

## 4. 统一接口映射（Phase 3 实现输入，尚未写产品代码）

开发方案第 22 节要求的统一接口可在 Phase 3 映射如下（仅设计输入，不是已实现代码）：

```kotlin
interface AsrEngine {
    suspend fun initialize()
    suspend fun startSession()
    suspend fun acceptAudio(samples: FloatArray): RecognitionResult
    suspend fun finishSession(): RecognitionResult
    fun close()
}
```

- 若采用 SenseVoice：`acceptAudio` 将 PCM 16 kHz 追加到环形缓冲；按固定步进（例如 1 s）取出最多 3.7 s 的尾部窗口；通过 kaldi fbank/LFR/CMVN 特征 → `sv_63`（或按窗口长度选桶）→ CTC 解码；每个窗口产生一个“临时/已确认”文本候选，由 Phase 3 的合并器做跨窗去重与稳定前缀确认；语言由逐窗 `auto` 或用户指定（自动/中文优先/英文优先）映射到 `args_2`。**模型本身没有跨窗状态**，状态由客户端窗口管理与文本合并器维护。
- 若采用 Whisper：固定 30 s 窗口与 128-token 上下文，每次 `acceptAudio` 维护 30 s 滑窗（需要 2 s 级步进，1 s 步进在 Base 上不可持续）；解码状态是每窗重新贪心解码，无跨窗 cache。
- 以上两种均需在 Phase 3 实测：partial/final 合并、VAD/静音检测、首字延迟、连续长时间运行、内存峰值、录音与推理并行时的掉帧与正确性。

## 5. 实测结果

### 5.1 Whisper-Tiny / Base（`phase1/results/benchmark.md`，桌面）

**自动语言模式**：

| 模型 | 中文 CER 宏平均 | 中文语料级 | 英文 WER 宏平均 | 英文语料级 | 每条片段总时延（best of 2） | RTF_clip 范围 |
|---|---:|---:|---:|---:|---:|---:|
| Whisper-Tiny INT8（41.1 MB） | 29.29% | 34.93% | 10.62% | 11.58% | 1.10–5.44 s | 0.12–0.35 |
| Whisper-Base INT8（77.0 MB） | 31.49% | 29.19% | 6.73% | 7.37% | 2.41–8.92 s | 0.29–0.69 |

- 语言自动检测在 10 段单语片段上 10/10 正确（zh 6/6，en 4/4）；但混合片段自动模式选了 zh，输出丢失或错译（下表）。
- 中文逐片段 CER：Tiny `21.74 / 42.86 / 32.43 / 45.78 / 25.81 / 7.14%`；Base `39.13 / 42.86 / 27.03 / 20.48 / 45.16 / 14.29%`（顺序：FLEURS zh 01–05、CosyVoice）。
- 英文逐片段 WER：Tiny `5.26 / 19.05 / 18.18 / 0%`；Base `5.26 / 9.52 / 12.12 / 0%`（FLEURS en 01–03、JFK）。
- 模型加载与进程 RSS 增量（Python 进程）：Tiny 加载 120 ms、RSS +147.5 MB；Base 加载 167 ms、RSS +235.9 MB。
- 备注：Base 在中文上并不比 Tiny 好（本次小样本中甚至略差）；两者中文均存在漏字/错字/数字与英文词识别错误。

### 5.2 SenseVoice-Small Q8（`phase1/results/sensevoice_benchmark.md`，桌面）

**自动语言模式，`withitn`**：

| 模型 | 中文 CER 宏平均 | 中文语料级 | 英文 WER 宏平均 | 英文语料级 | 每条片段总时延（best of 2） | RTF_clip 范围 |
|---|---:|---:|---:|---:|---:|---:|
| SenseVoice-Small Q8（257.4 MB） | **3.13%** | **4.31%**（9/209） | **5.77%** | **5.26%**（5/95） | **0.19–1.21 s** | **0.036–0.078** |

- 语言自动检测 10/10 正确。
- 中文逐片段 CER：FLEURS zh 01–05 = `0 / 0 / 0 / 8.43 / 3.23%`，CosyVoice = `7.14%`（“哟” vs 参考“呦”）。错误示例：zh_04 “回应网络材料” → “回忆网络材料”、“oravec 2002” → “work2002”；zh_05 “科学家们” → “科学作家们”。
- 英文逐片段 WER：FLEURS en 01–03 = `10.53 / 9.52 / 3.03%`，JFK = `0%`。错误示例：en_01 “styles” → “Sts”；en_02 “word sie” → “world safe”；en_03 “splendours” → “splenerous”。ITN 将数字正确输出为 “25 to 30 years”“15 米”“2011 年 8 月”等。
- 资源：模型加载+分配 604 ms；进程 RSS 从 112.3 MB 升至 **1,326.2 MB（+1,213.9 MB）**；这是 Python/XNNPACK 进程级观测值，包含解释器与张量分配开销，并非 Android 最终内存；但提示 **Phase 3 必须做 Android 内存分析与可能的按桶/按需加载优化**。
- 分桶命中：zh_01/02/03/05、en_01–03、JFK、mixed 使用 `sv_250`；zh_04 使用 `sv_500`（15.42 s）；CosyVoice 使用 `sv_63`。

### 5.3 分窗模拟流式（`phase1/results/streaming_sim.md`，桌面）

方法：1 s 步进（tick），每个 tick 对尾部窗口转写（SenseVoice 最多 3.7 s → `sv_63`；Whisper 5.0 s → 零填充到 30 s）；`output_time = 窗口可用时刻 + 实测计算时间`，假设按序处理；若总计算时间 > 音频时长（RTF_stream > 1），真实场景会产生积压，实际延迟会继续增长。`first_partial` 记录首个非空文本（SenseVoice 可能先是标点）。

| 模型 / 片段 | 窗口 / 步进 | tick 数 | 总计算时间 | 音频时长 | RTF_stream | 首个非空部分结果 | 备注 |
|---|---|---:|---:|---:|---:|---|---|
| SenseVoice / mixed_zh_en（14.83 s） | 3.7 s / 1 s | 15 | 3,056.8 ms | 14.83 s | **0.206** | 窗口 1.0 s + 189 ms = **1.189 s**，“希望你以后。” | 每 tick 185–251 ms；约 t=6 s 起语言标签由 zh 切到 en，边缘窗口出现中英夹杂（“我还my fellow.”） |
| SenseVoice / fleurs_zh_05（12.90 s） | 3.7 s / 1 s | 13 | 2,626.1 ms | 12.90 s | 0.204 | 1.193 s（当时仅“.”；3.0 s 起首个词“科学。”，3.25 s） | 每 tick 183–248 ms；尾部出现误判 en 的噪声窗口 |
| Whisper-Tiny / mixed_zh_en | 5.0 s / 1 s | 15 | 13,753.0 ms | 14.83 s | **0.927** | 1.696 s（“希望你以后”） | 每 tick 289–1,211 ms；本机勉强跟上，部分 tick 为空；手机几乎必然追不上 |
| Whisper-Base / mixed_zh_en | 5.0 s / 1 s | 15 | 26,812.3 ms | 14.83 s | **1.808** | 2.225 s | 每 tick 1,138–2,595 ms；明显追不上 1 s 步进 |

> 这些结果只验证“非流式模型分窗后是否具备实时可行性与大致延迟”；部分结果会反复改写（如窗口重叠导致的重复/边界错误），需要 Phase 3 的稳定前缀合并与跨窗去重，本轮没有实现文本合并器。SenseVoice 的 3.7 s 窗口边界样本会出现短暂语言误判，需要语言平滑/用户指定语言或 VAD 辅助。

### 5.4 中英混合（单窗口 30 s）

| 模型 / 模式 | 输出（节选/说明） | 判断 |
|---|---|---|
| Whisper-Tiny auto | “If you want to do it, please give me a good opinion.” | 中文丢失并被英文幻觉替代；失败 |
| Whisper-Tiny 强制 zh | 中文部分含错字（“好用”等） | 仅中文；英文丢失 |
| Whisper-Tiny 强制 en | “If you want to know how to do this, please subscribe and like.” | 英文幻觉，中文丢失；失败 |
| Whisper-Base auto | “I hope you can do better than me.” | 把中文翻译成英文，英文部分丢失 |
| Whisper-Base 强制 zh | 中文部分（“好用”等错字） | 仅中文 |
| Whisper-Base 强制 en | JFK 英文句正确 | 仅英文，中文丢失 |
| SenseVoice auto/zh | “希望你以后能够做的比我还好.”（仅中文部分，13 汉字） | 仅中文；去掉 0.35 s 静音与英文后段，完整参考 mixed CER 86.6% |
| SenseVoice en | JFK 英文句正确（83 字母） | 仅英文，中文丢失；完整参考 mixed CER 14.43% |

**结论**：单窗口单语模型不能同时转写中英两种语言；顺序混合可通过**分窗 + 逐窗语言识别**（SenseVoice 的模拟中已观察到 zh→en 切换）缓解，但句内自然语码转换、以及边界处的语言判定，是产品必须显式定义预期并验证的缺口。

### 5.5 Android 互操作验证（`Phase1TfliteCompatTest`）

- 环境：AVD `memento_api36`（Android 16 / API 36 / x86_64，720×1280），LiteRT Android **2.1.6**（`com.google.ai.edge.litert:litert`；Phase 1 时仅 androidTest，Phase 3 起为正式 `implementation` 依赖），4 线程 XNNPACK；`Interpreter.runSignature` / `Interpreter`。
- 输入：由 `phase1/make_android_vectors.py` 用桌面 LiteRT Python 2.4.1 生成的特征（SenseVoice `cosyvoice_zh` 的 58 帧 LFR 特征填充到 `sv_63`）与 Whisper-Tiny 的 JFK 80×3000 log-mel；期望 token 同样来自桌面 Python 2.4.1。
- 结果（`adb -s emulator-5556 shell am instrument ...`）：
  - SenseVoice-Small Q8：`signature=sv_63`，模型加载 **4,578.6 ms**，单次推理 **564 ms**，得到 19 个 token，与桌面期望完全一致（前 8 个：`24884, 25001, 24993, 25016, 12111, 13305, 10153, 10076`）。
  - Whisper-Tiny INT8：加载 **302.0 ms**，`encode` **485 ms**，贪心 `decode` **2,374 ms**，24 个生成 token 与桌面完全一致。
  - 结果：`OK (3 tests)`，总耗时 8.534 s（含文件存在性守卫）。最终构建在负载较高的模拟器上复跑：`OK (3 tests)`，11.987 s；SenseVoice 加载 6,536.7 ms / 推理 812 ms、Whisper-Tiny 加载 385.9 ms / encode 460 ms / decode 3,034 ms，token 仍完全一致；时延差异来自运行负载，不作为手机真实性能结论。
- 边界：本测试验证模型文件、签名、Interpreter 与 token 输出的跨运行时一致性；**不包含** Android 端实时 fbank/LFR/CMVN 实现、真实麦克风采集、滑窗合并与性能。按计划，这些属于 Phase 3 的实现与验证。
- 依赖说明：LiteRT 2.4.x 的安卓 AAR 使用 Kotlin 2.4 元数据，与项目 Kotlin 2.2.21 编译器不兼容；选用满足 SenseVoice 最低要求的 **2.1.6**，且仅作为 `androidTestImplementation`，正式 APK 未引入 ASR 运行时。

## 6. 选型对照表（按开发方案第 21 节字段）

| 项目 | Whisper-Tiny | Whisper-Base | Whisper-Small（DocWolle） | **SenseVoice-Small Q8** | Qwen3-ASR-0.6B | Nemotron-3.5-ASR-Streaming-0.6B | TensorFlowASR |
|---|---|---|---|---|---|---|---|
| 模型名称 | Whisper-Tiny INT8 | Whisper-Base INT8 | Whisper-Small transcribe-translate | SenseVoiceSmall Q8 bucketed CTC | Qwen3-ASR-0.6B i8 | Nemotron 3.5 ASR Streaming 0.6B | 框架（无官方中文权重） |
| 模型来源 | litert-community / openai | litert-community / openai | DocWolle 社区 | Luigi 社区转换 / FunAudioLLM | litert-community / Qwen | litert-community 官方转换 / NVIDIA | TensorSpeech 官方仓库 |
| 模型格式 | TFLite `encode`+`decode` | TFLite `encode`+`decode` | TFLite 单图生成 | TFLite 多签名 CTC | TFLite / `.litertlm` | 多个 TFLite 子图（latent/caches） | TF → TFLite 导出 |
| 模型大小 | 41.1 MB | 77.0 MB | 248.7 MB | 257.4 MB | 793.9 MB `.tflite` / 959.6 MB `.litertlm` | 约 1.26 GB（CPU）/ 1.22 GB（NPU） | 依训练/导出 |
| 量化方式 | INT8 动态范围 | INT8 动态范围 | 未标注（非 FP32 体积；需进一步核实） | dynamic int8 权重 + fp32 激活 | INT8（上游卡） | f16 CPU/NPU 组合 + i8 decoder（官方）；INT4 q4-mix 社区 | 视导出配置 |
| 中文能力（实测） | CER 29.29% 宏平均；中文弱 | CER 31.49% 宏平均；中文弱 | 2 段 smoke：14.29% / 17.39%（繁转简后）；输出繁体 | **CER 3.13% 宏平均 / 4.31% 语料级** | 未实测 | 未实测（官方卡未列中文） | 无官方中文权重；社区 AISHELL 模型未验证 |
| 英文能力（实测） | WER 10.62% 宏平均 | WER 6.73% 宏平均 | 2 段 smoke：0% / 5.26% | **WER 5.77% 宏平均 / 5.26% 语料级** | 未实测 | 未实测 | 官方有英文数据/示例，未导出中文双语 |
| 流式能力（实测/结论） | 非原生，5 s 尾部窗 1 s 步进模拟；RTF 0.927 | 非原生，同窗口 RTF 1.808，跟不上 | 非原生（未做流式评估） | **非原生 CTC；3.7 s 桶 + 1 s 步进模拟 RTF 0.206**；逐窗语言检测可在顺序混合中切换 | 模型卡：5 s 滑窗，2.5–3.0 s 步进（LiteRT-LM Omni）；未实测 | **原生流式** 320 ms chunk（cache-aware FastConformer RNNT）；未在本地复现 | 框架支持 `streaming_tflite.py`；无可用双语中文权重 |
| 首字延迟（实测） | 1.696 s（模拟 tick 1 s + 计算，主机） | 2.225 s（同上） | 未测（单次约 2.45–3.36 s） | **1.189 s（模拟 tick 1 s + 189 ms，主机；窗口级输出，无 token 级 partial）** | 未测 | 未测（发布方中位 chunk 40–70 ms；不等于首字） | 未测 |
| 实时率（实测） | 流式 RTF 0.927；片段 RTF 0.12–0.35 | 流式 RTF 1.808；片段 RTF 0.29–0.69 | 片段约 2.45–3.36 s/段（未算完整 RTF） | **流式 RTF 0.206；片段 RTF 0.036–0.078** | 未测 | 发布方：Galaxy S26 CPU RTF 0.128；Pixel 11 Pro CPU 0.278 | 未测 |
| 内存占用（实测） | 本机 RSS +147.5 MB | 本机 RSS +235.9 MB | 未测 | **本机 RSS +1,213.9 MB（加载后 1,326 MB）；Android 峰值 PSS 未测** | 模型卡建议 3–4 GB 可用内存 | 发布方约 2.6 GB 峰值 | 未测 |
| 许可证 | 模型卡 Apache-2.0（上游 OpenAI Whisper；需一并保留上游许可） | 模型卡 Apache-2.0（同上） | MIT | 转换仓库 Apache-2.0；**上游 FunASR MODEL_LICENSE（自定义，需确认）** | Apache-2.0 | OpenMDW 1.1（官方转换）；社区 q4 为 NVIDIA Open Model License | Apache-2.0（代码） |
| Android 兼容性（实测） | ✅ LiteRT 2.1.6 模拟器，token 与桌面一致 | 同架构未单独测 | 未测 | ✅ LiteRT 2.1.6 模拟器，`sv_63` 推理 564 ms，token 与桌面一致 | 未测（官方示例支持；需 LiteRT/Omni） | 发布方在 Galaxy S26 / Pixel 11 Pro 上测过（原生 runner）；本机未测 | 未测 |

补充说明：

- “首字延迟”在本轮对非原生模型只能测量**窗口级输出**：SenseVoice 的 CTC 是一次性输出整段文本（不是逐 token 自回归），因此不存在内部 token 级 partial；Whisper 也是窗口完成后一次性输出。产品要求“识别文字逐步显示”将通过窗口级 partial/final 更新 + 前端平滑实现（Phase 3 任务），不伪造逐字流式。
- Whisper 的 `RTF_clip` 对比对象是实际片段时长；由于模型固定计算 30 s 窗口，短片段 RTF 会被高估；`RTF_30s` 更接近连续处理 30 s 窗口的成本（见结果文件）。
- “推荐”不等于“已满足所有约束”：正式进入 Phase 3 前请先确认 §1 的第 6 点。

## 7. 风险与差距（必须随选型一并确认）

1. **流式语义差距（SenseVoice / Whisper）**：模型非原生流式；窗口级结果需要客户端做 partial/final 稳定化、跨窗去重、静音/VAD、语言平滑。若产品硬性要求 token 级低延迟原生流式，只能考虑 Nemotron 路线（体积/内存代价大）。
2. **中英混合**：句内语码转换在单窗口下均失败；顺序分段混合可由 SenseVoice 逐窗语言检测处理，但边界窗口会混语言/出错，需要语言约束、平滑策略或 VAD 分段；产品验收中的“中英混合”需定义是“交替说两种语言”还是“句内混说”，并据此验收。
3. **SenseVoice 许可证**：上游 FunASR MODEL_LICENSE 是自定义协议（非 OSI 标准）；转换仓库的 Apache-2.0 声明不能替代上游许可。商业化/分发前需确认署名、保留模型名称、使用限制（不得贬损等）与免责条款；如不能接受，需改用 Apache-2.0 的 Qwen3 或自训/自导出模型等。
4. **体积与内存**：SenseVoice 257 MB，桌面 RSS 增量约 1.2 GB（Android 端尚未测 PSS）；对低端设备和安装包体积有压力。需要 Phase 3 在真实/模拟设备上测峰值内存、加载时间与长时间运行稳定性；必要时评估按需下载模型、模型压缩（量化/裁剪）或选用 794 MB Qwen3 的更高配路线（并非“轻量”）。
5. **量化与社区转换可信度**：SenseVoice 来自个人社区转换（非 litert-community 官方），上游模型卡声明与转换仓库不一致（许可证）；虽然桌面/Android token 一致性已验证，但仍建议在 Phase 3 抽样对照官方 PyTorch 输出或更多音频。
6. **测试覆盖有限**：仅 16 kHz 真实片段 11 段（Whisper-Small 4 段），没有背景噪声、远场、方言、不同麦克风、长时连续语音、真实自然语码转换；Phase 3/7 需要扩充。
7. **平台限制**：Android 验证仅在 x86_64 模拟器、LiteRT 2.1.6；ARM64 真机性能/功耗/ABI 与更新 LiteRT 版本需在 Phase 3/7 复测。桌面和 Android 的“首字延迟/RTF”都是主机/模拟器数据，不代表目标手机。
8. **未采用项**：ONNX/云端/系统 SpeechRecognizer 均未被用于替代；TensorFlowASR 因无官方中文双语预训练权重未进入模型实测；其社区 AISHELL 模型未验证。

## 8. 交付物

| 交付物 | 位置 |
|---|---|
| 本报告 | `docs/MODEL_REPORT.md` |
| 模型获取说明 / 脚本 / 哈希与许可 | `phase1/models/README.md`、`phase1/fetch_models.py` |
| 桌面推理 Demo 与预处理/解码实现 | `phase1/whisper_tflite.py`、`phase1/sensevoice_tflite.py` |
| 评测脚本与结果 | `phase1/benchmark.py` → `phase1/results/benchmark.{json,md}`；`phase1/benchmark_sensevoice.py` → `phase1/results/sensevoice_benchmark.{json,md}`；`phase1/benchmark_whisper_small.py` → `phase1/results/whisper_small_smoke.{json,md}`；`phase1/streaming_sim.py` → `phase1/results/streaming_sim.{json,md}` |
| 测试音频与清单/来源许可 | `phase1/audio/`（11 个 WAV、`manifest.json`、`SOURCES.md`） |
| Android 兼容性测试向量与测试类 | `phase1/android_vectors/`、`phase1/make_android_vectors.py`、`app/src/androidTest/java/com/memento/app/asr/Phase1TfliteCompatTest.kt`、`phase1/android/push_vectors.sh` |
| 复现说明 | `phase1/README.md` |
| 模型文件（不提交） | 运行 `python phase1/fetch_models.py` 下载到 `.tools/models/`（已忽略）；哈希见 `phase1/models/README.md` |

## 9. 许可证记录摘要

| 资产 | 许可证 / 声明 | 备注 |
|---|---|---|
| litert-community/whisper-tiny、whisper-base 转换与权重 | Apache-2.0（模型卡） | 上游 `openai/whisper-*`；分发时保留上游许可与署名 |
| openai/whisper tokenizer.json | 上游模型卡元数据 Apache-2.0（代码仓库 MIT） | 词表文件；随模型一并保留许可说明 |
| DocWolle/whisper_tflite_models | MIT | 上游 OpenAI Whisper |
| Luigi/sensevoice-litert 转换与 `.tflite` | 仓库标签 Apache-2.0 | **上游 `FunAudioLLM/SenseVoiceSmall` 为 FunASR MODEL_LICENSE v1.1（自定义）**；需法务确认 |
| litert-community/Qwen3-ASR-0.6B | Apache-2.0 | 未下载/未实测 |
| litert-community/nemotron-3.5-asr-streaming-0.6b | OpenMDW License Agreement 1.1 | 官方转换；社区 q4 版本为 NVIDIA Open Model License；均需复核 |
| TensorFlowASR 代码 | Apache-2.0 | 无官方中文预训练权重 |
| 测试音频 | 见 `phase1/audio/SOURCES.md` | FLEURS CC-BY-4.0；CosyVoice 样例仅内部验证；JFK 公开演讲；混合为拼接 |

## 10. 下一步

1. **已完成**：项目负责人确认采用方案 A（SenseVoice-Small Q8 LiteRT，分桶 CTC + 滑窗）。
2. **已完成（模块）**：Phase 2 音频采集——`speech/audio` 提供 16 kHz 单声道 PCM16、`AudioRecord`、分块、5 s 环形缓冲、RMS/峰值/DBFS、权限检查与生命周期；JVM 单测通过，Android 模拟器真实 `AudioRecord` 冒烟通过（近静音，见 `docs/TEST_REPORT.md` §12）。物理麦克风语音内容、音频焦点/来电打断与权限引导 UI 留待 Phase 3/5/6。
3. **已完成（Phase 3，2026-12-16）**：Android 端 kaldi fbank/LFR/CMVN 与 Python 参考对齐（最大绝对误差 1.94e-4 / 2.79e-5），SenseVoice LiteRT `sv_63` 推理、CTC 解码、滑窗稳定前缀合并（partial/final）、异常恢复、性能统计与模型 assets 打包均已实现；真实模型模拟器 E2E 两条中文片段归一化 CER 0%。详见 `docs/MODEL_INTEGRATION.md`、`phase3/README.md` 与 `docs/TEST_REPORT.md` §13。
4. **待完成**：Phase 5/6 将引擎接到 `AudioRecorder`/录音页并做完整离线链路；发布前完成 SenseVoice 许可证复核、ARM64 真机性能/内存/长会话验证与更大规模真实语料评测。所有后续模型结论仍以真实推理与真实音频为依据；方案 B/C 仅在重新评估时启用。

> 本报告所有“实测”数值均可由 `phase1/`、`phase3/` 脚本与 Android 测试复现；模型文件哈希固定于 `phase1/models/README.md`。Phase 3 已把 LiteRT 2.1.6 与 SenseVoice 模型接入正式 debug APK（模型由构建任务从 `.tools/models` 打包，不入库）；模型许可证仍需发布前复核，未修改任何云端/网络能力。

## 11. Phase 3 实现更新（2026-12-16）

- 完整实现与核查记录见 [`docs/MODEL_INTEGRATION.md`](MODEL_INTEGRATION.md)、[`phase3/README.md`](../phase3/README.md) 与 [`docs/TEST_REPORT.md`](TEST_REPORT.md) §13。
- 关键实测：Kotlin fbank vs Phase 1 Python 参考最大绝对误差 1.94e-4；LFR+CMVN 2.79e-5；`SenseVoiceEngineAndroidTest` 在 Android 16 x86_64 模拟器上 `OK (1 test)`（11.349 s），CosyVoice 3.48 s 片段 4 窗口、feature 142 ms、inference 1,392 ms、RTF 0.4408；FLEURS zh_01 10.38 s 片段 11 窗口、feature 348 ms、inference 3,548 ms、RTF 0.3753；两条片段最终文本对 Phase 1 参考的归一化 CER 均为 0%。
- 本阶段使用真实 LiteRT `Interpreter.runSignature` 与真实模型文件，未使用模拟输出；模型缺失时返回 `MODEL_UNAVAILABLE`，推理异常保留 confirmed 文本。
- 仍未完成：`AudioRecorder` → 引擎实时接线、录音页 UI、物理设备性能/内存/长时间会话、许可证复核与更大规模语料；完整仪器套件的导航测试仍有模拟器 `ActivityScenario`/ANR 稳定性问题（Phase 3 引擎测试单独运行通过）。

## 12. Phase 7 实测补充（Android 模拟器，2026-12-17）

- **环境**：AVD `memento_api36`，Android 16/API 36/x86_64，2GB RAM；真实 bundled SenseVoice-Small Q8，生产流式引擎（auto、withitn、3.7s 窗/1s 步进/0.7s guard）。不是物理 ARM64 设备数据。
- **识别准确率（`Phase7AccuracyAndroidTest`）**：
  - 中文基础：6 段真实录音（5 FLEURS + CosyVoice）宏平均 CER **7.21%**；Phase 1 桌面全片段参考为 3.13%。
  - 英文基础：4 段真实录音（3 FLEURS + JFK）宏平均 WER **5.21%**。
  - 派生语速（0.85×/1.15×）：中文 4 段 CER 3.57%；英文 6 段 WER 7.04%。
  - 派生白噪声（10dB/5dB）：中文 4 段 CER 8.13%；英文 6 段 WER 12.72%。
  - 构造中英连续段（中文句 + 静音 + 英文句）：联合 CER 8.25% / WER 13.64%；两段语言都被部分识别，但英文开头 “And so my” 在边界丢失；自然句内混说未测试。
  - 上述语速/噪声为由真实录音合成的派生变体；规模小于计划建议的 30/20/20/10/10 独立测试集。
- **延迟 / 吞吐**：所有测试片段首次非空输出位于音频时间 1s；Phase 1 实时模拟首次输出约 1.19s，P95 ≤500ms 目标未达成（非原生流式模型+3.7s 窗/1s 步进的固有权衡）。单片段 RTF 约 0.26–0.84；5 分钟音频长会话 RTF 0.3611、300 窗口、处理 wall 115.6s。
- **内存**：5 分钟音频引擎进程初始化后 PSS 1,350,917 KB、Native 约 1.02 GB；会话后 PSS 1,119,673 KB、Native 约 1.02 GB。真实 release UI 录制 5 分 24 秒时 PSS 约 1.25 GB。音频缓冲经压缩峰值 74,880 samples（约 4.68s），内存占用主要来自模型/推理运行时，**低内存设备（4GB 及以下）存在系统回收/OOM 风险**。
- **加载**：模型准备缓存命中 368ms、Interpreter 初始化 3,816ms（模拟器）；首次安装还含 257MB 资产复制。目标“尽可能 3s 内”略超。
- **CPU/耗电**：长会话进程 CPU 时间 124.5s / wall 115.6s（多核合计口径）；真实 release UI 录制末尾 `dumpsys cpuinfo` 采样进程约 47%（32% user+15% kernel）。模拟器电池 100%→100%、25℃，**电池读数不可用于真实耗电结论**。
- **结论**：SenseVoice-Small Q8 仍是当前唯一同时满足真实 TFLite/LiteRT、中文优先与可接受英文的已验证候选；但高 PSS、非原生流式导致的 ~1s 首字延迟、中文流式跨窗重复、自然中英混说与许可证不确定性仍是发布风险。不得据此声称最终物理设备验收通过。

## 13. Phase 8 验收补测（Android 模拟器，2026-12-17）

- **扩展真实语料**：通过 `phase8/fetch_fleurs_corpus.py`（hf-mirror 流式读取 FLEURS test tar）选取 2–11s 的 30 段中文（`cmn_hans_cn`）与 20 段英文（`en_us`）真实录音；统一转换为 16 kHz 单声道 PCM16，峰值归一化 0.9。只进入 test APK（最终 test APK 18,640,271 bytes），不进入 release。License CC-BY-4.0，署名见 assets/phase8/SOURCES.md。
- **90 片段 Android 真实引擎评测**（`Phase8CorpusAndroidTest`，OK 1 test，263.192s；init 1,648ms，init PSS 1,354,440KB）：
  - 中文基础 30 段 CER **7.60%**；英文基础 20 段 WER **11.96%**。
  - 中文语速 6 段 CER 12.99%；英文语速 4 段 WER 8.12%。
  - 中文白噪声 6 段 CER 10.01%；英文白噪声 4 段 WER 18.23%。
  - 20 个构造中英连续段 CER 8.25% / WER 14.62%；均为中文句+0.35s 静音+英文句的真实录音拼接，不是自然句内混说。
  - 首次非空输出全部位于音频时间 1,000ms；各组平均 RTF 0.247–0.360。
  - 结论修正：Phase 7 的 6 中文/4 英文小程序结果偏乐观；扩大到 30/20 后中文 CER 仍在 ~7.6%，英文 WER 升至 11.96%。语速/噪声为真实录音的合成派生，不是独立自然语料。
- **线程探测**（`EngineThreadTuningAndroidTest`，单次诊断）：1/2/4 线程初始化后 PSS 分别 1,338,900 / 1,315,561 / 1,348,415 KB，Native 均约 1.02GB，RTF 0.2545 / 0.1885 / 0.2469；关闭后 PSS 回落至 ~191–194MB。结论：降低线程数不能解决内存风险，保持生产默认 4 线程；不同线程的 RTF 单次测量受调度波动影响，不作为选型依据。
- **主机麦克风回采试验**（模拟器 `-allow-host-audio` + 无 `-no-audio`）：主机播放真实 WAV，Android 真实 AudioRecord/权限/引擎/自动保存链路能收到声音并输出实时文本；三次试听试验的最终转写分别为“我机号合作做的比我还还好哟was a big.”（三片段连续）、“我号会落的衣果할요.”（cosyvoice 默认音量）、“我come朋6.”（ffplay 最大音量）。回采质量差（声卡/路由/回声/电平不可控），只能证明真实输入链路工作，不能作为真实语音准确率或最终演示验收依据；仍需物理 ARM64 手机直接麦克风收音。
- **未关闭的模型风险**：自然句内中英混说不支持/未测；模型内存约 1.2–1.35GB；首次输出 ~1s 未达 P95≤500ms；中文流式边界重复；SenseVoice 上游许可证需法务复核。上述结果不改变方案 A，也未以切换模型规避风险。

## 14. Phase 9 自然句内中英混说与真实环境噪声（Android 模拟器，2026-12-17）

### 14.1 自然句内中英混说（SEAME dev，真实录音）

- 数据：`AudioLLMs/seame_dev_man`（SEAME dev split，Mandarin-English code-switching，Lyu et al., Interspeech 2010）；从 278MB parquet 中筛选出 20 段 2–8s、参考答案同时含中英文的自然句内混说录音（`phase9/fetch_seame.py`）；16 kHz mono PCM16，峰值归一化 0.9；仅 test assets。
- 测试：`Phase9CodeSwitchAndroidTest`（OK 1 test，62.445s），真实 Android 流式引擎默认配置（auto）。
- 结果：
  - 整体 CER（全字母数字）**33.59%**；中文部分 CER **41.76%**；英文部分 WER **61.63%**。
  - 17/20 片段同时输出了中文与英文；语言检测 zh 15 / en 2 / yue 3；平均 RTF 0.4859。
  - 典型错误：英文词被音译为汉字（bak-kut-teh→“巴骨得啦”、prepaid→“prepare”、postpaid→“postpect”/“postpe”）、拼写损坏/重复（iTouch→“i touchuch”、project→“projectject”、micrometer→“micrometerter”）、英文句首/填充词被替换为字母“O”或中文；英文句（cs_15/cs_17）语言检测为 en 时中文 CER 较高但英文可读。
- 结论：**自然句内中英混说在 SenseVoice-Small 上不可用**（英文词错误率 61.6%）。这与 Phase 1 的单窗单语言风险及 Phase 7 构造连续段的部分丢词一致；本阶段首次用真实自然混说语料量化。未更换技术路线（未引入云端/系统 ASR/ONNX）。

### 14.2 真实环境噪声

- 噪声：`Willy030125/ambient_noise_audio`（card license `cc`，来源见其 README）中 6 段真实 crowd ambient 录音（5s，0.25 峰值）；与 Phase 8 的 10 中文 + 10 英文 FLEURS 按 10dB/5dB SNR 混合（噪声循环铺满语音）。
- 测试：`Phase9RealNoiseAndroidTest`（OK 1 test，95.694s）。
- 结果：中文 10dB CER **11.45%**、英文 10dB WER **13.84%**、中文 5dB CER **13.79%**、英文 5dB WER **18.61%**；平均 RTF 0.2797。
- 对比无噪基础集（zh CER 7.60%、en WER 11.96%）：真实 crowd noise 使 CER/WER 上升，但不低于 Phase 8 白噪声派生组（10dB zh 10.01%/en 18.23%）；5dB 下准确率进一步下降但输出仍可用。

## 15. Phase 11 首字输出延迟诊断（2026-12-19）

- **问题**：默认 `stride=1000 ms`、`window=3700 ms`、`guard=700 ms`，首个窗口需等音频 1 s 才解码；P95 ≤ 500 ms 未达。
- **试验**：`AsrEngineConfig.earlyFirstWindowMs`（默认 0 关闭）在 500/800/900 ms 先解码一次 provisional 首窗，随后回到 1 s 步进网格；后续窗口/提交/最终转写与基线一致。生产默认未启用。
- **结果**（AVD x86_64，6 段 FLEURS）：
  - 加速喂入：首次非空音频时间 500/800/900 ms；最终文本与基线一致；RTF 0.3834→0.4182–0.4254。
  - 实时 20ms 节拍：默认首字墙钟 **1269–1427 ms**；500 ms 早期首窗 **814–970 ms**。
- **结论**：早期首窗只把首字从 ~1.3 s 降到 ~0.9 s，**仍未达到 P95 ≤ 500 ms**；首段 partial 很短/不稳定（`Okay.`/`Yeah.`/`.`/`The cabbbage.`）。若要在 500 ms 内输出，需要更激进的步进/窗口策略或模型级改动，属于技术路线决策，本阶段未擅自更改。

## 16. Phase 12 流式跨窗重复 token 修复（2026-12-19）

- **定位**：逐窗口诊断显示 `zh_02` 第 8 窗提交“金”后 final 窗口再次提交“金”（`金金属`）；`zh_05` 第 6 窗提交“利”后 final 窗口再次提交“利”（`利利用`）。原因：SenseVoice 对重叠音频重新解码，同一 token 在相邻窗口时间戳漂移，已提交的边界 token 在下一窗口落到 commit cutoff 之后被再次追加。
- **修复**：`SenseVoiceTranscriptAssembler.commitRange` 对候选 token 前缀做边界去重——与已提交最后 token 文本相同且 `startSec - lastCommitted.endSec <= 0.2s` 时丢弃；更远的同文本 token 保留。窗口解码/partial/最终窗口逻辑不变。
- **复测**（AVD x86_64，真实模型）：`Phase8CorpusAndroidTest` 90 片段 zh base CER **6.41%**（前 7.60%）、en base WER **10.68%**（前 11.96%）、zh speed 10.10%、en speed 6.34%、zh noise 10.01%、en noise 14.08%、mixed20 CER 6.67%/WER 13.31%；`Phase9CodeSwitch` 整体 CER 33.43%、英文 WER 61.63%（基本不变，自然混说仍不可用）；`Phase9RealNoise` zh10dB 10.22%、en10dB 13.19%、zh5dB 12.77%、en5dB 18.27%。
- **结论**：跨窗重复 token 已消除，中文/英文基础集与噪声/语速/构造 mixed 均有改善；自然句内中英混说仍受模型能力限制，未更换技术路线。Release 重新构建（285,584,338 bytes，SHA-256 `2a0c750e…`，debug key）。
