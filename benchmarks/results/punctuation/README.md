# SenseVoice 长文本标点与漏字实验

基线为 `24469de`。**保留 3.7 秒滑窗。** 延长滑窗使正文错误增多。自然语段只提供标点时，整体标点 F1 提高 3.14 个百分点，但录音内部的 4 个真实句界仍然全部漏掉，还出现「化学。品」。目前证据不足以让它自动改写便签。本项标点实验未进入应用。录音页后来启用的[滑窗接缝校正](../boundary/README.md)只影响实时预览。

## 模拟器对照

Android 16 / API 36，x86_64，Debug。每种方案一次完整回放，百分比按字或标点汇总。CER 越低越好。

| 方案 | 标点 F1 | 句界 F1 | 片内标点 F1 | 片内句界 F1 | 逗号 F1 | 中文 CER | 替换 / 删除 / 插入 |
|---|---:|---:|---:|---:|---:|---:|---:|
| 3.7 秒 | 80.50 | 89.86 | 70.21 | 0 | 77.33 | 2.77 | 16 / 6 / 3 |
| 7.5 秒 | 78.71 | 89.86 | 66.67 | 0 | 73.24 | 3.44 | 20 / 7 / 4 |
| 15 秒 | 78.98 | 91.43 | 65.93 | 0 | 72.22 | 3.55 | 22 / 6 / 4 |
| 自然语段 ≤15 秒 | 83.13 | 88.61 | 71.43 | 18.18 | 80.00 | 3.33 | 20 / 5 / 5 |

| 方案 | 首字 ms | 实时组音频末尾至保存 ms | 停止至保存中位 / 最大 ms | 峰值 RSS MiB | 留存 PCM 最长秒数 | 计算 RTF |
|---|---:|---:|---:|---:|---:|---:|
| 3.7 秒 | 2244 | 301 | 6 / 298 | 1388.0 | 4.689 | 0.2708 |
| 7.5 秒 | 1671 | 1069 | 8 / 863 | 1407.4 | 8.489 | 0.5192 |
| 15 秒 | 1393 | 3690 | 8 / 1445 | 1462.2 | 15.989 | 0.5999 |
| 自然语段 ≤15 秒 | 7608 | 331 | 3 / 2038 | 1492.6 | 11.360 | 0.1140 |

- 每组首条 `paced` 按原速喂入 20.88 秒。首字从已初始化的引擎开始接收音频计到首次返回字母、汉字或数字，包含首段静音与首次推理。三种滑窗首个有效结果都来自第 1 秒的窗口，单次测量受缓存、调度和负载影响，不能据此推断长窗能加速首字。
- 实时组末尾延迟包含积压。停止至保存从最后一次喂入返回后开始，覆盖最终解码和 `NoteAutoSaver.finish` 写入独立 Room 库，统计全部 9 组。其余 8 组加速喂入。没有麦克风、UI、周期草稿写入和录音文件收尾。RTF 为喂入处理及最终解码耗时之和除以音频时长，排除等待、日志和数据库写入。
- RSS 取测试进程的 VmHWM，包含模型、原生库和测试开销。PCM 统计实际留存的样本数，滑窗上界为窗长加一个步长。自然语段固定分配 240000 个 Float 样本，实测最长 11.36 秒，未覆盖连续无停顿触发硬切的场景。

校正回放时间戳记录后，另跑了一次 3.7 秒基线。9 组录音的 307 条事件完全一致，首字 1566 ms，实时组末尾至保存 429 ms，停止至保存中位 6 ms、最大 426 ms，峰值 RSS 1333.1 MiB，计算 RTF 0.3865。表中使用第一轮数据。两次计时差异也说明模拟器单轮性能仅适合排查风险。

## 逐窗定位

[3.7 秒记录](emulator/3700.jsonl)、[7.5 秒记录](emulator/7500.jsonl)、[15 秒记录](emulator/15000.jsonl)、[自然语段记录](emulator/natural.jsonl)和[逐组评分](emulator/summary.json)可交叉检查。

