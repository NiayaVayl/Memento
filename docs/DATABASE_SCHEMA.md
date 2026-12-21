# 本地数据

Room 使用 `memento.db`。表结构以 [v1](../app/schemas/com.memento.data.database.AppDatabase/1.json) 和 [v2](../app/schemas/com.memento.data.database.AppDatabase/2.json) 导出文件为准。升级通过 Room 自动迁移增加可空列 `aiTitle`，保留已有正文、标题、时间和录音路径。

## notes

| 字段 | 用途 |
| --- | --- |
| `id` | 自增主键 |
| `title` | 手动标题或规则生成的索引标题 |
| `aiTitle` | 可空的本地语义标题缓存 |
| `content` | 完整正文 |
| `audioPath` | 可空的本机 WAV 路径 |
| `createdAt`、`updatedAt` | 毫秒时间戳，各有索引 |
| `duration` | 录音毫秒数，对应领域模型的 `durationMs` |
| `language` | 录音时的语言偏好 |

[NoteDao](../app/src/main/java/com/memento/data/dao/NoteDao.kt) 按创建时间倒序展示历史，按修改时间倒序展示最近记录和搜索结果，同一时间按 ID 倒序。搜索用 `instr` 匹配标题、语义标题和正文，百分号和下划线按普通字符处理。

## 标题与编辑

- 无手动标题的短便签只显示和复制正文。长便签优先使用语义标题，缺失时先显示规则标题。旧数据未记录标题来源，与正文或新旧规则标题相同的内容按自动标题处理。
- 录音或编辑重新保存时清空旧的语义标题。后台写回要求 ID、正文、索引标题和修改时间仍与开始时一致，且缓存为空。写回不更新时间戳。
- 删除便签后，仓库只尝试清理应用自有音频目录内的对应文件。语言和保留录音开关保存在 `memento_settings` 中，保留录音默认关闭。

修改表结构时保留旧版导出文件，增加版本、迁移路径及升级测试。详见 [NoteDatabaseAndroidTest](../app/src/androidTest/java/com/memento/data/NoteDatabaseAndroidTest.kt)。
