# Phase 14 · Looseleaf 手绘纸本 UI（推翻 Phase 13 玻璃/纸上方案）

> 状态：2026-12-21 完成。用户对「纸上留声」（Phase 13）不满意，指定参考 **Looseleaf**（<https://kevintngo.github.io/looseleaf/>，由 PickUI 收录）并允许推倒重来。本轮将整个视觉系统改为 Looseleaf 的手绘风格：**鼠尾草绿桌面 + 纸片/便利贴 + 手写楷体 + 手绘抖动墨线 + 胶带 + 荧光笔高亮**。
> Looseleaf 是 React 组件库（shadcn/ui 的手绘版，123 个组件，MIT）；Memento 是原生 Compose，因此只取其**设计系统**（纸张 stock、墨线抖动、marker 填充、胶带、旋转、阴影），用 Compose Canvas 自行实现，不引入 Web 代码、不改技术栈、不改业务逻辑/导航/权限/测试语义。

## 1. 中途推翻的过程

- 先按 PickUI 首页浏览了 61 个组件库，选了几个候选（Glisse 液态玻璃、Solid Glass、Fluid、Echo UI、Kumo UI、Caliper UI），并做了一版「Obsidian Glass / 暗夜余烬」深色玻璃 UI（未提交，已 `git stash` 为 `glass-attempt-phase14`）。
- 用户随后指定 Looseleaf，并说"可以推倒重来"。已 `git stash` 保留玻璃版尝试（`stash@{0}`），恢复 Phase 13 的纸上方案作为基线，再整体重写为手绘纸本。
- 期间用户要求"撤销上一次操作"：当时玻璃版尚未提交，`git checkout --` 被安全网拦截，改用 `git stash push -u` 安全回退，未丢失任何工作。

## 2. 设计方向：「桌面上的便签本」

| 层 | 表达 |
|---|---|
| **桌面** | 鼠尾草绿 `#A8C8BB`→`#93B4A7` 渐变 + 边缘暗角 + 确定性纸纹/纤维（`DeskBackground` / `deskSurface()`） |
| **纸** | 纸张 `#F8F5EE`、暖卡纸 `#FBF6E9`、横线本 `#F8F2DE`、牛皮纸 `#DCC8A3`、亮纸片 `#FBF8F1`；`SketchSheet` 绘制两层投影 + 纸面竖向渐变 + 左上柔光 + 手绘墨线描边 |
| **便利贴** | 黄/绿/橙/蓝/粉五色（`#F7E38A`/`#CFE6A8`/`#F7C08E`/`#BCD8F0`/`#F6B8B0`）+ 顶部半透明胶带 + 小角度倾斜（`StickyNote`） |
| **墨** | 主墨 `#2A2420`（纸上 14.1:1）、软墨 `#4A423B`（9.0:1）、铅笔字 `#5A554E`（6.8:1） |
| **荧光笔/马克笔** | 高亮黄 `#F8DC4C`、马克笔橙 `#DF6B3C`（主按钮/麦克风）、橙褐字 `#A4502A`（5.1:1）、红毡 `#C2412D`、绿毡 `#3B7A4B`、蓝墨 `#2C4F9E` |
| **字** | **霞鹜文楷 LXGW WenKai**（SIL OFL 1.1，Regular/Medium 子集各约 161KB）用于所有静态界面文案；动态用户内容（便签标题/正文/录音稿）仍用系统 Sans，保证任意字符覆盖 |

## 3. 组件与页面改动

