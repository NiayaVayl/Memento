# Memento · 架构设计

> 状态：Phase 9 补测（Release 1.0.0、30 中文/20 英文 FLEURS、SEAME 自然中英混说 20 段与真实 crowd noise 40 段评估完成；自然句内混说确认不可用；物理 ARM64 真机/真人麦克风/真实耗电验收未完成）  
> 适用代码：`app/src/main/java/com/memento/`

## 1. 架构原则

- **分层**：`Presentation → Domain → Data / Speech`，依赖方向只能向下。
  - Presentation 通过 ViewModel + StateFlow 暴露状态并调用 Domain UseCase/Repository 契约；不在 Composable 中直接写数据库或推理逻辑。
  - Domain 是纯 Kotlin 的模型、Repository 接口与 UseCase，不依赖 Android UI 或具体推理库。
  - Data 实现便签持久化（Room / SQLite）。
  - Speech 封装 `AudioRecord`、音频预处理、TFLite / LiteRT Interpreter、解码与流式引擎。
- **单一 Activity + Compose**：`MainActivity` 只负责 edge-to-edge 与挂载 `MementoApp()`，业务状态不放在 Activity。
- **离线优先**：核心识别完全本地；Manifest 中刻意不申请 `INTERNET` 权限，保证不会依赖云端 ASR。
- **先验证后开发**：ASR 模型、AudioRecord、流式解码按阶段验证后再做完整 UI。

## 2. Phase 0 决策

| 决策 | 结论 | 理由 |
|---|---|---|
| Gradle 模块 | 单 `:app` 模块，包结构分层 | Phase 0 最小可运行；避免空模块拖慢构建。包边界按目标架构划分，后续当 `speech` / `data` 规模变大时可平滑拆成 Gradle 模块 |
| 导航 | Navigation Compose + 字符串路由 + `sealed interface MementoDestination` | 不引入序列化插件；类型安全的常量集中管理，便于测试 |
| 主题 | 固定暖光主题，关闭动态取色 | 保证产品视觉一致性，符合设计规范 |
| DI | 不引入 DI 框架 | Phase 5 用 `AppDataContainer` + `viewModelFactory` 手工装配 Repository/偏好/引擎；当前依赖数量少，Hilt 留待后续评估 |
| 权限 | 仅 `RECORD_AUDIO`（Phase 2 加入）；无 `INTERNET` | 运行时权限检查随 `speech/audio` 实现；Phase 5 录音页已接入权限说明、系统授权与设置引导 |
| 备份 | `android:allowBackup="false"` | 本地隐私优先；避免便签数据被自动备份到云端 |
| 版本管理 | Version Catalog (`gradle/libs.versions.toml`) | 依赖版本集中、可审计；与开发方案要求记录版本一致 |

## 3. 包结构与职责

