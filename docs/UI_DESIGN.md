# Memento · UI/UX 设计规范（工程实现版）

## 当前版本 · 磁带手帐

首页保留一键录音。视觉参考 [Looseleaf](https://kevintngo.github.io/looseleaf/)，使用项目里的原生 Compose 组件。磁带和本子由 `Stationery.kt` 在本地绘制，字体与图标随 APK 打包。

- **首页**　薄荷绿桌面（`#C7E1D8`）、暖白方格纸、金色胶带和珊瑚色录音键（`#FF8961`）。Kevin Sans 用于字标。按住录音键时磁带轻转，松手触发原录音流程。滚过主按钮后，左上角的本子变成录音快捷键。
- **录音**　磁带转轴只在录音时连续转动。计时、音量波形和转写内容来自实际录音状态。高度不足时收起插画，优先留出停止键和转写区。
- **最近记录、历史、搜索**　统一使用带彩色回形针的纸张卡片。关键词出现在长录音后段时，摘要从命中位置前八个 Unicode 码点附近开始。搜索结果用黄色高亮。
- **详情**　标题过长时自动换行。纸张随内容增高，正文至少保留两行，自动保存提示下方留 20 dp。横线间距跟随正文字号。长便签或键盘弹出时，纸张内的内容可滚动。
- **设置**　荧光笔标注分组，保留原始录音的开关整行可点。整行只向无障碍服务提供一个开关操作。

### 手写字体

- 首页问句、分组标题和按钮采用[小赖字体](https://github.com/lxgw/kose-font/releases/tag/v3.126)，按界面文案裁剪。首页问句使用 27 sp，分组标题使用 20 sp。
- 便签标题、正文、转写、搜索输入和小字号说明使用[悠哉字体 Medium](https://github.com/lxgw/yozai-font/releases/tag/v0.868)。原始字体随应用离线提供，罕见字形由系统回退。正文为 18 sp，编辑区行距为 29 sp，录音区行距为 30 sp。计时器保留系统等宽数字。
- 更新界面文案后，安装 Python 的 fontTools 并运行 `python scripts/build_fonts.py`，重新生成字库并检查字符覆盖。两套字体的 OFL 文件位于 `app/src/main/assets/licenses/`。

### 模拟器预览

以下为 360 × 640 dp 模拟器实测。列表和详情中的内容来自项目的 UI 测试数据，录音截图只展示采集状态。

| 首页 | 录音 | 详情 |
| --- | --- | --- |
| ![首页](screenshots/ui-cassette-home.png) | ![录音](screenshots/ui-cassette-recording.png) | ![详情](screenshots/ui-cassette-detail.png) |

[空白首页](screenshots/ui-cassette-empty.png) · [历史记录](screenshots/ui-cassette-history.png) · [搜索](screenshots/ui-cassette-search.png) · [设置](screenshots/ui-cassette-settings.png)

## 过往设计记录

> 来源：开发方案第 8–9 节设计系统与第 10–15 节页面需求。Phase 0 已实现设计系统、基础首页与占位页，并于 2026-12-15 完成一轮 UI 质感升级；Phase 5 已实现真实录音、详情/编辑、历史、搜索、设置页面并移除占位页。本文保留 Phase 0 设计基线，并在 §5.1 记录 Phase 5 的实际页面与状态。
>
> **Phase 14（2026-12-21）视觉系统已推翻重做为「Looseleaf 手绘纸本」**：该阶段视觉系统以本节与 `phase14/README.md` 为准；下方 Phase 13 与更早的历史规范仅作记录，如与本节冲突以本节为准。
>
> - **意象**：桌面上的便签本——鼠尾草绿桌面 + 纸张/便利贴 + 手写楷体 + 手绘抖动墨线 + 胶带 + 荧光笔高亮 + 马克笔橙。
> - **色板**：桌面 `#A8C8BB`/`#93B4A7`；纸张 `#F8F5EE`/`#ECE6DA`/`#FBF6E9`/`#F8F2DE`/`#DCC8A3`/`#FBF8F1`；墨 `#2A2420`/`#4A423B`/`#5A554E`；马克笔 `#DF6B3C`、橙褐字 `#A4502A`、高亮 `#F8DC4C`、红毡 `#C2412D`、绿毡 `#3B7A4B`、蓝墨 `#2C4F9E`；便利贴黄/绿/橙/蓝/粉。
> - **字体**：LXGW WenKai（SIL OFL 1.1）Regular/Medium 子集用于静态界面文案；动态用户内容用系统 Sans；Instrument Serif 仅用于字标/序号/引号。
> - **组件**：`Sketch.kt`（DeskBackground/deskSurface/SketchSheet/sketchSurface/sketchCircleSurface/TapeStrip/StickyNote/HighlightedText/SketchRule/SketchUnderline/ruledSheet/SketchDivider/SketchTag）。
> - **页面**：Home = 绿色桌面 + 贴胶带黄色便利贴 + 五色便利贴横滑最近记录 + 纸片 dock；Recording 横线本录音稿；NoteDetail 整页纸片；Settings 分组纸片卡；Search 纸片搜索框；History/Search 手绘纸张卡。
> - **截图**：`docs/screenshots/ui-sketch-*.png`。
>
> **Phase 13（2026-12-21）视觉重构「纸上留声」**（已被 Phase 14 取代）：原纸纹/暖光/铜线方案记录如下，仅供对照。
>
> - **意象**：Memento 是一本随手记下灵感的私人纸本。纸（象牙底 + 暖光 + 确定性纸纹）、墨（近黑暖墨正文）、铜（仅装饰与主控件）三层。
> - **色板**：`Background #F5F0E6`、`Surface #FFFDF8`、`SurfaceWarm #FAF6EE`、`Beige #EDE4D5`、`PrimaryText #2C2924`、`SecondaryText #6B6357`、`SecondaryTextDeep #575046`、`Accent #B08E6A`、`AccentDeep #7B5C3E`、`AccentShade #5A432D`、`Success #4F7058`、`Error #A34E47`、`Divider #E3DACB`；所有正文级配对 ≥ WCAG AA 4.5:1。
> - **字体**：Instrument Serif（字标/序号/引号）、Noto Serif SC 子集 400/500/600（静态编辑文案：主问题、标题、日期）、系统 Sans（动态内容/正文/控件）；新增 `Index`/`Quote`/`Timer`/`NoteTitle`/`ReadingBody` 角色；正文 17sp/29sp。
> - **版式**：二级页面顶栏左对齐标题 + 短铜线；卡片为索引卡（1dp 发丝线 + 左侧铜色书签边，无阴影）；首页麦克风印章为唯一强焦点；正文叠加 29dp 横线纸。
> - **深度**：`MementoElevation` 五档（Flat/Contact/Raised/Floating/Overlay），光来自上方、阴影只向下。
> - **新组件**：`Paper.kt`（PaperBackground、paperSurface、BronzeRule、EditorialLabel、ruledPaper、PaperDivider、SealDisc）。
> - **截图**：`docs/screenshots/ui-redesign-*.png`。

## 1. 视觉方向

温润、克制、高级的 Apple 风格极简主义。关键词：Minimalism、Warm、Elegant、Calm、Spacious、Natural、Premium。

- 温暖米白画布 + 深灰墨色文字 + 低饱和暖棕强调色；色彩只从 token 取用。
- 编辑感衬线（宋体 / 展示衬线）负责品牌词、主问题与标题，系统无衬线负责正文、控件与标签——既有书写的温度，也保持系统 UI 的清晰与速度。
- 大面积留白，统一的 8dp 节奏、24dp 页面边距与 48dp 触控目标。
- 动效轻量、有目的、以减速曲线和短距离位移为主；按压有弹簧回弹与轻微触感，不做炫技式动画。
- 不使用大面积渐变、不用高饱和色、不做装饰性图标海洋、不堆叠卡片。

## 2. 颜色 Token

全部颜色集中在 `core/designsystem/theme/Color.kt`，页面代码禁止硬编码色值；半透明叠层也通过 token 的 `copy(alpha = …)` 或 `Transparent` 完成。

| Token | 色值 | 用途 |
|---|---|---|
| `Background` | `#F6F3ED` | 主背景（暖米白） |
| `Surface` | `#FFFFFF` | 卡片 / 浮起表面顶部 |
| `SurfaceWarm` | `#FBF8F3` | 派生色：浮起表面底部的暖白渐变终点 |
| `Beige` | `#E8DFD2` | 辅助背景、图标容器底、按压反馈底 |
| `Accent` | `#B69A7C` | 品牌强调色（光晕、细环、品牌圆点） |
| `AccentLight` | `#A28669` | 派生色：暖棕主按钮渐变亮部 |
| `AccentDeep` | `#8C7054` | 派生色：主按钮中段 / 可交互文字 / 图标强调色 |
| `AccentShade` | `#735B43` | 派生色：暖棕主按钮渐变暗部、暖色阴影 |
| `OnAccent` | `#FFFBF5` | 暖棕主按钮上的内容（麦克风图标） |
| `PrimaryText` | `#34332F` | 主要文字、深色图标 |
| `SecondaryText` | `#8E8980` | 次要标签 / 装饰文字（原始设计 token） |
| `SecondaryTextDeep` | `#6E6960` | 派生色：正文级次要文字（日期、副标题、占位描述） |
| `Divider` | `#E8E3DA` | 分割线 / 发丝描边 |
| `Success` | `#78947D` | 成功状态（后续保存反馈） |
| `Error` | `#C47770` | 错误状态（后续异常提示） |
| `RimLight` | `#47FFFFFF` | 主按钮内侧顶部高光，营造实体感 |
| `Transparent` | `#00000000` | 渐变与按压叠层使用的透明 token |

**派生色说明**：规范同时要求低饱和暖棕 `#B69A7C` 与正文级可读性。`#B69A7C` 在 `#F6F3ED` 上作为文字/图标对比度不足，因此交互主色使用同色系加深的 `AccentDeep`，并用 `AccentLight → AccentDeep → AccentShade` 形成克制的纵向色调渐变；`Accent` 保留给装饰与弱强调。次要正文使用 `SecondaryTextDeep`，`#8E8980` 保留给标签级弱文本。这样既忠于色板，也避免“看起来高级但读不清”的界面。

Material 3 映射（`Theme.kt`）：`primary = AccentDeep`、`background = Background`、`surface = Surface`、`surfaceVariant = Beige`、`outline = Divider`、`error = Error`；固定 Light 方案，不使用动态取色（Dynamic Color）。

## 3. 排版与字体

### 3.1 字体搭配

| 角色 | 字体 | 字重 | 许可 | 打包文件 |
|---|---|---|---|---|
| 拉丁品牌词（Memento） | **Instrument Serif** | Regular | SIL OFL 1.1 | `res/font/instrument_serif_regular.ttf`（37.6 KB） |
| 编辑感标题 / 主问题 / 日期 / 页面标题 / 诗性文案 | **Noto Serif SC**（子集） | Regular / Medium / SemiBold | SIL OFL 1.1 | `res/font/noto_serif_sc_ui_{regular,medium,semibold}.ttf`（各约 138 KB） |
| 正文、控件、标签、动态内容 | 系统无衬线（Android 为 Noto Sans CJK / Roboto） | 400 / 500 | 系统 | 无资产，零体积成本 |

**为什么子集化**：完整 Noto Serif SC 变量字体约 25 MB，对便签应用过重。`scripts/build_fonts.py` 从 Google Fonts 源（带镜像回退）拉取变量字体，实例化 400/500/600 三个静态字重，并只保留 `res/values/strings.xml` 中出现的字符、ASCII 与常用标点（当前 200 字符，每字重约 138 KB）。因此固定 UI 文案拥有完整、精致的衬线显示；未来用户输入的动态便签正文使用系统无衬线，任意语种都不会缺字。若未来 UI 新增中文文案后希望继续使用衬线显示，重新运行脚本即可：

```bash
python scripts/build_fonts.py
```

脚本需要 Python 3 与 `fonttools`；结果（字体与许可证）已提交到仓库，正常构建**不需要**重新运行或联网。许可证原文随应用打包在 `app/src/main/assets/licenses/`（`InstrumentSerif-OFL.txt`、`NotoSerifSC-OFL.txt`）。

### 3.2 角色与度量

所有样式集中在 `Type.kt`：`MementoTypography`（Material 3 类型槽位）与 `MementoTextStyles`（不落在 Material 槽位里的命名样式）。

| 样式 | 字体 | 字号 / 行高 | 字重 | 字距 | 用途 |
|---|---|---|---|---|---|
| `MementoTextStyles.Wordmark` | Instrument Serif | 34 / 40 sp | Regular | 0 | 首页品牌词，右侧配 5dp 暖棕句点 |
| `MementoTextStyles.DateLabel` | Noto Serif SC | 13 / 20 sp | Medium | +0.7sp | 日期“12月15日 · 星期二” |
| `MementoTextStyles.Greeting` | Noto Serif SC | 30 / 42 sp | SemiBold | +0.2sp | 首页主问题“此刻有什么想法？” |
| `MementoTextStyles.HeroSubtitle` | 系统 Sans | 14 / 22 sp | Normal | +0.7sp | “轻触，记录你的灵感。” |
| `titleLarge`（页面标题） | Noto Serif SC | 24 / 32 sp | SemiBold | +0.2sp | 各二级页顶栏标题 |
| `MementoTextStyles.SectionTitle` | Noto Serif SC | 18 / 26 sp | Medium | +0.3sp | “最近记录”等分区标题 |
| `MementoTextStyles.PoeticBody` | Noto Serif SC | 16 / 26 sp | Medium | +0.2sp | 空状态“你的灵感将从这里开始。” |
| `bodyLarge` | 系统 Sans | 16 / 26 sp | Normal | +0.2sp | 说明文案、后续便签正文 |
| `bodyMedium` / `bodySmall` | 系统 Sans | 15 / 24 sp、13 / 20 sp | Normal | +0.2sp | 辅助正文 / 元信息 |
| `MementoTextStyles.Eyebrow` | 系统 Sans | 11 / 16 sp | Medium | +1.8sp | “即将接入”小标签 |
| `MementoTextStyles.DockLabel` | 系统 Sans | 14 / 20 sp | Medium | +0.3sp | 底部悬浮入口文字 |
| `labelLarge` | 系统 Sans | 15 / 20 sp | Medium | +0.2sp | 按钮文字 |

规则：

- 中文不使用负字距；小字号标签通过放宽字距获得呼吸感，大字号标题保持克制。
- 文本全部走 `strings.xml`，便于本地化、测试与字体子集重建。
- 若个别字符不在衬线子集中（例如未来新增但未重建子集），Android 会按系统字体回退显示，不会出现方块乱码。

## 4. 间距、圆角与触控

| 项 | 值 |
|---|---|
| 基础间距 | 4 / 8 / 12 / 16 / 20 / 24 / 32 / 40 / 48 … dp |
| 页面左右边距 | 24dp |
| 卡片圆角 | 20dp |
| 主按钮 / 胶囊圆角 | 28dp |
| 最小触控目标 | 48dp |
| 顶部栏高度（各二级页 / 详情页） | 64dp |
| 底部悬浮入口高度 | 56dp（内部每项 48dp 可点） |
| 麦克风按钮直径 | 140dp（光晕舞台 168dp） |
| 空状态装饰 | 56dp 米色圆底星芒（历史/搜索/详情不存在）；Phase 0 的 112dp 轨道环占位页已移除 |
| 品牌词句点 | 5dp |

所有尺寸集中在 `Dimens.kt`，圆角在 `Shapes.kt`。

## 5. 首页（Phase 0 布局，Phase 5 接入真实数据）

```text
┌────────────────────────────────────────┐
│  Memento·                          ⌕   │  ← Instrument Serif 品牌词 + 暖棕句点；柔和圆形搜索按钮
│  12月15日 · 星期二                      │  ← Noto Serif SC 日期
│                                        │
│          此刻有什么想法？               │  ← Noto Serif SC SemiBold 30sp
│          轻触，记录你的灵感。            │  ← 系统 Sans 14sp，宽字距
│                                        │
│           (    ◉    )                  │  ← 140dp 暖棕纵向渐变按钮
│            ╲ 呼吸细环 ╱                 │     静态径向柔光 + 3.2s 呼出细环
│                                        │     按下：0.94 弹簧缩放 + 阴影收拢 + 轻触感
│  最近记录                               │  ← Noto Serif SC 18sp
│  ┌──────────────────────────────────┐  │
│  │  ✦  你的灵感将从这里开始。         │  │  ← 暖白渐变卡片 + 34dp 米色圆底星芒
│  └──────────────────────────────────┘  │
│  ┌──────────────────────────────────┐  │
│  │   ◷ 历史记录   │   ☷ 设置         │  │  ← 悬浮胶囊入口：白→暖白渐变、1dp 描边、18dp 分隔
│  └──────────────────────────────────┘  │     每项 48dp 触控高度，按压 0.94 弹簧 + 米色反馈
└────────────────────────────────────────┘
```

- **顶部**：Instrument Serif `Memento`（34sp）+ 暖棕句点；下方 Noto Serif SC 日期；右侧 48dp 柔和圆形搜索按钮（暖白半透明容器 + 1dp 发丝描边 + 轻微暖阴影）。搜索按钮使用 20dp 自绘线性放大镜图标。
- **主视觉**：编辑感衬线主问题 + 宽字距副文案 + 大圆形麦克风按钮。按钮为 `AccentLight → AccentDeep → AccentShade` 纵向渐变，带顶部内侧高光、暖色投影、静态径向柔光和缓慢呼出的细环；麦克风图标为 44dp 圆头线性图标。Phase 5 点击后进入真实 `recording` 页面（权限引导 + 真实 AudioRecord/SenseVoice）。
- **最近记录**：Noto Serif SC 分区标题；无便签时保留暖白渐变空状态卡（20dp 圆角、1dp 描边、暖色柔影、34dp 米色圆底星芒与衬线文案）。有便签时替换为横向 `LazyRow` 紧凑卡片：标题、1 行摘要（28 字符）、更新时间；点击进入真实详情；最多取最近修改的 5 条。标题使用系统 Sans 半粗，动态用户文本不受衬线子集限制。
- **底部悬浮入口**：56dp 胶囊容器，历史 / 设置两项以发丝竖线分隔；每项 48dp 触控高度、线性图标 19dp + 系统 Sans 标签；按压时弹簧缩放、底色变米色、文字变 `AccentDeep`。
- **禁止**在首页出现分类、统计、复杂卡片或无关面板。

## 5.1 Phase 5 真实页面

- **实时录音**：共用 64dp 顶栏（返回 + 居中衬线“实时录音”）；主体为状态标签（“正在准备离线识别…”/“正在聆听”/“正在整理文字…”）与等宽数字计时、36 根真实 RMS 音量条（每块音频更新，高度动画 90ms）、暖白圆角识别文本卡（confirmed 主文字色 + partial `AccentDeep`，随文本自动滚动）、中央 92dp 暖棕停止按钮（停止态改为白色圆角方块，弹簧按压 + 轻触感）。权限引导使用 96dp 米色麦克风圆、衬线标题、隐私说明与暖棕胶囊主按钮；无权限时不在进入页面时自动弹系统框（先展示理由，再点按钮触发）。模型/处理/保存错误显示明确标题、说明、可选系统细节；保存失败保留文字并提供“重试保存”。Phase 6 起 AudioRecord/引擎中途失败会自动收尾并保存已确认文字（无确认文字则显示错误，不创建空便签），用户会短暂看到“正在整理文字…”后进入已保存详情。Phase 10 起若开启「保存原始录音」而 WAV 写入失败，会在文本卡内显示“原始录音写入失败：…”提示，不中断识别。
- **设置 · 保存原始录音**：录音分区新增可点击行「保存原始录音 / 将录音 WAV 保留在 App 私有目录，删除便签时一并删除」，右侧显示“已开启/已关闭”，点击立即持久化；默认关闭。
- **便签详情 · 原始录音**：当便签带有存在的 WAV 时，在保存状态下方显示圆角描边卡片「原始录音 · WAV · 16 kHz」与「播放录音 / 停止播放」胶囊按钮；使用系统 `MediaPlayer` 真实播放，播完/出错/离开页面自动释放；文件缺失或损坏时本地 Toast「无法播放原始录音」。
- **便签详情/编辑**：顶栏返回 + 标题 + 复制/删除圆形图标；元信息为完整创建时间与录音时长，下方为保存状态（保存中/已自动保存/失败原因）。标题与正文使用无下划线、透明容器的 `TextField`，动态文本系统 Sans；正文占满剩余高度并可滚动。删除使用 Material 3 `AlertDialog`（暖白容器，错误色确认），复制写入系统剪贴板并 Toast 反馈。
- **历史**：复用顶栏；暖白圆角 `NoteCard`，分区标题为“今天/昨天/更早”，组内按创建时间倒序；空状态卡片带星芒。
- **搜索**：顶栏下方为 52dp 暖白胶囊搜索框（搜索图标 + 占位文案 + 右侧 36dp 清除按钮）；输入后 120ms 防抖查询；关键词在标题/摘要中用米色高亮；空查询显示引导卡片，无结果显示无结果卡片；顶部显示结果数。
- **设置**：分组卡片（识别/录音/隐私与数据/离线模型/关于），行标题 Sans 15sp Medium、说明 13sp `SecondaryTextDeep`、右侧当前值 `AccentDeep`；过长值（模型状态/运行时）换行显示在标题下；语言选择使用带单选指示的 AlertDialog；删除全部便签使用确认 AlertDialog 与错误色确认；模型/版本/隐私为真实只读信息。
- 所有二级页空白处均为 `Background`，卡片使用 `Surface` + 1dp `Divider` + 20dp 圆角，不引入额外色板。Phase 0 的 `PlaceholderScreen` 与“即将接入”文案已从工程移除。

## 6. 占位页（Phase 0 临时页面，Phase 5 已移除）

> 本节为历史设计记录；Phase 5 已用真实页面整体替换占位页，仅保留其视觉语言作为空状态来源。

- 64dp 顶栏：48dp 柔和圆形返回按钮（线性箭头）+ Noto Serif SC 24sp 页面标题。
- 居中装饰：112dp 发丝轨道环（`Accent` 28% 透明度）+ 76dp 暖白渐变圆盘 + 22dp 四角星芒；一颗 6dp 暖棕圆点沿轨道 22s 线性环绕，成为 Memento 的“等待/正在准备”视觉母题，与首页麦克风、空状态星芒呼应。
- 文案：11sp 宽字距“即将接入” + 16sp 系统 Sans 说明（如“真实音频采集与本地流式识别将在 Phase 2–3 接入。”）+ 可选便签 ID。
- 内容整体淡入并上移 16dp（一次，由可保存状态控制）。
- **不展示任何模拟识别文本、假便签、假数据**；后续阶段会被真实页面整体替换。

## 7. 动效系统

动效 token 集中在 `core/designsystem/theme/Motion.kt`（`MementoMotion`）。

| Token | 值 | 用途 |
|---|---|---|
| `Emphasized` | `CubicBezierEasing(0.2, 0.0, 0.0, 1.0)` | 入场、位移、放大等“强调减速”运动 |
| `Standard` | `FastOutSlowInEasing` | 透明度、颜色、退场 |
| `ENTER_MS` / `EXIT_MS` | 340ms / 200ms | 页面转场 |
| `REVEAL_MS` / `REVEAL_ALPHA_MS` | 620ms / 460ms | 内容入场位移 / 透明度 |
| `HALO_MS` | 3200ms | 麦克风呼出细环周期 |
| `ORBIT_MS` | 22000ms | 占位页轨道圆点周期 |
| `PressSpring` | `spring(dampingRatio 0.55, stiffness 650)` | 麦克风、图标按钮按下 / 回弹 |
| `DockPressSpring` | `spring(dampingRatio 0.6, stiffness 600)` | 底部入口按压 |

已实现的动效清单：

| 动效 | 参数与说明 |
|---|---|
| 首页分组入场 | 一次性错峰淡入 + 上移：顶栏 0ms、主问题 90ms、副文案 150ms、麦克风 220ms（上移 10dp）、最近记录 320ms、悬浮入口 390ms；透明度 460ms、位移 620ms，`Emphasized`。通过 `rememberSaveable` 标记，从其他页面返回首页时由转场接管，不重复播放 |
| 麦克风呼吸细环 | 140dp 细环从 0.94 放大到 1.16、透明度 0.30 → 0，3.2s 循环，`Emphasized` 缩放 / `Standard` 淡出；其外还有 168dp 静态径向柔光，按钮本体静止 |
| 麦克风按压微交互 | 按压缩放 0.94（`PressSpring`，松手轻微回弹）；阴影 20dp → 8dp（200ms）；深色遮罩 0 → 0.10（150ms）；触发 `TextHandleMove` 轻触感 |
| 图标按钮按压 | 48dp 圆形按钮缩放 0.92（弹簧）；容器色 → 米色（160ms）；轻触感；无 Material 水波纹 |
| 底部入口按压 | 缩放 0.94（`DockPressSpring`）；底色 → 55% 米色、内容 → `AccentDeep`（140ms）；轻触感 |
| 占位页入场（历史） | 内容淡入（520ms）+ 上移 16dp（640ms），`Emphasized`，一次 |
| 占位页轨道（历史） | 细环上的 6dp 圆点 22s 线性旋转一周；占位页已在 Phase 5 移除 |
| 页面切换 | 进入：淡入 + 从右滑入 1/14 屏宽 + 0.985 → 1 微缩放（均 340ms，`Emphasized`）；退出：淡出 200ms；返回：前页淡入 300ms + 从左滑入 1/18 屏宽与微缩放 340ms，当前页淡出 200ms + 右滑 1/14 300ms |
| 录音音量条（Phase 5） | 36 根真实 RMS 高度条，目标高度 4–48dp，90ms `Standard` 平滑；无随机驱动 |
| 主按钮按压（Phase 5） | `MementoPrimaryButton` 缩放 0.98（`PressSpring`）、轻触感；停止录音按钮缩放 0.94 |
| 卡片按压（Phase 5） | NoteCard / HomeRecentCard / 设置行背景在 150ms 内于 `Surface` 与 `SurfaceWarm` 间过渡，无 Material 水波纹 |

原则与边界：

- 所有入场动画由 `LaunchedEffect` + `rememberSaveable` 驱动一次；无限动画仅用于装饰层（光晕、轨道），不改变布局，不影响点击语义。
- Compose 动画遵循系统动画时长缩放设置；低电量 / 减少动效时不会阻塞功能。
- 所有动画都在呈现层，不占用录音与推理线程；Phase 2/3 接入后需验证录音期间动效不引起掉帧或影响推理节拍。
- Phase 5 已接入真实音量驱动波形与实时 confirmed/partial 文本过渡；无随机动画冒充音量。录音期间波形动画仅由音频块 RMS 驱动，推理在独立调度器，不因界面动效改变识别节拍。

## 8. 无障碍

- 所有可点击元素触控高度 ≥ 48dp；图标按钮的语义节点带中文 `contentDescription`（“搜索”“设置”“历史记录”“开始录音”“返回”）。
- 语义 `testTag` 集中在 `core/common/TestTags.kt`，与 UI 文案解耦。
- 装饰性图层（光晕、轨道圆点、星芒、图标）不进入无障碍语义树（`contentDescription = null` 或纯绘制）。
- 重要文字与背景对比度通过派生色保证（见第 2 节）；正文最小 13sp，动态内容不强制使用子集字体。
- 轻触感使用平台 `HapticFeedback`，仅为辅助反馈，不承载必要信息。
- `sp` 字号随系统字体缩放；极小屏 / 超大字体下的布局适配已在 360×640dp 模拟器初步验证，Phase 6 需继续在真机/更大字号下复核。

## 9. 后续页面设计输入（Phase 5 已实现）

Recording / NoteDetail / History / Search / Settings 的完整内容需求见 `writing-block.md` 第 10–15 节；Phase 5 已按以下约束落地（实现摘要见 §5.1）：

- 延续本设计系统：Instrument Serif 品牌词（如需）、Noto Serif SC 标题、系统 Sans 正文、`MementoColors`、`MementoMotion` 与圆形柔和图标按钮。
- 不增加与核心目标无关的页面与功能。
- 设置项必须真实生效，不做“只有视觉控件”的假设置。
- 保存、删除、搜索、录音错误等关键状态必须有清晰反馈与恢复路径。
