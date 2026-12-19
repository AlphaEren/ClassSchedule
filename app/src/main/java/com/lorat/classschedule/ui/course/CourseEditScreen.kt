@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.lorat.classschedule.ui.course

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.lorat.classschedule.i18n.Lang
import com.lorat.classschedule.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lorat.classschedule.data.ScheduleRepository
import com.lorat.classschedule.data.dayName
import com.lorat.classschedule.data.groupOf
import com.lorat.classschedule.data.knownCourseNames
import com.lorat.classschedule.data.model.Course
import com.lorat.classschedule.data.nextColorIndex
import com.lorat.classschedule.data.sectionsText
import com.lorat.classschedule.data.weeksText
import com.lorat.classschedule.ui.CourseColors
import com.lorat.classschedule.ui.components.AppOutlinedButton
import com.lorat.classschedule.ui.components.AppSection
import com.lorat.classschedule.ui.components.AppTextField
import com.lorat.classschedule.ui.components.AppTopBar
import com.lorat.classschedule.ui.components.TopActionButton
import com.lorat.classschedule.ui.explicitColorIndex
import com.lorat.classschedule.ui.isExplicitColor
import com.lorat.classschedule.ui.RandomCourseColor
import androidx.compose.ui.graphics.Brush
import kotlinx.coroutines.launch

/** One 时间段 row in the editor. */
private data class SlotDraft(
    val day: Int,
    val start: Int,
    val end: Int,
    val weeks: Set<Int>,
    val teacher: String,
    val location: String,
)

