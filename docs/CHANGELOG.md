# Changelog

本文件记录 Memento 每个阶段的用户可见变化、工程变更与重要修复。格式参考 Keep a Changelog。

## [Unreleased] - 2026-12-21 · Phase 14 Looseleaf 手绘纸本 UI（推翻 Phase 13）

### Changed

- 视觉系统整体改为 Looseleaf 手绘风格（参考 <https://kevintngo.github.io/looseleaf/>）：鼠尾草绿桌面、纸张/便利贴、手写楷体、手绘抖动墨线、胶带、荧光笔高亮、马克笔橙强调。
- 新色板：桌面 `#A8C8BB`/`#93B4A7`；纸张 `#F8F5EE`/`#ECE6DA`/`#FBF6E9`/`#F8F2DE`/`#DCC8A3`/`#FBF8F1`；墨 `#2A2420`/`#4A423B`/`#5A554E`；马克笔 `#DF6B3C`、橙褐字 `#A4502A`、高亮 `#F8DC4C`、红毡 `#C2412D`、绿毡 `#3B7A4B`、蓝墨 `#2C4F9E`；便利贴黄/绿/橙/蓝/粉。
- 字体：新增 **LXGW WenKai**（SIL OFL 1.1）Regular/Medium 子集（161,508 / 161,480 B）用于静态界面文案；动态用户内容仍用系统 Sans；移除 Noto Serif SC 字体与许可证。
- 新增 `Sketch.kt`（取代 `Paper.kt`）：`DeskBackground`、`deskSurface`、`SketchSheet`、`sketchSurface`、`sketchCircleSurface`、`TapeStrip`、`StickyNote`、`HighlightedText`、`SketchRule`、`SketchUnderline`、`ruledSheet`、`SketchDivider`、`SketchTag`；抖动确定性生成，不闪烁。
- 重写：Color/Dimens/Type/Fonts/Theme、MementoIconButton、MementoPrimaryButton、MementoTopBar、NoteCard、EmptyState、HomeScreen；Recording/NoteDetail/Settings/Search/History 改用桌面背景、手绘纸片与便利贴。
- Home：贴胶带黄色便利贴承载标签/问题/手绘下划线/马克笔橙麦克风圆章；最近记录为五色便利贴横滑卡；底部纸片胶囊 dock。
- `scripts/build_fonts.py` 改为构建 LXGW WenKai 子集并复制 OFL 许可证。

### Verification

- JVM **96/96**；Lint **0 errors / 8 warnings**；联合回归 **31/31**（77.007 s）。
- 截图：`docs/screenshots/ui-sketch-{home,history,detail,settings,search,recording}.png`。
- Release 重新构建 **285,464,161 bytes**，SHA-256 `f947e2a697266b13f7688fffaff8732fe21394d1ac6f41e3e1b817379924ba11`（仍 debug key）。

### Notes

- 未提交的深色玻璃尝试已存为 stash `glass-attempt-phase14`；未引入 Looseleaf 的 React 组件代码，只取其设计系统。
- 既有未关闭项不变：物理 ARM64 真机/真人直接麦克风、真实耗电/低内存、P95 ≤ 500ms 首字、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核；未做深色模式。

## [Unreleased] - 2026-12-21 · Phase 13 UI 视觉重构（「纸上留声」· Refactoring UI 约束）

### Changed

- 新「纸与墨」色板：象牙纸 `#F5F0E6`、纸面 `#FFFDF8`、暖墨 `#2C2924`；次级文字提升至 WCAG AA（`SecondaryText #6B6357` 5.2:1、`SecondaryTextDeep #575046` 7.0:1）；`AccentDeep #7B5C3E` 5.4:1；`Error #A34E47`、`Success #4F7058` 均 ≥4.8:1。
- 新增 `MementoElevation` 五档（Flat/Contact/Raised/Floating/Overlay）与 4dp 步进 token（Space2、SmallCorner、RuleWidth、RecentCardWidth、InputHeight、PrimaryButtonHeight、ControlSize 等）。
- 新增字体角色 `Index`、`Quote`、`Timer`、`NoteTitle`、`ReadingBody`；`TitleLarge` 22sp；正文 17sp/29sp。
- 新增 `Paper.kt`：`PaperBackground` / `paperSurface()`（象牙渐变 + 暖光 + 确定性纸纹）、`BronzeRule`、`EditorialLabel`、`ruledPaper`（横线纸）、`PaperDivider`、`SealDisc`。
- 首页重写为纸本封面式布局：左侧编辑式页眉、居中「纸上留声」眉题 + 主问题 + 麦克风印章、带铜边的最近便签索引卡、静默底栏；新增 `home_eyebrow`、`recording_eyebrow` 文案。
- 二级页面顶栏改为左对齐编辑式标题 + 短铜线；`NoteCard` 改为索引卡（铜色书签边、发丝线、无阴影）；`EmptyState` 改为纸面空态；录音页/详情页正文使用横线纸与 `ReadingBody`；设置/搜索/历史标题加铜线并归位离散间距。
- 重新生成字体子集（charset 357，约 192KB/档）。

### Verification

- JVM **96/96**；Lint **0 errors / 8 warnings**；联合回归 **31/31**（64.778 s）；其余设备测试 **3/3**（27.253 s）。
- 截图走查 Home / 历史 / 详情 / 搜索（空态与结果）/ 设置 / 录音页；截图见 `docs/screenshots/ui-redesign-*.png`。
- Release 重新构建 **285,591,510 bytes**，SHA-256 `f7aa62951332dd24c36734d4a31dfde0ec5d31151874536fa5084abe832b0a46`（仍 debug key）；Debug 298,901,557 bytes；test 23,246,405 bytes。

### Not yet closed

- 未做深色模式；矮屏 hero 区略紧；录音页横线纸行距与 `ReadingBody` 绑定。
- 既有未关闭项不变：物理 ARM64 真机/真人直接麦克风、真实耗电/低内存、P95 ≤ 500ms 首字、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核。

## [Unreleased] - 2026-12-19 · Phase 12 跨窗重复 token 修复（流式拼装去重）

### Fixed

