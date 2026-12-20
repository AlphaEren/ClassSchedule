package com.lorat.classschedule.data

import android.content.Context
import com.lorat.classschedule.data.model.Appearance
import com.lorat.classschedule.data.model.Course
import com.lorat.classschedule.data.model.School
import com.lorat.classschedule.data.model.SectionTime
import com.lorat.classschedule.data.model.Timetable
import com.lorat.classschedule.data.model.TimetableStore
import com.lorat.classschedule.data.model.defaultSectionTimes
import com.lorat.classschedule.widget.NextClassWidgetProvider
import com.lorat.classschedule.widget.TodayWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

/** 最多保留多少份课表（含当前），超出后按创建时间淘汰最老的历史。 */
private const val MAX_TIMETABLES = 20

/**
 * Single source of truth for the locally stored timetables.
 *
 * 所有课表都放在 `files/timetables.json`（[TimetableStore]）里，主页只显示 active 的那一份；
 * 旧版本的单文件 `timetable.json` 会在首次启动时自动迁移成第一份课表，文件本身留着当备份。
 */
class ScheduleRepository(context: Context) {

    private val appContext = context.applicationContext
    private val legacyFile = File(context.filesDir, "timetable.json")
    private val storeFile = File(context.filesDir, "timetables.json")
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    private val initial = loadStore()
    private val _store = MutableStateFlow(initial)
    val store: StateFlow<TimetableStore> = _store.asStateFlow()

    private val _timetable = MutableStateFlow(initial.active())
    val timetable: StateFlow<Timetable> = _timetable.asStateFlow()

    /** 全部课表（当前 + 历史），按创建时间排序。 */
    private val _timetables = MutableStateFlow(initial.items)
    val timetables: StateFlow<List<Timetable>> = _timetables.asStateFlow()

    /** 备注会频繁连写（切范围时先存旧范围），串行化避免两次写互相覆盖。 */
    private val noteLock = Mutex()

    /** 外观滑块会连续回调：先更新内存，稍后合并写盘并刷新小部件，避免拖动掉帧。 */
    private val appearanceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var appearanceSaveJob: Job? = null

    private fun loadStore(): TimetableStore {
        val decoded = runCatching {
            if (storeFile.exists()) json.decodeFromString(TimetableStore.serializer(), storeFile.readText()) else null
        }.getOrElse {
            AppLog.e("Storage", "课表列表读取失败，已另存为 timetables.unreadable.json", it)
            runCatching { storeFile.copyTo(File(storeFile.parentFile, "timetables.unreadable.json"), overwrite = true) }
            null
        }
        if (decoded != null && decoded.items.isNotEmpty()) return normalize(decoded)

        // 迁移：以前只有一个课表文件，把它当成第一份课表
        val legacy = runCatching {
            if (legacyFile.exists()) json.decodeFromString(Timetable.serializer(), legacyFile.readText()) else null
        }.getOrNull()
        val now = System.currentTimeMillis()
        val first = if (legacy != null) {
            legacy.copy(
                id = legacy.id.ifBlank { UUID.randomUUID().toString() },
                createdAt = legacy.createdAt.takeIf { it > 0 } ?: legacy.lastUpdatedAt.takeIf { it > 0 } ?: now,
            )
        } else {
            Timetable(
                id = UUID.randomUUID().toString(),
                createdAt = now,
                sectionTimes = defaultSectionTimes(),
            )
        }
        val store = TimetableStore(activeId = first.id, items = listOf(first))
        persistNow(store)
        return store
    }

    private fun normalize(store: TimetableStore): TimetableStore {
        val now = System.currentTimeMillis()
        val seen = mutableSetOf<String>()
        val items = store.items.map { item ->
            var id = item.id.ifBlank { UUID.randomUUID().toString() }
            while (!seen.add(id)) id = UUID.randomUUID().toString()
            item.copy(id = id, createdAt = item.createdAt.takeIf { it > 0 } ?: now)
        }
        val active = items.firstOrNull { it.id == store.activeId } ?: items.firstOrNull()
        return TimetableStore(activeId = active?.id.orEmpty(), items = items)
    }

    private fun persistNow(value: TimetableStore) {
        runCatching {
            storeFile.writeText(json.encodeToString(TimetableStore.serializer(), value))
        }.onFailure { AppLog.e("Storage", "课表列表写入失败", it) }
    }

