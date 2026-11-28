package com.todo.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.todo.data.local.entity.PresetEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PresetDao {
    @Query("SELECT * FROM presets ORDER BY createdAt DESC")
    fun getAllPresets(): Flow<List<PresetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(preset: PresetEntity): Long

    @Update
    suspend fun update(preset: PresetEntity)

    @Query("DELETE FROM presets WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    /** 一次性快照（导出用；界面上的列表走 [getAllPresets] 的 Flow）。 */
    @Query("SELECT * FROM presets ORDER BY createdAt DESC")
    suspend fun getAllPresetsOnce(): List<PresetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(presets: List<PresetEntity>)

    /** 导入时整体替换：先清空再写入（调用方负责放在同一个事务里）。 */
    @Query("DELETE FROM presets")
    suspend fun deleteAll()
}