- `SenseVoiceTranscriptAssembler.commitRange` 增加边界重复 token 判定：候选与已提交最后 token 文本相同且 `startSec - lastCommitted.endSec <= 0.2s` 时丢弃，消除流式中文跨窗重复（`金金属`、`利利用`）；更远的同文本 token 保留。常量 `BOUNDARY_DUPLICATE_TOLERANCE_SEC = 0.2`。
- 新增 JVM 测试 2 个（边界重复丢弃、更远同文本保留），JVM **96/96**。

### Added

- `Phase12DuplicateDiagnosticAndroidTest`：逐窗口打印 6 段 FLEURS 中文 confirmed/partial 的诊断测试（非精度门禁）。

### Verification

- 诊断：修复前 `zh_02` `…金金属。`、`zh_05` `…利利用时…`；修复后 `…金属。`、`…有效利用时…`（25.182 s）。
- `Phase8CorpusAndroidTest`（90 片段，375.89 s）：zh base CER **6.41%**（前 7.60%）、en base WER **10.68%**（前 11.96%）、zh speed 10.10%、en speed 6.34%、zh noise 10.01%、en noise 14.08%、mixed20 CER 6.67%/WER 13.31%。
- `Phase9CodeSwitch` 整体 CER 33.43%、英文 WER 61.63%（基本不变）；`Phase9RealNoise` zh10dB 10.22%、en10dB 13.19%、zh5dB 12.77%、en5dB 18.27%。
- 联合回归 31/31（69.431 s）；Lint 0 errors / 8 warnings。
- Release 重新构建：285,584,338 bytes，SHA-256 `2a0c750e11b5418726b9518d9b71ae0f82e872505952a6f567c63d7a936a0f24`（仍 debug key）。

## [Unreleased] - 2026-12-19 · Phase 11 首字输出延迟诊断（早期首窗，默认关闭）

### Added

- `AsrEngineConfig.earlyFirstWindowMs: Int = 0`（默认关闭）与 `earlyFirstWindowSamples`；校验 ≥0、< stride、整样本数。
- `SenseVoiceStreamingEngine` 支持可选 provisional 首窗：启用时先在 `earlyFirstWindowMs` 解码一次，随后回到 `strideSamples` 网格（1s、2s…），后续窗口/提交/最终转写与基线一致。生产默认未启用。
- JVM 测试 2 个：`earlyFirstWindow_onlyAddsProvisionalFirstTick_andKeepsFinalTranscript`、`earlyFirstWindow_zeroIsDefault_andInvalidValuesAreRejected`。
- 诊断测试 `Phase11FirstOutputLatencyAndroidTest`（加速喂入 + 实时 20ms 节拍两个方法）。

### Verification

- JVM **94/94**；联合回归 **31/31**（70.74 s）；Lint 0 errors / 8 warnings。
- 加速喂入（6 段 FLEURS）：500/800/900 ms 首次非空音频时间分别 500/800/900 ms；最终文本与基线一致；RTF 0.3834→0.4182–0.4254。
- 实时节奏：默认配置首字墙钟 **1269–1427 ms**（音频 1000 ms + 推理约 0.27–0.43 s）；500 ms 早期首窗 **814–970 ms**。**P95 ≤ 500 ms 仍未达成**。
- 早期首窗首段 partial 很短/不稳定（`Okay.`/`Yeah.`/`.`/`The cabbbage.`），只改善出现时间。
- Release 未重建（默认关闭的配置扩展，产物仍为 Phase 10 的 285,584,338 bytes，SHA-256 `41af8f5f…`）；Debug/Test APK 已重建。

### Not yet closed

- P95 ≤ 500 ms 未达成；是否启用早期首窗需产品/真机决策，未擅自更改默认或技术路线。
- 物理 ARM64 真机/真人直接麦克风、真实耗电/发热/低内存、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核、`MementoRecordingUiAndroidTest` 同进程 idling 超时（单独通过）。

## [Unreleased] - 2026-12-19 · Phase 10 可选原始录音保存（WAV）与验收收尾

### Added

- 设置 → 录音 →「保存原始录音」开关（默认关闭，`save_audio` 持久化到 `memento_settings`）。
- `speech/audio/PcmWavWriter.kt`：流式写出 16 kHz mono PCM16 WAV（`filesDir/audio/recording_<ts>.wav`），周期回写 RIFF/data 长度，异常可删除部分文件。
- `domain/usecase/CleanupOrphanAudioUseCase.kt`：新录音开始（开关开启）时清理 `filesDir/audio` 内未被便签引用的孤立 WAV。
- 便签详情页「原始录音」卡片与播放/停止按钮（系统 `MediaPlayer` 真实播放，播完/出错/离开释放）。
- `RecordingViewModel` 新增可注入 `audioDirectory`；周期保存/最终保存/重试保存携带 `audioPath`；WAV 写入失败显示「原始录音写入失败」但不中断识别。
- 新测试：`PcmWavWriterTest` 3、`CleanupOrphanAudioUseCaseTest` 3；`MementoUiFlowTest` 新增设置开关/详情录音/播放/删除清理；`RecordingPipelineAndroidTest` 新增 5 个音频保存/中断恢复/重试用例。

### Fixed

- `retrySave()` 竞态：等待上一 `stopJob` 清理完成后再写库，且同步进入 `Finishing`；保存失败可重试时保留已 finalize 的 WAV 与路径。
- 无确认文字的异常中断不再遗留部分 WAV；取消/重建/离开未保存会话会中止并删除部分 WAV。
- 移除设置页版本字符串中的「Phase 5」硬编码（只显示版本号）。

### Verification

- JVM **92/92**；`NoteDatabaseAndroidTest` 9/9；`MementoUiFlowTest` 4/4；`RecordingPipelineAndroidTest` 12/12（77.376s）；`MementoNavigationTest` 6/6；联合回归 **31/31**（182.902s）；`MementoRecordingUiAndroidTest` 单独 1/1；`SenseVoiceEngineAndroidTest` 1/1；`AudioRecorderAndroidTest` 1/1；Lint 0 errors/8 warnings。
- Debug 真实录音 19.4s：`recording_<ts>.wav` 620,588 bytes，`file` 识别为 `WAV audio, LE, 16-bit, mono, 16000 Hz, PCM`；详情页可播放；删除便签后 DB 行与 WAV 均清除。Release 包开启开关后真实录音 13s，详情显示并可播放原始录音，无崩溃。
- 产物：Release 1.0.0 重新构建 **285,584,338 bytes**，SHA-256 `41af8f5fa888233de3d8694c7d6db2981d0219a741a92b9f62f3363d734adf33`（仍 debug key）；Debug 298,900,765 bytes；test 23,246,405 bytes。

