# Memento · 测试报告

## 阶段 0 · 项目初始化

- **测试日期**：2026-12-15
- **结论**：Phase 0 验收项全部通过（工程构建、安装、启动、页面导航）。
- **测试方式**：Gradle 构建、JUnit 单元测试、Compose 仪器测试、Android Lint、API 36 模拟器安装/启动/截图/导航、APK 权限检查、飞行模式启动检查。
- **重要说明**：`connectedDebugAndroidTest` 在本机宿主机环境因 UTP runner 启动失败（tooling 问题，见第 8 节）无法产出结果；同一测试 APK 通过 `adb shell am instrument` 直接运行，**6/6 通过**。真实音频、ASR、数据库功能按计划尚未进入实现。

## 1. 测试环境

| 项 | 值 |
|---|---|
| 操作系统 | Windows 11（10.0.26200） |
| 主机 JDK | 构建使用 JetBrains Runtime 21.0.8（IDEA 自带 JBR；命令行默认 Java 为 24.0.2） |
| Android Studio | 2026.2.1（自带 JBR 25.0.3，高于 Gradle 8.14.3 支持范围） |
| Android SDK | `D:\Android\Sdk`，Platform `android-36`，Build-Tools `36.1.0` |
| adb | 37.0.1 |
| 模拟器 | Android Emulator 37.2.12.0，WHPX 可用 |
| AVD | `memento_api36`（Android 16 / API 36 / x86_64 / google_apis），工作区自包含 `.avd-home`；720×1280、320dpi、4 核、2GB RAM |
| 设备启动 | 冷启动 75,224 ms 完成 `sys.boot_completed=1`；启动后 `mCurrentFocus` 为应用 Activity，系统状态栏正常显示 |

> 最初尝试的 Pixel 7 1080×2400 AVD 在并行运行 Gradle 构建/检查时出现 guest 负载过高与 SystemUI ANR；改用 720×1280 轻量配置、独立干净启动并在模拟器启动期间不并行重负载构建后稳定。该模拟器性能数据不代表实体设备表现。

## 2. 执行结果总览

| 检查项 | 命令 / 方法 | 结果 |
|---|---|---|
| Debug 构建 | `./scripts/build.sh --no-watch-fs --console=plain :app:assembleDebug` | **BUILD SUCCESSFUL** |
| 测试 APK 构建 | `:app:assembleDebugAndroidTest` | **BUILD SUCCESSFUL** |
| 单元测试 | `:app:testDebugUnitTest` | **4 tests, 0 failures, 0 errors, 0 skipped**（0.051s） |
| 仪器测试（直接 adb） | `adb shell am instrument -w -r com.memento.app.test/androidx.test.runner.AndroidJUnitRunner` | **OK (6 tests)**（12.697s） |
| 仪器测试（Gradle connected 任务） | `:app:connectedDebugAndroidTest` | ❌ 宿主机 UTP runner 启动失败，未执行测试（见第 8 节） |
| Android Lint | `:app:lintDebug` | **0 errors, 4 warnings**（见第 7 节） |
| APK 安装 | `adb install -r app/build/outputs/apk/debug/app-debug.apk` | **Success** |
| 应用冷启动 | `adb shell am start -W -n com.memento.app/.MainActivity` | Status ok；冷启动实测 1.8s–3.4s（模拟器）；前台焦点为 `com.memento.app/.MainActivity`；进程存活；crash buffer 为空 |
| 首页 UI | 截图人工核对（720×1280） | 通过；见 `docs/screenshots/phase0-home.png` |
| 导航 | 仪器测试 + 手工点击麦克风并返回 | 首页 ⇄ 每个入口导航正常；见第 5、6 节 |
| 权限边界 | `aapt2 dump permissions app-debug.apk` | 无 `INTERNET`、无 `RECORD_AUDIO`；仅 AndroidX 自动生成的 `com.memento.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` |
| 离线启动 | 飞行模式开启后 force-stop + 启动 | Status ok，前台为应用；飞行模式随后恢复关闭 |

最终产物：

| 产物 | 路径 | 大小 | SHA-256 |
|---|---|---|---|
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` | 12,582,984 bytes | `7bc1e8a61e53bb6781d771d3b489ea34e1d0e942fd0a9fe856443203e13271e0` |
| 仪器测试 APK | `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` | 1,015,740 bytes | — |

## 3. Phase 0 用例逐项结果

| 编号 | 用例 | 结果 | 证据 |
|---|---|---|---|
| P0-B1 | 工程构建 | ✅ PASS | `BUILD SUCCESSFUL`，生成 12.58 MB debug APK |
| P0-U1 | 详情路由嵌入 ID | ✅ PASS | `MementoDestinationTest` 4/4 通过 |
| P0-U2 | 详情参数声明 | ✅ PASS | 同上 |
| P0-U3 | 路由唯一 | ✅ PASS | 同上 |
| P0-U4 | 主路由集合完整 | ✅ PASS | 同上 |
| P0-I1 | 首页为起始页且入口齐全 | ✅ PASS | 仪器测试 `homeIsTheStartDestination` |
| P0-I2 | 麦克风 → 录音占位 → 返回 | ✅ PASS | `microphoneButtonOpensRecordingAndBackReturnsHome`；手工点击验证 UI 树出现“实时录音 / 即将接入 / Phase 2–3”文案，返回键回到首页 |
| P0-I3 | 搜索 → 占位 → 返回 | ✅ PASS | `searchButtonOpensSearchAndBackReturnsHome` |
| P0-I4 | 历史 → 占位 → 返回 | ✅ PASS | `historyButtonOpensHistoryAndBackReturnsHome` |
| P0-I5 | 设置 → 占位 → 返回 | ✅ PASS | `settingsButtonOpensSettingsAndBackReturnsHome` |
| P0-I6 | 四入口连续往返 | ✅ PASS | `everyPrimaryDestinationCanBeOpenedSequentially` |
| P0-M1 | 安装到模拟器 | ✅ PASS | `adb install` → Success（应用包 `com.memento.app`） |
| P0-M2 | 启动应用 | ✅ PASS | `Status: ok`、`Activity: com.memento.app/.MainActivity`、`mCurrentFocus` 匹配、crash buffer 为空 |
| P0-M3 | 首页视觉检查 | ✅ PASS | 截图核对：暖米白背景、深灰文字、暖棕麦克风圆钮、48dp+ 触控、留白与间距、无裁切溢出；见 `docs/screenshots/phase0-home.png` |
| P0-M4 | 点击导航 | ✅ PASS | 仪器测试 6/6 + 手工麦克风往返 |
| P0-M5 | 权限与离线边界 | ✅ PASS | 无 `INTERNET`/`RECORD_AUDIO`；飞行模式可启动 |
| P0-M6 | Lint 检查 | ✅ PASS（0 error） | 4 条 warning 均为已知/可解释项 |

## 4. 构建与单元测试

最终验证命令（Git Bash，`JAVA_HOME` 指向 JDK 21）：

```bash
./scripts/build.sh --no-watch-fs --console=plain \
  :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
# BUILD SUCCESSFUL in 39s
```

单元测试报告（`app/build/test-results/testDebugUnitTest/TEST-com.memento.app.navigation.MementoDestinationTest.xml`）：

```text
tests="4" skipped="0" failures="0" errors="0"
com.memento.app.navigation.MementoDestinationTest
```

> 说明：`./scripts/build.sh` 把 Gradle 用户目录、临时目录与 Android 用户目录放在项目内（`.gradle-home`、`.tmp`、`.android-home`），以适配本机全局缓存目录不可写/需要隔离的情况；这些目录均已加入 `.gitignore`。

## 5. 仪器测试（Compose 导航）

测试类：`com.memento.app.MementoNavigationTest`，运行于真实 `MainActivity`。直接运行命令与输出摘要：

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk            # Success
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk  # Success
adb shell am instrument -w -r com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
# Time: 12.697
# OK (6 tests)
```

通过的 6 个用例：

1. `homeIsTheStartDestination` — 首页可见，麦克风 / 搜索 / 历史 / 设置入口可见。
2. `microphoneButtonOpensRecordingAndBackReturnsHome` — 点击麦克风进入“实时录音”，返回首页。
3. `searchButtonOpensSearchAndBackReturnsHome` — 点击搜索进入“搜索”，返回首页。
4. `historyButtonOpensHistoryAndBackReturnsHome` — 点击历史记录进入“历史记录”，返回首页。
5. `settingsButtonOpensSettingsAndBackReturnsHome` — 点击设置进入“设置”，返回首页。
6. `everyPrimaryDestinationCanBeOpenedSequentially` — 四个入口连续往返后首页仍正常。

## 6. 模拟器 UI 与手工验证

- 首页（`docs/screenshots/phase0-home.png`）：720×1280 下完整显示品牌词、日期“12月15日 · 星期二”、欢迎文案、麦克风按钮、最近记录空状态、历史记录与设置入口；状态栏图标可见，无文字截断或布局溢出。
- 录音占位页（`docs/screenshots/phase0-placeholder.png`）：点击麦克风后可见返回按钮、“实时录音”、“即将接入”及“真实音频采集与本地流式识别将在 Phase 2–3 接入。”；返回后首页恢复。
- 离线检查：`cmd connectivity airplane-mode enable` → `airplane_mode_on=1` → force-stop 后重新启动应用，`Status: ok`、`mCurrentFocus` 为 `com.memento.app/.MainActivity`、crash buffer 为空；随后恢复飞行模式为 0。Phase 0 不含网络能力，断网启动正常；真实断网识别验证留待 Phase 3/6。
- 启动耗时观察：首次冷启动约 3.4s（模拟器高负载），后续冷启动约 1.8s；仅作环境记录，不作为性能指标。

## 7. Android Lint

`app/build/reports/lint-results-debug.txt`：**0 errors, 4 warnings**。

| 编号 | Warning | 处置 |
|---|---|---|
| 1–3 | `NewerVersionAvailable`：Kotlin 2.5.0、Coroutines 1.11.0 等有更新版本 | 有意保留当前经过验证的兼容矩阵（AGP 8.13.2 / Gradle 8.14.3 / Kotlin 2.2.21）；后续升级时统一评估，不单独追新 |
| 4 | `ObsoleteSdkInt`：`mipmap-anydpi-v26` 目录在 minSdk 26 下“可合并到 mipmap-anydpi” | 保留标准 `-v26` 目录：尝试移至 `mipmap-anydpi` 后 AAPT 资源链接报 `mipmap/ic_launcher not found`，已回退，属可接受兼容写法 |

## 8. 未解决问题与说明

1. **`connectedDebugAndroidTest` UTP 宿主启动失败**：Gradle 任务在测试执行前报 `Fatal error while executing main with args: --proto_config=...`、`Failed to receive the UTP test results`，生成 2 行的 UTP 日志与空结果目录；重复运行结果一致。应用 APK 与测试 APK 本身均已构建成功，同一测试 APK 用 `adb shell am instrument` 直接执行 **6/6 全部通过**。属于本机 Gradle/UTP 宿主工具链问题，不影响 Phase 0 验收；可在正常宿主环境或后续升级 AGP/Gradle 后复测。
2. **尚未实现的功能（按阶段计划）**：真实 `AudioRecord` 采集、TensorFlow Lite / LiteRT 模型加载与推理、流式 partial/final 识别、Room 数据库、便签编辑/历史/搜索、完整 UI 页面。Phase 0 未用 Mock 或假数据填补这些空白，占位页已明确标注。
3. **测试设备**：仅在 API 36 x86_64 模拟器上验证；尚未在实体 Android 设备上做兼容与性能测试，将在后续阶段补充。
4. **JDK 版本**：Android Studio 2026.2.1 自带 JBR 25 与 Gradle 8.14.3 不兼容（支持 17–24）；需在 IDE 中指定 Gradle JDK 为 17–24（本机验证为 JDK 21）。
5. **环境权限**：模拟器在本机沙箱中需要放宽权限才能启动 netsim/写入工作区 AVD；已通过工作区自包含 `ANDROID_AVD_HOME` / `ANDROID_EMULATOR_HOME` 与项目内缓存目录隔离，不修改全局配置。

## 9. Phase 0 验收对照

