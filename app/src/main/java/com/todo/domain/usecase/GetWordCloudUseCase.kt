package com.todo.domain.usecase

import com.todo.data.repository.RecycleBinRepository
import com.todo.data.repository.TodoRepository
import com.todo.util.WordCloud
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/**
 * 已完成待办的词云（"哪些词最常做"）。
 *
 * 两处来源合并，为的是尽量接近"**所有**已完成待办"：
 *
 * - `todos` 表里 `isCompleted = 1` 的（还没做过期清理的，即最近若干个保留日内的）；
 * - `recycle_bin` 里 `wasCompleted = 1` 的（已经做过期清理、但回收站还留着内容的更早那一批）。
 *
 * 两处**不会重复**：待办先存在于 `todos`，被清理时整行搬进回收站并从这里删掉，任一时刻只可能在一处。
 * 再早的（回收站也清掉了）确实取不到了 —— 那时文本已经从数据库里消失，没有别的来源。
 *
 * 这里只负责合并 + 交给 [WordCloud] 统计，切词规则全在那边（见 `WordCloud` 的类注释）。
 */
class GetWordCloudUseCase @Inject constructor(
    private val todoRepository: TodoRepository,
    private val recycleBinRepository: RecycleBinRepository
) {
    operator fun invoke(limit: Int = WordCloud.MaxWords): Flow<List<WordCloud.Word>> =
        combine(
            todoRepository.getCompletedContents(),
            recycleBinRepository.getCompletedContents()
        ) { completed, recycled -> completed + recycled }
            .map { texts -> WordCloud.topWords(texts, limit) }
}
