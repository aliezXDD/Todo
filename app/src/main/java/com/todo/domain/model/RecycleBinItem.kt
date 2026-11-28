package com.todo.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class RecycleBinItem(
    val id: Long,
    val originalDate: String,
    val content: String,
    val wasCompleted: Boolean,
    val deletedAt: Long,
    /** 删除时的截止日期；null = 当时没有截止日期（含 v2 之前的老数据）。 */
    val dueDate: String? = null
)
