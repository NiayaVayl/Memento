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
