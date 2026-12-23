# 离线关键词索引

## 从保存到检索

1. 录音和编辑只保存便签。超过 32 个非空白字符的正文可以进入索引。旧标题识别逻辑只用于兼容历史显示，长文不再自动命名。长文可点「添加标题」，保留手动命名。
2. [KeywordIndexer](../app/src/main/java/com/memento/data/title/KeywordIndexer.kt) 在应用可见且离开录音页时用后台协程串行读取 Room 待处理记录，当前详情优先，其余按修改时间排序。每条等待 650 ms 后再次核对快照。进录音页或离开前台会取消任务，正在进行的单次原生推理可能先完成。下次启动由数据库恢复进度。
3. [KeywordExtractor](../app/src/main/java/com/memento/domain/usecase/KeywordExtractor.kt) 遍历全文，优先在句界处分段，单段最多 120 个 UTF-16 单元。结合中文分词、名词后缀、术语表、专名位置和并列指标形成候选，并过滤语气词和残句。例如将「速度和准确率」规范为「速度与准确率」。按词形质量和出现次数预选，各位置区间预留候选，总计最多 20 个。英文缩写和单词仅做基础支持。
4. 复用现有量化 BGE-small-zh-v1.5，按批次延迟加载，队列空时释放。对每个候选和每段各编码一次。单位向量点积按段长加权衡量全文相关度，另计算未覆盖段的相似度增量。每轮打分为 0.46 × 词形与频次先验 + 0.31 × 全文相关度 + 0.38 × 覆盖增量 − 0.22 × 与已选词最大相似度。排除互相包含的词和相似度达到 0.90 的近义候选。目标 2–4 个，第三、四个词需通过更高先验门槛。候选不足时允许少于两个，不填充无意义词。
5. [Room v3 迁移与写入保护](DATABASE_SCHEMA.md)只保存有序标签与处理状态。模型不可用时按同一套候选和词面覆盖排序，后续索引任务可以重试。正文始终可搜索。普通查询做子串匹配，点标签或输入 #关键词 做完整标签匹配。相关便签只按共同标签排序，不持久化向量或关系图。

## 复现

使用 [独立测试包](TEST_REPORT.md) 和专用模拟器，打开飞行模式，运行以下测试。界面测试会清空测试包数据，勿对个人数据库运行。

~~~sh
adb shell am instrument -w -e screenshots true -e class com.memento.data.KeywordOfflineTest,com.memento.data.NoteDatabaseAndroidTest,com.memento.app.MementoUiFlowTest com.memento.app.papercheck.test/androidx.test.runner.AndroidJUnitRunner
adb logcat -d -s KeywordBench:I
~~~

截图由测试调用 UiAutomation 捕获，在独立包私有目录 files 下生成。基准日志仅记录固定测试样本的序号、标签和耗时。正式应用不记录便签或标签。

## 验收结果

Android 16 / API 36、x86_64、720 × 1280 模拟器，独立包 com.memento.app.papercheck。开启飞行模式并核对目标包没有 INTERNET 权限。没有访问个人便签库。下表来自 [KeywordOfflineTest](../app/src/androidTest/java/com/memento/data/KeywordOfflineTest.kt) 同一轮运行，使用打包模型。录音参考文本取自项目 [FLEURS 清单](../app/src/androidTest/assets/phase8/manifest.json)（Conneau 等，2022，CC BY 4.0）。技术和多主题样本为验收构造文本。

| 样本 | 实际标签，按排序列出 | 提取耗时 |
| --- | --- | ---: |
| 用户截图中的短转写 | 无 | 1 ms |
| 语音识别的解码取舍 | 语音识别、速度与准确率、解码策略 | 112 ms |
| 周末露营计划 | 周末露营计划、帐篷 | 13 ms |
| 技术讨论与露营 | 速度与准确率、露营、语音识别、解码策略 | 23 ms |
| 喝茶开头，后文讨论露营防雨 | 露营、帐篷、防水布 | 15 ms |
| FLEURS zh_01 短句 | 无 | 0 ms |
| zh_05 组织资源与创造力 | 独创性、创造力 | 21 ms |
| zh_10 国家与语言 | 罗马尼亚语、基希讷乌、摩尔多瓦 | 12 ms |
| zh_23 极端天气 | 极端天气、龙卷风 | 21 ms |
| zh_17 物质组成 | 物质、原子 | 8 ms |

本轮模型初始化另耗 337 ms。首条长文 112 ms，其余七条长文为 8–23 ms。仅计提取，不含队列等待、数据库和渲染。两条短文均无标签，八条长文均返回 2–4 个不同标签。技术样本三个目标词全部命中，多主题样本覆盖两个主题。zh_05 的两个词意义接近，未覆盖组织资源，仍有改进空间。这组样本参与调试，不能推断总体准确率或真机耗时。

- 离线构建常规 Debug 和 Release 成功，Release 包中确认存在原有 BGE 模型和词表。Lint 为 0 个错误、4 个依赖升级提醒。
- JVM 125 项通过。覆盖短文跳过推理、超过单窗口的文末主题、相同向量去重、失败保存期间收到索引更新等。
- 模拟器 30 项通过，共 75.305 秒。含 1 项打包模型基准、13 项 Room 集成、9 项界面流程、6 项导航、1 项真实中文录音到转写、保存和搜索的回归。
- 在真实 SQLite 文件上分别走 1→2→3 和 2→3，核对历史标题、正文、时间、录音路径、时长及旧摘要。模拟过期内容、过期标题、重复结果和模型异常。降级索引能搜到「速度与准确率」，重试后状态正常。精确匹配排除部分词，相关便签排除自身，正文缩短或删除会清除关联。界面点击「语音识别」返回两个预期结果，并能打开相关便签。

## 界面实测

| 长便签和相关便签 | 点击标签后的筛选 | 短便签 |
| --- | --- | --- |
| ![长便签](screenshots/keywords-detail.png) | ![筛选](screenshots/keywords-filter.png) | ![短便签](screenshots/keywords-short.png) |
