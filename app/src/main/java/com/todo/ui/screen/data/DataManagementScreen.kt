package com.todo.ui.screen.data

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.todo.domain.model.BackupData
import com.todo.ui.component.DialogButtonRole
import com.todo.ui.component.GlassCard
import com.todo.ui.component.GlassDialog
import com.todo.ui.component.GlassToast
import com.todo.ui.component.GlassTopBar
import com.todo.ui.component.neumorphOverlay
import com.todo.util.DateUtils

/**
 * 数据管理（设置 → 数据管理）：导出 / 导入"预设 + 完成统计 + 备注"。
 *
 * 文件走系统的"另存为 / 打开文件"（SAF）：不需要存储权限，也不能误删用户的文件。
 *
 * 导入是**覆盖**语义，因此分两步：选文件 → 解析成功后弹确认框（逐项写清"现在是多少 → 会变成多少"）
 * → 用户确认才真正写入。选错文件、格式不对都只会在错误弹窗里结束，不会动到数据。
 */
@Composable
fun DataManagementScreen(
    onBack: () -> Unit,
    viewModel: DataManagementViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportTo(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(
        // 用自定义契约而不是 ActivityResultContracts.OpenDocument()：后者只读 intent.data，
        // 而文件管理器的"选择"模式会把结果放在 clipData 里（返回的 data 是 null），
        // 于是选完文件什么都不会发生
        contract = OpenSingleDocument()
    ) { uri ->
        if (uri != null) viewModel.importFrom(uri)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            GlassTopBar(
                title = "数据管理",
                navigationIcon = Icons.AutoMirrored.Filled.ArrowBack,
                // 与回收站/统计页同理：吸顶栏抬到内容之上，它的阴影才不会被下方卡片的不透明填充硬切
                modifier = Modifier.neumorphOverlay(),
                onNavigationClick = onBack,
                overlayBelowContent = true
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    // 与统计页同一套：可滚动 + 底部让出系统导航栏（三键 / 手势高度不同，写死 dp 必错）
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, top = 12.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "当前数据",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        SummaryRow("预设", "${uiState.presetCount} 条")
                        SummaryRow("完成统计", "${uiState.statsDayCount} 天")
                        SummaryRow("备注", if (uiState.hasNote) "有内容" else "空")
                    }
                }

                ActionCard(
                    title = "导出数据",
                    caption = "包含预设、完成统计、备注",
                    onClick = {
                        exportLauncher.launch("todo-backup-${DateUtils.today()}.json")
                    }
                )

                ActionCard(
                    title = "导入数据",
                    caption = "选择本地备份文件以覆盖导入",
                    onClick = {
                        // 不限 mime：有的文件管理器把 .json 报成 application/octet-stream，
                        // 按类型过滤会让用户根本选不到自己的备份。格式对不对由解析那一步判断
                        importLauncher.launch(arrayOf("*/*"))
                    }
                )
            }
        }

        GlassToast(
            messageFlow = viewModel.messages,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        )
    }

    // 覆盖确认：把"现在 → 导入后"逐项写出来，用户才知道自己要覆盖掉什么
    val pending = uiState.pendingImport
    GlassDialog(
        visible = pending != null,
        title = "导入数据",
        message = pending?.let { importSummary(it, uiState) }.orEmpty(),
        confirmText = "覆盖导入",
        cancelText = "取消",
        // 覆盖是不可撤销的破坏性操作：确认键按"危险"配色
        confirmButtonRole = DialogButtonRole.DANGER,
        cancelButtonRole = DialogButtonRole.SECONDARY,
        onConfirm = viewModel::confirmImport,
        onCancel = viewModel::cancelImport
    )

    GlassDialog(
        visible = uiState.errorMessage != null,
        title = "无法导入",
        message = uiState.errorMessage.orEmpty(),
        confirmText = "好",
        // 只有一个按钮：纯提示，没有"取消"这个选项
        cancelText = null,
        confirmButtonRole = DialogButtonRole.PRIMARY,
        cancelButtonRole = DialogButtonRole.SECONDARY,
        onConfirm = viewModel::dismissError,
        onCancel = viewModel::dismissError
    )
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.secondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** 一张可点的动作卡片：标题 + 一行小字说明（与回收站那种单行入口同一套外观，只是多一行说明）。 */
@Composable
private fun ActionCard(
    title: String,
    caption: String,
    onClick: () -> Unit
) {
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }
    }
}

/**
 * 确认框正文：只列文件里**真的有**的那几段（缺的段落导入时不会被改动），
 * 并写清"现在是多少 → 会变成多少"。
 */
private fun importSummary(
    data: BackupData,
    uiState: DataManagementViewModel.UiState
): String {
    val lines = mutableListOf<String>()
    data.presets?.let { presets ->
        lines += "预设：${uiState.presetCount} 条 → ${presets.size} 条"
    }
    data.dailyStats?.let { stats ->
        lines += "完成统计：${uiState.statsDayCount} 天 → ${stats.size} 天"
    }
    data.note?.let {
        lines += "备注：将被备份里的内容覆盖"
    }
    if (lines.isNotEmpty()) {
        lines += ""
    }
    lines += "此操作会覆盖原数据，且不可撤销。"
    return lines.joinToString("\n")
}

/**
 * "打开一个文件"的契约：`ACTION_OPEN_DOCUMENT` + 任意类型。
 *
 * **为什么不用 `ActivityResultContracts.OpenDocument()`**：它只读 `intent.data`。
 * 文件管理器在"选择"模式下（部分系统版本的单选也是这套 UI：点一下只是勾上，再按「选择」确认）
 * 会把结果放进 `clipData`，`data` 是 null —— 用户选完文件却什么都不发生。
 * 这里两种都认，取第一个即可。
 */
private class OpenSingleDocument : ActivityResultContract<Array<String>, Uri?>() {

    override fun createIntent(context: Context, input: Array<String>): Intent =
        Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            // 只作为"建议过滤"给出去，别指望它一定生效（有些文件管理器会忽略）
            putExtra(Intent.EXTRA_MIME_TYPES, input)
        }

    override fun parseResult(resultCode: Int, intent: Intent?): Uri? {
        if (resultCode != Activity.RESULT_OK || intent == null) return null
        return intent.data ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
    }
}
