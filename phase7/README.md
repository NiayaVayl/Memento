# Phase 7 · 性能优化、验收测试与 Release APK

> 状态：2026-12-17 在本环境完成可执行部分：Release APK 构建与手动烟测、真实模型准确率回归、5 分钟音频长会话、5 分 24 秒实时录音烟测、内存/CPU 采样、离线（飞行模式）回归。
> **未完成项**：物理 ARM64 设备、真实麦克风语音（中文/英文/中英混合）、真实环境噪声、固定 30/20/20/10/10 语料、真实耗电与音频焦点场景。详见 §7。

## 1. 本阶段改动

- **长录音内存优化**：`SenseVoiceStreamingEngine` 的音频缓冲改为按绝对采样位置维护，并在每个滑窗后压缩掉不再需要的旧样本。进度/时间戳保持为会话绝对位置；`retainedAudioSamples` 诊断属性用于长会话测试断言缓冲有界（最大 74,880 samples ≈ 4.68s）。
- **Release 构建**：`versionCode=2`、`versionName=1.0.0`；release 开启 R8 minify 与 resource shrinking，使用 Android debug keystore 进行本地可安装签名（生产发布前必须换私有 keystore）；保留 Room 生成数据库实现和 LiteRT 运行时包（`app/proguard-rules.pro`）。
- **测试**：
  - `PerformanceLongSessionAndroidTest`：5 分钟（300s）真实录音重复喂入真实引擎，测加载/初始化、RTF、CPU 时间、PSS/native 内存、缓冲上界。
  - `Phase7AccuracyAndroidTest`：6 中文 + 4 英文 + 10 语速派生 + 10 噪声派生 + 1 混合音频在真实 Android 引擎上评估 CER/WER。
  - 真实 release APK 手动烟测和 5 分 24 秒实时录音实测。
- **版本**：设置页/包信息版本号 1.0.0。

## 2. Release APK

| 项 | 值 |
|---|---|
| 文件 | `app/build/outputs/apk/release/app-release.apk` |
| 大小 | **285,580,186 bytes** |
| SHA-256 | `a8d1e7f1b32ce1c5efd1dfba1eae6e9787f0225952fd31fa5fd1dc06d070b8e8` |
| 版本 | versionCode 2 / versionName 1.0.0 |
| 构建 | `isMinifyEnabled=true`、`isShrinkResources=true`、R8 |
| 签名 | Android Debug keystore（v2 scheme，本地安装验收用；不是生产签名） |
| 模型 | `assets/asr/sensevoice_small_q8.tflite` 257,388,128 B，stored（未压缩） |
| 权限 | `RECORD_AUDIO`；**无 `INTERNET`**；依赖带入 FOREGROUND_SERVICE/WAKE_LOCK/ACCESS_NETWORK_STATE 等（无网络访问权限） |

构建命令：

```bash
export JAVA_HOME="D:/path/to/jdk-21"
./scripts/build.sh :app:assembleRelease
/d/Android/Sdk/build-tools/36.1.0/apksigner.bat verify --verbose --print-certs \
  app/build/outputs/apk/release/app-release.apk
```

> ⚠️ 当前 release APK 使用 debug key 签名，仅用于本地安装/验收；任何生产分发前必须把 `app/build.gradle.kts` 的 release signingConfig 换成私有 keystore，并重新构建。

手动烟测（AVD `memento_api36`，Android 16/API 36，无宿主音频输入）：
1. 安装 release APK → 正常进入首页，历史便签/数据库可读（R8 未破坏 Room）。
2. 授予麦克风 → 点击麦克风 → 真实模型加载并进入“正在聆听”→ 14 秒后停止 → 自动保存并进入便签详情（标题“我”，正文“我。”，已自动保存）。
3. 再次开始录音并持续 **5 分 24 秒**，点击停止后自动保存至详情（详情显示“录音 05:24”“已自动保存”），无崩溃、无 OOM。
4. `apksigner` 验证 v2 签名；`aapt2 dump badging` 确认无 INTERNET。

