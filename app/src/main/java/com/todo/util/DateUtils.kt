package com.todo.util

import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

object DateUtils {
    /**
     * 一天的起点：**凌晨 4 点**。
     *
     * 0:00–3:59 之间的一切都算作**前一天**（熬夜接着做事，不该在午夜被硬切成两天）。
     * 这里只改"哪一天"的判定，不改任何存储格式：数据库里仍然是 `yyyy-MM-dd`，
     * 于是所有按日期字符串比较的地方（统计窗口、清理阈值、历史列表）自动跟着一起变。
     */
    const val DAY_START_HOUR = 4

    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern(Constants.DATE_PATTERN)

    fun today(): String = logicalDate(LocalDateTime.now()).format(dateFormatter)

    fun daysAgo(days: Int): String {
        return logicalDate(LocalDateTime.now()).minusDays(days.toLong()).format(dateFormatter)
    }

    /** 某个日期往前 [days] 天。用于"以某一天为基准"的窗口计算，避免依赖"此刻"。 */
    fun daysBefore(dateStr: String, days: Int): String =
        LocalDate.parse(dateStr, dateFormatter).minusDays(days.toLong()).format(dateFormatter)

    /** 距离下一个"逻辑日"起点（下一个凌晨 4 点）还有多少毫秒。 */
    fun millisUntilNextDayStart(): Long {
        val now = LocalDateTime.now()
        val todayStart = now.toLocalDate().atTime(DAY_START_HOUR, 0)
        val next = if (todayStart.isAfter(now)) todayStart else todayStart.plusDays(1)
        return Duration.between(now, next).toMillis()
    }

    private fun logicalDate(now: LocalDateTime): LocalDate =
        if (now.hour < DAY_START_HOUR) now.toLocalDate().minusDays(1) else now.toLocalDate()

    /**
     * 「今日」卡片标题下面那行日期：`2026.11.7 周六`。
     *
     * 日期部分走 [formatDotDate]（点分隔、月/日不补零），后面跟周几 ——
     * 周几不随格式一起改：它是这一行里唯一"看一眼就知道星期几"的信息。
     */
    fun formatDisplayDate(dateStr: String): String {
        return "${formatDotDate(dateStr)} ${getChineseDayOfWeek(dateStr)}"
    }

    /**
     * 点分格式的日期：`2026.11.7`，月/日**不补零**（`11.7` 而不是 `11.07`）。
     *
     * 按日常写日期的习惯，补零反而像机器格式。界面上的日期**只此一种写法**：
     * 「今日」标题下那行（后面再跟周几）、待办条目上的「截止 …」、添加 / 编辑面板里那颗日期按钮、
     * 历史页每天那张卡片的标题。
     */
    fun formatDotDate(dateStr: String): String {
        val date = LocalDate.parse(dateStr, dateFormatter)
        return "${date.year}.${date.monthValue}.${date.dayOfMonth}"
    }

    /**
     * 时间戳（毫秒，系统时区）→ 点分日期。
     *
     * 回收站按"删除时间"分组，那个时间是 `deletedAt` 的时间戳；分组标题也要和全站一样用点分写法
     * （`2026.11.28` 而不是 `2026年11月28日`），所以这里先把时间戳落到本地日期再交给 [formatDotDate]。
     */
    fun formatDotDate(timestamp: Long): String =
        formatDotDate(
            java.time.Instant.ofEpochMilli(timestamp)
                .atZone(java.time.ZoneId.systemDefault())
                .toLocalDate()
                .toString()
        )

    fun getChineseDayOfWeek(dateStr: String): String {
        val date = LocalDate.parse(dateStr, dateFormatter)
        return when (date.dayOfWeek) {
            DayOfWeek.MONDAY -> "周一"
            DayOfWeek.TUESDAY -> "周二"
            DayOfWeek.WEDNESDAY -> "周三"
            DayOfWeek.THURSDAY -> "周四"
            DayOfWeek.FRIDAY -> "周五"
            DayOfWeek.SATURDAY -> "周六"
            DayOfWeek.SUNDAY -> "周日"
        }
    }
}
