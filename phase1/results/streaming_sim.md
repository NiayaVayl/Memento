# Simulated chunked streaming (Phase 1)

- Generated: 2026-12-15T20:35:06+0800
- Audio clips: mixed_zh_en.wav, fleurs_zh_05.wav
- Stride: 1.0 s; each tick transcribes the trailing window of up to the engine's max chunk window.
- None of these models is natively streaming. 'output_time_s' = window availability + measured compute time on this host CPU (assumes the device keeps up and processes ticks in order).

## SenseVoice-Small Q8 · mixed_zh_en.wav

- Engine: SenseVoice-Small Q8 (bucketed CTC); max window 3.7 s; audio 14.83 s; windows 15
- Total compute: 3056.8 ms; streaming RTF: 0.2061; compute slack: 11773.2 ms
- First non-empty partial: at window end 1.0 s, compute 189.32 ms, output_time_s=1.189, text='希望你以后。'

| Start (s) | End (s) | Avail (s) | Compute (ms) | Output at (s) | Lang | Text |
|---:|---:|---:|---:|---:|---|---|
| 0.0 | 1.0 | 1.0 | 189.32 | 1.189 | zh | 希望你以后。 |
| 0.0 | 2.0 | 2.0 | 204.99 | 2.205 | zh | 希望你以后能够做到。 |
| 0.0 | 3.0 | 3.0 | 203.19 | 3.203 | zh | 希望你以后能够做的比我还好。 |
| 0.3 | 4.0 | 4.0 | 197.28 | 4.197 | zh | 希望你以后能够做的比我还好哟。 |
| 1.3 | 5.0 | 5.0 | 189.78 | 5.19 | zh | 能够做的比我还好哟and. |
| 2.3 | 6.0 | 6.0 | 209.34 | 6.209 | en | 我还my fellow. |
| 3.3 | 7.0 | 7.0 | 250.81 | 7.251 | en | And so my fellow Americans. |
| 4.3 | 8.0 | 8.0 | 230.66 | 8.231 | en | And so my fellow Americans ask. |
| 5.3 | 9.0 | 9.0 | 217.07 | 9.217 | en | Americans ask not. |
| 6.3 | 10.0 | 10.0 | 194.62 | 10.195 | en | Ask not what you country. |
| 7.3 | 11.0 | 11.0 | 195.6 | 11.196 | en | Ask not what your country can do for you. |
| 8.3 | 12.0 | 12.0 | 186.51 | 12.187 | en | What your country can do for you. |
| 9.3 | 13.0 | 13.0 | 207.92 | 13.208 | en | What your country can do for you, ask what you. |
| 10.3 | 14.0 | 14.0 | 184.61 | 14.185 | en | Can for you ask what you can do for your. |
| 11.13 | 14.83 | 14.83 | 195.12 | 15.025 | en | Ask what you can do for your country. |

## SenseVoice-Small Q8 · fleurs_zh_05.wav

- Engine: SenseVoice-Small Q8 (bucketed CTC); max window 3.7 s; audio 12.9 s; windows 13
- Total compute: 2626.1 ms; streaming RTF: 0.2036; compute slack: 10273.9 ms
- First non-empty partial: at window end 1.0 s, compute 193.15 ms, output_time_s=1.193, text='.'

| Start (s) | End (s) | Avail (s) | Compute (ms) | Output at (s) | Lang | Text |
|---:|---:|---:|---:|---:|---|---|
| 0.0 | 1.0 | 1.0 | 193.15 | 1.193 | en | . |
| 0.0 | 2.0 | 2.0 | 193.65 | 2.194 | en | . |
| 0.0 | 3.0 | 3.0 | 247.88 | 3.248 | zh | 科学。 |
| 0.3 | 4.0 | 4.0 | 194.18 | 4.194 | zh | 科学作家们可以得。 |
| 1.3 | 5.0 | 5.0 | 191.73 | 5.192 | zh | 科学作家们可以得出结论。 |
| 2.3 | 6.0 | 6.0 | 193.45 | 6.193 | zh | 科学作家们可以得出结论，暗物指对其。 |
| 3.3 | 7.0 | 7.0 | 207.35 | 7.207 | zh | 他们可以得出结论，暗物质对其他暗物质的影响。 |
| 4.3 | 8.0 | 8.0 | 200.93 | 8.201 | zh | 结论，暗物质对其他暗物质的影响方式与。 |
| 5.3 | 9.0 | 9.0 | 182.83 | 9.183 | zh | 是对其他暗物质的影响方式与普通物质相同。 |
| 6.3 | 10.0 | 10.0 | 209.91 | 10.21 | zh | 氮物质的影响方式与普通物质相同。 |
| 7.3 | 11.0 | 11.0 | 227.77 | 11.228 | zh | 方式与普通物质相同。 |
| 8.3 | 12.0 | 12.0 | 191.6 | 12.192 | zh | 物质相同。 |
| 9.2 | 12.9 | 12.9 | 191.7 | 13.092 | en | Could. |

