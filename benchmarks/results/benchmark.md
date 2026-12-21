# Whisper TFLite desktop benchmark (Phase 1)

- Generated: 2026-12-15T20:28:00+0800
- Host: win32 / Python 3.12.4 / numpy 2.5.5 / threads=4 / repeats=2
- Timing is on this host CPU (XNNPACK), not on an Android device. `total_ms_best` = min of repeats.
- `rtf_clip` = total_ms_best / actual clip duration; `rtf_30s_window` = total_ms_best / 30 s (Whisper always processes a 30 s window).

## Whisper-Tiny INT8 (LiteRT community)

- File: `.tools\models\whisper-tiny\whisper_tiny_30s_i8.tflite` — 41.12 MB (41116288 bytes); tokenizer 2480466 bytes
- Model load+allocate: 119.74 ms
- Process RSS: before 126.5 MB → after load 274.0 MB (+147.5 MB) → after benchmark 312.1 MB

| Clip | Lang | Mode | Detected | Dur (s) | Total best (ms) | Encode (ms) | Decode (ms) | Calls | RTF clip | RTF 30s | CER/WER |
|---|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| fleurs_zh_01 | zh | auto | zh | 10.38 | 1251.4 | 140.8 | 1075.7 | 28 | 0.121 | 0.042 | CER 21.74% |
| fleurs_zh_01 | zh | zh | zh | 10.38 | 1758.2 | 208.9 | 1508.9 | 25 | 0.169 | 0.059 | CER 21.74% |
| fleurs_zh_02 | zh | auto | zh | 8.28 | 1824.9 | 188.4 | 1612.7 | 31 | 0.220 | 0.061 | CER 42.86% |
| fleurs_zh_02 | zh | zh | zh | 8.28 | 1675.0 | 185.7 | 1445.2 | 28 | 0.202 | 0.056 | CER 42.86% |
| fleurs_zh_03 | zh | auto | zh | 13.86 | 2311.6 | 185.4 | 2343.7 | 36 | 0.167 | 0.077 | CER 32.43% |
| fleurs_zh_03 | zh | zh | zh | 13.86 | 2000.9 | 189.6 | 1889.0 | 33 | 0.144 | 0.067 | CER 32.43% |
| fleurs_zh_04 | zh | auto | zh | 15.42 | 5443.0 | 187.6 | 5008.5 | 87 | 0.353 | 0.181 | CER 45.78% |
| fleurs_zh_04 | zh | zh | zh | 15.42 | 5202.1 | 216.3 | 5177.6 | 84 | 0.337 | 0.173 | CER 45.78% |
| fleurs_zh_05 | zh | auto | zh | 12.90 | 2367.9 | 175.0 | 2132.8 | 42 | 0.184 | 0.079 | CER 25.81% |
| fleurs_zh_05 | zh | zh | zh | 12.90 | 2277.9 | 202.3 | 2019.3 | 39 | 0.177 | 0.076 | CER 25.81% |
| fleurs_en_01 | en | auto | en | 10.56 | 1703.1 | 252.7 | 1525.6 | 26 | 0.161 | 0.057 | WER 5.26% |
| fleurs_en_01 | en | en | en | 10.56 | 1511.4 | 200.7 | 1247.9 | 23 | 0.143 | 0.050 | WER 5.26% |
| fleurs_en_02 | en | auto | en | 8.76 | 1901.2 | 216.2 | 1608.6 | 30 | 0.217 | 0.063 | WER 19.05% |
| fleurs_en_02 | en | en | en | 8.76 | 1583.8 | 228.9 | 1460.8 | 27 | 0.181 | 0.053 | WER 19.05% |
| fleurs_en_03 | en | auto | en | 11.46 | 2540.1 | 197.3 | 2319.1 | 43 | 0.222 | 0.085 | WER 18.18% |
| fleurs_en_03 | en | en | en | 11.46 | 2385.2 | 214.1 | 2165.1 | 40 | 0.208 | 0.080 | WER 18.18% |
| jfk_en | en | auto | en | 11.00 | 1763.1 | 221.9 | 1500.6 | 28 | 0.160 | 0.059 | WER 0.00% |
| jfk_en | en | en | en | 11.00 | 1562.8 | 194.4 | 1331.4 | 25 | 0.142 | 0.052 | WER 0.00% |
| cosyvoice_zh | zh | auto | zh | 3.48 | 1095.0 | 225.7 | 1028.5 | 18 | 0.315 | 0.036 | CER 7.14% |
| cosyvoice_zh | zh | zh | zh | 3.48 | 915.6 | 166.5 | 727.4 | 15 | 0.263 | 0.030 | CER 7.14% |
| mixed_zh_en | mixed | auto | zh | 14.83 | 1217.8 | 205.7 | 1044.5 | 18 | 0.082 | 0.041 | mixedCER 83.51% |
| mixed_zh_en | mixed | zh | zh | 14.83 | 930.6 | 212.7 | 795.2 | 14 | 0.063 | 0.031 | mixedCER 90.72% |
| mixed_zh_en | mixed | en | en | 14.83 | 1016.3 | 193.1 | 800.0 | 16 | 0.069 | 0.034 | mixedCER 82.47% |

