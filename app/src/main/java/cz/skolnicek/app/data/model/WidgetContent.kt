package cz.skolnicek.app.data.model

import cz.skolnicek.app.R
import cz.skolnicek.app.util.Plurals
import java.time.LocalDate
import java.time.LocalDateTime

data class WidgetLessonRow(
    val start: String,
    val end: String,
    val subject: String,
    val teacher: String,
    val room: String,
    val changed: Boolean,
    val dropped: Boolean,
    val exams: List<String>,
    val homework: List<String>,
    val notices: List<String> = exams.map { "Písemka: $it" } + homework.map { "DÚ: $it" },
) {
    val detail: String
        get() = listOf(teacher, room).filter { it.isNotBlank() }.joinToString(" · ")
}

data class WidgetActivityRow(
    val start: String,
    val end: String,
    val name: String,
    val place: String,
)

data class DayWidgetContent(
    val date: LocalDate,
    val label: String,
    val holidayName: String?,
    val lessons: List<WidgetLessonRow>,
    val activities: List<WidgetActivityRow>,
    val extra: List<String>,
    val lessonCount: Int,
    val emptyTitle: String? = null,
    val nextSchoolDetail: String? = null,
)

enum class CompactKind { CURRENT, NEXT, NEXT_DAY, WEEKEND, HOLIDAY, EMPTY }

data class CompactWidgetContent(
    val kind: CompactKind,
    val eyebrow: String,
    val title: String,
    val time: String,
    val detail: String,
    val notices: List<String>,
)

/** Čistá datová logika widgetů, nezávislá na Glance a Androidu. */
object WidgetContentBuilder {

    /** Widget nemá kontext vždy k dispozici, proto zůstává český text jako fallback. */
    private class Strings(val context: android.content.Context?) {
        fun t(id: Int, fallback: String, vararg args: Any): String =
            context?.getString(id, *args) ?: fallback
    }

    private data class Attachment(
        val id: String,
        val label: String,
    )

    fun compactSafe(state: AppState, now: LocalDateTime, context: android.content.Context? = null): CompactWidgetContent =
        try {
            compact(state, now, context)
        } catch (_: Exception) {
            compactFallback(now, context)
        }

    fun compact(state: AppState, now: LocalDateTime, context: android.content.Context? = null): CompactWidgetContent {
        val strings = Strings(context)
        val today = now.toLocalDate()
        val schedule = ScheduleEngine.scheduleForDate(state, today)
        val holiday = schedule.holiday
        if (holiday != null) {
            val next = nextSchoolDay(state, today.plusDays(1))
            return CompactWidgetContent(
                kind = CompactKind.HOLIDAY,
                eyebrow = "Volno",
                title = holiday.name,
                time = ScheduleEngine.formattedDateDayMonth(today),
                detail = nextSchoolDetail(state, next, strings),
                notices = next?.let { noticesForDate(state, it, strings).take(2) }.orEmpty(),
            )
        }

        if (ScheduleEngine.isWeekend(today)) {
            val next = nextSchoolDay(state, today.plusDays(1))
            return CompactWidgetContent(
                kind = CompactKind.WEEKEND,
                eyebrow = strings.t(R.string.vikend, "Víkend"),
                title = strings.t(R.string.bez_vyuky, "Bez výuky"),
                time = "${ScheduleEngine.shortDay(today.dayOfWeek.value)} ${ScheduleEngine.formattedDateDayMonth(today)}",
                detail = nextSchoolDetail(state, next, strings),
                notices = next?.let { noticesForDate(state, it, strings).take(2) }.orEmpty(),
            )
        }

        val groups = ScheduleEngine.groupLessons(schedule.lessons)
            .filter { !it.lesson.dropped }
        val minutes = now.hour * 60 + now.minute
        val current = groups.firstOrNull {
            minutes >= ScheduleEngine.minutesOfDay(it.lesson.start) &&
                minutes < ScheduleEngine.minutesOfDay(it.end)
        }
        if (current != null) return lessonContent(state, today, current, strings.t(R.string.widget_prave_probiha, "Právě probíhá"), CompactKind.CURRENT, strings)

        val next = groups.firstOrNull { ScheduleEngine.minutesOfDay(it.lesson.start) > minutes }
        if (next != null) return lessonContent(state, today, next, strings.t(R.string.widget_nasledujici_hodina, "Následující hodina"), CompactKind.NEXT, strings)

        val nextDate = nextSchoolDay(state, today.plusDays(1))
            ?: return CompactWidgetContent(
                kind = CompactKind.EMPTY,
                eyebrow = strings.t(R.string.widget_volno, "Volno"),
                title = strings.t(R.string.widget_prazdniny, "Prázdniny"),
                time = ScheduleEngine.formattedDateDayMonth(today),
                detail = strings.t(R.string.widget_zatim_bez_vyuky, "Zatím není naplánovaná další výuka."),
                notices = emptyList(),
            )
        return CompactWidgetContent(
            kind = CompactKind.NEXT_DAY,
            eyebrow = strings.t(R.string.widget_dalsi_skolni_den, "Další školní den"),
            title = dayLabel(nextDate),
            time = lessonCountText(state, nextDate, strings),
            detail = nextDayDetail(state, nextDate, strings),
            notices = noticesForDate(state, nextDate, strings).take(2),
        )
    }

