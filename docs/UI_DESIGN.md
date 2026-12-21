# Memento · UI/UX 设计规范（工程实现版）

## 当前版本 · 磁带手帐

首页保留一键录音。视觉参考 [Looseleaf](https://kevintngo.github.io/looseleaf/)，使用项目里的原生 Compose 组件。磁带和本子由 `Stationery.kt` 在本地绘制，字体与图标随 APK 打包。

- **首页**　薄荷绿桌面（`#C7E1D8`）、暖白方格纸、金色胶带和珊瑚色录音键（`#FF8961`）。Kevin Sans 用于字标。按住录音键时磁带轻转，松手触发原录音流程。滚过主按钮后，左上角的本子变成录音快捷键。
- **录音**　磁带转轴只在录音时连续转动。计时、音量波形和转写内容来自实际录音状态。高度不足时收起插画，优先留出停止键和转写区。
- **最近记录、历史、搜索**　统一使用带彩色回形针的纸张卡片。关键词出现在长录音后段时，摘要从命中位置前八个 Unicode 码点附近开始。搜索结果用黄色高亮。
- **标题**　正文不超过 32 个非空白字符时，只显示和复制正文。长便签先显示即时标题。打开详情或编辑保存后，设备在后台用 BGE 对全文分段编码，按语义相似度和结论提示选出原文短语。提炼结果单独存入本地数据库，不改变正文和列表排序。若模型不可用，保留即时标题。中文标题最长 12 字，英文最长 24 个字符。手动修改过的标题优先保留。旧数据没有标题来源标记，与正文或新旧自动标题一致时按自动标题处理。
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

[短便签](screenshots/ui-note-short.png) · [长便签](screenshots/ui-note-long.png) · [本地 AI 标题](screenshots/ui-note-ai-title.png) · [长短便签列表](screenshots/ui-note-list.png)

[空白首页](screenshots/ui-cassette-empty.png) · [历史记录](screenshots/ui-cassette-history.png) · [搜索](screenshots/ui-cassette-search.png) · [设置](screenshots/ui-cassette-settings.png)
