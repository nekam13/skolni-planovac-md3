package cz.skolnicek.app.data.repo

import androidx.room.withTransaction
import cz.skolnicek.app.data.db.ActivityEntity
import cz.skolnicek.app.data.db.AppDatabase
import cz.skolnicek.app.data.db.AttendanceEntity
import cz.skolnicek.app.data.db.BellEntity
import cz.skolnicek.app.data.db.DayExceptionEntity
import cz.skolnicek.app.data.db.DemoMarkerEntity
import cz.skolnicek.app.data.db.ExamEntity
import cz.skolnicek.app.data.db.GradeEntity
import cz.skolnicek.app.data.db.HolidayEntity
import cz.skolnicek.app.data.db.HomeworkEntity
import cz.skolnicek.app.data.db.LessonChangeEntity
import cz.skolnicek.app.data.db.LessonEntity
import cz.skolnicek.app.data.db.MetaEntity
import cz.skolnicek.app.data.db.ReportGradeEntity
import cz.skolnicek.app.data.db.SchoolActionEntity
import cz.skolnicek.app.data.db.SubjectEntity
import cz.skolnicek.app.data.model.Activity
import cz.skolnicek.app.data.model.ActivityIcon
import cz.skolnicek.app.data.model.AppSettings
import cz.skolnicek.app.data.model.AttendanceRecord
import cz.skolnicek.app.data.model.AttendanceEngine
import cz.skolnicek.app.data.model.AttendanceSettings
import cz.skolnicek.app.data.model.AttendanceStatus
import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.BackupCodec
import cz.skolnicek.app.data.model.Bell
import cz.skolnicek.app.data.model.CzechCalendar
import cz.skolnicek.app.data.model.DayException
import cz.skolnicek.app.data.model.DemoData
import cz.skolnicek.app.data.model.Exam
import cz.skolnicek.app.data.model.Grade
import cz.skolnicek.app.data.model.Holiday
import cz.skolnicek.app.data.model.HolidayCatalog
import cz.skolnicek.app.data.model.Homework
import cz.skolnicek.app.data.model.Lesson
import cz.skolnicek.app.data.model.LessonChange
import cz.skolnicek.app.data.model.NotificationSettings
import cz.skolnicek.app.data.model.ReportGrade
import cz.skolnicek.app.data.model.ScheduleEngine
import cz.skolnicek.app.data.model.SchoolAction
import cz.skolnicek.app.data.model.SchoolPeriods
import cz.skolnicek.app.data.model.Subject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import java.util.UUID

class AppRepository(private val db: AppDatabase) {

    private val dao = db.dao()
    private val mutex = Mutex()

    private val _state = MutableStateFlow(DemoData.emptyState())
    val state: StateFlow<AppState> = _state.asStateFlow()

    private val _demoPresent = MutableStateFlow(false)
    val demoPresent: StateFlow<Boolean> = _demoPresent.asStateFlow()

    private var initialized = false

    /** Volá se po každé lokální změně (synchronizace, přeplánování upozornění). */
    var onStateSaved: (suspend (AppState) -> Unit)? = null

    suspend fun load() {
        mutex.withLock {
            if (initialized) return
            val meta = dao.meta()
            if (meta == null) {
                val demo = DemoData.create()
                persist(demo, keysOf(demo))
                _state.value = demo
                _demoPresent.value = true
            } else {
                val loaded = readState(meta)
                _state.value = loaded
                _demoPresent.value = hasDemoItems(dao.demoMarkers().map { it.key }.toSet())
            }
            initialized = true
        }
    }

    suspend fun snapshot(): AppState = mutex.withLock {
        if (!initialized) {
            val meta = dao.meta()
            val loaded = if (meta == null) DemoData.create() else readState(meta)
            _state.value = loaded
            initialized = true
        }
        _state.value
    }

