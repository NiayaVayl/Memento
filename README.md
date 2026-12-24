# Memento

Android 离线语音便签。点击录音即可实时转写，结束时保存到本机。支持搜索、编辑、复制和可选的 WAV 回放。应用不申请 `INTERNET` 权限。

| Fairy · 白昼 | Jinni · 夜晚 | 实时录音 |
| --- | --- | --- |
| ![白昼](docs/screenshots/fairy.png) | ![夜晚](docs/screenshots/jinni.png) | ![录音](docs/screenshots/listening.png) |

## 日夜切换

点首页右上方的日月图标切换角色和场景。默认跟随系统，手动切换后记住选择。到「设置 → 外观 → 跟随系统」可恢复自动切换。关闭系统动画时，主题直接切换。

点人物可以换一句预设问候。进入录音时，人物留在原位，转写面板从下方展开。只有点击「开始录音」并授权后才采集声音。人物不会生成聊天回复。录音时，光环和波形会随音量变化。

Fairy–Jinni 是正式界面，使用项目提供的两张角色二创插画和生成的天台背景。公开发布前请确认插画的使用与分发授权。

## 录音与恢复

- 点「暂停」会释放麦克风，完成当前段的转写并立即尝试保存草稿。点「继续」从新段开始，合并到原便签。计时和可选的 WAV 只包含实际采集的部分。
- 录音开头检测到人声后，可能先显示一小段临时文字。连续说话时，预览会核对相邻片段，减少短暂重字和数字、缩写中多出的空格。临时文字可能随识别结果变化，只有已确认的文字会写入草稿。
- 最终保存失败时，可以重试或先复制转写文字。返回前会提示未保存内容可能丢失。
- 向上翻看时暂停自动跟随，点「回到最新」可继续跟随。录音中点返回保存后回首页，点「结束并保存」打开详情。

麦克风开始采集后，识别模型可以继续加载。此时点击停止，会先转写已缓存的声音，再保存便签。若转写积压达到约 30 秒，应用会主动结束采集并处理队列，避免内存持续增长。正常录音时长不受这一阈值限制。

- 默认仅保存文字。意外退出后，可找回已自动保存的文字，尚未确认的内容可能丢失。
- 开启「保存原始录音」后，WAV 写入应用私有目录。进程中断后，下次进入首页会检查未完成的录音、修复文件头，并提供查看入口。已有草稿沿用原便签，尚无文字时保留一条可回放的「中断的录音」。
- 恢复只处理本版本标记的未完成录音。修复或写入失败时保留文件，后续进入首页会重试。恢复过程不会自动重新转写。

## 快速构建

准备 JDK 21、Android SDK 36、Build Tools 36.1.0 和 Python 3.12。设置 `JAVA_HOME` 和 `ANDROID_HOME`。从项目根目录运行以下命令。

```sh
python scripts/fetch_models.py
python scripts/fetch_title_model.py
./gradlew :app:assembleDebug
```

- Windows PowerShell 使用 `.\gradlew.bat`。Git Bash 可用 `./scripts/build.sh`，它会使用工作区内的 Gradle 与 Android 缓存。
- 两个脚本会校验 SenseVoice-Small Q8（约 257 MB）、[Silero VAD](https://github.com/snakers4/silero-vad/tree/v6.2)（约 1.29 MB）和 [BGE-small-zh-v1.5](https://huggingface.co/Xenova/bge-small-zh-v1.5)（约 24 MB，另含 ONNX Runtime Android）。下载结果位于 `.tools/`，不加入 Git。Silero 从 GitHub 下载，其他模型可通过 `HF_ENDPOINT` 指定仓库。
- 首次准备依赖需要联网。缺少 SenseVoice 时无法转写，超过 32 个非空白字符的便签会在后台建立[离线关键词索引](docs/KEYWORD_INDEX.md)，缺少 BGE 时降级为本地规则。可点标签筛选、查看相关便签或自选手动标题。
- 调试包位于 `app/build/outputs/apk/debug/app-debug.apk`。运行 `:app:assembleRelease` 生成 `app/build/outputs/apk/release/app-release.apk`。当前发布构建使用调试签名，仅供本地验收。

## 目录与文档

| 位置 | 内容 |
| --- | --- |
| [app](app/) | Kotlin 与 Compose 应用、Room 迁移、单元和仪器测试 |
| [scripts](scripts/) | 构建、模型下载及隔离测试配置 |
| [benchmarks](benchmarks/README.md) | 语音模型对照评测、语料来源、样本生成和原始结果 |
| [gradle](gradle/) | 版本目录及 Gradle Wrapper |
| [原始方案](writing-block.md) · [当前需求](docs/PRD.md) · [界面](docs/UI_DESIGN.md) | 项目背景、交互约定和模拟器截图 |
| [架构](docs/ARCHITECTURE.md) · [数据库](docs/DATABASE_SCHEMA.md) | 导航、数据流、存储及升级 |
| [模型集成](docs/MODEL_INTEGRATION.md) · [评测报告](docs/MODEL_REPORT.md) | 本地推理、准确率和性能限制 |
| [长文本断句对照](benchmarks/results/punctuation/README.md) · [滑窗拼接实验](benchmarks/results/boundary/README.md) | 窗口选择、预览校正、保存一致性与回退方法 |
| [测试指南](docs/TEST_REPORT.md) · [变更摘要](docs/CHANGELOG.md) | 验证命令、结果与发布前事项 |

## 验证

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug
```

部分界面测试会清空目标应用的数据。运行前请按[测试指南](docs/TEST_REPORT.md)构建独立测试包。

物理 ARM64 设备的麦克风、内存、功耗和发热仍需验证。自然句内中英混说的准确率有限，首次输出延迟尚未达到目标。正式分发前请更换签名并复核 SenseVoice 模型许可。