| 录音与位置 | 观测 | 判断 |
|---|---|---|
| `long` 25 秒，3.7 秒窗 | 单窗「已经成年的孩子」，拼接预览「已经成年年的孩子」，26 秒恢复 | 已确认部分与最新尾部重复显示。临时重复不能当作最终多字 |
| `heldout` 30 秒，3.7 秒窗 | 单窗已有「基因变有有两」，参考为「基因变异有两」 | 模型端已错，直接删掉一个「有」仍会漏「异」 |
| `paced` 15 至 16 秒，3.7 秒窗 | 「冷战随即开始。」的句号尚未确认，下一窗变成「随即开始具体说来据说。」 | 新窗撤回旧标点。相同录音将外加间隔从 120 ms 增到 1200 ms，基线标点 F1 从 92.31 升至 100 |
| `paced` 16 至 17 秒，7.5 秒窗 | 前窗「开始。说据说」，后窗恢复「开始。具体说来」，此时「开始说」已确认，最终漏「具体」 | 模型的暂时漏字被提交边界固定。延长窗口仍会发生 |
| `spoken` 真实口语 | 参考中的「你 你介绍先」「很好 很好」在基线保留。英文 travel 在 7.5 秒窗变为 tral | 不能靠相邻相同就删除，也不能用长窗覆盖英文 |

`SenseVoiceDecoder` 按 CTC 合并连续同 ID，空白帧可分隔重复词。`SenseVoiceTranscriptAssembler` 在滑动阶段按前窗末尾减 700 ms 确认，提交时对相同 token 有 200 ms 漂移容差，临时结果只按时间裁切。同字紧邻且恰跨提交边界仍可能误删。JVM 样例分别覆盖跨窗重发、同窗「你你好」和跨边界「识别识别率」。未获得用户例句的录音，逗号移动只做文本测试。

## 双阶段离线验证

固定 3.7 秒正文，将相同音频的另一份最终转写用作标点提示。只在汉字间处理标点，保留空白、数字、英文大小写和其他正文字符。正反向编辑距离对齐必须一致，两侧各两个汉字组成的锚点必须唯一且完全相同。歧义位置、连续中文数字内部跳过。快照已编辑、任一文本超过 512 字符或编辑距离超过较短正文的 20% 时整段回退。参考答案不参与修正，脚本不连接数据库。

| 提示来源 | 标点 F1 | 句界 F1 | 片内标点 F1 | 片内句界 F1 | 中文 CER |
|---|---:|---:|---:|---:|---:|
| 7.5 秒 | 80.00 | 89.86 | 68.89 | 0 | 2.77 |
| 15 秒 | 80.77 | 91.43 | 68.89 | 0 | 2.77 |
| 自然语段 | 83.64 | 90.67 | 72.16 | 0 | 2.77 |

自然语段提示使正确标点从 64 增到 69，其中 3 个新增命中来自片尾。片内正确标点从 33 增到 35，同时增加了错误句界。比如 `mixed` 的「被测化学。品」和「制作。指示剂」，文本对齐正确也无法保证断句合理。双阶段只验证了文本效果，尚无并行运行的首字、保存延迟或内存测量。下一步需要有人工标点的连续长录音和多次真机实测，再判断是否值得做后台修正。

## 数据与复现

[回放清单](../../../app/src/androidTest/assets/punctuation.json)顺序固定，9 组共 299.562 秒，每组 20.88 到 59.46 秒。30 条不同的 [FLEURS 中文测试录音](../../../app/src/androidTest/assets/phase8/manifest.json)（Conneau 等，2022，CC BY 4.0）按清单使用 34 次。组间有重复，不能当作独立样本。保留原速与原有静音，片间再补 0 至 1200 ms。包含较快的 zh_05（7.26 秒 38 字）、并列长句、同段重复、数字、缩写和专名。另用 4 条 [SEAME 中英混说录音](../../../app/src/androidTest/assets/phase9/manifest.json)（Lyu 等，2010）检查口语重复与混说，缺少标点金标，仅计入性能与定性分析。拼接录音无法替代持续数分钟的单人发言。

