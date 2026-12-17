# Phase 8 · 最终验收补测（固定语料扩展、主机麦克风与线程探测）

> 状态：2026-12-17 本环境可执行的验收补测完成。**最终验收仍未关闭**：物理 ARM64 真机、真实环境噪声、自然句内中英混说、真实耗电与可直接验收的真实麦克风语音演示仍缺。

## 1. 本阶段新增

- **更大的真实语料**：通过 `phase8/fetch_fleurs_corpus.py` 从 hf-mirror 流式读取 Google FLEURS 测试集，选取 2–11s 的 **30 段中文 + 20 段英文**真实录音（CC-BY-4.0），统一转换为 16 kHz 单声道 PCM16 并做 0.9 峰值归一化（Phase 1 约定），放入 `app/src/androidTest/assets/phase8/`（仅测试 APK，不进入 release APK）。
- **`Phase8CorpusAndroidTest`**：在真实 Android 引擎上评估 30 中文 + 20 英文基础集、10 个语速派生、10 个白噪声派生、20 个构造中英连续段，共 **90 个片段**。
- **`EngineThreadTuningAndroidTest`**（诊断）：分别用 LiteRT 1/2/4 线程做初始化 + 30s 真实音频推理，比较 PSS/Native/RTF。
- **主机麦克风试验**：以 `-allow-host-audio` 启动模拟器（无 `-no-audio`），在主机播放真实 WAV，经模拟器的真实麦克风采集链路进入 Memento；验证了真实音频输入路径，但识别文本质量不可接受（见 §4）。
- 新增截图 `docs/screenshots/phase8-host-mic-live.png`。
- 无生产代码变更；Release 1.0.0 产物与 Phase 7 相同（未重新构建）。

## 2. 扩大语料后的精度结果

环境：AVD `memento_api36`，Android 16/API 36/x86_64，真实 bundled SenseVoice，生产流式引擎默认配置（auto，3.7s 窗/1s 步进/0.7s guard）。测试：`Phase8CorpusAndroidTest`，**OK (1 test)，263.192 s**，init 1,648 ms，init PSS 1,354,440 KB。

| 组 | 片段数 | 结果 |
|---|---:|---|
| 中文基础（30 段 FLEURS，2–11s） | 30 | 宏平均 CER **7.60%** |
| 英文基础（20 段 FLEURS，2–11s） | 20 | 宏平均 WER **11.96%** |
| 中文语速派生（0.85×/1.15×，3 段源） | 6 | CER **12.99%** |
| 英文语速派生（0.85×/1.15×，2 段源） | 4 | WER **8.12%** |
| 中文白噪声派生（10dB/5dB，3 段源） | 6 | CER **10.01%** |
| 英文白噪声派生（10dB/5dB，2 段源） | 4 | WER **18.23%** |
| 构造中英连续段（中文+0.35s 静音+英文） | 20 | CER 8.25% / WER 14.62% |
| 合计 | **90** | 首次非空输出全部位于音频时间 1,000 ms；RTF 0.247–0.360 |

- 30 中文/20 英文基础集使 Phase 7 的 6/4 段样本扩展到了与计划建议数量一致；中文 CER 7.60% 与 Phase 7（7.21%）接近，英文 WER 11.96% 高于 Phase 7（5.21%），说明小样本英文结果偏乐观。
- 语速/噪声组从新的 30/20 集中取最短的 3 中文 + 2 英文作为源片段；噪声为确定性高斯白噪声合成，不是真实环境噪声；语速为线性重采样合成。
- **20 个 mixed 是真实录音的顺序拼接，不是自然句内中英混说**。测试证明当前引擎能处理“整句中文 + 整句英文”的连续段（WER 14.62%），但仍不覆盖同一句内的自然语码转换；Phase 1/7 已记录该模型风险未被解决。
- 候选门槛：中文基础 CER ≤20%、英文基础 WER ≤30%、派生 CER/WER ≤50%，测试通过；这些是回归门槛，不是“达标即优秀”的承诺。

## 3. 线程数探测（诊断）

