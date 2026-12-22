package cz.skolnicek.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import cz.skolnicek.app.data.db.AppDatabase
import cz.skolnicek.app.data.model.Activity
import cz.skolnicek.app.data.model.AppSettings
import cz.skolnicek.app.data.model.AttendanceEngine
import cz.skolnicek.app.data.model.AttendanceRecord
import cz.skolnicek.app.data.model.AttendanceScope
import cz.skolnicek.app.data.model.AttendanceSettings
import cz.skolnicek.app.data.model.AttendanceStatus
import cz.skolnicek.app.data.model.Bell
import cz.skolnicek.app.data.model.CzechCalendar
import cz.skolnicek.app.data.model.DemoData
import cz.skolnicek.app.data.model.Grade
import cz.skolnicek.app.data.model.Holiday
import cz.skolnicek.app.data.model.Homework
import cz.skolnicek.app.data.model.ReportGrade
import cz.skolnicek.app.data.model.Lesson
import cz.skolnicek.app.data.model.LessonChange
import cz.skolnicek.app.data.model.ScheduleEngine
import cz.skolnicek.app.data.model.SchoolAction
import cz.skolnicek.app.data.model.SchoolPeriods
import cz.skolnicek.app.data.model.Subject
import cz.skolnicek.app.data.repo.AppRepository
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AppRepositoryTest {

    private lateinit var db: AppDatabase
    private lateinit var repository: AppRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = AppRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `first load seeds demo data and stores it in room`() = runBlocking {
        repository.load()
        assertTrue(repository.demoPresent.value)
        assertEquals(6, repository.state.value.subjects.size)
        assertEquals(24, repository.state.value.schedule.size)

        val second = AppRepository(db)
        second.load()
        assertEquals(6, second.state.value.subjects.size)
        assertTrue(second.demoPresent.value)
    }

    @Test
    fun `saving a subject persists it across repository instances`() = runBlocking {
        repository.load()
        val subject = Subject("bio", "Biologie", "BIO")
        repository.saveSubject(subject)

        val second = AppRepository(db)
        second.load()
        assertTrue(second.state.value.subjects.any { it.id == "bio" })
        assertEquals("Biologie", second.state.value.subjects.first { it.id == "bio" }.name)
    }

    @Test
    fun `school action survives repository reload and demo cleanup`() = runBlocking {
        repository.load()
        val action = SchoolAction(
            id = "trip",
            name = "Výlet",
            from = "2026-03-02",
            to = "2026-03-03",
            fromSlot = null,
            toSlot = null,
            note = "Muzeum",
            schoolYear = repository.state.value.settings.schoolYear,
        )
        repository.saveSchoolAction(action)

        val second = AppRepository(db)
        second.load()
        assertEquals(listOf(action), second.state.value.schoolActions)

        second.clearDemoData()
        assertEquals(listOf(action), second.state.value.schoolActions)

        second.deleteSchoolAction(action.id)
        val third = AppRepository(db)
        third.load()
        assertTrue(third.state.value.schoolActions.isEmpty())
    }

    @Test
    fun `deleting demo keeps user data`() = runBlocking {
        repository.load()
        repository.saveSubject(Subject("bio", "Biologie", "BIO"))
        repository.clearDemoData()

        val state = repository.state.value
        assertFalse(repository.demoPresent.value)
        assertEquals(listOf("bio"), state.subjects.map { it.id })
        assertTrue(state.schedule.isEmpty())
        assertTrue(state.grades.isEmpty())
        assertTrue(state.exams.isEmpty())
        assertTrue(state.homework.isEmpty())
        assertTrue(state.exceptions.isEmpty())
        assertTrue(state.attendance.isEmpty())
        assertTrue(state.reportGrades.isEmpty())
        assertEquals(10, state.settings.bells.size)
    }

    @Test
    fun `seeding demo into an existing timetable keeps user records`() = runBlocking {
        repository.importState(DemoData.emptyState(LocalDate.of(2026, 3, 2)))
        repository.saveSubject(Subject("bio", "Biologie", "BIO"))
        repository.saveDefaultDay(
            1,
            listOf(
                Lesson(
                    id = "bio-1",
                    weekday = 1,
                    slot = 1,
                    subjectId = "bio",
                    teacher = "Nová",
                    room = "1",
                    start = "08:00",
                    end = "08:45",
                ),
            ),
        )

        repository.seedDemoData()
        val state = repository.state.value
        assertTrue(repository.demoPresent.value)
        assertTrue(state.subjects.any { it.id == "bio" })
        assertTrue(state.schedule.any { it.id == "bio-1" })
        assertTrue(state.subjects.any { it.id == "mat" })

        repository.clearDemoData()
        assertTrue(repository.state.value.subjects.any { it.id == "bio" })
        assertTrue(repository.state.value.schedule.any { it.id == "bio-1" })
        assertTrue(repository.state.value.subjects.none { it.id == "mat" })
    }

    @Test
    fun `reset all leaves an empty but usable state`() = runBlocking {
        repository.load()
        repository.resetAll()

        val state = repository.state.value
        assertTrue(state.isEmpty)
        assertFalse(repository.demoPresent.value)
        assertEquals(10, state.settings.bells.size)
        assertNotNull(ScheduleEngine.parseDate(state.settings.schoolYearEnd))
    }

    @Test
    fun `finishing an exam writes a grade and hides the exam from active`() = runBlocking {
        repository.load()
        val exam = repository.state.value.exams.single()
        val grade = Grade("grade-1", exam.subjectId, "1", 2, false, exam.date)
        repository.finishExam(exam.id, grade)

        val state = repository.state.value
        val storedExam = state.exams.first { it.id == exam.id }
        assertEquals("grade-1", storedExam.gradeId)
        assertTrue(state.grades.any { it.id == "grade-1" })
        assertEquals(5, state.grades.size)
    }

    @Test
    fun `deleting the grade reopens the exam`() = runBlocking {
        repository.load()
        val exam = repository.state.value.exams.single()
        repository.finishExam(exam.id, Grade("grade-1", exam.subjectId, "1", 1, false, exam.date))
        repository.deleteGrade("grade-1")
        assertNull(repository.state.value.exams.first { it.id == exam.id }.gradeId)
    }

    @Test
    fun `homework persists and can be marked done`() = runBlocking {
        repository.load()
        val homework = Homework(
            id = "hw-1",
            title = "Přinést sešit",
            description = "Kontrola cvičení",
            subjectId = "mat",
            date = "2026-03-04",
        )
        repository.saveHomework(homework)
        assertNotNull(repository.state.value.homework.firstOrNull { it.id == "hw-1" })
        assertNotNull(repository.state.value.homework.first { it.id == "hw-1" }.lessonId)

        repository.toggleHomework("hw-1")
        assertTrue(repository.state.value.homework.first { it.id == "hw-1" }.done)

        val second = AppRepository(db)
        second.load()
        assertTrue(second.state.value.homework.first { it.id == "hw-1" }.done)
        second.deleteHomework("hw-1")
        assertTrue(second.state.value.homework.none { it.id == "hw-1" })
    }

    @Test
    fun `exam keeps an explicitly selected second lesson`() = runBlocking {
        repository.load()
        val date = LocalDate.of(2026, 3, 4)
        val math = repository.state.value.schedule.filter { it.weekday == date.dayOfWeek.value && it.subjectId == "mat" }
        val second = math[1]
        val exam = repository.state.value.exams.single().copy(
            id = "exam-second",
            date = date.toString(),
            lessonId = second.id,
        )
        repository.saveExam(exam)
        assertEquals(second.id, repository.state.value.exams.first { it.id == "exam-second" }.lessonId)
    }

    @Test
    fun `lesson change applies only to the selected date`() = runBlocking {
        repository.load()
        val date = LocalDate.of(2026, 3, 2)
        val target = repository.state.value.schedule.first { it.weekday == 1 }
        repository.saveLessonChange(
            date,
            LessonChange(sourceId = target.id, teacher = "Zástup", room = "301"),
            extra = false,
        )

        val changed = ScheduleEngine.scheduleForDate(repository.state.value, date).lessons
            .first { it.sourceId == target.id }
        assertEquals("Zástup", changed.teacher)
        assertTrue(changed.changed)

        val otherMonday = ScheduleEngine.scheduleForDate(
            repository.state.value,
            LocalDate.of(2026, 3, 9),
        ).lessons.first { it.sourceId == target.id }
        assertEquals(target.teacher, otherMonday.teacher)
        assertFalse(otherMonday.changed)
    }

    @Test
    fun `extra lesson can be added and deleted`() = runBlocking {
        repository.load()
        val date = LocalDate.of(2026, 3, 2)
        val change = LessonChange(
            id = "extra-1",
            extra = true,
            subjectId = "inf",
            slot = 7,
            start = "13:00",
            end = "13:45",
            room = "PC 2",
        )
        repository.saveLessonChange(date, change, extra = true)
        assertNotNull(ScheduleEngine.findLesson(repository.state.value, date, "extra-1"))

        repository.deleteExtraLesson(date, "extra-1")
        assertNull(ScheduleEngine.findLesson(repository.state.value, date, "extra-1"))
    }

    @Test
    fun `default schedule replaces the weekday`() = runBlocking {
        repository.load()
        val replacement = repository.state.value.schedule.first { it.weekday == 1 }
            .copy(id = "only-monday", subjectId = "mat", slot = 1, start = "08:00", end = "08:45")
        repository.saveDefaultDay(1, listOf(replacement))

        val mondayLessons = repository.state.value.schedule.filter { it.weekday == 1 }
        assertEquals(1, mondayLessons.size)
        assertEquals("only-monday", mondayLessons.single().id)
        assertEquals(20, repository.state.value.schedule.size)
    }

    @Test
    fun `import replaces the whole state`() = runBlocking {
        repository.load()
        repository.importState(DemoData.emptyState(LocalDate.of(2026, 3, 2)))
        assertTrue(repository.state.value.isEmpty)
        assertFalse(repository.demoPresent.value)

        repository.importState(DemoData.create(LocalDate.of(2026, 3, 2)))
        assertEquals(6, repository.state.value.subjects.size)
    }

    @Test
    fun `attendance settings and records persist across repository instances`() = runBlocking {
        repository.load()
        repository.saveAttendanceSettings(
            AttendanceSettings(enabled = true, scope = AttendanceScope.SCHOOL_YEAR, thresholdPercent = 15),
        )
        val record = AttendanceRecord(
            id = "att-1",
            date = "2026-03-02",
            subjectId = "mat",
            slot = 1,
            status = AttendanceStatus.LATE,
            note = "Autobus",
            schoolYear = repository.state.value.settings.schoolYear,
        )
        repository.saveAttendance(record)

        val second = AppRepository(db)
        second.load()
        assertEquals(true, second.state.value.settings.attendance.enabled)
        assertEquals(AttendanceScope.SCHOOL_YEAR, second.state.value.settings.attendance.scope)
        assertEquals(15, second.state.value.settings.attendance.thresholdPercent)
        assertEquals("Autobus", second.state.value.attendance.first { it.id == "att-1" }.note)
    }

    @Test
    fun `report grades persist and are scoped to the school year`() = runBlocking {
        repository.load()
        val year = repository.state.value.settings.schoolYear
        repository.saveReportGrade(ReportGrade("report-1", "mat", 2, "1", "Vysvědčení", year))

        val second = AppRepository(db)
        second.load()
        val stored = second.state.value.reportGrades.first { it.id == "report-1" }
        assertEquals("1", stored.value)
        assertEquals(2, stored.semester)
        assertTrue(second.state.value.currentReportGrades.any { it.id == "report-1" })
    }

    @Test
    fun `switching semester archives grades and keeps the schedule`() = runBlocking {
        repository.load()
        val before = repository.state.value
        val target = if (before.settings.semester == 1) 2 else 1
        repository.switchSemester(target)

        val after = repository.state.value
        assertEquals(target, after.settings.semester)
        assertEquals(before.schedule, after.schedule)
        assertEquals(before.exceptions, after.exceptions)
        assertEquals(before.holidays, after.holidays)
        assertEquals(before.settings.bells, after.settings.bells)
        assertTrue(after.currentGrades.isEmpty())
        assertEquals(before.currentGrades.size, after.grades.count { it.periodId == before.periodId })
    }

    @Test
    fun `new school year archives grades and carries selected data`() = runBlocking {
        repository.load()
        val before = repository.state.value
        repository.startNewSchoolYear(carrySubjects = true, carryBells = true, carrySchedule = true)

        val after = repository.state.value
        assertEquals(before.subjects, after.subjects)
        assertEquals(before.schedule, after.schedule)
        assertEquals(before.settings.bells, after.settings.bells)
        val expectedEnd = SchoolPeriods.nextSchoolYearEnd(before.settings.schoolYearEnd)
        assertEquals(expectedEnd, after.settings.schoolYearEnd)
        assertEquals(SchoolPeriods.schoolYearFor(expectedEnd), after.settings.schoolYear)
        assertEquals(1, after.settings.semester)
        assertTrue(after.currentGrades.isEmpty())
        assertEquals(before.currentGrades.size, after.grades.count { it.periodId == before.periodId })
        assertTrue(after.holidays.isEmpty())
        assertTrue(after.exceptions.isEmpty())
        assertTrue(after.homework.isEmpty())
    }

    @Test
    fun `new school year can clear the schedule and keep archived subjects`() = runBlocking {
        repository.load()
        repository.startNewSchoolYear(carrySubjects = false, carryBells = true, carrySchedule = true)
        val state = repository.state.value
        assertTrue(state.schedule.isEmpty())
        assertTrue(state.subjects.isNotEmpty())
        assertTrue(
            state.subjects.all { subject ->
                state.grades.any { it.subjectId == subject.id } ||
                    state.exams.any { it.subjectId == subject.id } ||
                    state.attendance.any { it.subjectId == subject.id } ||
                    state.reportGrades.any { it.subjectId == subject.id }
            },
        )
        assertTrue(state.currentGrades.isEmpty())
        assertEquals(10, state.settings.bells.size)
    }

    @Test
    fun `schedule import keeps grades and replaces imported weekdays`() = runBlocking {
        repository.load()
        val before = repository.state.value
        val imported = DemoData.create(LocalDate.of(2026, 3, 2)).copy(
            subjects = listOf(Subject("bio", "Biologie", "BIO")),
            schedule = listOf(
                Lesson("bio-1", 1, 0, "bio", "Učitel", "1", "07:00", "07:45"),
            ),
            exceptions = emptyList(),
            holidays = emptyList(),
            settings = AppSettings(bells = listOf(Bell(0, "06:45", "07:30"))),
        )
        repository.importSchedule(imported)

        val after = repository.state.value
        assertEquals(before.currentGrades, after.currentGrades)
        assertEquals(before.currentExams, after.currentExams)
        assertEquals(before.periodId, after.periodId)
        assertTrue(after.subjects.any { it.id == "bio" })
        assertTrue(after.schedule.any { it.id == "bio-1" })
        assertTrue(after.schedule.none { it.weekday == 1 && it.id != "bio-1" })
        assertEquals("06:45", after.settings.bells.first { it.slot == 0 }.start)
    }

    @Test
    fun `zero period lesson persists across repository instances`() = runBlocking {
        repository.load()
        val monday = repository.state.value.schedule.filter { it.weekday == 1 }
        repository.saveDefaultDay(
            1,
            monday + Lesson("h0", 1, 0, "mat", "Nováková", "204", "07:00", "07:45"),
        )

        val second = AppRepository(db)
        second.load()
        assertTrue(second.state.value.schedule.any { it.id == "h0" && it.slot == 0 })
    }

    @Test
    fun `saved grade gets the current period`() = runBlocking {
        repository.load()
        val period = repository.state.value.periodId
        repository.saveGrade(Grade("new-grade", "mat", "1", 2, false, "2026-03-02", note = "Ústní zkoušení"))
        assertEquals(period, repository.state.value.grades.first { it.id == "new-grade" }.periodId)
        val second = AppRepository(db)
        second.load()
        assertEquals(
            "Ústní zkoušení",
            second.state.value.grades.first { it.id == "new-grade" }.note,
        )
    }

    @Test
    fun `state revision and timestamp grow with every change`() = runBlocking {
        repository.load()
        val before = repository.state.value
        repository.saveSubject(Subject("bio", "Biologie", "BIO"))
        val after = repository.state.value
        assertEquals(before.revision + 1, after.revision)
        assertNotNull(after.updatedAt)
    }
    @Test
    fun `activity persists and demo activities are cleared with the demo`() = runBlocking {
        repository.load()
        assertTrue(repository.state.value.activities.isNotEmpty())

        val activity = Activity("act-robotika", "Kroužek robotiky", 4, "15:00", "16:00", place = "Dílna")
        repository.saveActivity(activity)

        val second = AppRepository(db)
        second.load()
        assertEquals("Kroužek robotiky", second.state.value.activities.first { it.id == "act-robotika" }.name)

        repository.clearDemoData()
        assertTrue(repository.state.value.activities.any { it.id == "act-robotika" })
        assertTrue(repository.state.value.activities.none { it.id == "act-fotbal" })

        repository.deleteActivity("act-robotika")
        assertTrue(repository.state.value.activities.isEmpty())
    }

    @Test
    fun `mark whole day present fills missing lessons and keeps absences`() = runBlocking {
        val monday = LocalDate.of(2026, 3, 2)
        repository.importState(DemoData.create(monday))
        val lessons = ScheduleEngine.lessonsForDate(repository.state.value, monday).filter { !it.dropped }
        assertTrue(lessons.size > 1)
        val absent = lessons.first()
        repository.setLessonAttendance(monday, absent, AttendanceStatus.ABSENT)

        val before = AttendanceEngine.summary(repository.state.value, null, AttendanceScope.SCHOOL_YEAR, monday)
        val count = repository.markDayPresent(monday, monday.atTime(23, 59))
        assertEquals(lessons.size - 1, count)

        val records = repository.state.value.attendance.filter { it.date == monday.toString() }
        assertEquals(AttendanceStatus.ABSENT, AttendanceEngine.recordFor(records, monday, absent)?.status)
        assertTrue(records.any { it.status == AttendanceStatus.PRESENT })

        val after = AttendanceEngine.summary(repository.state.value, null, AttendanceScope.SCHOOL_YEAR, monday)
        assertEquals(before.missed, after.missed)
        assertEquals(before.totalLessons, after.totalLessons)

        assertEquals(0, repository.markDayPresent(monday, monday.atTime(23, 59)))
    }

    @Test
    fun `czech calendar loads offline holidays and keeps manual ones`() = runBlocking {
        repository.importState(DemoData.create(LocalDate.of(2026, 12, 18)))
        repository.addHoliday(Holiday("Můj den volna", "2026-10-05", "2026-10-05"))

        repository.applyCzechCalendar("JHM")
        var state = repository.state.value
        assertEquals("JHM", state.settings.region)
        assertTrue(state.holidays.any { it.name == "Můj den volna" && it.source.isEmpty() })
        assertTrue(state.holidays.any { it.name == "Vánoční prázdniny" })
        assertTrue(state.holidays.any { it.name == "Letní prázdniny" })
        val spring = state.holidays.first { it.name.startsWith("Jarní prázdniny") }
        assertEquals("2027-02-22", spring.from)
        assertEquals(CzechCalendar.SOURCE, spring.source)

        repository.applyCzechCalendar("MSK")
        state = repository.state.value
        assertEquals("MSK", state.settings.region)
        assertEquals("2027-02-15", state.holidays.first { it.name.startsWith("Jarní prázdniny") }.from)
        assertEquals(1, state.holidays.count { it.name == "Můj den volna" })

        val second = AppRepository(db)
        second.load()
        assertEquals("MSK", second.state.value.settings.region)
        assertTrue(second.state.value.holidays.any { it.name.startsWith("Jarní prázdniny") })
    }

    @Test
    fun `clearing demo keeps user records attached to demo subjects`() = runBlocking {
        val monday = LocalDate.of(2026, 3, 2)
        repository.load()
        val before = repository.state.value
        val demoGrade = before.grades.first { it.subjectId == "mat" }
        val schoolYear = before.settings.schoolYear

        repository.saveGrade(Grade("user-grade", "mat", "1", 2, false, monday.toString()))
        repository.saveHomework(Homework("user-homework", "Vlastní úkol", subjectId = "mat", date = monday.toString()))
        repository.saveAttendance(
            AttendanceRecord(
                id = "user-attendance",
                date = monday.toString(),
                subjectId = "mat",
                slot = 1,
                status = AttendanceStatus.LATE,
                schoolYear = schoolYear,
            ),
        )
        repository.saveReportGrade(ReportGrade("user-report", "mat", 1, "1", schoolYear = schoolYear))
        repository.saveLessonChange(
            monday,
            LessonChange(
                id = "user-extra",
                extra = true,
                subjectId = "mat",
                slot = 8,
                start = "14:00",
                end = "14:45",
            ),
            extra = true,
        )

        repository.clearDemoData()
        val after = repository.state.value

        assertTrue(after.subjects.any { it.id == "mat" })
        assertTrue(after.grades.any { it.id == "user-grade" })
        assertTrue(after.homework.any { it.id == "user-homework" })
        assertTrue(after.attendance.any { it.id == "user-attendance" })
        assertTrue(after.reportGrades.any { it.id == "user-report" })
        assertNotNull(ScheduleEngine.findLesson(after, monday, "user-extra"))
        assertTrue(after.grades.none { it.id == demoGrade.id })
    }

    @Test
    fun `import rejects duplicate ids and keys`() = runBlocking {
        val base = DemoData.create(LocalDate.of(2026, 3, 2))
        val duplicateGrade = base.copy(grades = base.grades + base.grades.first())

        val error = runCatching { repository.importState(duplicateGrade) }.exceptionOrNull()
        assertTrue(error is IllegalArgumentException)
        assertTrue(error?.message.orEmpty().contains("stejné ID"))
    }

}