### Known issues / not yet closed

- `MementoRecordingUiAndroidTest` 与其它 Compose 测试同进程时出现 Compose idling 超时（单独运行通过）。
- 物理 ARM64 真机/真人直接麦克风演示、真实耗电/发热/蓝牙/耳机/音频焦点、低内存设备 OOM 风险、首次输出约 1s、中文跨窗重复、Release debug-key 签名、SenseVoice 许可证复核仍未关闭；自然句内中英混说已确认不可用。

## [Unreleased] - 2026-12-17 · Phase 9 自然中英混说与真实环境噪声评估

### Added

- `phase9/fetch_seame.py`：从 `AudioLLMs/seame_dev_man`（SEAME dev）筛选 20 段 2–8s 自然句内中英混说录音（同时含中英文参考答案），转为 16kHz PCM16 峰值 0.9，仅测试资产。
- `phase9/fetch_noise.py`：从 `Willy030125/ambient_noise_audio`（CC 标注）取 6 段 5s 真实 crowd ambient 噪声，仅测试资产。
- `Phase9CodeSwitchAndroidTest`：SEAME 20 段自然句内中英混说真实 Android 引擎评估。
- `Phase9RealNoiseAndroidTest`：10 中文 + 10 英文 FLEURS 与真实 crowd noise 在 10dB/5dB 混合，共 40 段评估。
- `phase9/README.md` 与 `assets/phase9/`（SOURCES.md、manifest）。

### Verification

- `Phase9CodeSwitchAndroidTest`：**OK (1 test)，62.445 s**。整体 CER **33.59%**、中文 CER **41.76%**、英文 WER **61.63%**、17/20 同时输出中英文、lang zh 15/en 2/yue 3、mean RTF 0.4859。**结论：自然句内中英混说不可用**（英文词大量音译/丢失/拼写损坏），与 Phase 1 单窗单语言风险一致。
- `Phase9RealNoiseAndroidTest`：**OK (1 test)，95.694 s**。中文 10dB CER 11.45%、英文 10dB WER 13.84%、中文 5dB CER 13.79%、英文 5dB WER 18.61%，mean RTF 0.2797。真实 crowd noise 下仍可用，较无噪基础集下降但不劣于白噪声组。
- 无生产代码变更；Release 1.0.0 未重建（285,580,186 bytes，SHA-256 `a8d1e7f1…`）。Debug APK 298,362,836 bytes；测试 APK 23,246,405 bytes（含 phase8/phase9 真实语料）。
- 最终构建 `assembleDebug + assembleDebugAndroidTest + testDebugUnitTest + lintDebug` 通过；JVM 86/86；Lint 0 errors / 8 warnings。

### Not yet done / risks

- 物理 ARM64 真机、真人直接对麦克风的中文/英文演示未完成；主机回采试验质量不可接受。
- 真实耗电/发热、蓝牙/耳机/来电/音频焦点、低内存设备 OOM 风险、首次输出约 1s（未达 P95≤500ms）、中文跨窗重复、Release APK debug-key 本地签名、SenseVoice 许可证复核仍未关闭。
- 自然句内中英混说已由真实 SEAME 语料确认不可用，需在最终报告列为模型限制；未更换技术路线或引入云端/系统 ASR。

## [Unreleased] - 2026-12-17 · Phase 8 最终验收补测（固定语料扩展、主机麦克风与线程探测）

### Added

- `phase8/fetch_fleurs_corpus.py`：通过 hf-mirror 流式读取 FLEURS test tar，取 30 段中文 + 20 段英文真实录音（2–11s），转换为 16 kHz PCM16 并峰值归一化 0.9；只进入 test APK。
- `Phase8CorpusAndroidTest`：真实 Android 引擎评估 30 中文/20 英文基础 + 6 中文/4 英文语速派生 + 6 中文/4 英文白噪声派生 + 20 个构造中英连续段，共 90 片段。
- `EngineThreadTuningAndroidTest`：1/2/4 LiteRT 线程的 PSS/Native/RTF 诊断。
- 新增主机麦克风回采试验截图 `docs/screenshots/phase8-host-mic-live.png`。

### Verification

- `Phase8CorpusAndroidTest`：**OK (1 test)，263.192 s**，90 片段；init 1,648ms，init PSS 1,354,440KB。
  - 中文基础 30 段 CER **7.60%**；英文基础 20 段 WER **11.96%**。
  - 中文语速 6 段 CER 12.99%；英文语速 4 段 WER 8.12%。
  - 中文白噪声 6 段 CER 10.01%；英文白噪声 4 段 WER 18.23%。
  - 构造 mixed20 CER 8.25% / WER 14.62%；首次非空输出均 1000ms；平均 RTF 0.247–0.360。
- 线程探测：1/2/4 线程初始化后 PSS 约 1.34/1.32/1.35GB、Native 约 1.02GB，RTF 0.2545/0.1885/0.2469；关闭引擎后 PSS 回落 ~191–194MB。降线程数无有意义的收益，生产仍用 4 线程。
- 主机麦克风回采（模拟器 `-allow-host-audio`，主机播放真实 WAV）：Android 真实 AudioRecord/引擎/自动保存链路可收到音频并实时显示文本，但转录严重失真（例如 cosyvoice → “我号会落的衣果할요.” / “我come朋6.”；三片段连续播放 → “我机号合作做的比我还还好哟was a big.”）；仅证明输入链路工作，**不能**作为真实语音质量/最终演示验收。
- 测试 APK：**18,640,271 bytes**（含 13MB 真实语料，仅测试）；Debug/Release APK 未变（Release 1.0.0 285,580,186 bytes，SHA-256 `a8d1e7f1b32ce1c5efd1dfba1eae6e9787f0225952fd31fa5fd1dc06d070b8e8`）。
- 没有生产代码变更；JVM 86/86 与 Lint 0 errors / 8 warnings 保持，既有回归结果见 Phase 7。

### Not yet done / risks