| 验收项 | 状态 |
|---|---|
| Gradle 构建成功 | ✅ `BUILD SUCCESSFUL` |
| App 可以安装 | ✅ `adb install` Success |
| App 可以启动 | ✅ `Status: ok`，前台 Activity 正确，无崩溃 |
| 页面导航正常 | ✅ 6 个仪器测试通过 + 手工验证 |
| 项目目录结构、基础首页、可编译工程、README.md | ✅ 已交付 |
| 文档更新 | ✅ README、PRD 摘要、ARCHITECTURE、UI_DESIGN、TEST_PLAN、TEST_REPORT、DEVELOPMENT_LOG、CHANGELOG、模型/数据库待办文档 |
| Git 仓库 | ✅ 已初始化并提交（见提交记录） |

**Phase 0 结论：验收项全部满足。待项目负责人确认后进入 Phase 1（ASR 模型验证）。**

---

## 10. 阶段 0 · UI 质感升级（2026-12-15）

本轮针对字体、排版、交互与动效进行升级，不改变权限、隐私、导航路由或 Phase 0 的功能边界。

### 10.1 执行结果

| 检查项 | 命令 / 方法 | 结果 |
|---|---|---|
| 最终构建 + 单元测试 + Lint | `./scripts/build.sh --no-daemon --no-watch-fs --console=plain :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug` | **BUILD SUCCESSFUL in 1m 20s** |
| 单元测试 | `:app:testDebugUnitTest` | **4 tests, 0 failures, 0 errors**（0.04s） |
| Android Lint | `:app:lintDebug` | **0 errors, 4 warnings**（与上一轮相同：3 条版本更新提示 + `mipmap-anydpi-v26` 的 `ObsoleteSdkInt`） |
| 仪器测试（直接 adb） | `adb shell am instrument -w -r com.memento.app.test/androidx.test.runner.AndroidJUnitRunner` | **OK (6 tests)**（13.794s） |
| 安装 / 启动 | `adb install -r` + `am start -W` | Success；冷启动 1.7s–3.3s（模拟器）；`mCurrentFocus` 为 `com.memento.app/.MainActivity`；crash buffer 为空 |
| 首页 / 占位页截图 | 720×1280 模拟器截图人工核对 | 通过；已更新 `docs/screenshots/phase0-home.png`、`docs/screenshots/phase0-placeholder.png` |
| APK | `app/build/outputs/apk/debug/app-debug.apk` | 12,584,145 bytes；SHA-256 `fa2c2f53eb8121445d8c96c102b90e3861ba0b293e311d2986b06f96567534d9` |
| 权限检查 | `aapt2 dump permissions` | 无 `INTERNET` / `RECORD_AUDIO`；仅 `com.memento.app.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` |

> 本轮命令使用 `--no-daemon`，Gradle 单次构建结束后进程干净退出，避免此前守护进程占用管道导致 shell 等待的问题。

### 10.2 字体验证

`python scripts/build_fonts.py` 输出并验证：

| 文件 | 大小 | 字重 / 轴 | 字符覆盖 |
|---|---|---|---|
| `app/src/main/res/font/instrument_serif_regular.ttf` | 37,584 bytes | Regular（无可变轴） | 设计为仅拉丁品牌词；不用于中文 |
| `app/src/main/res/font/noto_serif_sc_ui_regular.ttf` | 137,576 bytes | wght=400 静态实例 | `strings.xml` + ASCII + 标点全部覆盖（缺失 0） |
| `app/src/main/res/font/noto_serif_sc_ui_medium.ttf` | 137,648 bytes | wght=500 静态实例 | 同上（缺失 0） |
| `app/src/main/res/font/noto_serif_sc_ui_semibold.ttf` | 137,684 bytes | wght=600 静态实例 | 同上（缺失 0） |
| `app/src/main/assets/licenses/NotoSerifSC-OFL.txt` | 4,350 bytes | — | SIL OFL 1.1 原文随 APK 打包 |
| `app/src/main/assets/licenses/InstrumentSerif-OFL.txt` | 4,405 bytes | — | SIL OFL 1.1 原文随 APK 打包 |

- 四个字体文件已确认位于 debug APK 的 `res/font/` 中（压缩后约 19.9 KB + 75.1 KB × 2 + 75.7 KB），两份许可证位于 `assets/licenses/`。
- 字体子集使用当前 UI 字符集（200 字符），由 `scripts/build_fonts.py` 可复现生成；正常构建不依赖网络或 Python 字体工具。
- 截图视觉核对：Instrument Serif `Memento.` 字标正常渲染，Noto Serif SC 主问题 / 日期 / 标题 / 空状态 / 页面标题正常渲染，无豆腐块、无字体回退导致的错位；系统 Sans 副文案、Dock 标签与占位描述正常。

### 10.3 视觉与交互验证

- 首页：字标 + 暖棕句点、衬线日期、柔和圆形搜索按钮、30sp 衬线主问题、14sp 宽字距副文案、140dp 暖棕渐变麦克风按钮（径向柔光 + 呼出细环 + 轻微内高光）、暖白渐变空状态卡片（星芒圆底）、56dp 悬浮胶囊入口；720×1280 下无裁切、无重叠、可读性良好。
- 根据首轮截图人工审查做了间距微调：麦克风光晕舞台 176 → 168dp，顶部 / 底部留白 12 → 8dp，增大主视觉与“最近记录”之间的呼吸空间后重新截图确认。
- 占位页：柔和圆形返回按钮 + 24sp 衬线标题、轨道环 + 暖白圆盘 + 四角星芒 + 22s 环绕圆点、“即将接入”字距标签与说明文案；截图确认通过。
- 动效代码已随构建编译并通过同一组导航仪器测试（首屏入场动画、无限呼出 / 轨道动画存在时测试仍正常收敛，无测试挂起）；按压弹簧与触感为运行时交互，静态截图无法完整呈现，已在模拟器点击导航中验证输入与页面响应无异常。
- 权限与离线行为未改动：无网络权限；本轮未重新执行飞行模式测试（上一轮已通过），后续 Phase 3/6 将做真实断网识别验收。

### 10.4 仍未解决 / 说明

- `connectedDebugAndroidTest` 宿主机 UTP 启动失败仍为已知工具链问题；本轮未重复尝试，直接 adb 仪器测试 6/6 通过。
- 字体子集只覆盖当前 UI 字符；新增中文标题后需运行 `scripts/build_fonts.py` 更新子集（未覆盖字符会回退系统字体）。
- 模拟器仍为 API 36 x86_64、720×1280 轻量配置，未在实体设备与 1080p 高密度屏幕上做动效帧率与字体锐度验证。

## 11. Phase 1 · ASR 模型验证（2026-12-15）

- 完整报告与逐片段转写：[docs/MODEL_REPORT.md](MODEL_REPORT.md)；复现步骤：[phase1/README.md](../phase1/README.md)；结果明细：`phase1/results/`。
- 本阶段未改变正式 App 的 UI、导航或功能代码；新增的 `Phase1TfliteCompatTest` 与 LiteRT 2.1.6 仅存在于 `androidTest`，正式 APK 仍不包含 ASR 运行时或模型。

### 11.1 桌面验证结果

- 环境：Windows 11 / Python 3.12.4 / `ai-edge-litert==2.4.1` / XNNPACK CPU 4 线程；所有数字均为真实模型推理，脚本与音频均随仓库提交（模型按 `phase1/models/README.md` 下载并校验哈希）。
- 真实音频：11 段（5 段 FLEURS 中文、3 段 FLEURS 英文、JFK、CosyVoice、1 段构造中英混合；来源/许可 `phase1/audio/SOURCES.md`）。
- 结果摘要（详细表格见 MODEL_REPORT §5）：

| 模型 | 中文 CER（宏平均 / 语料级） | 英文 WER（宏平均 / 语料级） | 单片段时延 | 分窗流式 RTF（1 s tick） | 本机 RSS 增量 |
|---|---:|---:|---:|---:|---:|
| Whisper-Tiny INT8 | 29.29% / 34.93% | 10.62% / 11.58% | 1.10–5.44 s | 0.927（5 s 窗） | +147.5 MB |
| Whisper-Base INT8 | 31.49% / 29.19% | 6.73% / 7.37% | 2.41–8.92 s | 1.808（5 s 窗） | +235.9 MB |
| **SenseVoice-Small Q8** | **3.13% / 4.31%** | **5.77% / 5.26%** | **0.19–1.21 s** | **0.206（3.7 s 窗）** | **+1,213.9 MB** |
| Whisper-Small DocWolle（4 段 smoke） | 14.29% / 17.39%（两段） | 0% / 5.26%（两段） | 2.45–3.36 s | 未测 | 未测 |

- 中英混合单窗口：Whisper 自动模式出现翻译/幻觉（Base auto 输出 “I hope you can do better than me.”），强制模式只剩一种语言；SenseVoice auto/zh 只转写中文段、en 只转写英文段；所有模型都无法在单个单语窗口内同时转写两种语言。
- 分窗流式：SenseVoice 在顺序混合音频中逐窗自动检测语言可由 zh 切到 en，首个非空窗口级结果约 1.189 s（1.0 s 窗口 + 189 ms 计算，主机）；Whisper-Tiny 1.696 s，Whisper-Base 2.225 s。窗口级 partial 需要 Phase 3 合并/去重，本轮未实现。
- 模型许可证与仅调研候选（Qwen3-ASR-0.6B、Nemotron-3.5-ASR-Streaming-0.6B、TensorFlowASR 等）见 MODEL_REPORT §3、§9；尚未选型确认。

### 11.2 构建、单元测试与 Lint（本阶段最终一次）

命令：`JAVA_HOME=<jdk-21> ./scripts/build.sh --no-daemon --no-watch-fs --console=plain :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug`

- 结果：`BUILD SUCCESSFUL`。
- 单元测试：`MementoDestinationTest` **4/4 通过**。
- Lint：**0 errors, 5 warnings**（新增 1 个 LiteRT 版本提示 `GradleDependency`；原有 3 个 `NewerVersionAvailable`、1 个 `ObsoleteSdkInt`）。LiteRT 固定在 2.1.6 的原因见 MODEL_REPORT §5.5（2.4.x 的 Kotlin 元数据与项目 Kotlin 2.2.21 不兼容）。
- Debug APK：`app/build/outputs/apk/debug/app-debug.apk`，**12,380,846 bytes**，SHA-256 `2fd98356a73d33087cea00f65ea4068345d9e0fb496a015e8bf2677ec0416d8f`。正式 APK 未引入 ASR 运行时或模型。

### 11.3 Android LiteRT 兼容性测试

- 测试类：`com.memento.app.asr.Phase1TfliteCompatTest`；模型/向量通过 `phase1/android/push_vectors.sh` 推送到 `com.memento.app` 外部文件根目录（必须显式 `ANDROID_SERIAL`）。
- AVD：`memento_api36`（Android 16 / API 36 / x86_64 / 720×1280）。LiteRT Android 2.1.6 仅 `androidTestImplementation`。
- 首次运行（2026-12-15，加载压力较低时）：**OK (3 tests)，8.534 s**
  - SenseVoice-Small Q8：`sv_63` 模型加载 4,578.6 ms，推理 564 ms，19 个 token 与桌面 LiteRT Python 2.4.1 完全一致；
  - Whisper-Tiny INT8：加载 302.0 ms，encode 485 ms，贪心 decode 2,374 ms，24 个 token 与桌面完全一致。
- 最终构建复跑：**OK (3 tests)，11.987 s**
  - SenseVoice：加载 6,536.7 ms，推理 812 ms，token 仍一致；
  - Whisper-Tiny：加载 385.9 ms，encode 460 ms，decode 3,034 ms，token 仍一致。
  - 差异来自模拟器/宿主负载波动（两次之间未改动测试逻辑），不作为手机真实性能结论。
- 这些测试验证模型文件、签名、Interpreter 与 token 输出的跨运行时一致性；不包含 Android 侧实时 fbank/LFR/CMVN 实现、真实录音、滑窗合并或性能验收。

### 11.4 未解决问题与测试环境说明

