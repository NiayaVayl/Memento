# Memento · 开发日志

## 2026-12-15 · Phase 0：项目初始化

### 1. 启动时环境检查

- 工作目录：`C:\Users\EvanVayl\Desktop\Memento`，初始仅含 `writing-block.md`（完整项目开发方案与任务书，1561 行）。
- 操作系统：Windows 11（10.0.26200）。
- Java：默认 PATH 为 Oracle JDK 24.0.2；Android Studio 2026.2.1 自带 JBR 25.0.3；IntelliJ IDEA 2025.2.1 自带 JBR 21.0.8。
- Android SDK：`D:\Android\Sdk`，已安装 Platform `android-36`、Build-Tools `36.1.0`、platform-tools 37.0.1、emulator 37.2.12.0；系统镜像 `android-36;google_apis;x86_64` 与 `google_apis_playstore;x86_64`。
- 加速：WHPX 已安装并可用。
- 网络：`services.gradle.org` 连接超时；`dl.google.com`、`maven.aliyun.com`、`repo.huaweicloud.com`、`repo.maven.apache.org` 可达。
- Gradle 未安装；系统无全局 Gradle 缓存。
- 现有 AVD `medium_phone` 4GB，但原 `.android` 目录不在当前沙箱可写范围。

### 2. 版本矩阵决策

选择经过验证、相互兼容的稳定组合：

- Android Gradle Plugin **8.13.2**、Gradle **8.14.3**、Kotlin **2.2.21**、Compose Compiler 插件 **2.2.21**。
- Compose BOM **2025.12.01**（Compose UI 1.10.0 / Material3 1.4.0）、Navigation Compose **2.9.7**、Lifecycle **2.9.4**、Activity Compose **1.12.2**、Core KTX **1.17.0**、Coroutines **1.10.2**。
- compileSdk/targetSdk **36**、minSdk **26**、Build-Tools **36.1.0**。
- 决策原因：这是当前可获取的最新一轮稳定 8.x AGP 兼容组合；未选择 AGP 9.x，因为其引入内置 Kotlin 与新 DSL，Phase 0 优先保证最小可运行与版本可控。
- 代价：Android Studio 自带的 JBR 25 超出 Gradle 8.14.3 的 JDK 支持范围，构建统一使用 JDK 21（并在 README/ARCHITECTURE 中说明）。

### 3. 工程初始化记录

1. 创建 `settings.gradle.kts`、根 `build.gradle.kts`、`gradle/libs.versions.toml`、`gradle.properties`、`app/build.gradle.kts`、`app/proguard-rules.pro`。
2. 仓库配置优先阿里云镜像，保留 `google()`/`mavenCentral()`/`gradlePluginPortal()` 回退；Gradle Wrapper 的 distributionUrl 指向华为云镜像（`gradle-8.14.3-bin.zip`），可按注释切换官方地址。
3. 生成了 Gradle Wrapper（`gradlew`、`gradlew.bat`、`gradle/wrapper/gradle-wrapper.jar`、`gradle-wrapper.properties`）。
4. 目录结构：`app/src/main/java/com/memento/{app,navigation; core/common; core/designsystem/{component,icon,theme}; presentation/{common,home}}`，测试在 `app/src/test` 与 `app/src/androidTest`，文档在 `docs/`。
5. 设计系统：`Color.kt`（规范 9 色 + 2 个对比度派生色 `AccentDeep`、`SecondaryTextDeep`）、`Type.kt`、`Dimens.kt`、`Shapes.kt`、`Theme.kt`。
6. 首页 `HomeScreen`：品牌词 + 中文日期、搜索入口、欢迎语、136dp 麦克风按钮（164dp 呼吸光晕 2.4s 循环）、最近记录空状态卡片、历史/设置底部入口；全部使用字符串资源与语义 tag。
7. 导航：`MementoDestination`（6 个目的地，详情路由 `note/{noteId}` 为 `Long` 参数）+ `MementoNavHost`（字符串路由、300/180/240/260ms 页面过渡）；非 Home 路由均为 `PlaceholderScreen`，不提供假功能。
8. 自适应图标：暖棕底 + 圆角 M 线标；添加 monochrome 版本、`backup_rules.xml` 与 `data_extraction_rules.xml`，关闭自动备份。
9. 测试：`MementoDestinationTest` 4 个单元测试；`MementoNavigationTest` 6 个 Compose 仪器测试（`createAndroidComposeRule<MainActivity>()`）。
10. 文档：PRD 摘要、ARCHITECTURE、UI_DESIGN、TEST_PLAN、TEST_REPORT、CHANGELOG、README，以及 MODEL_REPORT / MODEL_INTEGRATION / DATABASE_SCHEMA 待办骨架。

### 4. 遇到的问题与解决

| 问题 | 现象 | 解决 |
|---|---|---|
| 沙箱禁止写 `C:\...\Temp` 与 `D:\Android\.gradle` | Gradle 初始化 native services 失败/无法下载 | `scripts/build.sh` 将 `GRADLE_USER_HOME`、`TMP/TEMP`、`ANDROID_USER_HOME` 指向项目内 `.gradle-home`、`.tmp`、`.android-home`（均 gitignore） |
| `gradlew` 在 Git Bash 下类路径转义失败 | `Unable to access jarfile C;/Users/...` | 通过 `java -classpath gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain` 直接调用 Wrapper（封装在 `scripts/build.sh`） |
| Gradle Wrapper 生成任务在受限环境卡住 | 任务停在 `:wrapper` | 使用 `--offline` + 显式 distributionUrl + 项目内 GRADLE_USER_HOME + `--no-watch-fs`；后来使用直接 JVM 启动方式稳定完成 |
| 沙箱导致 Kotlin/Gradle 文件监听线程报错 | `Couldn't open current thread, error = 5`（File watcher server） | 使用 `--no-watch-fs`；不影响构建结果（确认非构建失败原因） |
| AGP 默认要求 Build-Tools 35.0.0 | 自动安装到 `D:\Android\Sdk` 失败（不可写） | `app/build.gradle.kts` 固定 `buildToolsVersion = "36.1.0"` 与已安装版本对齐 |
| Kotlin 编译 `Unresolved reference 'R'` | `namespace = com.memento.app`，源码却 `import com.memento.R` | 三个文件改为 `import com.memento.app.R` |
| `Shapes.kt` 缺少 `dp` 导入 | `Unresolved reference 'dp'` | 补充 `import androidx.compose.ui.unit.dp` |
| Lint error `LocalContextGetResourceValueCall` | `rememberTodayLabel` 在 `remember` 内使用 `context.getString` | 改用 `stringResource` / `stringArrayResource`（配置变化可正确重组） |
| Lint 警告缺失 `dataExtractionRules` | `allowBackup` 在 Android 12+ 弃用 | 添加 data extraction / full backup 规则并保持 `allowBackup=false`；补充 `fullBackupContent` 后警告消除 |
| 图标移至 `mipmap-anydpi` 后 AAPT 报资源缺失 | `resource mipmap/ic_launcher not found` | 回退到标准 `mipmap-anydpi-v26` 目录；保留 Lint `ObsoleteSdkInt` 警告并在测试报告说明 |
| 模拟器 sandbox 拒绝 netsim / `.android` | `netsim daemon failed to start: 拒绝访问`，或反复写 `C:\Users\EvanVayl\.android\emu-last-feature-flags...` 失败 | 设置 `ANDROID_EMULATOR_HOME`/`ANDROID_USER_HOME`/`ANDROID_AVD_HOME` 到工作区；在本机环境对模拟器启动放宽权限 |
| 首次模拟器 1080×2400 AVD 在并行重负载下 SystemUI ANR、黑屏 | `mCurrentFocus=Application Not Responding: com.android.systemui`，输入无效 | 重建工作区 AVD，改为 720×1280/320dpi、4 核、2GB；干净启动并避免启动期间并行构建；75s 完成启动后稳定 |
| Phase 0 截图缺少状态栏图标 | 首次 AVD 中 SystemUI ANR 导致 | 轻量 AVD 干净启动后状态栏正常显示（见最终截图） |
| `:app:connectedDebugAndroidTest` UTP 失败 | `Fatal error while executing main with args`、`Failed to receive the UTP test results` | 已确认 APK 与测试用例正常；改用 `adb shell am instrument` 运行同一测试 APK，6/6 通过；UTP 宿主问题记录为未解决工具链问题 |

### 5. 验证摘要

- `:app:assembleDebug`、`:app:assembleDebugAndroidTest`、`:app:testDebugUnitTest`、`:app:lintDebug`：全部成功（最终组合 39s；单元 4/4；Lint 0 errors / 4 warnings）。
- 模拟器 `memento_api36`（Android 16 / API 36）：安装 Success；冷启动 Status ok；前台 Activity 正确；无崩溃。
- `am instrument`：6/6 导航测试通过（12.697s）。
- 权限：仅 AndroidX 自动生成的 `com.memento.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`；无 INTERNET / RECORD_AUDIO。
- 飞行模式强制停止后重启：启动成功、焦点正确、无崩溃。
- 截图：`docs/screenshots/phase0-home.png`、`docs/screenshots/phase0-placeholder.png`。

### 6. 未解决 / 遗留

- UTP 宿主启动失败导致 Gradle `connectedDebugAndroidTest` 无法产出报告；直接 adb 仪器测试通过，待后续在标准环境复测。
- 尚未在实体 Android 设备上验证。
- Phase 1 模型还未调研 / 验证；当前没有任何 TFLite 运行时依赖或模型文件。
- 详细问题与数据见 `docs/TEST_REPORT.md`。

### 7. 下一阶段计划（Phase 1：ASR 模型验证）

1. 按 `writing-block.md` 第 19–21 节重新调研候选端侧模型（TensorFlowASR / Qwen3-ASR / 其他轻量中文流式模型），不预设可用。
2. 对每个候选逐一核查：模型格式、输入输出张量、预处理与词表、解码方式、流式状态、许可证、体积、内存与 Android/TFLite / LiteRT 兼容性。
3. 准备真实中文普通话、英文、中英混合测试音频，在桌面端完成真实推理并记录 CER/WER 或人工核对结果。
4. 验证候选模型在 Android 模拟器上的 TFLite / LiteRT Interpreter 加载与性能（或桌面端与 Android 交叉验证后给出风险结论）。
5. 输出完整 `MODEL_REPORT.md`；若不合格，提交模型风险报告等待技术路线决策，不擅自更换框架或进入完整实现。

> Phase 1 启动前需要 Phase 0 验收确认。

---

## 2026-12-15 · UI 质感升级（Phase 0 迭代）

### 1. 目标

根据用户反馈“UI 设计更高级一点，从字体、交互入手，做丝滑的动效与精致的字体”，在不改变 Phase 0 功能、权限与导航边界的前提下，升级字体、排版层次、图标、微交互与转场动效。

### 2. 决策与实现

- **字体策略**：采用“编辑感衬线 + 系统无衬线”的搭配，而不是整体替换系统 UI 字体。
  - 拉丁品牌词使用 **Instrument Serif**（OFL 1.1），`Memento.` 字标配 5dp 暖棕句点。
  - 中文/拉丁展示标题使用 **Noto Serif SC** 400 / 500 / 600 静态子集，许可证随包；标题更具书写感与品牌辨识度。
  - 正文、控件、标签与未来用户便签正文使用系统 Sans，保证任意字符集完整覆盖，避免 25MB 字体包拖累 APK 与启动。
