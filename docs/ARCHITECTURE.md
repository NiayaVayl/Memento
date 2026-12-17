# Memento · 架构设计

> 状态：Phase 0（项目初始化）  
> 适用代码：`app/src/main/java/com/memento/`

## 1. 架构原则

- **分层**：`Presentation → Domain → Data / Speech`，依赖方向只能向下。
  - Presentation 只依赖 Domain（后续通过 ViewModel + StateFlow 暴露状态）。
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
| DI | Phase 0 不引入 DI 框架 | 尚无 Repository / Engine 实例需要装配；引入时再评估（手工构造优先，必要时 Hilt） |
| 权限 | 仅 `RECORD_AUDIO`（Phase 2 加入）；无 `INTERNET` | 运行时权限检查随 `speech/audio` 实现；权限请求与设置引导 UI 在 Phase 5 录音页接线 |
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
│       ├── component             # MementoIconButton 等基础组件（弹簧按压 + 轻触感）
│       └── theme                 # Color / Type / Fonts / Motion / Dimens / Shapes / Theme
├── domain
│   ├── model                      # Phase 4：Note、HistoryGroup/HistorySection
│   ├── repository                 # Phase 4：NoteRepository 契约
│   └── usecase                    # Phase 4：NoteAutoSaver、Edit/Delete/Search/Recent/History、TitleGenerator
├── data
│   ├── entity                     # Phase 4：NoteEntity（notes 表）
│   ├── dao                        # Phase 4：NoteDao
│   ├── database                   # Phase 4：AppDatabase（memento.db v1，schema 导出）
│   ├── repository                 # Phase 4：NoteRepositoryImpl、NoteMappers
│   └── AppDataContainer.kt        # Phase 4：懒加载数据库/Repository（Phase 5 ViewModel 接线）
├── speech
│   ├── audio                      # Phase 2：AudioRecorder / AudioInput / PCM / 环形缓冲 / 音量 / 权限
│   ├── preprocessing              # Phase 3：Kaldi fbank、LFR、CMVN
│   ├── decoder                    # Phase 3：CTC 贪心解码、tokens、文本清理
│   ├── inference                  # Phase 3：LiteRT Interpreter 封装与分桶签名
│   ├── engine                     # Phase 3：AsrEngine、滑窗合并、partial/final、异常
│   └── model                      # Phase 3：APK assets 模型安装与运行时组装
└── presentation
    ├── common
    │   └── PlaceholderScreen     # 后续阶段功能的明确占位页
    └── home
        └── HomeScreen            # 首页（真实布局与导航入口）