```text
com.memento
├── app
│   ├── MainActivity              # 唯一 Activity，edge-to-edge 宿主
│   ├── MementoApp                # 根 Composable：主题 + NavHost
│   └── navigation
│       ├── MementoDestination    # 全部路由定义（sealed interface）
│       └── MementoNavHost        # NavHost 组装、页面过渡、参数解析
├── core
│   ├── common
│   │   └── TestTags              # UI 测试共享 semantics tag
│   └── designsystem
│       ├── component             # MementoIconButton、MementoPrimaryButton 等基础组件（弹簧按压 + 轻触感）
│       └── theme                 # Color / Type / Fonts / Motion / Dimens / Shapes / Theme
├── domain
│   ├── model                      # Phase 4：Note、HistoryGroup/HistorySection
│   ├── repository                 # Phase 4：NoteRepository 契约
│   └── usecase                    # Phase 4：NoteAutoSaver、Edit/Delete/Search/Recent/History、TitleGenerator
├── data
│   ├── entity                     # Phase 4：NoteEntity（notes 表）
│   ├── dao                        # Phase 4：NoteDao
│   ├── database                   # Phase 4：AppDatabase（memento.db v1，schema 导出）
│   ├── preferences                # Phase 5：RecognitionPreferences（语言偏好，本地 SharedPreferences）
│   ├── repository                 # Phase 4：NoteRepositoryImpl、NoteMappers
│   └── AppDataContainer.kt        # Phase 4/5：懒加载数据库/Repository/偏好；由 MementoApp 创建并注入 NavHost
├── speech
│   ├── audio                      # Phase 2：AudioRecorder / AudioInput / PCM / 环形缓冲 / 音量 / 权限
│   ├── preprocessing              # Phase 3：Kaldi fbank、LFR、CMVN
│   ├── decoder                    # Phase 3：CTC 贪心解码、tokens、文本清理
│   ├── inference                  # Phase 3：LiteRT Interpreter 封装与分桶签名
│   ├── engine                     # Phase 3：AsrEngine、滑窗合并、partial/final、异常
│   └── model                      # Phase 3：APK assets 模型安装与运行时组装
└── presentation
    ├── common                    # MementoTopBar、NoteCard、EmptyState、Formatters（时间/时长/预览）
    ├── home                      # HomeScreen、HomeViewModel（Room 最近记录）
    ├── recording                 # RecordingScreen、RecordingViewModel（AudioRecord → SenseVoice → 自动保存）
    ├── note                      # NoteDetailScreen、NoteDetailViewModel（防抖自动保存/复制/删除）
    ├── history                   # HistoryScreen、HistoryViewModel（今天/昨天/更早）
    ├── search                    # SearchScreen、SearchViewModel（120 ms 防抖 + 高亮）
    └── settings                  # SettingsScreen、SettingsViewModel（语言/删除全部/模型与隐私）
```

后续阶段加入（目录与边界先约定）：

| 包 | 内容 | 计划阶段 |
|---|---|---|
| `domain/model`, `domain/repository`, `domain/usecase` | Note 模型、NoteRepository 接口、自动保存/编辑/删除/搜索/历史/最近用例 | Phase 4 ✅ 已实现；Phase 5 ✅ 已接线 |
| `data/database`, `data/dao`, `data/entity`, `data/repository`、`AppDataContainer`、`preferences` | Room Database、DAO、Entity、Repository 实现、schema 导出、语言偏好 | Phase 4 ✅ 已实现；Phase 5 ✅ 已接线 |
| `speech/audio` | AudioRecord 封装、PCM 分块、环形缓冲、音量、权限与生命周期；`onChunk` 无丢弃回调 | Phase 2 ✅ 已实现；Phase 5 ✅ 已接入录音页 |
| `speech/preprocessing` | PCM → Kaldi fbank → LFR(7,6) → CMVN；与 Phase 1 Python 参考对齐 | Phase 3 ✅ 已实现 |
| `speech/model` | APK assets 模型安装、tokens/cmvn 读取、运行时组装 | Phase 3 ✅ 已实现 |
| `speech/inference` | LiteRT Interpreter、分桶签名、行级 argmax | Phase 3 ✅ 已实现 |
| `speech/decoder` | CTC 贪心解码、tokens、文本清理/时间戳 | Phase 3 ✅ 已实现 |
| `speech/engine` | 统一 `AsrEngine`、滑窗稳定前缀合并、partial/final、错误恢复、性能统计 | Phase 3 ✅ 已实现；Phase 5 ✅ 已接入录音页 |
| `presentation/*` | common / home / recording / note / history / search / settings 页面与 ViewModel | Phase 5 ✅ 已实现 |

## 4. 导航设计

| 目的地 | 路由 | 参数 | Phase 5 状态 |
|---|---|---|---|
| Home | `home` | – | 真实首页 + 最近记录（Room） |
| Recording | `recording` | – | 真实录音/识别页（权限、实时 partial/final、真实音量波形、周期自动保存） |
| History | `history` | – | 真实历史页（今天/昨天/更早） |
| Search | `search` | – | 真实搜索页（标题+正文、高亮） |
| Settings | `settings` | – | 真实设置页（语言偏好、删除全部、模型/隐私） |
| NoteDetail | `note/{noteId}` | `noteId: Long` | 真实详情/编辑页（防抖自动保存、复制、删除确认） |