- 集成后的**完整仪器测试套件复跑未能在当前模拟器上完成**：6 个已有导航测试 + 3 个兼容性测试共 9 个，完整运行在第 4 个 `settingsButtonOpensSettingsAndBackReturnsHome` 处停滞；logcat 显示测试进程 `com.memento.app.test` 启动/退出时发生 ANR（`Crashing app skipping ANR ... failed to complete startup`），`ActivityScenario` 的 `EmptyActivity` 出现 `Activity stop timeout`。当时宿主 16 GB 内存仅剩约 333 MB（本 AVD qemu 约 4.5 GB，另有其他大进程）；释放内存并重启 2 GB AVD 后完整导航套件仍在该用例停滞，而单独运行 `homeIsTheStartDestination` 可以通过（约 47.7 s）。**Phase 1 兼容性测试单独运行 3/3 通过**（见上）。本阶段未改动 App 的首页/导航代码，但该复跑结果不能作为“9/9 联跑通过”的证据。
- 这是测试基础设施/模拟器稳定性问题，列为已知未解决项；在进入 Phase 2/3 前建议在更干净的环境重新跑一次导航套件（或为 Phase 1 兼容性测试拆独立 test module/测试 APK，避免测试期大依赖混入同一 APK）。
- 仍未验证：ARM64 真机性能与内存 PSS、SenseVoice 前端在 Android 上的实时实现、完整滑窗合并、复杂真实语码转换、更大规模中文/英文 CER/WER。以上均为 Phase 3/7 的正式验收内容。

## 12. Phase 2 · 音频采集（2026-12-15）

### 12.1 实现范围

- 新增 `com.memento.speech.audio`：16 kHz 单声道 PCM16、20 ms 分块、5 s 环形缓冲、PCM 归一化、RMS/峰值/DBFS 音量、权限检查、状态机（Idle/Recording/Error/Released）、start/stop/release 与异常资源释放。
- 生产入口 `AudioRecorder.android(context)`；`AudioInput` 契约允许 JVM 假输入替换，Android 实现使用真实 `AudioRecord`（MIC）。
- Manifest 新增 `RECORD_AUDIO`；无 `INTERNET`。录音页 UI、运行时权限弹窗与设置引导在 Phase 5 接线；当前首页麦克风仍进入占位页，不启动录音。

### 12.2 执行结果

| 检查 | 命令 / 环境 | 结果 |
|---|---|---|
| JVM 单元测试 | `./scripts/build.sh --no-daemon :app:testDebugUnitTest` | **28/28 通过**：MementoDestinationTest 4、AudioConfigTest 5、AudioRecorderTest 8、PcmAudioTest 6、PcmRingBufferTest 5；跳过/失败 0 |
| 构建 + Lint | `:app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug` | `BUILD SUCCESSFUL`；Lint **0 errors / 5 warnings**（均为既有告警 + LiteRT 版本提示；本阶段无新增错误/警告） |
| Debug APK | `app/build/outputs/apk/debug/app-debug.apk` | 12,406,594 bytes；SHA-256 `fb7d23e0677fed4fcb3b0c28f204a6ff2d6f9da31edc04e9bfb69955afa19882`；无 ASR 运行时/模型 |
| 测试 APK | `app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk` | 28,912,333 bytes（含 Phase 1 LiteRT 与 Phase 2 音频测试） |
| 真实 AudioRecord | AVD `memento_api36`（API 36 x86_64，2 GB，宿主音频开启，`emulator-5556`）；`adb pm grant` 给 `com.memento.app` 与 `com.memento.app.test`；`AudioRecorderAndroidTest` | **OK (1 test)，1.039 s**；真实 `AudioRecord` 采集 **5 个分块 / 1,600 samples**（20 ms/块，16 kHz），快速停止与释放成功 |
| 真实采集信号 | logcat `Phase2AudioCapture` | rmsDb ≈ `-91.28 / -78.38 / -80.35 / -120.0 / -77.54`，maxPeak ≈ `2.44e-4`：模拟器输入近静音（宿主有 Realtek / HECATE 麦克风，但信号极弱） |

单元测试覆盖：PCM16 归一化（含 -32768→-1.0）、RMS/峰值、dBFS 边界、无效窗口；环形缓冲回卷/容量/淘汰/清零/边界；分块序号与 16 kHz 采样率；5 s 默认缓冲；权限拒绝时工厂不被调用且不启动输入；SecurityException 映射为 `PERMISSION_DENIED`；初始化失败映射与释放；读取失败后释放并发布 `Error`；录音中重复 start 返回 `ALREADY_RUNNING`；停止后重新开始创建新 input；重复 release 幂等、释放后 start 返回 `RELEASED`；`recentSamples()` 保留新样本。

### 12.3 未完成 / 风险

- **物理设备麦克风语音内容未验证**：模拟器真实 AudioRecord 链路通过，但采集到的是近静音；尚未在实体手机上验证真实语音、不同麦克风、权限拒绝/永久拒绝、麦克风被占用、音频焦点变化、来电打断与后台/切页面生命周期。这些在 Phase 3/5/6 随录音页与会话状态机实现并验收。
- 运行时权限请求 UI 尚未接入（目前仅 Manifest 与 `AudioPermission.hasPermission` / `AudioRecorder` 权限检查；首页导航保持 Phase 0 行为）。
- 自动化测试套件仍有 Phase 1 已记录的模拟器 `ActivityScenario`/ANR 稳定性问题；本轮真实录音测试单独运行通过，未再把导航、LiteRT 兼容性与音频测试放在同一 runner 联跑。
- 真实采集测试需要显式授权两个包并开启音频；未授权时用例以 `AssumptionViolated` 跳过，因此不是 CI 默认必过项。

### 12.4 结论

Phase 2 的独立 `AudioRecorder` 模块、PCM 处理、分块、缓冲、音量检测、权限与生命周期已实现并通过 28 个 JVM 用例及 Android 模拟器真实 `AudioRecord` 冒烟。按计划，物理设备语音内容、系统打断与权限 UI 验收留到后续阶段；不将模拟器静音采集宣称为完整真机录音验收。

## 13. Phase 3 · 本地 ASR 推理与流式识别（2026-12-16）

### 13.1 实现范围

- 预处理：`speech/preprocessing/KaldiFbank.kt`（纯 Kotlin Kaldi fbank）+ `SenseVoiceFrontend.kt`（LFR(7,6) + CMVN）。
- 解码：`speech/decoder/SenseVoiceDecoder.kt`（tokens 解析、CTC 贪心、特殊 token 过滤、语言标签、60 ms token 时间戳、文本清理）。
- 推理：`speech/inference/TfliteSenseVoiceModelRunner.kt`（LiteRT `Interpreter.runSignature`，`sv_63/125/250/500`）。
- 引擎：`speech/engine/`（`AsrEngine` 接口、`AsrEngineConfig` 3.7 s/1 s/0.7 s、`SenseVoiceTranscriptAssembler`、`SenseVoiceStreamingEngine`）。
- 打包/加载：Gradle `syncAsrAssets` 从 `.tools/models/sensevoice-small/` 生成 `assets/asr/`；`SenseVoiceAndroidRuntime` 将模型复制到内部存储并构造环境；LiteRT 2.1.6 成为正式 `implementation` 依赖（不再是 androidTest-only）。
- 未修改 UI/导航；`AudioRecorder` 尚未与引擎接线。

### 13.2 桌面特征与单元测试

- 夹具由 `phase3/make_fixtures.py` 从真实 `cosyvoice_zh.wav`（55,680 samples）生成：fbank 参考 `[346,80]`（float32，110,720 B）、LFR+CMVN 参考 `[58,560]`（float32，129,920 B），使用 Phase 1 Python 管线与 `kaldi_native_fbank 1.24.0` 实际配置（Kaldi mel 尺度；Slaney 字段在 `is_librosa=false` 时不生效）。
- 对齐结果（JVM 单测，阈值分别 5e-4 / 1e-3）：

| 特征 | 最大绝对误差 | 帧/维度 |
|---|---:|---|
| fbank | **1.94e-4** | 346 × 80 |
| LFR+CMVN | **2.79e-5** | 58 × 560 |

- JVM 单测：**51/51 通过**（跳过/失败 0）。Phase 3 新增 23 个：
  - `KaldiFbankTest` 5：真实语音特征对齐、LFR+CMVN 对齐、0/过短音频、snip_edges 帧数、cmvn.json 解析；
  - `SenseVoiceDecoderTest` 6：CTC 去重/去 blank/特殊 token、时间戳、CJK/英文渲染、prompt-only、无语言标签、非法输入；
  - `SenseVoiceTranscriptAssemblerTest` 6：增长窗口不早提交、滑窗稳定前缀与 partial、final 无新窗口、final 补间隙、空会话与复用、时间 0 token；
  - `SenseVoiceStreamingEngineTest` 6：初始化幂等、未初始化/无会话拒绝、20 ms 分块与 partial/final、两段会话重置、推理失败保留 confirmed 并恢复、`MODEL_UNAVAILABLE`、关闭/释放。
- 合并策略单测明确验证：相邻窗口重叠区域不重复提交；最终文本在样例中为“你好世界hello world”（无重复 token）。

### 13.3 真实模型设备端测试

- 类：`com.memento.speech.engine.SenseVoiceEngineAndroidTest`，`OK (1 test)，11.349 s`（该耗时包含模型从 APK assets 复制到内部存储、Interpreter 加载与两段片段识别；模型复制/加载没有单独计时）。
- 环境：AVD `memento_api36`（Android 16 / API 36 / x86_64，2 GB，4 核）；LiteRT 2.1.6（4 线程）；debug APK 含 `assets/asr/` 模型（298 MB）；测试音频来自 androidTest assets（`phase3/cosyvoice_zh.wav`、`phase3/fleurs_zh_01.wav`），以 20 ms（320 samples）分块驱动引擎。
- 测试使用 `SenseVoiceAndroidRuntime.prepare(context=targetContext, assetContext=targetContext, storageDir=files/asr-test-model)`；生产默认使用 `files/asr`。模型缺失时测试以 `AssumptionViolated` 跳过，不伪造结果。
- 结果（`Phase3Engine` logcat 摘要）：

| 片段 | 最终文本 | 归一化 CER vs Phase 1 | 窗口数 | 音频 | 特征耗时 | 推理耗时 | RTF |
|---|---|---:|---:|---:|---:|---:|---:|
| cosyvoice_zh（3.48 s，session 1） | 希望你以后能够做的比我还好哟。 | **0.0000** | 4 | 3,480 ms | 142 ms | 1,392 ms | 0.4408 |
| fleurs_zh_01（10.38 s，session 2） | 这并不是告别这是一个篇章的结束，也是新篇章的开始。 | **0.0000** | 11 | 10,380 ms | 348 ms | 3,548 ms | 0.3753 |

- 非 final 结果：cosyvoice 125 次非空 partial 更新、未出现 confirmed（短片段在 finish 才提交）；fleurs 470 次非空更新并出现 confirmed（滑窗已开始提交稳定前缀）；测试断言 `sawPartial`、至少 2 次非空非 final 更新、final 无 partial、两段会话结果/统计重置、最终状态 `Released`（测试结束）。
- 文本差异说明：FLEURS zh_01 最终文本与 Phase 1 完整片段输出的标点略有差异（少一个逗号），归一化 CER 仍为 0；这是跨窗合并的已记录局限。
- 测试调试记录：最初尝试将模型复制到测试 APK 自己的 `filesDir` 或 `externalFilesDir` 均失败（该 instrumentation 进程按目标包身份运行，测试包数据目录不存在/路径包名不匹配）；改用目标 app 的 `filesDir` 后通过。

### 13.4 构建、Lint 与 APK（最终一次）

命令：`JAVA_HOME=<jdk-21> ./scripts/build.sh --no-daemon --no-watch-fs --console=plain :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug`

- 结果：`BUILD SUCCESSFUL`；单测 **51/51**。
- Lint：**0 errors / 8 warnings**（7 条“有更新版本”依赖提示：Lifecycle 2.10.0 ×3、LiteRT 2.4.1、Kotlin 2.5.0 ×2、Coroutines 1.11.0；以及既有 `ObsoleteSdkInt`）；本阶段无 lint 错误。
- Debug APK：**298,071,899 bytes**，SHA-256 `b8d5bd76ddf5d78c9b3f06c3da321bbd666671327d6472b6f558fdb8ebc3076b`（含 257,388,128 B 模型资产，未压缩存储于 `assets/asr/`；构建前需 `python phase1/fetch_models.py`）。
- 测试 APK：28,896,955 bytes。

### 13.5 未完成 / 风险