### Transcripts

| Clip | Mode | Reference | Hypothesis |
|---|---|---|---|
| fleurs_zh_01 | auto | 这 并 不 是 告 别 这 是 一 个 篇 章 的 结 束 也 是 新 篇 章 的 开 始 | 这并不是告别这是一个偏胶的结束也是新偏胶的开束 |
| fleurs_zh_01 | zh | 这 并 不 是 告 别 这 是 一 个 篇 章 的 结 束 也 是 新 篇 章 的 开 始 | 这并不是告别这是一个偏胶的结束也是新偏胶的开束 |
| fleurs_zh_02 | auto | 钙 钾 等 元 素 属 于 金 属 银 和 金 等 元 素 当 然 也 是 金 属 | 該家等元素屬於金屬, 銀河金等元素當然也是金屬。 |
| fleurs_zh_02 | zh | 钙 钾 等 元 素 属 于 金 属 银 和 金 等 元 素 当 然 也 是 金 属 | 該家等元素屬於金屬, 銀河金等元素當然也是金屬。 |
| fleurs_zh_03 | auto | 桥 下 垂 直 净 空 15 米 该 项 目 于 2011 年 8 月 完 工 但 直 到 2017 年 3 月 才 开 始 通 车 | 喬下水值進空15米 該項目於21年8月完共但直到2017年3月才開始通知 |
| fleurs_zh_03 | zh | 桥 下 垂 直 净 空 15 米 该 项 目 于 2011 年 8 月 完 工 但 直 到 2017 年 3 月 才 开 始 通 车 | 喬下水值進空15米 該項目於21年8月完共但直到2017年3月才開始通知 |
| fleurs_zh_04 | auto | 适 当 使 用 博 客 可 以 使 学 生 变 得 更 善 于 分 析 和 进 行 思 辨 通 过 积 极 回 应 网 络 材 料 学 生 们 可 以 在 他 人 文 章 的 上 下 文 语 境 中 找 到 自 己 的 立 场 并 能 够 针 对 特 定 问 题 提 出 自 己 的 观 点 oravec 2002 | 事件使用不可可使學生變得更善於分析和靜音思變通過積極回憶往外材料學生們可以在他能文章的上下文語金融找到自己的立場並能夠針對特定問題提出自己的關鍵Work 2022 |
| fleurs_zh_04 | zh | 适 当 使 用 博 客 可 以 使 学 生 变 得 更 善 于 分 析 和 进 行 思 辨 通 过 积 极 回 应 网 络 材 料 学 生 们 可 以 在 他 人 文 章 的 上 下 文 语 境 中 找 到 自 己 的 立 场 并 能 够 针 对 特 定 问 题 提 出 自 己 的 观 点 oravec 2002 | 事件使用不可可使學生變得更善於分析和靜音思變通過積極回憶往外材料學生們可以在他能文章的上下文語金融找到自己的立場並能夠針對特定問題提出自己的關鍵Work 2022 |
| fleurs_zh_05 | auto | 科 学 家 们 可 以 得 出 结 论 暗 物 质 对 其 他 暗 物 质 的 影 响 方 式 与 普 通 物 质 相 同 | 科学部家门可以得出结论,二五十对其他二五十的影响方式与普通物质相同。 |
| fleurs_zh_05 | zh | 科 学 家 们 可 以 得 出 结 论 暗 物 质 对 其 他 暗 物 质 的 影 响 方 式 与 普 通 物 质 相 同 | 科学部家门可以得出结论,二五十对其他二五十的影响方式与普通物质相同。 |
| fleurs_en_01 | auto | however due to the slow communication channels styles in the west could lag behind by 25 to 30 year | However, due to the slow communication channels, styles in the West could lag behind by 25 to 30 years. |
| fleurs_en_01 | en | however due to the slow communication channels styles in the west could lag behind by 25 to 30 year | However, due to the slow communication channels, styles in the West could lag behind by 25 to 30 years. |
| fleurs_en_02 | auto | all nouns alongside the word sie for you always begin with a capital letter even in the middle of a sentence | All now is alongside the world's safe for you, always begin with a capital letter, even in the middle of a sentence. |
| fleurs_en_02 | en | all nouns alongside the word sie for you always begin with a capital letter even in the middle of a sentence | All now is alongside the world's safe for you, always begin with a capital letter, even in the middle of a sentence. |
| fleurs_en_03 | auto | to the north and within easy reach is the romantic and fascinating town of sintra and which was made famous to foreigners after a glowing account of its splendours recorded by lord byron | To the north and with an easy reach is a romantic and fascinating town of Sinatra, which was made famous. To foreigners after a glowing account of its splinters recorded by Lord Byron. |
| fleurs_en_03 | en | to the north and within easy reach is the romantic and fascinating town of sintra and which was made famous to foreigners after a glowing account of its splendours recorded by lord byron | To the north and with an easy reach is a romantic and fascinating town of Sinatra, which was made famous. To foreigners after a glowing account of its splinters recorded by Lord Byron. |
| jfk_en | auto | And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | And so my fellow Americans ask not what your country can do for you, ask what you can do for your country. |
| jfk_en | en | And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | And so my fellow Americans ask not what your country can do for you, ask what you can do for your country. |
| cosyvoice_zh | auto | 希望你以后能够做的比我还好呦。 | 希望你以后能够做的比我还好用 |
| cosyvoice_zh | zh | 希望你以后能够做的比我还好呦。 | 希望你以后能够做的比我还好用 |
| mixed_zh_en | auto | 希望你以后能够做的比我还好呦。 And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | If you want to do it, please give me a good opinion. |
| mixed_zh_en | zh | 希望你以后能够做的比我还好呦。 And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | 希望你以後能夠做答比我還好用 |
| mixed_zh_en | en | 希望你以后能够做的比我还好呦。 And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | If you want to know how to do this, please subscribe and like. |