- **字体管线**：新增 `scripts/build_fonts.py`：从 Google Fonts 下载 Noto Serif SC 变量字体与 Instrument Serif → 用 fontTools 实例化 wght 400/500/600 → 解析 `strings.xml` 收集字符（200 字符，含 ASCII 与标点）→ 子集化输出到 `app/src/main/res/font/` → 同步 OFL 许可证到 `assets/licenses/`。结果确定性提交，普通构建无需运行脚本。
- **设计 token**：新增 `Fonts.kt`、`Motion.kt`、`MementoTextStyles`；`Color.kt` 增加 `AccentLight` / `AccentShade` / `SurfaceWarm` / `RimLight` / `Transparent`；`Dimens.kt` 调整麦克风 140dp、光晕舞台 168dp、顶栏 64dp，新增 Dock 56dp、占位装饰 112dp、品牌句点 5dp。
- **图标**：将 Material 实心图标替换为自绘 1.8dp 圆头线性图标（麦克风、搜索、历史、设置、返回），新增四角星芒 `ic_spark`。
- **组件**：`MementoIconButton` 从 Material `IconButton` 改为 48dp 柔和圆形按钮（暖白半透明底 + 发丝描边 + 轻暖阴影 + 0.92 弹簧按压 + 轻触感）；移除水波纹，以缩放与色调变化作为反馈。
- **首页**：一次性错峰入场（顶栏 / 主问题 / 副文案 / 麦克风 / 最近记录 / 悬浮 Dock）；麦克风按钮带暖棕纵向渐变、顶部内侧高光、静态径向柔光、3.2s 呼出细环（0.94 → 1.16、透明度 0.30 → 0）、按压缩放 0.94 / 阴影 20 → 8dp / 遮罩 0.10 / 轻触感；空状态卡片带星芒与暖白渐变；底部改为 56dp 悬浮胶囊 Dock（历史 / 设置）。
- **占位页**：64dp 顶栏 + 柔和圆形返回按钮 + 24sp 衬线标题；中心装饰为 112dp 轨道环 + 76dp 暖白圆盘 + 星芒 + 22s 线性环绕的 6dp 圆点；内容一次性淡入上移。
- **转场**：`MementoNavHost` 使用 `MementoMotion`：进入 340ms 淡入 + 1/14 屏宽滑入 + 0.985 → 1 微缩放；退出 200ms 淡出；返回前页 300ms 淡入 + 1/18 左滑与微缩放 340ms，当前页 200ms 淡出 + 300ms 右滑。
- **布局微调**：首轮截图审查后发现主视觉与“最近记录”之间留白略紧，将光晕舞台 176 → 168dp、顶部/底部留白 12 → 8dp 后重新截图核对，呼吸空间更舒展且无溢出。

### 3. 遇到的问题与解决

| 问题 | 现象 | 解决 |
|---|---|---|
| GitHub raw 大文件下载不稳定 | 25MB `NotoSerifSC[wght].ttf` 首次下载卡在 0 字节，另一次在 5MB 处被中断；旧缓存残留不完整文件导致 `AssertionError` | 脚本改为多源回退（raw → ghfast → gh-proxy）、流式分块、`.part` 临时文件、最小文件体积校验（Noto ≥ 20MB、Instrument ≥ 50KB）；删除不完整缓存后重跑成功 |
| 子集字体是否覆盖全部中文 | 担心子集缺字导致豆腐块 | 用 fontTools 读取 cmap 校验：Noto 三档对 `strings.xml` + ASCII + 标点缺失 0；Instrument 仅用于拉丁品牌词，不做中文覆盖 |
| Kotlin 编译失败 `Unresolved reference 'animateFloat'` | 自定义无限动画缺少 `animateFloat` 扩展导入 | 在 `HomeScreen.kt` 与 `PlaceholderScreen.kt` 补充 `androidx.compose.animation.core.animateFloat` |
| 构建结束后 shell 不返回 | Gradle 守护进程继承管道，命令虽然 `BUILD SUCCESSFUL` 但工具等待超时 | 验证命令加 `--no-daemon`（单次构建后干净退出），并确认构建成功 |
| 首屏视觉间距偏紧 | 720×1280 小屏下麦克风光晕接近“最近记录”标题 | 略微缩小光晕舞台并减少顶部/底部留白，重新截图确认 |
| 字体资源是否真正打包 | 需要确认字体不是只在工作区 | 解包 APK 确认 `res/font/*.ttf` 与 `assets/licenses/*.txt` 存在，APK 中字体压缩后约 245KB 总增量可接受 |

### 4. 验证摘要

- 最终组合命令（`:app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug`）：**BUILD SUCCESSFUL in 1m 20s**。
- 单元测试：4/4 通过（0.04s）。
- Android Lint：0 errors / 4 warnings（3 条版本更新提示 + `mipmap-anydpi-v26` 的 `ObsoleteSdkInt`，与上一轮一致，无新增）。
- 模拟器安装与启动：Success；冷启动 1.7s–3.3s；前台为 `com.memento.app/.MainActivity`；crash buffer 为空。
- 仪器测试（直接 adb）：**OK (6 tests)**，13.794s；新入场动画与无限装饰动画下测试正常收敛。
- 视觉核对：`docs/screenshots/phase0-home.png`、`docs/screenshots/phase0-placeholder.png`（720×1280）。
- APK：12,584,145 bytes；SHA-256 `fa2c2f53eb8121445d8c96c102b90e3861ba0b293e311d2986b06f96567534d9`。
- 权限：无 `INTERNET` / `RECORD_AUDIO`（仅 AndroidX 自动生成权限）；隐私与离线边界未改动。

### 5. 未解决 / 遗留

- `connectedDebugAndroidTest` 的 UTP 宿主启动失败仍存在（未在本轮重复尝试）；直接 adb 仪器测试 6/6 通过。
- 字体子集只覆盖当前 UI 字符；后续新增中文标题文案时需重新运行 `scripts/build_fonts.py`，否则新字符回退系统字体（不会乱码）。
- 尚未在实体设备 / 1080p 高密度屏幕验证动效帧率与字体锐度；超大系统字体下的布局适配留待 Phase 5 完整 UI 阶段。
- 本轮仅完成 UI 质感升级，Phase 1（ASR 模型验证）尚未开始。

---

## 2026-12-15 · Phase 1：ASR 模型验证

### 1. 任务与执行原则

- 按开发方案第 19–21 节：先调研候选模型，再真实检查格式/张量/预处理/解码/许可，完成桌面真实推理与中文/英文/混合/流式评估，并验证 Android TFLite/LiteRT 兼容性；未凭仓库说明下结论，未用 ONNX/云端/系统 SpeechRecognizer 替代。
- 用户要求：Git 提交备注统一用中文，并把之前两条提交信息改为中文（内容不变）：`1da95bd 初始化 Memento Android 工程（Phase 0）`、`e089ba3 升级字体、动效与首页交互质感`。后续提交均使用中文备注。

### 2. 调研与候选筛选

- **TensorFlowASR**：官方仓库 Apache-2.0，框架支持 TFLite 导出与流式推理（`docs/tutorials/tflite.md`、`streaming_tflite.py`、`live_streaming_tflite.py`），但官方 Pretrained Models 仅英文/越南语示例，无中文权重；社区中文 fork（AISHELL-1，百度网盘分发）非官方、以中文为主、无现成双语 TFLite 产物 → 不进入实测。
- **Qwen3-ASR-0.6B LiteRT**：官方/社区 LiteRT 转换，Apache-2.0；`.tflite` 793.93 MB、`.litertlm` 959.63 MB、FP32 3.13 GB；需要 LiteRT-LM Omni 或 LiteRT SDK 的 5 s 滑窗解码；模型卡建议 3–4 GB 可用内存；计划第 20 节已明确约 794 MB 模型不能当轻量首选 → 本轮未下载/未实测，列为需批准的重型备选。
- **Nemotron-3.5-ASR-Streaming-0.6B LiteRT**（官方 litert-community）：真流式 cache-aware FastConformer + RNN-T，320 ms chunk（lookahead 3）；CPU 组合约 1.26 GB（mel 0.96 MB + pre 18.4 MB + conformer f16 1.22 GB + decoder i8 24.3 MB），NPU 1.22 GB，GPU 1.30 GB；OpenMDW 1.1；发布方在 Galaxy S26/Pixel 11 Pro 上实测（CPU RTF 0.128/0.278，峰值内存约 2.65/2.64 GB），但官方卡未列中文准确率；社区 q4-mix 663 MB 版本需 LiteRT-Next `CompiledModel`（INT4 FULLY_CONNECTED 经典 CPU kernel 无法分配）→ 本轮未下载/未实测，作为“原生流式硬约束”备选。
- **其他**：X-ASR zh-en Zipformer2 LiteRT（社区，295 MB，许可/解码器待核查）、sherpa-onnx（ONNX，违反技术约束，不得替代）、Moonshine（英文）。均仅记录，未选。
- **Whisper 系列**：
  - `litert-community/whisper-tiny`（41,116,288 B，i8，Apache-2.0 模型卡）与 `whisper-base`（77,012,960 B，i8）→ 完整实测；
  - `DocWolle/whisper_tflite_models` 的 `whisper-small-transcribe-translate.tflite`（248,684,440 B，MIT）→ 仅 4 段 smoke；
- **SenseVoice-Small Q8 LiteRT**（`Luigi/sensevoice-litert`，257,388,128 B，`dynamic_wi8_afp32`，CTC 分桶；转换仓库标注 Apache-2.0，上游 `FunAudioLLM/SenseVoiceSmall` 为自定义 FunASR MODEL_LICENSE）→ 完整实测，成为推荐首选。

### 3. 实现与验证过程

1. 模型下载：从 `hf-mirror.com` 下载（模型卡片/权重）；先前 GitHub raw 下载 25 MB 字体的经验说明大文件需镜像回退；本次 HF 镜像下载速度良好（约 20–35 MB/s 推送/下载实测）。文件哈希固定在 `phase1/models/README.md`，`phase1/fetch_models.py` 自动校验。
2. 桌面运行时：在项目内 `.tools/py` 安装 `ai-edge-litert==2.4.1`、`tokenizers==0.23.3`、`kaldi-native-fbank==1.24.0`、`opencc-python-reimplemented==0.1.7`（`phase1/requirements.txt`）。
3. 实现 `phase1/whisper_tflite.py`：16 kHz 单声道重采样、80-bin Whisper log-mel（Hann/periodic、n_fft 400/hop 160、Slaney mel、log10、max-8 clamp、+4 /4 归一化）、`encode`/`decode` 签名调用、128-token causal mask、贪心解码、BPE 还原；验证签名：encode `[1,80,3000]→[1,1500,384/512]`，decode `[1,1500,D]+[1,128]+[1,1,128,128]→[1,128,51865]`。
4. 实现 `phase1/sensevoice_tflite.py`：`kaldi_native_fbank` 25/10 ms Hamming 80 bins（dither 0、snip_edges、能量下限 0、波形×32768）→ 官方 `apply_lfr(7,6)` → `cmvn.json` 560 维 shift/scale → `sv_63/125/250/500` 选择 → CTC 贪心（去连续重复、去 blank）→ `tokens.txt` 还原与 ITN 后处理（withitn）。核对官方 SenseVoice `utils/frontend.py` 与 FunASR `postprocess_utils.py`。
5. 测试音频：5 段 FLEURS 普通话 + 3 段 FLEURS 英文（从 `google/fleurs` 测试集 `test.tar.gz` 流式解压取前若干段并映射 test.tsv 参考文本；CC-BY-4.0）+ CosyVoice `zero_shot_prompt.wav` + JFK `whisper.cpp/samples/jfk.wav` + 拼接混合 `mixed_zh_en.wav`（中文 3.48 s + 0.35 s 静音 + 英文 11.0 s，明确标注为构造音频、非自然语码转换）；统一 16 kHz PCM16，浮点片段峰值归一化至约 0.9。
6. 桌面评测脚本 `benchmark.py`、`benchmark_sensevoice.py`、`streaming_sim.py` 与结果文件（JSON + Markdown）全部落盘。指标：CER/WER（NFKC、小写、去标点/符号/空格、编辑距离；宏平均 + 语料级）；Whisper-Small 额外 OpenCC t2s。
7. Android 兼容性：新增 `androidTestImplementation(libs.litert)`（LiteRT 2.1.6）与 `app/src/androidTest/java/com/memento/app/asr/Phase1TfliteCompatTest.kt`；用 `phase1/make_android_vectors.py` 生成桌面特征/梅尔与期望 token；`phase1/android/push_vectors.sh` 推送到 App 外部文件目录；在 AVD `memento_api36`（API 36 x86_64，`emulator-5556`）上运行。结果：3/3 通过；SenseVoice 加载 4,578.6 ms / 推理 564 ms / 19 token 一致；Whisper-Tiny 加载 302 ms / encode 485 ms / decode 2,374 ms / 24 token 一致。

### 4. 关键实测结果

