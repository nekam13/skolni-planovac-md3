package cz.skolnicek.app

import cz.skolnicek.app.data.model.AttendanceEngine
import cz.skolnicek.app.data.model.AttendanceRecord
import cz.skolnicek.app.data.model.AttendanceScope
import cz.skolnicek.app.data.model.AttendanceStatus
import cz.skolnicek.app.data.model.BackupCodec
import cz.skolnicek.app.data.model.BackupValidation
import cz.skolnicek.app.data.model.DemoData
import cz.skolnicek.app.data.model.ScheduleEngine
import cz.skolnicek.app.data.model.SchoolAction
import cz.skolnicek.app.data.model.SchoolActions
import cz.skolnicek.app.data.model.ResolvedLesson
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class SchoolActionsTest {

    private val monday = LocalDate.of(2026, 3, 2)

    private fun allDay(id: String = "trip", from: String = "2026-03-02", to: String = "2026-03-02") =
        SchoolAction(id = id, name = "Výlet", from = from, to = to, note = "", schoolYear = "2025/2026")

    @Test
    fun `all day action covers every date in its range`() {
        val action = allDay(from = "2026-03-02", to = "2026-03-04")
        assertTrue(action.coversDay(monday))
        assertTrue(action.coversDay(monday.plusDays(2)))
        assertFalse(action.coversDay(monday.plusDays(3)))
        assertTrue(action.covers(monday, 0))
        assertTrue(action.covers(monday.plusDays(1), 9))
    }

    @Test
    fun `slot action covers only selected lessons on one day`() {
        val action = SchoolAction(
            id = "course",
            name = "Kurz",
            from = "2026-03-02",
            to = "2026-03-02",
            fromSlot = 2,
            toSlot = 3,
            note = "",
            schoolYear = "2025/2026",
        )
        assertTrue(action.covers(monday, 2))
        assertTrue(action.covers(monday, 3))
        assertFalse(action.covers(monday, 1))
        assertFalse(action.covers(monday, 4))
        assertFalse(action.covers(monday.plusDays(1), 2))
    }

    @Test
    fun `schedule keeps the default lesson and marks it as excused`() {
        val base = DemoData.create(monday)
        val state = base.copy(schoolActions = listOf(allDay()))
        val lessons = ScheduleEngine.lessonsForDate(state, monday)
        assertTrue(lessons.isNotEmpty())
        assertTrue(lessons.all { it.excused && it.schoolActionName == "Výlet" })
        assertFalse(lessons.any { it.dropped })
    }

    @Test
    fun `excused lessons do not increase missed count or percentage`() {
        val base = DemoData.create(monday)
        val before = AttendanceEngine.summary(base, null, AttendanceScope.SEMESTER, monday)
        val lesson = base.schedule.first()
        val record = AttendanceRecord(
            id = "absent-action",
            date = monday.toString(),
            subjectId = lesson.subjectId,
            lessonId = lesson.id,
            slot = lesson.slot,
            status = AttendanceStatus.ABSENT,
            planned = false,
            note = "",
            schoolYear = base.settings.schoolYear,
        )
        val state = base.copy(
            schoolActions = listOf(allDay()),
            attendance = base.attendance + record,
        )
        val after = AttendanceEngine.summary(state, null, AttendanceScope.SEMESTER, monday)
        assertTrue(after.excused > 0)
        assertEquals(before.missed, after.missed)
        assertTrue(after.percent <= before.percent)
        assertTrue(after.totalLessons < before.totalLessons)
        assertEquals(before.totalLessons, after.totalLessons + after.excused)
    }

    @Test
    fun `day with only an action is reported as school action`() {
        val base = DemoData.create(monday)
        val state = base.copy(schoolActions = listOf(allDay()))
        val day = AttendanceEngine.day(state, monday, null, state.currentAttendance, monday)
        assertEquals("Školní akce", day.status.label)
        assertEquals(0, day.lessons)
        assertTrue(day.excused > 0)
    }

    @Test
    fun `backup without school actions stays compatible`() {
        val json = """
            {"version":1,"subjects":[{"id":"mat","name":"Matematika","abbr":"M"}],
             "schedule":[],"exceptions":[],"holidays":[],"grades":[],"exams":[],
             "settings":{"schoolYearEnd":"2026-06-30","bells":[],"notifications":{}}}
        """.trimIndent()
        val result = BackupCodec.validate(json)
        assertTrue(result is BackupValidation.Valid)
        assertTrue((result as BackupValidation.Valid).state.schoolActions.isEmpty())
    }

    @Test
    fun `backup round trip keeps school actions`() {
        val state = DemoData.create(monday).copy(schoolActions = listOf(allDay()))
        val decoded = BackupCodec.decode(BackupCodec.encode(state))
        assertEquals(state.schoolActions, decoded.schoolActions)
    }

    @Test
    fun `validation rejects invalid action range`() {
        val state = DemoData.create(monday).copy(
            schoolActions = listOf(allDay(from = "2026-03-04", to = "2026-03-02")),
        )
        assertTrue(BackupCodec.validateState(state).isNotEmpty())
    }

    @Test
    fun `grouping does not merge excused and regular lesson`() {
        val first = ResolvedLesson(
            id = "a",
            sourceId = "a",
            subjectId = "mat",
            slot = 1,
            teacher = "Novák",
            room = "101",
            start = "08:00",
            end = "08:45",
            schoolActionName = "Výlet",
        )
        val second = first.copy(id = "b", sourceId = "b", slot = 2, start = "09:00", end = "09:45", schoolActionName = "")
        val groups = ScheduleEngine.groupLessons(listOf(first, second))
        assertEquals(2, groups.size)
        assertFalse(groups[0].combined)
    }

    @Test
    fun `range label uses one day for single day action`() {
        assertEquals(
            ScheduleEngine.formattedDateShort(monday),
            SchoolActions.rangeLabel(allDay()),
        )
    }
}
