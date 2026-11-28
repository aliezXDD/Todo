package com.todo.ui.screen.chart.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.todo.ui.component.GlassCard
import com.todo.ui.theme.Neumorph
import com.todo.util.WordCloud
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 词云卡片：一张**铺满整块卡片**的词云（不是一行行居中的标签）。
 *
 * 排布是经典的"由中心向外螺旋找空位"：
 * 1. 词按出现次数从多到少排序，字号也随之从大到小（次数最多的那个最显眼）；
 * 2. 每个词沿椭圆螺旋（跟着卡片宽高比走）找第一个**不与已放下的词重叠**的位置；
 * 3. 找不到就把这个词缩小 18% 再试，最多试三档；还放不下就丢掉它 ——
 *    所以词多的时候它会自己"挤满"整块区域，而不会溢出卡片或把卡片撑高。
 *
 * 配色是**同一个色相的深浅变化**：以主题主色为基准，往白色偏一点、往卡片底色偏一点，
 * 生成一组同族色。大词用最饱和的那档，小词在几档之间轮换 —— 深浅交替，但整块看起来还是一个颜色。
 *
 * 卡片高度固定为 **16:9**（跟着宽度走）：词云需要的是横向的"铺开面积"，
 * 太高只会让词都挤在中间一条带上，四周全是空的。
 */
@Composable
fun WordCloudCard(
    words: List<WordCloud.Word>,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.onSurface.luminance() > 0.7f
    val baseColor = MaterialTheme.colorScheme.primary
    val palette = remember(baseColor, isDark) {
        buildPalette(baseColor, Neumorph.surface(isDark))
    }
    val template = MaterialTheme.typography.titleMedium
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    GlassCard(
        // 16:9：高度跟着宽度走，词云要的是横向铺开的面积（详见类注释）
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f),
        // 四周留一点边：词云贴到卡片圆角上会被裁掉，也显得挤
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val widthPx = constraints.maxWidth.toFloat()
            val heightPx = constraints.maxHeight.toFloat()
            // 尺寸/词表变了才重排：词云是纯静态布局，不该每帧重算
            val placed = remember(words, widthPx, heightPx, density, palette) {
                layoutCloud(
                    words = words,
                    widthPx = widthPx,
                    heightPx = heightPx,
                    density = density,
                    measurer = measurer,
                    template = template,
                    palette = palette,
                    gapPx = with(density) { 4.dp.toPx() }
                )
            }
            Canvas(modifier = Modifier.fillMaxSize()) {
                placed.forEach { item ->
                    drawText(textLayoutResult = item.layout, topLeft = Offset(item.x, item.y))
                }
            }
        }
    }
}

/** 画布上已经定好位的一个词。 */
private data class PlacedWord(
    val layout: TextLayoutResult,
    val x: Float,
    val y: Float
)

/**
 * 同色系的深浅组：以主色为基准，往白色和卡片底色两个方向各走几档。
 *
 * 往白色偏 = 更亮；往卡片底色偏 = 更沉。两者都不离开主色的色相，
 * 所以整块词云看起来仍是"一个颜色"，只是深浅不同。
 */
private fun buildPalette(base: Color, surface: Color): List<Color> = listOf(
    base,
    lerp(base, Color.White, 0.18f),
    lerp(base, Color.White, 0.34f),
    lerp(base, surface, 0.24f),
    lerp(base, Color.White, 0.50f),
    lerp(base, surface, 0.42f)
)

/** 最大号的词大约占卡片高度的这个比例（跟着卡片高度走，换屏/换字号都是同一个观感）。 */
private const val MaxWordHeightFraction = 0.20f

/** 最小字号；比这还小的词不如不画。 */
private val MinWordSp = 11.sp

/** 放不下时每一档缩小的比例，以及最多试几档。 */
private const val ShrinkPerAttempt = 0.82f
private const val MaxAttempts = 3

/**
 * 把词一个个放进 [widthPx] × [heightPx] 的矩形里，返回每个词的位置。
 *
 * 放不下就缩小重试，仍放不下就跳过 —— "词太多"时词云会自己变密变少，而不会溢出这张卡片。
 */
