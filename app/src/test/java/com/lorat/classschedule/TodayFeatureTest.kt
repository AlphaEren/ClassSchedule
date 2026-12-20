package com.lorat.classschedule

import com.lorat.classschedule.data.IcsIo
import com.lorat.classschedule.data.ShareCode
import com.lorat.classschedule.data.agendaForDate
import com.lorat.classschedule.data.dateOfWeekDay
import com.lorat.classschedule.data.todayPlan
import com.lorat.classschedule.data.weekOfDate
import com.lorat.classschedule.data.model.Course
import com.lorat.classschedule.data.model.Timetable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class TodayFeatureTest {
    private val geometry = Course(
        id = "c1", name = "工程力学", teacher = "张老师", location = "A101",
        dayOfWeek = 1, startSection = 1, endSection = 2, weeks = listOf(1, 2, 3), groupId = "g1",
    )
    private val physics = Course(
        id = "c2", name = "大学物理", teacher = "李老师", location = "B202",
        dayOfWeek = 2, startSection = 3, endSection = 4, weeks = listOf(1, 2), groupId = "g2",
    )
    private val timetable = Timetable(
        semesterName = "测试学期", semesterStartDate = "2026-09-07", totalWeeks = 16,
        courses = listOf(geometry, physics),
    )

    @Test
    fun `week of date starts at semester start`() {
        assertEquals(1, weekOfDate(timetable, LocalDate.of(2026, 9, 7)))
        assertEquals(2, weekOfDate(timetable, LocalDate.of(2026, 9, 14)))
        assertEquals(3, weekOfDate(timetable, LocalDate.of(2026, 9, 27)))
        assertNull(weekOfDate(timetable, LocalDate.of(2026, 9, 6)))
        assertNull(weekOfDate(timetable, LocalDate.of(2027, 3, 1)))
    }

    @Test
    fun `agenda resolves dates and times for one day`() {
        val day = dateOfWeekDay(timetable, 1, 1)
        assertEquals(LocalDate.of(2026, 9, 7), day)
        val items = agendaForDate(timetable, day)
        assertEquals(1, items.size)
        assertEquals(LocalDateTime.of(2026, 9, 7, 8, 0), items[0].start)
        assertEquals(LocalDateTime.of(2026, 9, 7, 9, 40), items[0].end)
    }

    @Test
    fun `today plan knows current next and tomorrow`() {
        val during = todayPlan(timetable, LocalDateTime.of(2026, 9, 7, 8, 10))
        assertNotNull(during.current)
        assertEquals("工程力学", during.current?.course?.name)
        assertNull(during.next)
        assertEquals(1, during.tomorrow.size)

        val before = todayPlan(timetable, LocalDateTime.of(2026, 9, 7, 7, 30))
        assertNull(before.current)
        assertEquals("工程力学", before.next?.course?.name)
    }

    @Test
    fun `ics export contains one event per course week`() {
        val ics = IcsIo.export(timetable, LocalDateTime.of(2026, 9, 1, 12, 0))
        assertTrue(ics.startsWith("BEGIN:VCALENDAR\r\n"))
        assertTrue(ics.contains("SUMMARY:工程力学"))
        assertEquals(5, Regex("BEGIN:VEVENT").findAll(ics).count())
        assertTrue(ics.contains("DTSTART:"))
        assertTrue(ics.contains("DTEND:"))
    }

    @Test
    fun `share code round trips and keeps groups`() {
        val code = ShareCode.encode(timetable)
        assertTrue(ShareCode.looksLike(code))
        val shared = ShareCode.decode(code)
        assertNotNull(shared)
        assertEquals(2, shared?.courses?.size)
        val restored = ShareCode.toTimetable(shared!!)
        assertEquals(2, restored.courses.size)
        assertEquals("工程力学", restored.courses.first().name)
        assertEquals("张老师", restored.courses.first().teacher)
        assertEquals(listOf("工程力学", "大学物理"), restored.courses.map { it.name })
        assertTrue(restored.courses.first().groupKey.startsWith("shared-"))
        val multi = timetable.copy(courses = timetable.courses + geometry.copy(id = "c3", dayOfWeek = 3))
        val restoredMulti = ShareCode.toTimetable(ShareCode.decode(ShareCode.encode(multi))!!)
        assertEquals(1, restoredMulti.courses.filter { it.name == "工程力学" }.map { it.groupKey }.distinct().size)
    }
}
