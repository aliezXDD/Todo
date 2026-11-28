package com.todo.domain.usecase

import com.todo.data.repository.TodoRepository
import com.todo.util.WordCloud
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * 已完成待办的词云（"哪些词最常做"）。
 *
 * 只统计 `todos` 表里现存的已完成待办 —— **不算回收站**。
 *
 * 早先的版本把回收站里"原本已完成"的条目也算进来，想覆盖更早的那批数据；结果是一个语义问题：
 * 用户主动删掉的待办，本该"删了就没了"，却还会在词云里继续出现最多 30 天（等于删不干净）。
 * 用户能看见的只有今日清单和历史，词云也应该只反映这两处看得见的东西。
 *
 * 因此可见范围由 [com.todo.util.Constants.TODO_RETENTION_DAYS] 决定：待办被清理进回收站之后，
 * 它的词也随之消失。切词规则全在 [WordCloud]（见那边的类注释）。
 */
class GetWordCloudUseCase @Inject constructor(
    private val todoRepository: TodoRepository
) {
    operator fun invoke(limit: Int = WordCloud.MaxWords): Flow<List<WordCloud.Word>> =
        todoRepository.getCompletedContents()
            .map { texts -> WordCloud.topWords(texts, limit) }
}
