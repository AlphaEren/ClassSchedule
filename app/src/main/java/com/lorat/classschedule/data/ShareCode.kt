package com.lorat.classschedule.data

import com.lorat.classschedule.data.model.Appearance
import com.lorat.classschedule.data.model.Course
import com.lorat.classschedule.data.model.SectionTime
import com.lorat.classschedule.data.model.Timetable
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.util.Base64
import java.util.zip.Deflater
import java.util.zip.Inflater

/** Shareable timetable payload: content only, no ids, school or appearance. */
@Serializable
data class SharedSchedule(
    val name: String = "",
    val semesterStartDate: String = "",
    val totalWeeks: Int = 20,
    val sectionTimes: List<SectionTime> = emptyList(),
    val courses: List<SharedCourse> = emptyList(),
)

@Serializable
data class SharedCourse(
    val name: String,
    val teacher: String = "",
    val location: String = "",
    val dayOfWeek: Int,
    val startSection: Int,
    val endSection: Int,
    val weeks: List<Int> = emptyList(),
    val groupKey: String = "",
)

object ShareCode {
    private const val PREFIX = "CS1:"
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    fun looksLike(text: String): Boolean = text.looksLikeShareCode()

    fun encode(timetable: Timetable, maxBytes: Int = 0): String {
        val groups = buildMap<String, String> {
            timetable.courses.forEach { c -> putIfAbsent(c.groupKey, "g${size}") }
        }
        val payload = SharedSchedule(
            name = timetable.semesterName,
            semesterStartDate = timetable.semesterStartDate,
            totalWeeks = timetable.totalWeeks,
            sectionTimes = timetable.sectionTimes,
            courses = timetable.courses.map { c ->
                SharedCourse(
                    name = c.name,
                    teacher = c.teacher,
                    location = c.location,
                    dayOfWeek = c.dayOfWeek,
                    startSection = c.startSection,
                    endSection = c.endSection,
                    weeks = c.weeks,
                    groupKey = groups[c.groupKey] ?: c.groupKey,
                )
            },
        )
        return PREFIX + Base64.getUrlEncoder().withoutPadding().encodeToString(compress(json.encodeToString(SharedSchedule.serializer(), payload).toByteArray(Charsets.UTF_8)))
    }

    fun decode(text: String): SharedSchedule? = runCatching {
        val body = text.trim().substringAfter(PREFIX)
        if (body.isBlank()) return null
        val raw = Base64.getUrlDecoder().decode(body.replace(Regex("""\s+"""), ""))
        val decoded = json.decodeFromString(SharedSchedule.serializer(), inflate(raw))
        decoded.takeIf { it.courses.isNotEmpty() }
    }.getOrNull()

    /** Convert a shared payload into a fresh timetable (ids regenerated, default appearance). */
    fun toTimetable(shared: SharedSchedule): Timetable {
        val keys = shared.courses.map { it.groupKey }.distinct()
        val groupIds = keys.associateWith { "shared-$it" }
        val courses = shared.courses.mapIndexed { index, c ->
            val gid = groupIds[c.groupKey] ?: "shared-${c.groupKey}"
            Course(
                id = "$gid-$index",
                name = c.name,
                teacher = c.teacher,
                location = c.location,
                dayOfWeek = c.dayOfWeek,
                startSection = c.startSection,
                endSection = c.endSection,
                weeks = c.weeks,
                groupId = gid,
            )
        }
        return Timetable(
            semesterName = shared.name,
            semesterStartDate = shared.semesterStartDate,
            totalWeeks = shared.totalWeeks.coerceIn(1, 30),
            sectionTimes = shared.sectionTimes,
            courses = courses,
            appearance = Appearance(),
        )
    }

    private fun compress(raw: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.BEST_COMPRESSION)
        deflater.setInput(raw)
        deflater.finish()
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(1024)
        while (!deflater.finished()) {
            val n = deflater.deflate(buffer)
            if (n <= 0) break
            out.write(buffer, 0, n)
        }
        deflater.end()
        return out.toByteArray()
    }

    private fun inflate(raw: ByteArray): String {
        val inflater = Inflater()
        inflater.setInput(raw)
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(1024)
        while (!inflater.finished()) {
            val n = inflater.inflate(buffer)
            if (n == 0) {
                if (inflater.needsInput() || inflater.needsDictionary()) break
                continue
            }
            out.write(buffer, 0, n)
        }
        inflater.end()
        return out.toString(Charsets.UTF_8.name())
    }
}

fun String.looksLikeShareCode(): Boolean = trimStart().startsWith("CS1:") && length > 12