- Auto mode Chinese CER: macro average 29.29%, corpus-level 34.93% (73/209); clips=6
- Auto mode English WER: macro average 10.62%, corpus-level 11.58% (11/95); clips=4

## Whisper-Base INT8 (LiteRT community)

- File: `.tools\models\whisper-base\whisper_base_30s_i8.tflite` — 77.01 MB (77012960 bytes); tokenizer 2480466 bytes
- Model load+allocate: 167.34 ms
- Process RSS: before 128.4 MB → after load 364.4 MB (+235.9 MB) → after benchmark 400.0 MB

| Clip | Lang | Mode | Detected | Dur (s) | Total best (ms) | Encode (ms) | Decode (ms) | Calls | RTF clip | RTF 30s | CER/WER |
|---|---|---|---|---:|---:|---:|---:|---:|---:|---:|---:|
| fleurs_zh_01 | zh | auto | zh | 10.38 | 3141.5 | 451.9 | 2649.9 | 26 | 0.303 | 0.105 | CER 39.13% |
| fleurs_zh_01 | zh | zh | zh | 10.38 | 2984.1 | 454.0 | 2492.6 | 23 | 0.287 | 0.100 | CER 39.13% |
| fleurs_zh_02 | zh | auto | zh | 8.28 | 3607.1 | 463.8 | 3072.7 | 32 | 0.436 | 0.120 | CER 42.86% |
| fleurs_zh_02 | zh | zh | zh | 8.28 | 3390.3 | 434.5 | 2913.3 | 29 | 0.409 | 0.113 | CER 42.86% |
| fleurs_zh_03 | zh | auto | zh | 13.86 | 4086.8 | 447.6 | 3582.9 | 38 | 0.295 | 0.136 | CER 27.03% |
| fleurs_zh_03 | zh | zh | zh | 13.86 | 3559.5 | 416.2 | 3091.9 | 35 | 0.257 | 0.119 | CER 27.03% |
| fleurs_zh_04 | zh | auto | zh | 15.42 | 8918.8 | 472.9 | 8300.0 | 88 | 0.578 | 0.297 | CER 20.48% |
| fleurs_zh_04 | zh | zh | zh | 15.42 | 8391.3 | 467.6 | 8158.2 | 85 | 0.544 | 0.280 | CER 20.48% |
| fleurs_zh_05 | zh | auto | zh | 12.90 | 3813.6 | 427.0 | 3332.1 | 37 | 0.296 | 0.127 | CER 45.16% |
| fleurs_zh_05 | zh | zh | zh | 12.90 | 3538.1 | 387.8 | 3098.4 | 34 | 0.274 | 0.118 | CER 45.16% |
| fleurs_en_01 | en | auto | en | 10.56 | 2809.6 | 424.0 | 2347.3 | 26 | 0.266 | 0.094 | WER 5.26% |
| fleurs_en_01 | en | en | en | 10.56 | 2644.4 | 462.7 | 2147.1 | 23 | 0.250 | 0.088 | WER 5.26% |
| fleurs_en_02 | en | auto | en | 8.76 | 2999.0 | 479.5 | 2593.1 | 26 | 0.342 | 0.100 | WER 9.52% |
| fleurs_en_02 | en | en | en | 8.76 | 2787.4 | 450.7 | 2301.3 | 23 | 0.318 | 0.093 | WER 9.52% |
| fleurs_en_03 | en | auto | en | 11.46 | 5577.9 | 557.4 | 5263.3 | 42 | 0.487 | 0.186 | WER 12.12% |
| fleurs_en_03 | en | en | en | 11.46 | 4515.7 | 496.8 | 4414.8 | 39 | 0.394 | 0.150 | WER 12.12% |
| jfk_en | en | auto | en | 11.00 | 3524.2 | 469.2 | 3127.0 | 29 | 0.320 | 0.117 | WER 0.00% |
| jfk_en | en | en | en | 11.00 | 2929.2 | 452.6 | 2538.4 | 26 | 0.266 | 0.098 | WER 0.00% |
| cosyvoice_zh | zh | auto | zh | 3.48 | 2408.7 | 418.0 | 1960.3 | 20 | 0.692 | 0.080 | CER 14.29% |
| cosyvoice_zh | zh | zh | zh | 3.48 | 1860.6 | 429.1 | 1608.8 | 17 | 0.535 | 0.062 | CER 14.29% |
| mixed_zh_en | mixed | auto | zh | 14.83 | 1579.9 | 417.9 | 1207.4 | 13 | 0.106 | 0.053 | mixedCER 86.60% |
| mixed_zh_en | mixed | zh | zh | 14.83 | 1735.0 | 468.4 | 1245.7 | 15 | 0.117 | 0.058 | mixedCER 86.60% |
| mixed_zh_en | mixed | en | en | 14.83 | 2731.6 | 390.5 | 2303.0 | 26 | 0.184 | 0.091 | mixedCER 14.43% |