- **`AudioRecorder` → 引擎的实时会话接线与录音页 UI 未完成**（Phase 5/6）：当前以测试 WAV 按 20 ms 分块驱动引擎，尚未验证真实麦克风输入到引擎的实时链路、背压、音频焦点/来电打断、权限拒绝后的 UI 与生命周期；不得将设备端测试称为完整麦克风→文字→保存链路验收。
- ARM64 物理设备上的性能、峰值内存、功耗与长时间会话未测；统计不含模型复制/加载、含 20 ms 分块循环与 UI 的完整端到端 RTF 未测；无 VAD，静音也推理；会话音频按 64 KB/s 保存在内存。
- SenseVoice 上游 FunASR MODEL_LICENSE 仍需发布前复核。
- 完整仪器套件（导航 + Phase 1/2/3 测试）的导航用例仍有模拟器 `ActivityScenario`/ANR 稳定性问题；本阶段真实模型引擎测试单独运行通过，未进行联合大联跑。

## 14. Phase 4 · 数据库与便签系统（2026-12-17）

### 14.1 实现范围

- Room 2.7.2 + KSP 2.2.21-2.0.5；`AppDatabase`（`memento.db`，v1，schema 导出 `app/schemas/com.memento.data.database.AppDatabase/1.json`）。
- `NoteEntity`（id/title/content/audioPath/createdAt/updatedAt/duration/language，索引 createdAt/updatedAt）；`NoteDao`（insert/update/delete/get/observe 全部、最近 limit、标题+正文搜索）。
- `NoteRepositoryImpl`、`NoteMappers`、`AppDataContainer`；`Note` 领域模型、`NoteRepository` 契约。
- `NoteAutoSaver`（同会话同一 note id、空白进度不落库/不覆盖、失败可重试、finish 必落一条、startNewSession）、`EditNoteUseCase`、`DeleteNoteUseCase`、`SearchNotesUseCase`、`ObserveRecentNotesUseCase`、`ObserveHistoryUseCase`、`NoteTitleGenerator`。
- 未接 UI/ViewModel；周期保存调度、编辑防抖与页面展示属 Phase 5/6。

### 14.2 JVM 单元测试

`./scripts/build.sh --no-daemon --no-watch-fs :app:testDebugUnitTest` → **82/82 通过**（跳过/失败/错误 0）。

Phase 4 新增 31 个：

| 测试类 | 用例数 | 覆盖 |
|---|---:|---|
| `NoteTitleGeneratorTest` | 5 | 首句（中/英/换行）、空白与默认标题、尾标点清理、空内容、24 code point 截断（含 emoji 代理对） |
| `NoteAutoSaverTest` | 8 | 进度/结束同一行、空白进度不创建/不覆盖、空白结束保留草稿、空会话默认便签、新会话新 id、insert 失败重试、update 失败重试、标题覆盖/语言/audioPath、保留已有 audioPath |
| `EditNoteUseCaseTest` | 4 | 编辑重生成标题、保留 createdAt/audioPath/duration/language、显式标题与空白标题、不存在/数据库失败 |
| `NoteUseCasesTest` | 5 | 最近记录 limit/排序、非正 limit 拒绝、删除成功/不存在/失败、observeNote 缺失为 null |
| `ObserveHistoryUseCaseTest` | 6 | 今天/昨天/更早、空分组省略、空输入、Flow 映射与组内倒序、相同时间 id 倒序、UTC/本地时区边界 |
| `SearchNotesUseCaseTest` | 3 | 标题/正文匹配、ASCII 大小写不敏感、query trim、空查询顺序、`%`/`_` 字面匹配 |

### 14.3 Android 真实 Room/SQLite 测试

- 类：`com.memento.data.NoteDatabaseAndroidTest`；环境：AVD `memento_api36`（Android 16 / API 36 / x86_64）；`am instrument ... -e class com.memento.data.NoteDatabaseAndroidTest`。
- 结果：**OK (9 tests)，0.903 s**。使用 `Room.inMemoryDatabaseBuilder`（除持久化用例使用真实文件数据库）与 `NoteRepositoryImpl`，所有断言读取真实写入的数据。

| 用例 | 验证内容 |
|---|---|
| `crud_roundTripsAllFieldsThroughRealDatabase` | 自增 id、全部字段（含 audioPath/language）写入与读取、observeNote、update（存在/不存在）、delete（存在/不存在） |
| `observeNotes_orderingRecentAndFlowReactivity` | createdAt 倒序全部记录、updatedAt 倒序 recent+limit、Room Flow 在真实插入后重新发射 |
| `search_matchesTitleAndContent_isCaseInsensitiveAndLiteral` | 标题/正文搜索、API/meeting 大小写、`%`/`_` 字面匹配、不存在的词、空白查询全部按 updatedAt 倒序 |
| `updateExistingNote_changesContentAndUpdatedAtButKeepsCreatedAt` | 编辑后标题/正文/updatedAt 变化、createdAt 保留、行数不增加 |
| `autoSaver_writesSameRowAndFinalizesDurationInRealDatabase` | 进度两次与最终结果只一行；最终 title/content/duration 与 createdAt/updatedAt 正确；开始新会话产生新 id/新行 |
| `historyUseCase_groupsRealRowsByCreationDate` | 使用真实行与固定 Asia/Shanghai Clock 验证今天/昨天/更早三组 |
| `deleteNote_removesOwnedAudioFileButNotOutsideFiles` | 删除笔记后受管目录内音频文件被删、目录外文件保留 |
| `concurrentInserts_allPersistWithUniqueIds` | 24 个协程并发 insert，id 唯一且全部持久化 |
| `notes_surviveClosingAndReopeningTheFileDatabase` | 关闭→重开→读取→编辑→再关闭→再重开，原始数据与编辑结果仍在；测试后删除测试数据库 |

- 说明：Room 测试文件数据库名带随机后缀并在 finally 中 `deleteDatabase`；不污染用户数据。测试 APK 只有 1.5 MB（Phase 3 起 LiteRT 已是 app 实现依赖，测试 APK 不再重复打包 native 库），但 debug app APK 含 257 MB 模型，约 298 MB。
- 运行注意：曾出现 `ClassNotFoundException: com.memento.data.database.AppDatabase`，原因是只重新构建了 test APK、设备仍装着旧的 app APK；重建/安装 `:app:assembleDebug` 后所有 9 个用例通过。

### 14.4 构建、Lint 与 APK（最终一次）

命令：`JAVA_HOME=<jdk-21> ./scripts/build.sh --no-daemon --no-watch-fs --console=plain :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug`

- 结果：`BUILD SUCCESSFUL`；JVM **82/82**。
- Lint：**0 errors / 8 warnings**（7 条依赖可更新提示：Lifecycle 2.10.0 ×3、LiteRT 2.4.1、Kotlin 2.5.0 ×2、Coroutines 1.11.0；既有 `ObsoleteSdkInt`）。Room/KSP 未引入 lint 错误；本阶段无新增错误。
- Debug APK：**298,034,212 bytes**，SHA-256 `cff56f577452945a798f6c159a437709b082612da7218207f53c89afab48749f`（含模型资产 257,388,128 B；模型不入库）。
- 测试 APK：**1,503,785 bytes**。
- Room schema：`app/schemas/com.memento.data.database.AppDatabase/1.json`（v1，`notes` 表 + 两个索引）。

### 14.5 未完成 / 风险

- 未实现任何 UI/ViewModel 接线：周期调用 `NoteAutoSaver.saveProgress` 的调度、编辑器防抖调用 `EditNoteUseCase`、首页最近记录/历史/搜索/详情/删除确认/设置删除全部数据仍属 Phase 5/6；数据库模块当前只由测试调用。
- 数据库 v1 尚无迁移路径/迁移测试；后续 schema 变更必须提供显式 Migration 并用 Room migration 测试验证（未启用破坏性重建）。
- 搜索为字面子串（`instr(lower(...))`），没有 FTS、中文分词或匹配高亮索引；英文大小写只保证 ASCII；历史分组只按 createdAt 的本地日期。
- 可选原始音频保存未启用，audioPath 清理逻辑仅用测试文件验证；未对真实录音文件做删除链路验收。
- 完整仪器套件（导航 + 音频 + 引擎 + Room）未联合重跑；既有导航 `ActivityScenario`/ANR 模拟器稳定性问题仍存，Room 测试单独运行通过。

## 15. Phase 5 · 完整 UI 与 ViewModel 接线（2026-12-17）

### 15.1 实现范围

- 录音页/`RecordingViewModel`：权限理由 → 系统授权 → 本地引擎初始化；真实 `AudioRecord`（`onChunk` 回调 → 无界队列 → 顺序 SenseVoice）；confirmed/partial、真实 RMS 音量条、计时；1.5 s 周期自动保存；结束/返回排空并保存；模型/权限/处理/保存错误与重试保存。
- 首页最近记录（Room Flow 横向卡片）、详情/编辑（450 ms 防抖、离开 flush、复制、删除确认）、历史（今天/昨天/更早）、实时搜索（120 ms 防抖、高亮、清除）、设置（语言持久化、删除全部便签、模型/版本/隐私）。
- `MementoApp` 创建 `AppDataContainer`，`MementoNavHost` 创建各 ViewModel；`MementoPrimaryButton`、`MementoTopBar`、`NoteCard`、`EmptyState`、`Formatters`；新增 3 个线性图标；占位页与占位字符串移除。

### 15.2 JVM 单元测试

`./scripts/build.sh --no-daemon --no-watch-fs --console=plain :app:testDebugUnitTest` → **86/86 通过**（skipped/failures/errors 均为 0）。

Phase 5 新增 4 个：
- `AudioRecorderTest.onChunkCallback_receivesEveryChunkEvenWithoutFlowCollector`：不订阅 SharedFlow 时回调仍收到全部块（0,1,2）且环形缓冲保留数据。
- `NoteTitleGeneratorTest.punctuationOnlyContent_usesDefaultTitle`：纯标点回退“语音便签”。
- `DeleteAllNotesUseCaseTest`（2）：删除全部并返回数量；repository 失败返回 failure。

### 15.3 Android 仪器测试（AVD `memento_api36`，Android 16 / API 36 / x86_64）

最终 Debug APK（含模型）与测试 APK 均重新构建、安装后运行：

| 测试类 | 结果 | 覆盖 |
|---|---|---|
| `NoteDatabaseAndroidTest` | **OK (9 tests)，1.238 s** | 真实 Room CRUD/Flow/搜索/自动保存/历史/受管音频/并发/文件库重开持久化（同 Phase 4） |
| `MementoUiFlowTest` | **OK (3 tests)，20.930 s** | （1）用生产 `AppDatabase` 写入今天/昨天/更早的真实行 → 首页最近卡片 → 历史分组/行 → 返回 → 搜索 “api” → 结果 → 详情标题/正文断言；（2）进入详情修改标题/正文 → 返回 flush → 首页出现新标题 → 重开详情验证 → 删除确认 → 返回首页空状态且 DB 0 行；（3）设置语言选择 zh → SharedPreferences 持久化 → 删除全部便签确认 → DB 0 行 → 返回首页空状态 |
| `MementoNavigationTest` | **OK (6 tests)，22.787 s** | 首页、Mic→Recording、Search、History、Settings、顺序访问四个真实页面并返回 Home；期望真实页面顶栏标题；运行前撤销 RECORD_AUDIO |
| `AudioRecorderAndroidTest` | 既往通过（Phase 2） | 真实音频采集冒烟 |
| `SenseVoiceEngineAndroidTest` | 既往通过（Phase 3） | 两段真实中文 CER 0% |

说明：
- `MementoUiFlowTest` 用 `createEmptyComposeRule` + `ActivityScenario.launch(MainActivity)`；`@Before` 清空目标 App 的 `memento.db` 与设置，然后用生产 `AppDatabase`/`NoteRepositoryImpl` 插入种子；测试中真实点击/输入 Compose；编辑后点击返回必须先 flush 保存，下一个页面才看到新标题；删除/删除全部后分别用独立 Room 连接验证 `count()==0`。
- 导航测试/UI flow 在同一模拟器上顺序运行通过；运行导航前撤销 `RECORD_AUDIO`（权限已授予时 Recording 页面会自动开始模型初始化，模拟器冷启动可能改变时序）。
- 已知模拟器问题：SystemUI 偶发 ANR 弹窗、冷启动 splash 慢；此前导航组合测试的 ActivityScenario/ANR 问题仍在记录中；不阻塞本阶段分别运行的三个测试类。
- UI flow 首次运行 1 个失败：`editAutoSavesAndDeleteRemovesTheNote` 在删除成功后由 Room 事务线程调用 `onBack()` → `IllegalStateException: Method setCurrentState must be called on the main thread`；在 `NoteDetailScreen` 的返回/删除协程中用 `withContext(Dispatchers.Main.immediate)` 修正后通过（见 DEVELOPMENT_LOG Phase 5）。

