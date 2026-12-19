# Memento · 数据库设计（Phase 4）

> 状态：**Phase 4 完成数据模块；Phase 5 已完成 UI/ViewModel 接线；Phase 6 已完成离线端到端验证与异常中断收尾**。Phase 4 落地真实 Room/SQLite 持久化、NoteRepository、自动保存/编辑/删除/历史/搜索业务模块及测试；Phase 5 已接入录音周期自动保存（每 1.5 s）、停止最终保存、编辑器 450 ms 防抖自动保存与离开前 flush、首页/历史/搜索实时 Flow、设置页删除全部便签。Phase 6 增加 AudioRecord/引擎异常中断时自动收尾保存已确认文字（无确认文字不创建空便签）。数据库 schema 仍为 v1，未改变。

| 项 | 值 |
|---|---|
| 数据库名 | `memento.db`（`AppDatabase.create(context)`） |
| 版本 | 1 |
| 引擎 | Room 2.7.2（KSP 2.2.21-2.0.5 生成实现） |
| Schema 导出 | `app/schemas/com.memento.data.database.AppDatabase/1.json`（`room.schemaLocation`；随仓库提交） |
| 迁移策略 | v1 无迁移；后续每次 schema 变更必须提高版本、提供显式 `Migration`，并使用 Room migration 测试验证；**不启用 `fallbackToDestructiveMigration`**，避免静默丢数据 |
| 备份 | Manifest 关闭自动备份/设备迁移（原有设置），数据只在本机 |

## 1. 表结构

`NoteEntity`（`com.memento.data.entity.NoteEntity`）严格按开发方案 §27 字段实现：

```sql
CREATE TABLE IF NOT EXISTS `notes` (
    `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
    `title` TEXT NOT NULL,
    `content` TEXT NOT NULL,
    `audioPath` TEXT,
    `createdAt` INTEGER NOT NULL,
    `updatedAt` INTEGER NOT NULL,
    `duration` INTEGER NOT NULL,
    `language` TEXT NOT NULL
);

