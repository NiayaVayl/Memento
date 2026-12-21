# SenseVoice-Small Q8 LiteRT desktop benchmark (Phase 1)

- Generated: 2026-12-15T20:33:56+0800
- Model: `.tools\models\sensevoice-small\sensevoice_small_q8.tflite` (257.39 MB, 257388128 bytes); tokens 315894 bytes; cmvn 23220 bytes
- Load+allocate: 604.38 ms; RSS before 112.3 MB → after load 1326.2 MB (+1213.9 MB) → after benchmark 1436.6 MB
- Host threads=4, textnorm=withitn, repeats=2; timing on this host CPU (XNNPACK), not an Android device.

| Clip | Lang | Mode | Detected | Dur (s) | Signature | LFR | Best total (ms) | Inference (ms) | RTF clip | RTF 30s | CER/WER |
|---|---|---|---|---:|---|---:|---:|---:|---:|---:|---:|
| fleurs_zh_01 | zh | auto | zh | 10.38 | sv_250 | 173 | 537.2 | 528.0 | 0.052 | 0.018 | CER 0.00% |
| fleurs_zh_01 | zh | zh | zh | 10.38 | sv_250 | 173 | 555.8 | 545.0 | 0.053 | 0.018 | CER 0.00% |
| fleurs_zh_02 | zh | auto | zh | 8.28 | sv_250 | 138 | 540.3 | 536.0 | 0.065 | 0.018 | CER 0.00% |
| fleurs_zh_02 | zh | zh | zh | 8.28 | sv_250 | 138 | 570.4 | 595.0 | 0.069 | 0.019 | CER 0.00% |
| fleurs_zh_03 | zh | auto | zh | 13.86 | sv_250 | 231 | 547.0 | 531.0 | 0.040 | 0.018 | CER 0.00% |
| fleurs_zh_03 | zh | zh | zh | 13.86 | sv_250 | 231 | 530.7 | 537.3 | 0.038 | 0.018 | CER 0.00% |
| fleurs_zh_04 | zh | auto | zh | 15.42 | sv_500 | 257 | 1206.2 | 1257.5 | 0.078 | 0.040 | CER 8.43% |
| fleurs_zh_04 | zh | zh | zh | 15.42 | sv_500 | 257 | 1210.9 | 1257.0 | 0.079 | 0.040 | CER 8.43% |
| fleurs_zh_05 | zh | auto | zh | 12.90 | sv_250 | 215 | 585.7 | 571.1 | 0.045 | 0.019 | CER 3.23% |
| fleurs_zh_05 | zh | zh | zh | 12.90 | sv_250 | 215 | 614.7 | 674.7 | 0.048 | 0.021 | CER 3.23% |
| fleurs_en_01 | en | auto | en | 10.56 | sv_250 | 176 | 606.6 | 594.7 | 0.057 | 0.020 | WER 10.53% |
| fleurs_en_01 | en | en | en | 10.56 | sv_250 | 176 | 548.6 | 537.5 | 0.052 | 0.018 | WER 10.53% |
| fleurs_en_02 | en | auto | en | 8.76 | sv_250 | 146 | 553.4 | 564.2 | 0.063 | 0.018 | WER 9.52% |
| fleurs_en_02 | en | en | en | 8.76 | sv_250 | 146 | 533.0 | 523.5 | 0.061 | 0.018 | WER 9.52% |
| fleurs_en_03 | en | auto | en | 11.46 | sv_250 | 191 | 547.3 | 535.6 | 0.048 | 0.018 | WER 3.03% |
| fleurs_en_03 | en | en | en | 11.46 | sv_250 | 191 | 531.2 | 517.2 | 0.046 | 0.018 | WER 3.03% |
| jfk_en | en | auto | en | 11.00 | sv_250 | 183 | 562.5 | 549.8 | 0.051 | 0.019 | WER 0.00% |
| jfk_en | en | en | en | 11.00 | sv_250 | 183 | 532.9 | 545.0 | 0.048 | 0.018 | WER 0.00% |
| cosyvoice_zh | zh | auto | zh | 3.48 | sv_63 | 58 | 191.0 | 248.9 | 0.055 | 0.006 | CER 7.14% |
| cosyvoice_zh | zh | zh | zh | 3.48 | sv_63 | 58 | 189.5 | 190.5 | 0.054 | 0.006 | CER 7.14% |
| mixed_zh_en | mixed | auto | zh | 14.83 | sv_250 | 247 | 535.1 | 556.4 | 0.036 | 0.018 | mixedCER 86.60% |
| mixed_zh_en | mixed | zh | zh | 14.83 | sv_250 | 247 | 555.1 | 559.0 | 0.037 | 0.018 | mixedCER 86.60% |
| mixed_zh_en | mixed | en | en | 14.83 | sv_250 | 247 | 514.0 | 543.5 | 0.035 | 0.017 | mixedCER 14.43% |

## Transcripts

