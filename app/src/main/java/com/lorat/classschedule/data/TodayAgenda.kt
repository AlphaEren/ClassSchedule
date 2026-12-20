package com.lorat.classschedule.data

import com.lorat.classschedule.data.model.Course
import com.lorat.classschedule.data.model.SectionTime
import com.lorat.classschedule.data.model.Timetable
import com.lorat.classschedule.data.model.defaultSectionTimes
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

/** One concrete class meeting placed on a calendar date with real clock times. */
data class AgendaClass(
    val course: Course,
    val start: LocalDateTime,
    val end: LocalDateTime,
) {
    val key: String get() = "${course.id}|$start"
}

data class TodayPlan(
    val date: LocalDate,
    /** Week number on that date, or null when the date is outside the semester. */
    val week: Int?,
    val classes: List<AgendaClass>,
    val current: AgendaClass?,
    val next: AgendaClass?,
    val tomorrowWeek: Int?,
    val tomorrow: List<AgendaClass>,
)

private fun mondayOfWeekOne(timetable: Timetable): LocalDate =
    semesterStartOrNow(timetable).with(DayOfWeek.MONDAY)

/** Week number whose Monday-based 7-day block contains [date]; null outside 1..totalWeeks. */
fun weekOfDate(timetable: Timetable, date: LocalDate): Int? {
    val total = maxOf(1, timetable.totalWeeks)
    val diff = ChronoUnit.DAYS.between(mondayOfWeekOne(timetable), date)
    val week = Math.floorDiv(diff, 7L).toInt() + 1
    return week.takeIf { it in 1..total }
}

/** Calendar date of [dayOfWeek] (1 = Monday .. 7 = Sunday) in [week]. */
fun dateOfWeekDay(timetable: Timetable, week: Int, dayOfWeek: Int): LocalDate =
    mondayOfWeekOne(timetable).plusWeeks((week - 1).toLong()).plusDays((dayOfWeek - 1).toLong())

private fun sectionTable(timetable: Timetable): Map<Int, SectionTime> {
    val defaults = defaultSectionTimes().associateBy { it.section }
    return defaults + timetable.sectionTimes.associateBy { it.section }
}

private fun clockOn(date: LocalDate, text: String, fallback: LocalTime): LocalDateTime {
    val time = runCatching { LocalTime.parse(text.trim()) }.getOrNull() ?: fallback
    return date.atTime(time)
}

/** Classes that actually happen on [date], sorted by start time. */
fun agendaForDate(timetable: Timetable, date: LocalDate): List<AgendaClass> {
    val week = weekOfDate(timetable, date) ?: return emptyList()
    val day = date.dayOfWeek.value
    val sections = sectionTable(timetable)
    return timetable.courses
        .filter { it.dayOfWeek == day && it.matchesWeek(week) }
        .mapNotNull { course ->
            val first = sections[course.startSection] ?: return@mapNotNull null
            val last = sections[course.endSection] ?: first
            val start = clockOn(date, first.start, LocalTime.of(8, 0))
            val end = clockOn(date, last.end, start.toLocalTime().plusMinutes(45))
            AgendaClass(course, start, if (end.isAfter(start)) end else start.plusMinutes(45))
        }
        .sortedWith(compareBy({ it.start }, { it.course.name }))
}

fun todayPlan(timetable: Timetable, now: LocalDateTime = LocalDateTime.now()): TodayPlan {
    val today = now.toLocalDate()
    val classes = agendaForDate(timetable, today)
    val current = classes.firstOrNull { !now.isBefore(it.start) && now.isBefore(it.end) }
    val next = classes.firstOrNull { it.start.isAfter(now) } ?: if (current == null) classes.firstOrNull() else null
    val tomorrow = today.plusDays(1)
    return TodayPlan(
        date = today,
        week = weekOfDate(timetable, today),
        classes = classes,
        current = current,
        next = next,
        tomorrowWeek = weekOfDate(timetable, tomorrow),
        tomorrow = agendaForDate(timetable, tomorrow),
    )
}

data class ReminderSlot(
    val occurrence: AgendaClass,
    val triggerAt: LocalDateTime,
)

/**
 * The next reminder that should fire after [from]: the first class whose
 * start minus [leadMinutes] is still in the future. Scans at most [days] ahead.
 */
fun nextReminder(
    timetable: Timetable,
    from: LocalDateTime = LocalDateTime.now(),
    leadMinutes: Int = 15,
    days: Int = 21,
): ReminderSlot? {
    if (!timetable.appearance.classReminder) return null
    val lead = leadMinutes.coerceIn(0, 120).toLong()
    val today = from.toLocalDate()
    for (offset in 0..days.coerceAtLeast(1)) {
        val date = today.plusDays(offset.toLong())
        val due = agendaForDate(timetable, date)
            .map { ReminderSlot(it, it.start.minusMinutes(lead)) }
            .filter { it.triggerAt.isAfter(from) }
            .minByOrNull { it.triggerAt }
        if (due != null) return due
    }
    return null
}
