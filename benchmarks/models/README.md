# 语音评测模型与来源

仅构建应用时，运行 `python scripts/fetch_models.py` 即可准备 SenseVoice 和 [Silero VAD v6.2](https://raw.githubusercontent.com/snakers4/silero-vad/v6.2/src/silero_vad/data/silero_vad_16k_op15.onnx)（保存在 `.tools/models/silero-vad/`）。另见 [FunASR 模型许可原文](FunASR_MODEL_LICENSE.txt)。

模型二进制体积较大（语音识别约 257 MB，含 Tiny/Base 对照约 375 MB），不提交到 Git。运行以下命令即可下载并校验：

```bash
python scripts/fetch_models.py --with-whisper       # Whisper-Tiny、Whisper-Base、SenseVoice-Small
python scripts/fetch_models.py --with-whisper-small   # 另含可选对照模型 Whisper-Small（DocWolle）
```

脚本默认使用 `https://hf-mirror.com`，可通过 `HF_ENDPOINT=https://huggingface.co` 切换上游；下载后按 SHA-256 校验，并写入 `.tools/models/`（已在 `.gitignore` 中忽略）。其余脚本（benchmark、streaming_sim、Android 兼容性测试）都从该目录读取模型。

## 语音识别与对照模型

| 文件（`.tools/models/` 下） | 来源 | 大小（bytes） | SHA-256 | 许可证 |
|---|---|---:|---|---|
| `whisper-tiny/whisper_tiny_30s_i8.tflite` | [litert-community/whisper-tiny](https://huggingface.co/litert-community/whisper-tiny) | 41,116,288 | `6748ac565a228c4a00b18d11ea1e2fd7cead3db6fba94e3f0bf35756b13ba4a9` | 模型卡 Apache-2.0；上游 openai/whisper MIT |
| `whisper-tiny/tokenizer.json` | [openai/whisper-tiny](https://huggingface.co/openai/whisper-tiny) | 2,480,466 | `27fc476bfe7f17299480be2273fc0608e4d5a99aba2ab5dec5374b4482d1a566` | MIT |
| `whisper-base/whisper_base_30s_i8.tflite` | [litert-community/whisper-base](https://huggingface.co/litert-community/whisper-base) | 77,012,960 | `f6943d9d293138850b729e074057956c664891c57837692b1bac4608c4506cd1` | 模型卡 Apache-2.0；上游 openai/whisper MIT |
| `whisper-base/tokenizer.json` | [openai/whisper-base](https://huggingface.co/openai/whisper-base) | 2,480,466 | `27fc476bfe7f17299480be2273fc0608e4d5a99aba2ab5dec5374b4482d1a566` | MIT |
| `sensevoice-small/sensevoice_small_q8.tflite` | [Luigi/sensevoice-litert](https://huggingface.co/Luigi/sensevoice-litert) | 257,388,128 | `555d53c6948d4c3ef22e45760690bc479d1402e2c4e23e4db54cc69160726a60` | 转换仓库标注 Apache-2.0；**上游模型为 FunASR MODEL_LICENSE（自定义，需法务确认）** |
| `sensevoice-small/tokens.txt` | 同上 | 315,894 | `f449eb28dc567533d7fa59be34e2abca8784f771850c78a47fb731a31429a1dc` | 同上 |
| `sensevoice-small/cmvn.json` | 同上 | 23,220 | `44e455d337799ff516dfb05137dc55ba020c0c3300c4e098856cf03b46c74f47` | 同上 |

## 可选对照模型

| 文件 | 来源 | 大小（bytes） | SHA-256 | 许可证 |
|---|---|---:|---|---|
| `whisper-small-docwolle/whisper-small-transcribe-translate.tflite` | [DocWolle/whisper_tflite_models](https://huggingface.co/DocWolle/whisper_tflite_models) | 248,684,440 | `538e291429af5fa4dc4a4acedb72e370bafb43144d7308b16de2f5cab658b122` | 模型卡 MIT；上游 openai/whisper MIT |
| `whisper-small-docwolle/tokenizer.json` | [openai/whisper-small](https://huggingface.co/openai/whisper-small) | 2,480,466 | `27fc476bfe7f17299480be2273fc0608e4d5a99aba2ab5dec5374b4482d1a566` | MIT |

## 仅调研、未下载 / 未实测的候选

| 候选 | 来源 | 体积（发布信息） | 许可证 | 未实测原因 |
|---|---|---|---|---|
| Qwen3-ASR-0.6B LiteRT | [litert-community/Qwen3-ASR-0.6B](https://huggingface.co/litert-community/Qwen3-ASR-0.6B) | 794 MB（i8 `.tflite`）/ 960 MB（`.litertlm`） | Apache-2.0 | 计划中明确提示 794 MB 不宜作为轻量首选；需要 LiteRT-LM Omni 或 LiteRT SDK 5 秒滑窗运行时，本次未投入带宽与集成 |
| Nemotron-3.5-ASR-Streaming-0.6B LiteRT（官方） | [litert-community/nemotron-3.5-asr-streaming-0.6b](https://huggingface.co/litert-community/nemotron-3.5-asr-streaming-0.6b) | CPU 组合约 1.26 GB；NPU 约 1.22 GB | OpenMDW 1.1 | 体积大、需要原生 C runner/NDK；官方卡提供性能数据，但未列中文准确率，本次未在设备上复现 |
| Nemotron-3.5-ASR-Streaming-0.6B q4-mix（Luigi） | [Luigi/nemotron-asr-litert](https://huggingface.co/Luigi/nemotron-asr-litert) | 约 663 MB | NVIDIA Open Model License（社区转换） | INT4 encoder 使用 dynamic-range INT4 FULLY_CONNECTED，经典 Interpreter 参考 CPU kernel 无法分配，需要 LiteRT-Next `CompiledModel`；未实测 |
| X-ASR zh-en Zipformer2 LiteRT | [Luigi/xasr-litert](https://huggingface.co/Luigi/xasr-litert) | 295 MB（q8 OCTAV） | 仓库标签 Apache-2.0；上游许可需核查 | 社区转换、需要自定义 transducer decoder，许可不明确；仅记录，不进入本轮实测 |
| TensorFlowASR | [TensorSpeech/TensorFlowASR](https://github.com/TensorSpeech/TensorFlowASR) | 需自行训练/导出 | Apache-2.0（代码） | 官方仓库没有中文预训练权重；社区中文 fork（AISHELL-1，百度网盘分发）非官方、以中文为主、未验证双语与 TFLite 产物 |

> 说明：`litert-community/whisper-tiny` 的模型卡声明 Apache-2.0，但它基于 `openai/whisper-tiny`（MIT）。分发前请同时保留两份许可与署名。SenseVoice 的许可证存在“转换仓库 Apache-2.0 / 上游 FunASR MODEL_LICENSE”不一致，**投入生产前必须由项目负责人/法务确认**；上游协议允许使用、复制、修改、分享，但要求署名、保留模型名称，并含使用限制条款与免责声明。