    private fun commit(value: TimetableStore) {
        appearanceSaveJob?.cancel()
        _store.value = value
        _timetable.value = value.active()
        _timetables.value = value.items
        persistNow(value)
        // Keep the home-screen widgets and class reminders in step with the app.
        refreshSideEffects()
    }

    private fun refreshSideEffects() {
        TodayWidgetProvider.refresh(appContext)
        NextClassWidgetProvider.refresh(appContext)
        ClassReminderScheduler.reschedule(appContext)
    }

    suspend fun save(value: Timetable) = withContext(Dispatchers.IO) {
        val current = _store.value
        val base = current.items.firstOrNull { it.id == value.id }
            ?: current.items.firstOrNull { it.id == current.activeId }
        val id = value.id.ifBlank { base?.id ?: UUID.randomUUID().toString() }
        val createdAt = value.createdAt.takeIf { it > 0 } ?: base?.createdAt ?: System.currentTimeMillis()
        val next = value.copy(id = id, createdAt = createdAt)
        val items = if (current.items.any { it.id == id }) {
            current.items.map { if (it.id == id) next else it }
        } else {
            current.items + next
        }
        commit(TimetableStore(activeId = id, items = prune(items, id)))
    }

    private fun prune(items: List<Timetable>, activeId: String): List<Timetable> {
        if (items.size <= MAX_TIMETABLES) return items
        val active = items.filter { it.id == activeId }
        val others = items.filter { it.id != activeId }.sortedByDescending { it.createdAt }
        return (active + others.take((MAX_TIMETABLES - 1).coerceAtLeast(1))).sortedBy { it.createdAt }
    }

    suspend fun setSchool(school: School) = save(_timetable.value.copy(school = school))

    /** Remember the exact timetable page so background refresh can load it directly. */
    suspend fun setRefreshUrl(url: String) {
        val current = _timetable.value.school ?: return
        if (url.isBlank() || url == current.refreshUrl) return
        save(_timetable.value.copy(school = current.copy(refreshUrl = url)))
    }

    /** Replace the imported courses and stamp the update time. */
    suspend fun replaceCourses(courses: List<Course>) = save(
        _timetable.value.copy(courses = courses, lastUpdatedAt = System.currentTimeMillis()),
    )

    suspend fun updateConfig(semesterStartDate: String, totalWeeks: Int) = save(
        _timetable.value.copy(
            semesterStartDate = semesterStartDate,
            totalWeeks = totalWeeks.coerceIn(1, 30),
        ),
    )

    suspend fun updateSemester(semesterName: String, semesterStartDate: String, totalWeeks: Int) = save(
        _timetable.value.copy(
            semesterName = semesterName,
            semesterStartDate = semesterStartDate,
            totalWeeks = totalWeeks.coerceIn(1, 30),
        ),
    )

    suspend fun updateAppearance(appearance: Appearance) {
        val current = _store.value
        val base = current.items.firstOrNull { it.id == current.activeId } ?: _timetable.value
        val next = base.copy(appearance = appearance)
        val items = current.items.map { if (it.id == next.id) next else it }
        val store = TimetableStore(activeId = next.id, items = items)
        _store.value = store
        _timetable.value = next
        _timetables.value = items
        appearanceSaveJob?.cancel()
        appearanceSaveJob = appearanceScope.launch {
            delay(240)
            persistNow(store)
            refreshSideEffects()
        }
    }

    /**
     * 修改当前周: shift the semester start date so that [target] is the week containing today.
     */
    suspend fun setCurrentWeek(target: Int, today: java.time.LocalDate = java.time.LocalDate.now()) {
        val current = _timetable.value
        val week = target.coerceIn(1, maxOf(1, current.totalWeeks))
        val start = today.minusDays(((week - 1) * 7 + today.dayOfWeek.value - 1).toLong())
        save(current.copy(semesterStartDate = start.toString()))
    }

    suspend fun updateSectionTimes(sectionTimes: List<SectionTime>) {
        val cleaned = sanitizeSections(sectionTimes)
        if (cleaned.isEmpty()) return
        save(_timetable.value.copy(sectionTimes = cleaned))
    }

    private fun sanitizeSections(sectionTimes: List<SectionTime>): List<SectionTime> = sectionTimes
        .filter { it.section >= 1 }
        .distinctBy { it.section }
        .sortedBy { it.section }
        .mapIndexed { index, st -> st.copy(section = index + 1) }

