package com.todo.ui.screen.data

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.todo.BuildConfig
import com.todo.data.backup.BackupCodec
import com.todo.data.local.datastore.NotePreferences
import com.todo.data.repository.PresetRepository
import com.todo.data.repository.StatsRepository
import com.todo.domain.model.BackupData
import com.todo.domain.usecase.ExportBackupUseCase
import com.todo.domain.usecase.ImportBackupUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 数据管理：导出 / 导入"预设 + 完成统计 + 备注"。
 *
 * 文件读写的通道由界面用系统文件选择器（SAF）选好，这里只拿到 `content://` 的 [Uri] ——
 * 因此不需要任何存储权限，也不需要 FileProvider。
 *
 * 流程刻意分成两步：选文件 → **解析成功后才弹确认框** → 用户确认才真正覆盖。
 * 这样"选错文件"不会直接清掉数据，提示语也能逐项说清"将被覆盖成什么"。
 */
@HiltViewModel
class DataManagementViewModel @Inject constructor(
    private val exportBackup: ExportBackupUseCase,
    private val importBackup: ImportBackupUseCase,
    private val presetRepository: PresetRepository,
    private val statsRepository: StatsRepository,
    private val notePreferences: NotePreferences,
    @param:ApplicationContext private val context: Context
) : ViewModel() {

    data class UiState(
        val presetCount: Int = 0,
        val statsDayCount: Int = 0,
        val hasNote: Boolean = false,
        val isLoading: Boolean = true,
        /** 解析完成、等待用户确认覆盖的数据包；null = 没有待确认的导入 */
        val pendingImport: BackupData? = null,
        /** 文件读不了/不是本应用备份等错误，用弹窗提示；null = 没有错误 */
        val errorMessage: String? = null
    )

    /** 一次性提示（导出/导入结果），交给 GlassToast 显示。 */
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private data class Transient(
        val pendingImport: BackupData? = null,
        val errorMessage: String? = null
    )

    private val _transient = MutableStateFlow(Transient())

    /** 防止导出/导入进行中再点一次（SAF 回来可能连点）。 */
    private var isWorking = false

    private val countsFlow = combine(
        presetRepository.getAllPresets(),
        statsRepository.getAllStats(),
        notePreferences.contentFlow
    ) { presets, stats, note -> Triple(presets.size, stats.size, note.isNotBlank()) }

    val uiState: StateFlow<UiState> = combine(countsFlow, _transient) { counts, transient ->
        UiState(
            presetCount = counts.first,
            statsDayCount = counts.second,
            hasNote = counts.third,
            isLoading = false,
            pendingImport = transient.pendingImport,
            errorMessage = transient.errorMessage
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState()
    )

    /** 导出到用户选好的位置。 */
    fun exportTo(uri: Uri) {
        if (isWorking) return
        isWorking = true
        viewModelScope.launch {
            val result = runCatching {
                val data = exportBackup(BuildConfig.VERSION_NAME)
                val json = BackupCodec.encode(data)
                withContext(Dispatchers.IO) {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        output.write(json.toByteArray(Charsets.UTF_8))
                    } ?: throw IOException("无法写入所选位置")
                }
            }
            isWorking = false
            result
                .onSuccess { _messages.emit("已导出") }
                .onFailure { error -> _messages.emit(error.message ?: "导出失败") }
        }
    }

    /** 读取用户选好的文件：解析成功才进入"待确认"状态。 */
    fun importFrom(uri: Uri) {
        if (isWorking) return
        isWorking = true
        viewModelScope.launch {
            val result = runCatching {
                val text = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IOException("无法读取所选文件")
                }
                BackupCodec.decode(text)
            }
            isWorking = false
            result
                .onSuccess { data ->
                    if (data.presets == null && data.dailyStats == null && data.note == null) {
                        _transient.update { it.copy(errorMessage = "这个文件里没有可导入的数据") }
                    } else {
                        _transient.update { it.copy(pendingImport = data) }
                    }
                }
                .onFailure { error ->
                    _transient.update {
                        it.copy(errorMessage = error.message ?: "这不是有效的备份文件")
                    }
                }
        }
    }

    /** 用户在确认框里点了"覆盖导入"。 */
    fun confirmImport() {
        val data = _transient.value.pendingImport ?: return
        if (isWorking) return
        isWorking = true
        _transient.update { it.copy(pendingImport = null) }
        viewModelScope.launch {
            val result = runCatching { importBackup(data) }
            isWorking = false
            result
                .onSuccess { _messages.emit("导入完成") }
                .onFailure { error -> _messages.emit("导入失败：${error.message ?: "未知错误"}") }
        }
    }

    fun cancelImport() {
        _transient.update { it.copy(pendingImport = null) }
    }

    fun dismissError() {
        _transient.update { it.copy(errorMessage = null) }
    }
}
