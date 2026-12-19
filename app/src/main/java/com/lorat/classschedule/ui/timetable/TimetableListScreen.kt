@file:OptIn(ExperimentalMaterial3Api::class)

package com.lorat.classschedule.ui.timetable

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lorat.classschedule.data.ScheduleRepository
import com.lorat.classschedule.data.courseGroups
import com.lorat.classschedule.data.model.Timetable
import com.lorat.classschedule.i18n.Lang
import com.lorat.classschedule.i18n.Text
import com.lorat.classschedule.ui.components.AppButton
import com.lorat.classschedule.ui.components.AppOutlinedButton
import com.lorat.classschedule.ui.components.AppSection
import com.lorat.classschedule.ui.components.AppTextField
import com.lorat.classschedule.ui.components.AppTopBar
import com.lorat.classschedule.ui.components.TopActionButton
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.launch

/**
 * 课表管理：列出本机保存的所有课表，可切换 / 重命名 / 复制 / 删除 / 新建。
 * 旧课表（含导入前自动留的历史）都留在这里，随时切回来复用。
 */
@Composable
fun TimetableListScreen(
    repository: ScheduleRepository,
    onBack: () -> Unit,
    onOpenImport: () -> Unit,
) {
    val store by repository.store.collectAsStateWithLifecycle()
    val active = store.active()
    val history = remember(store.items, active.id) {
        store.items.filter { it.id != active.id }.sortedByDescending { it.createdAt }
    }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var showCreate by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Timetable?>(null) }
    var deleteTarget by remember { mutableStateOf<Timetable?>(null) }

    fun toast(message: String) {
        scope.launch { snackbar.showSnackbar(Lang.tr(message)) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(title = "课表管理", onBack = onBack, actions = {
                TopActionButton("新建", primary = true, onClick = { showCreate = true })
            })
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppSection("当前课表") {
                TimetableCard(
                    timetable = active,
                    isActive = true,
                    canDelete = false,
                    onUse = {},
                    onRename = { renameTarget = it },
                    onDuplicate = {
                        scope.launch {
                            repository.duplicateTimetable(it.id)
                            toast("已复制「${it.semesterName.ifBlank { "课表" }}」")
                        }
                    },
                    onDelete = { deleteTarget = it },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    AppOutlinedButton(
                        text = "新建空白课表",
                        onClick = { showCreate = true },
                        modifier = Modifier.weight(1f),
                    )
                    AppButton(
                        text = "导入课表",
                        onClick = onOpenImport,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Text(
                "每个学期、每所学校都可以各建一份课表。导入新课时，旧内容会自动存进历史，随时可以切回来复用。",
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 6.dp),
            )

            AppSection("历史课表") {
                if (history.isEmpty()) {
                    Text(
                        "还没有历史课表。导入新课表时，旧内容会自动留在这里。",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
                    )
                } else {
                    for (item in history) {
                        TimetableCard(
                            timetable = item,
                            isActive = false,
                            canDelete = store.items.size > 1,
                            onUse = {
                                scope.launch {
                                    repository.switchTo(item.id)
                                    toast("已切换到「${item.semesterName.ifBlank { "课表" }}」")
                                }
                            },
                            onRename = { renameTarget = it },
                            onDuplicate = {
                                scope.launch {
                                    repository.duplicateTimetable(it.id)
                                    toast("已复制「${it.semesterName.ifBlank { "课表" }}」")
                                }
                            },
                            onDelete = { deleteTarget = it },
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showCreate) {
        NameDialog(
            title = "新建课表",
            initial = "",
            confirmLabel = "创建",
            onDismiss = { showCreate = false },
            onConfirm = { name ->
                showCreate = false
                scope.launch {
                    repository.createTimetable(name)
                    toast("已新建「${name.ifBlank { "课表" }}」，可以开始导入或手动添加课程")
                }
            },
        )
    }

    renameTarget?.let { target ->
        NameDialog(
            title = "重命名课表",
            initial = target.semesterName,
            confirmLabel = "保存",
            onDismiss = { renameTarget = null },
            onConfirm = { name ->
                renameTarget = null
                scope.launch { repository.renameTimetable(target.id, name) }
            },
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("删除课表") },
            text = {
                Text(
                    Lang.tr("删除「${target.semesterName.ifBlank { "课表" }}」后，它的课程和备注都会一起删掉，无法恢复。"),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    scope.launch {
                        val ok = repository.deleteTimetable(target.id)
                        toast(if (ok) "已删除" else "最后一份课表不能删除")
                    }
                }) { Text("删除", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("取消") } },
        )
    }
}

@Composable
private fun TimetableCard(
    timetable: Timetable,
    isActive: Boolean,
    canDelete: Boolean,
    onUse: () -> Unit,
    onRename: (Timetable) -> Unit,
    onDuplicate: (Timetable) -> Unit,
    onDelete: (Timetable) -> Unit,
) {
    val groups = remember(timetable.courses) { timetable.courseGroups().size }
    val shape = RoundedCornerShape(18.dp)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
            )
            .border(
                1.dp,
                if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                shape,
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                timetable.semesterName.ifBlank { "未命名课表" },
                fontSize = if (isActive) 16.sp else 14.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            if (isActive) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                ) {
                    Text(
                        "当前",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            buildString {
                append(if (timetable.semesterStartDate.isBlank()) Lang.tr("未设置开学日期") else Lang.tr("开学 ") + timetable.semesterStartDate)
                append(" · " + Lang.tr("共 ${timetable.totalWeeks.coerceIn(1, 30)} 周 · $groups 门课"))
                val stamp = timetable.lastUpdatedAt.takeIf { it > 0 } ?: timetable.createdAt
                if (stamp > 0) append(" · " + formatDate(stamp) + " " + Lang.tr("更新"))
            },
            fontSize = 11.5.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (!isActive) {
                PillAction("切换到这份", onClick = onUse, primary = true)
            }
            PillAction("重命名", onClick = { onRename(timetable) })
            PillAction("复制", onClick = { onDuplicate(timetable) })
            if (canDelete) {
                PillAction("删除", onClick = { onDelete(timetable) }, destructive = true)
            }
        }
    }
}

@Composable
private fun PillAction(text: String, onClick: () -> Unit, primary: Boolean = false, destructive: Boolean = false) {
    val shape = RoundedCornerShape(16.dp)
    val bg = when {
        primary -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.surface
    }
    val fg = when {
        destructive -> MaterialTheme.colorScheme.error
        primary -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderColor = when {
        primary -> Color.Transparent
        destructive -> MaterialTheme.colorScheme.error.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }
    Box(
        modifier = Modifier
            .heightIn(min = 34.dp)
            .clip(shape)
            .background(bg)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = fg, maxLines = 1)
    }
}

@Composable
private fun NameDialog(
    title: String,
    initial: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                AppTextField(
                    value = value,
                    onValueChange = { value = it.take(30) },
                    label = "课表名称",
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    "例如「2026 春 · 本部」「实验课表」，只用来区分，不影响课表内容。",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value.trim()) }) {
                Text(confirmLabel, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

private fun formatDate(epochMillis: Long): String = runCatching {
    Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate().toString()
}.getOrDefault("")
