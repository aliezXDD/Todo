package com.todo.data.repository

import com.todo.data.local.dao.PresetDao
import com.todo.data.local.entity.PresetEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PresetRepository @Inject constructor(
    private val presetDao: PresetDao
) {
    fun getAllPresets(): Flow<List<PresetEntity>> =
        presetDao.getAllPresets().distinctUntilChanged()

    suspend fun insert(preset: PresetEntity): Long = presetDao.insert(preset)

    suspend fun update(preset: PresetEntity) = presetDao.update(preset)

    suspend fun deleteByIds(ids: List<Long>) = presetDao.deleteByIds(ids)

    /** 导出用的一次性快照。 */
    suspend fun getAllPresetsOnce(): List<PresetEntity> = presetDao.getAllPresetsOnce()

    /**
     * 导入：整表替换（先清空再写入）。
     *
     * 调用方负责把它放进数据库事务里，见 `ImportBackupUseCase` —— 清空与写入之间不能被界面看到。
     */
    suspend fun replaceAll(presets: List<PresetEntity>) {
        presetDao.deleteAll()
        presetDao.insertAll(presets)
    }
}