### Transcripts

| Clip | Mode | Reference | Hypothesis |
|---|---|---|---|
| fleurs_zh_01 | auto | 这 并 不 是 告 别 这 是 一 个 篇 章 的 结 束 也 是 新 篇 章 的 开 始 | 這並不是告別這是一個偏章的結束也是新偏章的開始 |
| fleurs_zh_01 | zh | 这 并 不 是 告 别 这 是 一 个 篇 章 的 结 束 也 是 新 篇 章 的 开 始 | 這並不是告別這是一個偏章的結束也是新偏章的開始 |
| fleurs_zh_02 | auto | 钙 钾 等 元 素 属 于 金 属 银 和 金 等 元 素 当 然 也 是 金 属 | 蓋夾等元素屬於金屬,銀合金等元素,當然也是金屬。 |
| fleurs_zh_02 | zh | 钙 钾 等 元 素 属 于 金 属 银 和 金 等 元 素 当 然 也 是 金 属 | 蓋夾等元素屬於金屬,銀合金等元素,當然也是金屬。 |
| fleurs_zh_03 | auto | 桥 下 垂 直 净 空 15 米 该 项 目 于 2011 年 8 月 完 工 但 直 到 2017 年 3 月 才 开 始 通 车 | 悄悄垂直進空15米該項目於2021年8月完工但直到2011年3月才開始通車 |
| fleurs_zh_03 | zh | 桥 下 垂 直 净 空 15 米 该 项 目 于 2011 年 8 月 完 工 但 直 到 2017 年 3 月 才 开 始 通 车 | 悄悄垂直進空15米該項目於2021年8月完工但直到2011年3月才開始通車 |
| fleurs_zh_04 | auto | 适 当 使 用 博 客 可 以 使 学 生 变 得 更 善 于 分 析 和 进 行 思 辨 通 过 积 极 回 应 网 络 材 料 学 生 们 可 以 在 他 人 文 章 的 上 下 文 语 境 中 找 到 自 己 的 立 场 并 能 够 针 对 特 定 问 题 提 出 自 己 的 观 点 oravec 2002 | 事长使用博客可以使学生变得更善于分析和进行识别通过机机回忆往外材料学生们可以在他人的文章的上下文与今中找到自己的立场并能够针对特定问题提出自己的观点work2002 |
| fleurs_zh_04 | zh | 适 当 使 用 博 客 可 以 使 学 生 变 得 更 善 于 分 析 和 进 行 思 辨 通 过 积 极 回 应 网 络 材 料 学 生 们 可 以 在 他 人 文 章 的 上 下 文 语 境 中 找 到 自 己 的 立 场 并 能 够 针 对 特 定 问 题 提 出 自 己 的 观 点 oravec 2002 | 事长使用博客可以使学生变得更善于分析和进行识别通过机机回忆往外材料学生们可以在他人的文章的上下文与今中找到自己的立场并能够针对特定问题提出自己的观点work2002 |
| fleurs_zh_05 | auto | 科 学 家 们 可 以 得 出 结 论 暗 物 质 对 其 他 暗 物 质 的 影 响 方 式 与 普 通 物 质 相 同 | 科學家們可以得出結論,按務制對其他按務制的影響方式與普通物質相同。 |
| fleurs_zh_05 | zh | 科 学 家 们 可 以 得 出 结 论 暗 物 质 对 其 他 暗 物 质 的 影 响 方 式 与 普 通 物 质 相 同 | 科學家們可以得出結論,按務制對其他按務制的影響方式與普通物質相同。 |
| fleurs_en_01 | auto | however due to the slow communication channels styles in the west could lag behind by 25 to 30 year | However, due to the slow communication channels, styles in the West could lag behind by 25 to 30 years. |
| fleurs_en_01 | en | however due to the slow communication channels styles in the west could lag behind by 25 to 30 year | However, due to the slow communication channels, styles in the West could lag behind by 25 to 30 years. |
| fleurs_en_02 | auto | all nouns alongside the word sie for you always begin with a capital letter even in the middle of a sentence | All nouns alongside the world say for you always begin with a capital letter even in the middle of a sentence. |
| fleurs_en_02 | en | all nouns alongside the word sie for you always begin with a capital letter even in the middle of a sentence | All nouns alongside the world say for you always begin with a capital letter even in the middle of a sentence. |
| fleurs_en_03 | auto | to the north and within easy reach is the romantic and fascinating town of sintra and which was made famous to foreigners after a glowing account of its splendours recorded by lord byron | To the north and within easy reach is a romantic and fascinating town of Sinatra, which was made famous, to foreigners after a glowing account of its splendorous recorded by Lord Byron. |
| fleurs_en_03 | en | to the north and within easy reach is the romantic and fascinating town of sintra and which was made famous to foreigners after a glowing account of its splendours recorded by lord byron | To the north and within easy reach is a romantic and fascinating town of Sinatra, which was made famous, to foreigners after a glowing account of its splendorous recorded by Lord Byron. |
| jfk_en | auto | And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. |
| jfk_en | en | And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. |
| cosyvoice_zh | auto | 希望你以后能够做的比我还好呦。 | 希臘你以后能够做的比我还好用 |
| cosyvoice_zh | zh | 希望你以后能够做的比我还好呦。 | 希臘你以后能够做的比我还好用 |
| mixed_zh_en | auto | 希望你以后能够做的比我还好呦。 And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | I hope you can do better than me. |
| mixed_zh_en | zh | 希望你以后能够做的比我还好呦。 And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | 希望你以后能够做的比我还好用 |
| mixed_zh_en | en | 希望你以后能够做的比我还好呦。 And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. | And so my fellow Americans, ask not what your country can do for you, ask what you can do for your country. |

- Auto mode Chinese CER: macro average 31.49%, corpus-level 29.19% (61/209); clips=6
- Auto mode English WER: macro average 6.73%, corpus-level 7.37% (7/95); clips=4

