package com.todo.data.backup

import com.todo.domain.model.BackupDailyStats
import com.todo.domain.model.BackupData
import com.todo.domain.model.BackupPreset
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * 备份文件的 JSON 编解码（用 Android 自带的 `org.json`，不引入序列化库）。
 *
 * 格式刻意做得宽松、好读、可手改：
 * ```json
 * {
 *   "app": "todo",
 *   "schema": 1,
 *   "exportedAt": "2026-11-28T12:40:00+08:00",
 *   "versionName": "1.5.0",
 *   "presets": [{ "content": "写日报", "createdAt": 1760000000000 }],
 *   "dailyStats": [{ "date": "2026-11-27", "totalCount": 3, "completedCount": 2 }],
 *   "note": "……"
 * }
 * ```
 *
 * **读的时候一条坏记录不影响整份文件**：单条预设/统计解析失败就跳过那一条；
 * 但如果整份文件不是合法 JSON、应用标识不对、或 schema 版本过高，就直接抛出 [BackupFormatException]，
 * 由界面提示"这个文件不是本应用的备份"。
 */
object BackupCodec {

    class BackupFormatException(message: String) : Exception(message)

    private const val KEY_APP = "app"
    private const val KEY_SCHEMA = "schema"
    private const val KEY_EXPORTED_AT = "exportedAt"
    private const val KEY_VERSION_NAME = "versionName"
    private const val KEY_PRESETS = "presets"
    private const val KEY_DAILY_STATS = "dailyStats"
    private const val KEY_NOTE = "note"
    private const val KEY_CONTENT = "content"
    private const val KEY_CREATED_AT = "createdAt"
    private const val KEY_DATE = "date"
    private const val KEY_TOTAL = "totalCount"
    private const val KEY_COMPLETED = "completedCount"

    /** 日期必须是 `yyyy-MM-dd`（数据库里的存储格式，导入前先挡掉明显不对的行）。 */
    private val DatePattern = Regex("""\d{4}-\d{2}-\d{2}""")

    fun encode(data: BackupData): String {
        val root = JSONObject()
        root.put(KEY_APP, BackupData.APP_ID)
        root.put(KEY_SCHEMA, data.schema)
        data.exportedAt?.let { root.put(KEY_EXPORTED_AT, it) }
        data.versionName?.let { root.put(KEY_VERSION_NAME, it) }
        data.presets?.let { presets ->
            root.put(
                KEY_PRESETS,
                JSONArray().apply {
                    presets.forEach { preset ->
                        put(
                            JSONObject()
                                .put(KEY_CONTENT, preset.content)
                                .put(KEY_CREATED_AT, preset.createdAt)
                        )
                    }
                }
            )
        }
        data.dailyStats?.let { stats ->
            root.put(
                KEY_DAILY_STATS,
                JSONArray().apply {
                    stats.forEach { day ->
                        put(
                            JSONObject()
                                .put(KEY_DATE, day.date)
                                .put(KEY_TOTAL, day.totalCount)
                                .put(KEY_COMPLETED, day.completedCount)
                        )
                    }
                }
            )
        }
        data.note?.let { root.put(KEY_NOTE, it) }
        return root.toString(2)
    }

    fun decode(text: String): BackupData {
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw BackupFormatException("这个文件不是有效的 JSON")
        }

        val app = root.optString(KEY_APP)
        if (app.isNotEmpty() && app != BackupData.APP_ID) {
            throw BackupFormatException("这个文件不是本应用的备份")
        }

        val schema = root.optInt(KEY_SCHEMA, BackupData.CURRENT_SCHEMA)
        if (schema <= 0 || schema > BackupData.CURRENT_SCHEMA) {
            throw BackupFormatException("备份文件的版本过高，请先升级应用")
        }

        return BackupData(
            schema = schema,
            exportedAt = root.optStringOrNull(KEY_EXPORTED_AT),
            versionName = root.optStringOrNull(KEY_VERSION_NAME),
            presets = if (root.has(KEY_PRESETS)) decodePresets(root.optJSONArray(KEY_PRESETS)) else null,
            dailyStats = if (root.has(KEY_DAILY_STATS)) {
                decodeDailyStats(root.optJSONArray(KEY_DAILY_STATS))
            } else {
                null
            },
            note = if (root.has(KEY_NOTE)) root.optString(KEY_NOTE, "") else null
        )
    }

    private fun decodePresets(array: JSONArray?): List<BackupPreset> {
        if (array == null) return emptyList()
        val result = ArrayList<BackupPreset>(array.length())
        array.forEachObjects { item ->
            val content = item.optString(KEY_CONTENT).trim()
            // 空内容没有意义，跳过这一条而不是整份失败
            if (content.isNotEmpty()) {
                result += BackupPreset(
                    content = content,
                    createdAt = item.optLong(KEY_CREATED_AT, 0L)
                )
            }
        }
        return result
    }

    private fun decodeDailyStats(array: JSONArray?): List<BackupDailyStats> {
        if (array == null) return emptyList()
        val result = ArrayList<BackupDailyStats>(array.length())
        array.forEachObjects { item ->
            val date = item.optString(KEY_DATE)
            val total = item.optInt(KEY_TOTAL, 0).coerceAtLeast(0)
            // 完成数不能超过总数：坏数据被夹到合法区间，而不是让整份文件失败。
            // total 为 0 的行是**合法数据**（那天确实一条待办都没有），照样保留 ——
            // 丢掉它会让"完成统计 N 天"在导入后变少，也抹掉了"那天是空白的"这个事实
            val completed = item.optInt(KEY_COMPLETED, 0).coerceIn(0, total)
            if (DatePattern.matches(date)) {
                result += BackupDailyStats(
                    date = date,
                    totalCount = total,
                    completedCount = completed
                )
            }
        }
        // 同一天出现两次时以后出现的为准（主键是日期，插入时也是 REPLACE 语义）
        return result.distinctBy { it.date }
    }

    /** `JSONArray` 逐项取 `JSONObject`：非对象项直接跳过。 */
    private inline fun JSONArray.forEachObjects(action: (JSONObject) -> Unit) {
        for (index in 0 until length()) {
            optJSONObject(index)?.let(action)
        }
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotEmpty() }
    }
}