- 起始目的地：`home`。
- 页面过渡：进入 340ms 淡入 + 1/14 屏宽短距离右滑 + 0.985 → 1 微缩放；退出 200ms 淡出；返回前页淡入 300ms + 1/18 屏宽左滑与微缩放 340ms，当前页淡出 200ms + 右滑 1/14 300ms；曲线使用 `MementoMotion.Emphasized`（`CubicBezierEasing(0.2, 0, 0, 1)`）与 `Standard`。
- 返回行为：普通页面左上角返回调用 `popBackStack()`；Recording 录制中返回/系统返回会结束并保存（保存成功后进入详情），准备阶段返回则取消准备并退出；NoteDetail 返回前会 `flushPendingSave`，删除成功后返回上一页；Recording 保存成功后以 `popUpTo(Recording) { inclusive = true }` 进入 NoteDetail，因此详情返回回到 Home。History/Search/Home 打开详情后返回原页面。
- Home 的麦克风、搜索、历史、设置入口连接到真实页面；`MementoNavHost` 为每个目的地用 `viewModelFactory` 创建并注入依赖，ViewModel 生命周期跟随 `NavBackStackEntry`；`MementoApp` 每组合创建一份 `AppDataContainer`。

## 5. 设计系统

- 颜色、字体、间距、圆角、触控最小尺寸、动效参数全部集中在 `core/designsystem/theme`，页面禁止硬编码颜色；统一规范见 `docs/UI_DESIGN.md`。
- `MementoTheme` 将品牌色映射到 Material 3 `lightColorScheme`；新增组件直接使用 `MaterialTheme.colorScheme`、`MementoColors`、`MementoTextStyles` 与 `MementoMotion` 语义 token。
- **字体资产**：
  - `Fonts.kt` 定义 `BrandSerifFamily`（Instrument Serif，拉丁品牌词）与 `DisplaySerifFamily`（Noto Serif SC 400/500/600，中文/拉丁编辑感标题）。
  - 正文、控件与动态用户内容使用系统无衬线，保证任意语种与字符完整覆盖。
  - `scripts/build_fonts.py` 是可复现的字体管线：下载上游 OFL 变量字体 → 实例化三档字重 → 按 `strings.xml` 字符集子集化 → 输出到 `res/font/` 并同步 OFL 许可证到 `assets/licenses/`。Phase 5 新增界面文案后每档约 191 KB（当前字符集 348 字符；完整变量字体约 25 MB）。字体文件与许可证随仓库提交，普通构建无需运行脚本或联网。
  - 修改 UI 中文文案后，若希望新字符继续使用衬线显示，重新运行 `python scripts/build_fonts.py`；未覆盖字符会回退到系统字体，不会显示方框。
- **动效系统**：`Motion.kt` 集中定义曲线、时长与弹簧；页面只组合展示层动效（入场错峰、麦克风呼出细环、按压弹簧、轨道慢旋转、转场），不参与音频与推理线程。
- **图标**：`res/drawable/ic_*.xml` 为自绘 1.8dp 圆头线性图标（mic / search / history / settings / arrow_back / spark / close / copy / delete），与 `MementoIconButton` 的 48dp 柔和圆形按压容器配合；主操作使用 `MementoPrimaryButton` 暖棕胶囊。

## 6. 数据与语音链路（Phase 5 已实现）

```text
Home 麦克风 / 权限按钮
   → RecordingScreen → RecordingViewModel.startRecording()
   → SenseVoiceAndroidRuntime.createEngine(config.languageId) → initialize()
   → AudioRecorder.android(onChunk = { chunk -> queue.trySend(chunk) })
   → AudioChunk 无界队列 → 顺序 processorJob → StreamingAsrEngine.acceptAudio(samples)
   → SenseVoice fbank/LFR/CMVN → LiteRT → CTC → 滑窗 assembler（partial/final）
   → RecordingUiState（confirmed/partial、真实 RMS 波形、计时）
   → 每 1.5s 已确认文字 → NoteAutoSaver.saveProgress(...)（同一 note id）
   → 停止：AudioRecorder.stop → 队列关闭/处理器排空 → finishSession → NoteAutoSaver.finish(...)
   → 保存成功 → NoteDetail；失败 → Error + 保留文字 + 重试保存
   → 异常中断（AudioRecord 读取失败/权限撤销/引擎窗口失败）：自动收尾并保存已确认文字；
      完全无确认文字则 Error、不创建空便签（Phase 6）
NoteDetail：EditNoteUseCase（450 ms 防抖；离开前 flush）→ NoteRepository → Room
Home/History/Search：ObserveRecentNotesUseCase / ObserveHistoryUseCase / SearchNotesUseCase（Flow）
Settings：RecognitionPreferences（auto/zh/en）+ DeleteAllNotesUseCase
```

