package com.todo.ui.screen.chart.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.todo.ui.component.GlassCard
import com.todo.util.WordCloud

/**
 * 词云卡片：按频次给字号与颜色分档的"高频词"。
 *
 * 三档而不是"连续缩放"：词数只有十来个，连续映射会让相邻两名差半个字号，看起来只是排版不齐；
 * 分三档时"哪些词最常做"一眼就能读出来。
 *
 * 配色沿用全站"只有一个强调色"的规则：前几名用主色，中间用正文色，其余用次要色 ——
 * 不引入任何新的语义色，因此深色/浅色都不需要额外的取色分支。
 *
 * 布局用 [FlowRow] 居中排列（而不是画成真正的"云"）：新拟态是方正、克制的语言，
 * 随机角度/随机位置那种云会与它冲突；居中的等距流式排布既像云、又干净。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WordCloudCard(
    words: List<WordCloud.Word>,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.fillMaxWidth(),
        // 与图表卡片横向对齐（16dp），纵向比图表紧一档
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(
                space = WordGap,
                alignment = Alignment.CenterHorizontally
            ),
            verticalArrangement = Arrangement.spacedBy(LineGap),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            words.forEachIndexed { index, word ->
                val tier = tierOf(index)
                Text(
                    text = word.text,
                    style = styleOf(tier),
                    color = when (tier) {
                        // 前几名：主色（全站唯一的强调色）
                        0 -> MaterialTheme.colorScheme.primary
                        // 中间：正文色，降低一档不抢眼
                        1 -> MaterialTheme.colorScheme.onSurface
                        // 其余：次要色
                        else -> MaterialTheme.colorScheme.secondary
                    }
                )
            }
        }
    }
}

/** 词与词之间的横向间隔。 */
private val WordGap = 14.dp

/** 行与行之间的纵向间隔。 */
private val LineGap = 6.dp

/** 前 3 名一档、4~7 名一档、其余一档（最多 12 个词，见 [WordCloud.MaxWords]）。 */
private fun tierOf(index: Int): Int = when {
    index < 3 -> 0
    index < 7 -> 1
    else -> 2
}

@Composable
private fun styleOf(tier: Int): TextStyle = when (tier) {
    0 -> MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp)
    1 -> MaterialTheme.typography.titleMedium
    else -> MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp)
}
