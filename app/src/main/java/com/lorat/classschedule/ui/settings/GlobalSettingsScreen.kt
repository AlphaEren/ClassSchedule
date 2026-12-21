@file:OptIn(ExperimentalMaterial3Api::class)

package com.lorat.classschedule.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lorat.classschedule.data.ScheduleRepository
import com.lorat.classschedule.data.currentWeekOf
import com.lorat.classschedule.data.model.DarkMode
import com.lorat.classschedule.i18n.Text
import com.lorat.classschedule.ui.components.AppConfirmDialog
import com.lorat.classschedule.ui.components.AppSection
import com.lorat.classschedule.ui.components.AppSliderRow
import com.lorat.classschedule.ui.components.AppSwitchRow
import com.lorat.classschedule.ui.components.AppTopBar
import com.lorat.classschedule.data.ClassReminderScheduler
import com.lorat.classschedule.data.ClassReminders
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
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var notificationUsable by remember { mutableStateOf(false) }
    var showNotifGuide by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    fun refreshNotificationState() {
        notificationUsable = ClassReminders.canPost(context) && ClassReminders.notificationsEnabled(context)
    }
    LaunchedEffect(Unit) { refreshNotificationState() }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshNotificationState()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val openNotificationSettings = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
        Unit
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        scope.launch {
            val cur = repository.timetable.value.appearance
            repository.updateAppearance(cur.copy(classReminder = granted))
            ClassReminderScheduler.reschedule(context)
            refreshNotificationState()
            if (!granted) showNotifGuide = true
        }
    }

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
    var lastBottomSpace by remember { mutableStateOf(appearance.extraBottomSpace) }
    LaunchedEffect(appearance.extraBottomSpace) {
        if (lastBottomSpace == appearance.extraBottomSpace) return@LaunchedEffect
        lastBottomSpace = appearance.extraBottomSpace
        delay(90)
        previewScroll.animateScrollTo(previewScroll.maxValue)
        delay(200)
        previewScroll.animateScrollTo(previewScroll.maxValue)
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
            snackbarHost = { SnackbarHost(snackbarHostState) },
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
                SettingsSliderRow("课表下方增加留白", appearance.extraBottomSpace, 0..200, " dp", step = 5) {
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

            AppSection("提醒") {
                AppSwitchRow(
                    title = "上课提醒",
                    subtitle = if (notificationUsable) "课前通过系统通知提醒" else "通知未开启，先在下方开启通知权限",
                    checked = appearance.classReminder,
                    onChange = { enabled ->
                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
                            android.content.pm.PackageManager.PERMISSION_GRANTED
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else if (enabled && !ClassReminders.notificationsEnabled(context)) {
                            scope.launch {
                                repository.updateAppearance(repository.timetable.value.appearance.copy(classReminder = false))
                                ClassReminderScheduler.reschedule(context)
                            }
                            showNotifGuide = true
                        } else {
                            scope.launch {
                                repository.updateAppearance(repository.timetable.value.appearance.copy(classReminder = enabled))
                                ClassReminderScheduler.reschedule(context)
                            }
                        }
                    },
                )
                SettingsNavRow(
                    title = "通知权限",
                    subtitle = if (notificationUsable) "已开启，点此可前往系统通知设置" else "未开启，点此前往系统设置开启通知",
                    value = if (notificationUsable) "已开启" else "未开启",
                    onClick = { openNotificationSettings() },
                )
                AppSliderRow(
                    title = "提前多久提醒",
                    value = appearance.reminderMinutes,
                    range = 0..120,
                    suffix = " 分钟",
                    step = 5,
                ) { minutes ->
                    scope.launch {
                        repository.updateAppearance(repository.timetable.value.appearance.copy(reminderMinutes = minutes))
                        ClassReminderScheduler.reschedule(context)
                    }
                }
                SettingsNavRow(
                    title = "发送测试提醒",
                    subtitle = "验证通知是否能正常弹出",
                    onClick = {
                        if (ClassReminders.postTest(context)) {
                            scope.launch { snackbarHostState.showSnackbar("已发送测试提醒，请下拉通知栏查看") }
                        } else {
                            showNotifGuide = true
                        }
                    },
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
    if (showNotifGuide) {
        AppConfirmDialog(
            title = "通知没有开启",
            message = "需要允许「课表助手」发送通知，才能收到上课提醒。请在系统设置里打开通知权限。",
            confirmText = "去设置",
            dismissText = "取消",
            destructive = false,
            onConfirm = {
                showNotifGuide = false
                openNotificationSettings()
            },
            onDismiss = { showNotifGuide = false },
        )
    }

}
