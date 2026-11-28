package com.todo.ui.screen.todo

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.todo.data.local.datastore.AvatarPreferences
import com.todo.data.local.datastore.NotePreferences
import com.todo.domain.model.DailyRecord
import com.todo.domain.model.DailyStats
import com.todo.domain.model.Preset
import com.todo.domain.model.Todo
import com.todo.domain.model.isDeferred
import com.todo.domain.usecase.AddTodoUseCase
import com.todo.domain.usecase.DeleteTodoUseCase
import com.todo.domain.usecase.GetHistoryRecordsUseCase
import com.todo.domain.usecase.GetTodayTodosUseCase
import com.todo.domain.usecase.PresetUseCases
import com.todo.domain.usecase.ReorderTodosUseCase
import com.todo.domain.usecase.ToggleTodoUseCase
import com.todo.domain.usecase.UpdateTodoUseCase
import com.todo.util.CurrentDay
import com.todo.util.DateUtils
import com.todo.util.StartupGate
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TodoViewModel @Inject constructor(
    private val addTodoUseCase: AddTodoUseCase,
    private val updateTodoUseCase: UpdateTodoUseCase,
    private val deleteTodoUseCase: DeleteTodoUseCase,
    private val reorderTodosUseCase: ReorderTodosUseCase,
    private val toggleTodoUseCase: ToggleTodoUseCase,
    private val getTodayTodosUseCase: GetTodayTodosUseCase,
    private val getHistoryRecordsUseCase: GetHistoryRecordsUseCase,
    private val presetUseCases: PresetUseCases,
    private val notePreferences: NotePreferences,
    private val avatarPreferences: AvatarPreferences,
    private val startupGate: StartupGate,
    private val currentDay: CurrentDay
) : ViewModel() {

    data class UiState(
        /** 当前逻辑日（凌晨 4 点分界）：界面标题与数据窗口共用它，避免"标题已是新的一天、列表还是昨天"。 */
        val today: String = DateUtils.today(),
        /**
         * 今日清单：那天自己的待办 + **还在期限内的预留待办**（设了截止日期、未完成、期限没到，
         * 见 [com.todo.domain.model.isDeferred]）。后者排在今天那些之后、可以随时提前勾掉。
         */
        val todayTodos: List<Todo> = emptyList(),
        val historyRecords: List<DailyRecord> = emptyList(),
        val todayStats: DailyStats = DailyStats("", 0, 0),
        /**
         * 今日清单里**还没到期**的预留待办条数（见 [isDeferred]）。它们不计入 [todayStats]，
         * 界面因此要单独说明一句「另有 N 条预留」，免得看起来像计数漏了。
         */
        val todayReservedCount: Int = 0,
        val isLoading: Boolean = true,
        /** 往日记录是否已完成首次发射。与 [isLoading] 分开：两个列表各自到位，谁先到都不该等谁。 */
        val historyLoaded: Boolean = false,
        val allPresets: List<Preset> = emptyList(),
        val filteredPresets: List<Preset> = emptyList(),
        val addSheetVisible: Boolean = false,
        val editSheetVisible: Boolean = false,
        val editingTodo: Todo? = null,
        val presetSearchQuery: String = "",
        val presetMultiSelectMode: Boolean = false,
        val selectedPresetIds: Set<Long> = emptySet(),
        /** 笔记面板里的当前文本。面板打开期间它是唯一草稿，关闭时才写回存储。 */
        val noteContent: String = "",
        val noteSheetVisible: Boolean = false,
        /** 用户自定义的头像；为 null 表示还没设置过，界面回落到内置默认头像。 */
        val avatar: ImageBitmap? = null,
        /** 点头像后弹出的"更换 / 恢复默认"选择面板是否可见。 */
        val avatarDialogVisible: Boolean = false
    )

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    /**
     * 当前"逻辑日"（凌晨 4 点为分界，见 [DateUtils.DAY_START_HOUR]）。
     *
     * 列表、统计、往日记录窗口全部 [flatMapLatest] 到它；日期一变就整体重新换绑。
     * 这是修掉"跨零点不刷新"的关键：以前日期是在各个用例内部取值、随流一起固化的。
     * 它由 [CurrentDay] 单例提供，因此统计页看到的是**同一天**，不会再各持一份。
     */
    private val dayFlow = currentDay.day

    /** 本次打开笔记面板后用户是否已经改过文本（只有主线程读写，无需额外同步）。 */
    private var noteEdited = false

    init {
        observeTodayTodos()
        observeHistoryRecords()
        observePresets()
        observeNote()
        observeAvatar()
    }

    /** 回到前台时对时（定时器在进程被冻结时不会推进）。日期真的变了才会触发重新查询。 */
    fun refreshDay() {
        currentDay.refresh()
    }

    private fun observeTodayTodos() {
        viewModelScope.launch {
            dayFlow.flatMapLatest { day ->
                getTodayTodosUseCase(day).map { todos -> day to todos }
            }.collect { (day, todos) ->
                _uiState.update { state ->
                    // 今日进度只数"今天该算账的"：预留中的待办未到期限前不计入（见 isDeferred），
                    // 与统计页、图表用的是同一条口径
                    val counted = todos.filterNot { it.isDeferred(day) }
                    state.copy(
                        today = day,
                        todayTodos = todos,
                        todayStats = DailyStats(
                            date = day,
                            totalCount = counted.size,
                            completedCount = counted.count { it.isCompleted }
                        ),
                        // 清单里有、但还没到期的那些：只用来在进度卡上说明一句，不进统计
                        todayReservedCount = todos.size - counted.size,
                        isLoading = false
                    )
                }
                // 首屏数据到位：允许启动画面收起（见 StartupGate 的说明）
                startupGate.markTodayTodosLoaded()
            }
        }
    }

    private fun observeHistoryRecords() {
        viewModelScope.launch {
            dayFlow.flatMapLatest { day ->
                getHistoryRecordsUseCase(day)
            }.collect { records ->
                _uiState.update { it.copy(historyRecords = records, historyLoaded = true) }
            }
        }
    }

    private fun observePresets() {
        viewModelScope.launch {
            combine(
                presetUseCases.getPresets(),
                _uiState
            ) { presets, state ->
                val filtered = if (state.presetSearchQuery.isBlank()) {
                    presets
                } else {
                    presets.filter { it.content.contains(state.presetSearchQuery, ignoreCase = true) }
                }
                presets to filtered
            }.collect { (all, filtered) ->
                _uiState.update {
                    it.copy(allPresets = all, filteredPresets = filtered)
                }
            }
        }
    }

    /**
     * 笔记：全 App 一份草稿。
     *
     * 编辑期间只改内存里的草稿（不落盘），**关闭时一次性写回**——因此关闭动作必须收敛到
     * [setNoteSheetVisible] 这一个入口（拖动面板、点遮罩、返回键最终都会走它）。
     *
     * 外部（存储层）的值只在"用户还没动过本次草稿"时回灌：[noteEdited] 而不是"面板是否打开"。
     * 冷启动时 DataStore 的首次发射是异步的，若用"面板开着就不回灌"，用户手快先打开面板，
     * 就会看到一个空面板，哪怕磁盘上有内容——而一关闭又把空文本写回去，等于把笔记删了。
     * 用 [noteEdited] 判断则只有用户真的敲了字才停止回灌。
     */
    private fun observeNote() {
        viewModelScope.launch {
            notePreferences.contentFlow.collect { saved ->
                if (noteEdited) return@collect
                _uiState.update { it.copy(noteContent = saved) }
            }
        }
    }

    fun onNoteContentChange(content: String) {
        noteEdited = true
        _uiState.update { it.copy(noteContent = content) }
    }

    /**
     * 头像：存储层每次发射都直接覆盖内存里的值。
     *
     * 不需要像笔记那样的"用户改过就不回灌"保护 —— 头像没有可编辑的中间态：裁剪对话框里的草稿
     * 留在界面自己的状态里，这里只在用户按下"确定"、图片真的落盘之后才会收到新值。
     */
    private fun observeAvatar() {
        viewModelScope.launch {
            avatarPreferences.avatarFlow.collect { loaded ->
                _uiState.update { it.copy(avatar = loaded) }
            }
        }
    }

    fun setAvatarDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(avatarDialogVisible = visible) }
    }

    /** 保存用户在裁剪框里确认的正方形头像，并收起选择面板。 */
    fun saveAvatar(bitmap: Bitmap) {
        viewModelScope.launch {
            avatarPreferences.save(bitmap)
            _uiState.update { it.copy(avatarDialogVisible = false) }
        }
    }

    /** 恢复默认头像（删掉自定义图片）。 */
    fun resetAvatar() {
        viewModelScope.launch {
            avatarPreferences.clear()
            _uiState.update { it.copy(avatarDialogVisible = false) }
        }
    }

    fun setNoteSheetVisible(visible: Boolean) {
        if (_uiState.value.noteSheetVisible == visible) return
        if (visible) {
            noteEdited = false
        } else {
            // 只有用户真的改过才写回：没敲过字时面板里的文本就是存储里那份（或冷启动时尚未到的空串），
            // 无条件写回等于把那句"没改就别动存储"的保护白白丢掉 ——
            // 冷启动时 DataStore 还没读到、用户点开又立刻关掉，就会把已存的备注清成空串。
            if (noteEdited) {
                val draft = _uiState.value.noteContent
                viewModelScope.launch { notePreferences.setContent(draft) }
            }
            noteEdited = false
        }
        _uiState.update { it.copy(noteSheetVisible = visible) }
    }

    fun setAddSheetVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                addSheetVisible = visible,
                presetMultiSelectMode = if (visible) it.presetMultiSelectMode else false,
                selectedPresetIds = if (visible) it.selectedPresetIds else emptySet(),
                presetSearchQuery = if (visible) it.presetSearchQuery else ""
            )
        }
    }

    fun setEditSheetVisible(visible: Boolean) {
        _uiState.update {
            it.copy(
                editSheetVisible = visible,
                editingTodo = if (visible) it.editingTodo else null
            )
        }
    }

    fun onSearchPresetQueryChange(query: String) {
        _uiState.update { it.copy(presetSearchQuery = query) }
    }

    fun onEnterPresetMultiSelect(presetId: Long) {
        _uiState.update {
            it.copy(
                presetMultiSelectMode = true,
                selectedPresetIds = it.selectedPresetIds + presetId
            )
        }
    }

    fun onTogglePresetSelected(presetId: Long) {
        _uiState.update { state ->
            val updated = if (presetId in state.selectedPresetIds) {
                state.selectedPresetIds - presetId
            } else {
                state.selectedPresetIds + presetId
            }
            state.copy(selectedPresetIds = updated)
        }
    }

    fun onExitPresetMultiSelect() {
        _uiState.update { it.copy(presetMultiSelectMode = false, selectedPresetIds = emptySet()) }
    }

    /**
     * 新增一条待办。
     *
     * [dueDate] 非空表示这条待办**预留**到那一天（与编辑面板设的截止日期同一条规则，
     * 见 [com.todo.domain.model.isDeferred]）；为空则落在今天。
     *
     * 默认值让三条预设路径（面板里单击、预设页双击、多选「添加选中项」）都保持原样、不带日期。
     */
    fun addTodo(content: String, dueDate: String? = null) {
        if (content.isBlank()) return
        viewModelScope.launch {
            addTodoUseCase(content.trim(), dueDate)
        }
    }

    fun addPresetTodo(preset: Preset) {
        addTodo(preset.content)
    }

    fun addSelectedPresets() {
        val selectedPresets = _uiState.value.allPresets.filter { it.id in _uiState.value.selectedPresetIds }
        viewModelScope.launch {
            selectedPresets.forEach { preset ->
                addTodoUseCase(preset.content)
            }
            _uiState.update { it.copy(presetMultiSelectMode = false, selectedPresetIds = emptySet()) }
        }
    }

    fun toggleTodo(todo: Todo, checked: Boolean) {
        viewModelScope.launch {
            toggleTodoUseCase(todo, checked)
        }
    }

    fun startEdit(todo: Todo) {
        _uiState.update {
            it.copy(
                editingTodo = todo,
                editSheetVisible = true
            )
        }
    }

    /**
     * 保存编辑：内容 + 截止日期（[dueDate] 为 null = 不设/清除截止日期）。
     *
     * 归属日与统计的联动都在 [UpdateTodoUseCase] 里：这里传下去的 [editing] 必须是**编辑前**的那条，
     * 用例要靠它的旧归属日才知道该重算哪一天的统计。
     */
    fun saveEditedTodo(content: String, dueDate: String?) {
        val editing = _uiState.value.editingTodo ?: return
        if (content.isBlank()) return
        viewModelScope.launch {
            updateTodoUseCase(editing, content.trim(), dueDate)
            _uiState.update { it.copy(editSheetVisible = false, editingTodo = null) }
        }
    }

    /** 编辑待办界面点击「删除」：直接删除，不再弹二次确认框。 */
    fun deleteTodoNow(todo: Todo) {
        viewModelScope.launch {
            deleteTodoUseCase(todo)
            _uiState.update {
                it.copy(
                    editSheetVisible = false,
                    editingTodo = null
                )
            }
        }
    }

    fun commitReorder(reordered: List<Todo>) {
        if (reordered.isEmpty()) return
        _uiState.update { it.copy(todayTodos = reordered) }
        viewModelScope.launch {
            reorderTodosUseCase(reordered)
        }
    }
}
