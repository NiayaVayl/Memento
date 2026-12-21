# 测试指南与验证记录

## 常用检查

在仓库根目录运行。PowerShell 下将 `./gradlew` 换成 `.\gradlew.bat`。

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug
./gradlew :app:assembleRelease
```

单元测试覆盖语音特征、解码与流式拼接、草稿保存、编辑和标题提取。详细结果见构建后生成的 `app/build/reports/`。

## 独立模拟器测试

**部分 UI 测试会清空目标应用的便签和偏好。** 使用测试模拟器和独立包名。以下命令假定只有一个测试设备，连接多台设备时通过 `adb -s` 指定模拟器。

```sh
./gradlew -I scripts/isolated-tests.gradle :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -e class com.memento.data.NoteDatabaseAndroidTest,com.memento.app.MementoNavigationTest,com.memento.app.MementoUiFlowTest,com.memento.app.MementoRecordingUiAndroidTest com.memento.app.papercheck.test/androidx.test.runner.AndroidJUnitRunner
adb shell am instrument -w -e class com.memento.speech.engine.SenseVoiceEngineAndroidTest,com.memento.integration.RecordingPipelineAndroidTest,com.memento.app.MementoRecordingUiAndroidTest com.memento.app.papercheck.test/androidx.test.runner.AndroidJUnitRunner
```

该配置为调试包添加 `.papercheck`。完成后去掉 `-I` 参数并重新构建即可生成常规包。录音流程测试需要内置语音模型，AI 标题测试还需要内置词表和语义模型。

## 最近验证

| 范围 | 已验证结果 |
| --- | --- |
| JVM | 通过 115 项单元测试，含静音、单次脉冲、检测器故障降级和特征提取偏移量 |
| Android 16，API 36，x86_64 模拟器 | 首组四个测试类在标题版本共 25 项通过，含 v1 升级、搜索、录音保存、手动标题保护和离线语义提炼 |
| 人声检测回归（同一模拟器） | 第二组 16 项通过。纯静音和模拟底噪各 10.42 秒，均跳过 11 次转写。正常的“我”、停顿 5 秒后续说、振幅降低 40 dB 的中文录音均可识别。静音录音保存后正文为空，WAV 长度完整 |
| Android Lint | 0 个错误，5 条依赖更新与资源目录提醒 |
| 构建 | 调试包、测试包和本地验收包均已生成过。检查发布包时应核对模型文件、词表与权限 |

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