CREATE INDEX IF NOT EXISTS `index_notes_createdAt` ON `notes` (`createdAt`);
CREATE INDEX IF NOT EXISTS `index_notes_updatedAt` ON `notes` (`updatedAt`);
```

| 字段 | 类型 | 说明 |
|---|---|---|
| `id` | INTEGER PK AUTOINCREMENT | 便签 id；`0` 作为尚未插入的领域模型默认值 |
| `title` | TEXT NOT NULL | 标题；自动生成自内容首句，也可由编辑显式覆盖 |
| `content` | TEXT NOT NULL | 完整识别/编辑文本 |
| `audioPath` | TEXT NULL | 可选原始录音路径（App 私有目录 `filesDir/audio/recording_<ts>.wav`；设置页「保存原始录音」开启时写入，默认关闭） |
| `createdAt` | INTEGER NOT NULL | 创建时间（epoch ms），历史分组与默认排序依据 |
| `updatedAt` | INTEGER NOT NULL | 最后修改时间（epoch ms），首页最近记录与搜索排序依据 |
| `duration` | INTEGER NOT NULL | 录音时长（毫秒；领域模型字段名为 `durationMs`） |
| `language` | TEXT NOT NULL | 识别语言偏好，默认 `"auto"` |

索引 `createdAt`、`updatedAt` 分别服务历史倒序与最近/搜索排序。

## 2. 映射与领域模型

- `NoteEntity` ↔ `Note`：`data/repository/NoteMappers.kt`；`duration` ↔ `durationMs`。`Note` 定义于 `domain/model/Note.kt`，包含 `id/title/content/audioPath/createdAt/updatedAt/durationMs/language`，并对 id/时长/时间戳做非负校验。
- `AppDatabase`（`data/database/AppDatabase.kt`）是 `RoomDatabase`，暴露 `noteDao()`；`AppDataContainer`（`data/AppDataContainer.kt`）提供懒加载的 database、`NoteRepositoryImpl` 与 `RecognitionPreferences`；Phase 5 由 `MementoApp` 创建并通过 `MementoNavHost` 注入各 ViewModel。App 私有音频目录约定为 `filesDir/audio`。

## 3. DAO 与查询语义

`NoteDao`（`data/dao/NoteDao.kt`）提供真实 SQL 读写，所有写操作都是 suspend，读取使用 suspend 或 Flow：

| 方法 | 行为 |
|---|---|
| `insert(note)` | `@Insert(ABORT)`，返回自增 id；id 冲突会失败而非静默覆盖 |
| `update(note)` | `@Update`，返回受影响行数（0 表示不存在） |
| `deleteById(id)` / `deleteAll()` | 返回受影响行数 |
| `getById(id)` | 按 id 读取单条（suspend） |
| `observeById(id)` | 该 id 的 `Flow<NoteEntity?>`，删除后发射 null |
| `observeAll()` | `ORDER BY createdAt DESC, id DESC`；历史/全部记录顺序（新建优先） |
| `getAll()` | 同上，一次性 suspend 读取 |
| `observeRecent(limit)` | `ORDER BY updatedAt DESC, id DESC LIMIT :limit`；首页最近记录（最近修改优先） |
| `observeSearch(query)` | 标题或正文的本地子串搜索，`ORDER BY updatedAt DESC, id DESC` |
| `count()` | 便捷计数（测试/统计） |

**搜索语义**：SQL 使用 `instr(lower(title), lower(:query)) > 0 OR instr(lower(content), lower(:query)) > 0`。`instr` 是字面子串匹配，`%`、`_` 不会当通配符；`lower()` 让 ASCII 英文大小写不敏感，中文按原样子串匹配。空查询返回全部（最近修改优先）。未引入 FTS/分词——当前数据量与"标题+正文关键词"需求下足够，后续若需相关性排序/大规模数据再评估 FTS。

`limit` 参数由 `NoteRepositoryImpl` 校验必须 > 0；`query` 在 repository 层 `trim()`。

## 4. Repository 契约

`domain/repository/NoteRepository.kt`：

- `observeNotes()`：全部记录，按 createdAt 倒序（历史顺序）。
- `observeRecentNotes(limit = 5)`：按 updatedAt 倒序。
- `observeNote(id)`：单条 Flow。
- `observeNotesMatching(query)`：标题+正文搜索，按 updatedAt 倒序。
- `getNote(id)`：单条 suspend 读取。
- `insertNote(note): Long`、`updateNote(note): Boolean`、`saveNote(note): Long`（id=0 插入，否则更新；更新不存在的 id 抛 `NoSuchElementException`）。
- `deleteNote(id): Boolean`：返回是否删除到行；同时尝试删除该便签拥有且位于 `audioDirectory` 内的音频文件（规范化路径校验，防止越权删除目录外文件；音频删除为 best-effort，不影响数据库删除结果）。

`NoteRepositoryImpl`（`data/repository/NoteRepositoryImpl.kt`）是 Room 实现；所有 Flow 由 Room invalidation tracker 触发，真实写入后自动重新发射。

## 5. 自动保存与编辑（业务层）

`NoteAutoSaver`（`domain/usecase/NoteAutoSaver.kt`）负责单个录音会话的自动保存身份与原子写入：

- `saveProgress(content, durationMs, language="auto", audioPath=null): Result<Long?>`：周期性保存已确认文字。首次非空内容创建一条便签；后续更新**同一 id**，不会重复创建。空白内容不创建新行、不覆盖已有正文，直接返回当前 id（或 null）。
- `finish(content, durationMs, language, audioPath, titleOverride): Result<Long>`：写入最终文本与时长；若当前会话说已有草稿，仍更新同一行，空白最终文本不会覆盖已保存正文；即使内容为空也会创建一条默认标题便签（`语音便签`），保证"停止录音自动保存"成立。
- `startNewSession()`：下一次录音前调用，分配新便签。
- 失败（insert/update 抛错）以 `Result.failure` 返回并保留当前草稿 id 以便重试；不静默丢草稿。
- 标题：默认 `NoteTitleGenerator.fromContent(content)`——从首句提取（句末标点 `。！？!?`、英文句点后空白或换行；压缩空白，最多 24 个 Unicode code point，去除两端逗号/分号/冒号及句末标点），只有标点或空内容回退 `语音便签`；`finish(titleOverride=...)` 可显式指定标题。
- **周期调度（Phase 5 已实现）**：`RecordingViewModel` 在录音中每 1.5 s 取已确认文字调用 `saveProgress`（空白跳过）；停止/返回/系统返回时先排空音频与推理队列，再 `finishSession` 并调用 `finish` 更新同一草稿。草稿身份由 `NoteAutoSaver` 的 `Mutex` 串行化；已在模拟器用真实音频/引擎验证录音中草稿落库，以及 `am force-stop` 后重开 App 能恢复该草稿。
- **异常中断（Phase 6 已实现）**：AudioRecord 读取失败/权限撤销或 ASR 窗口失败时自动走停止路径；`finishSession` 后若已确认文字非空则用 `finish` 保存（复用同一草稿 id，1 条便签）；若完全无确认文字则进入 Error、不调用 `finish`，避免产生空便签。集成测试 `RecordingPipelineAndroidTest` 覆盖读取失败与引擎失败两种恢复。

`EditNoteUseCase.updateNote(noteId, content, title=null): Result<Note>`：在已有便签上保存编辑；保留 `createdAt/audioPath/duration/language`，更新 `updatedAt`；标题为空/null 时按内容重新生成自动标题。Phase 5 的 `NoteDetailViewModel` 在标题/正文变化后 450 ms 防抖调用它，离开屏幕前 `flushPendingSave` 确保最后输入落库；自动保存失败显示错误并保留编辑内容。

`DeleteNoteUseCase`：返回删除是否成功/失败；真实删除由 repository 执行，音频清理同 §4。

## 6. 历史、最近与搜索用例

- `ObserveHistoryUseCase(repository, clock)`：将 `observeNotes()` 按 `createdAt` 在指定 `Clock` 时区的本地日期分组为 `TODAY / YESTERDAY / EARLIER`，空分组省略；组内按 createdAt（再按 id）倒序。这对应 PRD 的“今天 / 昨天 / 更早”历史分组。
- `ObserveRecentNotesUseCase(repository, limit=5)`：首页“最近记录”Flow。
- `SearchNotesUseCase(repository)`：`query.trim()` 后调用 repository 搜索；实时 Flow 可随数据库变化重新发射。
- Phase 5 已通过 `stateIn(viewModelScope, WhileSubscribed(5_000), …)` 将上述 Flow 暴露给 Compose：Home 最近记录、History 分组、Search 实时结果。

## 7. 并发与事务边界

- 单条 insert/update/delete 本身是原子 SQL；没有跨表写入，因此当前不需要多表事务。
- `NoteAutoSaver` 用 `Mutex` 串行化同一会话的创建/更新，避免“首次保存”并发创建多条。
- `NoteRepositoryImpl` 的 `Note` 被替换为不可变副本；Room 在单写入队列上序列化并发调用。
- 验收测试包含 24 个并发 insert：全部得到唯一 id，行数一致。
- 删除便签与删除可选音频文件不是同一个 SQL 事务：先删数据库行，再 best-effort 清理受管音频；缺失/无法删除的音频不会回滚数据库删除。

## 8. 隐私与数据删除

- 数据库仅存本机 `filesDir/databases/memento.db`；Manifest 无 `INTERNET`，备份/设备迁移关闭。
- 不记录内容到生产日志；测试日志只打印计数/耗时/长度而非正文（Phase 3 引擎测试例外地输出了测试片段文本，用于人工核查，非产品日志）。
- 删除单条便签会删除 DB 行并清理受管音频；设置页“删除全部便签”已在 Phase 5 接入：确认后通过 `DeleteAllNotesUseCase` 逐条调用 `deleteNote`，返回删除数量并显示本地 Toast。
- 原始音频保存为**可选**功能（Phase 10 启用）：设置 → 录音 →「保存原始录音」（默认关闭）开启后，录音同步写入 `filesDir/audio/recording_<ts>.wav`（16 kHz 单声道 PCM16），`audioPath` 在周期保存/最终保存时随便签落库；删除便签时 `NoteRepositoryImpl.deleteNote` 只清理 canonical 路径位于 `filesDir/audio` 内的文件；每次开启保存的新录音开始前，`CleanupOrphanAudioUseCase` 会清理未被任何便签引用的孤立 WAV。详情页可用 `MediaPlayer` 播放该 WAV。测试覆盖开关持久化、写出/不写出 WAV、删除清理、中断保留、无文字中断清理与保存失败重试保留同一 WAV。

## 9. 验证记录（2026-12-17）

- Phase 10 最终版：JVM **92/92** 通过；`NoteDatabaseAndroidTest` **9/9**；`MementoUiFlowTest` **4/4**（新增设置开关/详情录音卡片/播放/删除清理）；`RecordingPipelineAndroidTest` **12/12**（新增 5 个音频保存/恢复/重试用例）；`MementoNavigationTest` **6/6**；联合运行 31/31 通过。`MementoRecordingUiAndroidTest` **1/1**（单独运行通过；与其它 Compose 测试同进程时曾出现 Compose idling 超时）。详见 `docs/TEST_REPORT.md` §20。
- Phase 6 最终版：JVM **86/86** 通过；`NoteDatabaseAndroidTest` **9/9 通过，0.387 s**；真实 UI flow `MementoUiFlowTest` **3/3 通过**（含历史/搜索/编辑自动保存/删除/语言偏好/删除全部）；导航 **6/6 通过**。Phase 6 飞行模式下 `RecordingPipelineAndroidTest` **7/7 通过**（中文 CER 0.0、英文 WER 5.26%、读取/引擎失败恢复、ModelUnavailable、真实 AudioRecord、无 INTERNET），`MementoRecordingUiAndroidTest` **1/1 通过**。录音中周期保存与 force-stop 草稿恢复通过模拟器手工验证（录音 29.66 s 时 DB 已有同一草稿，强制停止并重启后首页仍显示）。
- Phase 4 原始记录：JVM 新增 31 个领域用例测试（TitleGenerator 5、AutoSaver 8、EditNote 4、UseCases 5、History 6、Search 3），总数 **82/82 通过**；`NoteDatabaseAndroidTest` **9/9 通过，0.903 s**：
  1. 全字段 CRUD 往返与 observeNote；
  2. 全部/最近排序、limit 与 Room Flow 失效重新发射；
  3. 标题+正文搜索、ASCII 大小写不敏感、`%`/`_` 字面匹配、空查询；
  4. 编辑保留 createdAt、更新 updatedAt；
  5. 自动保存真实落库、同一行、最终时长/时间；
  6. 历史按真实行分组（今天/昨天/更早）；
  7. 删除便签清理受管音频但不删目录外文件；
  8. 24 个并发插入全部持久化且 id 唯一；
  9. 文件数据库关闭→重开→读取→编辑→再次重开，数据/编辑仍在（重启持久化）。
- 详细构建/Lint/APK 结果见 `docs/TEST_REPORT.md` §14。

## 10. 未完成与后续

- Phase 5 的 UI/ViewModel 接线与 Phase 6 的离线端到端/异常恢复验证已完成；Phase 7 转为真机语音质量、性能/长时录音、Release APK 与最终验收。
- 目前版本 1 尚无迁移路径；每次 schema 变更需在后续阶段提供迁移并增加 Room migration 测试（当前已导出 schema JSON，供后续迁移比对）。
- 搜索暂未使用 FTS 或中文分词；英文大小写仅保证 ASCII；搜索结果由 UI 做本地关键词高亮。
- 原始音频保存已在 Phase 10 启用为可选功能（默认关闭），包含设置开关、WAV 写入、详情播放、删除与孤儿清理；详见 `phase10/README.md`。
- 录音中的周期草稿若 App 崩溃会留下一条未完成便签（内容为最后一次已确认前缀），这是“避免全部丢失”的明确取舍；不会自动生成多条重复便签。
