# Phase 12 · 跨窗重复 token 修复（流式拼装去重）

> 状态：2026-12-19 完成并验证。修复长期记录的“中文流式跨窗重复”（如“金金属”“利利用”）；**未更换模型/技术路线**，仅在 `SenseVoiceTranscriptAssembler` 的提交边界增加重复 token 判定。

## 1. 问题定位

`Phase12DuplicateDiagnosticAndroidTest` 在真实 Android 引擎上逐窗口打印 6 段 FLEURS 中文片段（`zh_01…zh_06`）的 confirmed/partial，定位到重复发生在**窗口提交边界**：

| 片段 | 基线结果 | 现象 |
|---|---|---|
| `zh_02` | `…当然也是金金属。`（参考 `…当然也是金属。`） | 第 8 个窗口把“金”提交，final 窗口又提交一次“金” |
| `zh_05` | `…得到有效利利用时…`（参考 `…得到有效利用时…`） | 第 6 个窗口提交“利”，final 窗口再次提交“利” |

逐 tick 日志（节选 `zh_02`）：

```
audioMs=7000 win=7 confirmed=[钙钾等元素属于金属，银和金等元素，] partial=[当然也是金属。]
audioMs=8000 win=8 confirmed=[钙钾等元素属于金属，银和金等元素，当然也是金] partial=[属。]
FINAL=[钙钾等元素属于金属，银和金等元素，当然也是金金属。]
```

原因：SenseVoice 对重叠音频重新解码，同一 token 在相邻窗口的时间戳有漂移；边界 token 在上一窗口已提交后，下一窗口把它排到 commit cutoff 之后，于是被再次追加。

## 2. 修复

`SenseVoiceTranscriptAssembler.commitRange`：对本次候选 token 的前缀做边界去重——若候选 `text` 与已提交最后一个 token 相同，且 `candidate.startSec - lastCommitted.endSec <= 0.2s`，视为同一 token 的重复重排，丢弃；更远时间出现的同文本 token 仍保留（正常重复语气/叠词）。

- 常量 `BOUNDARY_DUPLICATE_TOLERANCE_SEC = 0.2`。
- 仅影响提交阶段；窗口解码、partial 展示、最终窗口逻辑不变。
- 新增 JVM 测试 2 个（`boundaryDuplicateToken_isDroppedWhenNextWindowReemitsIt`、`sameTokenWellPastBoundary_isKept`），JVM 总数 **96/96**。
- 新增仪器诊断 `Phase12DuplicateDiagnosticAndroidTest`（逐窗口日志；非精度门禁）。

## 3. 验证结果（AVD `memento_api36`，Android 16/API 36/x86_64，真实模型）

### 3.1 逐窗口诊断（`Phase12DuplicateDiagnosticAndroidTest`）

- 基线：`OK (1 test)，26.976 s`；`zh_02` 出现“金金属”，`zh_05` 出现“利利用”。
- 修复后：`OK (1 test)，25.182 s`；
  - `zh_02` FINAL = `钙钾等元素属于金属，银和金等元素，当然也是金属。`（重复消失）
  - `zh_05` FINAL = `当所有可用的资源在一个组织的职能部门之间得到有效利用时，创造力和独创性就会发生。`（与参考一致）
  - `zh_01/03/04/06` 与修复前一致。

### 3.2 回归（修复后）

| 测试 | 结果 |
|---|---|
| `Phase8CorpusAndroidTest`（90 片段） | **OK (1 test)，375.89 s** |
| — zh base（30） | CER **6.41%**（修复前 7.60%） |
| — en base（20） | WER **10.68%**（修复前 11.96%） |
| — zh speed（6） | CER **10.10%**（前 12.99%） |
| — en speed（4） | WER **6.34%**（前 8.12%） |
| — zh noise（6） | CER **10.01%**（前 10.01%） |
| — en noise（4） | WER **14.08%**（前 18.23%） |
| — constructed mixed20 | CER **6.67%** / WER **13.31%**（前 8.25% / 14.62%） |
| `Phase9CodeSwitchAndroidTest`（SEAME 20） | **OK，64.016 s**；整体 CER **33.43%**、中文 CER 41.55%、英文 WER 61.63%（前 33.59/41.76/61.63），17/20 同时输出中英文 |
| `Phase9RealNoiseAndroidTest`（40） | **OK，135.302 s**；zh10dB CER **10.22%**、en10dB WER **13.19%**、zh5dB 12.77%、en5dB 18.27%（前 11.45/13.84/13.79/18.61） |
| JVM 单元测试 | **96/96** |
| Lint | **0 errors / 8 warnings** |

- 中文/英文基础集与噪声/语速/构造 mixed 均有改善，说明边界去重确实消除了跨窗重复 token；自然句内中英混说仍不可用（英文 WER 61.63% 基本不变），未改变模型能力结论。
- Release 重新构建：285,584,338 bytes，SHA-256 `2a0c750e11b5418726b9518d9b71ae0f82e872505952a6f567c63d7a936a0f24`（debug key）。

## 4. 仍未关闭

- 物理 ARM64 真机/真人直接麦克风演示；真实耗电/发热/低内存设备；P95 ≤ 500ms 首字延迟（Phase 11 早期首窗默认关闭，实时约 0.81–0.97s）；自然句内中英混说不可用（模型限制）；Release debug-key 本地签名；SenseVoice 许可证复核；`MementoRecordingUiAndroidTest` 与其他 Compose 测试同进程 idling 超时（单独通过）。
- Release 已重建（流式拼装修复）：**285,584,338 bytes**，SHA-256 `2a0c750e11b5418726b9518d9b71ae0f82e872505952a6f567c63d7a936a0f24`（仍为 debug key 本地验收签名）。

## 5. 复现

```bash
./scripts/build.sh :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest
adb -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5556 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.performance.Phase12DuplicateDiagnosticAndroidTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.accuracy.Phase8CorpusAndroidTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5556 logcat -d -s Phase12Dup
```
