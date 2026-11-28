package com.todo.domain.model

import androidx.compose.runtime.Immutable

/**
 * 导出 / 导入的数据包（JSON 文件在内存里的表示）。
 *
 * 三段数据彼此独立：**为 null 表示"文件里没有这一段"**，导入时那一段保持原样不动。
 * 这样"只备份预设"这类不完整的数据包也不会把别的数据清空 —— 覆盖只发生在文件里真的有的那几段上。
 *
 * [schema] 是数据结构版本，只增不改语义：读到的版本比当前高时应当拒绝导入（那份文件用了更新的字段）。
 */
@Immutable
data class BackupData(
    val schema: Int = CURRENT_SCHEMA,
    /** 导出时间（ISO-8601，仅用于展示/排查，导入时不使用）。 */
    val exportedAt: String? = null,
    /** 导出时的应用版本号（同上，仅作参考）。 */
    val versionName: String? = null,
    val presets: List<BackupPreset>? = null,
    val dailyStats: List<BackupDailyStats>? = null,
    /** 备注全文；null = 文件里没有备注这一段。空串是合法的（"备注被清空过"）。 */
    val note: String? = null
) {
    companion object {
        const val CURRENT_SCHEMA = 1

        /** JSON 里的应用标识，用来挡住"随便选了个别的 json"这种情况。 */
        const val APP_ID = "todo"
    }
}

/** 一条预设。[createdAt] 保留原来的先后顺序（列表按它倒序）。 */
@Immutable
data class BackupPreset(
    val content: String,
    val createdAt: Long
)

/** 一天的完成统计。 */
@Immutable
data class BackupDailyStats(
    val date: String,
    val totalCount: Int,
    val completedCount: Int
)
