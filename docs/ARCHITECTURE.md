# Memento 架构

生产代码位于 [app/src/main/java/com/memento](../app/src/main/java/com/memento/)。应用采用单 Activity、Jetpack Compose、MVVM 与 Room。依赖版本见 [版本目录](../gradle/libs.versions.toml)。

## 导航和职责

`MainActivity` 加载 `MementoApp`，由 `AppDataContainer` 提供数据库、便签仓库、关键词索引器和录音偏好。页面通过 `StateFlow` 观察状态。

| 路由 | 职责 |
| --- | --- |
| `home` | 录音入口、最近修改的便签 |
| `recording` | 权限、录音、转写、停止与保存 |
| `note/{noteId}` | 编辑、回放、复制、删除 |
| `history` | 按创建日期分组 |
| `search?keyword={keyword}` | 搜索标题、正文和关键词，可传入标签做精确筛选 |
| `settings` | 识别语言、保留录音、清空数据、隐私与版本 |

`presentation` 组织页面与 ViewModel，`core/designsystem` 提供日夜主题、角色立绘、玻璃面板和交互组件。首页和录音页共用导航层背后的 `CompanionStage`。`domain` 定义模型、仓库接口与用例，`data` 实现本地存储和关键词索引。

[导航宿主](../app/src/main/java/com/memento/app/navigation/MementoNavHost.kt)管理跨页面跳转。录音保存后进入详情时移除录音页。点击标签时优先复用已有搜索页，避免相同路径反复入栈。

[便签详情](../app/src/main/java/com/memento/presentation/note/NoteDetailScreen.kt)单独处理相关便签。进入详情时记住原便签 ID 和阅读位置，等目标正文与关联列表就绪再切换内容。返回时先回到原便签，再退出详情。

## 从录音到便签

1. `speech/audio` 用 AudioRecord 采集 16 kHz 单声道 PCM16。录音页根据音量刷新波形。开启保留录音后，应用还会写入 WAV。
2. `RecordingViewModel` 把音频块按顺序送入[语音引擎](MODEL_INTEGRATION.md)。识别结果分为已确认文字和临时文字，只有前者进入周期性草稿。
   录音页启用 640 ms 人声检查和跨窗预览校正。校正只影响显示，最终保存使用引擎结束会话时的结果。若识别队列积压到约 30 秒，应用会停止采集并处理已有音频。此阈值只限制积压量。
3. 暂停标记排在已采集音频之后。消费到标记时只结束当前识别段一次，并触发草稿保存。续录收到首个音频块后才开新段。停止会等队列和正在写入的草稿处理完毕，再保存最终结果。
4. `NoteAutoSaver` 在一次录音中复用同一个便签 ID。暂停期间已保存且未变化的草稿跳过重复写入，写入失败则按 1.5 秒间隔重试。最终保存失败时释放识别模型，保留转写结果和可用的 WAV 路径供用户重试。
5. `NoteDetailViewModel` 在编辑暂停 450 ms 后保存。新输入只取消等待中的计时，已开始的写入与删除通过互斥锁依次执行。返回时立即尝试保存，失败时保留草稿并提示用户。后台索引更新不会覆盖未保存的编辑。
6. Room 的观察流更新首页、历史和搜索。[离线索引](KEYWORD_INDEX.md)的存储、写入条件及清理规则见[数据库说明](DATABASE_SCHEMA.md)。

## 本地资源

模型位于 `.tools/models/`，由 `syncAsrAssets` 复制到构建目录。测试录音位于 `app/src/androidTest/assets/`，仅供测试包使用。界面使用系统字体。第三方许可位于 [licenses](../app/src/main/assets/licenses/)。

## 维护时需要区分的版本

| 版本 | 控制范围 |
| --- | --- |
| [应用 1.0.0，构建号 2](../app/build.gradle.kts) | 安装包 `com.memento.app`。独立测试包使用 `.papercheck` 后缀 |
| [Room v3](DATABASE_SCHEMA.md) | 便签、手动标题标记、录音路径与关键词表的结构 |
| [索引版本 2](../app/src/main/java/com/memento/data/title/KeywordIndexer.kt) | 判断已有关键词是否需要后台更新。算法调整可以独立于数据库迁移 |
