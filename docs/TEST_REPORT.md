# 测试指南与验证记录

## 2026-12-24 录音预览校正

模拟器对照了开关两侧的 1229 次拼接事件。1193 次实时预览中，接缝两侧同字从 108 次降至 8 次，36 份最终转写逐字一致。该计数包含真实重复，不能当作错误率。完整候选方案的真机结果与仅校正预览的集成结果分别列在[滑窗拼接实验](../benchmarks/results/boundary/README.md)中。

集成版通过 11 项模拟器录音流程测试和 1 项滚动测试，覆盖草稿隔离、暂停恢复、异常收尾和关闭原声保存。本地通过 133 项 JVM 测试和 8 项 Python 测试。调试构建成功，Lint 报告 0 个错误、4 条依赖版本提示。

[离线关键词索引验收](KEYWORD_INDEX.md)另有迁移、冲突、断网测试和模拟器截图。

## 常用检查

在仓库根目录运行。PowerShell 下将 `./gradlew` 换成 `.\gradlew.bat`。

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assembleRelease
```

单元测试覆盖语音特征、解码与流式拼接、草稿保存、编辑和关键词提取。详细结果见构建后生成的 `app/build/reports/`。

## 独立模拟器测试

**部分 UI 测试会清空目标应用的便签和偏好。** 使用测试模拟器和独立包名。以下命令假定只有一个测试设备，连接多台设备时通过 `adb -s` 指定模拟器。

```sh
./gradlew -I scripts/isolated-tests.gradle :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class com.memento.data.NoteDatabaseAndroidTest,com.memento.app.ThemeSwitchAndroidTest,com.memento.app.MementoNavigationTest,com.memento.app.MementoUiFlowTest,com.memento.app.TranscriptScrollAndroidTest com.memento.app.papercheck.test/androidx.test.runner.AndroidJUnitRunner
adb shell am instrument -w -e class com.memento.app.MementoRecordingUiAndroidTest,com.memento.integration.RecordingPipelineAndroidTest,com.memento.speech.engine.SenseVoiceEngineAndroidTest com.memento.app.papercheck.test/androidx.test.runner.AndroidJUnitRunner
```

该配置为调试包添加 `.papercheck`。完成后去掉 `-I` 参数并重新构建即可生成常规包。录音流程测试需要内置语音模型，关键词集成测试还需要内置词表和语义模型。

## 最近验证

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

## 真机验收

- 分别在安静环境、空调旁和街道上静音录制十秒，再测试单字“我”、轻声说话、长停顿后继续说话与末字后立即停止。
- 飞行模式下录音、编辑、返回、重开并搜索。分别验证拒绝麦克风权限、音频中断及后台恢复。
- 测试短文变长文、手改标题、模型不可用，以及保存原始录音开关、回放与删除。
- 在 ARM64 真机上记录首次转写延时、长录音峰值内存、耗电与发热。模拟器结果无法代替真机结论。