| Clip | Mode | Reference | Hypothesis |
|---|---|---|---|
| fleurs_zh_01 | auto | 这 并 不 是 告 别 这 是 一 个 篇 章 的 结 束 也 是 新 篇 章 的 开 始 | 这并不是告别，这是一个篇章的结束，也是新篇章的开始。 |
| fleurs_zh_01 | zh | 这 并 不 是 告 别 这 是 一 个 篇 章 的 结 束 也 是 新 篇 章 的 开 始 | 这并不是告别，这是一个篇章的结束，也是新篇章的开始。 |
| fleurs_zh_02 | auto | 钙 钾 等 元 素 属 于 金 属 银 和 金 等 元 素 当 然 也 是 金 属 | 钙钾等元素属于金属、银和金等元素当然也是金属。 |
| fleurs_zh_02 | zh | 钙 钾 等 元 素 属 于 金 属 银 和 金 等 元 素 当 然 也 是 金 属 | 钙钾等元素属于金属、银和金等元素当然也是金属。 |
| fleurs_zh_03 | auto | 桥 下 垂 直 净 空 15 米 该 项 目 于 2011 年 8 月 完 工 但 直 到 2017 年 3 月 才 开 始 通 车 | 桥下垂直净空15米，该项目于2011年8月完工，但直到2017年3月才开始通车。 |
| fleurs_zh_03 | zh | 桥 下 垂 直 净 空 15 米 该 项 目 于 2011 年 8 月 完 工 但 直 到 2017 年 3 月 才 开 始 通 车 | 桥下垂直净空15米，该项目于2011年8月完工，但直到2017年3月才开始通车。 |
| fleurs_zh_04 | auto | 适 当 使 用 博 客 可 以 使 学 生 变 得 更 善 于 分 析 和 进 行 思 辨 通 过 积 极 回 应 网 络 材 料 学 生 们 可 以 在 他 人 文 章 的 上 下 文 语 境 中 找 到 自 己 的 立 场 并 能 够 针 对 特 定 问 题 提 出 自 己 的 观 点 oravec 2002 | 适当使用博客，可以使学生变得更善于分析和进行思辨，通过积极回忆网络材料，学生们可以在他人的文章的上下文语境中找到自己的立场，并能够针对特定问题提出自己的观点。work2002。 |
| fleurs_zh_04 | zh | 适 当 使 用 博 客 可 以 使 学 生 变 得 更 善 于 分 析 和 进 行 思 辨 通 过 积 极 回 应 网 络 材 料 学 生 们 可 以 在 他 人 文 章 的 上 下 文 语 境 中 找 到 自 己 的 立 场 并 能 够 针 对 特 定 问 题 提 出 自 己 的 观 点 oravec 2002 | 适当使用博客，可以使学生变得更善于分析和进行思辨，通过积极回忆网络材料，学生们可以在他人的文章的上下文语境中找到自己的立场，并能够针对特定问题提出自己的观点。work2002。 |
| fleurs_zh_05 | auto | 科 学 家 们 可 以 得 出 结 论 暗 物 质 对 其 他 暗 物 质 的 影 响 方 式 与 普 通 物 质 相 同 | 科学作家们可以得出结论，暗物质对其他暗物质的影响方式与普通物质相同。 |
| fleurs_zh_05 | zh | 科 学 家 们 可 以 得 出 结 论 暗 物 质 对 其 他 暗 物 质 的 影 响 方 式 与 普 通 物 质 相 同 | 科学作家们可以得出结论，暗物质对其他暗物质的影响方式与普通物质相同。 |
| fleurs_en_01 | auto | however due to the slow communication channels styles in the west could lag behind by 25 to 30 year | However, due to the slow communication channels, Sts in the West could lag behind by 25 to 30 years. |
| fleurs_en_01 | en | however due to the slow communication channels styles in the west could lag behind by 25 to 30 year | However, due to the slow communication channels, Sts in the West could lag behind by 25 to 30 years. |
| fleurs_en_02 | auto | all nouns alongside the word sie for you always begin with a capital letter even in the middle of a sentence | All nouns alongside the world safe for you. always begin with a capital letter, even in the middle of a sentence. |
| fleurs_en_02 | en | all nouns alongside the word sie for you always begin with a capital letter even in the middle of a sentence | All nouns alongside the world safe for you. always begin with a capital letter, even in the middle of a sentence. |
| fleurs_en_03 | auto | to the north and within easy reach is the romantic and fascinating town of sintra and which was made famous to foreigners after a glowing account of its splendours recorded by lord byron | To the north and within easy reach is the romantic and fascinating town of Sintra, and which was made famous to foreigners after a glowing account of its splenerous recorded by Lord Byron. |
| fleurs_en_03 | en | to the north and within easy reach is the romantic and fascinating town of sintra and which was made famous to foreigners after a glowing account of its splendours recorded by lord byron | To the north and within easy reach is the romantic and fascinating town of Sintra, and which was made famous to foreigners after a glowing account of its splenous recorded by Lord Byron. |
| jfk_en | auto | And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | And so my fellow Americans ask not what your country can do for you, ask what you can do for your country. |
| jfk_en | en | And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | And so my fellow Americans ask not what your country can do for you, ask what you can do for your country. |
| cosyvoice_zh | auto | 希望你以后能够做的比我还好呦。 | 希望你以后能够做的比我还好哟。 |
| cosyvoice_zh | zh | 希望你以后能够做的比我还好呦。 | 希望你以后能够做的比我还好哟。 |
| mixed_zh_en | auto | 希望你以后能够做的比我还好呦。 And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | 希望你以后能够做的比我还好. |
| mixed_zh_en | zh | 希望你以后能够做的比我还好呦。 And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | 希望你以后能够做的比我还好. |
| mixed_zh_en | en | 希望你以后能够做的比我还好呦。 And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | And so my fellow Americans ask not what your country can do for you, ask what you can do for your country. |

- Auto mode Chinese CER: macro average 3.13%, corpus-level 4.31% (9/209); clips=6
- Auto mode English WER: macro average 5.77%, corpus-level 5.26% (5/95); clips=4
