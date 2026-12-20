package com.lorat.classschedule.ui.today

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lorat.classschedule.data.AgendaClass
import com.lorat.classschedule.data.ScheduleRepository
import com.lorat.classschedule.data.TodayPlan
import com.lorat.classschedule.data.todayPlan
import com.lorat.classschedule.data.model.Timetable
import com.lorat.classschedule.i18n.Text
import com.lorat.classschedule.ui.autoColorMap
import com.lorat.classschedule.ui.components.AppSection
import com.lorat.classschedule.ui.components.AppTopBar
import com.lorat.classschedule.ui.courseColorFor
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private val TodayTimeFormat = DateTimeFormatter.ofPattern("HH:mm")

/** 「今日」page: today's classes, what is on now and what comes next. */
@Composable
fun TodayScreen(
    repository: ScheduleRepository,
    onBack: () -> Unit,
    onOpenCourse: (String) -> Unit,
) {
    val timetable by repository.timetable.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            now = LocalDateTime.now()
        }
    }
    val plan = remember(timetable, now) { todayPlan(timetable, now) }
    val appearance = timetable.appearance

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { AppTopBar(title = "今日", onBack = onBack) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            TodayHeader(plan, timetable)
            HighlightCard(plan, timetable, now, onOpenCourse)
            AppSection(title = "今日课程") {
                val autoColors = autoColorMap(plan.classes.map { it.course.name })
                if (plan.classes.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "今天没有课，好好休息",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        plan.classes.forEach { item ->
                            TodayClassRow(
                                item = item,
                                now = now,
                                autoColors = autoColors,
                                onClick = { onOpenCourse(item.course.groupKey) },
                            )
                        }
                    }
                }
            }
            AppSection(title = "明天") {
                val autoColors = autoColorMap(plan.tomorrow.map { it.course.name })
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (plan.tomorrow.isEmpty()) {
                        Text(
                            text = "明天没有课",
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp),
                        )
                    } else {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            plan.tomorrow.forEach { item ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(
                                                courseColorFor(
                                                    item.course.colorIndex,
                                                    item.course.name,
                                                    autoColors,
                                                ),
                                            ),
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "${item.start.format(TodayTimeFormat)}  ${item.course.name}",
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    if (item.course.location.isNotBlank()) {
                                        Text(
                                            text = item.course.location,
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            if (appearance.showEmptyImage && timetable.courses.isEmpty()) {
                Text(
                    text = "还没有课程，回到课表页导入或手动添加。",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun TodayHeader(plan: TodayPlan, timetable: Timetable) {
    val date = plan.date
    val weekday = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "周一"
        DayOfWeek.TUESDAY -> "周二"
        DayOfWeek.WEDNESDAY -> "周三"
        DayOfWeek.THURSDAY -> "周四"
        DayOfWeek.FRIDAY -> "周五"
        DayOfWeek.SATURDAY -> "周六"
        DayOfWeek.SUNDAY -> "周日"
    }
    val week = plan.week
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = "${date.monthValue} 月 ${date.dayOfMonth} 日",
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = weekday,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.weight(1f))
            if (week != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        text = "第 $week 周",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
        val total = maxOf(1, timetable.totalWeeks)
        val progress = (week ?: 0).toFloat() / total.toFloat()
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(50)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
        )
        Text(
            text = if (week == null) {
                "不在学期内 · 共 $total 周"
            } else {
                "第 $week / $total 周 · ${timetable.semesterName.ifBlank { "本学期" }}"
            },
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun HighlightCard(
    plan: TodayPlan,
    timetable: Timetable,
    now: LocalDateTime,
    onOpenCourse: (String) -> Unit,
) {
    val current = plan.current
    val next = plan.next
    val target = current ?: next
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (target == null) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "下一节课",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    "今天已经没有课了",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val tomorrow = plan.tomorrow.firstOrNull()
                Text(
                    text = if (tomorrow != null) {
                        "明天 ${tomorrow.start.format(TodayTimeFormat)} 开始上《${tomorrow.course.name}》"
                    } else {
                        "明天也没有课"
                    },
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            val autoColors = autoColorMap(timetable.courses.map { it.name })
            val color = courseColorFor(target.course.colorIndex, target.course.name, autoColors)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenCourse(target.course.groupKey) }
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = if (current != null) "正在上课" else "下一节课",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = color,
                    )
                    Spacer(Modifier.weight(1f))
                    Text(
                        text = countdown(now, current ?: target),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Text(
                    text = target.course.name,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${target.start.format(TodayTimeFormat)} – ${target.end.format(TodayTimeFormat)}",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val details = listOf(target.course.location, target.course.teacher).filter { it.isNotBlank() }
                if (details.isNotEmpty()) {
                    Text(
                        text = details.joinToString(" · "),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun countdown(now: LocalDateTime, target: AgendaClass): String {
    val active = !now.isBefore(target.start) && now.isBefore(target.end)
    if (active) {
        val minutes = Duration.between(now, target.end).toMinutes().coerceAtLeast(0)
        return "还剩 $minutes 分钟"
    }
    val minutes = Duration.between(now, target.start).toMinutes().coerceAtLeast(0)
    return when {
        minutes >= 60 -> "还有 ${minutes / 60} 小时 ${minutes % 60} 分"
        minutes > 0 -> "还有 $minutes 分钟"
        else -> "即将开始"
    }
}

@Composable
private fun TodayClassRow(
    item: AgendaClass,
    now: LocalDateTime,
    autoColors: Map<String, Color>,
    onClick: () -> Unit,
) {
    val ended = now.isAfter(item.end)
    val active = !now.isBefore(item.start) && now.isBefore(item.end)
    val color = courseColorFor(item.course.colorIndex, item.course.name, autoColors)
    val alpha = if (ended) 0.55f else 1f
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = if (active) androidx.compose.foundation.BorderStroke(1.dp, color.copy(alpha = 0.6f)) else null,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.width(46.dp)) {
                Text(
                    text = item.start.format(TodayTimeFormat),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                )
                Text(
                    text = item.end.format(TodayTimeFormat),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                )
            }
            Box(
                Modifier
                    .padding(horizontal = 8.dp)
                    .width(3.dp)
                    .height(36.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color.copy(alpha = alpha)),
            )
            Column(Modifier.weight(1f)) {
                Text(
                    text = item.course.name,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val details = listOf(item.course.location, item.course.teacher).filter { it.isNotBlank() }
                if (details.isNotEmpty()) {
                    Text(
                        text = details.joinToString(" · "),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (ended) {
                Text(
                    text = "已结束",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (active) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(color.copy(alpha = 0.15f))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                ) {
                    Text(text = "上课中", fontSize = 10.sp, color = color)
                }
            }
        }
    }
}
