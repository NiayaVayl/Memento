# Phase 3 · SenseVoice 本地流式识别引擎

本目录是 Phase 3 的验证资料。产品实现位于 `app/src/main/java/com/memento/speech/`；结论与实测记录见 [`docs/MODEL_INTEGRATION.md`](../docs/MODEL_INTEGRATION.md)、[`docs/MODEL_REPORT.md`](../docs/MODEL_REPORT.md) 与 [`docs/TEST_REPORT.md`](../docs/TEST_REPORT.md)。

**结论**：Android 端真实 SenseVoice TFLite 推理、Kotlin 端全特征管线、窗口调度、partial/final 文本合并、异常保留已确认文本和多段会话均已实现并通过验证。两条真实中文片段的端到端结果与 Phase 1 桌面参考一致（归一化 CER 0%）。**尚未接线到 `AudioRecorder`/录音页**（按计划留给 Phase 4–6 的 UI/集成工作）。

## 组件

| 包 / 文件 | 职责 |
|---|---|
| `speech/preprocessing/KaldiFbank.kt` | 纯 Kotlin 的 Kaldi fbank：16 kHz、25/10 ms、Hamming、80 mel bins（20–8000 Hz）、dither 0、snip_edges、DC removal、预加重 0.97、512 点 FFT、power spectrum、ln → log fbank；复刻 Phase 1 所用 `kaldi_native_fbank 1.24.0` 的**实际**默认行为（`is_librosa=false`：经典 Kaldi mel 尺度 `1127·ln(1+f/700)`、无 Slaney 归一化、FFT bin 0..255） |
| `speech/preprocessing/SenseVoiceFrontend.kt` | 官方 LFR(7,6) 拼接 + CMVN；`CmvnJsonParser` 解析 `cmvn.json` |
| `speech/decoder/SenseVoiceDecoder.kt` | 解析 `tokens.txt`；对 `[1, LFR+4, 25055]` 的每行 argmax 做 CTC 去重/去 blank、过滤特殊 token、语言标签识别、富文本清理（▁→空格、去除 `<|...|>`、CJK 空格合并）；产出带 60 ms 时间戳的 token |
| `speech/inference/SenseVoiceModelRunner.kt` | 模型推理接口；`TfliteSenseVoiceModelRunner` 使用 LiteRT `Interpreter.runSignature`，按帧数选 `sv_63/125/250/500`，复用输入/输出 buffer，并做行级 argmax |
| `speech/engine/AsrEngine*.kt` | 统一 `AsrEngine` 接口、状态/错误、`RecognitionResult(confirmedText, partialText, isFinal)`、性能统计 |
| `speech/engine/SenseVoiceTranscriptAssembler.kt` | 滑窗稳定前缀合并：只在窗口滑动后提交具有右上下文保护的 token；confirmed 前缀不回改，partial 为最新窗口未提交后缀；`finishSession` 补齐最终窗口/间隙 |
| `speech/engine/SenseVoiceStreamingEngine.kt` | 1 s tick × 3.7 s 尾部窗口调度、token 时间对齐、partial/final StateFlow、异常恢复、生命周期与性能统计 |
| `speech/model/SenseVoiceAndroidRuntime.kt` | 从 APK `assets/asr/` 安装模型到 app 内部存储（257 MB 文件复制一次）、读取 tokens/cmvn、构造引擎；缺模型时返回 `ModelUnavailableException` |
| `phase3/make_fixtures.py` | 生成特征对齐与设备端 E2E 测试夹具 |

## 流式策略

SenseVoice 没有跨窗状态，是 3.8/7.5/15/30 s 分桶 CTC 模型。本实现采用：

1. 持续累积归一化 PCM（AudioRecord 的 16 kHz 单声道 float32）。
2. 每 1 s 对尾部最多 3.7 s 音频运行一次 `sv_63`（窗口最多 62 个 LFR 帧）。
3. CTC token 的时间 = 窗口起点 + `(speechRowIndex × 60 ms)`，换算为会话绝对时间。
4. 当窗口已进入滑动阶段（end > 3.7 s）时，从**前一个窗口**提交 `开始时间 ≤ 前窗结束 − 0.7 s` 的 token；这保证提交区域至少 0.7 s 右上下文，且相邻 tick 的提交区间连续、不重复。
5. `confirmedText` 是已提交 token 的渲染；`partialText` 是最新窗口在最后提交截止时间之后的 token 渲染；`text` 按标题/中文标点规则拼接。
6. `finishSession` 用最后一个尾部窗口（或复用最后一个常规窗口）补齐余下内容；异常时只返回已确认文本并允许下一次 `startSession` 恢复。

已知取舍：