```

后续阶段加入（目录与边界先约定）：

| 包 | 内容 | 计划阶段 |
|---|---|---|
| `domain/model`, `domain/repository`, `domain/usecase` | Note 模型、NoteRepository 接口、自动保存/编辑/删除/搜索/历史/最近用例 | Phase 4 ✅ 已实现（UI 接线 Phase 5） |
| `data/database`, `data/dao`, `data/entity`, `data/repository`、`AppDataContainer` | Room Database、DAO、Entity、Repository 实现、schema 导出 | Phase 4 ✅ 已实现（UI 接线 Phase 5） |
| `speech/audio` | AudioRecord 封装、PCM 分块、环形缓冲、音量、权限与生命周期 | Phase 2 ✅ 已实现（UI 接线 Phase 5） |
| `speech/preprocessing` | PCM → Kaldi fbank → LFR(7,6) → CMVN；与 Phase 1 Python 参考对齐 | Phase 3 ✅ 已实现 |
| `speech/model` | APK assets 模型安装、tokens/cmvn 读取、运行时组装 | Phase 3 ✅ 已实现 |
| `speech/inference` | LiteRT Interpreter、分桶签名、行级 argmax | Phase 3 ✅ 已实现 |
| `speech/decoder` | CTC 贪心解码、tokens、文本清理/时间戳 | Phase 3 ✅ 已实现 |
| `speech/engine` | 统一 `AsrEngine`、滑窗稳定前缀合并、partial/final、错误恢复、性能统计 | Phase 3 ✅ 已实现（UI 接线 Phase 5/6） |
| `presentation/*` | recording / notes / history / search / settings 页面与 ViewModel | Phase 5 |

## 4. 导航设计

| 目的地 | 路由 | 参数 | Phase 0 状态 |
|---|---|---|---|
| Home | `home` | – | 真实首页 |
| Recording | `recording` | – | 占位（Phase 5 接入；Phase 2 音频模块、Phase 3 引擎已具备） |
| History | `history` | – | 占位（Phase 5 接入；Phase 4 数据层已具备） |
| Search | `search` | – | 占位（Phase 5 接入；Phase 4 搜索用例已具备） |
| Settings | `settings` | – | 占位（后续接入） |
| NoteDetail | `note/{noteId}` | `noteId: Long` | 占位（Phase 5 接入；Phase 4 数据库已具备） |

- 起始目的地：`home`。
- 页面过渡：进入 340ms 淡入 + 1/14 屏宽短距离右滑 + 0.985 → 1 微缩放；退出 200ms 淡出；返回前页淡入 300ms + 1/18 屏宽左滑与微缩放 340ms，当前页淡出 200ms + 右滑 1/14 300ms；曲线使用 `MementoMotion.Emphasized`（`CubicBezierEasing(0.2, 0, 0, 1)`）与 `Standard`。
- 返回行为：占位页左上角返回按钮调用 `popBackStack()`；后续 Recording 等页面需明确弹出/保存策略。
- Home 的麦克风、搜索、历史、设置入口均已连接到对应路由，便于在真实功能接入前验证导航框架。

## 5. 设计系统

- 颜色、字体、间距、圆角、触控最小尺寸、动效参数全部集中在 `core/designsystem/theme`，页面禁止硬编码颜色；统一规范见 `docs/UI_DESIGN.md`。
- `MementoTheme` 将品牌色映射到 Material 3 `lightColorScheme`；新增组件直接使用 `MaterialTheme.colorScheme`、`MementoColors`、`MementoTextStyles` 与 `MementoMotion` 语义 token。
- **字体资产**：
  - `Fonts.kt` 定义 `BrandSerifFamily`（Instrument Serif，拉丁品牌词）与 `DisplaySerifFamily`（Noto Serif SC 400/500/600，中文/拉丁编辑感标题）。
  - 正文、控件与动态用户内容使用系统无衬线，保证任意语种与字符完整覆盖。
  - `scripts/build_fonts.py` 是可复现的字体管线：下载上游 OFL 变量字体 → 实例化三档字重 → 按 `strings.xml` 字符集子集化 → 输出到 `res/font/` 并同步 OFL 许可证到 `assets/licenses/`。当前每档约 138 KB（完整变量字体约 25 MB）。字体文件与许可证随仓库提交，普通构建无需运行脚本或联网。
  - 修改 UI 中文文案后，若希望新字符继续使用衬线显示，重新运行 `python scripts/build_fonts.py`；未覆盖字符会回退到系统字体，不会显示方框。
- **动效系统**：`Motion.kt` 集中定义曲线、时长与弹簧；页面只组合展示层动效（入场错峰、麦克风呼出细环、按压弹簧、轨道慢旋转、转场），不参与音频与推理线程。
- **图标**：`res/drawable/ic_*.xml` 为自绘 1.8dp 圆头线性图标（mic / search / history / settings / arrow_back / spark），与 `MementoIconButton` 的 48dp 柔和圆形按压容器配合。

## 6. 规划中的数据与语音链路（后续阶段）

```text
AudioRecord (16kHz mono PCM16, Phase 2 已实现)
   → 分块 / 环形缓冲 / 音量检测
   → 预处理 (按 Phase 1 验证的模型输入格式)
   → TFLite / LiteRT Interpreter (本地真实推理, Phase 3)
   → 解码器 (greedy / CTC / 模型对应解码, Phase 3)
   → StreamingAsrEngine (partial/final, 错误恢复, 性能统计)
   → RecordingViewModel (StateFlow<RecordingUiState>, Phase 5)
   → NoteRepository (Room, Phase 4) → 自动保存 → NoteDetail / History / Search
```

- 流式状态管理必须区分 `confirmedText` 与 `partialText`，禁止把 partial 结果重复追加。
- 录音、推理、数据库操作全部在后台调度器执行，UI 只消费 `StateFlow`。
- 识别语言设置（自动 / 中文优先 / 英文优先）必须映射到真实模型能力；Phase 1 验证后再确定。

## 7. 版本矩阵（截至 Phase 4）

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

> 注意：Android Studio 2026.2.1 自带的 JBR 25 高于 Gradle 8.14.3 支持范围（17–24）。在 Android Studio 中打开项目时，请把 **Gradle JDK** 指向 JDK 17–24（推荐 21）；命令行构建验证使用 JDK 21。

## 8. 阶段门禁

每个阶段必须：检查代码 → 运行测试 → 执行 Gradle 构建 → 修复错误 → 更新文档 → Git 提交。Phase 1 的模型验证已通过并经项目负责人确认方案 A；Phase 2 音频模块、Phase 3 ASR 引擎与 Phase 4 Room/便签业务模块均已完成。后续仍坚持本地 TFLite/LiteRT 与 Room/SQLite 路线，不引入云端/系统识别或 ONNX 替代；UI 接线与完整端到端验收在 Phase 5/6 完成。