### 15.4 手动真实录音与崩溃草稿验证

环境：同一 AVD（无窗口、无宿主音频输入，`-no-audio`；系统显示时间 2026-12-17）。
1. 清空 App 数据后授予 `RECORD_AUDIO`，进入 Recording：屏幕显示“正在准备离线识别…”（模型从 APK assets 复制到 `files/asr` 并初始化）；随后进入“正在聆听”，计时与真实 RMS 波形刷新。
2. 录音约 29.66 s 时通过 `run-as com.memento.app sqlite3 databases/memento.db` 查询：`notes` 已有 **1 行**（周期自动保存的草稿），表明 1.5 s 周期保存真实工作；不需要停止录音。
3. 在录音仍进行时执行 `am force-stop com.memento.app` 并重新启动：首页“最近记录”显示该草稿（标题/正文为真实模型在近静音下的输出“被”）；证实草稿不因进程被杀而丢失。
4. 另一次真实录音结束（点击停止）：应用进入“便签详情”，标题/正文/录音时长已保存，返回首页可见最近记录。
5. 截图复核（720×1280，360×640dp）：首页、录音权限页、录音中、搜索、设置、详情无布局溢出；设置模型状态/运行时已改为标题下方显示长值。
- 限制：模拟器没有真实语音输入，识别内容为近静音下的真实模型输出，无法替代真实中文语句的端到端质量验收（Phase 6 需在带语音输入的设备/宿主上验收）。

### 15.5 最终构建、Lint 与 APK

命令：`JAVA_HOME=<jdk-21> ./scripts/build.sh --no-daemon --no-watch-fs --console=plain :app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug`

- 结果：`BUILD SUCCESSFUL`；JVM **86/86**；Lint **0 errors / 8 warnings**（7 条依赖可更新提示：Lifecycle 2.10.0 ×3、LiteRT 2.4.1、Kotlin 2.5.0 ×2、Coroutines 1.11.0；既有 `ObsoleteSdkInt`）。
- Debug APK：**298,568,269 bytes**（含模型资产 257,388,128 B；模型不入库），SHA-256 `68aa1e929b2c17b2f1e929b36683f9db46d8f1c263beb884d33ffa3130fce6c8`。
- 测试 APK：**1,527,544 bytes**。
- Phase 5 清理：移除 11 条未使用字符串、`PlaceholderScreen`、`PLACEHOLDER_TITLE`；`UseKtx`、`LocalContextGetResourceValueCall`、`ModifierParameter` 已修复；字体子集重建为 348 字符（三档约 191KB）。

### 15.6 未完成 / 风险

- 原始音频保存（可选）仍未启用；`audioPath` 的物理删除仅由测试文件验证。
- 物理 ARM64 性能/内存/长时录音、真实麦克风内容、来电/音频焦点切换、极端字号/旋转适配待 Phase 6/7。
- SenseVoice 上游许可证（FunASR MODEL_LICENSE）仍需发布前复核。
- 周期自动保存产生未完成草稿：强杀后草稿保留（设计目标），用户需自行编辑/删除；空白 confirmed 不建草稿。
- 完整联合仪器套件（导航+音频+引擎+Room）尚未一次运行；各类分别运行通过。
- 模拟器无音频输入时真实模型输出“被/。”等单字/标点，不能作为识别质量验收；Phase 6 需要带真实语音输入的端到端验证。

## 16. Phase 6 · 模块集成与离线端到端验证（2026-12-17）

### 16.1 变更范围

- `RecordingViewModel` 新增 `engineFactory`/`recorderFactory` 可注入接缝（生产默认不变）；观察 `AudioRecorder` 与引擎错误，自动收尾并保存已确认文字；无确认文字的中断显示 Error 且不创建空便签。
- 新增真实管线测试 `RecordingPipelineAndroidTest`（7）与真实录音 UI 测试 `MementoRecordingUiAndroidTest`（1）；新增测试资产 FLEURS `fleurs_en_01.wav`。
- 无新增 JVM 用例；JVM 仍为 86/86。

### 16.2 真实链路集成测试（AVD `memento_api36`，Android 16/API 36/x86_64）

`RecordingPipelineAndroidTest` 使用真实 SenseVoice 引擎、生产 `RecordingViewModel`/`AudioRecorder`/`NoteAutoSaver`/Room/Flow，唯一测试替身是 `AudioInput` 的 WAV 回放适配器。最终一次在飞行模式下运行：

| 用例 | 结果 / 指标 |
|---|---|
| `recordedChineseClip_runsThroughViewModelEngineAutoSaveAndRoomFlows` | 通过；CosyVoice 中文 CER **0.0**；3480ms；1 条便签；Home/History/Search 均可查到 |
| `recordedEnglishClip_runsThroughProductionPipeline` | 通过；FLEURS `fleurs_en_01` WER **5.26%**；10560ms |
| `audioReadFailure_recoversConfirmedTextIntoNoteInsteadOfLosingIt` | 通过；夹具在结尾返回 -1，自动保存中文结果（CER 0.0） |
| `engineFailure_midSession_finalizesConfirmedTextAndDoesNotLoseIt` | 通过；插入的失败引擎返回已确认文字后报告错误，自动 `finishSession` 并保存“已确认的恢复文字” |
| `modelUnavailable_isReportedWithoutCreatingANote` | 通过；Error/ModelUnavailable，0 条便签，未创建录音器 |
| `realAudioRecord_productionRecorderPathRecordsAndSavesNote` | 通过；真实 AudioRecord 3 秒近静音输入保存 1 条便签（3008ms，真实模型输出“。”） |
| `appDoesNotRequestInternetPermission_offlineByConstruction` | 通过；manifest 无 `INTERNET`，有 `RECORD_AUDIO` |

- `RecordingPipelineAndroidTest`：**OK (7 tests)，19.762 s**（飞行模式）。
- `MementoRecordingUiAndroidTest`：**OK (1 test)，9.83 s**（飞行模式）；真实 `MainActivity`→麦克风→自动授权→RecordingScreen（真实 AudioRecord/引擎/ViewModel）→聆听≥2s→停止→NoteDetail。
- 飞行模式开关：开始测试前 `cmd connectivity airplane-mode enable`，`settings get global airplane_mode_on` = `1`；测试后 `disable`，= `0`。

### 16.3 最终回归

| 测试 | 结果 |
|---|---|
| JVM 单元测试 | **86/86** |
| `NoteDatabaseAndroidTest` | **9/9，0.387 s** |
| `MementoNavigationTest` | **6/6，14.379 s**（测试前撤销 RECORD_AUDIO） |
| `MementoUiFlowTest` | **3/3，13.545 s** |
| `RecordingPipelineAndroidTest` | **7/7，19.762 s**（离线） |
| `MementoRecordingUiAndroidTest` | **1/1，9.83 s**（离线） |

### 16.4 构建 / Lint / APK（Phase 6 最终）

- `:app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug` → `BUILD SUCCESSFUL`。
- Lint：**0 errors / 8 warnings**（仍为 7 条依赖可更新提示 + 既有 `ObsoleteSdkInt`）。
- Debug APK：**298,646,669 bytes**（含 257,388,128 B 模型），SHA-256 `4d691506249f6719662c02caabc1317bc6baceea95a701338fcdbb53838c0e3f`。
- 测试 APK：**1,918,361 bytes**（含 FLEURS 英文测试 WAV）。

### 16.5 问题与修正

- `testContext.applicationContext` 为 null → 共享偏好改用 `targetContext`（NPE 消失）。
- 成功停止前少读最后 20ms 块（时长 3460ms vs 3480ms）→ 等待夹具完整时长后停止；中文管线条目时长与 CER 均通过。
- JUnit 测试方法末尾 `Log.i` 使返回类型推断为 Int → 显式 `: Unit`。
- 测试缺少 `AudioRecorder.android` 扩展 import → 补充后真实 AudioRecord 用例通过。
- 进入 Recording 前 AudioRecord 快速失败的竞态 → 进入 Recording 后重查 `AudioRecorder.state` 并收尾；引擎失败在 `acceptAudio` 后自动请求停止。

### 16.6 未完成 / 风险

- 当前模拟器没有宿主音频输入：真实 AudioRecord 用例只能验证采集/保存/UI 链路，不能验证真实语音识别内容；内容质量由真实 WAV 夹具（中文 1 段、英文 1 段）经真实模型验证。
- 物理 ARM64 设备的真实麦克风中文/英文/中英混合演示、长时间（≥5 分钟）录音、CPU/内存/耗电、耳麦/蓝牙/来电/音频焦点尚未验收；这些属于 Phase 7。
- 仅中英文各一段，不是大规模准确率结论；Phase 7 按计划固定 30 中文/20 英文/20 混合/10 语速/10 噪声集评测。
- 原始音频保存、SenseVoice 上游许可证复核、完整仪器套件单次联跑仍未完成；Phase 6 各类分别运行通过。

## 17. Phase 7 · 性能优化、精度/长会话测试与 Release 1.0.0（2026-12-17）

### 17.1 本阶段改动

- `SenseVoiceStreamingEngine` 音频缓冲压缩：按绝对采样位置维护窗口并在滑窗后丢弃旧音频，保持时间戳/最终窗口；`retainedAudioSamples` 诊断属性。
- Release 构建：`versionName=1.0.0`、`versionCode=2`；`isMinifyEnabled=true`、`isShrinkResources=true`；Retain Room 生成数据库（`com.memento.data.database.**`）与 LiteRT（`com.google.ai.edge.litert.**`）；当前使用 debug keystore 签名（本地验收用）。模型资产在 APK 中 stored。
- 新增 `PerformanceLongSessionAndroidTest`、`Phase7AccuracyAndroidTest`、`app/src/androidTest/assets/phase7/`（Phase 1 全部真实录音与 manifest）。
- 无新增 JVM 用例；JVM 仍 86/86。既有引擎/解码/预处理单测 23 项在缓冲修改后通过。

### 17.2 精度评测（真实 Android 引擎，`Phase7AccuracyAndroidTest`）

环境：AVD `memento_api36`（Android 16/API 36/x86_64），真实 bundled SenseVoice 模型，生产流式引擎默认配置（3.7s 窗/1s 步进/0.7s guard，auto，withitn）。原始语料为 Phase 1 的真实录音；语速/噪声为对其中 5 段真实录音的确定性派生。

| 组 | 数量 | 宏平均 |
|---|---:|---|
| 中文基础（5 FLEURS + CosyVoice） | 6 | CER **7.21%** |
| 英文基础（3 FLEURS + JFK） | 4 | WER **5.21%** |
| 中文语速派生（0.85×/1.15×） | 4 | CER **3.57%** |
| 英文语速派生（0.85×/1.15×） | 6 | WER **7.04%** |
| 中文白噪声派生（10dB/5dB） | 4 | CER **8.13%** |
| 英文白噪声派生（10dB/5dB） | 6 | WER **12.72%** |
| 构造中英连续段（中文句+静音+英文句） | 1 | CER 8.25% / WER 13.64% |

基础中文逐片段 CER：fleurs_zh_01 0.00%、fleurs_zh_02 4.76%、fleurs_zh_03 10.81%、fleurs_zh_04 10.84%、fleurs_zh_05 9.68%、cosyvoice 7.14%（“呦”→“哟”）。基础英文逐片段 WER：fleurs_en_01 5.26%、fleurs_en_02 9.52%、fleurs_en_03 6.06%、jfk 0.00%。

关键观察：
- 所有片段首次非空输出位于音频时间 1s；Phase 1 实时模拟首字约 1.19s。**P95 ≤500ms 目标未达成**（非原生流式 + 1s 步进/0.7s guard 的设计权衡；未改变已确认的模型路线）。
- 中文流式结果存在跨窗重复（如“金金属”“才才”“方形式和/方方式”“暗物指质”）；Android 流式 CER 7.21% 高于 Phase 1 桌面全片段 3.13%，主要为窗口边界拼装误差。
- 构造混合段输出为“希望你以后能够做的比我还好哟fellow Americans ...”，两段语言均被部分识别，但英文句首 “And so my” 在中文→英文边界丢失；自然句内语码转换完全没有测试覆盖。
- 本测试集 **不是** 计划建议的固定 30/20/20/10/10 语料；本环境无法获取更多独立录音，语速/噪声为合成派生。不能据此宣称达到大规模质量验收。
- 测试时间：**OK (1 test)，131.502 s**；结果详见 logcat `Phase7Accuracy`。

