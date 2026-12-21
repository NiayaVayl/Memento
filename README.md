# Memento

> **灵感，即刻留存。**

Memento 是一款 Android 原生、离线优先的实时语音便签应用：打开即说，文字逐步出现，结束后自动保存为本地便签。中文普通话优先，兼顾英文。

- **完全离线识别**：SenseVoice-Small（LiteRT）在本机推理，音频与文字都不上传；不申请 `INTERNET`，不调用云端 ASR 或系统语音识别。
- **实时转写**：AudioRecord 16 kHz 单声道 PCM16 → Kaldi fbank/LFR/CMVN → CTC 解码 → 滑窗流式识别，已确认文本逐步显示。
- **自动保存**：说完自动落库（Room/SQLite），可编辑标题和正文、浏览历史、全文搜索、删除便签。
- **可选原始录音**：设置中可开启 WAV 保存，在便签详情里回放。
- **磁带手帐界面**：Looseleaf 启发的本地 Compose 手绘组件（磁带、方格纸、回形针、胶带、荧光笔），字体与图标全部随 APK 打包。

![首页](docs/screenshots/ui-cassette-home.png)

## 功能

| 模块 | 内容 |
|---|---|
| 首页 | 一键录音；最近记录纸张卡片；搜索、历史、设置入口 |
| 录音 | 权限引导、实时文字、计时与真实音量波形、停止与自动保存、失败重试 |
| 便签详情 | 标题/正文编辑与防抖自动保存、复制、删除确认、WAV 回放 |
| 历史 / 搜索 | 今天/昨天/更早分组；标题+正文的本地搜索与高亮 |
| 设置 | 识别语言（自动/中文/英文）、保存原始录音开关、删除全部便签、模型与隐私信息 |

## 技术栈

| 项 | 版本 / 说明 |
|---|---|
| 语言 | Kotlin 2.2.21 |
| UI | Jetpack Compose（BOM 2025.12.01）、Material 3、Navigation Compose 2.9.7 |
| 架构 | 单 Activity · MVVM · Repository · Coroutines / StateFlow |
| 字幕引擎 | SenseVoice-Small Q8（`.tflite`，约 257 MB）· LiteRT 2.1.6 · 纯 Kotlin 特征与解码 |
| 音频 | `AudioRecord`：16 kHz、单声道、PCM16、20 ms 分块 |
| 持久化 | Room 2.7.2 + SQLite（`memento.db` v1）· SharedPreferences（语言/录音开关） |
| 构建 | AGP 8.13.2 · Gradle 8.14.3 · compileSdk/targetSdk 36 · minSdk 26 |
| 字体 | 小赖字体（界面）、悠哉字体 Medium（正文/用户内容）、Kevin Sans、Instrument Serif；OFL/MIT 许可随包 |

## 快速开始

### 环境

- JDK 17–24（命令行验证使用 JDK 21）
- Android SDK：Platform 36、Build-Tools 36.1.0、Platform-Tools（`adb`）
- 可选：Python 3.12（下载模型用）

### 获取模型

模型文件约 375 MB，不提交到 Git，下载到 `.tools/models/`（已忽略）：

```bash
python phase1/fetch_models.py
```

Gradle 任务 `syncAsrAssets` 会把 `.tools/models/sensevoice-small/` 下的模型、`tokens.txt`、`cmvn.json` 打包进 APK。未下载模型时工程仍可构建，但录音页会提示模型不可用（`MODEL_UNAVAILABLE`）。脚本默认走 `hf-mirror.com`，可通过 `HF_ENDPOINT=https://huggingface.co` 切换上游。

### 构建

Windows · Git Bash / MSYS2：

```bash
export JAVA_HOME="D:/path/to/jdk-21"
./scripts/build.sh :app:assembleDebug
./scripts/build.sh :app:assembleRelease   # 本地验收包，使用 debug keystore
```

Windows · CMD / PowerShell：

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-21"
.\gradlew.bat :app:assembleDebug
```

Linux / macOS：`./gradlew :app:assembleDebug`。

产物位于 `app/build/outputs/apk/debug/app-debug.apk` 与 `app/build/outputs/apk/release/app-release.apk`。

> Release 目前使用 Android debug keystore 签名，仅供本地安装验收；正式分发前需替换为私有 release keystore。首次构建需要联网下载依赖，构建完成后核心功能完全离线。

### 安装与运行

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n com.memento.app/.MainActivity
```

