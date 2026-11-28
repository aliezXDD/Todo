package com.todo.domain.usecase

import androidx.room.withTransaction
import com.todo.data.local.AppDatabase
import com.todo.data.local.datastore.NotePreferences
import com.todo.data.local.entity.DailyStatsEntity
import com.todo.data.local.entity.PresetEntity
import com.todo.data.repository.PresetRepository
import com.todo.data.repository.StatsRepository
import com.todo.domain.model.BackupData
import com.todo.util.DateUtils
import javax.inject.Inject

/**
 * 按 [BackupData] **覆盖**本机数据。
 *
 * 三条规则：
 *
 * 1. **只覆盖文件里真的有的那几段**（某段为 null 就不动它）—— 半个备份不会清空别的数据；
 * 2. 预设与完成统计在**同一个事务**里整表替换：清空与写入之间不能被界面看见（否则列表会闪一下空态）；
 * 3. 备注在事务外写入（它在 DataStore 里，与 Room 无关），同样只在文件里有时才写。
 *
 * 导入的预设**丢掉原 id**（一律以 0 交给 Room 自增）：旧 id 可能与本机现有记录撞车，
 * 而列表顺序靠 `createdAt` 决定，id 换掉不影响界面上看到的先后。
 *
 * 完成统计是"每天一行、以日期为主键"，写入即覆盖同一天；跨天归档只补缺不重算，
 * 所以导进来的历史数字不会被随后的归档抹掉（见 `ArchiveUseCase`）。
 *
 * 只有**今天**那一行例外：导入完立刻用本机今天的真实清单重算一次。备份里的"今天"是导出那台设备
 * 上的数字，与本机今天的清单不一定对得上；不重算的话，统计页今天那根柱子和今天的待办列表会互相矛盾
 * （要等下一次勾选或跨天才自愈）。
 */
class ImportBackupUseCase @Inject constructor(
    private val presetRepository: PresetRepository,
    private val statsRepository: StatsRepository,
    private val notePreferences: NotePreferences,
    private val refreshDailyStats: RefreshDailyStatsUseCase,
    private val database: AppDatabase
) {
    suspend operator fun invoke(data: BackupData) {
        database.withTransaction {
            data.presets?.let { presets ->
                presetRepository.replaceAll(
                    presets.map { preset ->
                        PresetEntity(content = preset.content, createdAt = preset.createdAt)
                    }
                )
            }
            data.dailyStats?.let { stats ->
                statsRepository.replaceAll(
                    stats.map { day ->
                        DailyStatsEntity(
                            date = day.date,
                            totalCount = day.totalCount,
                            completedCount = day.completedCount
                        )
                    }
                )
            }
        }
        // 今天那一行用本机的清单重算（见类注释末尾）；事务外做，读的是已经提交的数据
        if (data.dailyStats != null) {
            refreshDailyStats(DateUtils.today())
        }
        data.note?.let { note -> notePreferences.setContent(note) }
    }
}
