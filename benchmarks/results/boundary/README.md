# 3.7 秒滑窗拼接实验

实验基线为 `834bc67`，使用 API 36 x86_64 模拟器、SenseVoice-Small Q8 和原有 Silero 人声检测。所有 Kotlin 改动均在 androidTest 中。正常录音、存储、编辑和导出路径保持原样。

## 结论

**建议先保留实验分支。** 预览改善明显，最终正文的改善集中在同一组录音。四轮共 1193 次非最终、非首字预览事件中，接缝左右为相同汉字的次数从 108 次降到 8 次。这个计数包含正常重复，不能当作重复错误率。保存后的正文没有发现减少的重复词，实际变化为找回三个被裁掉的字。

| 开头静音 | 预览接缝同字 | 中文删除数 | 中文 CER | 标点 F1 | 句界 F1 | 拼接及渲染 P95 毫秒 |
|---|---:|---:|---:|---:|---:|---:|
| [0 ms](result-0.json) | 29 → 2 | 6 → 5 | 2.77% → 2.66% | 80.50% → 80.50% | 89.86% → 89.86% | 0.684 → 0.810 |
| [340 ms](result-340.json) | 27 → 0 | 6 → 5 | 3.10% → 2.99% | 75.50% → 75.50% | 81.82% → 81.82% | 0.517 → 0.507 |
| [680 ms](result-680.json) | 27 → 3 | 9 → 8 | 4.10% → 3.99% | 75.17% → 76.51% | 88.57% → 88.57% | 0.477 → 0.424 |
| [160 ms 额外验证](result-160.json) | 25 → 3 | 5 → 5 | 3.22% → 3.22% | 74.51% → 74.51% | 83.58% → 83.58% | 0.404 → 0.505 |

合计中文删除数从 26 降到 23，替换 79、插入 14 均未变。以四轮 3608 个参考汉字计，CER 从 3.30% 降至 3.22%。不同起点下的基线差异远大于这次正文增益。额外验证只改善了预览，还需新说话人、连续长录音和 ARM64 复测。正式版仍使用原拼接器。

### 逐条复核

- 原始起点的 `long` 第 25 秒，单窗只有一个「年」，旧预览「已经成年|年的孩子」变为「已经成年|的孩子」。旧版最终保存时就已消除这个重复。
- 最终变化均在 `heldout`。原始起点第 48 秒的「食」在切点前 20 ms，前窗同一位置是「势」，两个窗口都有「掠」与「者」。候选采用当前窗已识别的「食」，保留「掠食者」。340 ms 轮恢复「顶级」的「级」，模型的「掠势者」仍错。680 ms 轮恢复「香港的美景」的「景」。
- 早期宽松规则在 680 ms 轮还会接受「杜娃儿」的「儿」和「可以先介绍」的「先」。前窗缺乏相同位置的发射，收紧条件后两处都回退。额外 160 ms 轮在定下规则后评分，正文与基线完全一致。
- 四轮 `spoken` 最终都保留「你你」「很好很好」，数字和英文字母序列与对照相同。仍可见「一|一个」「两|两年」等预览重字、模型原有的「基因变有有」和英文子词重复「progressgress」。数字相关汉字采用保守策略。不能通过全局删除相邻同字解决这些问题。

## 方法

1. 使用[上次标点实验](../punctuation/README.md)的 9 组真实录音，分别在开头增加 0、340、680 ms 静音，最后以 160 ms 做额外验证。同一句话会跨越不同的 1 秒步长切点。每轮只推理一次，记录 CTC 解码后的 token ID 和 60 ms 帧号。额外静音会影响模型与人声检测，**只在同一轮内比较新旧算法**。
2. [模拟器对照](../../../app/src/androidTest/java/com/memento/performance/BoundaryReplayTest.kt)按模型词表重建窗口，逐窗核对单窗原文、正式拼接器的拼接结果及确认长度。初次首字预览不参与提交。实验只读当前及历史窗口，额外断言已确认前缀不能被后续结果改写。
3. [实验拼接器](../../../app/src/androidTest/java/com/memento/performance/BoundaryExperiment.kt)使用最后一个已确认的汉字定位，在新窗切点附近查找同一 token，要求时间漂移不超过约两个 CTC 帧，且至少一个相邻 token 的编号和时间也相符。只有唯一匹配时才允许左右移动一个汉字。连续同字须有独立发射的证据。数字、英文、标点不参与切点移动。向前找回被裁掉的字时，前窗必须有同一时间位置的输出。如果前后识别的字不同，还要求时间偏差不超过约一帧，并核对再后一个 token。证据不足时回到原先的时间切分和提交去重。
4. 预览与确认复用同一分界，停止时保留上次切点的位置。预览按原始 SentencePiece 标记渲染，防止数字和英文缩写在接缝处多出空格。只维护已确认 token 和一个窗口的待定部分，不增加音频缓存或二次模型推理。

## 评分口径

- [评分脚本](../../boundary.py)记录接缝两侧恰好是同一汉字的预览次数，包含真实口吃、词语重复及模型本来就输出的重字。只统计非最终、非首字预览的事件。结果中的竖线标出确认文本与待定文本的分界。漏字和错字另按最终正文的参考文本计算。
- 每轮 8 组 FLEURS 共 902 个参考汉字，沿用上次的逐字对齐规则。中文数词转阿拉伯数字也会计入汉字删除。另 1 组 SEAME 中英混说只检查预览、真实重复及最终文本变化。四轮共用同一批声音，不能视为四套独立样本。
- 耗时是模拟器 Debug 进程内按顺序执行对照、试验两段 Kotlin 拼接与渲染的单次计时，包含静音和停止事件。排除模型推理、日志、数据库及实际 UI 绘制。没有测量真机性能或端到端延迟。

## 复现

按照[前次实验](../punctuation/README.md)编译并安装当前分支的独立 `.papercheck` 应用和测试包。在仓库根目录使用 PowerShell 7.4 以上版本运行以下命令。每次生成输入后立即对照，再开始下一轮。输出写入本地临时目录。

```powershell
$serial = 'emulator-5556'
$runner = 'com.memento.app.papercheck.test/androidx.test.runner.AndroidJUnitRunner'
$out = '.tmp/boundary'
New-Item -ItemType Directory -Force -Path $out | Out-Null
foreach ($ms in 0,340,680,160) {
    $log = adb -s $serial shell am instrument -w -e window 3700 -e leadMs $ms -e class com.memento.performance.PunctuationReplayTest $runner
    if (!($log -match 'OK \(1 test')) { throw ($log -join ' ') }
    adb -s $serial exec-out run-as com.memento.app.papercheck cat files/punctuation-3700.jsonl > "$out/source-$ms.jsonl"
    if ($LASTEXITCODE) { throw 'Missing capture' }
    $log = adb -s $serial shell am instrument -w -e boundary yes -e class com.memento.performance.BoundaryReplayTest $runner
    if (!($log -match 'OK \(2 tests')) { throw ($log -join ' ') }
    adb -s $serial exec-out run-as com.memento.app.papercheck cat files/boundary.jsonl > "$out/trial-$ms.jsonl"
    if ($LASTEXITCODE) { throw 'Missing comparison' }
    python benchmarks/boundary.py "$out/source-$ms.jsonl" "$out/trial-$ms.jsonl" "$out/result-$ms.json"
    if ($LASTEXITCODE) { throw 'Scoring failed' }
}
python -m unittest discover -s benchmarks -p 'test_*.py'
```