    suspend fun update(transform: (AppState) -> AppState): AppState? {
        val saved = mutex.withLock {
            val current = _state.value.normalized()
            val next = transform(current)
            if (next == current) return null
            val stamped = next.copy(
                updatedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS).toString(),
                revision = current.revision + 1,
            )
            val markers = dao.demoMarkers().map { it.key }.toSet() intersect keysOf(stamped)
            persist(stamped, markers, current)
            _state.value = stamped
            _demoPresent.value = hasDemoItems(markers)
            initialized = true
            stamped
        }
        onStateSaved?.invoke(saved)
        return saved
    }

    /** Používá synchronizace: převezme stav ze souboru bez změny časového razítka. */
    suspend fun replaceFromRemote(remote: AppState) {
        mutex.withLock {
            val normalized = remote.normalized()
            val markers = dao.demoMarkers().map { it.key }.toSet() intersect keysOf(normalized)
            persist(normalized, markers, if (initialized) _state.value else null)
            _state.value = normalized
            _demoPresent.value = hasDemoItems(markers)
            initialized = true
        }
    }

    suspend fun importState(imported: AppState) {
        val saved = mutex.withLock {
            val current = _state.value.normalized()
            val stamped = imported.normalized().copy(
                updatedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS).toString(),
                revision = current.revision + 1,
            )
            persist(stamped, emptySet(), current)
            _state.value = stamped
            _demoPresent.value = false
            initialized = true
            stamped
        }
        onStateSaved?.invoke(saved)
    }

    // ------------------------------------------------------------------ předměty

    suspend fun saveSubject(subject: Subject) = update { state ->
        val exists = state.subjects.any { it.id == subject.id }
        state.copy(
            subjects = if (exists) {
                state.subjects.map { if (it.id == subject.id) subject else it }
            } else {
                state.subjects + subject
            },
        )
    }

    suspend fun deleteSubject(subjectId: String) = update { state ->
        state.copy(
            subjects = state.subjects.filterNot { it.id == subjectId },
            schedule = state.schedule.filterNot { it.subjectId == subjectId },
            grades = state.grades.filterNot { it.subjectId == subjectId },
            exams = state.exams.filterNot { it.subjectId == subjectId },
            homework = state.homework.filterNot { it.subjectId == subjectId },
            attendance = state.attendance.filterNot { it.subjectId == subjectId },
            reportGrades = state.reportGrades.filterNot { it.subjectId == subjectId },
            exceptions = state.exceptions.mapNotNull { exception ->
                val kept = exception.lessons.filterNot { it.subjectId == subjectId }
                if (kept.isEmpty()) null else exception.copy(lessons = kept)
            },
        )
    }

    // ------------------------------------------------------------------ rozvrh

    suspend fun saveDefaultDay(weekday: Int, lessons: List<Lesson>) = update { state ->
        require(lessons.map { it.id }.toSet().size == lessons.size) {
            "Dvě hodiny mají stejné ID."
        }
        require(lessons.map { it.slot }.toSet().size == lessons.size) {
            "Dvě hodiny mají stejný den a slot."
        }
        state.copy(schedule = state.schedule.filterNot { it.weekday == weekday } + lessons)
    }

    suspend fun saveLessonChange(date: LocalDate, change: LessonChange, extra: Boolean) = update { state ->
        applyLessonChange(state, date, change, extra)
    }

    suspend fun resetLessonChange(date: LocalDate, sourceId: String) = update { state ->
        val iso = date.toString()
        val exceptions = state.exceptions.mapNotNull { exception ->
            if (exception.date != iso) return@mapNotNull exception
            val kept = exception.lessons.filterNot { it.sourceId == sourceId && !it.extra }
            if (kept.isEmpty()) null else exception.copy(lessons = kept)
        }
        state.copy(exceptions = exceptions)
    }

    suspend fun deleteExtraLesson(date: LocalDate, extraId: String) = update { state ->
        val iso = date.toString()
        val exceptions = state.exceptions.mapNotNull { exception ->
            if (exception.date != iso) return@mapNotNull exception
            val kept = exception.lessons.filterNot { it.extra && it.id == extraId }
            if (kept.isEmpty()) null else exception.copy(lessons = kept)
        }
        state.copy(exceptions = exceptions)
    }

    suspend fun moveLesson(date: LocalDate, sourceId: String, targetId: String) = update { state ->
        val from = ScheduleEngine.findLesson(state, date, sourceId)
        val to = ScheduleEngine.findLesson(state, date, targetId)
        if (from == null || to == null || sourceId == targetId || from.slot == to.slot) return@update state

        fun endAt(start: String, duration: Int): String? {
            val startMinutes = ScheduleEngine.minutesOfDay(start)
            if (startMinutes == Int.MAX_VALUE) return null
            val endMinutes = startMinutes + duration
            if (endMinutes <= 0 || endMinutes >= 24 * 60) return null
            return "%02d:%02d".format(endMinutes / 60, endMinutes % 60)
        }

        val fromDuration = ScheduleEngine.minutesOfDay(from.end) - ScheduleEngine.minutesOfDay(from.start)
        val toDuration = ScheduleEngine.minutesOfDay(to.end) - ScheduleEngine.minutesOfDay(to.start)
        val fromEnd = endAt(to.start, fromDuration) ?: return@update state
        val toEnd = endAt(from.start, toDuration) ?: return@update state
        val moved = applyLessonChange(
            state,
            date,
            LessonChange(
                id = if (from.extra) from.id else null,
                sourceId = if (from.extra) null else from.sourceId,
                start = to.start,
                end = fromEnd,
                slot = to.slot,
            ),
            extra = from.extra,
        )
        applyLessonChange(
            moved,
            date,
            LessonChange(
                id = if (to.extra) to.id else null,
                sourceId = if (to.extra) null else to.sourceId,
                start = from.start,
                end = toEnd,
                slot = from.slot,
            ),
            extra = to.extra,
        )
    }

    // ------------------------------------------------------------------ písemky

    suspend fun saveExam(exam: Exam) = update { state ->
        val bound = bindExam(state, exam.copy(periodId = exam.periodId.ifBlank { state.periodId }))
        val exams = if (state.exams.any { it.id == exam.id }) {
            state.exams.map { if (it.id == exam.id) bound else it }
        } else {
            state.exams + bound
        }
        state.copy(exams = exams)
    }

    suspend fun deleteExam(examId: String) = update { state ->
        state.copy(exams = state.exams.filterNot { it.id == examId })
    }

    suspend fun moveExam(examId: String, date: LocalDate, lessonKey: String? = null) = update { state ->
        val exam = state.exams.firstOrNull { it.id == examId } ?: return@update state
        val lessons = ScheduleEngine.lessonsForDate(state, date).filter { !it.dropped }
        val lesson = if (lessonKey != null) {
            lessons.firstOrNull { it.sourceId == lessonKey || it.id == lessonKey }
        } else {
            lessons.firstOrNull { it.subjectId == exam.subjectId }
        }
        state.copy(
            exams = state.exams.map {
                if (it.id == examId) exam.copy(date = date.toString(), lessonId = lesson?.sourceId) else it
            },
        )
    }

    suspend fun finishExam(examId: String, grade: Grade) = update { state ->
        val stamped = grade.copy(periodId = grade.periodId.ifBlank { state.periodId })
        state.copy(
            grades = state.grades + stamped,
            exams = state.exams.map { if (it.id == examId) it.copy(gradeId = stamped.id) else it },
        )
    }

    // ------------------------------------------------------------------ domácí úkoly

    suspend fun saveHomework(homework: Homework) = update { state ->
        val bound = bindHomework(state, homework.copy(periodId = homework.periodId.ifBlank { state.periodId }))
        val homeworkList = if (state.homework.any { it.id == homework.id }) {
            state.homework.map { if (it.id == homework.id) bound else it }
        } else {
            state.homework + bound
        }
        state.copy(homework = homeworkList)
    }

    suspend fun toggleHomework(homeworkId: String) = update { state ->
        state.copy(
            homework = state.homework.map {
                if (it.id == homeworkId) it.copy(done = !it.done) else it
            },
        )
    }

    suspend fun deleteHomework(homeworkId: String) = update { state ->
        state.copy(homework = state.homework.filterNot { it.id == homeworkId })
    }

    // ------------------------------------------------------------------ aktivity

    suspend fun saveActivity(activity: Activity) = update { state ->
        val exists = state.activities.any { it.id == activity.id }
        state.copy(
            activities = if (exists) {
                state.activities.map { if (it.id == activity.id) activity else it }
            } else {
                state.activities + activity
            },
        )
    }

    suspend fun deleteActivity(activityId: String) = update { state ->
        state.copy(activities = state.activities.filterNot { it.id == activityId })
    }

    // ------------------------------------------------------------------ školní akce

    suspend fun saveSchoolAction(action: SchoolAction) = update { state ->
        val stamped = action.copy(
            name = action.name.trim(),
            note = action.note.trim(),
            schoolYear = action.schoolYear.ifBlank { state.settings.schoolYear },
        )
        val exists = state.schoolActions.any { it.id == stamped.id }
        state.copy(
            schoolActions = if (exists) {
                state.schoolActions.map { if (it.id == stamped.id) stamped else it }
            } else {
                state.schoolActions + stamped
            },
        )
    }

    suspend fun deleteSchoolAction(actionId: String) = update { state ->
        state.copy(schoolActions = state.schoolActions.filterNot { it.id == actionId })
    }

    // ------------------------------------------------------------------ známky

    suspend fun saveGrade(grade: Grade) = update { state ->
        val stamped = grade.copy(periodId = grade.periodId.ifBlank { state.periodId })
        val exists = state.grades.any { it.id == stamped.id }
        state.copy(
            grades = if (exists) state.grades.map { if (it.id == stamped.id) stamped else it } else state.grades + stamped,
        )
    }

    suspend fun deleteGrade(gradeId: String) = update { state ->
        state.copy(
            grades = state.grades.filterNot { it.id == gradeId },
            exams = state.exams.map { if (it.gradeId == gradeId) it.copy(gradeId = null) else it },
        )
    }

    // ------------------------------------------------------------------ absence

    suspend fun saveAttendanceSettings(settings: AttendanceSettings) = update { state ->
        state.copy(settings = state.settings.copy(attendance = settings))
    }

    suspend fun saveAttendance(record: AttendanceRecord) = update { state ->
        val stamped = record.copy(
            schoolYear = record.schoolYear.ifBlank { state.settings.schoolYear },
        )
        val exists = state.attendance.any { it.id == stamped.id }
        state.copy(
            attendance = if (exists) {
                state.attendance.map { if (it.id == stamped.id) stamped else it }
            } else {
                state.attendance + stamped
            },
        )
    }

    suspend fun deleteAttendance(attendanceId: String) = update { state ->
        state.copy(attendance = state.attendance.filterNot { it.id == attendanceId })
    }

    /** Rychlé označení jedné hodiny. Stejný stav podruhé záznam odstraní. */
    suspend fun setLessonAttendance(
        date: LocalDate,
        lesson: cz.skolnicek.app.data.model.ResolvedLesson,
        status: AttendanceStatus?,
    ) = update { state ->
        if (lesson.excused) return@update state
        val iso = date.toString()
        val existing = state.attendance.firstOrNull {
            it.date == iso && it.subjectId == lesson.subjectId &&
                (it.lessonId == lesson.sourceId || it.lessonId == lesson.id)
        }
        val next = when {
            status == null || (existing != null && existing.status == status) -> {
                state.attendance.filterNot { it.id == existing?.id }
            }
            existing != null -> {
                state.attendance.map {
                    if (it.id == existing.id) {
                        existing.copy(status = status, planned = date.isAfter(LocalDate.now()), note = "")
                    } else {
                        it
                    }
                }
            }
            else -> state.attendance + AttendanceRecord(
                id = UUID.randomUUID().toString(),
                date = iso,
                subjectId = lesson.subjectId,
                lessonId = lesson.sourceId,
                slot = lesson.slot,
                status = status,
                planned = date.isAfter(LocalDate.now()),
                schoolYear = state.settings.schoolYear,
            )
        }
        state.copy(attendance = next)
    }

    /**
     * Potvrdí přítomnost ve všech dosud nevyplněných hodinách, které už skončily.
     * Existující absence, pozdní příchody ani brzké odchody se nepřepisují.
     * Vrací počet nově potvrzených hodin.
     */
    suspend fun markDayPresent(date: LocalDate, now: LocalDateTime = LocalDateTime.now()): Int {
        var created = 0
        update { state ->
            val ended = ScheduleEngine.lessonsForDate(state, date)
                .filter { !it.dropped && !it.excused && AttendanceEngine.hasEnded(date, it.end, now) }
            val missing = ended.filter { AttendanceEngine.recordFor(state.attendance, date, it) == null }
            if (missing.isEmpty()) return@update state
            created = missing.size
            state.copy(
                attendance = state.attendance + missing.map { lesson ->
                    AttendanceRecord(
                        id = UUID.randomUUID().toString(),
                        date = date.toString(),
                        subjectId = lesson.subjectId,
                        lessonId = lesson.sourceId,
                        slot = lesson.slot,
                        status = AttendanceStatus.PRESENT,
                        planned = false,
                        schoolYear = state.settings.schoolYear,
                    )
                },
            )
        }
        return created
    }

    /**
     * Naplánuje absenci na rozsah dní. Pokud je zadaný předmět nebo hodina,
     * vytvoří záznam jen pro odpovídající reálné hodiny v rozvrhu.
     */
    suspend fun planAttendance(
        from: LocalDate,
        to: LocalDate,
        subjectId: String?,
        slot: Int?,
        note: String,
    ) = update { state ->
        if (to.isBefore(from)) return@update state
        val created = mutableListOf<AttendanceRecord>()
        var date = from
        while (!date.isAfter(to)) {
            ScheduleEngine.lessonsForDate(state, date)
                .filter { !it.dropped && !it.excused }
                .filter { subjectId == null || it.subjectId == subjectId }
                .filter { slot == null || it.slot == slot }
                .forEach { lesson ->
                    val exists = state.attendance.any {
                        it.date == date.toString() && it.subjectId == lesson.subjectId &&
                            (it.lessonId == lesson.sourceId || it.lessonId == lesson.id)
                    }
                    if (!exists) {
                        created += AttendanceRecord(
                            id = UUID.randomUUID().toString(),
                            date = date.toString(),
                            subjectId = lesson.subjectId,
                            lessonId = lesson.sourceId,
                            slot = lesson.slot,
                            status = AttendanceStatus.ABSENT,
                            planned = true,
                            note = note.trim(),
                            schoolYear = state.settings.schoolYear,
                        )
                    }
                }
            date = date.plusDays(1)
        }
        if (created.isEmpty()) state else state.copy(attendance = state.attendance + created)
    }

    // ------------------------------------------------------------------ vysvědčení

    suspend fun saveReportGrade(report: ReportGrade) = update { state ->
        val stamped = report.copy(
            schoolYear = report.schoolYear.ifBlank { state.settings.schoolYear },
            semester = report.semester.coerceIn(1, 2),
        )
        val withoutSame = state.reportGrades.filterNot {
            it.subjectId == stamped.subjectId && it.semester == stamped.semester && it.id != stamped.id
        }
        val exists = withoutSame.any { it.id == stamped.id }
        state.copy(
            reportGrades = if (exists) {
                withoutSame.map { if (it.id == stamped.id) stamped else it }
            } else {
                withoutSame + stamped
            },
        )
    }

    suspend fun deleteReportGrade(id: String) = update { state ->
        state.copy(reportGrades = state.reportGrades.filterNot { it.id == id })
    }

    // ------------------------------------------------------------------ volno

    suspend fun addHoliday(holiday: Holiday) = update { state ->
        state.copy(holidays = state.holidays + holiday.copy(source = ""))
    }

    /**
     * Načte státní svátky a školní prázdniny pro zvolený kraj a školní rok.
     * Ručně zadané volno zůstává, dřívější data z kalendáře se nahradí.
     */
    suspend fun applyHolidayCalendar(
        countryId: String? = null,
        regionId: String? = null,
        turnus: Int? = null,
        schoolYearEnd: String? = null,
    ): AppState? = update { state ->
        val end = schoolYearEnd ?: state.settings.schoolYearEnd
        val country = HolidayCatalog.country(countryId ?: state.settings.country)
        val region = regionId ?: state.settings.region
        val selectedTurnus = when (country.id) {
            "CZ" -> CzechCalendar.validTurnus(turnus) ?: CzechCalendar.defaultTurnus(region)
            else -> turnus ?: state.settings.springTurnus
        }
        val generated = HolidayCatalog.holidaysForSchoolYear(end, country.id, region, selectedTurnus)
        val manual = state.holidays.filter { it.source != HolidayCatalog.SOURCE }
        state.copy(
            settings = state.settings.copy(
                country = country.id,
                region = region,
                springTurnus = selectedTurnus,
            ),
            holidays = (manual + generated)
                .distinctBy { "${it.name}|${it.from}|${it.to}" }
                .sortedWith(compareBy({ it.from }, { it.to }, { it.name })),
        )
    }

    /** Zpětně kompatibilní varianta pro český kalendář. */
    suspend fun applyCzechCalendar(
        regionId: String,
        turnus: Int? = null,
        schoolYearEnd: String? = null,
    ): AppState? = applyHolidayCalendar("CZ", regionId, turnus, schoolYearEnd)

    suspend fun deleteHoliday(holiday: Holiday) = update { state ->
        val index = state.holidays.indexOfFirst { it == holiday }
        if (index < 0) state else state.copy(holidays = state.holidays.filterIndexed { i, _ -> i != index })
    }

    // ------------------------------------------------------------------ nastavení

    suspend fun saveSchoolSettings(schoolYearEnd: String, semesterBreak: String, bells: List<Bell>) = update { state ->
        val settings = SchoolPeriods.normalize(
            state.settings.copy(
                schoolYearEnd = schoolYearEnd,
                semesterBreak = semesterBreak,
                bells = bells,
            ),
        )
        state.copy(settings = settings)
    }

    /**
     * Přepne pololetí. Známky a písemky aktuálního pololetí zůstanou uložené
     * pod svým `periodId`, takže se z nich stane archiv. Rozvrh, suplování,
     * prázdniny ani zvonění se nemění.
     */
    suspend fun switchSemester(semester: Int): AppState? = update { state ->
        val normalized = state.normalized()
        val target = semester.coerceIn(1, 2)
        if (normalized.settings.semester == target) {
            normalized
        } else {
            normalized.copy(settings = normalized.settings.copy(semester = target))
        }
    }

    /**
     * Zahájí nový školní rok. Staré známky a písemky zůstanou v archivu,
     * nové pololetí začíná prázdné. Volitelně přenese předměty, zvonění
     * a výchozí rozvrh.
     */
    suspend fun startNewSchoolYear(
        carrySubjects: Boolean,
        carryBells: Boolean,
        carrySchedule: Boolean,
    ): AppState? = update { state ->
        val current = state.normalized()
        val nextEnd = SchoolPeriods.nextSchoolYearEnd(current.settings.schoolYearEnd)
        val settings = SchoolPeriods.normalize(
            current.settings.copy(
                schoolYearEnd = nextEnd,
                schoolYear = "",
                semester = 1,
                semesterBreak = "",
                bells = if (carryBells) current.settings.bells else DemoData.defaultBells(),
            ),
        )
        val archivedSubjectIds = current.grades.map { it.subjectId }.toSet() +
            current.exams.map { it.subjectId }.toSet() +
            current.attendance.map { it.subjectId }.toSet() +
            current.reportGrades.map { it.subjectId }.toSet()
        val subjects = if (carrySubjects) {
            current.subjects
        } else {
            current.subjects.filter { it.id in archivedSubjectIds }
        }
        current.copy(
            subjects = subjects,
            schedule = if (carrySubjects && carrySchedule) current.schedule else emptyList(),
            holidays = if (settings.region.isNotBlank()) {
                CzechCalendar.holidaysForSchoolYear(
                    settings.schoolYearEnd,
                    settings.region,
                    settings.springTurnus.takeIf { it in 1..6 },
                )
            } else {
                emptyList()
            },
            exceptions = emptyList(),
            homework = emptyList(),
            settings = settings,
        )
    }

    /**
     * Sloučí rozvrh z JSONu do stávajících dat. Předměty a hodiny se doplní
     * nebo nahradí, ale známky, písemky a nastavení aktuálního pololetí zůstanou.
     * Prázdné části importu nic nesmažou.
     */
    suspend fun importSchedule(imported: AppState): AppState? = update { state ->
        val incoming = imported.normalized()
        val subjects = state.subjects.associateBy { it.id }.toMutableMap()
        incoming.subjects.forEach { subjects[it.id] = it }

        val importedWeekdays = incoming.schedule.map { it.weekday }.toSet()
        val schedule = if (incoming.schedule.isEmpty()) {
            state.schedule
        } else {
            state.schedule.filterNot { it.weekday in importedWeekdays } + incoming.schedule
        }

        val exceptions = if (incoming.exceptions.isEmpty()) {
            state.exceptions
        } else {
            val merged = state.exceptions.associateBy { it.date }.toMutableMap()
            incoming.exceptions.forEach { merged[it.date] = it }
            merged.values.toList()
        }

        val holidays = if (incoming.holidays.isEmpty()) {
            state.holidays
        } else {
            (state.holidays + incoming.holidays).distinctBy { Triple(it.name, it.from, it.to) }
        }

        state.copy(
            subjects = subjects.values.toList(),
            schedule = schedule,
            exceptions = exceptions,
            holidays = holidays,
            settings = state.settings.copy(
                bells = incoming.settings.bells.ifEmpty { state.settings.bells },
            ),
        )
    }

    suspend fun saveNotifications(settings: NotificationSettings) = update { state ->
        state.copy(settings = state.settings.copy(notifications = settings))
    }

    // ------------------------------------------------------------------ vzorová data

    suspend fun clearDemoData(): AppState? {
        val saved = mutex.withLock {
            val markers = dao.demoMarkers().map { it.key }.toSet()
            if (markers.isEmpty()) return null
            val current = _state.value
            val markedSubjectIds = current.subjects
                .filter { "subject:${it.id}" in markers }
                .map { it.id }
                .toSet()
            fun changeSubject(change: LessonChange): String? = change.subjectId
                ?: current.schedule.firstOrNull { it.id == change.sourceId }?.subjectId
            val userChanges = current.exceptions.flatMap { exception ->
                exception.lessons.filter { changeKey(exception.date, it) !in markers }
            }
            val keptSubjectIds = markedSubjectIds.filter { subjectId ->
                current.grades.any { it.subjectId == subjectId && "grade:${it.id}" !in markers } ||
                    current.exams.any { it.subjectId == subjectId && "exam:${it.id}" !in markers } ||
                    current.homework.any { it.subjectId == subjectId && "homework:${it.id}" !in markers } ||
                    current.attendance.any { it.subjectId == subjectId && "attendance:${it.id}" !in markers } ||
                    current.reportGrades.any { it.subjectId == subjectId && "report:${it.id}" !in markers } ||
                    current.schedule.any { it.subjectId == subjectId && "lesson:${it.id}" !in markers } ||
                    userChanges.any { changeSubject(it) == subjectId }
            }.toSet()
            val removedSubjects = markedSubjectIds - keptSubjectIds
            val protectedLessonIds = userChanges.mapNotNull { it.sourceId }.toSet()
            val removedLessons = current.schedule
                .filter { "lesson:${it.id}" in markers && it.id !in protectedLessonIds }
                .map { it.id }
                .toSet()
            val next = current.copy(
                subjects = current.subjects.filterNot { it.id in removedSubjects },
                schedule = current.schedule.filterNot {
                    (it.id in removedLessons || it.subjectId in removedSubjects) && it.id !in protectedLessonIds
                },
                grades = current.grades.filterNot { "grade:${it.id}" in markers || it.subjectId in removedSubjects },
                exams = current.exams.filterNot { "exam:${it.id}" in markers || it.subjectId in removedSubjects },
                homework = current.homework.filterNot { "homework:${it.id}" in markers || it.subjectId in removedSubjects },
                attendance = current.attendance.filterNot { "attendance:${it.id}" in markers || it.subjectId in removedSubjects },
                reportGrades = current.reportGrades.filterNot { "report:${it.id}" in markers || it.subjectId in removedSubjects },
                activities = current.activities.filterNot { "activity:${it.id}" in markers },
                schoolActions = current.schoolActions.filterNot { "schoolAction:${it.id}" in markers },
                holidays = current.holidays.filterNot { holidayKey(it) in markers },
                exceptions = current.exceptions.mapNotNull { exception ->
                    val kept = exception.lessons.filterNot { change ->
                        changeKey(exception.date, change) in markers ||
                            (changeSubject(change)?.let { it in removedSubjects } == true)
                    }
                    if (kept.isEmpty()) null else exception.copy(lessons = kept)
                },
                settings = current.settings.copy(
                    bells = if (current.settings.bells.all { "bell:${it.slot}" in markers }) {
                        DemoData.defaultBells()
                    } else {
                        current.settings.bells
                    },
                ),
            )
            val stamped = next.copy(
                updatedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS).toString(),
                revision = current.revision + 1,
            )
            persist(stamped, emptySet(), current)
            _state.value = stamped
            _demoPresent.value = false
            stamped
        }
        onStateSaved?.invoke(saved)
        return saved
    }

    suspend fun resetAll(): AppState? {
        val saved = mutex.withLock {
            val current = _state.value
            val empty = DemoData.emptyState().copy(
                updatedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS).toString(),
                revision = current.revision + 1,
            )
            persist(empty, emptySet(), current)
            _state.value = empty
            _demoPresent.value = false
            empty
        }
        onStateSaved?.invoke(saved)
        return saved
    }

    suspend fun seedDemoData(): AppState? {
        val saved = mutex.withLock {
            val current = _state.value
            val demo = DemoData.create()
            val empty = current.subjects.isEmpty() && current.schedule.isEmpty()
            val merged = if (empty) {
                demo
            } else {
                val occupied = current.schedule.map { it.weekday to it.slot }.toSet()
                current.copy(
                    subjects = (current.subjects + demo.subjects).distinctBy { it.id },
                    schedule = (current.schedule + demo.schedule.filterNot { (it.weekday to it.slot) in occupied })
                        .distinctBy { it.id },
                    grades = (current.grades + demo.grades).distinctBy { it.id },
                    exams = (current.exams + demo.exams).distinctBy { it.id },
                    homework = (current.homework + demo.homework).distinctBy { it.id },
                    attendance = (current.attendance + demo.attendance).distinctBy { it.id },
                    reportGrades = (current.reportGrades + demo.reportGrades).distinctBy { it.id },
                    activities = (current.activities + demo.activities).distinctBy { it.id },
                    holidays = (current.holidays + demo.holidays).distinctBy { holidayKey(it) },
                    exceptions = mergeExceptions(current.exceptions, demo.exceptions),
                )
            }.copy(
                updatedAt = Instant.now().truncatedTo(ChronoUnit.MILLIS).toString(),
                revision = current.revision + 1,
            )
            val markers = keysOf(demo) - keysOf(current)
            persist(merged, markers, current)
            _state.value = merged
            _demoPresent.value = hasDemoItems(markers)
            merged
        }
        onStateSaved?.invoke(saved)
        return saved
    }

    private fun mergeExceptions(current: List<DayException>, demo: List<DayException>): List<DayException> {
        val merged = current.toMutableList()
        demo.forEach { incoming ->
            val index = merged.indexOfFirst { it.date == incoming.date }
            if (index < 0) {
                merged += incoming
            } else {
                val existing = merged[index]
                merged[index] = existing.copy(
                    lessons = (existing.lessons + incoming.lessons).distinctBy { it.sourceId ?: it.id },
                )
            }
        }
        return merged
    }

    // ------------------------------------------------------------------ pomocné

    private fun bindExam(state: AppState, exam: Exam): Exam {
        val date = ScheduleEngine.parseDate(exam.date) ?: return exam
        val lessons = ScheduleEngine.lessonsForDate(state, date).filter { !it.dropped }
        val selected = exam.lessonId?.let { key ->
            lessons.firstOrNull { it.id == key || it.sourceId == key }
        }
        val lesson = selected ?: lessons.firstOrNull { it.subjectId == exam.subjectId }
        return exam.copy(lessonId = lesson?.sourceId)
    }

    private fun bindHomework(state: AppState, homework: Homework): Homework {
        val date = ScheduleEngine.parseDate(homework.date) ?: return homework
        val lessons = ScheduleEngine.lessonsForDate(state, date).filter { !it.dropped }
        val selected = homework.lessonId?.let { key ->
            lessons.firstOrNull { it.id == key || it.sourceId == key }
        }
        val lesson = selected ?: lessons.firstOrNull { it.subjectId == homework.subjectId }
        return homework.copy(lessonId = lesson?.sourceId)
    }

    private fun applyLessonChange(
        state: AppState,
        date: LocalDate,
        change: LessonChange,
        extra: Boolean,
    ): AppState {
        val iso = date.toString()
        val exception = state.exceptions.firstOrNull { it.date == iso } ?: DayException(iso)
        val lessons = exception.lessons.toMutableList()
        if (extra) {
            val index = lessons.indexOfFirst { it.extra && it.id == change.id }
            if (index >= 0) lessons[index] = change else lessons += change
        } else {
            val index = lessons.indexOfFirst { !it.extra && it.sourceId == change.sourceId }
            if (index >= 0) lessons[index] = change else lessons += change
        }
        val updated = exception.copy(lessons = lessons)
        val exceptions = if (state.exceptions.any { it.date == iso }) {
            state.exceptions.map { if (it.date == iso) updated else it }
        } else {
            state.exceptions + updated
        }
        return state.copy(exceptions = exceptions)
    }

    /** Zvonění se do „vzorových dat“ nepočítá, zůstává jako nastavení i po smazání vzoru. */
    private fun hasDemoItems(markers: Set<String>): Boolean = markers.any { !it.startsWith("bell:") }

    private fun holidayKey(holiday: Holiday): String = "holiday:${holiday.from}:${holiday.to}:${holiday.name}"

    private fun changeKey(date: String, change: LessonChange): String =
        "change:$date:${change.sourceId ?: change.id}"

    private fun keysOf(state: AppState): Set<String> = buildSet {
        state.subjects.forEach { add("subject:${it.id}") }
        state.schedule.forEach { add("lesson:${it.id}") }
        state.grades.forEach { add("grade:${it.id}") }
        state.exams.forEach { add("exam:${it.id}") }
        state.homework.forEach { add("homework:${it.id}") }
        state.attendance.forEach { add("attendance:${it.id}") }
        state.reportGrades.forEach { add("report:${it.id}") }
        state.activities.forEach { add("activity:${it.id}") }
        state.schoolActions.forEach { add("schoolAction:${it.id}") }
        state.holidays.forEach { add(holidayKey(it)) }
        state.exceptions.forEach { exception ->
            exception.lessons.forEach { add(changeKey(exception.date, it)) }
        }
        state.settings.bells.forEach { add("bell:${it.slot}") }
    }

    private suspend fun readState(meta: MetaEntity): AppState {
        val subjects = dao.subjects().map { Subject(it.id, it.name, it.abbr) }
        val lessons = dao.lessons().map {
            Lesson(
                id = it.id,
                weekday = it.weekday,
                slot = it.slot,
                subjectId = it.subjectId,
                teacher = it.teacher,
                room = it.room,
                start = it.start,
                end = it.end,
            )
        }
        val changes = dao.lessonChanges().groupBy { it.date }
        val exceptions = dao.dayExceptions().map { exception ->
            DayException(
                date = exception.date,
                lessons = changes[exception.date].orEmpty().map { it.toModel() },
            )
        }
        val grades = dao.grades().map {
            Grade(it.id, it.subjectId, it.value, it.weight, it.star, it.date, it.periodId, it.note)
        }.sortedWith(compareByDescending<Grade> { it.date }.thenBy { it.id })
        val exams = dao.exams().map {
            Exam(it.id, it.title, it.description, it.subjectId, it.date, it.lessonId, it.gradeId, it.periodId)
        }.sortedWith(compareBy<Exam> { it.date }.thenBy { it.title })
        val homework = dao.homework().map {
            Homework(it.id, it.title, it.description, it.subjectId, it.date, it.lessonId, it.done, it.periodId)
        }.sortedWith(compareBy<Homework> { it.date }.thenBy { it.title })
        val attendance = dao.attendance().map {
            AttendanceRecord(
                id = it.id,
                date = it.date,
                subjectId = it.subjectId,
                lessonId = it.lessonId,
                slot = it.slot,
                status = runCatching { AttendanceStatus.valueOf(it.status) }.getOrDefault(AttendanceStatus.ABSENT),
                planned = it.planned,
                note = it.note,
                schoolYear = it.schoolYear,
            )
        }.sortedWith(compareBy<AttendanceRecord> { it.date }.thenBy { it.subjectId })
        val reportGrades = dao.reportGrades().map {
            ReportGrade(it.id, it.subjectId, it.semester, it.value, it.note, it.schoolYear)
        }
        return AppState(
            version = meta.version,
            subjects = subjects,
            schedule = lessons,
            exceptions = exceptions,
            holidays = dao.holidays().map { Holiday(it.name, it.from, it.to, it.source) },
            grades = grades,
            exams = exams,
            homework = homework,
            attendance = attendance,
            reportGrades = reportGrades,
            activities = dao.activities().map {
                Activity(
                    id = it.id,
                    name = it.name,
                    weekday = it.weekday,
                    start = it.start,
                    end = it.end,
                    place = it.place,
                    note = it.note,
                    color = it.color,
                    icon = runCatching { ActivityIcon.valueOf(it.icon) }.getOrDefault(ActivityIcon.SPORT),
                    date = it.date,
                )
            },
            schoolActions = dao.schoolActions().map {
                SchoolAction(
                    id = it.id,
                    name = it.name,
                    from = it.fromDate,
                    to = it.toDate,
                    fromSlot = it.fromSlot,
                    toSlot = it.toSlot,
                    note = it.note,
                    schoolYear = it.schoolYear,
                )
            },
            settings = AppSettings(
                schoolYearEnd = meta.schoolYearEnd,
                schoolYear = meta.schoolYear,
                semester = meta.semester,
                semesterBreak = meta.semesterBreak,
                bells = dao.bells().map { Bell(it.slot, it.start, it.end) },
                notifications = NotificationSettings(
                    enabled = meta.notifEnabled,
                    lessonLead = meta.lessonLead,
                    testReminderHour = meta.reminderHour,
                ),
                attendance = AttendanceSettings(
                    enabled = meta.attendanceEnabled,
                    scope = runCatching { cz.skolnicek.app.data.model.AttendanceScope.valueOf(meta.attendanceScope) }
                        .getOrDefault(cz.skolnicek.app.data.model.AttendanceScope.SEMESTER),
                    thresholdPercent = meta.attendanceThreshold.coerceIn(0, 100),
                ),
                country = meta.country,
                region = meta.region,
                springTurnus = meta.springTurnus,
            ),
            updatedAt = meta.updatedAt,
            revision = meta.revision,
        ).normalized()
    }

    private suspend fun persist(state: AppState, markers: Set<String>, previous: AppState? = null) {
        val uniqueErrors = BackupCodec.uniqueErrors(state)
        require(uniqueErrors.isEmpty()) { uniqueErrors.joinToString(" ") }
        val subjectsChanged = previous?.subjects != state.subjects
        val scheduleChanged = previous?.schedule != state.schedule
        val exceptionsChanged = previous?.exceptions != state.exceptions
        val holidaysChanged = previous?.holidays != state.holidays
        val gradesChanged = previous?.grades != state.grades
        val examsChanged = previous?.exams != state.exams
        val homeworkChanged = previous?.homework != state.homework
        val attendanceChanged = previous?.attendance != state.attendance
        val reportGradesChanged = previous?.reportGrades != state.reportGrades
        val activitiesChanged = previous?.activities != state.activities
        val schoolActionsChanged = previous?.schoolActions != state.schoolActions
        val bellsChanged = previous?.settings?.bells != state.settings.bells

        db.withTransaction {
            if (subjectsChanged) {
                dao.clearSubjects()
                dao.insertSubjects(
                    state.subjects.mapIndexed { index, subject ->
                        SubjectEntity(subject.id, subject.name, subject.abbr, index)
                    },
                )
            }
            if (scheduleChanged) {
                dao.clearLessons()
                dao.insertLessons(
                    state.schedule.map {
                        LessonEntity(it.id, it.weekday, it.slot, it.subjectId, it.teacher, it.room, it.start, it.end)
                    },
                )
            }
            if (exceptionsChanged) {
                dao.clearDayExceptions()
                dao.clearLessonChanges()
                dao.insertDayExceptions(state.exceptions.map { DayExceptionEntity(it.date) })
                dao.insertLessonChanges(
                    state.exceptions.flatMap { exception ->
                        exception.lessons.mapIndexed { index, change ->
                            LessonChangeEntity(
                                date = exception.date,
                                position = index,
                                id = change.id,
                                sourceId = change.sourceId,
                                extra = change.extra,
                                subjectId = change.subjectId,
                                slot = change.slot,
                                teacher = change.teacher,
                                room = change.room,
                                start = change.start,
                                end = change.end,
                                note = change.note,
                                dropped = change.dropped,
                            )
                        }
                    },
                )
            }
            if (holidaysChanged) {
                dao.clearHolidays()
                dao.insertHolidays(
                    state.holidays.mapIndexed { index, holiday ->
                        HolidayEntity(
                            name = holiday.name,
                            from = holiday.from,
                            to = holiday.to,
                            position = index,
                            source = holiday.source,
                        )
                    },
                )
            }
            if (gradesChanged) {
                dao.clearGrades()
                dao.insertGrades(
                    state.grades.map {
                        GradeEntity(it.id, it.subjectId, it.value, it.weight, it.star, it.date, it.periodId, it.note)
                    },
                )
            }
            if (examsChanged) {
                dao.clearExams()
                dao.insertExams(
                    state.exams.map {
                        ExamEntity(it.id, it.title, it.description, it.subjectId, it.date, it.lessonId, it.gradeId, it.periodId)
                    },
                )
            }
            if (homeworkChanged) {
                dao.clearHomework()
                dao.insertHomework(
                    state.homework.map {
                        HomeworkEntity(it.id, it.title, it.description, it.subjectId, it.date, it.lessonId, it.done, it.periodId)
                    },
                )
            }
            if (attendanceChanged) {
                dao.clearAttendance()
                dao.insertAttendance(
                    state.attendance.map {
                        AttendanceEntity(
                            id = it.id,
                            date = it.date,
                            subjectId = it.subjectId,
                            lessonId = it.lessonId,
                            slot = it.slot,
                            status = it.status.name,
                            planned = it.planned,
                            note = it.note,
                            schoolYear = it.schoolYear,
                        )
                    },
                )
            }
            if (reportGradesChanged) {
                dao.clearReportGrades()
                dao.insertReportGrades(
                    state.reportGrades.map {
                        ReportGradeEntity(it.id, it.subjectId, it.semester, it.value, it.note, it.schoolYear)
                    },
                )
            }
            if (activitiesChanged) {
                dao.clearActivities()
                dao.insertActivities(
                    state.activities.mapIndexed { index, activity ->
                        ActivityEntity(
                            id = activity.id,
                            name = activity.name,
                            weekday = activity.weekday,
                            start = activity.start,
                            end = activity.end,
                            place = activity.place,
                            note = activity.note,
                            color = activity.color,
                            icon = activity.icon.name,
                            date = activity.date,
                            position = index,
                        )
                    },
                )
            }
            if (schoolActionsChanged) {
                dao.clearSchoolActions()
                dao.insertSchoolActions(
                    state.schoolActions.mapIndexed { index, action ->
                        SchoolActionEntity(
                            id = action.id,
                            name = action.name,
                            fromDate = action.from,
                            toDate = action.to,
                            fromSlot = action.fromSlot,
                            toSlot = action.toSlot,
                            note = action.note,
                            schoolYear = action.schoolYear,
                            position = index,
                        )
                    },
                )
            }
            if (bellsChanged) {
                dao.clearBells()
                dao.insertBells(state.settings.bells.map { BellEntity(it.slot, it.start, it.end) })
            }
            dao.insertMeta(
                MetaEntity(
                    version = state.version,
                    schoolYearEnd = state.settings.schoolYearEnd,
                    schoolYear = state.settings.schoolYear,
                    semester = state.settings.semester,
                    semesterBreak = state.settings.semesterBreak,
                    notifEnabled = state.settings.notifications.enabled,
                    lessonLead = state.settings.notifications.lessonLead,
                    reminderHour = state.settings.notifications.testReminderHour,
                    attendanceEnabled = state.settings.attendance.enabled,
                    attendanceScope = state.settings.attendance.scope.name,
                    attendanceThreshold = state.settings.attendance.thresholdPercent,
                    country = state.settings.country,
                    region = state.settings.region,
                    springTurnus = state.settings.springTurnus,
                    updatedAt = state.updatedAt,
                    revision = state.revision,
                ),
            )
            dao.clearDemoMarkers()
            if (markers.isNotEmpty()) {
                dao.insertDemoMarkers(markers.map { DemoMarkerEntity(it) })
            }
        }
    }

    private fun LessonChangeEntity.toModel(): LessonChange = LessonChange(
        id = id,
        sourceId = sourceId,
        extra = extra,
        subjectId = subjectId,
        slot = slot,
        teacher = teacher,
        room = room,
        start = start,
        end = end,
        note = note,
        dropped = dropped,
    )

    fun newId(): String = UUID.randomUUID().toString()
}