### 新增/重写的基础件
- `core/designsystem/component/Sketch.kt`（取代 `Paper.kt`）：`DeskBackground`、`Modifier.deskSurface()`、`SketchSheet`、`Modifier.sketchSurface()`、`Modifier.sketchCircleSurface()`、`TapeStrip`、`StickyNote`、`HighlightedText`、`SketchRule`、`SketchUnderline`、`Modifier.ruledSheet()`、`SketchDivider`、`SketchTag`。所有抖动由确定性 `Random(seed)` 生成，同一组件每帧形状一致，不闪烁。
- `Color.kt`：Looseleaf 色板（桌面/纸张/墨/马克笔/荧光笔/便利贴/胶带），保留语义别名（`Background=Desk`、`Surface=Paper`、`Accent=Marker`、`PrimaryText=Ink` 等），所有正文配对 ≥ WCAG AA。
- `Dimens.kt`：新增 `SketchCorner`/`StickyCorner`，`DockHeight` 60dp；`MementoElevation` 改为 0/2/4/8/12。
- `Type.kt` / `Fonts.kt`：`SketchHandFamily`（LXGW WenKai Regular/Medium）替换 Noto Serif SC；`DisplaySerifFamily` 作为别名指向它；`Greeting`/`SectionTitle`/`DockLabel`/`Eyebrow`/`DateLabel` 改为手写楷体；`NoteTitle`/`ReadingBody`/`Timer` 保持系统 Sans。
- `Theme.kt`：改为 `lightColorScheme`（桌面绿底、纸张 surface、墨色 onSurface、马克笔 primary）。
- `MementoIconButton`：纸片圆钮（手绘墨圈 + 柔影），透明容器时为静默图标。
- `MementoPrimaryButton`：马克笔橙填充 + 手绘墨线 + 轻投影的胶囊按钮。
- `MementoTopBar`：纸片返回钮 + 左对齐手写标题。
- `NoteCard`：手绘纸张卡（按 id 轮换 5 种纸张 stock，轻微倾斜，按压回正）。
- `EmptyState`：纸张卡 + 马克笔圆章 + 手写标题 + 橙色手绘下划线。

### 页面
- **Home**：绿色桌面上，顶部字标/日期 + 纸片搜索钮；中央一张**贴胶带的黄色便利贴**（标签 + 「此刻有什么想法？」 + 手绘下划线 + 副标题 + 马克笔橙麦克风圆章）；「最近记录」下是 5 色轮换的便利贴横滑卡；底部纸片胶囊 dock。
- **Recording**：桌面背景；状态 + 等宽计时；马克笔橙波形；**横线本便利贴**作为录音稿（`ruledSheet` 29dp + `ReadingBody`）；马克笔橙圆章停止钮。
- **NoteDetail**：整块内容放在手绘纸片 `SketchSheet` 上，标题/正文叠横线纸；顶部纸片返回/复制/删除。
- **Settings**：分组为手绘纸片卡，分组标题 + 橙色手绘下划线。
- **Search / History**：桌面背景；搜索框为纸片胶囊（`sketchSurface`）；历史/搜索结果均为手绘纸张卡。
- 字体子集重新生成：charset 357，`lxgw_wenkai_ui_regular.ttf` 161,508 B、`lxgw_wenkai_ui_medium.ttf` 161,480 B；移除 Noto Serif SC 字体与许可证。

## 4. 验证

- JVM **96/96**；Lint **0 errors / 8 warnings**（依赖更新提示 + 既有 `ObsoleteSdkInt`）。
- 联合仪器回归（Room + UI flow + Pipeline + Navigation）：**31/31**，77.007 s。
- 截图走查（真实 Debug APK，AVD x86_64）：Home（空态/有便签）、历史、详情、设置、搜索、录音页；`docs/screenshots/ui-sketch-*.png`。示例便签为验证时临时写入本地数据库的演示数据，验证后已删除。
- Release 重新构建：大小与 SHA-256 见 `docs/TEST_REPORT.md` §24。

## 5. 取舍与未关闭项

- 手绘抖动是确定性的（不逐帧"沸腾"），因此更安静；若后续想要 Looseleaf 的"线条呼吸"，可在 `Wobble` 中按时间种子重绘。
- 麦克风圆章在首页便利贴中保持 140dp；在小屏（< 640dp 高）会略紧，可再收紧便利贴内边距。
- 未做深色模式（桌面/纸张是固定浅色体系）；未引入 Looseleaf 的 123 个组件（只取其设计系统），因为它是 React 且本应用为 Compose。
- 既有未关闭项不变：物理 ARM64 真机/真人直接麦克风、真实耗电/低内存、P95 ≤ 500ms 首字、自然句内中英混说不可用、Release debug-key 签名、SenseVoice 许可证复核。
