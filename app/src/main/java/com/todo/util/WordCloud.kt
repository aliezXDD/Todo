package com.todo.util

import androidx.compose.runtime.Immutable

/**
 * 词云：把"已完成待办"的文本切成词、数出现次数，取最高频的若干个。
 *
 * 只做两件事，刻意保持简单（不引入分词库、不建索引）：
 *
 * 1. **切分**：汉字按 [WordCloudDictionary] 做正向最大匹配（最长优先），英文按字母串切；
 *    数字、标点、emoji 一律当分隔符 —— "背 20 个单词"因此切成「单词」而不是把 20 也收进来。
 * 2. **兜底**：一段汉字里一个词表词都没命中时，**整段当一个词**（长度 2~[MaxSegmentLength]）。
 *    词表不是白名单，用户自己写的短句（"交房租""给妈妈打电话"）也能进词云。
 *
 * 排序：次数降序、同次数按字典序（保证同一批数据每次渲染顺序一致，不会来回跳）。
 * 次数 ≥ [MinCount] 的词不足 [MaxWords] 时，放宽到 1 次补齐 —— 否则刚开始记待办的头几天
 * 整个词云会是空的。
 */
object WordCloud {

    /** 一个词与它出现的次数。 */
    @Immutable
    data class Word(val text: String, val count: Int)

    /**
     * 词云最多取几个词。
     *
     * 取 24 而不是十来个：词云卡片是**按"铺满整块"排的**（见 WordCloudCard），
     * 大词只占中间一小块，四周要靠小词把空隙填满才像一张词云；词太少时会留下一大片空白。
     * 真正的数量上限还有一道保险——排不下的小词会被直接丢掉。
     */
    const val MaxWords = 24

    /** 进词云的"够格"次数：出现两次及以上才算高频。 */
    const val MinCount = 2

    /** 兜底成"一整段一个词"时的最大长度：再长就不像一个词，宁可丢掉。 */
    private const val MaxSegmentLength = 6

    /**
     * 统计 [texts] 里的高频词，最多 [limit] 个。
     *
     * 输入是**每条待办一条文本**；同一条待办里同一个词出现两次就算两次（不去重）。
     */
    fun topWords(texts: List<String>, limit: Int = MaxWords): List<Word> {
        if (texts.isEmpty() || limit <= 0) return emptyList()

        val counts = HashMap<String, Int>()
        texts.forEach { text ->
            tokenize(text).forEach { token ->
                counts[token] = (counts[token] ?: 0) + 1
            }
        }
        if (counts.isEmpty()) return emptyList()

        val sorted = counts.entries.sortedWith(
            compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }
        )
        // "够格"的词（次数 ≥ [MinCount]）已经占满 [limit] 时只取它们 —— 数据多起来以后，
        // 只出现一次的词会把词云铺成一片噪声；不够填满时退回"按次数取前 N"，刚开始记待办
        // 的头几天也不会出现一个空词云
        val frequent = sorted.filter { it.value >= MinCount }
        val chosen = if (frequent.size >= limit) frequent else sorted
        return chosen.take(limit).map { Word(text = it.key, count = it.value) }
    }

    /** 单条文本 → 词序列（已在里面丢掉停用词、单字、数字）。 */
    fun tokenize(text: String): List<String> {
        val tokens = ArrayList<String>()
        val length = text.length
        var index = 0
        while (index < length) {
            val char = text[index]
            when {
                char.isCjk() -> {
                    var end = index
                    while (end < length && text[end].isCjk()) end++
                    tokens += matchCjk(text.substring(index, end))
                    index = end
                }

                char.isLetter() -> {
                    // 英文：整串字母算一个词（统一小写），只有 2 个字母以上才收
                    var end = index
                    while (end < length && text[end].isLetter() && !text[end].isCjk()) end++
                    val word = text.substring(index, end).lowercase()
                    if (word.length >= 2 && word !in LatinStopWords) tokens += word
                    index = end
                }

                // 数字、标点、符号、emoji 都是分隔符
                else -> index++
            }
        }
        // 停用词在这里统一丢掉：词表命中的、以及下面"整段兜底"出来的都要过这一道 ——
        // "遛狗 20 分钟"里的「分钟」不在词表里，是靠兜底整段进来的，只拦词表匹配拦不住它
        return tokens.filter { it !in WordCloudDictionary.stopWords }
    }

    /**
     * 一段连续汉字 → 词列表（正向最大匹配，最长优先）。
     *
     * 匹配不到时**只前进一个字**继续试：这样"背单词"在 `背单词` 未收录、`单词` 已收录时仍能切出「单词」，
     * 而不是把整段当成一个词。整段一个词都没命中时再退回"整段一个词"（见类注释第 2 点）。
     */
    private fun matchCjk(segment: String): List<String> {
        val tokens = ArrayList<String>()
        var matched = 0
        var index = 0
        while (index < segment.length) {
            val maxLength = minOf(WordCloudDictionary.maxLength, segment.length - index)
            var length = maxLength
            var found: String? = null
            while (length >= 2) {
                val candidate = segment.substring(index, index + length)
                if (candidate in WordCloudDictionary.all) {
                    found = candidate
                    break
                }
                length--
            }
            if (found == null) {
                index++
            } else {
                tokens += found
                matched++
                index += found.length
            }
        }
        if (matched == 0 && segment.length in 2..MaxSegmentLength) {
            return listOf(segment)
        }
        return tokens
    }

    private fun Char.isCjk(): Boolean =
        this in '\u4E00'..'\u9FFF' || this in '\u3400'..'\u4DBF'

    /**
     * 英文停用词：只挡掉真正没有信息量的虚词。
     *
     * 刻意**不**把 buy / call / read 这类动词算进来 —— 英文待办里它们正是词干本身。
     */
    private val LatinStopWords = setOf(
        "the", "a", "an", "and", "or", "of", "to", "in", "on", "at", "for", "with",
        "is", "are", "was", "were", "be", "been", "am", "do", "does", "did",
        "this", "that", "these", "those", "it", "its", "my", "me", "i", "you", "we", "they",
        "then", "just", "please", "some", "any"
    )
}
