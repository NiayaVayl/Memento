# Phase 1 测试音频来源与许可说明

`manifest.json` 记录每个片段的 ID、语言、参考文本（reference）、时长与来源。音频统一为 16 kHz 单声道 PCM16 WAV；对浮点来源做了峰值归一化（峰值约 0.9，JFK 0.95）后再转 PCM16，避免极低电平片段在 16-bit 量化时损失精度；未做降噪、切分或文本改写。

| 片段 | 类型 | 来源 | 参考文本/说明 | 许可与署名 |
|---|---|---|---|---|
| `fleurs_zh_01.wav` … `fleurs_zh_05.wav` | 中文普通话真实录音 | Google FLEURS `cmn_hans_cn` test split；经 Hugging Face `google/fleurs` 以流式解压方式取前 5 个音频文件，speaker id 见 manifest | FLEURS 测试集参考转写（去除空格后用于 CER） | **CC-BY-4.0**，Google FLEURS（Conneau et al., 2022, arXiv:2205.12446） |
| `fleurs_en_01.wav` … `fleurs_en_03.wav` | 英文真实录音 | Google FLEURS `en_us` test split；同上前 3 个音频文件 | FLEURS 测试集参考转写（用于 WER） | **CC-BY-4.0**，Google FLEURS |
| `jfk_en.wav` | 英文真实演讲 | [ggml-org/whisper.cpp `samples/jfk.wav`](https://github.com/ggml-org/whisper.cpp/blob/master/samples/jfk.wav) | “And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country.” | whisper.cpp 代码 MIT；演讲音频为美国总统就职演说公开记录 |
| `cosyvoice_zh.wav` | 中文普通话真实录音 | [FunAudioLLM/CosyVoice `asset/zero_shot_prompt.wav`](https://github.com/FunAudioLLM/CosyVoice/blob/main/asset/zero_shot_prompt.wav) | “希望你以后能够做的比我还好呦。” | 仓库代码 Apache-2.0；资源素材来自公开仓库，本仓库仅作内部模型验证，不随产品分发 |
| `mixed_zh_en.wav` | 中英连续语音（构造） | `cosyvoice_zh.wav`（3.48s）+ 0.35s 静音 + `jfk_en.wav`（11.00s） | 中文句 + 英文句；**这是真实录音的拼接，不是自然语码转换**，用于检查单窗口/分窗口下双语切换能力 | 同来源片段；仅用于验证 |

数据来源链接：

- FLEURS 数据集：https://huggingface.co/datasets/google/fleurs （CC-BY-4.0）
- CosyVoice：https://github.com/FunAudioLLM/CosyVoice
- whisper.cpp samples：https://github.com/ggml-org/whisper.cpp

> 说明：这些音频仅用于 Phase 1 模型能力验证。若未来需要将测试音频随产品/仓库公开分发，请复核各来源的再分发条款（尤其是 CosyVoice 的样例音频素材）。