    /**
     * Apply an imported timetable. Besides the courses, an academic system often knows its own
     * bell schedule, the first Monday of the term and which week "today" is in — take all of it,
     * so the app stops guessing the current week and shows the real 上课时间.
     */
    suspend fun applyImport(
        courses: List<Course>,
        sectionTimes: List<SectionTime> = emptyList(),
        semesterStart: String = "",
        currentWeek: Int = 0,
        weekCount: Int = 0,
        archivePrevious: Boolean = false,
    ) {
        val current = _timetable.value
        // 手动导入前把旧内容留一份到历史课表，避免覆盖后找不回来
        if (archivePrevious && current.courses.isNotEmpty() && current.courses != courses) {
            archiveCurrent()
        }
        var next = current.copy(courses = courses, lastUpdatedAt = System.currentTimeMillis())
        val sections = sanitizeSections(sectionTimes)
        if (sections.isNotEmpty()) next = next.copy(sectionTimes = sections)
        val weeks = maxOf(next.totalWeeks, weekCount, currentWeek).coerceIn(1, 30)
        next = next.copy(totalWeeks = weeks)
        if (semesterStart.isNotBlank()) next = next.copy(semesterStartDate = semesterStart)
        save(next)
        // 「今天是第 N 周」以教务为准：用它把学期开始日期锚定好，之后每周自动推进。
        val target = currentWeek.coerceAtMost(weeks)
        if (target > 0 && currentWeekOf(_timetable.value) != target) setCurrentWeek(target)
    }

    /**
     * Create or update one course together with all of its meetings.
     * [key] is the group being edited, or null/blank for a new course.
     */
    suspend fun saveCourseGroup(
        key: String?,
        name: String,
        teacher: String,
        location: String,
        colorIndex: Int,
        slots: List<Course>,
        credit: String = "",
        note: String = "",
    ) {
        val current = _timetable.value
        val groupId = key?.takeIf { it.isNotBlank() } ?: UUID.randomUUID().toString()
        val kept = if (key.isNullOrBlank()) current.courses else current.courses.filterNot { it.groupKey == key }
        val fresh = slots.mapIndexed { index, slot ->
            slot.copy(
                id = "$groupId-$index",
                groupId = groupId,
                name = name.trim(),
                // Teacher/location may differ per 时间段; the group-level values are defaults.
                teacher = slot.teacher.ifBlank { teacher.trim() },
                location = slot.location.ifBlank { location.trim() },
                colorIndex = colorIndex,
                credit = credit.trim(),
                note = note.trim(),
            )
        }
        save(current.copy(courses = kept + fresh))
    }

    suspend fun deleteCourseGroup(key: String) {
        val current = _timetable.value
        save(current.copy(courses = current.courses.filterNot { it.groupKey == key }))
    }

    /** 只删掉「某天某节」这一周的一次课，其余周次和其它时间段都保留。 */
    suspend fun deleteSlotWeek(key: String, day: Int, start: Int, end: Int, week: Int) {
        val current = _timetable.value
        val match = { c: Course -> c.groupKey == key && c.dayOfWeek == day && c.startSection == start && c.endSection == end }
        val targets = current.courses.filter(match)
        if (targets.isEmpty()) return
        val kept = targets.withoutWeek(week, current.totalWeeks)
        save(current.copy(courses = current.courses.filterNot(match) + kept))
    }

    /** 删掉「某天某节」这个时间段的全部周次，同一门课的其它时间段保留。 */
    suspend fun deleteCourseSlot(key: String, day: Int, start: Int, end: Int) {
        val current = _timetable.value
        save(
            current.copy(
                courses = current.courses.filterNot {
                    it.groupKey == key && it.dayOfWeek == day && it.startSection == start && it.endSection == end
                },
            ),
        )
    }

    /** 写备注：onlyThisWeek 时只覆盖这一周，否则写整门课。 */
    suspend fun setNote(
        key: String,
        day: Int,
        start: Int,
        end: Int,
        week: Int,
        note: String,
        onlyThisWeek: Boolean,
    ) = noteLock.withLock {
        val current = _timetable.value
        val updated = if (onlyThisWeek) {
            current.courses.withWeekNote(key, day, start, end, week, note)
        } else {
            current.courses.withSlotNote(key, day, start, end, note)
        }
        save(current.copy(courses = updated))
    }