### 17.3 长会话性能（`PerformanceLongSessionAndroidTest`）

环境：同一 AVD，2GB RAM，x86_64；测试进程/真实模型。重复 CosyVoice 片段 300s 音频，按 20ms 块喂入生产引擎（测试尽快喂入，非实时 wall-clock 录音）。

| 指标 | 结果 |
|---|---|
| 模型准备（缓存命中） | 368 ms |
| 引擎初始化 | 3,816 ms |
| 300s 音频 wall time | 115,645 ms |
| 进程 CPU 时间（会话期间） | 124,475 ms |
| RTF（feature+inference / 音频） | **0.3611** |
| 处理音频 / 窗口 | 300,000 ms / 300 |
| 缓冲保留样本峰值 | **74,880 samples**（上界 窗 59,200 + 步进 16,000 + 20ms 块 320） |
| 初始化后 PSS / 会话后 PSS | 1,350,917 KB / 1,119,673 KB |
| Native（初始化后 / 会话后） | 1,022,906,816 B / 1,022,804,496 B |
| 最终文本长度 | 1,237 个字母数字字符 |
| 引擎关闭 | 190 ms / Released |

- 缓冲压缩按预期工作：5 分钟音频结束后仅保留约 4.7s 音频，而非 4,800,000 samples；Native 内存主要来自模型/推理运行时。
- 测试时间：**OK (1 test)，120.226 s**；结果详见 logcat `Phase7Perf`。

### 17.4 Release 1.0.0 与真实 UI 长录音

- 构建：`:app:assembleRelease` 成功（R8 minify + shrinkResources）。
- 产物：`app/build/outputs/apk/release/app-release.apk`，**285,580,186 bytes**，SHA-256 `a8d1e7f1b32ce1c5efd1dfba1eae6e9787f0225952fd31fa5fd1dc06d070b8e8`；versionCode 2 / versionName 1.0.0；`apksigner` 验证 v2 签名，证书为 Android Debug（本地验收签名，不是生产签名）；`aapt2`/测试确认无 `INTERNET`。
- 手动 Release 烟测（AVD，`memento_api36`，release 非 debuggable）：
  1. 安装并启动 → 首页、已有 Room 便签正常（R8 未破坏 Room/Compose）。
  2. 授予麦克风 → 点击麦克风 → 真实模型初始化并进入“正在聆听” → 14s 后停止 → NoteDetail 显示已自动保存。
  3. 连续真实 UI 录音 **05:24**（324s）→ 停止 → 详情显示“录音 05:24”“已自动保存”，无崩溃/OOM。
- 5:24 录音期间采样：PSS 中途 1,258,590 KB、结束 1,250,960 KB；Native Heap 约 1,001,500 KB；末尾 `dumpsys cpuinfo` 进程 47%（32% user+15% kernel）；电池 100%→100%、25℃（模拟器电池不变，不具代表性）。
- 可测的风险：**PSS 约 1.2–1.35GB**，4GB 及以下设备有 OOM/被系统回收风险；**真实耗电无法在模拟器测量**；模拟器无宿主音频，无法验收真实麦克风内容。

### 17.5 最终回归（引擎缓冲优化后）

| 测试 | 结果 |
|---|---|
| JVM 单元测试 | **86/86** |
| Android Lint | **0 errors / 8 warnings** |
| `NoteDatabaseAndroidTest` | **9/9，0.621 s** |
| `MementoUiFlowTest` | **3/3，15.98 s** |
| `RecordingPipelineAndroidTest`（飞行模式离线） | **7/7，21.479 s** |
| `MementoRecordingUiAndroidTest`（飞行模式离线） | **1/1，11.33 s** |
| `MementoNavigationTest`（撤销 RECORD_AUDIO） | **6/6，16.604 s** |
| `PerformanceLongSessionAndroidTest` | **1/1，120.226 s** |
| `Phase7AccuracyAndroidTest` | **1/1，131.502 s** |

- Debug APK：**298,362,836 bytes**；测试 APK：**5,818,306 bytes**（含 Phase 7 真实录音资产）。
- 运行注意：长会话性能/精度测试耗时约 2 分钟各；测试资产 `phase7/` 仅进入 test APK，不进入 release APK。

### 17.6 最终验收缺口（不可宣称完全通过）

1. **物理 ARM64 真机**：未测试真实设备模型加载、RTF、PSS/内存压力、5 分钟以上真机录音、发热/耗电。
2. **真实麦克风语音**：模拟器无宿主音频；真实中文/英文/中英混合语音的完整 UI 演示尚未验收。现有真实音频夹具验证的是真实引擎与生产代码路径，不等同于真实麦克风演示。
3. **固定语料**：6 中文/4 英文/1 构造混合真实录音 + 10 语速/10 白噪声派生，未达到计划建议的 30/20/20/10/10；没有真实环境噪声与自然中英混说录音。
4. **实时性**：首次输出约 1s，未达 P95 ≤500ms；这是当前方案风险，已记录而非隐藏。
5. **耗电**：模拟器电池读数不变，没有可信的耗电结果。
6. **签名/许可**：release APK 使用 debug key 本地签名，不能作为生产发布包；SenseVoice 上游 FunASR MODEL_LICENSE 仍待发布前法务复核；原始音频保存未启用。
7. 中文流式跨窗重复和构造混合段边界丢词属于当前已确认模型的已知限制；未在 Phase 7 通过更换技术路线规避。

## 18. Phase 8 · 最终验收补测（2026-12-17）

### 18.1 范围

- 扩展真实语料：`phase8/fetch_fleurs_corpus.py` 从 hf-mirror 流式获取 Google FLEURS test split 的 30 段中文 + 20 段英文（2–11s），转为 16 kHz 单声道 PCM16、峰值归一化 0.9；仅进入 test APK。
- `Phase8CorpusAndroidTest`（90 片段，真实 Android 引擎）与 `EngineThreadTuningAndroidTest`（1/2/4 线程诊断）。
- 主机麦克风回采试验（模拟器 `-allow-host-audio`，真实 AudioRecord/引擎/UI 路径）。
- 无生产代码变更；Release 1.0.0 产物未重建。

### 18.2 扩大语料结果（`Phase8CorpusAndroidTest`）

环境：AVD `memento_api36`，Android 16/API 36/x86_64，真实 bundled SenseVoice，生产流式引擎默认配置。测试：**OK (1 test)，263.192 s**；init 1,648ms；init PSS 1,354,440KB。

| 组 | 数量 | 结果 |
|---|---:|---|
| 中文基础（FLEURS 30 段） | 30 | CER **7.60%** |
| 英文基础（FLEURS 20 段） | 20 | WER **11.96%** |
| 中文语速派生（3 源 × 2） | 6 | CER 12.99% |
| 英文语速派生（2 源 × 2） | 4 | WER 8.12% |
| 中文白噪声派生（3 源 × 2） | 6 | CER 10.01% |
| 英文白噪声派生（2 源 × 2） | 4 | WER 18.23% |
| 构造中英连续段（20 对） | 20 | CER 8.25% / WER 14.62% |
| 合计 | **90** | 首次非空输出均 1000ms；平均 RTF 0.247–0.360 |

- 与 Phase 7 的 6 中文/4 英文相比，扩大到 30/20 后中文 CER 7.60%（之前 7.21%）接近，英文 WER 11.96%（之前 5.21%）明显升高；小样本英文偏乐观。
- 20 个 mixed 的构造方式为“整句中文录音 + 0.35s 静音 + 整句英文录音”，参考文本为两者拼接；两段语言都能被部分识别，但**不是自然句内中英混说**，不能用来宣称自然代码切换可用。
- 10 个语速变体为 0.85×/1.15× 线性重采样；10 个噪声变体为 10dB/5dB 高斯白噪声。它们不是独立自然录音，也不是真实环境噪声。
- 断言门槛：中文基础 CER ≤20%、英文基础 WER ≤30%、派生 CER/WER ≤50%；通过。测试资产 `assets/phase8/` 共约 13MB，FLEURS CC-BY-4.0（见 SOURCES.md），仅进入 test APK；测试 APK 最终 **18,640,271 bytes**。

### 18.3 线程探测（`EngineThreadTuningAndroidTest`，诊断）

每次先 `am force-stop`，30s 真实音频；单次测量：

| 线程 | init | PSS 初始化后/会话后 | Native 初始化后 | RTF |
|---:|---:|---:|---:|---:|
| 1 | 1,937 ms | 1,338,900 / 1,348,210 KB | 1,022,989,312 B | 0.2545 |
| 2 | 1,421 ms | 1,315,561 / 1,307,831 KB | 1,022,988,560 B | 0.1885 |
| 4 | 715 ms | 1,348,415 / 1,356,283 KB | 1,022,998,688 B | 0.2469 |

关闭引擎后 PSS 回落到约 191–194MB。结论：减少线程数（1/2/4）对 PSS/Native 没有有意义改善（Native 始终约 1.02GB）；主要内存来自模型/推理运行时。RTF 单次差异受调度波动影响；未依据该探测更改生产默认 4 线程。内存风险仍为约 1.2–1.35GB PSS。

### 18.4 主机麦克风回采试验

- 模拟器：移除 `-no-audio`，加 `-allow-host-audio`；Android 使用真实 AudioRecord（debug 构建）、真实模型、真实 UI 与 automatic save。
- 主机播放真实 WAV（SoundPlayer 默认音量 / ffplay 100）。实测最终转写：
  - 三片段连续（cosyvoice + fleurs_zh_01 + fleurs_en_01，49.68s 录制）→ `我机号合作做的比我还还好哟was a big.`
  - cosyvoice 默认音量（27.34s）→ `我号会落的衣果할요.`
  - cosyvoice ffplay 最大音量（26.23s）→ `我come朋6.`
- 结论：真实 AudioRecord/权限/引擎/自动保存链路确实收到了主机播放的声学音频并输出实时文本（截图 `docs/screenshots/phase8-host-mic-live.png`），但回采音频因声卡/回声/音量/路由不可控而严重失真；**不能作为真实语音质量或最终演示验收依据**。主机默认音频设备未修改；仍需物理 ARM64 真机由真人直接对麦克风说话。
- 关联测试截图保存了一帧真实录音进行中的实时文本；该文本本身不是标准参考，只作为“真实输入链路可达”的证据。

### 18.5 最终状态

- 数量上已完成计划建议的 30 中文 / 20 英文 / 20 混合 / 10 语速 / 10 噪声；但混合为真实句子拼接、噪声为白噪声、语速为合成派生，**自然混说与真实环境噪声仍未验收**。
- 仍未关闭：物理 ARM64 真机、真人直接麦克风演示、真实耗电/发热/耳机/蓝牙/来电/音频焦点、低内存设备 OOM 风险（PSS ~1.2–1.35GB）、首次输出约 1s（未达 P95≤500ms）、中文跨窗重复、SenseVoice 许可证复核、Release APK 为 debug-key 本地签名。
- Release 1.0.0（285,580,186 bytes，SHA-256 `a8d1e7f1…`）未变；JVM 86/86 与 Lint 0 errors / 8 warnings 的前序结果不变；Phase 8 新增的只是测试/资产与文档。

## 19. Phase 9 · 自然中英混说与真实环境噪声评估（2026-12-17）

### 19.1 自然句内中英混说（`Phase9CodeSwitchAndroidTest`）

- 数据：`phase9/fetch_seame.py` 从 `AudioLLMs/seame_dev_man`（SEAME dev，Lyu et al. 2010）的 278MB parquet 中筛选 20 段 2–8s、参考转写同时含中英文的真实自然混说录音；16kHz PCM16、峰值 0.9；仅测试资产 `assets/phase9/`。
- 环境与配置：AVD `memento_api36`（Android 16/API 36/x86_64），真实 SenseVoice，生产流式引擎默认参数（3.7s 窗/1s 步进/0.7s guard，auto）。
- 结果：**OK (1 test)，62.445 s**。
  - 中文部分 CER **41.76%**；英文部分 WER **61.63%**；整体 CER **33.59%**。
  - 17/20 片段同时输出中英文字符；检测语言 zh 15 / en 2 / yue 3；平均 RTF 0.4859。
  - 典型摘录：cs_02 含 apple/iphone 正确但 itouch 变成 “i touchuch”；cs_06 多数英文词保留但“你是”替换句首；cs_08 出现 “projectject”；cs_04 “bak-kut-teh” 被音译成“巴骨得啦”；cs_01/09/10/12/18/19 出现大量英文丢失或替换为汉字/字母 O。逐片段结果见 `.scratch/phase9-codeswitch-per-clip.txt` 与 logcat `Phase9CodeSwitch`。
