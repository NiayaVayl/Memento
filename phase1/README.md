# Phase 1 · ASR 模型验证（桌面 + Android 兼容性）

本目录是 Memento Phase 1 的可复现实验交付物。**结论与选型建议见 [`docs/MODEL_REPORT.md`](../docs/MODEL_REPORT.md)**；模型文件获取见 [`models/README.md`](models/README.md)；测试音频来源见 [`audio/SOURCES.md`](audio/SOURCES.md)。

> 重要：这些脚本是**验证工具**，不是产品集成。生产 App 目前仍只包含 Phase 0 首页/导航；`src/androidTest` 中的 LiteRT 兼容性测试是测试期依赖，不进入正式功能。所有测试音频均为真实人声录音；中英混合片段是两段真实录音的拼接，不是自然语码转换（见 SOURCES）。

## 目录

| 文件 / 目录 | 作用 |
|---|---|
| `fetch_models.py` | 下载并 SHA-256 校验 Whisper-Tiny/Base、SenseVoice-Small（可选 Whisper-Small）模型 |
| `models/README.md` | 模型来源、哈希、许可证与手动下载 URL；仅调研候选的说明 |
| `whisper_tflite.py` | Whisper-Tiny/Base LiteRT 推理核心：16k 重采样、80-bin Whisper log-mel、`encode`/`decode` 贪心解码、BPE detokenize |
| `sensevoice_tflite.py` | SenseVoice-Small Q8 LiteRT 推理核心：kaldi-native-fbank、LFR(7,6)、CMVN、CTC 贪心解码、tokens 还原 |
| `benchmark.py` | Whisper-Tiny/Base 在 11 个真实片段的自动/指定语言评测（结果 `results/benchmark.*`） |
| `benchmark_sensevoice.py` | SenseVoice-Small 同集评测（结果 `results/sensevoice_benchmark.*`） |
| `benchmark_whisper_small.py` | Whisper-Small（DocWolle，可选对照）4 段 smoke 评测；繁转简后评分（结果 `results/whisper_small_smoke.*`） |
| `streaming_sim.py` | 非流式模型的“分窗模拟流式”：1s tick、尾部窗口、首字延迟与 RTF（结果 `results/streaming_sim.*`） |
| `make_android_vectors.py` | 生成 Android 兼容性测试用的小向量（特征/梅尔 + 期望 token），输出 `android_vectors/` |
| `android_vectors/` | 4 个小文件（合计约 1.1 MB），供 `Phase1TfliteCompatTest` 使用 |
| `audio/` | 11 个测试 WAV + `manifest.json` + `SOURCES.md` |
| `results/` | 实测 JSON / Markdown：精度、时延、RTF、内存、逐窗口流式模拟 |
| `android/push_vectors.sh` | 把模型与向量推送到**指定**模拟器/设备的 App 外部文件目录 |

## 复现步骤

依赖：Python 3.12（Windows x64 验证）、`phase1/requirements.txt`。本机将依赖装在项目内 `.tools/py`，所以命令里带 `PYTHONPATH=.tools/py`；在普通虚拟环境中安装依赖后可去掉该前缀。

```bash
# 1) 获取模型（约 375 MB；可选 --with-whisper-small 再加 ~250 MB）
python phase1/fetch_models.py

# 2) 桌面端精度 / 性能评测（真实人声：5 中文 + 4 英文 + 1 构造混合）
PYTHONPATH=.tools/py python phase1/benchmark.py --models tiny base --threads 4 --repeats 2
PYTHONPATH=.tools/py python phase1/benchmark_sensevoice.py

# 可选：Whisper-Small（DocWolle）4 段 smoke（先运行 fetch_models.py --with-whisper-small）
PYTHONPATH=.tools/py python phase1/benchmark_whisper_small.py

# 3) 分窗模拟流式：1s tick、SenseVoice 3.7s 尾部窗口、Whisper 5s 尾部窗口
PYTHONPATH=.tools/py python phase1/streaming_sim.py

# 4) 重新生成 Android 兼容性向量（可选）
PYTHONPATH=.tools/py python phase1/make_android_vectors.py
```

> 模型评测使用 4 线程 XNNPACK、本机 CPU；结果不是手机性能。Whisper 测试模型始终处理 30 s 窗口（短音频零填充），SenseVoice 按 LFR 长度选择 `sv_63/125/250/500` 桶。详细数字见 `results/*.md`。