- Whisper-Tiny：中文 CER 宏平均 **29.29%**（语料级 34.93%），英文 WER **10.62%**（语料级 11.58%）；片段总时延 1.10–5.44 s；分窗流式（5 s 窗 / 1 s 步进）RTF **0.927**，首个部分结果 1.696 s；本机 RSS +147.5 MB。
- Whisper-Base：中文 CER **31.49%**（29.19%），英文 WER **6.73%**（7.37%）；片段 2.41–8.92 s；分窗流式 RTF **1.808**，首结果 2.225 s；RSS +235.9 MB。
- SenseVoice-Small Q8：中文 CER **3.13%**（语料级 4.31%，9/209），英文 WER **5.77%**（5.26%，5/95）；片段 0.19–1.21 s；分窗流式（3.7 s 窗 / 1 s 步进）RTF **0.206**，首个非空结果约 **1.189 s**（1.0 s 窗口 + 189 ms）；本机 RSS 112.3 → 1,326.2 MB（+1,213.9 MB）。
- 中英混合单窗口：Whisper-Tiny/Base 出现翻译/幻觉（如 Base auto：“I hope you can do better than me.”）；SenseVoice auto/zh 只输出中文段、en 只输出英文段；所有模型单窗都不能完整转写双语。SenseVoice 逐窗自动语言检测在顺序混合中约 t=6 s 由 zh 切至 en，但边界窗口有混淆。
- 测试期间发现另一台 `emulator-5554`（非本 AVD）接入 adb，误将 APK/向量推送到该设备后已立即卸载 App 并逐文件删除推送内容，之后所有命令显式使用 `-s emulator-5556`；`push_vectors.sh` 改为必须显式 `ANDROID_SERIAL`，不再默认为 5554。
- Android 文件权限踩坑：API 36 上 shell 在 App 外部目录新建的子目录保留 shell 专属遍历权限，App 读不到（测试首个版本 3 个全部 assume-skip）；改为直接推送到 App 自己的外部文件根目录后，3 个测试真实运行并全部通过。
- 依赖版本：LiteRT Android 2.4.1 的 `litert-api` 使用 Kotlin 2.4 元数据，与项目 Kotlin 2.2.21 编译器不兼容；改用满足 SenseVoice ≥2.1.6 的 **2.1.6**（可编译且兼容），仅限 androidTest。
- 模型许可证：SenseVoice 上游为 FunASR MODEL_LICENSE（自定义，要求署名/保留模型名，非 OSI 标准），与转换仓库 Apache-2.0 标签不一致；需项目负责人/法务确认后才能在产品中分发。
- 已知测试环境问题：加入 Phase 1 测试后，将 6 个导航测试 + 3 个兼容性测试放在同一 runner 复跑时，完整套件在第 4 个 `settingsButtonOpensSettingsAndBackReturnsHome` 处停滞；logcat 为测试进程 ANR / `ActivityScenario` `EmptyActivity` stop timeout，宿主 16 GB 内存一度仅余约 333 MB。释放内存、重启 2 GB AVD 后仍在该用例停滞；单独 `homeIsTheStartDestination` 可通过（约 47.7 s），Phase 1 兼容性测试单独运行 3/3 通过。详细记录见 `docs/TEST_REPORT.md` §11.4；这是未解决的测试基础设施/模拟器稳定性问题，App 业务代码在本阶段未改动。

### 5. 结论与待确认

- 推荐首选 **SenseVoice-Small Q8 LiteRT**（分桶 CTC + 滑窗）：中英文准确率与速度在实测中显著优于 Whisper-Tiny/Base，且 Android Interpreter 互操作通过。
- 但按第 21 节机制，以下差距必须由项目负责人确认，尚未进入生产集成：① 非原生流式（分窗 + 窗口级输出，首字约 1.2 s 主机模拟）；② 单窗中英混合弱（顺序切换可逐窗检测，句内混说未解决）；③ SenseVoice 上游许可证需确认；④ 257 MB 模型与主机 RSS +1.2 GB（Android 峰值内存待测）；⑤ 社区转换来源；⑥ 小样本（11 段）不足以替代大规模基准；⑦ Android 仅验证互操作，完整前端/流式实现留待 Phase 3。
- 备选：若必须原生流式 → Nemotron-3.5-ASR-Streaming-0.6B LiteRT（约 1.26 GB、~2.6 GB 峰值、需 native runner，中文未独立验证）；若必须 Apache-2.0 → Qwen3-ASR-0.6B（约 794/960 MB，LiteRT-LM Omni 5 s 滑窗，未实测）；若只追求极小体积/英文 → Whisper-Tiny/Base。
- 下一步：等待项目负责人确认方案 A/B/C 后再进入 Phase 2（AudioRecord）与 Phase 3（ASR Engine 集成）；Phase 1 报告与交付物已落盘并提交。UI / 导航 / 权限边界未改动；正式 APK 仍不包含 ASR 运行时或模型。

---

## 2026-12-15 · 选型确认与约定式提交

- 项目负责人选择 Phase 1 推荐的 **方案 A**：SenseVoice-Small Q8 LiteRT（257.4 MB，分桶 CTC + 滑窗），接受非原生流式、单窗中英混合限制、上游 FunASR MODEL_LICENSE 需复核与较高内存开销；方案 B（Nemotron 原生流式）与方案 C（Qwen3-ASR-0.6B）保留为后续备选。据此启动 Phase 2。
- Git 提交信息改用**约定式提交**：英文类型/范围前缀 + 中文描述。此前三条提交通过 `git commit-tree` plumbing 改写为：`chore(init): 初始化 Memento Android 工程（Phase 0）`、`feat(ui): 升级字体、动效与首页交互质感`、`test(asr): 完成 ASR 模型验证并提交选型报告`；树对象、作者时间与提交内容不变，`main`/`develop` 同步。顺带把 Phase 1 提交正文中字面 `\n` 转义改为真实换行，便于阅读。
- 后续提交同样遵循约定式提交；类型按主要变更选择（`feat` / `fix` / `docs` / `test` / `chore` / `refactor` 等），范围可省略。

---

## 2026-12-15 · Phase 2：音频采集

### 1. 实现

- 新增 `app/src/main/java/com/memento/speech/audio/`：
  - `AudioConfig`：16 kHz / 单声道 / PCM16、20 ms 分块（320 samples）、5 s 环形缓冲（80,000 samples），参数校验与 `AudioConfig.Default`。
  - `PcmAudio`：PCM16→Float32 归一化（32768 满量程，-32768→-1.0）、RMS、峰值、dBFS（静音地板 -120 dBFS，0 dBFS 封顶）。
  - `PcmRingBuffer`：线程安全固定容量环形缓冲，写满淘汰最旧样本，按时间顺序返回最新 N 个样本。
  - `AudioModels`：`AudioRecorderState`（Idle / Recording / Error(error,message) / Released）、`AudioRecorderError`、`AudioRecorderException`、`AudioChunk`（batch 序号、Float 样本、采样率、rms/peak/rmsDb、采集时间）。
  - `AudioInput` / `AudioInputFactory` 与 `AndroidAudioInput`：真实 `AudioRecord` 封装（`getMinBufferSize` 校验、初始化状态校验、startRecording 校验、`SecurityException` 透传、stop/release 幂等）；`AudioRecorder.android(context)` 工厂。
  - `AudioRecorder`：从 `AudioRecorder.android(context)` 或注入的工厂创建；构造函数支持 `AudioInputFactory`、`permissionCheck`、`CoroutineDispatcher`、`idlePollDelayMs`；`start()` 检查权限并启动真实输入、`chunks` SharedFlow（容量 64，DROP_OLDEST）、`recentSamples()` 环形缓冲快照、`stop()`/`release()` 挂起且幂等；采集循环在 IO dispatcher 上读取、分块、计算音量并发块，异常（权限撤销/读失败/初始化失败）映射为状态与 `Result.failure`，失败时释放输入。
  - `AudioPermission`：`RECORD_AUDIO` 权限检查；Manifest 仅新增该权限。
- 未改动 Home/导航 UI；录音页与运行时权限请求 UI 按计划留到 Phase 5。没有引入 INTERNET 或其他权限。
- 测试：
  - JVM 单测新增 24 个（`AudioConfigTest` 5、`AudioRecorderTest` 8、`PcmAudioTest` 6、`PcmRingBufferTest` 5），使用 `FakeAudioInput` 验证真实分块/音量/环形缓冲/权限拒绝/初始化失败/读取失败/重复启动/停止重启与释放；总单测 28/28 通过。
  - Instrumentation：`app/src/androidTest/java/com/memento/speech/audio/AudioRecorderAndroidTest.kt` + `androidTest/AndroidManifest.xml`（测试 APK 声明 `RECORD_AUDIO`，因为测试进程有独立 UID）。测试启动前需给 `com.memento.app` 与 `com.memento.app.test` 授权。模拟器启动去掉 `-no-audio` 使用宿主音频；测试在 1.039 s 通过，真实 `AudioRecord` 采集 5 个分块 / 1,600 samples，RMS 约 -91.3 / -78.4 / -80.3 / -120.0 / -77.5 dBFS，最大峰值 2.44e-4（近静音），验证 start → read → chunk → stop → release 全链路。宿主存在 Realtek 与 HECATE 麦克风，但模拟器输入信号很弱，不能证明物理设备语音内容识别质量。
- 验证命令/结果：
  - `:app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug` → BUILD SUCCESSFUL；单测 28/28；Lint 0 errors / 5 warnings（均为既有或 LiteRT 版本提示）。
  - Debug APK 12,406,594 bytes，SHA-256 `fb7d23e0677fed4fcb3b0c28f204a6ff2d6f9da31edc04e9bfb69955afa19882`；测试 APK 28,912,333 bytes；正式 APK 未引入 ASR 运行时或模型。
- 已知限制与后续：
  - 音频焦点变化、来电打断、麦克风占用等系统级场景尚未接线到 UI/会话状态机（Phase 3/5/6 随录音页与 ViewModel 实现）；当前模块负责权限、初始化/读取错误和资源释放。
  - 运行时权限请求与永久拒绝后的设置引导尚未实现 UI；`AudioPermission.hasPermission` 与 `AudioRecorder` 权限检查已就绪。
  - Phase 1 记录的完整仪器套件导航用例在模拟器上 ANR/`ActivityScenario` 停滞问题仍存在；本阶段新增真实录音测试单独运行通过，未再进行导航+兼容性+录音的大联跑。
  - 提交信息继续采用约定式提交；本阶段按 `feat(audio): 实现真实音频采集与麦克风权限管理` 记录（选型决策单独提交为 `docs(asr)`）。

---

## 2026-12-16 · Phase 3：SenseVoice 本地流式识别引擎

### 1. 实现内容

- **预处理**（`speech/preprocessing`）：用纯 Kotlin 实现 Kaldi fbank（16 kHz、25/10 ms、Hamming、80 mel bins、20–8000 Hz、dither 0、snip_edges、去 DC、预加重 0.97、512 点 radix-2 FFT、power spectrum、ln(max(e, FLT_EPSILON))），再加官方 LFR(7,6) 与 560 维 CMVN。`CmvnJsonParser` 是纯 Kotlin 的两数组 JSON 解析，便于 JVM 测试。
- **解码**（`speech/decoder`）：`SenseVoiceTokens` 解析 `tokens.txt`；CTC 贪心（去连续重复、去 blank 0、过滤 `<|...|>`/`<s>`/`</s>`/`<unk>`）；从 4 个 prompt 行提取语言标签；每个语音行 60 ms 时间戳；渲染时 ▁→空格、压缩空白、CJK 空格合并（与 Phase 1 Python 一致，中英相邻不保留空格）。
- **推理**（`speech/inference`）：`TfliteSenseVoiceModelRunner` 用 LiteRT 2.1.6 的 `Interpreter.runSignature` 调 `sv_63/125/250/500`；按帧数选桶；输入 pad 行清零；输出 buffer 复用；逐行 argmax 后只返回 `IntArray(LFR+4)`；异常关闭映射为 `ModelUnavailableException`。
- **流式引擎**（`speech/engine`）：`AsrEngine` + `AsrEngineConfig`（3.7 s 窗口 / 1 s stride / 0.7 s guard）；每 1 s 对尾部窗口做真实特征+LiteRT+解码；`SenseVoiceTranscriptAssembler` 在滑动阶段从上一个窗口提交 ≤ end−0.7 s 的 token（带绝对时间戳），confirmed 不回改，partial 为最新窗口剩余部分，finish 补最终窗口/间隙；统计窗口数、音频时长、特征/推理耗时与 RTF；异常保留 confirmed 并可在新 session 恢复。
- **Android 运行时**（`speech/model`）：`SenseVoiceAndroidRuntime` 从目标 APK `assets/asr/` 读模型/tokens/cmvn；模型复制到内部存储（版本标记、一次复制）；构建期由 Gradle `syncAsrAssets` 从 `.tools/models/sensevoice-small/` 复制到生成 assets；LiteRT 由 androidTest 改为正式 `implementation`。未打包模型时引擎返回 `MODEL_UNAVAILABLE`，不伪造结果。
- UI/录音页/`AudioRecorder` 接线仍未实现（按计划留给 Phase 5/6）。

