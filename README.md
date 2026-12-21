# Memento

Android 离线语音便签。点击录音即可实时转写，结束时保存到本机。支持搜索、编辑、复制和可选的 WAV 回放。应用不申请 `INTERNET` 权限。

| 首页 | 短便签 | 本地 AI 标题 |
| --- | --- | --- |
| ![首页](docs/screenshots/ui-cassette-home.png) | ![短便签](docs/screenshots/ui-note-short.png) | ![长便签](docs/screenshots/ui-note-ai-title.png) |

## 快速构建

准备 JDK 21、Android SDK 36、Build Tools 36.1.0 和 Python 3.12。设置 `JAVA_HOME` 和 `ANDROID_HOME`。从项目根目录运行以下命令。

```sh
python scripts/fetch_models.py
python scripts/fetch_title_model.py
./gradlew :app:assembleDebug
```

- Windows PowerShell 使用 `.\gradlew.bat`。Git Bash 可用 `./scripts/build.sh`，它会使用工作区内的 Gradle 与 Android 缓存。
- 两个脚本会校验 SenseVoice-Small Q8（约 257 MB）、[Silero VAD](https://github.com/snakers4/silero-vad/tree/v6.2)（约 1.29 MB）和 [BGE-small-zh-v1.5](https://huggingface.co/Xenova/bge-small-zh-v1.5)（约 24 MB，另含 ONNX Runtime Android）。下载结果位于 `.tools/`，不加入 Git。Silero 从 GitHub 下载，其他模型可通过 `HF_ENDPOINT` 指定仓库。
- 首次准备依赖需要联网。缺少 SenseVoice 时无法转写，缺少 BGE 时使用规则标题。超过 32 个非空白字符的便签会在后台提炼标题，手动标题优先。
- 调试包位于 `app/build/outputs/apk/debug/app-debug.apk`。运行 `:app:assembleRelease` 生成 `app/build/outputs/apk/release/app-release.apk`。当前发布构建使用调试签名，仅供本地验收。

## 目录与文档

| 位置 | 内容 |
| --- | --- |
| [app](app/) | Kotlin 与 Compose 应用、Room 迁移、单元和仪器测试 |
| [scripts](scripts/) | 构建、模型下载、字体裁剪及隔离测试配置 |
| [benchmarks](benchmarks/README.md) | 语音模型对照评测、语料来源、样本生成和原始结果 |
| [gradle](gradle/) | 版本目录及 Gradle Wrapper |
| [原始方案](writing-block.md) · [当前需求](docs/PRD.md) · [界面](docs/UI_DESIGN.md) | 项目背景、交互约定和模拟器截图 |
| [架构](docs/ARCHITECTURE.md) · [数据库](docs/DATABASE_SCHEMA.md) | 导航、数据流、存储及升级 |
| [模型集成](docs/MODEL_INTEGRATION.md) · [评测报告](docs/MODEL_REPORT.md) | 本地推理、准确率和性能限制 |
| [测试指南](docs/TEST_REPORT.md) · [变更摘要](docs/CHANGELOG.md) | 验证命令、结果与发布前事项 |

## 验证

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug
```

部分界面测试会清空目标应用的数据。运行前请按[测试指南](docs/TEST_REPORT.md)构建独立测试包。

物理 ARM64 设备的麦克风、内存、功耗和发热仍需验证。自然句内中英混说的准确率有限，首次输出延迟尚未达到目标。正式分发前请更换签名并复核 SenseVoice 模型许可。
