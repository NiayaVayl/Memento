# Phase 10 · 可选原始录音保存（WAV）与最终验收收尾

> 状态：2026-12-19 完成开发、单测/仪器测试与 Release 重新构建。**本轮关闭的是"可选原始录音保存 / `audioPath` 物理链路未启用"这一项实现缺口**；仍未关闭：物理 ARM64 真机、真人直接对麦克风演示、真实耗电/低内存设备、首次输出约 1s、Release debug-key 签名、SenseVoice 许可证复核，以及已量化的自然句内中英混说不可用（模型限制）。

## 1. 功能实现

- **设置开关**：设置 → 录音 → «保存原始录音»（`save_audio`，默认**关闭**），点击切换并立即持久化到 `memento_settings` SharedPreferences；下一段录音生效。
- **WAV 写入**（`speech/audio/PcmWavWriter.kt`，纯 Kotlin + java.io）：
  - 每次录音写入 `filesDir/audio/recording_<ts>.wav`（App 私有目录，同一 `AUDIO_DIRECTORY`）。
  - 16 kHz / 单声道 / PCM16，标准 44 字节 RIFF/WAVE 头；每块 20ms 音频从 `AudioRecorder.onChunk` 同步追加写入。
  - 每 1.5 s 自动保存 tick 调用 `flushHeader()` 回写 RIFF/data 长度，因此进程中途被杀时残留的 WAV 仍可播放（`am force-stop` 场景）。
  - 写入失败不会中断录音/识别，只在录音页显示可见的"原始录音写入失败"错误提示（`audioWarning`），并放弃该段音频文件。
- **与便签绑定**：
  - 周期保存（`saveProgress`）与最终保存（`finish`）携带 `audioPath`；`NoteAutoSaver` 已支持保留已有 `audioPath`。
  - 保存失败且可"重试保存"时保留已 finalize 的 WAV，重试成功后便签仍指向同一文件。
  - 异常中断但已确认文字时，保存的文字与 WAV 一并入库；完全没有确认文字的中断会话不创建空便签，并删除其部分 WAV。
- **便签详情播放**：当便签有 `audioPath` 且文件存在时，详情页在保存状态下方显示「原始录音 · WAV · 16 kHz」卡片与「播放录音 / 停止播放」按钮；用系统 `MediaPlayer` 真实播放该私有 WAV，播完/出错/离开页面时释放；文件缺失或损坏时 Toast 提示"无法播放原始录音"。
- **删除与孤儿清理**：
  - 删除便签（含设置页"删除全部便签"逐条删除）沿用 `NoteRepositoryImpl.deleteNote` 的受管目录清理：仅删除 canonical 路径位于 `filesDir/audio` 内的音频，目录外文件不动。
  - 新增 `CleanupOrphanAudioUseCase`：每次新录音开始且开关开启时，清理 `filesDir/audio` 中未被任何便签引用的孤立 WAV（例如强杀后遗留），不影响被引用的文件、子目录与目录外文件。
- **测试接缝**：`RecordingViewModel` 新增可注入 `audioDirectory`（生产为 `dataContainer.audioDirectory` = `filesDir/audio`）；无其他生产行为变化。新增 JVM 单测 `PcmWavWriterTest`（3）、`CleanupOrphanAudioUseCaseTest`（3）；仪器测试：
  - `MementoUiFlowTest` 新增 1 个：真实 UI 设置开关持久化、详情显示原始录音、播放/停止、删除便签同时删除 WAV。
  - `RecordingPipelineAndroidTest` 新增 5 个：开关开启写出可播放 WAV 且删除时清理、开关关闭不写 WAV/不存 `audioPath`、中断恢复保留文字与 WAV 且下次会话清理孤儿、无确认文字中断删除部分 WAV 不建便签、保存失败重试保留同一 WAV。
  - `MementoUiFlowTest` / `RecordingPipelineAndroidTest` 的共享偏好访问改用 `targetContext` 并在 `@After` 重置开关，避免测试交叉影响。

## 2. 验证结果（AVD `memento_api36`，Android 16/API 36/x86_64）

| 检查 | 结果 |
|---|---|
| JVM 单元测试 | **92/92 通过**（新增 6） |
| `NoteDatabaseAndroidTest` | 9/9 |
| `MementoUiFlowTest` | **4/4**（含设置开关/详情录音卡片/播放/删除清理） |
| `RecordingPipelineAndroidTest` | **12/12**（含 5 个音频保存用例；测试耗时 77.376 s） |
| `MementoRecordingUiAndroidTest` | 1/1 |
| `SenseVoiceEngineAndroidTest` | 1/1 |
| `AudioRecorderAndroidTest` | 1/1（需授权麦克风） |
| `MementoNavigationTest` | 6/6（撤销 `RECORD_AUDIO`） |
| Android Lint | **0 errors / 8 warnings**（7 条依赖更新提示 + 既有 `ObsoleteSdkInt`） |

真实设备/模拟器手动验证：
- 调试包：设置开启 → 麦克风真实录音 19.4 s → 详情显示原始录音行，点击「播放录音」变为「停止播放」（`MediaPlayerService` 创建了播放器），DB 记录 `audioPath=/data/user/0/com.memento.app/files/audio/recording_1797666815808.wav`、文件 620,588 字节；`file` 工具识别为 `WAV audio, LE, 16-bit, mono, 16000 Hz, PCM`；删除便签后 WAV 与 DB 行均被清除。
- Release 包（1.0.0，R8）：安装启动正常；开启 «保存原始录音» 后真实录音 13 s → 详情显示原始录音行并可播放，无崩溃/类缺失；关闭时录音不产生 WAV。
- 截图：`docs/screenshots/phase10-settings-save-audio.png`、`phase10-note-audio-detail.png`、`phase10-note-audio-playing.png`、`phase10-release-audio-detail.png`、`phase10-release-settings.png`。

## 3. 产物

| 项 | 值 |
|---|---|
| Release APK（重新构建） | 大小/哈希见 `docs/TEST_REPORT.md` §20；本阶段因新增功能重新构建，签名仍为 Android debug keystore（本地验收用） |
| Debug APK | 298,900,765 bytes（含 257 MB 模型） |
| 测试 APK | 23,246,405 bytes（含 phase6–9 真实音频夹具） |
| 版本 | 1.0.0 / versionCode 2（未变） |

## 4. 仍未关闭的最终验收项

1. 物理 ARM64 真机、真人直接对麦克风的中文/英文演示（主机回采试验质量不可接受）。
2. 真实耗电/发热、蓝牙/有线耳机、来电/音频焦点、低内存设备 OOM 风险（PSS 约 1.2–1.35GB）。
3. 首次输出约 1s（未达 P95 ≤500ms）；中文跨窗重复；自然句内中英混说已量化为不可用（模型能力限制，未更换技术路线）。
4. Release APK 为 debug-key 本地签名，生产发布前必须替换私有 keystore；SenseVoice 上游 FunASR MODEL_LICENSE 需发布前法务复核。
5. 完整仪器套件（导航+音频+引擎+Room+UI flow+集成）再次联合运行；本阶段分别运行通过。

## 5. 复现

```bash
export JAVA_HOME="D:/path/to/jdk-21"
./scripts/build.sh :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug
./scripts/build.sh :app:assembleRelease

adb -s emulator-5556 install -r app/build/outputs/apk/debug/app-debug.apk
adb -s emulator-5556 install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.integration.RecordingPipelineAndroidTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.app.MementoUiFlowTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
```
