# Phase 6 · 模块集成与离线端到端验证

> 状态：已完成（2026-12-17）。本阶段把 AudioRecord、ASR Engine、ViewModel、Compose、自动保存与 Room 的真实链路连起来，并用真实模型在飞行模式下验证；同时补齐异常中断自动收尾。

## 1. 本阶段新增/变更

- `RecordingViewModel`：
  - 新增可注入 `engineFactory` / `recorderFactory`（生产默认仍为 `SenseVoiceAndroidRuntime.createEngine` 与 `AudioRecorder.android`），为端到端测试提供唯一接缝；识别仍由真实 SenseVoice 模型执行，绝不伪造文本。
  - 观察 `AudioRecorder.state`：读取失败、权限中途撤销等错误会触发中断收尾；采集循环即使在 `start()` 刚返回、状态尚在 `Preparing` 时失败，也会在进入 `Recording` 后重新检查并处理。
  - 观察 ASR 引擎错误：窗口推理失败后自动请求结束，保留已确认文字；`finishSession` 后保存。
  - 中断收尾若存在已确认文字则保存便签；完全无确认文字则进入 Error 态且不创建空便签（避免假功能感）。
- 集成测试：
  - `app/src/androidTest/java/com/memento/integration/RecordingPipelineAndroidTest.kt`（7 个用例）
  - `app/src/androidTest/java/com/memento/app/MementoRecordingUiAndroidTest.kt`（1 个用例）
  - `app/src/androidTest/assets/phase6/`：英文 FLEURS 夹具与期望文本。

## 2. 测试链路

`RecordingPipelineAndroidTest` 的唯一测试替身是 `AudioInput`：它把录制好的 16 kHz PCM16 WAV 分块喂给生产 `AudioRecorder`（生命周期/分块/RMS/回调保持生产实现）。其余全部是真实生产代码：

```text
RecordingViewModel -> AudioRecorder -> onChunk -> 顺序 processor -> SenseVoiceStreamingEngine
  -> NoteAutoSaver -> Room NoteRepository -> Home/History/Search Flow
```

`MementoRecordingUiAndroidTest` 进一步用真实 `MainActivity`、真实 `AudioRecord`、真实模型、生产 ViewModel 与 Room，走完 UI：麦克风 → 权限 → “正在聆听” → 停止 → NoteDetail。

## 3. 用例与结果（2026-12-17，AVD `memento_api36`，Android 16/API 36/x86_64）

| 用例 | 结果 |
|---|---|
| `recordedChineseClip_runsThroughViewModelEngineAutoSaveAndRoomFlows` | 通过；CosyVoice 中文片段 CER **0.0**，时长 3480 ms，1 条便签，Home/History/Search Flow 均可查到 |
| `recordedEnglishClip_runsThroughProductionPipeline` | 通过；FLEURS `fleurs_en_01` WER **5.26%**，时长 10560 ms |
| `audioReadFailure_recoversConfirmedTextIntoNoteInsteadOfLosingIt` | 通过；音频源结尾返回 -1，自动保存中文结果（CER 0.0） |
| `engineFailure_midSession_finalizesConfirmedTextAndDoesNotLoseIt` | 通过；模拟引擎失败，自动 `finishSession` 并保存“已确认的恢复文字” |
| `modelUnavailable_isReportedWithoutCreatingANote` | 通过；ModelUnavailable 错误态、不创建便签、不启动录音器 |
| `realAudioRecord_productionRecorderPathRecordsAndSavesNote` | 通过；真实 `AudioRecord` 3 秒近静音输入，保存 1 条便签（模拟器无宿主语音，真实模型输出“。”等单字/标点） |
| `appDoesNotRequestInternetPermission_offlineByConstruction` | 通过；无 `INTERNET` 权限 |
| `MementoRecordingUiAndroidTest` | 通过；真实 `MainActivity` 录音 → 自动保存 → NoteDetail |

离线验证：模拟器开启飞行模式后（`adb shell settings get global airplane_mode_on` = `1`）运行上述 7 个管线用例与 1 个 UI 用例，全部通过；结束后关闭飞行模式。这证明本地模型、音频管线、Room 与 UI 不依赖网络。

最终回归（离线）实测：
- `RecordingPipelineAndroidTest`：**OK (7 tests)，19.762 s**
- `MementoRecordingUiAndroidTest`：**OK (1 test)，9.83 s**

## 4. 复现命令

前置：已通过 `python phase1/fetch_models.py` 拉取模型并构建/安装带模型的 debug APK 与 test APK。

```bash
adb -s emulator-5556 shell cmd connectivity airplane-mode enable
adb -s emulator-5556 shell settings get global airplane_mode_on   # 期望 1

adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.integration.RecordingPipelineAndroidTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner

adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.app.MementoRecordingUiAndroidTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner

adb -s emulator-5556 shell cmd connectivity airplane-mode disable
```

测试音频来源：
- 中文 `phase3/cosyvoice_zh.wav`（FunAudioLLM/CosyVoice 公开样例；仅内部验证，不随产品分发）。
- 英文 `phase6/fleurs_en_01.wav`：Google FLEURS `en_us` test split，speaker 1904，CC-BY-4.0（Conneau et al., 2022, arXiv:2205.12446）；仅测试使用，署名同 `phase1/audio/SOURCES.md`。

## 5. 未完成 / 风险（移交 Phase 7）

- 模拟器无宿主音频输入，上述“真实录音”路径在当前环境只证明硬件抽象与链路可用，语音内容质量由真实 WAV 夹具经真实模型验证；物理 ARM64 设备上的真实麦克风中文/英文/中英混合演示尚未验收。
- 中文只测一段、英文只测一段真实 WAV；不构成大规模准确率结论；Phase 7 按 30 中文/20 英文/20 混合/语速/噪声集评测。
- 长时间录音（5 分钟以上）、CPU、内存、耗电、耳机/蓝牙/来电/音频焦点等未验证。
- 原始音频保存未启用；SenseVoice 上游许可证发布前需复核。
- 完整导航+音频+引擎+Room 联合仪器套件仍未在一次进程中整体运行；Phase 6 已分别运行并全部通过。
