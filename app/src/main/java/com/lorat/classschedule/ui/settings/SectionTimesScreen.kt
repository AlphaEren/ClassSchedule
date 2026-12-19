@file:OptIn(ExperimentalMaterial3Api::class)

package com.lorat.classschedule.ui.settings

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lorat.classschedule.data.ScheduleRepository
import com.lorat.classschedule.data.model.SectionTime
import com.lorat.classschedule.data.shiftTime
import com.lorat.classschedule.i18n.Lang
import com.lorat.classschedule.i18n.Text
import com.lorat.classschedule.ui.components.AppButton
import com.lorat.classschedule.ui.components.AppOutlinedButton
import com.lorat.classschedule.ui.components.AppSection
import com.lorat.classschedule.ui.components.AppTextField
import com.lorat.classschedule.ui.components.AppTopBar
import com.lorat.classschedule.ui.components.TopActionButton
import kotlinx.coroutines.launch

/** 上课时间: per-section start/end times. */
@Composable
fun SectionTimesScreen(repository: ScheduleRepository, onBack: () -> Unit) {
    val timetable by repository.timetable.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val rows = remember {
        timetable.sectionTimes.map { it.start to it.end }.toMutableStateList()
    }

    fun save() {
        val cleaned = rows.mapIndexed { index, (start, end) ->
            SectionTime(index + 1, start.trim().ifBlank { "08:00" }, end.trim().ifBlank { "08:45" })
        }
        scope.launch {
            repository.updateSectionTimes(cleaned)
            snackbar.showSnackbar(Lang.tr("已保存上课时间"))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            AppTopBar(title = "上课时间", onBack = onBack, actions = {
                TopActionButton("保存", primary = true, onClick = { save() })
            })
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
            Text(
                "24 小时制。默认时间表不可删除，可以逐节调整上下课时间。",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            AppSection("每节课的时间") {
                rows.forEachIndexed { index, (start, end) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f))
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            Modifier.size(32.dp).clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("${index + 1}", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                        AppTextField(
                            value = start,
                            onValueChange = { rows[index] = it to rows[index].second },
                            label = "开始",
                            modifier = Modifier.weight(1f),
                        )
                        AppTextField(
                            value = end,
                            onValueChange = { rows[index] = rows[index].first to it },
                            label = "结束",
                            modifier = Modifier.weight(1f),
                        )
                        if (rows.size > 1) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.errorContainer)
                                    .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f), CircleShape)
                                    .clickable { rows.removeAt(index) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text("×", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                AppOutlinedButton(
                    text = "新增一节",
                    onClick = {
                        val last = rows.lastOrNull()
                        val start = last?.let { shiftTime(it.second, 10) } ?: "08:00"
                        rows.add(start to shiftTime(start, 45))
                    },
                    modifier = Modifier.weight(1f),
                )
                AppButton(text = "保存", onClick = { save() }, modifier = Modifier.weight(1f))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}
