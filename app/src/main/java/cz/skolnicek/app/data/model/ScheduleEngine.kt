package cz.skolnicek.app.data.model

import cz.skolnicek.app.util.AppLocale
import cz.skolnicek.app.util.Czech
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object ScheduleEngine {

    val czechLocale: Locale get() = AppLocale.locale

    private fun isCzech(): Boolean = AppLocale.locale.language == "cs"

    private fun localizedDay(dayOfWeek: Int, style: TextStyle, czech: List<String>): String {
        val index = (dayOfWeek - 1).coerceIn(0, 6)
        return if (isCzech()) {
            czech[index]
        } else {
            DayOfWeek.of(index + 1).getDisplayName(style, AppLocale.locale)
        }
    }

    private val dayNamesShort = listOf("Po", "Út", "St", "Čt", "Pá", "So", "Ne")
    private val dayNamesFull = listOf("Pondělí", "Úterý", "Středa", "Čtvrtek", "Pátek", "Sobota", "Neděle")
    private val dayNamesNominative = listOf("pondělí", "úterý", "středa", "čtvrtek", "pátek", "sobota", "neděle")
    private val dayNamesGenitive = listOf("pondělí", "úterý", "středy", "čtvrtka", "pátku", "soboty", "neděle")
    private val dayNamesAccusative = listOf("pondělí", "úterý", "středu", "čtvrtek", "pátek", "sobotu", "neděli")

    fun shortDay(dayOfWeek: Int): String = localizedDay(dayOfWeek, TextStyle.SHORT, dayNamesShort)
    fun fullDay(dayOfWeek: Int): String = localizedDay(dayOfWeek, TextStyle.FULL, dayNamesFull)
    fun nominativeDay(dayOfWeek: Int): String = localizedDay(dayOfWeek, TextStyle.FULL, dayNamesNominative)
    fun genitiveDay(dayOfWeek: Int): String = localizedDay(dayOfWeek, TextStyle.FULL, dayNamesGenitive)
    fun accusativeDay(dayOfWeek: Int): String = localizedDay(dayOfWeek, TextStyle.FULL, dayNamesAccusative)

    fun isWeekend(date: LocalDate): Boolean = date.dayOfWeek.value > 5

    fun isSchoolDay(date: LocalDate): Boolean = !isWeekend(date)

    fun parseDate(value: String): LocalDate? = try {
        LocalDate.parse(value, DateTimeFormatter.ISO_LOCAL_DATE)
    } catch (_: Exception) {
        null
    }

    fun parseTime(value: String): LocalTime? = try {
        LocalTime.parse(value, DateTimeFormatter.ofPattern("HH:mm"))
    } catch (_: Exception) {
        null
    }

    fun minutesOfDay(value: String): Int {
        val time = parseTime(value) ?: return Int.MAX_VALUE
        return time.hour * 60 + time.minute
    }

    fun dateTime(date: LocalDate, time: String): java.time.LocalDateTime? {
        val parsed = parseTime(time) ?: return null
        return date.atTime(parsed)
    }

    fun formattedDate(date: LocalDate): String = Czech.longDate(date)

    fun formattedDateShort(date: LocalDate): String = Czech.shortDate(date)

    fun formattedDateDayMonth(date: LocalDate): String = Czech.dayMonth(date)

    fun monthYear(date: LocalDate): String = Czech.monthYear(date)

    fun weekdayAndDate(date: LocalDate): String =
        "${nominativeDay(date.dayOfWeek.value)} ${Czech.dayMonth(date)}"

    fun weekStart(date: LocalDate): LocalDate = date.minusDays((date.dayOfWeek.value - 1).toLong())

    fun weekDates(start: LocalDate): List<LocalDate> = (0L..6L).map { start.plusDays(it) }

    fun holidayFor(state: AppState, date: LocalDate): Holiday? {
        val iso = date.toString()
        return state.holidays
            .filter { it.from <= iso && it.to >= iso }
            .minByOrNull { if (it.name.contains("prázdnin", ignoreCase = true)) 0 else 1 }
    }

    fun scheduleForDate(state: AppState, date: LocalDate): DaySchedule {
        val actions = SchoolActions.forDate(state, date)
        val holiday = holidayFor(state, date)
        if (holiday != null) return DaySchedule(holiday, emptyList(), actions)
        val weekday = date.dayOfWeek.value
        if (weekday > 5) return DaySchedule(null, emptyList(), actions)

        val lessons = state.schedule
            .filter { it.weekday == weekday }
            .map { it.toResolved() }
            .toMutableList()

        val exception = state.exceptions.firstOrNull { it.date == date.toString() }
        exception?.lessons?.forEach { change ->
            if (change.extra) {
                val id = change.id ?: return@forEach
                lessons += ResolvedLesson(
                    id = id,
                    sourceId = id,
                    subjectId = change.subjectId.orEmpty(),
                    slot = change.slot ?: 0,
                    teacher = change.teacher.orEmpty(),
                    room = change.room.orEmpty(),
                    start = change.start.orEmpty(),
                    end = change.end.orEmpty(),
                    note = change.note.orEmpty(),
                    dropped = change.dropped,
                    changed = true,
                    extra = true,
                )
            } else {
                val index = lessons.indexOfFirst { it.sourceId == change.sourceId }
                if (index < 0) return@forEach
                val target = lessons[index]
                lessons[index] = target.copy(
                    subjectId = change.subjectId ?: target.subjectId,
                    slot = change.slot ?: target.slot,
                    teacher = change.teacher ?: target.teacher,
                    room = change.room ?: target.room,
                    start = change.start ?: target.start,
                    end = change.end ?: target.end,
                    note = change.note ?: target.note,
                    dropped = change.dropped,
                    changed = true,
                )
            }
        }
        val marked = lessons.map { lesson ->
            val action = actions.firstOrNull { it.covers(date, lesson.slot) }
            if (action == null) lesson else lesson.copy(schoolActionName = action.name)
        }
        return DaySchedule(null, marked.sortedWith(compareBy({ it.start }, { it.slot })), actions)
    }

    fun lessonsForDate(state: AppState, date: LocalDate): List<ResolvedLesson> =
        scheduleForDate(state, date).lessons

    /** Mimoškolní aktivity dne. Nejsou součástí vyučování ani docházky. */
    fun activitiesForDate(state: AppState, date: LocalDate): List<Activity> =
        state.activities.filter { it.occursOn(date) }
            .sortedWith(compareBy({ it.start }, { it.name.lowercase(czechLocale) }))

    /** Výchozí rozvrh bez volna a bez suplování (pro náhled „běžného“ dne). */
    fun baseLessons(state: AppState, weekday: Int): List<ResolvedLesson> =
        state.schedule.filter { it.weekday == weekday }
            .map { it.toResolved() }
            .sortedWith(compareBy({ it.start }, { it.slot }))

    fun findLesson(state: AppState, date: LocalDate, key: String): ResolvedLesson? =
        lessonsForDate(state, date).firstOrNull { it.sourceId == key || it.id == key }

    fun attachExams(state: AppState, date: LocalDate): List<AttachedExam> {
        val iso = date.toString()
        val lessons = lessonsForDate(state, date).filter { !it.dropped }
        return state.currentExams
            .filter { it.date == iso && it.gradeId == null }
            .map { exam -> AttachedExam(exam, lessonForExam(exam, lessons)) }
            .sortedBy { it.exam.title.lowercase(czechLocale) }
    }

    fun lessonForExam(exam: Exam, lessons: List<ResolvedLesson>): ResolvedLesson? {
        val selected = exam.lessonId?.let { key ->
            lessons.firstOrNull { it.id == key || it.sourceId == key }
        }
        return selected ?: lessons.firstOrNull { it.subjectId == exam.subjectId }
    }

    fun attachHomework(state: AppState, date: LocalDate): List<AttachedHomework> {
        val iso = date.toString()
        val lessons = lessonsForDate(state, date).filter { !it.dropped }
        return state.currentHomework
            .filter { it.date == iso }
            .map { homework -> AttachedHomework(homework, lessonForHomework(homework, lessons)) }
            .sortedBy { it.homework.title.lowercase(czechLocale) }
    }

    fun lessonForHomework(homework: Homework, lessons: List<ResolvedLesson>): ResolvedLesson? {
        val selected = homework.lessonId?.let { key ->
            lessons.firstOrNull { it.id == key || it.sourceId == key }
        }
        return selected ?: lessons.firstOrNull { it.subjectId == homework.subjectId }
    }

    /** Možnosti vazby písemky/DÚ na konkrétní hodinu, včetně spojené dvojhodinovky. */
    fun lessonChoices(state: AppState, date: LocalDate, subjectId: String): List<LessonChoice> {
        val lessons = lessonsForDate(state, date)
            .filter { !it.dropped && it.subjectId == subjectId }
        return groupLessons(lessons).map { group ->
            val slots = if (group.combined) {
                "H${group.lesson.slot}–H${group.secondSlot}"
            } else {
                "H${group.lesson.slot}"
            }
            val room = group.lesson.room.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()
            LessonChoice(
                lessonId = group.lesson.sourceId,
                label = "$slots · ${group.lesson.start}–${group.end}$room",
            )
        }
    }

    /** Celé časové rozmezí hodiny, u dvojhodinovky včetně druhé vyučovací hodiny. */
    fun lessonRange(state: AppState, date: LocalDate, lesson: ResolvedLesson): String {
        val group = groupLessons(lessonsForDate(state, date))
            .firstOrNull { lesson.id in it.combinedIds || lesson.sourceId in it.combinedIds }
        return if (group != null) "${group.lesson.start}–${group.end}" else "${lesson.start}–${lesson.end}"
    }

    fun lessonRange(state: AppState, date: LocalDate, lessonId: String?): String? {
        if (lessonId.isNullOrBlank()) return null
        val lesson = lessonsForDate(state, date).firstOrNull {
            it.id == lessonId || it.sourceId == lessonId
        } ?: return null
        return lessonRange(state, date, lesson)
    }

    fun groupLessons(lessons: List<ResolvedLesson>): List<LessonGroup> {
        val groups = mutableListOf<LessonGroup>()
        var index = 0
        while (index < lessons.size) {
            val first = lessons[index]
            val second = lessons.getOrNull(index + 1)
            val combines = second != null &&
                !first.dropped && !second.dropped &&
                first.excused == second.excused &&
                first.schoolActionName == second.schoolActionName &&
                first.slot + 1 == second.slot &&
                first.subjectId == second.subjectId &&
                first.teacher == second.teacher &&
                first.room == second.room &&
                first.end <= second.start
            if (combines) {
                groups += LessonGroup(
                    lesson = first,
                    end = second.end,
                    combined = true,
                    combinedIds = listOf(first.sourceId, second.sourceId),
                    secondSlot = second.slot,
                )
                index += 2
            } else {
                groups += LessonGroup(
                    lesson = first,
                    end = first.end,
                    combined = false,
                    combinedIds = listOf(first.sourceId),
                    secondSlot = null,
                )
                index += 1
            }
        }
        return groups
    }

    fun Lesson.toResolved(): ResolvedLesson = ResolvedLesson(
        id = id,
        sourceId = id,
        subjectId = subjectId,
        slot = slot,
        teacher = teacher,
        room = room,
        start = start,
        end = end,
        note = "",
        dropped = false,
        changed = false,
        extra = false,
    )
}
