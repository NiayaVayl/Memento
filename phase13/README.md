# Phase 13 · UI 视觉重构（「纸上留声」· 以 Refactoring UI 规则约束）

> 状态：2026-12-21 完成。**不改变任何产品逻辑、导航、数据、测试语义或权限**；仅重做视觉系统与页面编排。
> 参考：edisonmbli/refactoring-ui-skill（Refactoring UI，Adam Wathan & Steve Schoger）。该 skill 是 Web 规则书；本项目为 Android Compose，按它的「现有设计系统优先」原则翻译为 Compose token，不引入 Tailwind、不改技术栈。

## 1. 设计方向：从「温暖的卡片」到「一张会说话的纸」

原 UI 已具备暖米白、暖棕与衬线编辑感，但整体偏"通用卡片流"：每个元素都是白卡片 + 描边 + 阴影，层级靠颜色深浅而非结构；页面从顶到底同一种底色。此次重构把产品意象定为 **「纸上留声」**——Memento 是一本随手记下灵感的私人纸本：

- **纸**：象牙纸底 + 极淡的灯光晕染 + 确定性纸纹颗粒/纤维（`PaperBackground` / `paperSurface()`）；背景从顶到底有非常轻的暖色渐变，让长页面有呼吸。
- **墨**：近黑暖墨 `#2C2924` 作为主要文字；次级文字提升到 WCAG AA（`#6B6357` ≈ 5.2:1，`#575046` ≈ 7.0:1）。
- **铜**：`#B08E6A` 只用于装饰性渐变/光晕；可读文字与主控件用深铜 `#7B5C3E`（≈ 5.4:1）。
- **版式**：所有二级页面顶栏改为**左对齐的编辑式标题 + 短铜线**；正文/录音稿使用 29dp 行距的"横线纸"（`ruledPaper`），文字是唯一阅读层。
- **唯一强焦点**：首页的麦克风「印章」是全页唯一高饱和对象（径向暖光 + 缓慢呼出细环 + 铜色渐变 + 顶部高光 + 贴地阴影）；其余一切退为纸、墨与细线。
- **卡片语言**：取消"描边 + 阴影 + 背景"三重叠加；卡片只保留 1dp 发丝线与纸面，左侧加一道短铜色"书签边"，像索引卡边缘。

## 2. 按 Refactoring UI 审计的要点（Workflow C / D）

| # | Lens | Sev | Rule | 原状 | 改动 |
|---|---|---|---|---|---|
| 1 | Color | P0 | §5.6 | `SecondaryText #8E8980` 在象牙底上 3.14:1，不满足 4.5:1 | 改为 `#6B6357`（5.21:1），`SecondaryTextDeep` 改为 `#575046`（7.0:1）；`AccentDeep` 由 4.16→5.37:1；`Error` 3.05→4.95:1；`Success` 3.0→4.88:1 |
| 2 | Hierarchy | P1 | §2.2 | 标题/正文/标签同时用大小 + 颜色 + 多种阴影竞争 | 三档字重（400/500/600）、三种文字色；首页只保留一个主行动（印章），搜索/历史/设置降为静默次级 |
| 3 | Layout | P1 | §3.6 | 间距 6/10/2/18 等离散步值与 4dp 体系混杂；分组内外间距相近 | 引入 4dp 步进 token（新增 Space2、SmallCorner、RuleWidth 等）；卡片内 8/12、卡片间 12、区块间 24/32，外 > 内 |
| 4 | Typography | P1 | §4.5 / §4.3 | 录音稿与详情正文 17sp/28sp；标题字号来源不一 | `ReadingBody` 17sp/29sp、`NoteTitle` 24sp/34sp、`Timer` 36sp 等宽数字、`Quote`/`Index` 装饰字；正文限制在卡片内宽（约 22–30 个汉字/行） |
| 5 | Depth | P1 | §6.2.1 | 每个组件各自写 6/10/12/16/20dp 阴影 | 新增 `MementoElevation` 五档（Flat/Contact/Raised/Floating/Overlay），按钮/图标/印章/底栏/弹层各归其位；所有阴影 Y 偏移向下，光来自上方 |
| 6 | Finishing | P2 | §8.3 / §8.2 | 背景从顶到底同一色；卡片缺个性 | `PaperBackground` 纸纹 + 顶部暖光；`BronzeRule` / `EditorialLabel` 作为短铜线点缀；空状态改为纸上"印章 + 铜线 + 标题 + 一行说明"，不再套第二层卡片 |
| 7 | Finishing | P2 | §8.4 | 空状态是通用卡片 | 首页空态、历史/搜索空态都按页面重新编排（详见截图） |
| 8 | Icons | P2 | §2.7.1 | 顶栏图标与正文同色 | 静默图标（透明容器）只用于顶栏尾部；返回键保留纸面圆钮，与内容形成层级 |