- 窗口级（约 1 s tick）而不是 token 级原生流式；每个 tick 的结果会随后续窗口修正；
- 提交前缀比最新窗口延迟约 1.7 s（1 s tick + 0.7 s 右上下文保护）；
- 标点可能因窗口拼接与 Phase 1 完整片段结果略有差异（例如 FLEURS zh_01 的最终文本在归一化 CER 为 0 的情况下少了一个逗号）；
- 中英混合仍受单窗单语言的模型限制；
- 会话音频完整保存在内存中（16 kHz float32 ≈ 64 KB/s，10 分钟约 38 MB）；后续可在不改变时间戳语义的前提下改为滚动缓冲；
- 没有 VAD：静音也会按 tick 推理（本阶段接受；可用于 Phase 7 优化）。

## 模型打包与许可

- `app/build.gradle.kts` 的 `syncAsrAssets`（Sync 任务）把 `.tools/models/sensevoice-small/` 的 `sensevoice_small_q8.tflite`、`tokens.txt`、`cmvn.json` 复制到 `app/build/generated/asrAssets/asr/`，并作为生成 assets 打进 APK；`preBuild` 依赖该任务。
- 模型文件不入库。构建前运行 `python phase1/fetch_models.py`；模型哈希/许可见 [`phase1/models/README.md`](../phase1/models/README.md)。
- 带模型 debug APK 约 **298 MB**（`app-debug.apk`，模型 257 MB 未压缩存储）；未拉取模型时 Sync 任务不复制 asset，APK 不含模型，运行时引擎返回 `MODEL_UNAVAILABLE`（可在 Phase 5 UI 中提示）。
- 运行时依赖：`com.google.ai.edge.litert:litert:2.1.6`（`implementation`；2.4.x 的 Kotlin 元数据与项目 Kotlin 2.2.21 编译器不兼容）。
- **上游 `FunAudioLLM/SenseVoiceSmall` 使用自定义 FunASR MODEL_LICENSE；发布前仍需许可证复核**（详见 MODEL_REPORT §7/§9）。

## 验证与复现

桌面特征对齐（JVM 单测，无需 Android）：

```bash
PYTHONPATH=.tools/py python phase3/make_fixtures.py   # 重新生成夹具（已提交）
./scripts/build.sh --no-daemon :app:testDebugUnitTest --tests 'com.memento.speech.*'
```

实测（2026-12-16）：

- 对 `cosyvoice_zh.wav`（55,680 samples，346 fbank 帧，58 LFR 帧）：
  - fbank 与 Phase 1 Python/kaldi-native-fbank 参考的最大绝对误差 **1.94e-4**（阈值 5e-4；27,680 个值）；
  - LFR+CMVN 最大绝对误差 **2.79e-5**（阈值 1e-3）。
- JVM 单测共 **51/51** 通过（Phase 3 新增 23 个：KaldiFbank 5、Decoder 6、TranscriptAssembler 6、StreamingEngine 6）。
- 真实模型设备端测试（AVD `memento_api36`，Android 16 / API 36 / x86_64，4 线程 LiteRT）：

```bash
# 构建前先确保模型已下载并打包
python phase1/fetch_models.py
./scripts/build.sh --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest
adb -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5556 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.speech.engine.SenseVoiceEngineAndroidTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
```

实测 `OK (1 test)，11.349 s`，日志（`Phase3Engine`）：

| 片段 | 最终文本（已归一化验证 CER=0） | 窗口数 / 音频 | 特征耗时 | 推理耗时 | RTF | 增量更新 |
|---|---|---:|---:|---:|---:|---:|
| cosyvoice_zh（3.48 s，单次会话） | “希望你以后能够做的比我还好哟。” | 4 / 3,480 ms | 142 ms | 1,392 ms | 0.4408 | 125 次非空 partial/confirmed 更新 |
| fleurs_zh_01（10.38 s，第二次会话） | “这并不是告别这是一个篇章的结束，也是新篇章的开始。” | 11 / 10,380 ms | 348 ms | 3,548 ms | 0.3753 | 470 次 |

- 测试把模型从目标 APK assets 复制到目标 app 的内部存储（同一进程身份；生产默认目录为 `files/asr`，测试用 `files/asr-test-model`），验证了真实模型加载、真实 `sv_63` 推理、两段连续会话、结果/性能状态重置和资源释放。
- 统计不含模型复制/加载与音频 I/O；模拟器 x86_64 数据不代表 ARM64 真机。

## 已知限制 / 下一步

- 尚未实现 `AudioRecorder` → `SenseVoiceStreamingEngine` 的自动化会话接线、录音页 ViewModel 与权限 UI（Phase 5/6）；目前通过测试音频分块驱动引擎。
- 未在物理设备上测 ARM64 性能、峰值内存、功耗与长时间会话；未做 VAD、滚动音频缓冲和窗口级并行优化。
- 完整仪器套件的导航用例仍有 Phase 1/2 记录的模拟器 `ActivityScenario`/ANR 稳定性问题；本阶段真实模型测试单独运行通过，未重跑导航大联跑。
- `SenseVoice` 上游许可证仍需发布前确认；当前阶段未新增网络权限或云端依赖。
