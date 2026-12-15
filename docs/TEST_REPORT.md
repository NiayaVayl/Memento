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