- 结论：**自然句内中英混说不可用**，与 Phase 1 已识别的“SenseVoice 单窗只选择一种语言/不支持自然语码转换”风险一致。此项为模型能力限制；本阶段未更换路线，也不应由产品声称支持自然中英混说。

### 19.2 真实环境噪声（`Phase9RealNoiseAndroidTest`）

- 噪声：`phase9/fetch_noise.py` 从 `Willy030125/ambient_noise_audio`（card license `cc`）取 6 段 5s 真实 crowd ambient 录音；与 Phase 8 的 10 中文 + 10 英文 FLEURS 按 SNR 混合（10dB、5dB，噪声循环铺满）。
- 结果：**OK (1 test)，95.694 s**；平均 RTF 0.2797。

| 条件 | 片段数 | 结果 |
|---|---:|---:|
| 中文 + 真实 noise 10 dB | 10 | CER **11.45%** |
| 中文 + 真实 noise 5 dB | 10 | CER **13.79%** |
| 英文 + 真实 noise 10 dB | 10 | WER **13.84%** |
| 英文 + 真实 noise 5 dB | 10 | WER **18.61%** |

- 与无噪基础集（zh CER 7.60%、en WER 11.96%）及 Phase 8 白噪声派生对比：真实 crowd noise 下性能下降但仍可用，且不劣于白噪声组（10dB zh 10.01%/en 18.23%）；5dB 进一步下降。
- 逐片段日志保留于 `.scratch/phase9-noise-per-clip.txt`。

### 19.3 资产与构建

- 新增测试资产：`app/src/androidTest/assets/phase9/`（SEAME 20 段 + noise 6 段，约 4.4MB，仅 test APK）。脚本 `phase9/fetch_seame.py`、`phase9/fetch_noise.py`（需要 `.tools/py` 中 pyarrow；已从阿里云镜像安装 pyarrow 26.0.1 至本地工具目录，非生产依赖）。
- 无生产代码改动；Release 1.0.0 未重建（285,580,186 bytes，SHA-256 `a8d1e7f1b32ce1c5efd1dfba1eae6e9787f0225952fd31fa5fd1dc06d070b8e8`）；Debug APK 298,362,836 bytes；test APK **23,246,405 bytes**。
- 最终构建 `:app:assembleDebug :app:assembleDebugAndroidTest :app:testDebugUnitTest :app:lintDebug` 通过；JVM **86/86**，Lint **0 errors / 8 warnings**。

### 19.4 仍未关闭的最终验收项

- 物理 ARM64 真机（真实加载/RTF/PSS/长时录音/发热/真实耗电）未测；真人直接对麦克风的中文/英文演示未完成。
- 真实耗电、蓝牙/有线耳机、来电/音频焦点、低内存设备 OOM 风险（PSS ~1.2–1.35GB）、首次输出约 1s（未达 P95≤500ms）、中文跨窗重复、Release APK debug-key 本地签名、SenseVoice 上游许可证复核仍未关闭。
- 自然句内中英混说已由真实 SEAME 语料确认不可用；最终报告需明确列为模型能力限制，而非测试缺口。

## 20. Phase 10 · 可选原始录音保存（WAV）与验收收尾（2026-12-19）

### 20.1 实现范围

- 设置 → 录音新增「保存原始录音」开关（默认关闭，`memento_settings/save_audio`），点击即时持久化，下一段录音生效。
- `PcmWavWriter`（纯 Kotlin + `java.io`）：向 `filesDir/audio/recording_<ts>.wav` 同步追加 16 kHz mono PCM16 数据，标准 44 字节 RIFF/WAVE 头；每 1.5 s 自动保存 tick 回写头长度，进程被杀后的残留 WAV 仍可播放；写入失败不中断识别，录音页显示「原始录音写入失败」。
- `RecordingViewModel`：周期 `saveProgress` 与最终 `finish` 携带 `audioPath`；保存失败可重试时保留 WAV 与路径，重试成功仍指向同一文件；无确认文字的异常中断不建便签并删除部分 WAV；新录音开始且开关开启时调用 `CleanupOrphanAudioUseCase` 清理未被任何便签引用的孤立 WAV。
- `NoteDetailScreen`：有 `audioPath` 且文件存在时显示「原始录音 · WAV · 16 kHz」卡片和播放/停止按钮，使用系统 `MediaPlayer` 真实播放，播完/出错/离开页面释放；失败 Toast。
- 删除单条便签沿用 `NoteRepositoryImpl` 的受管目录清理；设置页“删除全部便签”逐条删除同样清理 WAV。
- 测试接缝：`RecordingViewModel` 可注入 `audioDirectory`（生产为 `filesDir/audio`）；`MementoUiFlowTest` / `RecordingPipelineAndroidTest` 的偏好改用 `targetContext` 并在 `@After` 重置 `save_audio`。

### 20.2 测试结果（AVD `memento_api36`，Android 16/API 36/x86_64）

| 测试 | 结果 |
|---|---|
| JVM 单元测试（含新增 `PcmWavWriterTest` 3、`CleanupOrphanAudioUseCaseTest` 3） | **92/92 通过** |
| `NoteDatabaseAndroidTest` | **9/9** |
| `MementoUiFlowTest`（含新增开关持久化/详情录音卡片/播放停止/删除清理） | **4/4** |
| `RecordingPipelineAndroidTest`（含新增 5 个音频保存/恢复/重试用例） | **12/12**，77.376 s |
| `MementoNavigationTest` | **6/6** |
| 联合回归 `NoteDatabase + MementoUiFlow + RecordingPipeline + Navigation` | **31/31**，182.902 s |
| `MementoRecordingUiAndroidTest`（真实 AudioRecord + 引擎 + 自动保存） | **1/1**（单独运行 168.909 s 通过；与其它 Compose 测试同进程时曾出现 Compose idling 超时，见 §20.4） |
| `SenseVoiceEngineAndroidTest` | **1/1** |
| `AudioRecorderAndroidTest` | **1/1** |
| Android Lint | **0 errors / 8 warnings**（7 条依赖更新提示 + 既有 `ObsoleteSdkInt`） |

真实设备/模拟器手动验证：
- Debug 包：设置开启 → 真实录音 19.4 s → 详情显示「原始录音」行；点击「播放录音」切换为「停止播放」（logcat 显示 `MediaPlayerService` 创建播放器）；DB `audioPath=/data/user/0/com.memento.app/files/audio/recording_1797666815808.wav`，文件 620,588 bytes；`file` 识别为 `WAV audio, LE, 16-bit, mono, 16000 Hz, PCM`；删除便签后 DB 行与 WAV 均消失。
- Release 包（1.0.0，R8）：安装启动正常；关闭时录音不产生 WAV；开启后真实录音 13 s → 详情显示「原始录音」行并可播放，无崩溃/类缺失。
- 截图：`docs/screenshots/phase10-settings-save-audio.png`、`phase10-note-audio-detail.png`、`phase10-note-audio-playing.png`、`phase10-release-audio-detail.png`、`phase10-release-settings.png`。

### 20.3 产物

| 项 | 值 |
|---|---|
| Release APK（Phase 10 重新构建） | **285,584,338 bytes**；SHA-256 `41af8f5fa888233de3d8694c7d6db2981d0219a741a92b9f62f3363d734adf33`；versionName 1.0.0 / versionCode 2；仍为 debug keystore 本地验收签名 |
| Debug APK | **298,900,765 bytes** |
| 测试 APK | **23,246,405 bytes** |
| 模型 | SenseVoice-Small Q8（257,388,128 bytes）随 Release/Debug 打包；无 INTERNET 权限 |

### 20.4 已知问题与未关闭项

- **Compose idling 超时**：`MementoRecordingUiAndroidTest` 与其它 Compose 测试（`SenseVoiceEngineAndroidTest` / `AudioRecorderAndroidTest`）同进程运行时，在等待录音页语义节点时出现 `ComposeNotIdleException`/`Compose-Espresso link` 超时；该测试单独运行 **1/1 通过**（168.909 s）。这是测试进程资源/空闲判定问题，需在最终验收前进一步隔离或拆分运行。
- **重试保存竞态**：最初 `retrySave()` 在上一 `stopJob` 清理 WAV 前执行，导致重试失败；已改为等待上一 `stopJob` 完成后再保存（`previousStop?.join()`），并将 `Finishing` 状态同步置位；单独与联合测试均通过。
- 仍未关闭的最终验收项（与 Phase 9 相同）：物理 ARM64 真机与真人直接麦克风演示；真实耗电/发热、蓝牙/耳机/来电/音频焦点、低内存设备 OOM 风险；首次输出约 1s（未达 P95≤500ms）；中文跨窗重复；自然句内中英混说已确认不可用（模型限制）；Release debug-key 本地签名；SenseVoice 上游 FunASR MODEL_LICENSE 发布前复核。

## 21. Phase 11 · 首字输出延迟诊断（早期首窗）（2026-12-19）

### 21.1 背景与实现

- 目标 P95 ≤ 500 ms 一直未达成：默认 `stride=1000ms`、`window=3700ms`、`guard=700ms`，首个窗口要到音频 1s 才解码。
- 新增 `AsrEngineConfig.earlyFirstWindowMs: Int = 0`（默认 0 = 不启用）与 `earlyFirstWindowSamples`；`SenseVoiceStreamingEngine` 在启用时先于 `earlyFirstWindowSamples` 解码一次 provisional 首窗，随后回到 `strideSamples` 网格（1s、2s…），后续窗口/提交/最终转写与基线一致。
- 生产 `RecordingViewModel` 未启用该参数，默认行为不变。
- 新增 JVM 测试 2 个（早期首窗只增加一个 provisional tick 且最终转写一致；默认 0/500ms=8000 samples/1000ms 与负数被拒绝）；JVM **94/94**。
- 新增仪器诊断 `Phase11FirstOutputLatencyAndroidTest`（两个方法）。

### 21.2 加速喂入诊断（引擎下限）

`measureEarlyFirstWindowLatencyAndTranscriptStability`：**OK (1 test)，93.639 s**；6 段 FLEURS（3 zh + 3 en）。

| 早期首窗 | 首次非空音频时间 | 首次墙钟（6 段排序） | 最终 zh CER / en WER | RTF |
|---|---:|---|---:|---:|
| 0 ms（默认） | 全部 1000 ms | 301–441 ms | 0.1150 / 0.0937 | 0.3834 |
| 500 ms | 全部 500 ms | 307–409 ms | 0.1150 / 0.0937 | 0.4182 |
| 800 ms | 全部 800 ms | 284–463 ms | 0.1150 / 0.0937 | 0.4254 |
| 900 ms | 全部 900 ms | 329–434 ms | 0.1150 / 0.0937 | 0.4227 |

- 最终文本与基线一致：500/600 ms 的 `STABILITY sameText=true`（12 段对比）；800/900 ms 的最终文本亦逐段一致（6 段）。
- 早期 partial 很短/不稳定（`Okay.`/`Yeah.`/`.`/`The cabbbage.`），只改善“有字出现”的时间，不提升首窗内容质量。

### 21.3 真实实时节奏诊断（按 20 ms 节拍）

`measureRealTimePacedFirstOutputLatency`：**OK (1 test)，110.712 s**。

| 配置 | 首次非空音频时间 | 首次墙钟延迟（6 段排序） |
|---|---:|---|
| 默认 0 ms | 1000 ms | **1269–1427 ms** |
| 早期 500 ms | 500 ms | **814–970 ms** |

- 真实节奏下默认首字实际延迟约 1.27–1.43 s；500 ms 早期首窗可降至约 0.81–0.97 s，**仍未达到 P95 ≤ 500 ms**。
- 早期首窗增加约 1 个窗口推理（RTF 约 0.38→0.42），长会话成本需真机评估。
- 结论：默认保持关闭；是否开启需产品/真机决策；未擅自更换模型或技术路线。