- 流式状态必须区分 `confirmedText` 与 `partialText`；UI 用同一个文本视图以不同颜色拼接，不重复追加。
- 录音采集、推理、数据库操作都在后台调度器；`RecordingViewModel` 用 `AudioRecorder.onChunk` 回调同步入队，避免推理期间 SharedFlow 消费者跟不上导致音频丢失。
- 自动保存：录音中按周期把已确认文字写入草稿（每 1.5s；空白不创建），停止时再写最终文本/时长并复用同一 note id；force-stop 后草稿可从 Room 恢复（已在模拟器验证）。
- 搜索/历史/首页均只读 Room Flow；设置语言偏好仅本地保存，并在下一次录音创建引擎时映射为 SenseVoice 的语言 id（auto 0 / zh 3 / en 4）。
- **长会话内存**：`SenseVoiceStreamingEngine` 以绝对采样位置维护窗口（`audioStartSample/audioLength/nextWindowEndSample/lastProcessedEndSample`），每个窗口后丢弃早于 `end - windowSamples` 的样本，保证缓冲峰值受 3.7s 窗 + 1s 步进约束；时间戳仍为会话绝对值。诊断属性 `retainedAudioSamples` 由 `PerformanceLongSessionAndroidTest` 断言（5 分钟音频峰值 74,880 samples）。模型/推理运行时本身占用约 1GB Native/约 1.2–1.35GB PSS，仍是低内存设备风险。 
- **Release 构建**：`release` 开启 R8 minify/resource shrink、保留 Room 生成数据库与 LiteRT 运行时包；`versionName=1.0.0`、`versionCode=2`；当前以 debug keystore 签名，仅本地验收，生产分发前替换私有签名。`phase7/README.md` 记录本环境精度/性能结果与最终验收缺口。
- Phase 6 的可测试接缝：`RecordingViewModel` 构造函数可注入 `engineFactory` 与 `recorderFactory`，生产默认仍为真实 `SenseVoiceAndroidRuntime`/`AudioRecorder.android`。`RecordingPipelineAndroidTest` 只把 `AudioInput` 替换为 WAV 夹具（AudioRecord 适配器以下一层），其余 ViewModel、AudioRecorder 分块/回调、真实 SenseVoice、自动保存与 Room 全部为生产实现；`MementoRecordingUiAndroidTest` 则完整走过真实 UI + 真实 AudioRecord + 真实模型。真实模型、无网络运行与异常恢复在 Phase 6 测试中验证。

## 7. 版本矩阵（截至 Phase 7）

