package com.todo.ui.screen.chart

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.todo.domain.model.DailyStats
import com.todo.domain.usecase.GetStatsUseCase
import com.todo.domain.usecase.GetWordCloudUseCase
import com.todo.util.CurrentDay
import com.todo.util.DateUtils
import com.todo.util.WordCloud
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class ChartViewModel @Inject constructor(
    private val getStatsUseCase: GetStatsUseCase,
    private val getWordCloudUseCase: GetWordCloudUseCase,
    private val currentDay: CurrentDay
) : ViewModel() {

    enum class ChartType {
        BAR,
        LINE
    }

    /**
     * [stats] 是**最近 30 天**的窗口（图表画它）；
     * [totalCompleted] 与 [fullCompletionDays] 则是**全部历史**的累计值，
     * 两者口径不同，改动时别把它们混到同一个列表上算。
     *
     * [wordCloud] 只看 `todos` 表里现存的已完成待办（**不含回收站**），见 [GetWordCloudUseCase]。
     * 三套口径各不相同，是刻意的。
     */
    data class UiState(
        val stats: List<DailyStats> = emptyList(),
        val hasData: Boolean = false,
        val averageRate: Int = 0,
        val totalCompleted: Int = 0,
        val consecutiveDays: Int = 0,
        val fullCompletionDays: Int = 0,
        val chartType: ChartType = ChartType.BAR,
        val wordCloud: List<WordCloud.Word> = emptyList(),
        val isLoading: Boolean = true
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    init {
        observeStats()
    }

    private fun observeStats() {
        viewModelScope.launch {
            // 与「当前逻辑日」合并：跨过凌晨 4 点时窗口与连续天数都要跟着重算。
            // 原先只在统计表发射时才算，于是统计页会一直画着昨天（待办页早已换到新的一天）。
            combine(
                getStatsUseCase(),
                currentDay.day,
                getWordCloudUseCase()
            ) { allStats, day, words -> Triple(allStats, day, words) }
                .collect { (allStats, day, words) ->
                    val statByDate = allStats.associateBy { it.date }

                    // 图表与平均完成率仍然只看最近 30 天（补空白天，柱子/折线才有连续横轴）
                    val windowDates = (CHART_WINDOW_DAYS - 1 downTo 0).map { DateUtils.daysBefore(day, it) }
                    val windowStats = windowDates.map { date ->
                        statByDate[date] ?: DailyStats(date = date, totalCount = 0, completedCount = 0)
                    }

                    // 平均完成率同样是**全历史**口径（与两个「累计」一致）：只对"当天真有待办"的日子取平均。
                    // 图表仍只看最近 30 天，两者窗口不同是刻意的
                    val validStats = allStats.filter { it.totalCount > 0 }
                    val averageRate = if (validStats.isEmpty()) {
                        0
                    } else {
                        (validStats.map { it.completionRate }.average() * 100).toInt()
                    }

                    // 两个「累计」是历史总量，不受 30 天窗口限制
                    val totalCompleted = allStats.sumOf { it.completedCount }
                    val fullCompletionDays = allStats.count { it.isFullyCompleted }
                    val consecutiveDays = calculateConsecutiveFullCompletionDays(allStats, day)

                    _uiState.update {
                        it.copy(
                            stats = windowStats,
                            // "有没有数据"看的是**窗口内有没有一天真的有待办**，而不是"有没有统计行"：
                            // 空白天也会写出一行 totalCount = 0 的统计（例如今天一条都没加），
                            // 按"有没有行"判断会画出一张全空的图表，而不是「暂无统计数据」
                            hasData = windowStats.any { stats -> stats.totalCount > 0 },
                            averageRate = averageRate.coerceIn(0, 100),
                            totalCompleted = totalCompleted,
                            consecutiveDays = consecutiveDays,
                            fullCompletionDays = fullCompletionDays,
                            wordCloud = words,
                            isLoading = false
                        )
                    }
                }
        }
    }

    /** 回到前台时对时（定时器在进程被冻结时不会推进）。 */
    fun refreshDay() {
        currentDay.refresh()
    }

    fun toggleChartType() {
        _uiState.update {
            it.copy(
                chartType = if (it.chartType == ChartType.BAR) ChartType.LINE else ChartType.BAR
            )
        }
    }

    /**
     * 连续几天"全部完成"，从今天往回数。
     *
     * **今天还没开始算账**（今天一条待办都没加，统计里没有这一行、或行里 totalCount = 0）时从昨天起算：
     * 否则每天凌晨刚过、用户还没添加待办的那段时间里，这里会显示 0 天，把昨天为止的连续记录抹掉。
     * 只看**今天**这一个例外：昨天也是空的就真的断了（休息一天不算连续，这一条与图表、
     * 「累计全部完成」的口径一致）。
     */
    private fun calculateConsecutiveFullCompletionDays(stats: List<DailyStats>, today: String): Int {
        if (stats.isEmpty()) return 0
        val byDate = stats.associateBy { it.date }

        var offset = 0
        val todayStats = byDate[today]
        if (todayStats == null || todayStats.totalCount == 0) {
            offset = 1
        }

        var count = 0
        while (true) {
            val date = DateUtils.daysBefore(today, offset)
            val day = byDate[date] ?: break
            if (!day.isFullyCompleted) break
            count++
            offset++
        }
        return count
    }

    private companion object {
        /** 图表只画最近 30 天；两个「累计」不走这个窗口。 */
        const val CHART_WINDOW_DAYS = 30
    }
}