@Composable
fun CourseEditScreen(
    repository: ScheduleRepository,
    groupKey: String?,
    onBack: () -> Unit,
    initialDay: Int = 0,
    initialSection: Int = 0,
) {
    val timetable by repository.timetable.collectAsStateWithLifecycle()
    val totalWeeks = maxOf(1, timetable.totalWeeks)
    val sectionCount = maxOf(1, timetable.sectionTimes.size)
    val existing = remember(groupKey) { groupKey?.let { repository.timetable.value.groupOf(it) } }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var credit by remember { mutableStateOf(existing?.credit.orEmpty()) }
    var note by remember { mutableStateOf(existing?.note.orEmpty()) }
    // 新课程默认「随机彩色」，也可以自己挑一个固定颜色
    var colorIndex by remember { mutableStateOf(existing?.colorIndex ?: RandomCourseColor) }
    val slots = remember {
        (
            existing?.slots?.map {
                SlotDraft(
                    day = it.dayOfWeek,
                    start = it.startSection,
                    end = it.endSection,
                    weeks = if (it.weeks.isEmpty()) (1..totalWeeks).toSet() else it.weeks.toSet(),
                    teacher = it.teacher,
                    location = it.location,
                )
            } ?: listOf(
                SlotDraft(
                    day = initialDay.takeIf { it in 1..7 } ?: 1,
                    start = initialSection.takeIf { it >= 1 }?.coerceAtMost(sectionCount) ?: 1,
                    end = (initialSection.takeIf { it >= 1 }?.plus(1) ?: 2).coerceAtMost(sectionCount),
                    weeks = (1..totalWeeks).toSet(),
                    teacher = "",
                    location = "",
                ),
            )
            ).toMutableStateList()
    }

    var editingWeeks by remember { mutableStateOf<Int?>(null) }
    var editingDay by remember { mutableStateOf<Int?>(null) }
    var editingSection by remember { mutableStateOf<Pair<Int, Boolean>?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AppTopBar(
                title = Lang.tr(if (groupKey == null) "添加课程" else "编辑课程"),
                onBack = onBack,
                actions = {
                    TopActionButton("保存", primary = true, onClick = {
                        val cleaned = name.trim()
                        when {
                            cleaned.isEmpty() -> scope.launch { snackbarHostState.showSnackbar(Lang.tr("请填写课程名称")) }
                            slots.isEmpty() -> scope.launch { snackbarHostState.showSnackbar(Lang.tr("至少需要一个时间段")) }
                            else -> scope.launch {
                                repository.saveCourseGroup(
                                    key = groupKey,
                                    name = cleaned,
                                    teacher = slots.first().teacher,
                                    location = slots.first().location,
                                    colorIndex = colorIndex,
                                    credit = credit,
                                    note = note,
                                    slots = slots.map { draft ->
                                        Course(
                                            id = "",
                                            name = cleaned,
                                            teacher = draft.teacher,
                                            location = draft.location,
                                            dayOfWeek = draft.day,
                                            startSection = draft.start,
                                            endSection = draft.end,
                                            weeks = if (draft.weeks.size >= totalWeeks) emptyList() else draft.weeks.sorted(),
                                            colorIndex = colorIndex,
                                        )
                                    },
                                )
                                onBack()
                            }
                        }
                    })
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            AppSection("课程基础信息") {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    AppTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = "课程名称",
                        placeholder = "例如：高等数学",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val history = timetable.knownCourseNames()
                    if (history.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(history) { known ->
                                Text(
                                    known,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .clickable { name = known }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                    Text("颜色", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        item {
                            // 「随机彩色」排第一并作为默认：按课程名取色，同一门课颜色固定
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(
                                        Brush.sweepGradient(
                                            listOf(
                                                CourseColors[0], CourseColors[1], CourseColors[3],
                                                CourseColors[5], CourseColors[6], CourseColors[7], CourseColors[0],
                                            ),
                                        ),
                                    )
                                    .then(
                                        if (colorIndex == RandomCourseColor) {
                                            Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable { colorIndex = RandomCourseColor },
                            )
                        }
                        items(CourseColors.size) { index ->
                            val color = CourseColors[index]
                            val picked = colorIndex == explicitColorIndex(index)
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(color)
                                    .then(
                                        if (picked) {
                                            Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                        } else {
                                            Modifier
                                        },
                                    )
                                    .clickable { colorIndex = explicitColorIndex(index) },
                            )
                        }
                    }
                    Text(
                        if (isExplicitColor(colorIndex)) "已选固定颜色" else "自动配色（默认，一周内不重复）",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    AppTextField(
                        value = credit,
                        onValueChange = { credit = it },
                        label = "学分（可不填）",
                        modifier = Modifier.fillMaxWidth(),
                    )
                    AppTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = "备注（可不填）",
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = false,
                        minLines = 2,
                    )
                }
            }

            slots.forEachIndexed { index, slot ->
                AppSection(
                    title = "时间段 ${index + 1}",
                    subtitle = "共 ${sectionsText(slot.start, slot.end)}",
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FieldChip(dayName(slot.day)) { editingDay = index }
                            FieldChip("第 ${slot.start} 节") { editingSection = index to true }
                            FieldChip("第 ${slot.end} 节") { editingSection = index to false }
                            Spacer(Modifier.weight(1f))
                            if (slots.size > 1) {
                                Text(
                                    "删除",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f))
                                        .clickable { slots.removeAt(index) }
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("周数", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            FieldChip(weeksText(slot.weeks.sorted(), totalWeeks)) { editingWeeks = index }
                        }
                        AppTextField(
                            value = slot.teacher,
                            onValueChange = { slots[index] = slot.copy(teacher = it) },
                            label = "授课老师",
                            modifier = Modifier.fillMaxWidth(),
                        )
                        AppTextField(
                            value = slot.location,
                            onValueChange = { slots[index] = slot.copy(location = it) },
                            label = "上课地点",
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            AppOutlinedButton(
                text = "＋ 新增时间段",
                onClick = {
                    val last = slots.lastOrNull() ?: SlotDraft(1, 1, 2, (1..totalWeeks).toSet(), "", "")
                    slots.add(last)
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    editingWeeks?.let { index ->
        WeekSelectSheet(
            totalWeeks = totalWeeks,
            selected = slots[index].weeks,
            onConfirm = { weeks ->
                slots[index] = slots[index].copy(weeks = weeks)
                editingWeeks = null
            },
            onDismiss = { editingWeeks = null },
        )
    }

    editingDay?.let { index ->
        ChoiceSheet(
            title = "选择星期",
            options = (1..7).map { it to dayName(it) },
            selected = slots[index].day,
            onPick = { day ->
                slots[index] = slots[index].copy(day = day)
                editingDay = null
            },
            onDismiss = { editingDay = null },
        )
    }

    editingSection?.let { (index, isStart) ->
        ChoiceSheet(
            title = if (isStart) "选择开始节次" else "选择结束节次",
            options = (1..sectionCount).map { it to "第 $it 节" },
            selected = if (isStart) slots[index].start else slots[index].end,
            onPick = { section ->
                val slot = slots[index]
                slots[index] = if (isStart) {
                    slot.copy(start = section, end = maxOf(section, slot.end))
                } else {
                    slot.copy(end = section, start = minOf(section, slot.start))
                }
                editingSection = null
            },
            onDismiss = { editingSection = null },
        )
    }
}

@Composable
private fun FieldChip(text: String, onClick: () -> Unit) {
    Text(
        text,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    )
}

@Composable
private fun SettingRow(label: String, content: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, fontSize = 14.sp, modifier = Modifier.width(56.dp))
        content()
    }
}

@Composable
private fun ChoiceSheet(
    title: String,
    options: List<Pair<Int, String>>,
    selected: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text(title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(options) { (value, label) ->
                    Box(
                        modifier = Modifier
                            .height(42.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (value == selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                },
                            )
                            .combinedClickable { onPick(value) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label,
                            fontSize = 13.sp,
                            color = if (value == selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekSelectSheet(
    totalWeeks: Int,
    selected: Set<Int>,
    onConfirm: (Set<Int>) -> Unit,
    onDismiss: () -> Unit,
) {
    var current by remember { mutableStateOf(selected) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 24.dp)) {
            Text("选择周数", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShortcutChip("全选") { current = (1..totalWeeks).toSet() }
                ShortcutChip("单周") { current = (1..totalWeeks).filter { it % 2 == 1 }.toSet() }
                ShortcutChip("双周") { current = (1..totalWeeks).filter { it % 2 == 0 }.toSet() }
                ShortcutChip("清空") { current = emptySet() }
            }
            Spacer(Modifier.height(12.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(7),
                modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items((1..totalWeeks).toList()) { week ->
                    val on = week in current
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(
                                if (on) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                },
                            )
                            .combinedClickable {
                                current = if (on) current - week else current + week
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "$week",
                            fontSize = 13.sp,
                            color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    if (current.size >= totalWeeks) "全学期" else "${current.size} 周 · " + weeksText(current.sorted(), totalWeeks),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
                )
                Button(onClick = { onConfirm(current) }) { Text("确定") }
            }
        }
    }
}

@Composable
private fun ShortcutChip(label: String, onClick: () -> Unit) {
    Text(
        label,
        fontSize = 12.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .combinedClickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    )
}
