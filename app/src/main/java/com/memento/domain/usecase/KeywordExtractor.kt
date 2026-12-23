package com.memento.domain.usecase

import java.text.BreakIterator
import java.util.Locale
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/** BGE supplies unit vectors. Without an encoder the same candidates use lexical coverage only. */
internal class KeywordExtractor(private val encode: ((String) -> FloatArray)? = null) {
    private class Candidate(val text: String) {
        val locations = mutableSetOf<Int>()
        var mentions = 0
        var quality = 0.0
        val prior get() = quality + 0.08 * (maxOf(mentions, locations.size) - 1).coerceAtMost(3)
    }

    suspend fun extract(content: String): List<String> {
        if (!NoteTitleGenerator.isLong(content)) return emptyList()
        val context = currentCoroutineContext()
        val spans = mutableListOf<String>()
        val pool = linkedMapOf<String, Candidate>()
        val words = BreakIterator.getWordInstance(Locale.CHINESE)
        for (line in segments(content)) {
            context.ensureActive()
            spans.add(line)
            fun offer(term: String, weight: Double) {
                if (term.length !in 2..18 || term in stop || term.all(Char::isDigit) || term.all { it == term.first() }) return
                // A grammatical slot or a platform word boundary alone does not prove nounhood.
                // Apply the same rejection rules before counting repetitions or scoring any source.
                if (fragment.containsMatchIn(term) || speech.containsMatchIn(term)) return
                val entry = pool.getOrPut(term.lowercase(Locale.ROOT)) { Candidate(term) }
                entry.locations.add(spans.lastIndex)
                entry.quality = maxOf(entry.quality, weight)
            }
            // Consume both metrics together for candidate generation. The unmodified line
            // still goes to BGE, but the first metric can no longer stick to the topic.
            val unpaired = pair.replace(line) { match ->
                val (_, a, b) = match.groupValues
                if (a == b) a else {
                    offer(a + "与" + b, 1.12)
                    " "
                }
            }
            for (match in latin.findAll(line)) {
                val upper = match.value.uppercase(Locale.ROOT)
                val term = if (upper in acronyms) upper else match.value
                if (term.lowercase(Locale.ROOT) !in englishStop && (term.length >= 4 || term.any(Char::isUpperCase))) {
                    offer(term, if (term.any(Char::isUpperCase)) 0.91 else 0.56)
                }
            }
            for (match in han.findAll(unpaired)) {
                val phrase = match.value
                for (term in vocabulary) if (phrase.contains(term)) offer(term, 0.98)
                // Retain proper names around possessive and copular constructions even if
                // the platform word breaker splits an unfamiliar name into single characters.
                for (match in nounSlot.findAll(phrase)) {
                    val name = match.groupValues[1].ifEmpty { match.groupValues[2] }
                    if (!connectors.containsMatchIn(name) && !predicate.containsMatchIn(name)) offer(name, 0.85)
                }
                for (part in phrase.splitToSequence(connectors)) {
                    if (part.length < 2) continue
                    // Use whole noun groups only. Never truncate a long clause into a label.
                    val nominal = (part.length in 3..8 && endings.any(part::endsWith)) ||
                        (part.length in 3..5 && part.last() in "力性语率学费局馆院")
                    if (nominal) offer(part, 1.0)
                    words.setText(part)
                    var left = words.first()
                    var right = words.next()
                    while (right != BreakIterator.DONE) {
                        val token = part.substring(left, right)
                        if (token.length in 2..6 && token !in endings) {
                            val quality = when {
                                token.length >= 3 -> 0.66
                                token == part -> 0.60
                                else -> 0.48
                            }
                            offer(token, quality)
                            pool[token]?.let { it.mentions++ }
                        }
                        left = right
                        right = words.next()
                    }
                }
            }
        }
        val ranked = pool.values.filter { it.quality >= 0.55 || it.locations.size >= 2 || it.mentions > 1 }
            .sortedByDescending { it.prior }
        if (ranked.isEmpty()) return emptyList()
        // Reserve slots for later sections before enforcing the inference budget.
        val sections = minOf(8, spans.size)
        val representatives = ranked.flatMap { item ->
            item.locations.map { (it.toLong() * sections / spans.size) to item }
        }.distinctBy { it.first }.map { it.second }
        val candidates = (representatives + ranked).distinct().take(20)
        val vectors = mutableMapOf<Candidate, FloatArray>()
        val similarities = candidates.associateWith { FloatArray(spans.size) }
        if (encode != null) {
            for (item in candidates) {
                context.ensureActive()
                vectors[item] = encode(item.text)
            }
        }
        for ((i, span) in spans.withIndex()) {
            context.ensureActive()
            val vector = encode?.invoke(span)
            for (item in candidates) {
                similarities.getValue(item)[i] = if (vector != null) dot(vector, vectors.getValue(item))
                    else if (i in item.locations) 1f else 0f
            }
        }
        val selected = mutableListOf<Candidate>()
        val covered = FloatArray(spans.size)
        val total = spans.sumOf { it.length }.toDouble()
        repeat(4) {
            var best: Candidate? = null
            var bestScore = Double.NEGATIVE_INFINITY
            for (item in candidates) {
                if (selected.any { it.text.contains(item.text, true) || item.text.contains(it.text, true) }) continue
                val redundant = if (encode == null) 0f else selected.maxOfOrNull {
                    dot(vectors.getValue(item), vectors.getValue(it))
                } ?: 0f
                if (redundant >= 0.90f) continue
                val scores = similarities.getValue(item)
                // Length-weighted full-text relevance plus marginal coverage of distinct sentences.
                val relevance = scores.indices.sumOf { scores[it].toDouble() * spans[it].length } / total
                val gain = scores.indices.sumOf { (scores[it] - covered[it]).coerceAtLeast(0f).toDouble() } / spans.size
                val score = 0.46 * item.prior + 0.31 * relevance + 0.38 * gain - 0.22 * redundant
                // Avoid filling spare slots with single weak tokens, even when BGE
                // finds them similar to the sentence that contains them.
                val minimum = if (selected.size < 2) 0.56 else 0.78
                if (score > bestScore && item.prior >= minimum) {
                    best = item
                    bestScore = score
                }
            }
            val winner = best ?: return selected.map { it.text }
            selected.add(winner)
            val scores = similarities.getValue(winner)
            for (i in covered.indices) covered[i] = maxOf(covered[i], scores[i])
        }
        return selected.map { it.text }
    }

