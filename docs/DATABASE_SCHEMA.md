# 本地数据

Room 使用 `memento.db`。历史 [v1](../app/schemas/com.memento.data.database.AppDatabase/1.json) 先升级到 [v2](../app/schemas/com.memento.data.database.AppDatabase/2.json)，增加可空的 `aiTitle`。随后通过 Room AutoMigration 升到 [v3](../app/schemas/com.memento.data.database.AppDatabase/3.json)。只增加表和两个可空列，保留原主键、标题、正文、时间、录音路径与时长，不执行破坏性迁移或模型推理。

## notes

| 字段 | 用途 |
| --- | --- |
| `id` | 自增主键 |
| `title` | 手动标题、历史标题或短文检索字段，长文可为空串 |
| `aiTitle` | 保留历史语义标题，不再显示或更新 |
| `manual` | 手动标题为真，自动字段为假，旧行为空 |
| `keywordVersion` | NULL 待处理，0 规则降级，1 为旧索引，2 为当前索引（允许空结果） |
| `content` | 完整正文 |
| `audioPath` | 可空的本机 WAV 路径 |
| `createdAt`、`updatedAt` | 毫秒时间戳，各有索引 |
| `duration` | 录音毫秒数，对应领域模型的 `durationMs` |
| `language` | 录音时的语言偏好 |

## note_keywords

每行包含 `noteId`、`term` 和从零开始的 `position`。复合主键为前两列，`term` 单独建索引。外键指向 `notes.id`，删除便签会级联清理。无需存储向量或复制录音。

[NoteDao](../app/src/main/java/com/memento/data/dao/NoteDao.kt) 按创建时间倒序展示历史，按修改时间倒序展示最近记录和搜索结果。搜索用 `instr` 匹配标题、正文和标签，百分号和下划线按普通字符处理。精确筛选匹配完整标签，ASCII 字母忽略大小写。相关便签按相同标签数量、修改时间、ID 依次倒序，排除自身。

## 标题与编辑

- 旧行没有标题来源标记。仅显示时识别旧首句和规则标题，其余视为手写。与自动标题完全一致的旧手写标题可能隐藏，迁移和补索引都不会改写原字段。新手动标题明确标记。
- 关键词算法升级仅更新索引版本，无需修改 Room 表结构。旧索引按队列逐条替换，版本 0 的降级记录也会在重试时刷新。
- 正文变化时，在同一事务内清除旧标签并将版本置空。只改标题不清索引。后台用 ID、正文、标题、修改时间及预期版本条件更新版本，成功才在同一事务替换标签。编辑、删除和其他任务先写入时，旧结果自动失效。后台不更新便签修改时间。
- 删除便签后，仓库只尝试清理应用自有音频目录内的对应文件。语言和保留录音开关保存在 `memento_settings` 中，保留录音默认关闭。

修改表结构时保留旧版导出文件，增加版本、迁移路径及升级测试。详见 [NoteDatabaseAndroidTest](../app/src/androidTest/java/com/memento/data/NoteDatabaseAndroidTest.kt)。