- 无物理 ARM64 真机；无真人直接对麦克风的中文/英文/中英混合演示。主机回采质量不可接受。
- 20 个 mixed 是句子级真实录音拼接，不是自然句内中英混说；10 个噪声为合成白噪声，不是真实环境噪声；10 个语速为线性重采样。计划建议的 30/20/20/10/10 **数量**已覆盖，但混合/噪声的自然真实性仍未满足。
- 真实耗电/发热/耳机/蓝牙/来电/音频焦点、低内存设备 OOM 风险、首次输出 ~1s（未达 P95≤500ms）、中文跨窗重复、SenseVoice 许可证、Release APK debug-key 本地签名仍未关闭。
- 英文 WER 从 Phase 7 的 5.21%（4 段）升到 11.96%（20 段）：小样本结果偏乐观，最终质量结论应以更大语料为准。

## [Unreleased] - 2026-12-17 · Phase 7 性能优化、验收测试与 Release 1.0.0

### Added

- `PerformanceLongSessionAndroidTest`：5 分钟真实音频长会话（真实模型），记录加载/初始化、RTF、进程 CPU 时间、PSS/Native 内存与音频缓冲上界。
- `Phase7AccuracyAndroidTest`：在真实 Android 引擎上评估 6 中文 + 4 英文真实录音、10 个语速派生、10 个白噪声派生与 1 个构造中英连续段（CER/WER、首次输出音频时间、逐片段日志）。
- `phase7/README.md`：Release 构建、精度/性能实测结果、复现命令与最终验收缺口。
- Phase 7 测试资产 `app/src/androidTest/assets/phase7/`：Phase 1 真实录音与 manifest（仅测试使用）。

### Changed

- `SenseVoiceStreamingEngine` 音频缓冲按绝对采样位置维护并在滑窗后压缩旧样本。诊断属性 `retainedAudioSamples` 可见；5 分钟长会话峰值 **74,880 samples（约 4.68s）**，而非 4,800,000 samples。
- Release 配置：`versionCode=2`、`versionName=1.0.0`；`isMinifyEnabled=true`、`isShrinkResources=true`；保留 Room 生成数据库和 LiteRT 包；当前以 Android debug keystore 签名用于本地安装验收（生产分发前需替换私有 release keystore）。
- 生成 `app/build/outputs/apk/release/app-release.apk`：**285,580,186 bytes**，SHA-256 `a8d1e7f1b32ce1c5efd1dfba1eae6e9787f0225952fd31fa5fd1dc06d070b8e8`，模型 stored，无 INTERNET。
- 新增/更新 Phase 7 性能、精度与最终限制文档；更新版本/构建说明。

### Verification

- Release APK 手动烟测（Android 16 x86_64 模拟器，无宿主音频）：启动/首页正常；真实录音 14s 自动保存并进详情；真实 UI 连续录音 **05:24** 后保存成功，无崩溃/OOM。`apksigner` 验证 v2 签名（Android Debug 证书）；`aapt2` 确认无 INTERNET。
- 长会话性能（`PerformanceLongSessionAndroidTest`，**OK 1 test，120.226 s**）：准备 368ms（缓存）、初始化 3,816ms、300s 音频 wall 115,645ms、进程 CPU 124,475ms、RTF **0.3611**、300 窗口；初始化后 PSS 1,350,917KB、会话后 1,119,673KB（Native 约 1.02GB）；缓冲峰值 74,880 samples。
- 5 分 24 秒真实 UI 录音（release）：中途/结束 PSS 1,258,590KB/1,250,960KB；末尾 CPU 采样约 47%（32% user+15% kernel）；电池 100%→100%、25℃（模拟器电池不具代表性）。
- 精度（`Phase7AccuracyAndroidTest`，**OK 1 test，131.502 s**）：中文基础 6 段 CER **7.21%**、英文基础 4 段 WER **5.21%**、中文语速 4 段 CER **3.57%**、英文语速 6 段 WER **7.04%**、中文噪声 4 段 CER **8.13%**、英文噪声 6 段 WER **12.72%**；构造中英连续段 CER 8.25%/WER 13.64%，边界丢失英文开头 “And so my”。首次非空输出均在音频 1s。
- 最终回归（引擎缓冲优化后，debug/test APK）：JVM **86/86**；Lint **0 errors / 8 warnings**；Room **9/9（0.621 s）**；UI flow **3/3（15.98 s）**；导航 **6/6（16.604 s，撤销 RECORD_AUDIO）**；离线管线 **7/7（21.479 s）**；离线录音 UI **1/1（11.33 s）**。
- 最终构建：debug APK **298,362,836 bytes**、test APK **5,818,306 bytes**、release APK **285,580,186 bytes**；JVM 86/86。

### Not yet done / risks

- **未完成最终验收**：无物理 ARM64 真机、无真实麦克风中文/英文/中英混合语音演示；无真实环境噪声/自然中英混说固定大语料（当前仅 6 中文/4 英文/1 构造混合真实录音 + 合成派生语速/噪声各 10）；模拟器电池不能用于真实耗电结论。
- 应用 PSS ~1.2–1.35GB，低内存设备存在 OOM/被系统回收风险；首次输出约 1s，未达 P95 ≤500ms 目标；中文流式结果有跨窗重复，自然句内混说未解决。
- Release APK 使用 debug keystore 签名，只能本地验收；SenseVoice 上游许可证需发布前法务复核；原始音频保存仍未启用。
- 物理设备上的蓝牙/有线耳机、来电、音频焦点、扬声器回声、发热与长时稳定性未验证。

## [Unreleased] - 2026-12-17 · Phase 6 模块集成与离线端到端验证

### Added

- `RecordingViewModel` 增加异常中断自动收尾：观察 `AudioRecorder.state` 与 ASR 引擎错误；读取失败/权限撤销/窗口失败时自动排空音频、`finishSession` 并保存已确认文字；完全无确认文字时显示 Error 且不创建空便签。覆盖 `start()` 后、进入 Recording 之前就失败的竞态（设置 Recording 后重查状态）。
- `RecordingViewModel` 增加可注入 `engineFactory` / `recorderFactory` 测试接缝（生产默认不变），使真实引擎/自动保存/Room 能在测试中被端到端驱动。
- `RecordingPipelineAndroidTest`（7 个用例）：真实 SenseVoice 引擎 + 生产 ViewModel/AudioRecorder/NoteAutoSaver/Room + WAV 输入适配器的中文/英文真实录音识别、AudioRecord 读取失败恢复、引擎中途失败恢复、ModelUnavailable、真实 AudioRecord 路径、无 INTERNET 断言。
- `MementoRecordingUiAndroidTest`（1 个用例）：真实 `MainActivity` → 权限 → `RecordingScreen`（真实 AudioRecord + 模型）→ 停止保存 → NoteDetail 的 UI 全链路。
- `app/src/androidTest/assets/phase6/fleurs_en_01.wav`（Google FLEURS，CC-BY-4.0，仅测试）与 `expectations.json`；`phase6/README.md` 复现说明。