    // Prefer punctuation; keep a bounded token budget even in unpunctuated transcripts.
    private fun segments(content: String) = sequence {
        for (sentence in content.splitToSequence(boundary)) {
            val line = sentence.trim()
            var start = 0
            while (start < line.length) {
                var end = (start + 120).coerceAtMost(line.length)
                if (end < line.length) {
                    val comma = line.lastIndexOfAny(charArrayOf('，', ',', '、', ' '), end - 1)
                    if (comma >= start + 60) end = comma + 1
                    if (line[end - 1].isHighSurrogate()) end--
                }
                yield(line.substring(start, end))
                start = end
            }
        }
    }

    private fun dot(a: FloatArray, b: FloatArray): Float {
        var sum = 0f
        for (i in a.indices) sum += a[i] * b[i]
        return sum
    }

    private companion object {
        val boundary = Regex("[。！？!?；;\\n]+|\\.(?=\\s|$)")
        val han = Regex("\\p{IsHan}+")
        val latin = Regex("[a-zA-Z][a-zA-Z0-9-]*")
        val acronyms = "ASR TTS VAD NLP LLM AI API CPU GPU RAM UI UX SDK OCR SQL HTTP HTTPS URL JSON PDF".split(" ").toSet()
        val englishStop = "the this that with have will from your when about into just then should there they what would very".split(" ").toSet()
        val nounSlot = Regex("(?:^|是|属于|称为)([\\p{IsHan}]{3,6})(?=的|是|属于)|(?:是|属于)([\\p{IsHan}]{3,6})$")
        val connectors = Regex("在于|取决于|依赖于|基于|用于|源于|属于|针对|例如|比如|我们|然后|就是|立刻|输出|需要|比较|准备|讨论|记录|考虑|优化|提高|降低|测试|检查|安排好|[一两三四五六七八九十几]+[种个次]|今天|明天|下周|关于|可以|如果|因为|所以|一下|以及|[的是在把有想让去和与及或了要也都就再用做来先对将给从为到]")
        val fragment = Regex("^(?:于|由|当|被|每|当时|嗯|呃|啊|这个|那个|自己|好像|更|很|不|但|还|会|能|我|你|他|她|它|这|那|最|多|得|按|开|说|该|请|等|看|没)|[着过吗呢吧呀啊啦快慢么里中]$")
        val predicate = Regex("^(?:解决|采用|进行|提供|实现|处理|应该|开始|尝试|完成|带来|根据|通过|希望|可能|决定|选择)")
        val speech = Regex(
            "比如|例如|举例|也就是说|换句话|就是说|难以|无法|容易|必须|才能|确实|其实|当然|" +
                "[我你他她它们谁]说|[这那每几某整本上下一两三四五六七八九十]+[个段句话篇条次种]|" +
                "^(?:如果|只是|即使|虽然|因为|所以|那么|通过|怎样|如何|能否|是否|正在|刚才)|" +
                "(?:句话|段话|这么说|那样说|说完|说过|说到|看来|认为|觉得|带来|层面|方面)$",
        )
        val stop = "比如 例如 难以 无法 处理 说完 听到 判断 内容 句子 整句 全文 整段 核心 关键 上层 层面 方面 传统 结合 通常 矛盾 平衡 现在 感觉 时候 东西 可能 问题 情况 这样 怎么 什么 事情 里面 一些 其实 结果 知道 一个 这个 那个 一下 到底 突然 比较 完了 一起 告诉 出来 容易 选择 试试 适合 好的 最后 或者 立刻 说话 好像 下次 不错 只有 不能 重新 大家 完成 所有 前往 发生 有效 使用 部分 没有 另外 自己 原来 得到 发现 其中 确认 记得 觉得 主要 真的 还是 一直 已经 继续 保持 非常 之后 之前 应该".split(" ").toSet()
        val endings = "策略 识别 模型 算法 方案 管理 预算 计划 安排 设计 性能 速度 准确率 延迟 系统 数据库 开发 训练 会议 项目 流程 设备 费用 报告 清单 体验 需求 风险 模式 方法 工具 版本 服务 分析 旅行 路线 保护 课程 活动 装备 技术 研究 支出 采购 维护 迁移 天气 语言".split(" ")
        val vocabulary = "语言模型 大模型 上下文 输入法 语音识别 离线识别 贪心解码 束搜索 首字延迟 准确率 采样率 麦克风 录音权限 数据库 关键词 隐私保护 人工智能 机器学习 用户界面 会议纪要 需求分析 项目进度 招聘 面试 露营 帐篷 睡袋 营地 天气 交通 住宿 酒店 机票 车票 预算 行程 摄影 跑步 游泳 睡眠 饮食 阅读 体检 复诊".split(" ")
        const val METRICS = "准确率|速度|性能|质量|成本|效率|延迟|召回率|精度|功耗|隐私|安全|稳定性|价格"
        val pair = Regex("($METRICS)\\s*(?:和|与|及|、)\\s*($METRICS)")
    }
}
