package com.lorat.classschedule.data

import com.lorat.classschedule.data.model.Course
import com.lorat.classschedule.data.model.Timetable
import com.lorat.classschedule.data.model.defaultSectionTimes
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Minimal iCalendar (RFC 5545) exporter: all course meetings become VEVENTs. */
object IcsIo {
    private const val CRLF = "\r\n"
    private val stampFormat = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")

    fun export(timetable: Timetable, now: LocalDateTime = LocalDateTime.now()): String {
        val zone = ZoneId.systemDefault()
        val stamp = utc(now, zone)
        val maxWeeks = maxOf(1, timetable.totalWeeks)
        val sections = defaultSectionTimes().associateBy { it.section } + timetable.sectionTimes.associateBy { it.section }
        val out = StringBuilder()
        fun line(text: String) { out.append(fold(text)).append(CRLF) }
        line("BEGIN:VCALENDAR")
        line("VERSION:2.0")
        line("PRODID:-//ClassSchedule//Timetable//CN")
        line("CALSCALE:GREGORIAN")
        line("X-WR-CALNAME:" + escape(timetable.semesterName.ifBlank { "课表" }))
        for (course in timetable.courses) {
            val weeks = if (course.weeks.isEmpty()) (1..maxWeeks).toList() else course.weeks.filter { it in 1..maxWeeks }
            val first = sections[course.startSection] ?: continue
            val last = sections[course.endSection] ?: first
            for (week in weeks) {
                val date = dateOfWeekDay(timetable, week, course.dayOfWeek)
                val start = LocalDateTime.of(date, parseTime(first.start) ?: LocalTime.of(8, 0))
                val end = LocalDateTime.of(date, parseTime(last.end) ?: start.toLocalTime().plusMinutes(45))
                    .let { if (it.isAfter(start)) it else start.plusMinutes(45) }
                line("BEGIN:VEVENT")
                line("UID:" + uid(course, date))
                line("DTSTAMP:" + stamp)
                line("DTSTART:" + utc(start, zone))
                line("DTEND:" + utc(end, zone))
                line("SUMMARY:" + escape(course.name))
                if (course.location.isNotBlank()) line("LOCATION:" + escape(course.location))
                val description = buildString {
                    if (course.teacher.isNotBlank()) append("老师：").append(course.teacher).append('\n')
                    if (course.note.isNotBlank()) append(course.note)
                }.trim()
                if (description.isNotEmpty()) line("DESCRIPTION:" + escape(description))
                line("END:VEVENT")
            }
        }
        line("END:VCALENDAR")
        return out.toString()
    }

    fun fileName(timetable: Timetable): String {
        val base = timetable.semesterName.ifBlank { "课表" }
            .replace(Regex("""[\\/:*?"<>|]"""), "_")
            .trim()
            .ifBlank { "课表" }
            .take(40)
        return "$base.ics"
    }

    private fun parseTime(text: String): LocalTime? = runCatching { LocalTime.parse(text.trim()) }.getOrNull()

    private fun uid(course: Course, date: LocalDate): String =
        "${course.id}-${date}-${course.startSection}@classschedule.local"

    private fun utc(value: LocalDateTime, zone: ZoneId): String =
        value.atZone(zone).withZoneSameInstant(ZoneOffset.UTC).format(stampFormat)

    /** RFC 5545 TEXT escaping. */
    private fun escape(text: String): String = text
        .replace("\\", "\\\\")
        .replace(";", "\\;")
        .replace(",", "\\,")
        .replace("\r\n", "\\n")
        .replace("\n", "\\n")
        .replace("\r", "\\n")

    /** Fold a content line at 75 UTF-8 octets per RFC 5545; continuations start with a space. */
    private fun fold(line: String): String {
        if (line.toByteArray(StandardCharsets.UTF_8).size <= 75) return line
        val out = StringBuilder()
        var current = StringBuilder()
        var currentBytes = 0
        var firstSegment = true
        for (ch in line) {
            val chBytes = ch.toString().toByteArray(StandardCharsets.UTF_8).size
            val limit = if (firstSegment) 75 else 74
            if (currentBytes + chBytes > limit) {
                if (!firstSegment) out.append(' ')
                out.append(current).append(CRLF)
                firstSegment = false
                current = StringBuilder()
                currentBytes = 0
            }
            current.append(ch)
            currentBytes += chBytes
        }
        if (!firstSegment) out.append(' ')
        out.append(current)
        return out.toString()
    }
}
