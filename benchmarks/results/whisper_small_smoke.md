# Whisper-Small (DocWolle) exploratory smoke (Phase 1)

- Model: `.tools\models\whisper-small-docwolle\whisper-small-transcribe-translate.tflite` (248684440 bytes), MIT
- 4 clips only; Traditional Chinese converted with OpenCC t2s for scoring; host CPU 4 threads XNNPACK.

| Clip | Lang | Duration (s) | Time (ms) | Reference | Hypothesis (simplified) | Metric |
|---|---|---:|---:|---|---|---|
| jfk_en | en | 11.00 | 3359.0 | And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | WER 0.00% |
| cosyvoice_zh | zh | 3.48 | 2449.6 | 希望你以后能够做的比我还好呦。 | 希望你以后能够做得比我还好哟! | CER 14.29% |
| fleurs_zh_01 | zh | 10.38 | 2666.1 | 这 并 不 是 告 别 这 是 一 个 篇 章 的 结 束 也 是 新 篇 章 的 开 始 | 这并不是告别,这是一个偏张的结束,也是新偏张的开始。 | CER 17.39% |
| fleurs_en_01 | en | 10.56 | 2643.8 | however due to the slow communication channels styles in the west could lag behind by 25 to 30 year | However, due to the slow communication channels, styles in the West could lag behind by 25 to 30 years. | WER 5.26% |

