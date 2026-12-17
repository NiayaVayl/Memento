# Phase 9 · 自然中英混说（SEAME）与真实环境噪声评估

> 状态：2026-12-17 本环境完成。无生产代码改动；属 Phase 7/8 未关闭验收项的定向补测。**最终验收仍未关闭**：无物理 ARM64 真机、无真人直接麦克风演示、无真实耗电/低内存设备验证、SenseVoice 许可证未复核。

## 1. 本阶段解决的两个缺口

Phase 8 的 20 个 mixed 只是"整句中文 + 静音 + 整句英文"的真实录音拼接，10 个噪声是高斯白噪声。本阶段补：

1. **自然句内中英混说**：从 SEAME（Mandarin-English code-switching, Lyu et al. Interspeech 2010）的 dev split（`AudioLLMs/seame_dev_man`，hf-mirror parquet）中筛选出 **20 段句内自然混说**真实录音（2–8s，转写同时含中文与英文），16 kHz PCM16 峰值归一化 0.9；脚本 [phase9/fetch_seame.py](fetch_seame.py)。
2. **真实环境噪声**：从 `Willy030125/ambient_noise_audio`（CC license 标注；人群环境录音）取 **6 段真实 ambient crowd noise**（5s，0.25 峰值），脚本 [phase9/fetch_noise.py](fetch_noise.py)；与 Phase 8 的 10 中文 + 10 英文 FLEURS 真实录音按 10 dB / 5 dB SNR 混合（噪声循环铺满语音）。

两组资产仅进入 test APK（`assets/phase9/`，约 4.4MB），不进入 release APK；release 1.0.0 未变化。

## 2. 自然中英混说结果（`Phase9CodeSwitchAndroidTest`）

环境：AVD `memento_api36`，Android 16/API 36/x86_64，真实 bundled SenseVoice，生产流式引擎默认配置（auto，3.7s 窗/1s 步进/0.7s guard）。测试：**OK (1 test)，62.445 s**。

| 指标 | 结果 |
|---|---:|
| 片段数（SEAME dev 句内混说） | 20 |
| 中文部分 CER | **41.76%** |
| 英文部分 WER（清洗后参考） | **61.63%** |
| 整体 CER（全字母数字） | **33.59%** |
| 同时出现中英文的片段 | **17 / 20** |
| 语言检测为 zh / en | 15 / 2（其余 3 为 yue） |
| 平均 RTF | 0.4859 |

结论（与 Phase 1 的模型风险一致）：
- SenseVoice-Small 是"单窗只选一种语言"的非原生流式模型；面对自然句内混说时，中文部分基本能转写，但英文词经常被音译/丢弃/变成无意义字母串。示例：
  - `cs_02`: 参考 "美国 的 那个 apple 公司 哪里 你知道 [吗] 卖 那个 iphone [lah] itouch 那个" → 识别 "美国的那个apple公司，然后那你知道吗？卖那个iphone呢，i touchuch那个。"（iPhone/Apple 正确，iTouch 拼写损坏）
  - `cs_06`: 参考 "is he more on 就是 more on 那个 theoretical [呢] 还是 more on practical 的 你的 project" → 识别 "你是more on就是more on那个theoretical呢，还是more on practical呢你的。"（多数英文词保留，个别替换）
  - `cs_08`: 参考 "我们 on 呢 after that 你要留下来继续做你要翻正个 project 吗？还是你要选择回去" → 识别 "我们on呢after that你要留下来继续做你要翻正个projectject吗？还是你要选择回去。"（"project" 重复拼成 "projectject"）
  - `cs_01`: 识别几乎全中文，英文 "okay" 变成 "O"；`cs_04`: "bak-kut-teh" → "巴骨得啦"。
- 17/20 片段仍同时输出中英文（说明模型并非完全丢弃英文）；但字/词错误率非常高（整体 CER 33.6%、英文 WER 61.6%）。因此**自然句内中英混说在 SenseVoice-Small 上不可用**，属于 Phase 1/7 记录的已知模型限制，本阶段首次用真实自然混说语料量化，未更换技术路线。
- 标注清洗说明：SEAME `answer` 含填充词标注 (em)/(ppb)、方括号标注 [lah]/[啊] 与 # 标记，评估前移除；参考文本保留原大小写以外的字母数字用于 CER/WER。

## 3. 真实环境噪声结果（`Phase9RealNoiseAndroidTest`）

20 段真实录音（10 中文 + 10 英文，Phase 8 FLEURS）与 6 段真实 crowd noise 混合：

| 条件 | 片段数 | 结果 |
|---|---:|---|
| 中文 + 真实噪声 10 dB | 10 | CER **11.45%** |
| 英文 + 真实噪声 10 dB | 10 | WER **13.84%** |
| 中文 + 真实噪声 5 dB | 10 | CER **13.79%** |
| 英文 + 真实噪声 5 dB | 10 | WER **18.61%** |
| 合计 | 40 | 平均 RTF 0.2797 |

- 测试：**OK (1 test)，95.694 s**。噪声为真实录制的 crowd/ambient 环境，循环铺满语音时长并按 SNR 缩放噪声电平。
- 对比 Phase 8 的白噪声：真实噪声下 CER/WER 与白噪声接近或略有利（白噪声 10dB 时 zh CER 10.01%、en WER 18.23%），说明模型对平稳白噪声更敏感，真实人群噪声下未出现崩溃性下降；但 5dB 时准确率仍明显下降（zh CER 13.79%、en WER 18.61%）。
- 与无噪 FLEURS 基础集（zh CER 7.60%、en WER 11.96%）相比：10dB 真实噪声使 zh CER 从 7.60→11.45、en WER 11.96→13.84。

## 4. 当前仍未关闭的最终验收缺口

- 物理 ARM64 真机（真实模型加载时间、RTF、PSS 1.2–1.35GB 内存压力、5 分钟以上连续录音、发热与真实耗电）未测。
- 真人直接对麦克风说话的中文/英文/中英混合演示尚未完成；Phase 8 的主机回采转录质量不可接受。
- 自然句内中英混说**不可用**（本次量化：整体 CER 33.6%、英文 WER 61.6%）——这是模型能力限制，不是测试缺口；需在最终报告中明确说明。
- 真实耗电、蓝牙/有线耳机、来电、音频焦点、低内存设备 OOM 风险未验证。
- 首次输出约 1s（未达 P95 ≤500ms）；Release APK 使用 debug key 本地签名；SenseVoice 上游许可证需发布前法务复核。

## 5. 复现

```bash
export PYTHONPATH=.tools/py
python phase9/fetch_seame.py --count 20      # 需要 pyarrow 与网络访问 hf-mirror
python phase9/fetch_noise.py

./scripts/build.sh :app:assembleDebugAndroidTest
adb -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5556 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk

# 自然句内中英混说（20 段，约 1 分钟）
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.accuracy.Phase9CodeSwitchAndroidTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
# 真实环境噪声（40 段，约 1.5 分钟）
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.accuracy.Phase9RealNoiseAndroidTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
# 结果：adb -s emulator-5556 logcat -d -s Phase9CodeSwitch / Phase9RealNoise
```

资产来源与许可：SEAME dev（`AudioLLMs/seame_dev_man`，Lyu et al. 2010；研究用途，再分发前需核对条款）；ambient noise（`Willy030125/ambient_noise_audio`，card license `cc`，来源清单见其 README）；FLEURS（`google/fleurs`，CC-BY-4.0）。均只用于测试。