首次录音会请求 `RECORD_AUDIO` 权限；拒绝后可从录音页跳转到系统应用设置重新授权。

## 测试

```bash
export JAVA_HOME="D:/path/to/jdk-21"

./scripts/build.sh :app:testDebugUnitTest   # JVM 单元测试
./scripts/build.sh :app:lintDebug           # Android Lint

# 仪器测试（需先安装 debug APK 与 test APK）
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r \
  com.memento.app.test/androidx.test.runner.AndroidJUnitRunner
```

完整测试命令、分组与历史结果见 [docs/TEST_PLAN.md](docs/TEST_PLAN.md) 与 [docs/TEST_REPORT.md](docs/TEST_REPORT.md)。

## 工程结构

```text
Memento/
├── app/
│   └── src/
│       ├── main/java/com/memento/
│       │   ├── app/            # MainActivity、MementoApp、Navigation
│       │   ├── core/           # TestTags；designsystem（theme、Sketch/Stationery/VoiceKey、looseleaf 墨线引擎）
│       │   ├── data/           # Room、Repository、RecognitionPreferences
│       │   ├── domain/         # Note 模型、仓库契约、用例（自动保存/编辑/删除/搜索/历史）
│       │   ├── speech/         # audio · preprocessing · decoder · inference · engine · model
│       │   └── presentation/   # home · recording · note · history · search · settings
│       ├── main/res/           # 字符串、主题、字体、自绘图标
│       ├── test/               # JVM 单元测试
│       └── androidTest/        # Room / UI / 导航 / 录音 / 引擎 / 精度与性能仪器测试
├── docs/                       # 设计、架构、模型、数据库与测试文档
├── phase1/ … phase14/          # 开发过程中的验证脚本与记录（历史存档）
├── scripts/                    # build.sh（Git Bash 构建入口）、build_fonts.py（字体子集化）
├── gradle/                     # Version Catalog 与 Wrapper
├── writing-block.md            # 原始需求与方案
└── README.md
```

## 文档

- [docs/PRD.md](docs/PRD.md)：产品需求、页面与验收标准
- [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)：架构、包结构、导航与技术选型
- [docs/UI_DESIGN.md](docs/UI_DESIGN.md)：磁带手帐视觉规范、字体与组件
- [docs/MODEL_REPORT.md](docs/MODEL_REPORT.md) / [docs/MODEL_INTEGRATION.md](docs/MODEL_INTEGRATION.md)：ASR 模型选型与集成
- [docs/DATABASE_SCHEMA.md](docs/DATABASE_SCHEMA.md)：Room 表结构与持久化
- [docs/TEST_PLAN.md](docs/TEST_PLAN.md) / [docs/TEST_REPORT.md](docs/TEST_REPORT.md)：测试方案、命令与结果
- [docs/CHANGELOG.md](docs/CHANGELOG.md) / [docs/DEVELOPMENT_LOG.md](docs/DEVELOPMENT_LOG.md)：变更与开发记录
- [phase1/README.md](phase1/README.md)：模型获取与验证复现

## 工程约束

- 语音识别必须在设备本地由 LiteRT `Interpreter` 完成；禁止云端 ASR API、禁止系统 `SpeechRecognizer` 冒充、禁止模拟识别结果。
- 音频采集使用 `AudioRecord`；持久化使用 Room + SQLite；不阻塞主线程。
- 除依赖下载与模型获取外，核心流程离线可用；不申请 `INTERNET` 权限；关闭自动备份与设备迁移。

## 已知限制

- 尚未在物理 ARM64 真机上验证真实麦克风语音、长时间录音、功耗与发热。
- 低内存设备存在被系统回收的风险（约 1.2–1.35 GB PSS）；首次非空结果延迟、自然句内中英混说准确率仍未达到目标。
- 自然句内中英混说仍是 SenseVoice-Small 单窗语言的模型限制。
- Release 使用 debug keystore；SenseVoice 上游 FunASR 许可证需在分发前完成复核。