`EngineThreadTuningAndroidTest`，每次单独强制停止 App 后运行，30s 真实音频，单次测量（存在波动）：

| LiteRT 线程数 | 初始化 | PSS（初始化后/会话后） | Native（初始化后） | RTF | 会话 wall |
|---:|---:|---:|---:|---:|---:|
| 1 | 1,937 ms | 1,338,900 / 1,348,210 KB | 1,022,989,312 B | 0.2545 | 8,336 ms |
| 2 | 1,421 ms | 1,315,561 / 1,307,831 KB | 1,022,988,560 B | 0.1885 | 6,158 ms |
| 4 | 715 ms | 1,348,415 / 1,356,283 KB | 1,022,998,688 B | 0.2469 | 7,866 ms |

结论：**减少线程数没有带来有意义的 PSS/Native 降低**（1.32–1.35GB 之间，Native 始终约 1.02GB）；主要内存来自模型/推理运行时。关闭引擎后 PSS 均可回落到约 191–194MB。未据此改动生产默认 4 线程；内存风险保留并如实记录。该探测是单次样本，不应当作 ARM64 真机性能结论。

## 4. 主机麦克风试验（真实输入链路，质量不验收）

模拟器参数（不放 `-no-audio`，额外 `-allow-host-audio`）；主机通过 `System.Media.SoundPlayer` / `ffplay` 播放 `phase1/audio/*.wav`，Android 端使用真实麦克风采集 + 真实引擎 + release/debug UI。结果：

| 主机播放 | 录到的文本（最终） | 结论 |
|---|---|---|
| cosyvoice + fleurs_zh_01 + fleurs_en_01（连续） | `我机号合作做的比我还还好哟was a big.` | 有语音相关片段，但错误/截断明显 |
| 仅 cosyvoice（默认音量） | `我号会落的衣果할요.` | 无法验收 |
| 仅 cosyvoice（ffplay 最大音量） | `我come朋6.` | 无法验收 |

- 这证明 Android 端的真实 AudioRecord/权限/引擎/自动保存链路能收到真实的声学麦克风输入（主机播放→主机麦克风→模拟器），而不是完全静音；但当前台机声卡/麦克风回采链路的回声、音量与路由不可控，**文本质量远低于直接 PCM 输入**，不能据此宣称真实语音准确率通过。
- 台机默认音频端点、音量与麦克风回采路径未做系统级修改；最终验收仍应在物理 ARM64 手机上由真人直接对麦克风说话完成。截图见 `docs/screenshots/phase8-host-mic-live.png`。

## 5. 当前最终验收缺口

- 真实物理 ARM64 手机（真实麦克风直接说话）未验收；主机音频回采只证明了“音频能进来”，识别质量不可用。
- 自然中英句内混说未测且已知模型限制；20 个 mixed 仅为连续段拼接。
- 真实环境噪声未用；10 个噪声组为白噪声合成。语速组也为合成派生。
- 真实耗电、发热、蓝牙/有线耳机、来电/音频焦点、低内存设备 OOM 风险未验证。
- 首次输出仍约 1s（未达 P95 ≤500ms）；PSS 约 1.2–1.35GB；Release APK 使用 debug key 本地签名；SenseVoice 许可证仍需发布前复核。

## 6. 复现

```bash
# 拉取 30 中文 + 20 英文 FLEURS test 片段（streaming，仅取前 N 个 2–11s 片段）
python phase8/fetch_fleurs_corpus.py --zh 30 --en 20

./scripts/build.sh :app:assembleDebugAndroidTest
adb -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5556 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

# 90 片段精度评测（约 4.4 分钟）
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.accuracy.Phase8CorpusAndroidTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5556 logcat -d -s Phase8Corpus

# 线程探针（每次传入 threads 并先 force-stop）
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.performance.EngineThreadTuningAndroidTest -e threads 2 \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
```

测试音频来源：Google FLEURS `cmn_hans_cn` / `en_us` test split（CC-BY-4.0，Conneau et al., 2022, arXiv:2205.12446）；仅测试使用，署名见 `app/src/androidTest/assets/phase8/SOURCES.md` 与 `phase1/audio/SOURCES.md`。