    fun daySafe(state: AppState, date: LocalDate, context: android.content.Context? = null): DayWidgetContent =
        try {
            day(state, date, context)
        } catch (_: Exception) {
            dayFallback(date, context)
        }

    fun day(state: AppState, date: LocalDate, context: android.content.Context? = null): DayWidgetContent {
        val strings = Strings(context)
        val schedule = ScheduleEngine.scheduleForDate(state, date)
        val groups = ScheduleEngine.groupLessons(schedule.lessons)
        val allExams = state.currentExams.filter { it.date == date.toString() && it.gradeId == null }
        val allHomework = state.currentHomework.filter { it.date == date.toString() && !it.done }
        val attachedExamIds = mutableSetOf<String>()
        val attachedHomeworkIds = mutableSetOf<String>()

        val lessons = groups.map { group ->
            val exams = examsForGroup(state, date, group)
            val homework = homeworkForGroup(state, date, group)
            attachedExamIds += exams.map { it.id }
            attachedHomeworkIds += homework.map { it.id }
            WidgetLessonRow(
                start = group.lesson.start,
                end = group.end,
                subject = state.subjectName(group.lesson.subjectId),
                teacher = group.lesson.teacher,
                room = group.lesson.room,
                changed = group.lesson.changed,
                dropped = group.lesson.dropped,
                exams = exams.map { it.label },
                homework = homework.map { it.label },
            )
        }

        val extra = allExams.filter { it.id !in attachedExamIds }.map { "Písemka: ${it.title}" } +
            allHomework.filter { it.id !in attachedHomeworkIds }.map { "DÚ: ${it.title}" }
        val noSchool = schedule.holiday != null || lessons.isEmpty()
        val next = if (noSchool) nextSchoolDay(state, date.plusDays(1)) else null

        return DayWidgetContent(
            date = date,
            label = dayLabel(date),
            holidayName = schedule.holiday?.name,
            lessons = lessons,
            activities = ScheduleEngine.activitiesForDate(state, date).map {
                WidgetActivityRow(it.start, it.end, it.name, it.place)
            },
            extra = extra,
            lessonCount = schedule.lessons.count { !it.dropped },
            emptyTitle = when {
                schedule.holiday != null -> null
                ScheduleEngine.isWeekend(date) -> strings.t(R.string.vikend, "Víkend")
                lessons.isEmpty() -> strings.t(R.string.bez_vyuky, "Bez výuky")
                else -> null
            },
            nextSchoolDetail = nextSchoolDetail(state, next, strings),
        )
    }

    fun compactFallback(now: LocalDateTime, context: android.content.Context? = null): CompactWidgetContent {
        val strings = Strings(context)
        val today = now.toLocalDate()
        val weekend = ScheduleEngine.isWeekend(today)
        return CompactWidgetContent(
            kind = if (weekend) CompactKind.WEEKEND else CompactKind.EMPTY,
            eyebrow = if (weekend) {
                strings.t(R.string.vikend, "Víkend")
            } else {
                strings.t(R.string.bez_vyuky, "Bez výuky")
            },
            title = if (weekend) {
                strings.t(R.string.bez_vyuky, "Bez výuky")
            } else {
                strings.t(R.string.data_nejsou_dostupna, "Data nejsou dostupná")
            },
            time = "${ScheduleEngine.shortDay(today.dayOfWeek.value)} ${ScheduleEngine.formattedDateDayMonth(today)}",
            detail = strings.t(R.string.otevri_skolnicek, "Otevři Školníček pro obnovení dat."),
            notices = emptyList(),
        )
    }

    fun dayFallback(date: LocalDate, context: android.content.Context? = null): DayWidgetContent {
        val strings = Strings(context)
        val weekend = ScheduleEngine.isWeekend(date)
        return DayWidgetContent(
            date = date,
            label = dayLabel(date),
            holidayName = null,
            lessons = emptyList(),
            activities = emptyList(),
            extra = emptyList(),
            lessonCount = 0,
            emptyTitle = if (weekend) {
                strings.t(R.string.vikend, "Víkend")
            } else {
                strings.t(R.string.bez_vyuky, "Bez výuky")
            },
            nextSchoolDetail = strings.t(R.string.otevri_skolnicek, "Otevři Školníček pro obnovení dat."),
        )
    }

