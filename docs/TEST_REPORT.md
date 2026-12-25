# 测试指南与验证记录

## 当前版本验收摘要

应用版本 1.0.0（构建号 2）。收尾时的应用代码对应 [PR #4](https://github.com/NiayaVayl/Memento/pull/4) 合并提交 `124c5f8`。下面按执行批次列出结果，各批次包含重复用例，不能相加。

| 批次 | 结果 | 覆盖范围 |
| --- | --- | --- |
| 2026-12-25 本地复核 | 离线 Debug 构建成功，JVM 135 项、Python 8 项通过 | 模型校验、单元测试和评测工具。Lint 0 个错误，4 条依赖版本提醒 |
| 2026-12-24 API 36 模拟器 | 独立测试包 24 项界面测试通过 | 15 项应用流程、6 项导航、主题切换、转写滚动和实际录音流程各 1 项 |
| 2026-12-24 手动检查 | 关闭系统动画后标签静止，仍可手动横滑 | 两端渐隐、标签往返、点击角色与昼夜切换 |

检查了 Debug 安装包的应用 ID、版本和权限，未声明 `INTERNET`。包内 SenseVoice、Silero、BGE 及配套词表和参数共 6 个文件，与构建目录的对应资源逐一核对一致。Gradle 在本机提示 SDK XML 工具版本不一致，本次构建成功。

界面回归覆盖了连续点击标签后的返回层级、相关便签切换与阅读位置恢复、删除相关便签后返回原文，以及标签滚动时的首次点击、编辑暂停、手动横滑和搜索置前。模拟器没有验证手机马达触感、真实环境下的背光响应或长时间录音功耗。此次文档收尾未重新执行设备测试。

## 2026-12-24 录音预览校正

模拟器对照了开关两侧的 1229 次拼接事件。1193 次实时预览中，接缝两侧同字从 108 次降至 8 次，36 份最终转写逐字一致。该计数包含真实重复，不能当作错误率。完整候选方案的真机结果与仅校正预览的集成结果分别列在[滑窗拼接实验](../benchmarks/results/boundary/README.md)中。

集成版通过 11 项模拟器录音流程测试和 1 项滚动测试，覆盖草稿隔离、暂停恢复、异常收尾和关闭原声保存。本地通过 133 项 JVM 测试和 8 项 Python 测试。调试构建成功，Lint 报告 0 个错误、4 条依赖版本提示。

[离线关键词索引验收](KEYWORD_INDEX.md)另有迁移、冲突、断网测试和模拟器截图。

## 常用检查

先按 [README](../README.md) 准备模型和环境变量，在仓库根目录运行。PowerShell 下将 `./gradlew` 换成 `.\gradlew.bat`。已有完整的本地依赖缓存时可以在 Gradle 命令中加 `--offline`。

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug
python -B -m unittest discover -s benchmarks -p "test_*.py"
./gradlew :app:assembleRelease
```

单元测试覆盖语音特征、解码与流式拼接、草稿保存、编辑和关键词提取。详细结果见构建后生成的 `app/build/reports/`。

## 独立模拟器测试

**部分 UI 测试会清空目标应用的便签和偏好。** 仅使用专用模拟器。以下是复现上表 24 项测试的 PowerShell 命令。先用 `adb devices` 确认模拟器序列号，把示例中的 `emulator-5570` 换成实际值。

```powershell
$serial = "emulator-5570"
.\gradlew.bat -I scripts/isolated-tests.gradle :app:assembleDebug :app:assembleDebugAndroidTest
if ($LASTEXITCODE) { throw "独立测试包构建失败" }

$apk = "app/build/outputs/apk"
$appId = (Get-Content "$apk/debug/output-metadata.json" -Raw | ConvertFrom-Json).applicationId
$testId = (Get-Content "$apk/androidTest/debug/output-metadata.json" -Raw | ConvertFrom-Json).applicationId
if ($appId -ne "com.memento.app.papercheck" -or $testId -ne "com.memento.app.papercheck.test") { throw "包名不匹配" }

adb -s $serial install -r "$apk/debug/app-debug.apk"
if ($LASTEXITCODE) { throw "安装独立包失败" }
adb -s $serial install -r -t "$apk/androidTest/debug/app-debug-androidTest.apk"
if ($LASTEXITCODE) { throw "安装测试包失败" }

$runner = "$testId/androidx.test.runner.AndroidJUnitRunner"
$classes = "MementoUiFlowTest","MementoNavigationTest","ThemeSwitchAndroidTest","TranscriptScrollAndroidTest","MementoRecordingUiAndroidTest"
$tests = ($classes | ForEach-Object { "com.memento.app.$_" }) -join ","
adb -s $serial shell am instrument -w -e class $tests $runner
```

以运行器末尾的 `OK (24 tests)` 为准。独立包和常规包的 APK 输出路径相同，安装给自己使用前请去掉 `-I scripts/isolated-tests.gradle` 并重新构建，核对应用 ID 为 `com.memento.app`。

数据库迁移与关键词离线测试见[关键词索引](KEYWORD_INDEX.md)。如需补测录音管线与识别引擎，可在同一 PowerShell 会话执行以下命令。

```powershell
adb -s $serial shell am instrument -w -e class "com.memento.integration.RecordingPipelineAndroidTest,com.memento.speech.engine.SenseVoiceEngineAndroidTest" $runner
```

## 早期分项验证

以下为对应阶段的结果，测试数量随版本变化。

| 范围 | 已验证结果 |
| --- | --- |
| JVM | 125 项通过，新增覆盖静音后的首段预览、检测帧复用、预览失败降级和 WAV 短尾块 |
| Android 16，API 36，x86_64 模拟器 | 第一组 27 项通过，覆盖数据库升级、日夜切换、导航、搜索、编辑返回、手动标题保护、离线摘要与转写滚动 |
| 录音和语音识别（同一模拟器） | 第二组 25 项通过，含暂停收尾失败、续录失败、模型加载中暂停、暂停时写入失败重试，以及静音、底噪、单字“我”和轻声识别 |
| Android Lint | 0 个错误，4 条依赖升级提醒，涉及 Lifecycle 和 LiteRT |
| 构建 | Debug、独立测试包和 Release 均构建成功。确认 Release 包内含 SenseVoice、Silero VAD、BGE 及所需词表，未声明 INTERNET 权限。当前使用调试签名 |

### 首次出字对比（2026-12-23）

使用同一台 API 36 x86_64 模拟器，每 20 ms 送入一块音频，对比关闭预览与启用 640 ms 人声检查。每个配置运行 3 段中文和 3 段英文 FLEURS 语料各一次，从开始送音计到首个非空结果，包含开头静音，不含模型加载和界面绘制。

| 语料 | 关闭预览（ms） | 启用预览（ms） |
| --- | ---: | ---: |
| zh_01 | 3461 | 3032 |
| zh_02 | 2439 | 2063 |
| zh_03 | 1311 | 1397 |
| en_01 | 2295 | 1939 |
| en_02 | 1303 | 1320 |
| en_03 | 1319 | 984 |
| 平均 | 2021 | 1789 |

4 段提前出字，另 2 段略慢。临时文字可能被修正，6 段最终文本在两个配置下逐字相同。样本量有限，未达到首字 P95 ≤ 500 ms 的目标。复测时先安装独立包，再运行以下命令。

```sh
adb shell am instrument -w -e class 'com.memento.performance.Phase11FirstOutputLatencyAndroidTest#measureRealTimePacedFirstOutputLatency' com.memento.app.papercheck.test/androidx.test.runner.AndroidJUnitRunner
adb logcat -d -s Phase11Latency:I
```

### 角色界面与日夜切换

- 触摸和鼠标以按下位置为圆心，语义点击以控件中心为圆心。验证编辑短便签和长便签后返回，检查关键词、手动标题和正文是否按预期保留。
- 在 720 × 1280 和 720 × 1600 两种模拟器尺寸检查首页。手动检查角色问候、昼夜场景、进入录音和保存详情。真机流畅度仍需验证。

### 录音界面与分段

- 真实麦克风链路验证暂停后计时停止、继续后计时恢复、点结束打开便签。返回键路径单独验证保存后回首页。
- 将同一段中文语料输入两次，中间暂停。验证两段转写在同一条便签内分行，WAV 体积和录音时长与两段原始音频总和一致。再次暂停后可直接保存。
- 以 310 × 225 dp 的录音纸和 22 行文本测试回看。新增内容不会抢走阅读位置，点「回到最新」恢复跟随。

### 录音中断与恢复

- 人为阻塞识别模型，采集完整中文样本后先点停止再放行模型，验证首词和录音时长。另用 32 秒样本测试积压上限，确认自动结束采集并保留已写入的原声。
- 模拟识别中断，验证开启原声保存时可保留音频，关闭时既不写音频也不新增空白中断便签。对已有 Room 草稿修复 WAV 长度，手动标题和正文保持不变，重复恢复只产生一条记录。
- 在独立测试包开启原声保存后录音。强制结束进程时文件长 111,404 字节（3.48 秒 PCM 加 44 字节文件头），重新启动可从首页进入恢复便签并启动播放，再次启动没有重复记录。模拟器无外部麦克风输入，未评估听感。
- 这些结果验证录音与转写并行的顺序。首次采集的实际毫秒数、连续长录音内存和热降频下的表现仍需 ARM64 真机测量。

### 人声检测接入后的固定语料评测

同一模拟器运行 `com.memento.accuracy.Phase7AccuracyAndroidTest`，共 31 段。下表按片段等权平均，样本量较小。变速与加噪使用原始语料的子集，组间数值不宜直接比较。

| 语料 | 中文字符错误率 | 英文单词错误率 |
| --- | --- | --- |
| 原速（中文 6 段，英文 4 段） | 5.22% | 4.45% |
| 0.85 倍及 1.15 倍速（中文 4 段，英文 6 段） | 2.38% | 4.65% |
| 10 dB 及 5 dB 信噪比（中文 4 段，英文 6 段） | 5.95% | 10.83% |

另 1 段中英文拼接录音有输出，切换语言处仍有漏词。更多语料和对照结果见[评测步骤](../benchmarks/README.md)和[历史数据](MODEL_REPORT.md)。

## 真机验证边界

已在 V2352A 上做过[滑窗边界回放](../benchmarks/results/boundary/README.md)和[部分标点方案对照](../benchmarks/results/punctuation/README.md)。这些实验向引擎输入固定音频，没有覆盖全部真实收音和长期运行场景。

以下项目留作后续真机复测。

- 分别在安静环境、空调旁和街道上静音录制十秒，再测试单字“我”、轻声说话、长停顿后继续说话与末字后立即停止。
- 飞行模式下录音、编辑、返回、重开并搜索。分别验证拒绝麦克风权限、音频中断及后台恢复。
- 测试短文变长文、手改标题、模型不可用，以及保存原始录音开关、回放与删除。
- 检查日夜切换和标签滚动的流畅度、说话时的光效强度，以及暂停、继续和保存时的触感。
- 在 ARM64 真机上记录首次转写延时、长录音峰值内存、耗电与发热。模拟器结果无法代替真机结论。