### 2. 特征对齐调试记录

- 首版误以为 kaldi_native_fbank 1.24.0 默认启用 Slaney mel（其 mel 选项打印 `use_slaney_mel_scale=true`、`norm=slaney`），但实践中 `is_librosa=false` 时走 `InitKaldiMelBanks`，Slaney 字段被忽略；改为经典 Kaldi mel 尺度 `1127·ln(1+f/700)`、无面积归一化、FFT bin 0..255 后结果大幅接近。
- 随后 fbank 最大误差仍有约 7.3，定位到 `SAMPLE_RATE / FFT_SIZE` 在 Kotlin 中走了整数除法（31 而非 31.25）；改为 `SAMPLE_RATE.toDouble() / FFT_SIZE` 后对齐。
- 最终 JVM 单测：fbank 最大绝对误差 1.94e-4（阈值 5e-4），LFR+CMVN 2.79e-5（阈值 1e-3），用例为真实 `cosyvoice_zh.wav` 与 Phase 1 Python 参考。
- 识别渲染测试发现 Python `merge_cjk_spaces` 会去掉 CJK 字符后的空格（中英相邻不空格），已按该行为修正测试期望并保持一致。

### 3. 验证与结果

- 新增 JVM 测试 23 个（KaldiFbankTest 5、SenseVoiceDecoderTest 6、SenseVoiceTranscriptAssemblerTest 6、SenseVoiceStreamingEngineTest 6），JVM 总数 **51/51** 通过。
- 引擎单测用 `FakeRunner` 覆盖：初始化幂等、未初始化/无会话拒绝、20 ms 分块调度、partial/final（`StateFlow`）、两段会话结果/性能重置、推理失败保留 confirmed 后可恢复、`MODEL_UNAVAILABLE`、关闭/释放幂等。
- 设备端 `SenseVoiceEngineAndroidTest`（Android 16 API 36 x86_64，LiteRT 2.1.6，4 线程，debug APK 含 257 MB 模型）：`OK (1 test)，11.349 s`。
  - `cosyvoice_zh`：最终文本 “希望你以后能够做的比我还好哟。”，归一化 CER 0%；4 窗口，feature 142 ms，inference 1,392 ms，RTF 0.4408；125 次非空非 final 更新（20 ms 分块驱动）。
  - `fleurs_zh_01`（第二次 session）：最终文本“这并不是告别这是一个篇章的结束，也是新篇章的开始。”，归一化 CER 0%（与 Phase 1 参考相比少一个逗号）；11 窗口，feature 348 ms，inference 3,548 ms，RTF 0.3753；470 次非空非 final 更新。
  - 记录到 `Phase3Engine` logcat；模型从目标 APK assets 复制到目标内部存储（测试用 `files/asr-test-model`，生产默认 `files/asr`）。测试曾尝试使用测试 APK 自己的 filesDir / externalFilesDir，均因 instrumentation 进程身份/目录不存在失败，改用 targetContext.filesDir 后通过；同时保留 `assetContext`/`storageDir` 注入以便测试。
- 最终构建：`:app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug` → BUILD SUCCESSFUL；单测 51/51；Lint **0 errors / 8 warnings**（依赖可更新提示 7 条 + ObsoleteSdkInt；本阶段无 lint 错误）。
- Debug APK（含模型）**298,071,899 bytes**，SHA-256 `b8d5bd76ddf5d78c9b3f06c3da321bbd666671327d6472b6f558fdb8ebc3076b`；测试 APK 28,896,955 bytes。模型资产在 APK 中以 stored 形式位于 `assets/asr/`；模型本身仍不入库。

### 4. 未完成 / 风险

- `AudioRecorder` → 引擎的实时会话（协程/ViewModel 消费 20 ms chunks、背压、生命周期与音频焦点/来电打断）和录音页 UI 未接入；E2E 用测试 WAV 按 20 ms 分块驱动引擎。
- 未在 ARM64 真机测性能、峰值内存、耗电与长时间会话；窗口/特征/模型统计只覆盖引擎计算，不含模型复制/加载与音频 I/O；模型加载耗时未单独记录。
- 无 VAD，静音 tick 也会推理；会话音频完整保留在内存（约 64 KB/s）；窗口合并固定 3.7 s 窗/1 s stride/0.7 s guard；中英混合/标点等已记录模型限制仍存在。
- SenseVoice 上游 FunASR MODEL_LICENSE 发布前仍需复核。
- 完整仪器套件的导航用例仍受 Phase 1/2 记录的模拟器 `ActivityScenario`/ANR 稳定性问题影响；Phase 3 仅单独运行引擎类（1/1 通过），未重跑导航大联跑。

---

## 2026-12-17 · Phase 4：数据库与便签系统

### 1. 实现内容

- **Gradle**：新增 Room 2.7.2（`room-runtime`、`room-ktx`、`room-compiler`）、KSP 插件 `2.2.21-2.0.5`（与 Kotlin 2.2.21 匹配）和 `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`；数据库 schema 导出 `app/schemas/com.memento.data.database.AppDatabase/1.json`。
- **数据层**：`NoteEntity`（严格按方案 §27：id/title/content/audioPath/createdAt/updatedAt/duration/language，createdAt/updatedAt 索引）；`NoteDao`（insert ABORT、update、deleteById/deleteAll、getById/observeById、observeAll（createdAt 倒序）、getAll、observeRecent(limit)（updatedAt 倒序）、observeSearch（标题+正文 instr/lower 子串）、count）；`AppDatabase`（`memento.db`，version 1，exportSchema=true，不启用破坏性重建）；`NoteRepositoryImpl`/`NoteMappers`；`AppDataContainer`（懒加载 database/repository，audioDirectory=filesDir/audio）。
- **领域层**：`Note`、`HistoryGroup/HistorySection`、`NoteRepository`；`NoteTitleGenerator`（首句、24 code point、尾部标点清理、默认标题“语音便签”）；`NoteAutoSaver`（会话内同一 note id 的创建/更新、空白进度不落库不覆盖、失败保留 id 可重试、finish 始终落一条便签并可指定标题、startNewSession 开新便签）；`EditNoteUseCase`（保留 createdAt/更新 updatedAt、空标题重生成）；`DeleteNoteUseCase`；`SearchNotesUseCase`；`ObserveRecentNotesUseCase`；`ObserveHistoryUseCase`（按注入 Clock 时区的本地日期分 TODAY/YESTERDAY/EARLIER，空组省略，组内倒序）。
- **删除与音频**：`deleteNote` 先删除数据库行，再 best-effort 删除规范化路径位于 `audioDirectory` 内的 audioPath 文件；目录外路径不会删除。原始音频保存仍未启用，audioPath 字段预留。
- **测试**：新增 31 个 JVM 用例（NoteTitleGenerator 5、NoteAutoSaver 8、EditNoteUseCase 4、NoteUseCases 5、ObserveHistoryUseCase 6、SearchNotesUseCase 3）；新增 Android 真实 Room 测试 `NoteDatabaseAndroidTest` 9 个用例。

### 2. 调试与问题

- 首次编译 Room 代码报 `Unresolved reference 'NoteEntity'`（`NoteRepositoryImpl` 使用 `NoteEntity::toDomain` 缺 import），补 import 后通过。
- `NoteTitleGenerator` 首版先把换行压缩为空格再按句末标点切分，导致换行不是句子边界；改为先按句末标点/换行切分、再对首句压缩空白。测试同步调整了英文句点（仅“点+空白/结尾”断句）和尾标点预期，以及 emoji UTF-16 长度（24 code point = 48 chars）。
- 自动保存测试中“第一段录音结束”自动标题为整段（无句末标点），测试改为带句号内容验证标题取首句；并验证 finish 空白时保留已保存草稿正文。
- 首次运行 Room instrumentation 报 `ClassNotFoundException: com.memento.data.database.AppDatabase`：此前只构建了 test APK 而没有重新构建/安装含新代码的 debug app APK；重建 `:app:assembleDebug` 并重装后通过。提醒：修改主代码后设备测试必须同时重装两个 APK。
- Room 测试在 `NoteDatabaseAndroidTest` 中使用 `targetContext` 的数据库（in-memory 与 cache/files 下的文件库）；Phase 3 已确认 instrumentation 进程使用目标包身份。

### 3. 验证结果

- JVM：**82/82** 通过（新增 31 个）；无跳过/失败/错误。
- Android 真实 Room/SQLite：AVD `memento_api36`（Android 16 / API 36 / x86_64），`NoteDatabaseAndroidTest` **OK (9 tests)，0.903 s**：全字段 CRUD 往返、排序/limit 与 Flow 失效重发、标题/正文搜索（ASCII 大小写不敏感、`%`/`_` 字面匹配、空查询）、编辑保留 createdAt、真实自动保存同一行与最终时长、历史真实行分组、删除受管音频不删目录外文件、24 并发 insert、文件数据库关闭→重开→读取→编辑→再次重开。
- 最终构建：`:app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug` → BUILD SUCCESSFUL；Lint **0 errors / 8 warnings**（版本更新提示 7 条 + 既有 ObsoleteSdkInt；Room/KSP 未引入新警告）。
- Debug APK **298,034,212 bytes**（含模型），SHA-256 `cff56f577452945a798f6c159a437709b082612da7218207f53c89afab48749f`；测试 APK **1,503,785 bytes**（LiteRT 已提升为 app 实现依赖后，测试 APK 不再重复打包其 native 库）。

### 4. 未完成 / 风险

- Phase 4 只交付独立数据/业务模块，未接 UI：周期调用 `saveProgress` 的调度、编辑防抖、录音页/首页/详情/历史/搜索/设置 ViewModel 与 Compose 页面、删除确认与“删除全部数据”仍属 Phase 5/6；数据库尚未在运行时被 App 使用（AppDataContainer 待接线）。
- 数据库版本 1，尚无迁移代码/迁移测试；后续每次 schema 变更必须增加显式 Migration，并用 Room migration 测试验证。当前导出 schema JSON 已入库。
- 搜索未用 FTS/中文分词；英文大小写只保证 ASCII；历史只按创建日期分组；原始音频保存与物理音频删除尚未在真实录音流程启用。
- 完整仪器套件（导航+音频+引擎+Room）仍未联合重跑；此前导航测试的模拟器 ActivityScenario/ANR 稳定性问题仍存；Room 测试单独运行通过。

---

## 2026-12-17 · Phase 5：完整 UI、ViewModel 与模块接线

### 1. 实现内容