| 项 | 版本 |
|---|---|
| Android Gradle Plugin | 8.13.2 |
| Gradle | 8.14.3 |
| Kotlin | 2.2.21 |
| Compose Compiler Gradle Plugin | 2.2.21（与 Kotlin 一致） |
| Compose BOM | 2025.12.01（Compose UI 1.10.0 / Material3 1.4.0） |
| Navigation Compose | 2.9.7 |
| Lifecycle | 2.9.4 |
| Activity Compose | 1.12.2 |
| Core KTX | 1.17.0 |
| Kotlin Coroutines | 1.10.2 |
| compileSdk / targetSdk | 36 / 36 |
| minSdk | 26（Android 8.0） |
| Build-Tools | 36.1.0 |
| Java 工具链（编译目标 17） | Gradle 运行 JDK 21（Gradle 8.14.3 支持 JDK 17–24） |
| TensorFlow Lite / LiteRT 运行时 | **LiteRT Android 2.1.6（正式 `implementation`）**：SenseVoice-Small Q8 TFLite，`sv_63/125/250/500` 分桶；桌面参考 Python LiteRT 2.4.1。2.4.x Android AAR 的 Kotlin 2.4 元数据与项目编译器不兼容 |
| ASR（Phase 3） | SenseVoice-Small Q8（257 MB，dynamic int8，SHA-256 见 `phase1/models/README.md`）；Kotlin fbank/LFR/CMVN + CTC + 滑窗合并；模型由 `.tools/models` 构建时打包（不入库） |
| KSP | **2.2.21-2.0.5**（与 Kotlin 2.2.21 匹配；Room 注解处理） |
| Room | **2.7.2**（`room-runtime`、`room-ktx`、`room-compiler`）；数据库 `memento.db` v1；schema 导出 `app/schemas/com.memento.data.database.AppDatabase/1.json` |
| Release | **1.0.0**（versionCode 2）；R8 minify + resource shrink；debug keystore 本地验收签名；`app-release.apk` 285,584,338 bytes（Phase 10 重新构建，SHA-256 见 TEST_REPORT §20）；模型 stored；无 INTERNET |

> 注意：Android Studio 2026.2.1 自带的 JBR 25 高于 Gradle 8.14.3 支持范围（17–24）。在 Android Studio 中打开项目时，请把 **Gradle JDK** 指向 JDK 17–24（推荐 21）；命令行构建验证使用 JDK 21。

## 8. 阶段门禁

每个阶段必须：检查代码 → 运行测试 → 执行 Gradle 构建 → 修复错误 → 更新文档 → Git 提交。Phase 1–7 均已完成本环境可执行部分。Phase 8 补测将真实语料扩展到 30 中文 + 20 英文 FLEURS 并评估 90 个片段，同时完成线程 PSS/RTF 探测与主机麦克风回采试验（回采能收到真实声学输入但转录质量不可接受）。Phase 9 用 20 段 SEAME dev 自然句内中英混说与 6 段真实 crowd noise（40 段混合）评估：自然句内混说整体 CER 33.59%、英文 WER 61.63%，确认当前 SenseVoice-Small 单窗单语言模型无法可靠处理自然语码转换；真实噪声 10dB 下中文 CER 11.45%、英文 WER 13.84%，5dB 下 13.79%/18.61%。Phase 10 关闭"可选原始录音保存"实现缺口：设置开关、`PcmWavWriter`（16kHz mono PCM16、周期回写头）、`audioPath` 随便签保存、详情页真实播放、删除/孤儿清理，并完成 JVM 92/92、联合仪器 31/31 与 Release 重新构建。Phase 11 完成首字延迟诊断：新增默认关闭的 `earlyFirstWindowMs`（早期首窗）配置，实时 20ms 节拍下首字墙钟从 1269–1427ms 降至 814–970ms、最终转写一致，但 P95 ≤ 500ms 仍未达成（默认不启用，未擅自改路线）。Phase 12 修复流式跨窗重复 token：`SenseVoiceTranscriptAssembler.commitRange` 对 0.2s 内的边界重复 token 去重，90 片段复测 zh base CER 6.41%、en base WER 10.68%。Phase 13 按 Refactoring UI 规则重构 UI（「纸上留声」）；Phase 14 按用户指定的 Looseleaf 手绘组件库推倒重来（鼠尾草绿桌面、纸张/便利贴、LXGW WenKai 手写楷体、手绘抖动墨线、胶带、荧光笔、马克笔橙麦克风圆章），不改变业务逻辑/导航/权限/测试语义，JVM 96/96、联合 31/31。最终验收仍未关闭：物理 ARM64 真机、真人直接对麦克风语音、真实耗电与低内存设备验证，SenseVoice 许可证也需发布前复核。后续如继续，应仍坚持本地 TFLite/LiteRT 与 Room/SQLite 路线，不引入云端/系统识别或 ONNX 替代。
