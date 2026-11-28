package com.todo.domain.usecase

import androidx.room.withTransaction
import com.todo.data.local.AppDatabase
import com.todo.data.local.entity.TodoEntity
import com.todo.data.repository.RecycleBinRepository
import com.todo.data.repository.TodoRepository
import com.todo.domain.model.RecycleBinItem
import com.todo.domain.model.isDeferred
import com.todo.util.Constants
import com.todo.util.DateUtils
import javax.inject.Inject

/**
 * 把回收站里的条目还原成待办。
 *
 * **归属日**（这条待办算在哪一天）：
 * - 原日期还在保留期内 → 还原回原日期（于是它又出现在往日记录里）；
 * - 原日期已经超出保留期 → 直接归到**今天**。否则还原完立刻会被下一次清理再搬回回收站，
 *   等于"还原"这个动作没作用。这种情况的数量由返回值告诉界面，好提示用户一声。
 *
 * **截止日期**（v3 起回收站会把它一起存下来）：还原时要重新满足 `isDeferred` 的口径，
 * 也就是"未完成 + 有截止日期"的待办，它的归属日必须等于截止日：
 * - 已完成：截止日期原样保留（完成过的待办，归属日是完成那天，与截止日本来就可以不同）；
 * - 未完成、期限还没到：还原成**预留**（归属日放回截止日），与删除前的语义一致；
 * - 未完成、期限就是这一天：普通待办，归属日 = 截止日；
 * - 未完成、期限早就过了：期限已经没有意义，还原成那一天的一条普通待办（截止日期清空）。
 *
 * 返回 **被改到今天的条数**（0 表示全部还原回原日期）。
 */
class RestoreRecycleBinUseCase @Inject constructor(
    private val todoRepository: TodoRepository,
    private val recycleBinRepository: RecycleBinRepository,
    private val refreshDailyStats: RefreshDailyStatsUseCase,
    private val database: AppDatabase
) {
    suspend operator fun invoke(items: List<RecycleBinItem>): Int {
        if (items.isEmpty()) return 0

        val today = DateUtils.today()
        // 与清理阈值同一个数：比它更早的待办一旦还原就会被下一次清理再搬回去，所以直接归到今天
        val cutoff = DateUtils.daysAgo(Constants.TODO_RETENTION_DAYS)

        val orderedItems = items
            .sortedWith(compareBy<RecycleBinItem> { it.originalDate }.thenBy { it.deletedAt }.thenBy { it.id })

        // 每一条最终落在哪一天、带不带截止日期（见类注释里的四条规则）
        val plans = orderedItems.map { item -> planOf(item, today, cutoff) }
        // 只有"真正计入某一天"的才需要重算统计：还原成预留的那些不占任何一天
        val restoreDates = orderedItems.indices
            .filterNot { index -> isDeferred(plans[index].dueDate, orderedItems[index].wasCompleted, today) }
            .map { index -> plans[index].date }
            .distinct()

        database.withTransaction {
            orderedItems.forEachIndexed { index, item ->
                // 取号与插入同一个事务（嵌套在外层事务内）：按还原顺序追加到该日末尾。
                // sortOrder 传 0 只是占位，真值由 DAO 在事务里算出来覆盖
                todoRepository.insertAtEnd(
                    TodoEntity(
                        content = item.content,
                        isCompleted = item.wasCompleted,
                        date = plans[index].date,
                        sortOrder = 0,
                        dueDate = plans[index].dueDate
                    )
                )
            }

            recycleBinRepository.deleteByIds(orderedItems.map { it.id })
        }
        refreshDailyStats(restoreDates)

        return orderedItems.count { it.originalDate < cutoff }
    }

    /** 一条回收站条目 → 还原后落在哪一天、带不带截止日期。 */
    private fun planOf(item: RecycleBinItem, today: String, cutoff: String): Plan {
        val base = if (item.originalDate < cutoff) today else item.originalDate
        val due = item.dueDate
        return when {
            // 完成过的待办：日期 = 完成那天，截止日期只是原来的期限，两者本来就可以不同
            item.wasCompleted || due == null -> Plan(base, due)
            // 未完成且期限还没到：还原成预留，归属日放回截止日（与 isDeferred 的口径一致）
            due > base -> Plan(due, due)
            // 未完成、期限就是这一天：普通待办
            due == base -> Plan(base, due)
            // 未完成、期限早就过了：期限不再有意义，按这一天的普通待办还原
            else -> Plan(base, null)
        }
    }

    private data class Plan(val date: String, val dueDate: String?)
}