## whisper-tiny · mixed_zh_en.wav

- Engine: Whisper (30 s window, non-streaming); max window 5.0 s; audio 14.83 s; windows 15
- Total compute: 13753.0 ms; streaming RTF: 0.9274; compute slack: 1077.0 ms
- First non-empty partial: at window end 1.0 s, compute 695.53 ms, output_time_s=1.696, text='希望你以后'

| Start (s) | End (s) | Avail (s) | Compute (ms) | Output at (s) | Lang | Text |
|---:|---:|---:|---:|---:|---|---|
| 0.0 | 1.0 | 1.0 | 695.53 | 1.696 | zh | 希望你以后 |
| 0.0 | 2.0 | 2.0 | 916.99 | 2.917 | zh | 希望你以後能夠做答 |
| 0.0 | 3.0 | 3.0 | 1203.88 | 4.204 | zh | 希望你以后能够做的比我还好 |
| 0.0 | 4.0 | 4.0 | 1192.07 | 5.192 | zh | 希望你以后能够做的比我还好用 |
| 0.0 | 5.0 | 5.0 | 1134.2 | 6.134 | zh | 希望你以后能够做的比我还好用 |
| 1.0 | 6.0 | 6.0 | 894.88 | 6.895 | zh | 能夠做答 比我還好用 |
| 2.0 | 7.0 | 7.0 | 655.69 | 7.656 | zh | 比我还好呀 |
| 3.0 | 8.0 | 8.0 | 734.96 | 8.735 | en | And so my fellow Americans ask not |
| 4.0 | 9.0 | 9.0 | 899.49 | 9.899 | en | And so my fellow Americans, ask not! |
| 5.0 | 10.0 | 10.0 | 908.19 | 10.908 | en | fellow Americans. Ask not what you are |
| 6.0 | 11.0 | 11.0 | 925.66 | 11.926 | en | as not what your country can do for you. |
| 7.0 | 12.0 | 12.0 | 907.71 | 12.908 | en | Ask not what your country can do for you. |
| 8.0 | 13.0 | 13.0 | 289.08 | 13.289 | None |  |
| 9.0 | 14.0 | 14.0 | 1210.93 | 15.211 | en | What your country can do for you ask what you can do for your country? |
| 9.83 | 14.83 | 14.83 | 1183.79 | 16.014 | en | One pre can do for you ask what you can do for your country. |

## whisper-base · mixed_zh_en.wav

- Engine: Whisper (30 s window, non-streaming); max window 5.0 s; audio 14.83 s; windows 15
- Total compute: 26812.2 ms; streaming RTF: 1.808; compute slack: -11982.2 ms
- First non-empty partial: at window end 1.0 s, compute 1224.64 ms, output_time_s=2.225, text='希老女也好'

| Start (s) | End (s) | Avail (s) | Compute (ms) | Output at (s) | Lang | Text |
|---:|---:|---:|---:|---:|---|---|
| 0.0 | 1.0 | 1.0 | 1224.64 | 2.225 | zh | 希老女也好 |
| 0.0 | 2.0 | 2.0 | 1347.74 | 3.348 | zh | 希望你以後能夠做的 |
| 0.0 | 3.0 | 3.0 | 1834.35 | 4.834 | zh | 希望你以后能够做的比我还好 |
| 0.0 | 4.0 | 4.0 | 2122.95 | 6.123 | zh | 希臘你以后能够做的比我还好用 |
| 0.0 | 5.0 | 5.0 | 1936.15 | 6.936 | zh | 希望你以后能够做的比我还好用 |
| 1.0 | 6.0 | 6.0 | 1522.87 | 7.523 | zh | 能夠做的比我還好用 |
| 2.0 | 7.0 | 7.0 | 1137.65 | 8.138 | zh | 比我還好用 |
| 3.0 | 8.0 | 8.0 | 1306.23 | 9.306 | en | And so my fellow Americans ask not |
| 4.0 | 9.0 | 9.0 | 1426.84 | 10.427 | en | And so my fellow Americans asked not |
| 5.0 | 10.0 | 10.0 | 1754.22 | 11.754 | en | fellow Americans. Ask not what you are comfortable |
| 6.0 | 11.0 | 11.0 | 1913.27 | 12.913 | en | ask not what your country can do for you |
| 7.0 | 12.0 | 12.0 | 1983.29 | 13.983 | en | Ask not what your country can do for you. |
| 8.0 | 13.0 | 13.0 | 2173.91 | 15.174 | en | What your country can do for you, ask what you |
| 9.0 | 14.0 | 14.0 | 2595.22 | 16.595 | en | what your country can do for you, ask what you can do for your country. |
| 9.83 | 14.83 | 14.83 | 2532.91 | 17.363 | en | country can do for you, ask what you can do for your country. |