## 3. 实现清单

- `core/designsystem/theme/Color.kt`：新「纸与墨」色板 + WCAG AA 对比度说明。
- `core/designsystem/theme/Dimens.kt`：4dp 间距阶、圆角、控件尺寸、`MementoElevation` 五档。
- `core/designsystem/theme/Type.kt`：重排字阶；新增 `Index` / `Quote` / `Timer` / `NoteTitle` / `ReadingBody`；`TitleLarge` 22sp。
- `core/designsystem/component/Paper.kt`（新增）：`PaperBackground`、`Modifier.paperSurface()`、`BronzeRule`、`EditorialLabel`、`Modifier.ruledPaper()`、`PaperDivider`、`SealDisc`。
- `presentation/home/HomeScreen.kt`：重写版式——纸面背景、左侧编辑式页眉、居中「纸上留声」眉题 + 主问题 + 麦克风印章、带铜边的最近便签横滑卡、静默底栏；新增 `home_eyebrow` 文案。
- `presentation/common/MementoTopBar.kt`：左对齐标题 + 短铜线，动作区静默。
- `presentation/common/NoteCard.kt`：索引卡样式（铜色书签边、发丝线、无阴影）。
- `presentation/common/EmptyState.kt`：纸上空态。
- `presentation/recording/RecordingScreen.kt`：状态 + 等宽计时、横线纸录音稿（`ReadingBody`）、印章式结束按钮、`recording_eyebrow` 文案。
- `presentation/note/NoteDetailScreen.kt`：标题/正文改用 `NoteTitle` / `ReadingBody`，正文叠加 29dp 横线纸；占位文字不再降低透明度。
- `presentation/settings/SettingsScreen.kt`：分组标题加铜线；离散值归位到 token。
- `presentation/search/SearchScreen.kt`、`history/HistoryScreen.kt`：搜索框/结果计数/分组标题加铜线；输入框 52dp。
- `core/designsystem/component/MementoIconButton.kt`：默认纸面圆钮（接触阴影）；透明容器时退为静默图标。
- `core/designsystem/component/MementoPrimaryButton.kt`：高度 56dp、阴影改为 `Contact` 档。
- 字体子集：`python scripts/build_fonts.py` 重新生成（字符集 357，每档约 192KB）。
- 截图：`docs/screenshots/ui-redesign-{home,history,detail,search,search-empty,settings,recording}.png`。

## 4. 验证

- JVM **96/96**；Lint **0 errors / 8 warnings**（依赖更新提示 + 既有 `ObsoleteSdkInt`）。
- 联合仪器回归 `NoteDatabase + MementoUiFlow + RecordingPipeline + Navigation`：**31/31**（64.778 s）。
- 其余设备测试 `MementoRecordingUiAndroidTest + SenseVoiceEngineAndroidTest + AudioRecorderAndroidTest`：**3/3**（27.253 s）。
- 手动截图走查：Home / 最近便签 / 历史 / 详情 / 搜索（空态与结果）/ 设置 / 录音页；截图来自真实 Debug APK（模拟器 x86_64），示例便签为临时写入本地数据库的演示数据，已在验证后删除。
- Release 重新构建：大小与 SHA-256 见 `docs/TEST_REPORT.md` §23。

## 5. 已知取舍与后续

- 纸纹颗粒是确定性的低对比装饰（不参与语义树），在极低亮度屏幕上几乎不可见；若后续支持深色模式，需要单独一套"夜纸"色板（本轮未做深色模式）。
- 首页 hero 区在矮屏（< 640dp 高）上会略紧；已把垂直间距从 20/32 收敛到 12/8/20，必要时可再加滚动回退。
- 录音页横线纸的行距与 `ReadingBody` 行高一致（29dp）；若以后改字号需同步 `ruledPaper(lineSpacing=...)`。
- 自然句内中英混说、首字延迟、真机验收等既有未关闭项不受本次 UI 重构影响。