### Fixed

- 修复中断恢复边界：快速音频源在 `RecordingViewModel` 更新 Recording 状态前就失败时，之前会错过错误；现在在进入 Recording 后重查 `AudioRecorder.state`，触发自动收尾。
- 测试夹具等待时长由“少一个 20ms 块”改为等待整个夹具（3480ms），避免提前停止造成 3460ms 与内容尾部丢失。
- 测试代码：`RecognitionPreferences` 在 instrumentation 测试中使用 `testContext.applicationContext` 为空导致 NPE，改用 `targetContext`；公开接口 `AudioRecorder.android` 扩展 import；JUnit 用例显式 `Unit` 返回；移除未使用辅助函数。

### Verification

- JVM 单元测试：**86/86**（未新增 JVM 用例，Phase 6 主要验证 Android 真实链路）。
- 飞行模式离线（`airplane_mode_on=1`）：
  - `RecordingPipelineAndroidTest` **7/7，19.762 s**；
  - `MementoRecordingUiAndroidTest` **1/1，9.83 s**。
- 同次最终回归（离线关闭）：`NoteDatabaseAndroidTest` **9/9（0.387 s）**、`MementoUiFlowTest` **3/3（13.545 s）**、`MementoNavigationTest` **6/6（14.379 s）**（导航前撤销 RECORD_AUDIO）。
- 真实识别回归：中文 CosyVoice 经生产 ViewModel/引擎/自动保存/Room 得 **CER 0.0**（3480 ms，1 条便签，Home/History/Search 命中）；英文 FLEURS `fleurs_en_01` 得 **WER 5.26%**（10560 ms）；AudioRecord 读取失败恢复中文 **CER 0.0**；引擎中途失败恢复“已确认的恢复文字”。
- 真实 AudioRecord 生产路径（模拟器无宿主音频输入）：录音 3008 ms、保存 1 条便签，模型输出“。”等真实短标点；`MementoRecordingUiAndroidTest` 走通真实 UI/权限/录音/停止/详情。
- 权限断言：manifest 不含 `INTERNET`；启用 `RECORD_AUDIO`。
- 最终构建：`:app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug` 成功；Lint **0 errors / 8 warnings**；Debug APK **298,646,669 bytes**（含模型），SHA-256 `4d691506249f6719662c02caabc1317bc6baceea95a701338fcdbb53838c0e3f`；测试 APK **1,918,361 bytes**。

### Not yet done / risks

- 模拟器没有真实麦克风语音输入：真实 AudioRecord 路径仅验证了静音下的采集/保存/UI 链路；真实中文/英文/中英混合语音的麦克风演示与物理 ARM64 性能/内存/功耗仍待 Phase 7。
- 中文/英文各仅回归一段真实录音，不是大规模准确率结论；Phase 7 仍需固定测试集（中文 30/英文 20/混合 20/语速 10/噪声 10）。
- 长时间录音（5 分钟以上）、断网后数据持久化以外的离线场景、耳麦/蓝牙/来电/音频焦点、原始音频保存仍未完成；SenseVoice 许可证发布前需复核。
- 完整仪器套件（导航+音频+引擎+Room+UI flow+集成）仍未在单次进程中统一联跑；Phase 6 各类分别运行全部通过。

## [Unreleased] - 2026-12-17 · Phase 5 完整 UI 与 ViewModel 接线

### Added

- 录音：`RecordingScreen`、`RecordingViewModel`、`RecognitionPreferences`（本地语言偏好）；真实 `AudioRecord` → 无丢弃 `onChunk` 队列 → SenseVoice → confirmed/partial 实时文本；真实 RMS 音量条、计时；权限理由/系统授权/设置引导；模型/处理/保存错误态与保存重试；每 1.5 s 周期保存已确认文字，停止/返回时排空音频并最终保存。
- 首页：`HomeViewModel` + 最近记录横向卡片（Room Flow，最多 5 条）；点击进入详情；真实搜索/历史/设置入口。
- 便签详情/编辑：`NoteDetailViewModel` + `NoteDetailScreen`；标题/正文编辑 450 ms 防抖自动保存、离开前 flush、保存状态/错误展示；复制；带确认的真实删除。
- 历史：`HistoryViewModel` + `HistoryScreen`（今天/昨天/更早，真实 Room 分组）。
- 搜索：`SearchViewModel` + `SearchScreen`（120 ms 防抖、标题/正文匹配、关键词高亮、清除、空/无结果状态）。
- 设置：`SettingsViewModel` + `SettingsScreen`（语言选择并持久化、删除全部便签确认与执行、模型状态/运行时/版本/隐私声明）。
- 公共 UI：`MementoTopBar`、`NoteCard`、`EmptyState`、`Formatters`、`MementoPrimaryButton`；新增 `ic_close/ic_copy/ic_delete` 线性图标与全部界面字符串。
- `DeleteAllNotesUseCase`；`AudioRecorder.onChunk` 同步回调（供录音队列不丢音频）；`RecognitionPreferences` 加入 `AppDataContainer`。

### Changed

- `MementoApp` 每组合创建 `AppDataContainer`；`MementoNavHost` 为 Home/Recording/History/Search/Settings/NoteDetail 创建真实 ViewModel 并接线；移除 `PlaceholderScreen` 与占位字符串。
- 更新界面字体子集（新增文案后约 191 KB/字重，字符集 348）；补充 Phase 5 真实页面设计、文档与截图。
- 标题生成（`NoteTitleGenerator`）同时清理两端句末标点，只有标点时回退“语音便签”；编辑时的标题/正文保存与录音草稿复用同一 Room 便签。

### Fixed