### 21.4 回归与产物

- JVM **94/94**；联合回归（Room + UI flow + Pipeline + Navigation）**31/31**，70.74 s；Lint 0 errors / 8 warnings。
- Debug/Test APK 重新构建；Release 1.0.0 未因默认关闭的配置扩展重建（仍为 Phase 10 的 285,584,338 bytes，SHA-256 `41af8f5fa888233de3d8694c7d6db2981d0219a741a92b9f62f3363d734adf33`）。
- 仍未关闭：物理 ARM64 真机/真人直接麦克风、真实耗电/发热/低内存、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核、`MementoRecordingUiAndroidTest` 同进程 idling 超时（单独通过）。

## 22. Phase 12 · 跨窗重复 token 修复（流式拼装去重）（2026-12-19）

### 22.1 问题定位

`Phase12DuplicateDiagnosticAndroidTest` 在真实 Android 引擎上逐窗口打印 6 段 FLEURS 中文（zh_01…zh_06）的 confirmed/partial：

- 基线：`zh_02` FINAL `…当然也是金金属。`（参考 `…当然也是金属。`）；`zh_05` FINAL `…得到有效利利用时…`（参考 `…得到有效利用时…`）。
- 逐 tick 显示：`zh_02` 第 8 窗提交“金”，final 窗口又提交“金”；`zh_05` 第 6 窗提交“利”，final 窗口再提交“利”。
- 原因：SenseVoice 对重叠音频重新解码，同一 token 在相邻窗口的时间戳漂移；上一窗口已提交的边界 token 在下一窗口落到 commit cutoff 之后，被再次追加。

### 22.2 修复

`SenseVoiceTranscriptAssembler.commitRange` 对候选 token 前缀做边界去重：若候选 `text` 等于已提交最后一个 token 且 `candidate.startSec - lastCommitted.endSec <= 0.2 s`，视为重复重排并丢弃；更远的同文本 token 保留。常量 `BOUNDARY_DUPLICATE_TOLERANCE_SEC = 0.2`。窗口解码/partial/最终窗口逻辑不变。

- 新增 JVM 测试 2 个（`boundaryDuplicateToken_isDroppedWhenNextWindowReemitsIt`、`sameTokenWellPastBoundary_isKept`），JVM **96/96**。
- 新增仪器诊断 `Phase12DuplicateDiagnosticAndroidTest`（逐窗口日志，非精度门禁）。

### 22.3 修复后验证（AVD `memento_api36`，真实模型）

| 测试 | 结果 |
|---|---|
| `Phase12DuplicateDiagnosticAndroidTest` | **OK，25.182 s**；zh_02 `…当然也是金属。`、zh_05 `…得到有效利用时…`，重复消失；zh_01/03/04/06 不变 |
| `Phase8CorpusAndroidTest`（90 片段） | **OK，375.89 s** |
| — zh base（30） | CER **6.41%**（前 7.60%） |
| — en base（20） | WER **10.68%**（前 11.96%） |
| — zh speed（6） | CER **10.10%**（前 12.99%） |
| — en speed（4） | WER **6.34%**（前 8.12%） |
| — zh noise（6） | CER **10.01%**（前 10.01%） |
| — en noise（4） | WER **14.08%**（前 18.23%） |
| — constructed mixed20 | CER **6.67%** / WER **13.31%**（前 8.25% / 14.62%） |
| `Phase9CodeSwitchAndroidTest`（SEAME 20） | **OK，64.016 s**；整体 CER **33.43%**、中文 CER 41.55%、英文 WER 61.63%（前 33.59/41.76/61.63） |
| `Phase9RealNoiseAndroidTest`（40） | **OK，135.302 s**；zh10dB **10.22%**、en10dB **13.19%**、zh5dB **12.77%**、en5dB **18.27%**（前 11.45/13.84/13.79/18.61） |
| 联合回归（Room+UI flow+Pipeline+Navigation） | **31/31**，69.431 s |
| JVM | **96/96** |
| Lint | **0 errors / 8 warnings** |

- 结论：边界去重消除了跨窗重复 token，中文/英文基础集与噪声/语速/构造 mixed 均有改善；自然句内中英混说仍不可用（英文 WER 61.63% 基本不变），模型能力结论未变。

### 22.4 产物

- Release 重新构建（含边界去重）：**285,584,338 bytes**，SHA-256 `2a0c750e11b5418726b9518d9b71ae0f82e872505952a6f567c63d7a936a0f24`（仍 debug key 本地验收签名）。
- Debug APK 298,900,765 bytes；test APK 23,246,405 bytes。

## 23. Phase 13 · UI 视觉重构（「纸上留声」· Refactoring UI 约束）（2026-12-21）

### 23.1 范围与约束

- 参考 `edisonmbli/refactoring-ui-skill`（SKILL.md 与 02/03/04/05/06/08/12/13/14 参考文件）按 Workflow C/D 审计并改写；遵循其"现有设计系统优先"原则，翻译为 Compose token，不引入 Tailwind、不改技术栈、不改任何业务逻辑/导航/权限/测试语义。
- 设计方向：象牙纸 + 暖光 + 确定性纸纹；近黑暖墨正文；铜色只作装饰/主控件；二级页面左对齐编辑式标题 + 短铜线；录音稿与正文使用 29dp 横线纸；首页麦克风印章为唯一强焦点。

### 23.2 主要改动

| Lens | Rule | 改动 |
|---|---|---|
| Color | §5.6 | `SecondaryText` 3.14→5.21:1、`SecondaryTextDeep` 4.92→7.0:1、`AccentDeep` 4.16→5.37:1、`Error` 3.05→4.95:1、`Success` 3.0→4.88:1；`Background #F5F0E6`、`Surface #FFFDF8`、`Beige #EDE4D5`、`PrimaryText #2C2924` |
| Hierarchy | §2.2 §2.8 | 三档字重（400/500/600）、三种文字色；首页唯一主行动为麦克风印章，搜索/历史/设置静默化 |
| Layout | §3.6 §3.2 | 新增 Space2/SmallCorner/RuleWidth/RuleWidthBold/RecentCardWidth/InputHeight/PrimaryButtonHeight/ControlSize 等 token；离散值 2/6/10/18/52/92 归位；卡片内 8/12、卡片间 12、区块间 24/32 |
| Typography | §4.3 §4.5 | 新增 `Index`/`Quote`/`Timer`/`NoteTitle`/`ReadingBody`；`TitleLarge` 22sp；正文 17sp/29sp 且限制在卡片内宽 |
| Depth | §6.1 §6.2.1 | 新增 `MementoElevation` 五档（Flat/Contact/Raised/Floating/Overlay）；按钮/图标/印章/底栏/弹层各归其位；阴影全部向下 |
| Finishing | §8.2 §8.3 §8.4 | `PaperBackground`/`paperSurface()` 纸纹与暖光；`BronzeRule`/`EditorialLabel` 短铜线；空状态改为纸面"印章 + 铜线 + 标题 + 一行说明"；最近便签与列表卡改为索引卡（铜色书签边、发丝线、无阴影） |

- 新增 `core/designsystem/component/Paper.kt`（PaperBackground、paperSurface、BronzeRule、EditorialLabel、ruledPaper、PaperDivider、SealDisc）。
- 修改：Color/Dimens/Type、MementoIconButton、MementoPrimaryButton、HomeScreen、MementoTopBar、NoteCard、EmptyState、RecordingScreen、NoteDetailScreen、SettingsScreen、SearchScreen、HistoryScreen、strings（`home_eyebrow`、`recording_eyebrow`）；字体子集重新生成（charset 357，约 192KB/档）。
- 截图：`docs/screenshots/ui-redesign-{home,history,detail,search,search-empty,settings,recording}.png`。

### 23.3 验证

- JVM **96/96**；Lint **0 errors / 8 warnings**。
- 联合仪器回归（Room + UI flow + Pipeline + Navigation）：**31/31**，64.778 s。
- 其余设备测试（RecordingUi + SenseVoiceEngine + AudioRecorder）：**3/3**，27.253 s。
- 截图走查：Home（空态/有便签）、历史、详情、搜索（空态/结果）、设置、录音页；示例便签为验证时临时写入本地 DB 的演示数据，已在验证后删除。
- Release 重新构建：**285,591,510 bytes**，SHA-256 `f7aa62951332dd24c36734d4a31dfde0ec5d31151874536fa5084abe832b0a46`（仍为 debug key 本地验收签名）。
- Debug APK **298,901,557 bytes**；test APK **23,246,405 bytes**。

## 24. Phase 14 · Looseleaf 手绘纸本 UI（推翻 Phase 13 方案）（2026-12-21）

### 24.1 过程

- 用户对 Phase 13「纸上留声」不满意，指定参考 **Looseleaf**（<https://kevintngo.github.io/looseleaf/>，PickUI 收录）并允许推倒重来。
- 期间先尝试了 PickUI 收录的深色玻璃路线（Glisse/Solid Glass/Fluid/Echo UI 等），做了一版未提交的「Obsidian Glass」；随后用户要求撤销并改选 Looseleaf。玻璃尝试已 `git stash`（`glass-attempt-phase14`），恢复 Phase 13 基线后整体重写为手绘纸本。
- Looseleaf 是 React 组件库（123 个组件，MIT）；Memento 是原生 Compose，因此只取设计系统（纸张 stock、墨线抖动、marker 填充、胶带、旋转、阴影），用 Compose Canvas 实现，不引入 Web 代码、不改技术栈/业务/导航/权限/测试语义。

### 24.2 视觉系统

| 层 | 表达 |
|---|---|
| 桌面 | 鼠尾草绿 `#A8C8BB`→`#93B4A7` + 暗角 + 确定性纸纹（`DeskBackground`/`deskSurface()`） |
| 纸张 | `#F8F5EE` / `#FBF6E9` / `#F8F2DE` / `#DCC8A3` / `#FBF8F1`；`SketchSheet` = 双层柔影 + 纸面渐变 + 左上柔光 + 手绘墨线 |
| 便利贴 | 黄 `#F7E38A` / 绿 `#CFE6A8` / 橙 `#F7C08E` / 蓝 `#BCD8F0` / 粉 `#F6B8B0` + 胶带 + 小角度倾斜（`StickyNote`） |
| 墨 | `#2A2420`（14.1:1）、`#4A423B`（9.0:1）、`#5A554E`（6.8:1） |
| 强调 | 高亮黄 `#F8DC4C`、马克笔橙 `#DF6B3C`、橙褐字 `#A4502A`（5.1:1）、红毡 `#C2412D`、绿毡 `#3B7A4B`、蓝墨 `#2C4F9E` |
| 字 | **LXGW WenKai**（SIL OFL 1.1）Regular/Medium 子集（161,508 / 161,480 B）用于静态界面文案；动态用户内容用系统 Sans |

- 新增 `Sketch.kt`（取代 `Paper.kt`）：`DeskBackground`、`deskSurface`、`SketchSheet`、`sketchSurface`、`sketchCircleSurface`、`TapeStrip`、`StickyNote`、`HighlightedText`、`SketchRule`、`SketchUnderline`、`ruledSheet`、`SketchDivider`、`SketchTag`；抖动由确定性 `Random(seed)` 生成，不闪烁。
- 重写：Color/Dimens/Type/Fonts/Theme、MementoIconButton、MementoPrimaryButton、MementoTopBar、NoteCard、EmptyState、HomeScreen；Recording/NoteDetail/Settings/Search/History 改用桌面背景、手绘纸片与便利贴。
- `scripts/build_fonts.py` 改为构建 LXGW WenKai 子集并复制 OFL 许可证；移除 Noto Serif SC 字体与许可证。
- 截图：`docs/screenshots/ui-sketch-{home,history,detail,settings,search,recording}.png`。

### 24.3 验证

- JVM **96/96**；Lint **0 errors / 8 warnings**。
- 联合仪器回归（Room + UI flow + Pipeline + Navigation）：**31/31**，77.007 s。
- 截图走查：Home（空态/有便签）、历史、详情、设置、搜索、录音页；示例便签为临时写入本地 DB 的演示数据，验证后已删除。
- Release 重新构建：**285,464,161 bytes**，SHA-256 `f947e2a697266b13f7688fffaff8732fe21394d1ac6f41e3e1b817379924ba11`（仍为 debug key 本地验收签名）。
