@file:OptIn(ExperimentalMaterial3Api::class)

package com.lorat.classschedule.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lorat.classschedule.data.ScheduleRepository
import com.lorat.classschedule.data.currentWeekOf
import com.lorat.classschedule.data.model.DarkMode
import com.lorat.classschedule.i18n.Text
import com.lorat.classschedule.ui.components.AppSection
import com.lorat.classschedule.ui.components.AppSwitchRow
import com.lorat.classschedule.ui.components.AppTopBar
import com.lorat.classschedule.ui.timetable.TimetableGrid
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 全局设置 — the switches that are not part of one timetable's look. */
@Composable
fun GlobalSettingsScreen(
    repository: ScheduleRepository,
    onBack: () -> Unit,
    onOpenScheduleSettings: () -> Unit,
    onAbout: () -> Unit,
) {
    val timetable by repository.timetable.collectAsStateWithLifecycle()
    val appearance = timetable.appearance
    val scope = rememberCoroutineScope()
    val currentWeek = currentWeekOf(timetable)
    val previewScroll = rememberScrollState()

    // 调整外观时整页淡出，露出背后的真实课表，实时看效果
    var flashPreviewing by remember { mutableStateOf(false) }
    var firstAppearance by remember { mutableStateOf(true) }
    LaunchedEffect(appearance) {
        if (firstAppearance) {
            firstAppearance = false
            return@LaunchedEffect
        }
        flashPreviewing = true
        delay(500)
        flashPreviewing = false
    }
    val previewAlpha by animateFloatAsState(
        targetValue = if (flashPreviewing) 0.30f else 1f,
        animationSpec = tween(260),
        label = "previewAlpha",
    )
    val previewGridAlpha by animateFloatAsState(
        targetValue = if (flashPreviewing) 1f else 0f,
        animationSpec = tween(260),
        label = "previewGridAlpha",
    )
    val previewBg by animateColorAsState(
        targetValue = if (flashPreviewing) Color.Transparent else MaterialTheme.colorScheme.background,
        animationSpec = tween(260),
        label = "previewBg",
    )

    Box(Modifier.fillMaxSize()) {
        if (previewGridAlpha > 0.001f) {
            TimetableGrid(
                timetable = timetable,
                week = currentWeek,
                today = LocalDate.now(),
                scrollState = previewScroll,
                onWeekChange = {},
                onCourseClick = { _, _ -> },
                onCourseLongClick = {},
                onEmptyLongPress = { _, _ -> },
                modifier = Modifier.fillMaxSize().alpha(previewGridAlpha),
            )
        }
        Scaffold(
            modifier = Modifier.fillMaxSize().alpha(previewAlpha),
            containerColor = previewBg,
            topBar = { AppTopBar(title = "全局设置", onBack = onBack) },
        ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppSection("显示") {
                SettingsChoiceRow(
                    title = "显示主题",
                    options = listOf(
                        DarkMode.SYSTEM to "跟随系统",
                        DarkMode.LIGHT to "浅色",
                        DarkMode.DARK to "深色",
                    ),
                    selected = appearance.darkMode,
                    onSelect = { scope.launch { repository.updateAppearance(appearance.copy(darkMode = it)) } },
                )
                AppSwitchRow(
                    title = "显示周六周日",
                    checked = appearance.showWeekend,
                    onChange = { scope.launch { repository.updateAppearance(appearance.copy(showWeekend = it)) } },
                )
                SettingsSliderRow("课表下方增加留白", appearance.extraBottomSpace, 0..200, " dp") {
                    scope.launch { repository.updateAppearance(appearance.copy(extraBottomSpace = it)) }
                }
                AppSwitchRow(
                    title = "显示空视图图片",
                    subtitle = "课表没有课程时显示占位提示",
                    checked = appearance.showEmptyImage,
                    onChange = { scope.launch { repository.updateAppearance(appearance.copy(showEmptyImage = it)) } },
                )
            }

            AppSection("课表") {
                SettingsNavRow(
                    title = "课表设置",
                    subtitle = "课表数据与课表外观",
                    onClick = onOpenScheduleSettings,
                )
                AppSwitchRow(
                    title = "自动检查更新",
                    subtitle = "打开 App 时静默刷新一次课表（需要教务登录态）",
                    checked = appearance.autoCheckUpdate,
                    onChange = { scope.launch { repository.updateAppearance(appearance.copy(autoCheckUpdate = it)) } },
                )
            }

            AppSection("其它") {
                SettingsChoiceRow(
                    title = "语言",
                    options = listOf(
                        0 to "跟随系统",
                        1 to "简体中文",
                        2 to "English",
                    ),
                    selected = appearance.language,
                    onSelect = { scope.launch { repository.updateAppearance(appearance.copy(language = it)) } },
                )
                SettingsNavRow(title = "关于", onClick = onAbout)
            }

            Text(
                "所有数据只保存在本机，卸载 App 即删除。",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp),
            )
            Spacer(Modifier.height(24.dp))
        }
        }
    }
}