- **导航线程问题**：详情编辑/删除后从 Room 回调线程调用 `onBack()` 在 UI flow 测试中触发 `Method setCurrentState must be called on the main thread`；改为 `withContext(Dispatchers.Main.immediate)` 后进行导航/Toast。
- **设置布局**：模型状态/推理运行时等较长右值会挤压标题换行；新增 `valueOnNextLine` 使长值显示在标题下方，截图复核。
- **Lint 错误**：设置页 `LocalContext.current.getString()` 触发 `LocalContextGetResourceValueCall`，改用 `LocalResources.current`；清理 11 条未使用字符串、`UseKtx`、`ModifierParameter` 警告，Lint 回到 0 errors / 8 warnings（仅依赖版本提示与既有 `ObsoleteSdkInt`）。

### Verification

- JVM 单元测试：**86/86** 通过（新增 AudioRecorder 回调 1、标题标点 1、DeleteAllNotes 2）。
- Android 真实测试：`NoteDatabaseAndroidTest` **9/9（1.238 s）**；`MementoUiFlowTest` **3/3（20.930 s）**；`MementoNavigationTest` **6/6（22.787 s）**。
- 手动真实录音（Android 16/API 36 模拟器，无宿主音频输入）：授权 → 自动准备/聆听 → 真实识别文本与音量波形 → 结束自动保存 → 详情；录音中 `sqlite3` 查到同一草稿，`am force-stop` 后重开首页仍显示草稿。
- 最终构建：`BUILD SUCCESSFUL`；`assembleDebug / assembleDebugAndroidTest / testDebugUnitTest / lintDebug`。Debug APK **298,568,269 bytes**（含模型；SHA-256 `68aa1e929b2c17b2f1e929b36683f9db46d8f1c263beb884d33ffa3130fce6c8`）；测试 APK **1,527,544 bytes**。

### Not yet done / risks

- 可选原始音频保存未启用；`audioPath` 清理仅经测试文件验证。
- 物理 ARM64 设备的长时间识别性能、内存/功耗、麦克风占用/来电打断/音频焦点尚未验证；SenseVoice 上游许可证需发布前复核。
- 模拟器无音频输入时真实模型可能输出单个词/标点（如“被”“。”）；周期草稿在强制退出后会留下未完成便签（设计取舍）。
- 完整仪器套件仍未合并为一次运行（导航/音视频/引擎组合的模拟器稳定性问题仍在）；Phase 5 最终版已分别通过 Room、UI flow、导航测试。

## [Unreleased] - 2026-12-17 · Phase 4 数据库与便签系统

### Added

- 领域层：`Note`、`HistoryGroup/HistorySection`、`NoteRepository` 契约；`NoteAutoSaver`、`EditNoteUseCase`、`DeleteNoteUseCase`、`SearchNotesUseCase`、`ObserveRecentNotesUseCase`、`ObserveHistoryUseCase`、`NoteTitleGenerator`。
- 数据层：`NoteEntity`（notes 表）、`NoteDao`、`AppDatabase`（`memento.db` v1）、`NoteRepositoryImpl`/映射、`AppDataContainer`；Room schema 导出 `app/schemas/com.memento.data.database.AppDatabase/1.json`。
- Room 2.7.2 + KSP 2.2.21-2.0.5 依赖与 KSP schema 导出配置。
- 自动保存：首次非空进度创建一条便签、后续/最终结果更新同一 id；空白进度不覆盖草稿；失败保留草稿 id 可重试；结束时空内容回退默认标题且不丢已保存文本；自动标题取首句（最多 24 code point）。
- 编辑/删除/搜索/历史：编辑保留 createdAt、更新 updatedAt；删除时 best-effort 清理受管音频文件；标题+正文搜索（ASCII 大小写不敏感、`%`/`_` 字面匹配）；历史按本地创建日期分为今天/昨天/更早；最近记录按 updatedAt 倒序。
- 测试：新增 31 个 JVM 用例（总数 82/82）和 9 个真实 Room/SQLite instrumentation 用例（`NoteDatabaseAndroidTest`，9/9，0.903 s）。

### Changed

- README、ARCHITECTURE、DATABASE_SCHEMA、TEST_PLAN、TEST_REPORT、DEVELOPMENT_LOG 同步 Phase 4 实现与测试；`DATABASE_SCHEMA.md` 从待编写占位改为实际 schema/DAO/Repository/用例说明。

### Verification

- 真实数据库测试覆盖：全字段 CRUD、Flow 反应、排序/limit、搜索、编辑、自动保存真实落库、历史分组、受管音频清理、24 路并发插入、文件数据库关闭/重开持久化。
- 最终构建 `:app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug` 成功；JVM 82/82；Lint 0 errors / 8 warnings（版本更新提示 + 既有 ObsoleteSdkInt）。
- Debug APK 298,034,212 bytes（含模型资产；SHA-256 `cff56f577452945a798f6c159a437709b082612da7218207f53c89afab48749f`）；测试 APK 1,503,785 bytes。

### Not yet done / risks

- 录音 ViewModel 的周期性 `saveProgress` 调度、编辑器防抖自动保存、首页/录音页/详情/历史/搜索/设置 UI 接线和删除确认属 Phase 5；当前数据库模块尚未被 UI 使用。
- 数据库 v1 尚无迁移路径；后续 schema 变更需显式 Migration + migration 测试（未启用破坏性重建）。
- 搜索未使用 FTS/中文分词（当前为字面子串）；可选原始音频保存未启用；物理音频清理仅以测试文件验证。
- Phase 1/2 记录的模拟器导航测试 `ActivityScenario`/ANR 联跑问题仍在；Phase 4 真实 Room 测试单独运行通过。

## [Unreleased] - 2026-12-16 · Phase 3 本地 ASR 推理与流式识别

### Added