    private fun lessonContent(
        state: AppState,
        date: LocalDate,
        group: LessonGroup,
        eyebrow: String,
        kind: CompactKind,
        strings: Strings,
    ): CompactWidgetContent {
        val exams = examsForGroup(state, date, group)
        val homework = homeworkForGroup(state, date, group)
        return CompactWidgetContent(
            kind = kind,
            eyebrow = eyebrow,
            title = state.subjectName(group.lesson.subjectId),
            time = "${group.lesson.start}–${group.end}",
            detail = listOf(group.lesson.teacher, group.lesson.room)
                .filter { it.isNotBlank() }
                .joinToString(" · "),
            notices = exams.map { strings.t(R.string.widget_pisemka, "Písemka: ${it.label}", it.label) } +
                homework.map { strings.t(R.string.widget_du, "DÚ: ${it.label}", it.label) },
        )
    }

    private fun examsForGroup(
        state: AppState,
        date: LocalDate,
        group: LessonGroup,
    ): List<Attachment> = state.currentExams
        .filter { it.date == date.toString() && it.gradeId == null }
        .filter { exam ->
            val key = exam.lessonId
            if (key == null) exam.subjectId == group.lesson.subjectId else key in group.combinedIds
        }
        .map { Attachment(it.id, it.title) }

    private fun homeworkForGroup(
        state: AppState,
        date: LocalDate,
        group: LessonGroup,
    ): List<Attachment> = state.currentHomework
        .filter { it.date == date.toString() && !it.done }
        .filter { item ->
            val key = item.lessonId
            if (key == null) item.subjectId == group.lesson.subjectId else key in group.combinedIds
        }
        .map { Attachment(it.id, it.title) }

    private fun noticesForDate(state: AppState, date: LocalDate, strings: Strings): List<String> =
        state.currentExams
            .filter { it.date == date.toString() && it.gradeId == null }
            .map { strings.t(R.string.widget_pisemka, "Písemka: ${it.title}", it.title) } +
            state.currentHomework
                .filter { it.date == date.toString() && !it.done }
                .map { strings.t(R.string.widget_du, "DÚ: ${it.title}", it.title) }

    private fun nextSchoolDay(state: AppState, start: LocalDate): LocalDate? {
        var date = start
        repeat(370) {
            if (!ScheduleEngine.isWeekend(date) && ScheduleEngine.holidayFor(state, date) == null) {
                if (state.schedule.isEmpty() ||
                    ScheduleEngine.lessonsForDate(state, date).any { !it.dropped }
                ) {
                    return date
                }
            }
            date = date.plusDays(1)
        }
        return null
    }

    private fun nextDayDetail(state: AppState, date: LocalDate, strings: Strings): String {
        val holiday = ScheduleEngine.holidayFor(state, date)
        if (holiday != null) {
            return strings.t(R.string.widget_volno_detail, "Volno: ${holiday.name}", holiday.name)
        }
        val lessons = ScheduleEngine.lessonsForDate(state, date).filter { !it.dropped }
        val first = lessons.minByOrNull { ScheduleEngine.minutesOfDay(it.start) }
            ?: return strings.t(R.string.bez_vyuky, "Bez výuky")
        return strings.t(
            R.string.widget_prvni_hodina,
            "První: ${state.subjectName(first.subjectId)} · ${first.start}",
            state.subjectName(first.subjectId),
            first.start,
        )
    }

    private fun nextSchoolDetail(state: AppState, date: LocalDate?, strings: Strings): String =
        date?.let {
            strings.t(
                R.string.widget_dalsi_den_detail,
                "Další školní den: ${dayLabel(it)} · ${nextDayDetail(state, it, strings)}",
                dayLabel(it),
                nextDayDetail(state, it, strings),
            )
        } ?: strings.t(
            R.string.widget_prazdniny_detail,
            "Prázdniny · zatím není naplánovaná další výuka.",
        )

    private fun lessonCountText(state: AppState, date: LocalDate, strings: Strings): String {
        val count = ScheduleEngine.lessonsForDate(state, date).count { !it.dropped }
        if (count == 0) return strings.t(R.string.bez_vyuky, "Bez výuky")
        return "$count ${strings.context?.let { Plurals.lessons(it, count) } ?: czechLessons(count)}"
    }

    private fun czechLessons(count: Int): String = when (count) {
        1 -> "hodina"
        in 2..4 -> "hodiny"
        else -> "hodin"
    }

    private fun dayLabel(date: LocalDate): String =
        "${ScheduleEngine.fullDay(date.dayOfWeek.value)} ${ScheduleEngine.formattedDateDayMonth(date)}"
}