- **录音**：`presentation/recording/RecordingScreen.kt`、`RecordingViewModel.kt`。屏幕负责权限理由页（不自动弹系统框，先说明再请求）、系统授权、从设置返回后在 `ON_RESUME` 重新检查、准备/聆听/整理/已保存/错误状态；ViewModel 在 `startRecording()` 时按本地语言偏好创建并初始化 SenseVoice，`AudioRecorder.android(onChunk=...)` 的同步回调把每个 20ms 块写入无界 `Channel`，独立 `processorJob` 顺序调用 `acceptAudio`，停止时关闭队列并等待排空再 `finishSession`。真实 RMS 生成 36 根音量条；1.5s 周期保存 confirmed 文本；结束/返回/系统返回在录音中会结束并保存；权限错误/模型不可用/处理错误/保存错误分别有真实提示，保存失败保留文字并可重试。
- **首页**：`HomeViewModel`（`ObserveRecentNotesUseCase` + `stateIn`）、Home 新增 `recentNotes`/`onOpenNote`，有数据时显示横向 `LazyRow` 紧凑卡片（标题、摘要、时间），无数据时保留原空状态卡。
- **详情/编辑**：`NoteDetailViewModel` 观察 Room，初载后以 450ms 防抖调用 `EditNoteUseCase`；离开前 `flushPendingSave`；标题为空时由用例按内容重新生成；保存失败状态可见；`deleteNote()` 取消待保存任务并真实删除。屏幕支持复制（系统剪贴板 + Toast）、删除确认、未找到/加载状态；TextField 使用透明容器和透明下划线。
- **历史/搜索**：`HistoryViewModel` 复用 `ObserveHistoryUseCase`；`SearchViewModel` 用 120ms 防抖 + `flatMapLatest` + `SearchNotesUseCase`，空查询不发 DB 查询；`NoteCard` 在标题/摘要中高亮关键词。`SearchScreen` 为 `BasicTextField` 胶囊搜索框，带清除按钮。
- **设置**：`SettingsViewModel` + `RecognitionPreferences`（`auto/zh/en`）；语言修改立即持久化，下一次录音创建引擎时映射 `languageId`；`DeleteAllNotesUseCase` 逐条真实删除并清理受管音频，设置页确认后显示结果；显示 `SenseVoiceAndroidRuntime.isModelBundled`、LiteRT 版本、app 版本与隐私声明。
- **接线**：`MementoApp` 在组合内 `remember` 创建 `AppDataContainer`；`MementoNavHost` 在六个目的地用 `viewModelFactory` 创建 ViewModel，Recording 保存后 `popUpTo(Recording){inclusive=true}` 进入详情；移除 `PlaceholderScreen` 与占位字符串/`PLACEHOLDER_TITLE`。
- **测试**：`MementoNavigationTest` 改为真实页面标题与顶栏断言；新增 `MementoUiFlowTest`（`createEmptyComposeRule` + `ActivityScenario`，启动前用生产 `AppDatabase` 插入真实 Room 行，测试首页/历史/搜索/详情/编辑自动保存/重开/删除/语言偏好/删除全部）。JVM 新增标题标点用例、`AudioRecorder.onChunk` 回调用例、`DeleteAllNotesUseCase` 2 个用例。

### 2. 调试与问题

- **音频不能因推理而丢失**：原 `AudioRecorder.chunks` SharedFlow 消费者在窗口推理时可能滞后，溢出策略会丢块。Phase 5 给 `AudioRecorder` 增加同步 `onChunk` 回调（默认 null，不破坏 Phase 2 测试），录音页用 `Channel.UNLIMITED` 入队，顺序处理器消费；停止时关闭队列并 join，实现不丢音频且不阻塞采集。
- **周期自动保存与最终保存的竞态**：`NoteAutoSaver` 的 `Mutex` 串行化同一会话；周期循环 1.5s，停止时先等待周期 job 结束（或正在进行的写完成）再 `finish`，因此不会创建重复便签。验证时录音 29.66s 后 DB 已有草稿（id 12），`am force-stop` 后重启仍显示。**取舍**：崩溃后留下未完成草稿；空白 confirmed 不创建草稿。
- **模拟器无音频输入**：真实模型在近静音下返回单个语气词（如“被”“。”）；这是模型真实输出，不作为假数据。后续 `NoteTitleGenerator` 增加两端标点清理，纯标点内容回退“语音便签”，避免出现仅“。”的标题。
- **字体子集**：新增大量中文界面文案后按 `scripts/build_fonts.py` 重新生成；当前字符集 348，三档约 191KB/档（原 138KB）。新增/修改界面字符串后须重建字体；动态用户文本始终系统 Sans。
- **UI flow 测试曾失败**：编辑后删除成功的回调从 Room 事务线程直接调用 `NavController.popBackStack()`，Compose 测试报 `Method setCurrentState must be called on the main thread`。在 `NoteDetailScreen` 的返回/删除协程中用 `withContext(Dispatchers.Main.immediate)` 执行导航/Toast；同时确认编辑器离开前的 `flushPendingSave` 能持久化。复跑 3/3 通过。
- **设置页模型行换行**：截图发现“模型状态”标题被右侧长值挤成两行；为 `SettingsRow` 增加 `valueOnNextLine`，模型状态/运行时改为标题下显示值，截图复核正常。
- **Lint**：设置页 `LocalContext.current.getString()` 触发 `LocalContextGetResourceValueCall` 错误，改用 `LocalResources.current`；清理 11 条未使用字符串、`UseKtx` 两处（`SharedPreferences.edit`、`toUri`）、`ModifierParameter` 顺序后，最终 Lint 0 errors / 8 warnings（仅依赖可更新提示与既有 `ObsoleteSdkInt`）。
- **模拟器稳定性**：SystemUI 偶发 ANR 弹窗、冷启动 splash 较慢；截图验证时需等待启动完成。已知导航组合测试的模拟器 ActivityScenario 问题仍在；Phase 5 最终版分别运行 Room、UI flow、导航测试通过。
- **测试/安装注意**：先 `assembleDebug` 再 `assembleDebugAndroidTest` 并安装两者，避免旧 app APK 缺新类；导航测试前撤销 `RECORD_AUDIO`，避免录音页自动启动模型初始化影响时序（不撤销为权限已授予状态，仍可验证真实录音）。

### 3. 验证结果

- JVM：**86/86** 通过。
- 真实 Room：`NoteDatabaseAndroidTest` 9/9，1.238s。
- 真实 UI flow：`MementoUiFlowTest` 3/3，20.930s（首页/历史/搜索/详情、编辑自动保存/重开/删除、语言偏好/删除全部）。
- 导航：`MementoNavigationTest` 6/6，22.787s。
- 手动真实链路：Android 16 模拟器（无宿主音频）授权 → 录音 → 实时识别/波形 → 停止 → 自动保存 → 详情；force-stop 后首页恢复草稿；对最终版界面截图（首页、录音权限、录音中、搜索、设置、详情）复核，无布局溢出。
- 最终构建 lint/unit/assemble 全部通过；Debug APK 298,568,269 bytes（含模型），SHA-256 `68aa1e929b2c17b2f1e929b36683f9db46d8f1c263beb884d33ffa3130fce6c8`；测试 APK 1,527,544 bytes。

### 4. 未完成 / 风险

- 可选原始音频保存未启用；`audioPath` 的物理删除仍仅测试文件验证。
- 物理 ARM64 设备的长时录音性能/内存/功耗、真实麦克风与来电/音频焦点切换、极端字号与旋转适配待 Phase 6/7。
- SenseVoice 上游许可证（FunASR MODEL_LICENSE）仍需发布前法务复核。
- 完整导航+音频+引擎+Room 联合仪器套件尚未一次跑完；房间/UI/导航分别通过。Phase 5 仍只验证了模拟器无宿主音频输入下的真实链路（模型输出单字/标点）。

---

## 2026-12-17 · Phase 6：模块集成与离线端到端验证

### 1. 实现内容

- **异常中断收尾**：`RecordingViewModel` 观察 `AudioRecorder.state` 与引擎 `state`。AudioRecord 出现 `READ_FAILED`/`PERMISSION_DENIED` 等 Error、或 ASR 窗口失败时，设置错误信息并走同一条停止路径：停止采集、关闭队列、等待处理器与自动保存 job、调用 `finishSession`；若已确认文字非空则保存并进入详情，完全无确认文字则进入 Error 且不创建空便签。`requestStop(interruptionFailure, interruptionDetail)` 统一处理用户停止与中断收尾，`stopJob` 防止重复收尾。
- **竞态修复**：`AudioRecorder.start()` 返回后、`_uiState.phase = Recording` 之前，采集可能已快速失败；`recorderStateJob` 收集器可能看到 Error 时 phase 仍是 Preparing 而忽略。进入 Recording 后重新调用 `handleRecorderState(newRecorder.state.value)` 兜底。
- **测试接缝**：`RecordingViewModel` 构造函数新增 `engineFactory` 与 `recorderFactory` 参数（类型分别为 `suspend (Context, AsrEngineConfig) -> Result<AsrEngine>`、`(Context, (AudioChunk) -> Unit) -> AudioRecorder`），生产默认保持 `SenseVoiceAndroidRuntime.createEngine` 与 `AudioRecorder.android`。`engine` 属性改为 `AsrEngine` 接口以支持引擎失败场景的测试替身。
- **集成测试**：`app/src/androidTest/java/com/memento/integration/RecordingPipelineAndroidTest.kt`（7 个用例）与 `app/src/androidTest/java/com/memento/app/MementoRecordingUiAndroidTest.kt`（1 个用例）。测试 WAV 适配器只替换 `AudioInput`（AudioRecord 以下一层），`AudioRecorder` 分块/RMS/回调、`RecordingViewModel`、真实 SenseVoice 引擎、`NoteAutoSaver`、Room Repository、Home/History/Search Flow 全部为生产实现。
- **英文夹具**：`app/src/androidTest/assets/phase6/fleurs_en_01.wav` 来自 Phase 1 的 Google FLEURS `en_us` test split（speaker 1904，CC-BY-4.0），新增 `expectations.json` 和测试资产 README；仅测试使用，不进入产品功能数据。
- **离线**：应用仍无 `INTERNET` 权限；在 AVD 上用飞行模式运行 7 个管线用例与 1 个录音 UI 用例验证。

### 2. 调试与问题

- **`testContext.applicationContext` 为 null**：`RecordingPipelineAndroidTest` 首次全部失败（NPE in RecognitionPreferences）；instrumentation 测试包 context 没有 applicationContext，改用 `targetContext`（target app 身份）后通过。测试资产仍用 `testContext.assets` 读取。
- **停止时少读最后一个音频块**：中文管线首次断言时长 3460ms vs 夹具 3480ms；测试在等待 `elapsedMs >= durationMs - 20` 后停止，恰好取消 capture loop 最后一次未完成读取。改为等待 `elapsedMs >= durationMs`（完整夹具）后通过，CER 0.0。
- **JUnit 返回类型**：`realAudioRecord...` 方法末表达式 `Log.i()` 返回 Int，被推断为 Int 导致 `InvalidTestClassError: should be void`；显式声明 `: Unit`。
- **扩展函数 import**：测试使用 `AudioRecorder.android` 时缺少 `com.memento.speech.audio.android` import，已在测试中补充。
- **早期测试失败/修正**：Pipeline 首次仅 4/5 通过（时长问题）；其他 4 个（读取失败恢复、英文、模型不可用、无 INTERNET）首次即通过。`MementoRecordingUiAndroidTest` 首次运行即通过。
- **真实 AudioRecord 测试结果**：模拟器 `-no-audio` 下真实 AudioRecord 可采集、保存，text=“。”或“我。”，duration 3008/3008ms；这验证了生产录音路径与 UI 接线，但不代表真实麦克风语音质量。
- **模拟器状态**：测试运行前授予 `RECORD_AUDIO`（pipeline 内部用 UiAutomation 授予，UI 测试 @Before 授予）；导航测试前撤销权限并单独运行，避免 Recording 自动启动模型初始化造成时序波动。
- **测试构建/安装**：仍需先 `assembleDebug`（app APK 含新 `RecordingViewModel` 代码）再 `assembleDebugAndroidTest`；测试类在最终 APK 上运行。

### 3. 验证结果（最终构建）