- `speech/preprocessing`：纯 Kotlin Kaldi fbank + 官方 LFR(7,6) + CMVN；`CmvnJsonParser`。
- `speech/decoder`：`SenseVoiceTokens` 解析、CTC 贪心解码（去重/去 blank/过滤特殊 token）、60 ms token 时间戳、语言标签识别、▁→空格/CJK 空格清理。
- `speech/inference`：`SenseVoiceModelRunner` 契约与 `TfliteSenseVoiceModelRunner`（LiteRT `Interpreter.runSignature`，按帧数选 `sv_63/125/250/500`，输入/输出 buffer 复用、行级 argmax）。
- `speech/engine`：统一 `AsrEngine` 接口、状态/错误、`RecognitionResult(confirmedText, partialText, isFinal)`、性能统计、1 s tick × 3.7 s 尾部窗口调度、0.7 s 右上下文保护的稳定前缀合并、异常保留 confirmed 文本、生命周期与多段会话。
- `speech/model`：`SenseVoiceAndroidRuntime` 从 APK `assets/asr/` 安装 257 MB 模型到内部存储（一次复制、版本标记），读取 tokens/cmvn 并组装引擎；缺模型报告 `MODEL_UNAVAILABLE`。
- Gradle `syncAsrAssets` 任务将 `.tools/models/sensevoice-small/` 的模型/tokens/cmvn 复制到生成 assets；LiteRT 2.1.6 从 `androidTest` 提升为正式 `implementation` 依赖。
- `phase3/` 验证资料：`make_fixtures.py`、特征/音频测试夹具、`phase3/README.md`。
- 测试：新增 23 个 JVM 用例（`KaldiFbankTest` 5、`SenseVoiceDecoderTest` 6、`SenseVoiceTranscriptAssemblerTest` 6、`SenseVoiceStreamingEngineTest` 6），JVM 总数 **51/51**；新增 `SenseVoiceEngineAndroidTest` 真实模型设备端 E2E。

### Findings

- 特征一致性（cosyvoice_zh，55,680 samples → 346 fbank / 58 LFR 帧）：Kotlin fbank 对 Phase 1 Python 参考最大绝对误差 **1.94e-4**；LFR+CMVN **2.79e-5**。
- 设备端真实模型测试（Android 16 / API 36 / x86_64，LiteRT 2.1.6，4 线程）：`OK (1 test)，11.349 s`。两段连续会话最终转写对 Phase 1 参考归一化 **CER 0%**：CosyVoice 3.48 s → 4 窗口、feature 142 ms、inference 1,392 ms、RTF 0.4408；FLEURS zh_01 10.38 s → 11 窗口、feature 348 ms、inference 3,548 ms、RTF 0.3753。
- 带模型 debug APK 约 **298 MB**（模型 257 MB，未入库；构建前需 `python phase1/fetch_models.py`）。

### Changed

- README、ARCHITECTURE、MODEL_REPORT、MODEL_INTEGRATION、TEST_PLAN/TEST_REPORT、DEVELOPMENT_LOG 同步 Phase 3 实现与实测；`MODEL_INTEGRATION.md` 已从占位清单补全为实际集成说明。

### Not yet done / risks

- `AudioRecorder` → 引擎的实时会话接线与录音页 UI 仍是 Phase 5/6；当前仅在测试中以 20 ms 分块驱动引擎。
- 未在 ARM64 物理设备上测性能/峰值内存/长时间会话；无 VAD、音频按会话完整保留在内存中。
- SenseVoice 上游 FunASR MODEL_LICENSE 仍需发布前复核；完整仪器套件的导航用例仍有模拟器 ActivityScenario/ANR 稳定性问题，Phase 3 引擎测试单独运行通过。

## [Unreleased] - 2026-12-15 · Phase 2 音频采集

### Added

- `speech/audio` 独立音频采集模块：16 kHz 单声道 PCM16、20 ms 分块、5 s 环形缓冲、RMS/峰值/DBFS 音量、`StateFlow<AudioRecorderState>` 与 `SharedFlow<AudioChunk>`、权限检查、停止/释放/错误状态。
- `AudioInput` / `AudioInputFactory` 抽象与 Android `AudioRecord` 实现；生产入口 `AudioRecorder.android(context)`，采集循环运行在 IO dispatcher，不阻塞调用线程。
- Manifest 新增 `RECORD_AUDIO`（仅此权限；无 `INTERNET`）。
- 24 个 JVM 音频单元测试（`AudioConfigTest` 5、`AudioRecorderTest` 8、`PcmAudioTest` 6、`PcmRingBufferTest` 5）；`AudioRecorderAndroidTest` 真实 `AudioRecord` 冒烟测试（需麦克风与运行时权限）。
- 实测：Android 16 API 36 x86_64 模拟器开启宿主音频后，真实 `AudioRecord` 采集 5 个分块 / 1,600 samples，输入近静音（RMS -91.3 ~ -77.5 dBFS），验证开始、读取、停止与释放；流程见 `docs/TEST_REPORT.md` §12。

### Changed

- 项目负责人确认 Phase 1 方案 A（SenseVoice-Small Q8 LiteRT，分桶 CTC + 滑窗）；README/ARCHITECTURE/MODEL_REPORT/MODEL_INTEGRATION 状态同步。
- 录音页 UI、运行时权限请求弹窗与设置引导仍属 Phase 5；当前 App 首页麦克风继续进入占位页，不会开始录音或识别。
- 尚未验证：物理设备麦克风语音内容、麦克风被占用、来电打断、音频焦点变化与真实硬件上的权限拒绝流程。

## [Unreleased] - 2026-12-15 · 选型确认与提交规范

### Changed

- 项目负责人确认采用 **方案 A**：SenseVoice-Small Q8 LiteRT（分桶 CTC + 滑窗）；方案 B（Nemotron 原生流式）与方案 C（Qwen3-ASR-0.6B）保留为后续备选；Phase 2 音频采集启动。
- Git 提交信息统一采用 **约定式提交（Conventional Commits）**：`类型(范围): 中文描述`；此前 3 条提交已改写为 `chore(init)`、`feat(ui)`、`test(asr)` 前缀（内容与树对象不变），并修正了 Phase 1 提交正文中的字面 `\n` 转义。

## [Unreleased] - 2026-12-15 · Phase 1 ASR 模型验证

### Added

- `phase1/` 可复现验证套件：Whisper-Tiny/Base 与 SenseVoice-Small 的桌面 LiteRT 推理（预处理、解码、计时、内存）、真实音频 benchmark、分窗流式模拟、Android 向量生成。
- 11 段真实测试音频（5 段 FLEURS 普通话、3 段 FLEURS 英文、JFK 演讲、CosyVoice 中文 prompt、1 段构造中英混合）与来源/许可说明（FLEURS CC-BY-4.0 等）。
- 模型获取脚本 `phase1/fetch_models.py` 与 `phase1/models/README.md`（URL、字节数、SHA-256、许可与仅调研候选）。
- Android 兼容性测试 `Phase1TfliteCompatTest`（仅 `androidTest` 引入 LiteRT 2.1.6）：在 Android 16 模拟器上验证 SenseVoice `sv_63` 与 Whisper-Tiny `encode`/`decode`，token 与桌面 LiteRT Python 2.4.1 完全一致（3/3 通过）。
- 完整 [`docs/MODEL_REPORT.md`](MODEL_REPORT.md)：候选调研、实测精度/时延/RTF/内存、流式与混合语言差距、许可证记录与选型决策请求。