private fun layoutCloud(
    words: List<WordCloud.Word>,
    widthPx: Float,
    heightPx: Float,
    density: Density,
    measurer: TextMeasurer,
    template: TextStyle,
    palette: List<Color>,
    gapPx: Float
): List<PlacedWord> {
    if (words.isEmpty() || widthPx <= 1f || heightPx <= 1f) return emptyList()

    // 最大字号：约卡片高的 20%，同时不超过卡片宽度的三分之一（免得一个长词把整块挤满）。
    // toSp() 负责把 px 换算成 sp（含系统字体缩放），再除以 1.15 抵掉行高带来的额外高度
    val maxSp = with(density) {
        minOf(heightPx * MaxWordHeightFraction, widthPx / 3.2f).toDp().toSp().value
    } / 1.15f

    val placed = ArrayList<PlacedWord>(words.size)
    val occupied = ArrayList<Rect>(words.size)
    val count = words.size

    words.forEachIndexed { index, word ->
        val rank = if (count > 1) index.toFloat() / (count - 1) else 0f
        // 名次越靠前越大，且衰减比线性更急：头两个词明显突出，其余迅速变小
        var sizeSp = (MinWordSp.value + (maxSp - MinWordSp.value) * (1f - rank).pow(1.8f))
            .coerceAtLeast(MinWordSp.value)

        var attempt = 0
        while (attempt < MaxAttempts) {
            val style = template.copy(
                fontSize = sizeSp.sp,
                fontWeight = when {
                    index < 2 -> FontWeight.SemiBold
                    index < 8 -> FontWeight.Medium
                    else -> FontWeight.Normal
                },
                color = palette[index % palette.size]
            )
            val layout = measurer.measure(text = word.text, style = style, softWrap = false)
            val w = layout.size.width.toFloat()
            val h = layout.size.height.toFloat()
            val spot = findSpot(w, h, widthPx, heightPx, occupied, seed = index * 47)
            if (spot != null) {
                placed += PlacedWord(layout = layout, x = spot.x, y = spot.y)
                occupied += Rect(
                    left = spot.x - gapPx,
                    top = spot.y - gapPx,
                    right = spot.x + w + gapPx,
                    bottom = spot.y + h + gapPx
                )
                attempt = MaxAttempts // 放下就结束这个词
            } else {
                sizeSp *= ShrinkPerAttempt
                attempt++
                if (sizeSp < MinWordSp.value) attempt = MaxAttempts
            }
        }
    }
    return placed
}

/**
 * 从中心开始的螺旋找空位。
 *
 * 半径按 `sqrt(step / steps)` 从 0 长到 1，再**按卡片的宽高各自归一化**：
 * 也就是说候选点分布在一个"内切于整块卡片的椭圆"上，横着长就横向铺、竖着长就竖向铺，
 * 密度在全区域是均匀的（面积均匀 → 词先占满中间，再往四周的缝里塞）。
 *
 * 越过边界的候选点直接跳过（不夹到边上），否则词会全挤在四条边上。
 */
private const val SpiralSteps = 2500

private fun findSpot(
    wordWidth: Float,
    wordHeight: Float,
    maxWidth: Float,
    maxHeight: Float,
    occupied: List<Rect>,
    seed: Int
): Offset? {
    val centerX = maxWidth / 2f
    val centerY = maxHeight / 2f
    val startAngle = (seed % 360) * (Math.PI.toFloat() / 180f)

    repeat(SpiralSteps) { step ->
        val angle = startAngle + step * 0.32f
        // 0 → 1 的归一化半径；乘上半个卡片宽/高，椭圆自然内切于卡片
        val spread = sqrt(step.toFloat() / SpiralSteps)
        val x = centerX + spread * cos(angle) * centerX - wordWidth / 2f
        val y = centerY + spread * sin(angle) * centerY - wordHeight / 2f
        if (x >= 0f && y >= 0f && x + wordWidth <= maxWidth && y + wordHeight <= maxHeight) {
            val candidate = Rect(x, y, x + wordWidth, y + wordHeight)
            if (occupied.none { it.overlaps(candidate) }) {
                return Offset(x, y)
            }
        }
    }
    return null
}
