# Memento

Android 离线语音便签。打开应用，点「开始录音」，说完就能得到一条可编辑、可搜索的便签。默认只保留文字，无需账号，应用不申请 `INTERNET` 权限。

**个人项目 · 1.0.0（构建号 2）** · 最低 Android 8.0（API 26） · Kotlin / Jetpack Compose / Room

| Fairy · 白昼 | Jinni · 夜晚 | 实时录音 |
| --- | --- | --- |
| ![白昼](docs/screenshots/fairy.png) | ![夜晚](docs/screenshots/jinni.png) | ![录音](docs/screenshots/listening.png) |

## 从录音到找回便签

1. **录下来。** 首次录音时允许麦克风权限。识别语言可选自动检测、中文普通话或 English。点「暂停」会释放麦克风，继续后仍写入同一条便签。向上翻看时转写区暂停跟随，点「回到最新」即可恢复。
2. **保存并编辑。** 点「结束并保存」进入详情，录音中按返回键则保存后回首页。正文和手动标题的修改会自动保存。短便签默认只显示正文，超过 32 个非空白字符的便签可手动添加标题。
3. **用关键词找回来。** 长便签在本机后台提取关键词。例如，搜「语音」能找到包含这两个字的便签，搜 `#语音识别` 或点击同名标签只看带有该标签的便签。详情底部最多展示三条相关便签，连续查看后按一次返回即可回到原文。

白昼的 Fairy 和夜晚的 Jinni 共用同一套录音操作。点日月图标切换场景，点角色换一句本地问候。可在「设置 → 外观」恢复跟随系统。更多交互见[界面说明](docs/UI_DESIGN.md)。

## 数据保留与异常恢复

- 想回听原声，请在录音前开启「设置 → 保存原始录音」。WAV 存在应用私有目录，可从便签详情播放。删除便签会一并清理关联录音，应用内没有回收站。
- 临时转写会随识别修正，只有已确认的文字写入草稿。保存失败时可重试或先复制文字。进程意外退出后，未写入草稿的内容可能丢失。
- 开启原声保存后，重启应用会尝试修复中断的录音并在首页提供入口。恢复会复用已有草稿，不会重新转写整段音频。
- 便签没有云端副本。换机、卸载或清除应用数据前，请先另存重要内容。覆盖安装已有版本时请沿用原包名和签名密钥。

## 从源码构建

开发时使用 JDK 21、Android SDK Platform 36、Build Tools 36.1.0 和 Python 3.12。设置 `JAVA_HOME` 和 `ANDROID_HOME`。首次准备依赖和模型需要联网，日常录音、检索与编辑均在本机完成。

在仓库根目录打开 Windows PowerShell。以下环境变量只对当前终端生效，让 PowerShell 与 [Git Bash 构建脚本](scripts/build.sh) 共用项目内的缓存与调试签名目录。

```powershell
$env:GRADLE_USER_HOME = "$PWD\.gradle-home"
$env:ANDROID_USER_HOME = "$PWD\.android-home"
python scripts/fetch_models.py
if ($LASTEXITCODE) { throw "语音模型校验失败" }
python scripts/fetch_title_model.py
if ($LASTEXITCODE) { throw "关键词模型或运行时校验失败" }
.\gradlew.bat :app:assembleDebug
```

macOS 或 Linux 下运行相同的两个 Python 脚本，再执行 `./gradlew :app:assembleDebug`。下载脚本会核对 SHA-256。请确认两步均成功，缺少语音模型时仍可能生成无法转写的 APK。

| 资源 | 用途 |
| --- | --- |
| [SenseVoice-Small Q8 与 Silero VAD](scripts/fetch_models.py) | 端侧转写与人声检测。Whisper 只用于对照实验 |
| [BGE-small-zh-v1.5 与 ONNX Runtime](scripts/fetch_title_model.py) | 离线关键词索引。脚本沿用旧名，便签标题由用户决定 |
| `app/build/outputs/apk/debug/app-debug.apk` | 调试安装包，应用 ID 为 `com.memento.app` |

`.tools/` 中的模型、Gradle 缓存、模拟器数据、构建产物和签名密钥均不纳入 Git。克隆仓库不会恢复本机的录音、便签或签名密钥。

## 验证与使用边界

在上述 PowerShell 环境运行 `.\gradlew.bat :app:testDebugUnitTest :app:lintDebug`。**部分界面测试会清空目标应用的数据**，请按[测试指南](docs/TEST_REPORT.md)使用独立包和专用模拟器。

长句标点、连续中英混说和首字延迟仍有局限。已在 ARM64 设备回放固定语料，真实麦克风长录音的耗电、发热和峰值内存尚未完整验证。

当前 Debug 和 Release 均使用调试签名，供个人使用与本地验证。公开分发前需准备正式签名，并复核 SenseVoice 等模型的许可及 Fairy、Jinni 二创插画的分发授权。随包许可见[资源目录](app/src/main/assets/licenses/)。

## 项目资料

| 想了解的内容 | 入口 |
| --- | --- |
| 功能和版本变化 | [当前范围](docs/PRD.md) · [界面交互](docs/UI_DESIGN.md) · [变更记录](docs/CHANGELOG.md) |
| 维护与数据兼容 | [应用架构](docs/ARCHITECTURE.md) · [Room 迁移](docs/DATABASE_SCHEMA.md) · [关键词索引](docs/KEYWORD_INDEX.md) |
| 语音识别方案 | [模型集成](docs/MODEL_INTEGRATION.md) · [标点对照](benchmarks/results/punctuation/README.md) · [滑窗拼接与回退](benchmarks/results/boundary/README.md) |
| 复现与历史资料 | [测试记录](docs/TEST_REPORT.md) · [评测脚本](benchmarks/README.md) · [模型选型](docs/MODEL_REPORT.md) · [最初开发方案](writing-block.md) |
