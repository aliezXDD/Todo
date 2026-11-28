package com.todo.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.todo.data.local.entity.RecycleBinEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RecycleBinDao {
    @Query("SELECT * FROM recycle_bin ORDER BY deletedAt DESC")
    fun getAll(): Flow<List<RecycleBinEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: RecycleBinEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<RecycleBinEntity>)

    @Query("DELETE FROM recycle_bin WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

    @Query("DELETE FROM recycle_bin WHERE deletedAt < :cutoffTimestamp")
    suspend fun deleteOlderThan(cutoffTimestamp: Long)

    /**
     * 回收站里"原本已完成"的那些待办内容（供词云统计用）。
     *
     * 词云要覆盖"所有已完成待办"，而做过期的待办会被清理进回收站 —— 只读 `todos` 表的话，
     * 更早那一批就统计不到了。回收站里的条目还留着内容，因此这里一并计入。
     */
    @Query("SELECT content FROM recycle_bin WHERE wasCompleted = 1")
    fun getCompletedContents(): Flow<List<String>>
}