- JVM：**86/86**；Lint **0 errors / 8 warnings**。
- 离线（飞行模式 `airplane_mode_on=1`）：`RecordingPipelineAndroidTest` **7/7，19.762s**；`MementoRecordingUiAndroidTest` **1/1，9.83s**。
- 最终回归：Room **9/9，0.387s**；UI flow **3/3，13.545s**；导航 **6/6，14.379s**（撤销 RECORD_AUDIO）。
- 指标：中文 CosyVoice **CER 0.0**、3480ms、1 条便签、Home/History/Search 命中；英文 FLEURS en_01 **WER 5.26%**、10560ms；读取失败恢复中文 **CER 0.0**；引擎中途失败恢复“已确认的恢复文字”；ModelUnavailable 无便签。
- 真实 AudioRecord 生产路径（无宿主音频）：录音 3008ms 并保存 1 条便签，模型输出真实标点；UI 录音测试从 MainActivity 点击麦克风→权限→聆听≥2s→停止→NoteDetail 通过（10.62s 在线 / 9.83s 离线）。
- 最终 APK：Debug **298,646,669 bytes**（含模型），SHA-256 `4d691506249f6719662c02caabc1317bc6baceea95a701338fcdbb53838c0e3f`；测试 APK **1,918,361 bytes**（含英文 WAV 夹具）。
- 未在单次仪器进程中联跑全部测试类；上述各类分别通过。

### 4. 未完成 / 风险

- 真实麦克风语音质量（无宿主音频输入）与真实物理设备性能/内存/功耗/长时录音仍待 Phase 7；当前真实录音路径的语音内容质量由真实 WAV 夹具经真实模型验证。
- 真实语料覆盖只有中文 1 段 + 英文 1 段，不能宣称大规模 CER/WER；Phase 7 需按测试标准构建固定集。
- 中英混合、噪声、不同语速、耳机/蓝牙/来电/音频焦点、原始音频保存、物理音频清理未验证；SenseVoice 许可证发布前复核。
- 完整测试套件联合运行的模拟器稳定性仍是已知风险。

---

## 2026-12-17 · Phase 7：性能优化、验收测试与 Release APK

### 1. 实现内容

- **引擎长会话缓冲优化**：`SenseVoiceStreamingEngine` 原实现把整个会话的 FloatArray 保留到结束（内存随录音时长线性增长）。改为 `audioStartSample` 绝对位置 + `audioLength`；每个滑窗后 `compactAudio(retainFromSample = end - windowSamples)` 丢弃旧样本，`decodeWindow`/时间戳/最终窗口均使用相对偏移换算。保留 3.7s 窗 + 1s 步进的必要上下文，时间戳仍是会话绝对位置；单元测试（引擎/解码/预处理 23 项）通过。
- **诊断属性**：`retainedAudioSamples` 仅用于长会话测试断言；未改动 `AsrEngine` 接口。
- **Release 构建**：versionCode 2 / versionName 1.0.0；R8 minify + shrinkResources；新增/更新 `proguard-rules.pro` 保留 `com.memento.data.database.**` 与 `com.google.ai.edge.litert.**`；release 使用 debug keystore 本地签名，便于安装验收；模型资产 stored。生成 `app-release.apk` 285,580,186 bytes。
- **性能测试**：`PerformanceLongSessionAndroidTest` 用真实模型重复 CosyVoice 片段 300s 音频，按 20ms 块喂入，记录 prepare/init/wall/CPU/PSS/Native/window/RTF/保留样本峰值，并断言缓冲 <= 窗+步进+块。
- **精度测试**：`Phase7AccuracyAndroidTest` 用全部 11 段 Phase 1 真实录音（不含混合的 10 段基础 + mixed）加 10 个语速变体（0.85×/1.15×）和 10 个白噪声变体（10/5 dB），在真实 Android 引擎评测 CER/WER；参考文本来自 manifest；对当前可用语料无法提供 30/20/20/10/10 自然语料的情况在源码/文档明确说明。
- **真实 release 测试**：安装 release APK 后手动完成首页启动、14s 真实录音保存详情、5 分 24 秒连续真实 UI 录音保存，并采集 `dumpsys meminfo/cpuinfo/battery`。
- **文档/资产**：新增 phase7 说明与测试资产；README、MODEL_REPORT、ARCHITECTURE、TEST_PLAN/REPORT、CHANGELOG 同步 Phase 7 和未完成验收项。

### 2. 调试与问题

- **精度测试编译错误**：`addGaussianNoise` 的 `snrDb` 从 `List<Int>` 传入 Double 参数导致类型不匹配；调用处改为 `snrDb.toDouble()` 后通过。
- **低内存压力**：长会话测试期间初始化后 PSS 达到 1.35GB、Native 约 1.02GB，而 2GB 模拟器仍可运行；该数据量化了 Phase 1 已提示的模型内存风险，未通过该测试掩盖。缓冲压缩只解决音频数组线性增长（会话后 Native 与初始化几乎一致，缓冲峰值 74,880 samples），模型/推理运行时内存是主要来源。
- **实际 release R8 风险**：构造 release 后检查模型 stored、包权限与 debug 签名；安装后实际跑通 Room/音频/引擎/自动保存/详情以及 5:24 录音，确认 R8 规则（Room 生成实现、LiteRT 包保留）有效。release 的 `run-as` 不可用（非 debuggable），因此 DB 检查改由 UI 详情/截图验证。
- **5 分钟实时 UI 测试**：在模拟器无宿主音频输入下，录音倒计时持续推进（05:24 停止前），保存后详情显示“已自动保存”。中途 `dumpsys cpuinfo` 采样为 0%（采样窗口/系统状态），末尾采样 47%，因此文档明确该值只是采样而非严格 P95；电池 100%→100%、25℃，明确不具代表性。
- **精度解释**：Android 流式结果较 Phase 1 全片段 CER 更高（7.21% vs 3.13%），日志发现跨窗重复（“金金属”“才才”“方方式”“暗物指质”）和美国句中边界丢失；这与已知非原生滑窗拼接一致，未在本阶段改动已经通过 Phase 3 回归的合并策略。
- **测试资产**：`Phase7AccuracyAndroidTest` 使用 `testContext.assets/phase7/*`，因此测试 APK 增至 5,818,306 bytes；release APK 不包含这些测试音频。真实 AudioRecord 的 Android 权限/模拟器无宿主音频限制与 Phase 6 相同。
- **系统/环境**：x86_64 模拟器 2GB RAM、无宿主音频；无法提供物理 ARM64/真实麦克风/电池测量；host 仍可用模拟器完成 release 手动烟测与 5:24 录音。

### 3. 验证结果（最终）

- JVM：**86/86**；Lint：**0 errors / 8 warnings**。
- 测试回归（debug/test APK，引擎缓冲优化后）：Room **9/9，0.621s**；UI flow **3/3，15.98s**；离线管线 **7/7，21.479s**；离线录音 UI **1/1，11.33s**；导航 **6/6，16.604s**（撤销麦克风权限）。
- 性能：`PerformanceLongSessionAndroidTest` **1/1，120.226s**；准备 368ms、init 3,816ms、RTF 0.3611、进程 CPU 124,475ms、PSS 1,350,917→1,119,673KB、缓冲峰值 74,880 samples。
- 精度：`Phase7AccuracyAndroidTest` **1/1，131.502s**；zh base CER 7.21%、en base WER 5.21%、zh speed CER 3.57%、en speed WER 7.04%、zh noise CER 8.13%、en noise WER 12.72%、构造混合 CER 8.25%/WER 13.64%。
- Release：`app-release.apk` 285,580,186 bytes，SHA-256 `a8d1e7f1b32ce1c5efd1dfba1eae6e9787f0225952fd31fa5fd1dc06d070b8e8`；14s 真实录音保存与 5:24 真实 UI 录音保存通过；5:24 时 PSS 约 1.25GB；无崩溃/OOM。
- Debug/test APK：298,362,836 / 5,818,306 bytes。

### 4. 未完成 / 最终验收缺口

- 物理 ARM64 真机、真实麦克风中文/英文/中英混合演示、真实环境噪声、自然句内混说、固定 30/20/20/10/10 语料尚缺（当前 6 中文/4 英文/1 构造混合 + 10 语速/10 白噪声派生）。
- 应用 PSS ~1.2–1.35GB 的低内存设备风险；首次输出约 1s（未达 P95 ≤500ms）；中文跨窗重复；自然混说未解决。
- 真实耗电未测（模拟器电池不变）；耳机/蓝牙/来电/音频焦点/发热/长时间真机稳定性未测。
- Release APK 仅为本地 debug-key 签名；SenseVoice 许可证未完成法务复核；原始音频保存未启用。

---

## 2026-12-17 · Phase 8 最终验收补测

### 1. 实现/试验内容

- **FLEURS 扩展语料**：写出 `phase8/fetch_fleurs_corpus.py`，用 hf-mirror 流式访问 Google FLEURS test tar（不下载完整 0.5GB 每语言压缩包），取 2–11s 的 30 中文 + 20 英文片段。FLEURS 原始 WAV 是 32-bit float（fmt=3）且电平很低；脚本用 scipy 读取后峰值归一化到 0.9、转 16-bit PCM（Phase 1 约定），保存到 `app/src/androidTest/assets/phase8` 并生成 manifest。资产共约 13MB，仅进 test APK。
- **`Phase8CorpusAndroidTest`**：90 片段、真实 Android 流式引擎；基础 30 zh/20 en、10 个语速（3 zh + 2 en 源、0.85×/1.15×）、10 个白噪声（同 5 源、10/5dB）、20 个构造中英连续段（前 20 对，0.35s 静音）。断言基础/派生回归阈值并记录逐片段 CER/WER、首次输出音频时间、RTF。
- **`EngineThreadTuningAndroidTest`**（诊断）：`-e threads` 传入 1/2/4，独立进程、30s 音频，记录 prepare/init/PSS/Native/RTF；用于决定是否调整生产线程数。
- **主机麦克风回采**：模拟器改为带音频启动（移除 `-no-audio`，加 `-allow-host-audio`）；主机用 SoundPlayer/ffplay 播放 Phase 1 WAV；通过真实 Memento UI、AudioRecord、引擎、Room 自动保存路径采集，作为真实声学输入可行性试验（不改生产代码）。

### 2. 问题与修正

- **FLEURS 格式不符**：直接解包拿到 fmt=3（32-bit float）、电平峰值约 0.065 的 WAV，`Phase8CorpusAndroidTest` 首次因要求 PCM16 失败。按 Phase 1 约定做峰值 0.9 归一化 + PCM16 转换后重复运行成功；避免低电平影响模型输入。
- **脚本输出路径错误**：第一版 fetch 脚本把资产写到 `app/androidTest/assets/phase8`（漏 `src`），已修复为 `app/src/androidTest/assets/phase8` 并清理错误目录。
- **线程探测 API**：首版使用 `instrumentation.arguments` 编译失败，改 `InstrumentationRegistry.getArguments()`；三线程值均通过。
- **主机麦克风质量**：真实 AudioRecord 路径能采集到主机播放的声音并产生实时文字，但声卡/回声/音量/路由导致转录严重错误（cosyvoice 默认音量 → “我号会落的衣果할요.”；ffplay 最大音量 → “我come朋6.”；三片段连续 → “我机号合作做的比我还还好哟was a big.”）。没有把该结果包装成语音验收通过；详细结果和截图记录在 phase8/README.md 与 TEST_REPORT §18。
- **内存风险**：线程探测显示 1/2/4 线程初始化后 PSS 均约 1.32–1.35GB、Native 约 1.02GB；关闭引擎后可回落到 ~191–194MB。减少线程数不能解决主要内存占用，不调整生产默认 4 线程。
- **测试时长**：90 片段在模拟器上用 263.192s；FLEURS 测试资产使 test APK 到 18,640,271 bytes，release APK 未受影响。

### 3. 验证结果

- `Phase8CorpusAndroidTest` **OK (1 test)，263.192s**：zh_base(n=30) CER **7.60%**，en_base(n=20) WER **11.96%**；zh_speed(6) CER 12.99%，en_speed(4) WER 8.12%；zh_noise(6) CER 10.01%，en_noise(4) WER 18.23%；mixed20(20) CER 8.25% / WER 14.62%；首次输出均 1000ms；init 1,648ms；init PSS 1,354,440KB。
- 线程探测：PSS/Native 无有意义下降；RTF 单次 1/2/4 线程分别 0.2545/0.1885/0.2469，波动明显。
- 主机回采：证明真实输入路径工作，质量不可接受；仍需物理设备真人直说。
- 旧结果保持：JVM 86/86、Lint 0 errors/8 warnings；Release 1.0.0 未重建，SHA-256 `a8d1e7f1…`；既有回归测试结果见 Phase 7。

### 4. 未完成 / 最终验收缺口