## 3. 准确率（真实 Android 引擎，`Phase7AccuracyAndroidTest`）

测试平台：AVD `memento_api36`，真实 bundled SenseVoice 模型，生产流式引擎默认配置（auto、textnorm=withitn、3.7s 窗/1s 步进/0.7s 右上下文）。测试音频为 Phase 1 的真实录音（中文 FLEURS/CosyVoice，英文 FLEURS/JFK，混合为真实录音串联）。语速/噪声组为从 5 段真实录音派生的合成变体（0.85×/1.15× 重采样；10dB/5dB 高斯白噪声），不是独立自然语料。

| 组 | 数量 | 指标 |
|---|---:|---|
| 中文基础（6 段 FLEURS/CosyVoice 真实录音） | 6 | 宏平均 **CER 7.21%**（对照 Phase 1 桌面全片段 CER 3.13%） |
| 英文基础（4 段 FLEURS/JFK 真实录音） | 4 | 宏平均 **WER 5.21%** |
| 中文语速变体（0.85×/1.15×） | 4 | 宏平均 **CER 3.57%** |
| 英语语速变体（0.85×/1.15×） | 6 | 宏平均 **WER 7.04%** |
| 中文噪声变体（10dB/5dB 白噪声） | 4 | 宏平均 **CER 8.13%** |
| 英语噪声变体（10dB/5dB 白噪声） | 6 | 宏平均 **WER 12.72%** |
| 构造中英连续段（中文句 + 静音 + 英文句） | 1 | 联合 CER 8.25% / WER 13.64%；两段语言均被识别，但英文开头 “And so my” 在边界处丢失（“fellow Americans...”）；**自然句内语码转换未测试** |

补充：
- 全部片段首次非空输出在音频时间 1s（首个窗口节拍）；Phase 1 桌面实时模拟首次文本约 1.19s。工程目标“P95 实时输出 ≤500ms”**未达成**，这是 3.7s 窗/1s 步进/0.7s guard 的非原生流式设计所决定。
- 中文流式结果存在跨窗边界重复（例如“金金属”“才才”“方方式”“暗物指质”），这是 Android 流式拼装与 Phase 1 全片段结果的差异来源之一；未在本阶段冒险改变已通过 Phase 3 回归的合并策略。
- 本测试集 **不是** 计划建议的 30 中文/20 英文/20 混合/10 语速/10 噪声固定集；本环境无法联网获取更大规模数据，且没有自然中英混说录音。不能据此宣称全面达标。

复现：

```bash
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.accuracy.Phase7AccuracyAndroidTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
# 结果在 logcat：adb -s emulator-5556 logcat -d -s Phase7Accuracy
```

## 4. 长会话 / CPU / 内存（`PerformanceLongSessionAndroidTest`）

环境：AVD `memento_api36`，2GB RAM，x86_64，debug/test instrumentation 进程；真实模型，重复中文 CosyVoice 片段 300s 音频，按 20ms 分块喂入生产引擎（测试一次性尽快喂入，不是实时录音）。结果：

| 指标 | 实测 |
|---|---|
| 模型准备（缓存命中） | 368 ms |
| 引擎初始化（Interpreter 打开） | 3,816 ms |
| 处理 300s 音频的 wall time | 115,645 ms |
| 进程 CPU 时间（长会话期间） | 124,475 ms |
| 引擎 RTF（feature+inference / 音频） | **0.3611** |
| 窗口数 / 已处理音频 | 300 / 300,000 ms |
| 缓冲保留样本峰值 | **74,880 samples**（边界 = 窗 59,200 + 步进 16,000 + 20ms 块 320） |
| PSS（初始化后 / 会话结束） | 1,350,917 KB / 1,119,673 KB |
| Native alloc（初始化后 / 会话结束） | 1,022,906,816 B / 1,022,804,496 B |
| 最终文本 | 1,237 个字母数字字符 |
| 关闭引擎 | 190 ms，状态 Released |

