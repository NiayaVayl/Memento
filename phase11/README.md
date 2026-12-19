# Phase 11 · 首字输出延迟优化诊断（早期首窗）

> 状态：2026-12-19 完成诊断与默认关闭的配置扩展；**P95 ≤ 500 ms 目标仍未达成**。本阶段新增的 `earlyFirstWindowMs` 默认值为 `0`（不改变生产行为），仅作为已验证可选优化与实验开关记录；是否启用需产品/性能决策，未在真机验证前不应默认打开。

## 1. 背景

Phase 7/8/9 一直记录：首次非空输出位于音频时间 1000 ms，未达工程目标 P95 ≤ 500 ms。原因是 SenseVoice-Small 非原生流式，当前默认 `stride=1000 ms`、`window=3700 ms`、`rightContextGuard=700 ms`：第一个窗口只能等到 1 s 才解码。

本阶段验证：**在 500 ms 时增加一个短"首窗"（provisional first window），只影响首个 partial，之后仍回到 1000 ms 步进网格**，是否能提前显示文字，同时不改变稳态/最终转写。

## 2. 实现（默认关闭）

- `AsrEngineConfig.earlyFirstWindowMs: Int = 0`：可选早期首窗长度；必须 ≥0、< stride、对应整样本数。`earlyFirstWindowSamples` 派生。
- `SenseVoiceStreamingEngine`：当 `earlyFirstWindowMs > 0` 时，`nextWindowEndSample` 从 `earlyFirstWindowSamples` 开始；第一个窗口后立刻回到 `strideSamples` 网格（`1s, 2s, ...`），因此后续窗口、提交逻辑与最终转写与基线完全一致。
- 默认 `0` 保持现有生产行为（首个窗口仍在 1 s）；**生产 `RecordingViewModel` 未改动**，没有默认启用该优化。
- 新增 JVM 测试（`SenseVoiceStreamingEngineTest` 2 个）：`earlyFirstWindow_onlyAddsProvisionalFirstTick_andKeepsFinalTranscript`（早期配置在 0.8 s 已有 1 个窗口、基线为 0；最终转写一致）、`earlyFirstWindow_zeroIsDefault_andInvalidValuesAreRejected`（默认 0、500→8000 samples、1000/负数拒绝）。JVM 总数 **94/94**。

## 3. 诊断结果（`Phase11FirstOutputLatencyAndroidTest`）

环境：AVD `memento_api36`，Android 16/API 36/x86_64，真实 bundled SenseVoice，auto；6 段 FLEURS（3 zh + 3 en，phase8 资产）。

### 3.1 加速喂入（只测引擎下限）

`measureEarlyFirstWindowLatencyAndTranscriptStability`：**OK (1 test)，93.639 s**。

| 早期首窗 | 首次非空音频时间 | 首次墙钟（6 段排序） | 最终 zh CER / en WER | RTF | 窗口数 |
|---|---|---:|---|---:|---|
| 0 ms（默认） | 全部 1000 ms | 301–441 ms | 0.1150 / 0.0937 | 0.3834 | 11/9/8/11/9/6 |
| 500 ms | 全部 500 ms | 307–409 ms | 0.1150 / 0.0937 | 0.4182 | +1 |
| 800 ms | 全部 800 ms | 284–463 ms | 0.1150 / 0.0937 | 0.4254 | +1 |
| 900 ms | 全部 900 ms | 329–434 ms | 0.1150 / 0.0937 | 0.4227 | +1 |

- 最终转写与基线一致：500/600 ms 的 `STABILITY sameText=true`（12 段对比）；800/900 ms 的最终文本亦与基线逐段一致（6 段）。
- 早期首窗的 partial 很短/不稳定（500 ms：`Okay.`/`Yeah.`/`.`；800 ms：`The cabbbage.` 等），不是有意义的整句；随后被正式窗口覆盖。因此它只能改善"有字出现"的时间，不能提升首窗内容质量。

### 3.2 真实实时节奏（按 AudioRecord 20 ms 节拍喂入）

`measureRealTimePacedFirstOutputLatency`：**OK (1 test)，110.712 s**。

| 配置 | 首次非空音频时间 | 首次墙钟延迟（6 段排序） | 首次文本 |
|---|---:|---|---|
| 默认 0 ms | 1000 ms | **1269–1427 ms** | `Yeah.` / `Okay.` / `S.` / `Yeah.` / `お.` / `The cabage juice.` |
| 早期 500 ms | 500 ms | **814–970 ms** | `Okay.` / `Okay.` / `.` / `Yeah.` / `.` / `They.` |

- 真实节奏下默认配置首字实际延迟约 **1.27–1.43 s**（1 s 音频 + 约 0.27–0.43 s 推理）；500 ms 早期首窗可降到 **0.81–0.97 s**，但**仍未达到 P95 ≤ 500 ms**（仅约 8–10% 样本接近 500 ms 边界）。
- 这说明：仅调整首窗只能把延迟从 ~1.3 s 降到 ~0.9 s；要达到 500 ms 需要更激进的步进/窗口策略或模型级改动，本阶段未擅自改变技术路线。
- 早期首窗增加约 1 个窗口的推理（RTF 约 0.38→0.42，+10–12%），长会话成本影响需真机评估。

## 4. 结论与未关闭项

- 已验证：`earlyFirstWindowMs=500` 不改变最终转写、能把首字墙钟延迟从约 1.27–1.43 s 降到约 0.81–0.97 s；默认保持关闭。
- **P95 ≤ 500 ms 目标仍未达成**；若产品接受 ~0.9 s 首字，可在真机验证后考虑开启该配置；否则需要更激进参数/模型变更（需产品确认，未擅自替换）。
- 仍未关闭：物理 ARM64 真机、真人直接麦克风演示、真实耗电/发热/低内存、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核；`MementoRecordingUiAndroidTest` 与其他 Compose 测试同进程 idling 超时（单独通过）。
- 验证：JVM **94/94**；联合回归 **31/31**（70.74 s）；Lint 0 errors / 8 warnings；Debug/Test APK 重新构建（Release 未因默认关闭的配置扩展而重建，仍为 Phase 10 产物）。

## 5. 复现

```bash
./scripts/build.sh :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest
adb -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5556 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.performance.Phase11FirstOutputLatencyAndroidTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5556 logcat -d -s Phase11Latency
```