- 固定语料：数量达到 30 中文/20 英文/20 mixed/10 语速/10 噪声，但 mixed 是真实录音的句子级拼接（非自然句内混说），噪声为白噪声合成（非真实环境），语速为合成派生；大批真实独立语料与真实噪声仍缺。
- 物理 ARM64 真机、真人直接对麦克风的中文/英文/中英混合演示、真实耗电/发热/蓝牙/耳机/来电/音频焦点、低内存设备 OOM 风险、首次输出 ~1s、SenseVoice 许可证、release debug key 签名仍未解决。
- 主机麦克风回采不适合作为最终验收语音数据；未修改主机默认音频设备/驱动。

---

## 2026-12-17 · Phase 9 自然中英混说（SEAME）与真实环境噪声评估

### 1. 内容

- **自然句内混说资产**：`phase9/fetch_seame.py` 从 hf-mirror 下载 `AudioLLMs/seame_dev_man`（SEAME dev, 278MB parquet，缓存 `.tools/seame/`），用 pyarrow 扫描前 80 行，筛出 20 段 2–8s、参考答案同时含中英文的真实句内混说录音，转 16kHz PCM16、峰值 0.9；参考为 SEAME `answer`（评估时去除 (em)/(ppb)、[lah] 等标注与 # 标记）。仅进 test assets。
- **真实环境噪声**：`phase9/fetch_noise.py` 从 `Willy030125/ambient_noise_audio`（CC）的 41MB `train.tgz` 取 6 段 5s 真实 crowd/ambient 录音（0.25 峰值）→ `assets/phase9/noise/`。
- **`Phase9CodeSwitchAndroidTest`**：20 段 SEAME 真实录音在真实 Android 流式引擎上评估，分别计算中文 CER、英文 WER、整体 CER，记录检测语言、RTF 和逐片段文本。
- **`Phase9RealNoiseAndroidTest`**：10 中文 + 10 英文 FLEURS 与 6 段真实 crowd noise 按 10dB/5dB SNR 混合（噪声循环铺满），40 段真实引擎评估。
- 无生产代码变更；新增测试资产 `assets/phase9/`（约 4.4MB）；phase9 文档、README、MODEL_REPORT、TEST_PLAN/REPORT、CHANGELOG 更新。

### 2. 调试与问题

- **pip 默认源安装 pyarrow 卡住**：首轮 `pip install --target .tools/py pyarrow` 5 分钟无输出被转后台；终止后改用阿里云镜像安装成功（pyarrow 26.0.1，仅本地工具目录，不进 APK/生产依赖）。
- **SEAME 源码编码显示**：终端 GBK 下打印中文为乱码，但 manifest 以 UTF-8 写入，androidTest 读取正常使用；不在日志里逐条打印中文参考。
- **编译错误**：`Phase9CodeSwitchAndroidTest` 初版把 `started` 误写为 `start.exceptionOrNull()`；改为 `started` 后通过。`Phase9RealNoiseAndroidTest` 初版 `FloatArray` lambda 中 `noise * gain` 是 Double；改为 `gain.toFloat()` 后通过。
- **SEAME 许可证**：AudioLLMs/seame_dev_man 卡片未写明确 license（SEAME 原始语料研究用途）；仅本地测试使用，未进 app/release；已在 SOURCES.md/README 标注需发布前核对条款。
- **自然混说结果**：真实 SEAME 句子内混说整体 CER 33.59%、英文 WER 61.63%、中文 CER 41.76%。与 Phase 1/7 预测一致（单语言窗口），本次首次用真实自然混说语料量化；未改模型路线。
- **噪声结果**：真实 crowd noise 10dB 中文 CER 11.45%/英文 WER 13.84%，5dB 13.79%/18.61%；均可用，较无噪下降但不劣于 Phase 8 白噪声组。

### 3. 验证结果

- `Phase9CodeSwitchAndroidTest`：**OK (1 test)，62.445 s**；整体 CER 33.59%、中文 CER 41.76%、英文 WER 61.63%、17/20 同时输出中英文、lang zh 15/en 2/yue 3、mean RTF 0.4859。
- `Phase9RealNoiseAndroidTest`：**OK (1 test)，95.694 s**；zh10dB CER 11.45%、en10dB WER 13.84%、zh5dB CER 13.79%、en5dB WER 18.61%、mean RTF 0.2797。
- 最终构建：`:app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug` 成功；JVM 86/86；Lint 0 errors / 8 warnings；Debug APK 298,362,836 bytes；test APK 23,246,405 bytes；Release 1.0.0 未重建（285,580,186 bytes）。

### 4. 未完成 / 最终验收缺口

- 物理 ARM64 真机、真人直接对麦克风的中文/英文演示、真实耗电/发热/耳机/蓝牙/来电/音频焦点、低内存设备 OOM 风险、首次输出约 1s、中文跨窗重复、Release APK debug-key 本地签名、SenseVoice 许可证复核仍未关闭。
- 自然句内中英混说已确认不可用（模型能力限制），需在最终报告明确说明；未以更换模型/云端/系统识别规避。

---

## 2026-12-19 · Phase 10 可选原始录音保存（WAV）与验收收尾

### 1. 内容

- 设置页录音分区新增「保存原始录音」开关（默认关闭，`save_audio` 存 `memento_settings`）；`SettingsViewModel` 暴露 `saveAudio` StateFlow 与 `setSaveAudio`。
- 新增 `speech/audio/PcmWavWriter.kt`（纯 Kotlin + `java.io.RandomAccessFile`）：流式写 16 kHz mono PCM16 WAV，44 字节 RIFF 头，`flushHeader()` 周期回写长度，`finish()` 空文件/失败自动删除，`abort()` 立即清理；JVM 可测。
- `RecordingViewModel` 新增 `audioDirectory` 构造参数（生产 `dataContainer.audioDirectory` = `filesDir/audio`）：开关开启时每次录音创建 `recording_<ts>.wav`，`onChunk` 同步写入；`saveProgress`/`finish`/`retrySave` 带 `audioPath`；`audioWarning` 写入失败提示（录音页可见）；无确认文字中断不建便签并删 WAV；保存失败可重试时保留 WAV；清理部分文件；`onCleared` 中止未保存写入。
- 新增 `domain/usecase/CleanupOrphanAudioUseCase.kt`：新录音开始且开关开启时，删除 `filesDir/audio` 中未被任何便签引用、且 canonical 父目录就是该目录的孤立文件（不动被引用文件、子目录、目录外文件）。
- `NoteDetailScreen`：显示「原始录音 · WAV · 16 kHz」卡片与播放/停止按钮，`MediaPlayer` 真实播放，`DisposableEffect` 释放；文件缺失/播放失败 Toast。`NoteDetailUiState` 增加 `audioPath`。
- `AppDataContainer` 暴露 `audioDirectory`；导航把 `audioDirectory` 注入 `RecordingViewModel`、`saveAudio` 注入 `SettingsScreen`。
- 新增测试：JVM `PcmWavWriterTest`（3）、`CleanupOrphanAudioUseCaseTest`（3）；`MementoUiFlowTest` 新增 1 个 UI 流程；`RecordingPipelineAndroidTest` 新增 5 个（写出/删除清理、关闭不写、中断恢复+孤儿清理、无文字中断清理、保存失败重试保留同一 WAV）；测试偏好访问改 `targetContext` 并在 `@After` 重置。
- 文档：`phase10/README.md`、`README.md`、`docs/TEST_REPORT.md` §20、`TEST_PLAN.md`、`CHANGELOG.md`、`DEVELOPMENT_LOG.md`、`ARCHITECTURE.md`、`DATABASE_SCHEMA.md`、`UI_DESIGN.md`；截图 5 张。

### 2. 调试与问题

- `compileDebugKotlin` 两处：`releaseRecorderAndQueue()` 中 `activeRecorder?.release()` 为 suspend，需要函数保持 `suspend`（中途误改回非 suspend）；`RecordingViewModel` 构造参数 `repository` 原为非 `private val`，新增 `CleanupOrphanAudioUseCase(repository, audioDirectory)` 后需改为 `private val`。
- 尝试把 `mipmap-anydpi-v26` 移到 `mipmap-anydpi` 以消除 `ObsoleteSdkInt` lint 警告，但 AAPT 在清理旧资源后报 `resource mipmap/ic_launcher not found`（增量构建/资源合并异常），已立即回退到 `mipmap-anydpi-v26` 并重建成功；该警告保留。
- 新 JVM 测试 `CleanupOrphanAudioUseCaseTest` 方法返回 `Result`/`Int` 被 JUnit 判为 `initializationError`（非 `Unit` 返回类型），给三个方法显式加 `: Unit = runBlocking` 后通过。
- `retrySave()` 竞态：首次 `stopJob` 在 `performStop` 的 `finally` 中清理 WAV 前，用户重试可能在旧协程结束前执行 `autoSaver.finish`，读到已删除路径/仍失败；改为同步置 `Finishing`、在新协程中先 `previousStop?.join()` 再保存。修复后 `saveFailure_retryKeepsSameAudioPathAndSavedWav` 单独 21.9s 通过，联合回归 31/31 通过。
- `saveFailure_retry...` 测试曾误用 `awaitPhase` 立即读回旧 `Error` 状态；改为 `uiState.first { it.phase == Saved }` 等待真实结果。
- 联合测试顺序中 `MementoRecordingUiAndroidTest` 与 `SenseVoiceEngineAndroidTest`/`AudioRecorderAndroidTest` 同进程时出现 `ComposeNotIdleException`（Compose-Espresso link 空闲超时）；单独运行该测试 168.909s 通过。暂记录为已知测试进程问题，未改生产代码。
- 手动 `run-as` 写 SharedPreferences 失败（heredoc 在 `run-as sh -c` 下不工作）；改为在 UI 设置页真实点击开关，确认 XML `save_audio=true` 后再录音。

### 3. 验证结果

- JVM **92/92**；`NoteDatabaseAndroidTest` 9/9；`MementoUiFlowTest` 4/4；`RecordingPipelineAndroidTest` 12/12（77.376s）；`MementoNavigationTest` 6/6；联合回归 **31/31**（182.902s）；`MementoRecordingUiAndroidTest` 单独 1/1（168.909s）；`SenseVoiceEngineAndroidTest` 1/1；`AudioRecorderAndroidTest` 1/1；Lint 0 errors / 8 warnings。
- 手动 Debug：真实录音 19.4s → `files/audio/recording_1797666815808.wav` 620,588 bytes（`file`: WAV audio, LE, 16-bit, mono, 16000 Hz, PCM），DB `audioPath` 指向该文件；详情页点击播放变为“停止播放”；删除便签后 DB 与 WAV 均清除。
- 手动 Release（R8）：开启开关真实录音 13s → 详情显示原始录音并可播放；无 `FATAL EXCEPTION`/类缺失；关闭开关不写 WAV。
- 产物：Release 285,584,338 bytes（SHA-256 `41af8f5fa888233de3d8694c7d6db2981d0219a741a92b9f62f3363d734adf33`，debug key）；Debug 298,900,765 bytes；test APK 23,246,405 bytes。

### 4. 未完成 / 最终验收缺口

- 物理 ARM64 真机与真人直接对麦克风的中文/英文演示；真实耗电/发热、蓝牙/耳机/来电/音频焦点、低内存设备 OOM（PSS ~1.2–1.35GB）；首次输出约 1s（未达 P95≤500ms）；中文跨窗重复；自然句内中英混说不可用（模型限制）；Release debug-key 本地签名；SenseVoice 上游许可证复核。
- `MementoRecordingUiAndroidTest` 与其他 Compose 测试同进程时的 idling 超时问题需在最终验收前拆分/隔离。

---

## 2026-12-19 · Phase 11 首字输出延迟诊断（早期首窗）

### 1. 内容

