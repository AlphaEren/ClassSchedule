@file:OptIn(ExperimentalMaterial3Api::class)

package com.lorat.classschedule.ui.course

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lorat.classschedule.data.CourseGroup
import com.lorat.classschedule.data.ScheduleRepository
import com.lorat.classschedule.data.courseGroups
import com.lorat.classschedule.data.dayName
import com.lorat.classschedule.data.sectionsText
import com.lorat.classschedule.data.weeksText
import com.lorat.classschedule.i18n.Lang
import com.lorat.classschedule.i18n.Text
import com.lorat.classschedule.ui.autoColorMap
import com.lorat.classschedule.ui.components.AppButton
import com.lorat.classschedule.ui.components.AppOutlinedButton
import com.lorat.classschedule.ui.components.AppTopBar
import com.lorat.classschedule.ui.components.TopActionButton
import com.lorat.classschedule.ui.courseColorFor
import com.lorat.classschedule.ui.icons.TrashIcon
import kotlinx.coroutines.launch

/** 已添课程: every course in the timetable, with quick access to edit/delete. */
@Composable
fun CourseListScreen(
    repository: ScheduleRepository,
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    onAddCourse: () -> Unit,
) {
    val timetable by repository.timetable.collectAsStateWithLifecycle()
    val groups = remember(timetable.courses) { timetable.courseGroups() }
    val autoColors = remember(timetable.courses) { autoColorMap(timetable.courses.map { it.name }) }
    val scope = rememberCoroutineScope()
    var pendingDelete by remember { mutableStateOf<CourseGroup?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            AppTopBar(
                title = Lang.tr("已添课程（${groups.size}）"),
                onBack = onBack,
                actions = { TopActionButton("添加", primary = true, onClick = onAddCourse) },
            )
        },
    ) { padding ->
        if (groups.isEmpty()) {
            Box(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        Modifier.padding(horizontal = 22.dp, vertical = 26.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("还没有课程", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "可以手动添加课程，也可以从学校教务或文件导入。",
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        AppButton(
                            text = "添加课程",
                            onClick = onAddCourse,
                            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(groups, key = { it.key }) { group ->
                    val courseColor = courseColorFor(group.colorIndex, group.name, autoColors)
                    val shape = RoundedCornerShape(18.dp)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .clickable { onEdit(group.key) },
                        shape = shape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.9f)),
                        shadowElevation = 0.dp,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier
                                    .width(5.dp)
                                    .height(50.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(courseColor.copy(alpha = 0.85f)),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(group.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text(
                                    group.slots.joinToString("；") {
                                        "${dayName(it.dayOfWeek)} ${sectionsText(it.startSection, it.endSection)}"
                                    },
                                    fontSize = 11.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val extras = listOfNotNull(
                                    group.teacher.takeIf { it.isNotBlank() },
                                    group.location.takeIf { it.isNotBlank() },
                                    weeksText(group.weeks, maxOf(1, timetable.totalWeeks)),
                                )
                                if (extras.isNotEmpty()) {
                                    Text(
                                        extras.joinToString(" · "),
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.75f))
                                    .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f), CircleShape)
                                    .clickable { pendingDelete = group },
                                contentAlignment = Alignment.Center,
                            ) {
                                TrashIcon(tint = MaterialTheme.colorScheme.error, size = 17.dp)
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { group ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text("删除课程", fontWeight = FontWeight.SemiBold) },
            text = { Text(Lang.tr("确定删除「${group.name}」？")) },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch { repository.deleteCourseGroup(group.key) }
                    pendingDelete = null
                }) { Text("删除", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("取消") } },
        )
    }
}
