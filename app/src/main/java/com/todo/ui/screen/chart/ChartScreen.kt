package com.todo.ui.screen.chart

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todo.domain.model.DailyStats
import com.todo.ui.component.EmptyState
import com.todo.ui.component.GlassCard
import com.todo.ui.component.GlassTopBar
import com.todo.ui.component.LoadingState
import com.todo.ui.component.neumorphOverlay
import com.todo.ui.screen.chart.component.WordCloudCard
import com.todo.ui.theme.NeumorphShapes
import com.todo.ui.theme.RateHigh
import com.todo.ui.theme.RateLow
import com.todo.ui.theme.RateMid

@Composable
fun ChartScreen(
    onBack: () -> Unit,
    viewModel: ChartViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // 回到前台时对时：跨过凌晨 4 点后窗口与连续天数要跟着换绑（进程被冻结时定时器不会走）
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshDay()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
    ) {
        GlassTopBar(
            title = "完成统计",
            navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
            // 与回收站/往日记录同理：吸顶栏抬到内容之上，它的阴影才不会被下方卡片的不透明填充硬切
            modifier = Modifier.neumorphOverlay(),
            onNavigationClick = onBack,
            overlayBelowContent = true,
            actions = {
                // 与顶栏同形（默认 TextButton 是胶囊水波纹）
                TextButton(
                    onClick = viewModel::toggleChartType,
                    shape = RoundedCornerShape(NeumorphShapes.Corner)
                ) {
                    Text(if (uiState.chartType == ChartViewModel.ChartType.BAR) "折线图" else "柱状图")
                }
            }
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                // 这一页的内容是"图表 264dp + 词云 16:9 + 2×2 卡片"，加起来在一屏偏矮的机器上放不下
                //（360×800dp 这种 21:9 视口就会超）。原先是固定 `padding(bottom = 84.dp)` 的普通 Column：
                // 超出的那部分直接被屏幕底边切掉，而且**没有滚动**，用户没有任何办法把最后一行卡片拿上来。
                // 现在改成可滚动，内容再高也只是往下滑一屏。
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                // 底部让出系统导航栏：三键 / 手势 / 各家 ROM 的高度都不同，写死 dp 必错
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ChartCardHeight)
            ) {
                if (uiState.isLoading) {
                    LoadingState(modifier = Modifier.fillMaxSize())
                } else if (!uiState.hasData) {
                    EmptyState(text = "暂无统计数据", modifier = Modifier.fillMaxSize())
                } else {
                    StatsChart(
                        stats = uiState.stats,
                        chartType = uiState.chartType,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // 词云：一张横向铺开的卡片（16:9，高度跟着宽度走），直接落在图表下方。
            // 一个词都没有（还没有任何已完成待办）时整张卡片不出现 —— 空卡片里放一句说明文字
            // 比不放更碍眼，而"统计页"本身已经用 2×2 那张网格说明了数据口径
            if (uiState.wordCloud.isNotEmpty()) {
                Spacer(modifier = Modifier.height(StatGridGutter))
                WordCloudCard(words = uiState.wordCloud)
            }

            Spacer(modifier = Modifier.height(StatGridGutter))

            StatGrid {
                StatRow {
                    StatCard("平均完成率", "${uiState.averageRate}%", Modifier.weight(1f))
                    StatCard("累计完成数", "${uiState.totalCompleted}", Modifier.weight(1f))
                }
                StatRow {
                    StatCard("连续全部完成", "${uiState.consecutiveDays} 天", Modifier.weight(1f))
                    StatCard("累计全部完成", "${uiState.fullCompletionDays} 天", Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 图表卡片的高度。
 *
 * 320dp → 264dp（v1.5.0 加词云时腾位置）→ 232dp：图上那一截留白本来就没有信息，
 * 再收一档下来，矮屏（360×800dp）上"图表 + 词云 + 四宫格"更容易一屏放下。
 * 232dp 是还能放下 5 条纵轴刻度（100%/75%/50%/25%/0%）且柱线不至于被压扁的下限附近。
 */
private val ChartCardHeight = 232.dp

/** 四宫格的唯一间距来源：列间距、行间距、与上方图表的间距都用它，排版节奏才是一致的。 */
private val StatGridGutter = 12.dp

/**
 * 2×2 统计网格。
 *
 * 两行用同一套间距，且每行高度取内部卡片的较大者（[IntrinsicSize.Min] + `fillMaxHeight`），
 * 因此四张卡等宽等高——即使系统字体放大到某个标签换行，两行也不会出现参差不齐的错位。
 */
@Composable
private fun StatGrid(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(StatGridGutter),
        content = content
    )
}

@Composable
private fun StatRow(content: @Composable RowScope.() -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(StatGridGutter),
        content = content
    )
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    modifier: Modifier = Modifier
) {
    GlassCard(
        // 卡片比默认紧凑一档（纵向 16→12、内部间距 8→6）；横向内边距保持 16，
        // 让卡内文字的左边缘与上方图表卡片的内容左边缘对齐。
        modifier = modifier.fillMaxHeight(),
        fillMaxHeight = true,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** 纵轴刻度文字。纵轴宽度由它们中最宽的一个实测决定，见 [StatsChart]。 */
private val YAxisLabelTexts = listOf("100%", "75%", "50%", "25%", "0%")

/** 纵轴刻度与绘图区之间的固定间隔。 */
private val AxisLabelGap = 8.dp

@Composable
private fun StatsChart(
    stats: List<DailyStats>,
    chartType: ChartViewModel.ChartType,
    modifier: Modifier = Modifier
) {
    val sorted = remember(stats) { stats.sortedBy { it.date } }
    // 折线用的取值：**当天一条待办都没有 = null**（那天没有"完成率"这个东西，折线要断开），
    // 与"有待办但一条没完成 = 0%"是两回事 —— 后者仍要画在 0% 上的点。
    // 柱状图不需要区分：0 条与 0% 都是零高度的柱子，看不出来
    val lineValues = remember(sorted) {
        sorted.map { daily ->
            if (daily.totalCount == 0) null else (daily.completionRate * 100f).coerceIn(0f, 100f)
        }
    }
    val values = remember(sorted) {
        sorted.map { (it.completionRate * 100f).coerceIn(0f, 100f) }
    }
    // 横轴标签的疏密：平常每 5 天一格 + 最后一天（约 7 个）。
    // 系统字体放大后（>1.15 倍）这一行塞不下 7 个，"11/16" 会被挤成"11/1"和"6"两行，
    // 于是改成每 10 天一格（约 4 个）——字号不动，只是少画几条刻度。
    val labelStride = if (LocalDensity.current.fontScale > 1.15f) 10 else 5
    val xLabels = remember(sorted, labelStride) {
        sorted.mapIndexedNotNull { index, daily ->
            if (index % labelStride == 0 || index == sorted.lastIndex) {
                val parts = daily.date.split("-")
                val month = parts.getOrNull(1)?.toIntOrNull()
                val day = parts.getOrNull(2)?.toIntOrNull()
                if (month != null && day != null) "$month/$day" else null
            } else {
                null
            }
        }
    }

    // 纵轴宽度按最宽刻度的**实际排版宽度**量出来，不再写死 32dp：
    // 写死的宽度在系统字体放大后会放不下 "100%"，把它折成两行。
    // 横轴标签行的起始内边距由同一个宽度推出（而不是另一个手写常数），
    // 所以横轴标签的左边缘永远贴着绘图区左边缘——两者不可能再对不上。
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val axisLabelStyle = MaterialTheme.typography.labelSmall
    val axisWidth = remember(textMeasurer, axisLabelStyle, density) {
        with(density) {
            YAxisLabelTexts.maxOf { label ->
                textMeasurer.measure(text = label, style = axisLabelStyle).size.width
            }.toDp()
        }
    }

    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            YAxisLabels(width = axisWidth)
            Spacer(modifier = Modifier.width(AxisLabelGap))
            when (chartType) {
                ChartViewModel.ChartType.BAR -> BarChart(values = values, modifier = Modifier.weight(1f))
                ChartViewModel.ChartType.LINE -> LineChart(values = lineValues, modifier = Modifier.weight(1f))
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = axisWidth + AxisLabelGap),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            xLabels.forEach { label ->
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center,
                    // 一行放不下时宁可被裁掉也不折行：折成两行的刻度会把整条横轴撑成锯齿
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun YAxisLabels(width: Dp) {
    Column(
        modifier = Modifier
            .width(width)
            .fillMaxHeight(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.End
    ) {
        YAxisLabelTexts.forEach { label ->
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

@Composable
private fun BarChart(
    values: List<Float>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxHeight(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        values.forEach { value ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .fillMaxHeight((value / 100f).coerceIn(0f, 1f))
                        .background(
                            color = valueToRateColor(value / 100f),
                            // 柱顶圆角与全局唯一圆角一致（窄柱会被自动收敛为半圆顶）
                            shape = RoundedCornerShape(
                                topStart = NeumorphShapes.Corner,
                                topEnd = NeumorphShapes.Corner
                            )
                        )
                )
            }
        }
    }
}

/**
 * 折线图。
 *
 * [values] 里的 `null` 表示**那天没有任何待办**：没有完成率这个东西，折线在那里断开
 *（前后两段各自连接，跨过空白日不连线、也不画点）。这与"有待办但一条没完成"不同 ——
 * 那是 0%，照常落在 0% 上。
 */
@Composable
private fun LineChart(
    values: List<Float?>,
    modifier: Modifier = Modifier
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)

    Canvas(modifier = modifier.fillMaxSize()) {
        if (values.isEmpty()) return@Canvas

        val height = size.height
        val width = size.width

        repeat(5) { index ->
            val y = height * (index / 4f)
            drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(width, y),
                strokeWidth = 1f
            )
        }

        val stepX = if (values.size > 1) width / (values.size - 1) else width
        // 每个点：null 表示这里断开（那天的 x 位置仍然占位，横轴因此始终是完整的 30 天）
        val points = values.mapIndexed { index, value ->
            value?.let {
                Offset(
                    x = index * stepX,
                    y = height - (it / 100f).coerceIn(0f, 1f) * height
                )
            }
        }

        // 按段绘制：遇到 null 就把当前这一段画完、丢掉，下一个有值的点重新 moveTo。
        // 只有单点的段不画线（moveTo 之后没有 lineTo 等于没有路径），但那个点本身照常画出来。
        var segment: Path? = null
        points.forEach { point ->
            if (point == null) {
                segment?.let { path ->
                    drawPath(
                        path = path,
                        color = lineColor,
                        style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
                segment = null
            } else if (segment == null) {
                segment = Path().apply { moveTo(point.x, point.y) }
            } else {
                segment?.lineTo(point.x, point.y)
            }
        }
        segment?.let { path ->
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        points.forEach { point ->
            if (point != null) {
                drawCircle(color = lineColor, radius = 5f, center = point)
            }
        }
    }
}

private fun valueToRateColor(rate: Float): Color {
    val clamped = rate.coerceIn(0f, 1f)
    // 数据语义色统一放在 Color.kt，不再散落在屏幕代码里
    return if (clamped < 0.5f) {
        lerp(RateLow, RateMid, clamped / 0.5f)
    } else {
        lerp(RateMid, RateHigh, (clamped - 0.5f) / 0.5f)
    }
}