- 缓冲压缩使 5 分钟音频处理后保留音频样本保持 ~4.7s，而不是整段 300s（4,800,000 samples）；有效避免长会话线性增长。Native 内存主要来自模型/推理运行时（约 1GB），**不是**音频缓冲。
- 首次模型准备与初始化在本机（缓存文件已存在）3.8s，接近/略超“模型加载尽量 3 秒内”目标；首次安装后还需要复制 257MB 模型资产，耗时更长。

### 4.1 5 分 24 秒真实 UI 录音（release APK）

同一 AVD，release APK，无宿主音频输入，点击麦克风自动开始，持续 5 分 24 秒后停止保存：

| 指标 | 实测 |
|---|---|
| 录音时长（详情显示） | 05:24（约 324s） |
| 中途/结束 TOTAL PSS | 1,258,590 KB / 1,250,960 KB |
| 中途/结束 Native Heap | 约 1,001,500 KB / 1,001,520 KB |
| CPU 采样（录音末尾 `dumpsys cpuinfo`） | 进程 47%（32% user + 15% kernel，单核口径采样） |
| 电池（开始/结束） | level 100% → 100%；温度 25℃ → 25℃（模拟器电池不反映真实耗电） |
| 结果 | 自动保存成功，详情显示“已自动保存”，无崩溃/OOM |

- 内存风险：**应用 PSS 约 1.2–1.35GB**。在 4GB 及以下低内存设备上存在被系统回收/并发应用被杀的风险；Phase 1 已提示模型大，本阶段测量量化了该风险。
- 电池：模拟器电池读数不随负载变化（始终 100%），本环境**无法给出可信的耗电结论**；需物理设备用 Battery Historian/系统耗电统计实测。
- CPU 47% 只是录制末尾一次 `dumpsys cpuinfo` 采样，不是严格 P95；引擎 RTF 更稳定可复现（长会话 0.3611，单片段 0.26–0.84）。

## 5. 离线与稳定性回归

- Phase 6 的飞行模式（`airplane_mode_on=1`）下 7 个真实管线用例与 1 个录音 UI 用例全部通过；应用 manifest 无 INTERNET。
- Phase 7 的精度/长会话测试使用真实本地模型与本地资产，无网络依赖（重新运行前授权麦克风即可）。
- 现有 JVM 单元测试 86/86、Room、UI flow、导航回归见 `docs/TEST_REPORT.md` §17。

## 6. 构建/验证命令

```bash
export JAVA_HOME="D:/path/to/jdk-21"
./scripts/build.sh :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug
./scripts/build.sh :app:assembleRelease

# 长会话性能（约 2 分钟）
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.performance.PerformanceLongSessionAndroidTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
# 精度评测（约 2 分钟）
adb -s emulator-5556 shell am instrument -w -r \
  -e class com.memento.accuracy.Phase7AccuracyAndroidTest \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
```

## 7. 未完成 / 最终验收缺口

1. **物理 ARM64 设备**：本环境只有 x86_64 模拟器；真实手机上的模型加载、RTF、PSS/内存压力、连续 5 分钟以上录音、发热与耗电未测。
2. **真实麦克风语音**：模拟器无宿主麦克风输入；真实中文/英文/中英混合语音的完整 UI 演示尚未验收。Phase 6/7 的 WAV 夹具证明真实引擎与生产链路，但不能替代真实麦克风数据。
3. **固定测试集**：中文 6/英文 4/混合 1/语速 10/噪声 10 是当前可用语料的全部（语速/噪声为合成派生）；距离计划建议的 30/20/20/10/10 仍有差距，且噪声为合成白噪声而非真实环境噪声。
4. **中英混合**：仅验证了中文句 + 英文句的连续段（并非自然句内混说），且边界处丢了英文开头几个词；自然中英语码转换仍未解决。
5. **耗电**：模拟器电池不变，无法给出真实耗电结论；需真机实测。
6. **实时延迟**：首次文本约 1s（音频时间），未达到 P95 ≤500ms 的工程目标。
7. **原始音频保存 / SenseVoice 许可证**：仍未启用/需发布前法务复核。
8. Release APK 使用 debug key 签名，仅适合本地验收，不是商店发布签名。