- `AsrEngineConfig` 新增可选 `earlyFirstWindowMs: Int = 0`（默认不启用），并校验 ≥0、< stride、对应整样本数；派生 `earlyFirstWindowSamples`。
- `SenseVoiceStreamingEngine`：启用时首个窗口结束于 `earlyFirstWindowSamples`，之后立即回到 `strideSamples` 网格（1s、2s…），保证后续窗口、提交逻辑与最终转写与基线一致。
- 新增 JVM 测试 2 个（`SenseVoiceStreamingEngineTest`）：`earlyFirstWindow_onlyAddsProvisionalFirstTick_andKeepsFinalTranscript`、`earlyFirstWindow_zeroIsDefault_andInvalidValuesAreRejected`；JVM 总数 94/94。
- 新增仪器诊断 `Phase11FirstOutputLatencyAndroidTest`：加速喂入（0/500/800/900 ms）与实时 20ms 节拍（0/500 ms）两个方法，记录 firstAudioMs、firstWallMs、firstInferMs、CER/WER、RTF、窗口数与首段 partial/最终文本。
- 生产 `RecordingViewModel` 未改动，默认仍为首窗 1 s。

### 2. 结果

- 加速喂入：500/800/900 ms 首次非空音频时间分别 500/800/900 ms；500/600 ms 的 STABILITY 12 段 sameText=true，800/900 ms 最终文本与基线逐段一致；RTF 0.3834（基线）→0.4182–0.4254。
- 实时节奏：默认配置首次墙钟 1269–1427 ms（音频 1000 ms + 推理约 0.27–0.43 s）；500 ms 早期首窗为 814–970 ms。仍未达到 P95 ≤ 500 ms。
- 早期首窗首段 partial 很短/不稳定（`Okay.`/`Yeah.`/`.`/`The cabbbage.`），只改善出现时间，不提升首窗内容质量。
- JVM 94/94；联合回归 31/31（70.74 s）；Lint 0 errors / 8 warnings；Release 未重建。

### 3. 调试与问题

- 新增单测最初断言 `earlyFirstWindowMs=150` 失败（150 ms 在 16 kHz 下是 2400 个整样本，合法），改为断言 150 合法、负数与 1000（=stride）非法。
- 单测 `earlyFirstWindow_onlyAdds...` 初版用 `sine(2.5 - 0.8).copyOfRange(0,0)` 无意义调用且切片索引易错，改为先喂 0–0.8 s 再喂 0.8–2.5 s 的明确切片。
- 实时节奏测试使用 `SystemClock.sleep` 补齐 20 ms 节拍，测的是“音频到达 + 推理完成”的真实首字延迟，而非加速喂入的引擎下限。

### 4. 未完成 / 最终验收缺口

- P95 ≤ 500 ms 仍未达成（默认 ~1.27–1.43 s，早期首窗 ~0.81–0.97 s）；是否启用早期首窗需产品/真机决策，未擅自更改默认或技术路线。
- 物理 ARM64 真机/真人直接麦克风、真实耗电/发热/低内存、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核仍未关闭。

---

## 2026-12-19 · Phase 12 跨窗重复 token 修复（流式拼装去重）

### 1. 定位

- 新增 `Phase12DuplicateDiagnosticAndroidTest`，逐窗口打印 6 段 FLEURS 中文（zh_01…zh_06）的 confirmed/partial。
- 基线复现：`zh_02` 第 8 窗提交“金”后 final 窗口再提交“金” → “金金属”；`zh_05` 第 6 窗提交“利”后 final 窗口再提交“利” → “利利用”。
- 原因：SenseVoice 对重叠音频重新解码，同一 token 在相邻窗口时间戳漂移；上一窗口已提交的边界 token 在下一窗口落到 commit cutoff 之后被再次追加。

### 2. 修复

- `SenseVoiceTranscriptAssembler.commitRange` 对候选 token 前缀去重：若候选 `text` 等于已提交最后 token 且 `candidate.startSec - lastCommitted.endSec <= 0.2s`，丢弃；更远的同文本 token 保留（`BOUNDARY_DUPLICATE_TOLERANCE_SEC = 0.2`）。
- 新增 JVM 测试 2 个：`boundaryDuplicateToken_isDroppedWhenNextWindowReemitsIt`、`sameTokenWellPastBoundary_isKept`；JVM 总数 96/96。
- 调试：新增两个测试初版场景构造有误（提交窗口与时间戳不匹配），改用 W2/W3/W4 明确窗口与时间戳后通过。

### 3. 验证

- 诊断测试修复后 `zh_02` = `…当然也是金属。`、`zh_05` = `…得到有效利用时…`（25.182 s）。
- `Phase8CorpusAndroidTest`（90 片段，375.89 s）：zh base CER 6.41%（前 7.60%）、en base WER 10.68%（前 11.96%）、zh speed 10.10%、en speed 6.34%、zh noise 10.01%、en noise 14.08%、mixed20 CER 6.67%/WER 13.31%。
- `Phase9CodeSwitch` 整体 CER 33.43%（前 33.59%）、英文 WER 61.63%（不变）；`Phase9RealNoise` zh10dB 10.22%（前 11.45%）、en10dB 13.19%（前 13.84%）、zh5dB 12.77%、en5dB 18.27%。
- 联合回归 31/31（69.431 s）；JVM 96/96；Lint 0 errors / 8 warnings。
- Release 重新构建：285,584,338 bytes，SHA-256 `2a0c750e11b5418726b9518d9b71ae0f82e872505952a6f567c63d7a936a0f24`（debug key）。

### 4. 未关闭

- 物理 ARM64 真机/真人直接麦克风、真实耗电/发热/低内存、P95 ≤ 500ms 首字延迟（Phase 11 早期首窗默认关闭）、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核、`MementoRecordingUiAndroidTest` 同进程 idling 超时（单独通过）。

---

## 2026-12-21 · Phase 13 UI 视觉重构（「纸上留声」· Refactoring UI 约束）

### 1. 内容

- 获取并阅读 `edisonmbli/refactoring-ui-skill`（SKILL.md + 02/03/04/05/06/08/12/13/14 参考文件），按 Workflow C/D 做视觉审计；因项目是 Compose，按 skill 的"现有系统优先"原则翻译为 Compose token，不引入 Tailwind。
- 新色板：Background #F5F0E6、Surface #FFFDF8、SurfaceWarm #FAF6EE、Beige #EDE4D5、PrimaryText #2C2924、SecondaryText #6B6357、SecondaryTextDeep #575046、Accent #B08E6A、AccentDeep #7B5C3E、AccentShade #5A432D、Success #4F7058、Error #A34E47、Divider #E3DACB。
- 新尺寸/阴影 token：Space2、SmallCorner、RuleWidth、RuleWidthBold、RecentCardWidth、InputHeight、PrimaryButtonHeight、ControlSize、ControlSizeSmall；`MementoElevation` 五档。
- 新字体角色：Index、Quote、Timer、NoteTitle、ReadingBody；TitleLarge 22sp；Display 系行高收敛。
- 新增 `Paper.kt`（PaperBackground/paperSurface/BronzeRule/EditorialLabel/ruledPaper/PaperDivider/SealDisc）；Home 重写为纸本封面式布局；TopBar 左对齐 + 铜线；NoteCard 索引卡；EmptyState 纸面化；Recording/Detail 使用横线纸与 ReadingBody；Settings/Search/History 标题加铜线并归位离散值。
- 重新生成字体子集（charset 357）。

### 2. 调试与问题

- 首页首次截图（`.scratch/ui1-home.png`）发现麦克风按钮被纵向拉伸成椭圆：hero Column 在有限高度内被挤压，`MicHaloSize` Box 未固定比例。改为 hero 区域 `verticalArrangement = Center` 并收紧间距（12/8/20）后恢复正圆（`.scratch/ui1-home2.png`）。
- 占位文字原用 `SecondaryText.copy(alpha = 0.75f)`，在纸上对比度约 3.2:1；改为不带透明度的 `SecondaryText`（5.2:1），去掉"用透明度做灰"的写法。
- `MementoTopBar` 重写后需保留 `TOP_BAR_TITLE`、`BACK_BUTTON` 等 testTag，避免导航/UI 测试失效；联合回归 31/31 验证通过。
- 搜索页手动验证时先点击了页面标题而非输入框，输入未生效；改点输入框后正常（无代码问题）。

### 3. 验证

- JVM 96/96；Lint 0 errors / 8 warnings；联合回归 31/31（64.778 s）；其余设备测试 3/3（27.253 s）。
- 手动截图：Home（空态/有便签）、历史、详情、搜索（空态/结果）、设置、录音页；演示便签验证后已删除。
- Release 重新构建：285,591,510 bytes，SHA-256 `f7aa62951332dd24c36734d4a31dfde0ec5d31151874536fa5084abe832b0a46`（debug key）；Debug 298,901,557 bytes；test 23,246,405 bytes。

### 4. 未完成 / 取舍

- 未做深色模式（需单独"夜纸"色板）；矮屏（<640dp）hero 区略紧；录音页横线纸行距 29dp 与 ReadingBody 绑定，改字号需同步。
- 既有未关闭项不变：物理 ARM64 真机/真人直接麦克风、真实耗电/低内存、P95 ≤ 500ms 首字、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核。

---

## 2026-12-21 · Phase 14 Looseleaf 手绘纸本 UI（推翻 Phase 13）

### 1. 过程

- 用户对 Phase 13「纸上留声」不满意，指定参考 Looseleaf（<https://kevintngo.github.io/looseleaf/>）并允许推倒重来。
- 先按 PickUI 首页调研 61 个组件库，试做了一版未提交的「Obsidian Glass」深色玻璃 UI；用户随后要求撤销并改选 Looseleaf，玻璃尝试用 `git stash push -u` 保存为 `glass-attempt-phase14`，恢复 Phase 13 基线后整体重写为手绘纸本。
- `git checkout --` 曾被安全网拦截（禁止丢弃未提交改动），改用 `git stash` 安全回退，未丢失工作。

### 2. 实现

- 色板：桌面 `#A8C8BB`/`#93B4A7`；纸张 `#F8F5EE`/`#ECE6DA`/`#FBF6E9`/`#F8F2DE`/`#DCC8A3`/`#FBF8F1`；墨 `#2A2420`/`#4A423B`/`#5A554E`；马克笔 `#DF6B3C`、橙褐字 `#A4502A`、高亮 `#F8DC4C`、红毡 `#C2412D`、绿毡 `#3B7A4B`、蓝墨 `#2C4F9E`；便利贴五色。
- `Sketch.kt`：确定性抖动的手绘圆角矩形/圆形路径、双层柔影、纸面渐变、胶带、便利贴、荧光笔高亮、手绘下划线/横线本。
- 字体：LXGW WenKai（SIL OFL 1.1）Regular/Medium 子集 161KB/档，用于静态界面文案；动态内容系统 Sans；`scripts/build_fonts.py` 改为构建 WenKai 并复制 OFL；移除 Noto Serif SC。
- 页面：Home 改为绿色桌面 + 贴胶带黄色便利贴（标签/问题/下划线/马克笔橙麦克风圆章）+ 五色便利贴横滑最近记录 + 纸片胶囊 dock；Recording 横线本录音稿 + 马克笔橙波形；NoteDetail 整页手绘纸片；Settings 分组纸片卡；Search 纸片搜索框；History/Search 手绘纸张卡。
- 截图：`docs/screenshots/ui-sketch-*.png`。

### 3. 调试

- 首页初版便利贴高度过大导致「最近记录」与便利贴重叠、麦克风圆章挤到 72dp；改为内容自适应高度、恢复 140dp 圆章。
- `CaptureOrb` 的参数名 `size` 与 `DrawScope.size` 冲突导致 `minDimension` 解析错误，改名 `orbSize`。
- 胶带初版在便利贴下层，改为在便利贴之后绘制以盖住上边缘。
- `Sketch.kt` 的 `Modifier.composed` 触发 Lint `UnnecessaryComposedModifier`（2 条），改为普通扩展函数后回到 0 errors / 8 warnings。
- 移除 Noto Serif SC 后重新生成字体子集并确认字体/许可证仅保留 Instrument Serif + LXGW WenKai。

### 4. 验证

- JVM 96/96；Lint 0 errors / 8 warnings；联合回归 31/31（77.007 s）。
- 截图走查 Home/历史/详情/设置/搜索/录音页；示例便签验证后已删除。
- Release 重新构建：285,464,161 bytes，SHA-256 `f947e2a697266b13f7688fffaff8732fe21394d1ac6f41e3e1b817379924ba11`（debug key）。
