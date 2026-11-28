package com.todo.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "recycle_bin",
    indices = [Index(value = ["deletedAt"])]
)
data class RecycleBinEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalDate: String,
    val content: String,
    val wasCompleted: Boolean,
    val deletedAt: Long = System.currentTimeMillis(),
    /**
     * 这条待办原来的**截止日期**（`yyyy-MM-dd`，可空）。
     *
     * 以前回收站只留内容 / 原日期 / 完成状态，于是"设过截止日期"的待办一旦删掉再还原，
     * 期限就永久丢了（还原回来变成一条普通待办）。从 DB v3 起把它一起存下来。
     *
     * 老数据没有这一列（迁移后是 NULL），行为与以前一致。
     */
    val dueDate: String? = null
)