- [Android 回放](../../../app/src/androidTest/java/com/memento/performance/PunctuationReplayTest.kt)仅允许独立调试包运行，使用现有离线 SenseVoice-Small Q8、自动语言、ITN 和 Silero。每次最多读取 320 个 16 kHz 单声道样本。滑窗使用实际 `SenseVoiceStreamingEngine` 和 `AsrEngineConfig`，步长 1 秒，首窗预览 640 ms。自然语段持续运行相同的 `SpeechGate`，最后一个有声帧后静音达到 480 ms 或累计达到 15 秒时解码，无重叠、无预览。只写评测文本和指标，不采集或导出音频。
- JSONL 每行一组。`events` 中 `at` 是喂入样本数，`start/end` 是解码区间，`frames` 是相对起点的 60 ms token 帧号，`raw` 是单窗 CTC 解码文本，`joined` 是当时拼接文本，`confirmed` 是确认部分的 UTF-16 长度。静音或结尾未解码时没有 raw。初跑后校正了 `spoken` 末块不足 20 ms 导致的非整秒喂入偏差，按引擎整秒时刻恢复滑窗区间及 preview 标志，保留实际 at、全部文本、帧号和耗时。
- [评分](../../punctuation.py)按 NFKC、小写后的字母和数字做最小编辑对齐，标点锚定前一个对齐字符，替换仍能对齐，插入记作无匹配。七类标点「，。！？；：、」逐类精确匹配，忽略小数点等，句界只看「。！？」位置。81 个金标标点、38 个句界，片内指标排除 34 个片尾。中文 CER 对 902 个参考汉字单独对齐，数字规范化如「二十」转「20」会计为中文删除，英文错误不计入该项。
- [ARM64 部分结果](arm64-partial/summary.json)来自切换到模拟器前的 V2352A，API 34。3.7 秒与自然语段的标点 F1 分别为 79.25、83.13，句界 F1 为 89.86、88.61，中文 CER 为 2.66、3.33。后台进程曾长时间暂停，原始日志保留计时字段，汇总排除性能数据。未完成其余两组真机回放，不与模拟器合并。

在仓库根目录使用 Python 3.10 以上版本即可离线复算已有结果。

```powershell
python -m unittest discover -s benchmarks -p test_punctuation.py -v
python benchmarks/punctuation.py benchmarks/results/punctuation/emulator
python benchmarks/punctuation.py benchmarks/results/punctuation/arm64-partial --quality-only
```

重新采集需要已准备好本地模型、Gradle 缓存和 Android SDK 的环境。下面使用 PowerShell 7.4 以上版本，并将序列号指定为独立测试模拟器。

```powershell
$serial = 'emulator-5556'
$out = '.tmp/punctuation-replay'
New-Item -ItemType Directory -Force -Path $out | Out-Null
.\gradlew.bat --offline -I scripts/isolated-tests.gradle :app:assembleDebug :app:assembleDebugAndroidTest
if ($LASTEXITCODE) { throw 'Build failed' }
$apk = 'app/build/outputs/apk'
foreach ($variant in 'debug','androidTest/debug') {
    $id = (Get-Content -Raw "$apk/$variant/output-metadata.json" | ConvertFrom-Json).applicationId
    if ($id -notin 'com.memento.app.papercheck','com.memento.app.papercheck.test') { throw $id }
}
adb -s $serial install -r "$apk/debug/app-debug.apk"
if ($LASTEXITCODE) { throw 'App install failed' }
adb -s $serial install -r "$apk/androidTest/debug/app-debug-androidTest.apk"
if ($LASTEXITCODE) { throw 'Test install failed' }
foreach ($mode in '3700','natural','7500','15000') {
    $log = adb -s $serial shell am instrument -w -e window $mode -e class com.memento.performance.PunctuationReplayTest com.memento.app.papercheck.test/androidx.test.runner.AndroidJUnitRunner
    if (!($log -match 'OK \(1 test')) { throw ($log -join ' ') }
    adb -s $serial exec-out run-as com.memento.app.papercheck cat "files/punctuation-$mode.jsonl" > "$out/$mode.jsonl"
    if ($LASTEXITCODE) { throw $mode }
}
python benchmarks/punctuation.py $out
```