    /** 复制整门课，名字后面加 [nameSuffix]，返回新分组的 key（方便直接打开编辑）。 */
    suspend fun duplicateCourseGroup(key: String, nameSuffix: String): String? {
        val current = _timetable.value
        val slots = current.courses.filter { it.groupKey == key }
        if (slots.isEmpty()) return null
        val group = UUID.randomUUID().toString()
        val copies = slots.mapIndexed { index, slot ->
            slot.copy(id = "$group-$index", groupId = group, name = slot.name + nameSuffix)
        }
        save(current.copy(courses = current.courses + copies))
        return group
    }

    suspend fun loadDemo() = save(demoTimetable())

    /**
     * 从备份文件恢复：永远作为一份**新**课表加入列表，不覆盖当前课表，
     * 这样以前的课表还能在历史里随时切回来。
     */
    suspend fun restoreBackup(value: Timetable): String = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val restored = value.copy(
            id = UUID.randomUUID().toString(),
            createdAt = now,
            semesterName = value.semesterName.ifBlank { "恢复的课表" },
        )
        val current = _store.value
        commit(TimetableStore(activeId = restored.id, items = prune(current.items + restored, restored.id)))
        restored.id
    }

    /** 切到另一份课表。 */
    suspend fun switchTo(id: String): Boolean = withContext(Dispatchers.IO) {
        val current = _store.value
        if (current.items.none { it.id == id }) return@withContext false
        if (current.activeId == id) return@withContext true
        commit(current.copy(activeId = id))
        true
    }

    /** 新建一份空白课表（沿用当前课表的节次时间与外观），并切换过去。 */
    suspend fun createTimetable(name: String): String = withContext(Dispatchers.IO) {
        val active = _timetable.value
        val created = Timetable(
            id = UUID.randomUUID().toString(),
            createdAt = System.currentTimeMillis(),
            semesterName = name.trim(),
            totalWeeks = active.totalWeeks,
            sectionTimes = active.sectionTimes,
            appearance = active.appearance,
        )
        val current = _store.value
        commit(TimetableStore(activeId = created.id, items = prune(current.items + created, created.id)))
        created.id
    }

    suspend fun renameTimetable(id: String, name: String): Boolean = withContext(Dispatchers.IO) {
        val current = _store.value
        if (current.items.none { it.id == id }) return@withContext false
        val items = current.items.map { if (it.id == id) it.copy(semesterName = name.trim()) else it }
        commit(current.copy(items = items))
        true
    }

    /** 复制一份课表（含课程），返回新 id。 */
    suspend fun duplicateTimetable(id: String): String? = withContext(Dispatchers.IO) {
        val current = _store.value
        val source = current.items.firstOrNull { it.id == id } ?: return@withContext null
        val copy = source.copy(
            id = UUID.randomUUID().toString(),
            createdAt = System.currentTimeMillis(),
            semesterName = (source.semesterName.ifBlank { "课表" }) + " 副本",
        )
        commit(TimetableStore(activeId = copy.id, items = prune(current.items + copy, copy.id)))
        copy.id
    }

    /** 删除一份课表；只剩最后一份时不允许删。 */
    suspend fun deleteTimetable(id: String): Boolean = withContext(Dispatchers.IO) {
        val current = _store.value
        if (current.items.size <= 1) return@withContext false
        if (current.items.none { it.id == id }) return@withContext false
        val items = current.items.filterNot { it.id == id }
        val activeId = if (current.activeId == id) items.first().id else current.activeId
        commit(TimetableStore(activeId = activeId, items = items))
        true
    }

    /** 把当前课表另存一份历史记录（内容相同则不重复存）。 */
    suspend fun archiveCurrent(): String? = withContext(Dispatchers.IO) {
        val current = _timetable.value
        if (current.courses.isEmpty()) return@withContext null
        val store = _store.value
        val label = current.semesterName.ifBlank { "课表" }
        val already = store.items.any { it.id != store.activeId && it.courses == current.courses && it.semesterStartDate == current.semesterStartDate }
        if (already) return@withContext null
        val snapshot = current.copy(
            id = UUID.randomUUID().toString(),
            createdAt = System.currentTimeMillis(),
            semesterName = "$label（历史）",
        )
        commit(TimetableStore(activeId = store.activeId, items = prune(store.items + snapshot, store.activeId)))
        snapshot.id
    }

    suspend fun clear() = save(_timetable.value.copy(courses = emptyList(), lastUpdatedAt = System.currentTimeMillis()))

    fun encodeTimetable(value: Timetable = _timetable.value): String =
        json.encodeToString(Timetable.serializer(), value)

    fun decodeTimetable(text: String): Timetable? =
        runCatching { json.decodeFromString(Timetable.serializer(), text) }.getOrNull()
}
