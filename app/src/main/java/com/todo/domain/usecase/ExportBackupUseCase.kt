package com.todo.domain.usecase

import com.todo.data.local.datastore.NotePreferences
import com.todo.data.repository.PresetRepository
import com.todo.data.repository.StatsRepository
import com.todo.domain.model.BackupDailyStats
import com.todo.domain.model.BackupData
import com.todo.domain.model.BackupPreset
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * 把"预设 + 完成统计 + 备注"整成一个可导出的 [BackupData]。
 *
 * 三样都用**一次性快照**（`*Once()` 查询）而不是 Flow：导出是一次性的动作，
 * 拿一份彼此一致的快照比逐段订阅再拼更稳。
 *
 * 待办本身与回收站**不在**备份范围内：它们是每天滚动的过程数据，而这三样是想带走/迁移的东西。
 */
class ExportBackupUseCase @Inject constructor(
    private val presetRepository: PresetRepository,
    private val statsRepository: StatsRepository,
    private val notePreferences: NotePreferences
) {
    suspend operator fun invoke(versionName: String?): BackupData {
        val presets = presetRepository.getAllPresetsOnce().map { entity ->
            BackupPreset(content = entity.content, createdAt = entity.createdAt)
        }
        val stats = statsRepository.getAllStatsOnce().map { entity ->
            BackupDailyStats(
                date = entity.date,
                totalCount = entity.totalCount,
                completedCount = entity.completedCount
            )
        }
        val note = notePreferences.contentFlow.first()
        return BackupData(
            exportedAt = OffsetDateTime.now().format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            versionName = versionName,
            presets = presets,
            dailyStats = stats,
            note = note
        )
    }
}