## Android 兼容性实测

`Phase1TfliteCompatTest`（`app/src/androidTest/java/com/memento/app/asr/`）使用 **LiteRT Android 2.1.6**（`com.google.ai.edge.litert:litert`；Phase 1 时仅 androidTest，Phase 3 起已提升为正式 `implementation` 依赖）在 Android 16 / API 36 x86_64 AVD 上加载真实模型，并用与桌面 LiteRT Python 2.4.1 完全相同的特征与 token 期望值做对照：

- SenseVoice-Small Q8 `sv_63`：加载 4,579 ms，推理 **564 ms**，19 个 CTC token 与桌面完全一致；
- Whisper-Tiny INT8 `encode` + 贪心 `decode`：加载 302 ms，encode 485 ms，decode 2,374 ms（24 个 token），与桌面完全一致；
- 结果：`OK (3 tests)`，8.5 s（含文件存在性守卫）。

步骤（**必须显式指定 `ANDROID_SERIAL`**，adb 上可能同时连接其他设备）：

```bash
export JAVA_HOME="D:/path/to/jdk-21"
./scripts/build.sh --no-daemon :app:assembleDebug :app:assembleDebugAndroidTest
adb -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5556 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5556 shell am start -W -n com.memento.app/.MainActivity   # 创建 App 外部文件目录
ANDROID_SERIAL=emulator-5556 bash phase1/android/push_vectors.sh
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.app.asr.Phase1TfliteCompatTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
```

> 文件必须直接放在 App 专属外部目录根（`/sdcard/Android/data/com.memento.app/files/`），不要在 shell 里新建子目录：API 36 上 shell 创建的子目录保留 shell 专属遍历权限，App 无法读取。`push_vectors.sh` 已按此处理，并已修复测试 APK 与模型文件读取。
>
> 为什么要用 LiteRT 2.1.6？2.4.x 的 Kotlin 元数据版本（2.4）高于项目 Kotlin 2.2.21 编译器可读范围；2.1.6 是该路线中与项目编译器兼容、且满足 SenseVoice “LiteRT >= 2.1.6” 要求的最新版本。Phase 1 时该依赖仅在 `androidTest`；Phase 3 起已成为正式 `implementation` 依赖。

## 关键实测摘要（详见 `docs/MODEL_REPORT.md`）

| 模型 | 大小 | 中文 CER（6 片段，宏平均） | 英文 WER（4 片段，宏平均） | 流式 | 本机 RTF / 分窗流式 RTF | Android |
|---|---:|---:|---:|---|---|---|
| Whisper-Tiny INT8 | 41.1 MB | 29.29% | 10.62% | 非原生，分窗 | 0.12–0.35 / 0.927（5s 窗 1s tick） | ✅ 真机式互操作测试通过（token 一致） |
| Whisper-Base INT8 | 77.0 MB | 31.49% | 6.73% | 非原生，分窗 | 0.29–0.69 / 1.808（同上，追不上实时） | 未单独测（同架构） |
| **SenseVoice-Small Q8** | **257.4 MB** | **3.13%** | **5.77%** | 非原生，3.8s 桶分窗 | **0.036–0.078 / 0.206（3.7s 窗 1s tick）** | ✅ 互操作测试通过（token 一致；sv_63 推理 0.56s） |
| Whisper-Small（DocWolle，初步） | 248.7 MB | 仅 smoke（如 FLEURS zh_01 经繁转简约 8.7%） | 仅 smoke（JFK 0 WER） | 非原生 | 约 3.3–3.7 s/片段 | 未测 |

**结论速览**：SenseVoice-Small Q8 在中文/英文准确率与速度上明显优于 Whisper-Tiny/Base，且已通过 Android LiteRT Interpreter 的 token 级一致性验证；但它**不是原生流式模型**（分窗模拟 RTF 0.206、首段文本约 1.19s 出现），**单窗口内中英混合会只转写一种语言**，且**许可证需确认**。因此 Phase 1 的选型建议与风险决策见 `docs/MODEL_REPORT.md`。项目负责人已于 2026-12-15 确认方案 A（SenseVoice-Small Q8），Phase 2 音频采集与 Phase 3 正式引擎集成均已完成（见 `phase3/README.md` 与 `docs/MODEL_INTEGRATION.md`）；不得擅自以 ONNX/云端/系统识别替代。