### Findings

- Whisper-Tiny/Base（41/77 MB）英文可用，但中文 CER 约 29–31%（宏平均），不作为中文优先主模型；分窗流式在 5 s 窗/1 s 步进下 Base 追不上实时。
- **SenseVoice-Small Q8（257 MB）** 中文 CER 3.13%、英文 WER 5.77%，速度明显更快（分窗流式 RTF 0.206）；推荐首选，但非原生流式、单窗中英混合只能转写一种语言、上游许可证为自定义 FunASR MODEL_LICENSE（需确认）、内存开销较高。
- Qwen3-ASR-0.6B（约 794 MB/960 MB）、Nemotron-3.5-ASR-Streaming-0.6B（约 1.26 GB，真流式）仅完成调研；TensorFlowASR 官方无中文预训练权重；未用 ONNX/云端/系统识别替代。

### Changed

- README 与相关文档同步 Phase 1 结果、待确认事项与复现方式；正式 App 仍未接入 ASR 运行时或模型。
- 后续 Git 提交信息统一使用中文；此前的提交信息已改写为中文（内容不变）。

## [Unreleased] - 2026-12-15 · UI 质感升级（Phase 0 迭代）

### Added

- 品牌与展示字体：Instrument Serif（拉丁品牌词）+ Noto Serif SC 子集（400 / 500 / 600，中文 / 拉丁编辑感标题），均为 SIL OFL 1.1；许可证随 APK 打包在 `assets/licenses/`。
- `scripts/build_fonts.py` 可复现字体管线：下载上游变量字体、实例化三档字重、按 `strings.xml` 字符集子集化并同步许可证（每档约 138 KB，完整字体约 25 MB）。
- `Fonts.kt`、`Motion.kt`、`MementoTextStyles` 与新增颜色 token（`AccentLight`、`AccentShade`、`SurfaceWarm`、`RimLight`、`Transparent`）。
- 自绘 1.8dp 圆头线性图标：麦克风、搜索、历史、设置、返回与四角星芒。
- 首页一次性错峰入场、麦克风呼出细环（3.2s）+ 静态径向柔光、按压弹簧缩放 / 阴影收拢 / 轻触感、图标按钮弹簧按压、悬浮底部 Dock 与按压反馈。
- 占位页轨道环 + 暖白圆盘 + 星芒装饰与 22s 环绕圆点；转场加入 0.985 → 1 微缩放与更长减速曲线。

### Changed

- 首页排版升级：Instrument Serif `Memento.` 字标、衬线日期、30sp 衬线主问题、14sp 宽字距副文案、18sp 衬线分区标题、衬线空状态文案；正文 / 控件继续使用系统 Sans。
- 主视觉与尺寸调整：麦克风按钮 136 → 140dp、光晕舞台 164 → 168dp、顶栏 56 → 64dp；新增 56dp 悬浮入口与 112dp 占位页装饰。
- 图标按钮由 Material `IconButton` 改为柔和圆形自绘按钮（暖白半透明底 + 发丝描边 + 轻暖阴影 + 弹簧按压）。
- 导航转场更新为 340ms 进入 / 200ms 退出，`MementoMotion.Emphasized` / `Standard` 曲线。

### Fixed

- 字体下载源不稳定：脚本增加镜像回退（ghfast / gh-proxy）与文件完整性校验，避免把未完成的字体缓存当作完整文件。

## [0.1.0] - 2026-12-15 · Phase 0 项目初始化

### Added

- 可构建的 Android 原生工程骨架：Kotlin 2.2.21、Jetpack Compose、Gradle Kotlin DSL、Version Catalog、Gradle Wrapper 8.14.3。
- 设计系统 `core/designsystem`：暖米白色板与派生可读色、系统字体排版、间距 / 圆角 / 触控尺寸 token、Material 3 固定 Light 主题。
- 基础首页 `HomeScreen`：Memento 品牌词、当天日期、搜索入口、欢迎文案、136dp 麦克风按钮（2.4s 轻呼吸光晕）、最近记录空状态、历史 / 设置入口。
- 导航框架 `MementoNavHost`：Home / Recording / History / Search / Settings / NoteDetail 路由，淡入 + 短距离滑动页面过渡；除 Home 外均为如实标注的占位页。
- 自适应应用图标（暖棕底 + 圆角 M 字标）与 monochrome 版本。
- `MementoIconButton`、`PlaceholderScreen`、`TestTags` 等基础组件与测试语义常量。
- 单元测试 `MementoDestinationTest`（4 个用例）与 Compose 导航仪器测试 `MementoNavigationTest`（6 个用例）。
- 文档：README、PRD 摘要、ARCHITECTURE、UI_DESIGN、TEST_PLAN、TEST_REPORT、DEVELOPMENT_LOG、CHANGELOG，以及 MODEL_REPORT / MODEL_INTEGRATION / DATABASE_SCHEMA 的待办骨架。
- `scripts/build.sh`：在 Git Bash / MSYS2 下通过直接调用 JVM 启动器绕过 `gradlew` 类路径问题，并使用项目内 `.gradle-home` 等隔离目录。

### Changed

- 构建时固定 `buildToolsVersion = "36.1.0"`，与已安装 SDK 对齐，避免自动下载 Build-Tools 35。
- 关闭系统自动备份与设备迁移（`allowBackup=false` + backup / data extraction rules），符合本地隐私定位。

### Security / Privacy

- Manifest 不声明 `INTERNET`、`RECORD_AUDIO` 等任何权限（Phase 0 尚无音频采集）。
- 核心功能未接入任何云端 ASR 或系统 `SpeechRecognizer`；界面不展示任何伪造识别结果或假便签。

### Known limitations

- 实时录音、TFLite / LiteRT 推理、Room 数据库与完整便签功能尚未实现（按计划在 Phase 1–5 完成）。
- 芯片 / 性能只在模拟器环境验证；尚未在实体设备上测试。
- Android Studio 自带 JBR 25 高于 Gradle 8.14.3 支持范围，需要手动指定 JDK 17–24 作为 Gradle JDK。
