# Memento 界面与交互

Fairy–Jinni 是当前唯一维护的界面。旧手帐版保留为技术参考。

## 启动图标

蓝紫色对话气泡环绕首页的五条声波，右上角用粉色四芒星呼应 Jinni 的饰件。日夜模式共用一个图标。Android 自适应图标由[背景](../app/src/main/res/drawable/ic_launcher_background.xml)、[前景](../app/src/main/res/drawable/ic_launcher_foreground.xml)和[单色层](../app/src/main/res/drawable/ic_launcher_monochrome.xml)组成。

![圆角、圆形与单色图标预览](screenshots/launcher.png)

## 首页与录音

- **首页**　白昼显示 Fairy，夜晚显示 Jinni。点日月图标切换场景，点静态立绘更换本地问候。滚过主按钮后，左上角显示录音快捷键。
- **录音**　首页和录音页共用背景与立绘。开始录音后，波形、转写区和操作按钮依次浮入。计时、波形和转写内容来自实际录音状态。高度不足时收起立绘，优先显示转写区和操作按钮。
- **字体**　界面和便签使用 Android 系统字体，具体样式见 [Type.kt](../app/src/main/java/com/memento/core/designsystem/theme/Type.kt)。

## 便签与设置

- **最近记录、历史、搜索**　关键词出现在长录音后段时，摘要从命中位置前八个 Unicode 码点附近开始。搜索结果用黄色高亮。
- **关键词与标题**　长便签在详情和列表展示纯文字标签，点击即可精确筛选。搜索框显示原词，修改后恢复普通搜索。也可手动输入 #关键词。详情底部列出最多三条相关便签。无手动标题时只复制正文，超过 32 个非空白字符可主动添加标题。短便签默认只显示正文，已有手动标题始终可编辑。
- **详情**　标题过长时自动换行。编辑区随内容增高，长便签或键盘弹出时可滚动。
- **设置**　可选择跟随系统的外观、识别语言和是否保留原始录音。

[查看白昼、夜晚和录音界面截图](../README.md#memento)
