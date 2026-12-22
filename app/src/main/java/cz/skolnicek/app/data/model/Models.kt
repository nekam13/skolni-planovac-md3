package cz.skolnicek.app.data.model

import androidx.annotation.StringRes
import cz.skolnicek.app.R
import kotlinx.serialization.Serializable
import java.time.LocalDate

/**
 * Doménový model. Názvy polí a struktura JSONu zůstávají shodné s webovým
 * prototypem (verze 1), aby šla data importovat a synchronizovat oběma směry.
 */
@Serializable
data class Subject(
    val id: String,
    val name: String,
    val abbr: String,
)

@Serializable
data class Lesson(
    val id: String,
    val weekday: Int,
    val slot: Int,
    val subjectId: String,
    val teacher: String = "",
    val room: String = "",
    val start: String,
    val end: String,
)

@Serializable
data class LessonChange(
    val id: String? = null,
    val sourceId: String? = null,
    val extra: Boolean = false,
    val subjectId: String? = null,
    val slot: Int? = null,
    val teacher: String? = null,
    val room: String? = null,
    val start: String? = null,
    val end: String? = null,
    val note: String? = null,
    val dropped: Boolean = false,
)

@Serializable
data class DayException(
    val date: String,
    val lessons: List<LessonChange> = emptyList(),
)

@Serializable
data class Holiday(
    val name: String,
    val from: String,
    val to: String,
    /** Prázdné u ručně zadaného volna, [CzechCalendar.SOURCE] u dat z kalendáře oblasti. */
    val source: String = "",
)

@Serializable
enum class ActivityIcon(val label: String) {
    SPORT("Sport"),
    MUSIC("Hudba"),
    ART("Umění"),
    CLUB("Kroužek"),
    SCHOOL("Škola"),
    OTHER("Jiné"),
}

/** Mimoškolní aktivita. Prázdné [date] znamená opakování každý týden ve [weekday]. */
@Serializable
data class Activity(
    val id: String,
    val name: String,
    val weekday: Int,
    val start: String,
    val end: String,
    val place: String = "",
    val note: String = "",
    val color: Int = 210,
    val icon: ActivityIcon = ActivityIcon.SPORT,
    val date: String = "",
) {
    fun occursOn(day: LocalDate): Boolean =
        if (date.isNotBlank()) date == day.toString() else weekday == day.dayOfWeek.value
}

@Serializable
data class Grade(
    val id: String,
    val subjectId: String,
    val value: String,
    val weight: Int,
    val star: Boolean = false,
    val date: String = "",
    val periodId: String = "",
    val note: String = "",
)

@Serializable
data class Exam(
    val id: String,
    val title: String,
    val description: String = "",
    val subjectId: String,
    val date: String,
    val lessonId: String? = null,
    val gradeId: String? = null,
    val periodId: String = "",
)

@Serializable
data class Homework(
    val id: String,
    val title: String,
    val description: String = "",
    val subjectId: String,
    val date: String,
    val lessonId: String? = null,
    val done: Boolean = false,
    val periodId: String = "",
)

@Serializable
enum class AttendanceStatus(val label: String, @StringRes val labelRes: Int) {
    PRESENT("Přítomen", R.string.pritomen),
    ABSENT("Absence", R.string.absence),
    LATE("Pozdní příchod", R.string.pozdni),
    EARLY("Brzký odchod", R.string.brzky),
}

@Serializable
data class AttendanceRecord(
    val id: String,
    val date: String,
    val subjectId: String,
    val lessonId: String? = null,
    val slot: Int? = null,
    val status: AttendanceStatus = AttendanceStatus.ABSENT,
    val planned: Boolean = false,
    val note: String = "",
    val schoolYear: String = "",
)

@Serializable
data class ReportGrade(
    val id: String,
    val subjectId: String,
    val semester: Int,
    val value: String,
    val note: String = "",
    val schoolYear: String = "",
)

/**
 * Školní akce (výlet, exkurze, lyžařský kurz, soutěž). Hodiny, které pokrývá,
 * se do absence nezapočítávají. Prázdné sloty znamenají celé dny.
 */
@Serializable
data class SchoolAction(
    val id: String,
    val name: String,
    val from: String,
    val to: String,
    val fromSlot: Int? = null,
    val toSlot: Int? = null,
    val note: String = "",
    val schoolYear: String = "",
) {
    val allDay: Boolean get() = fromSlot == null && toSlot == null

    fun covers(day: LocalDate, slot: Int): Boolean {
        if (day.toString() < from || day.toString() > to) return false
        if (allDay) return true
        val first = fromSlot ?: return true
        val last = toSlot ?: return true
        return slot in first..last
    }

    fun coversDay(day: LocalDate): Boolean = day.toString() in from..to
}

@Serializable
enum class AttendanceScope(val label: String) {
    SEMESTER("Aktuální pololetí"),
    SCHOOL_YEAR("Celý školní rok"),
}

@Serializable
data class AttendanceSettings(
    val enabled: Boolean = false,
    val scope: AttendanceScope = AttendanceScope.SEMESTER,
    val thresholdPercent: Int = 25,
)

@Serializable
data class Bell(
    val slot: Int,
    val start: String,
    val end: String,
)

@Serializable
data class NotificationSettings(
    val enabled: Boolean = false,
    val lessonLead: Int = 5,
    val testReminderHour: Int = 18,
)

@Serializable
data class AppSettings(
    val schoolYearEnd: String = "",
    val schoolYear: String = "",
    val semester: Int = 1,
    val semesterBreak: String = "",
    val bells: List<Bell> = emptyList(),
    val notifications: NotificationSettings = NotificationSettings(),
    val attendance: AttendanceSettings = AttendanceSettings(),
    /** Kód země pro načtení svátků a prázdnin, např. `CZ`. Prázdné = Česko. */
    val country: String = "",
    /** Identifikátor regionu v rámci země, např. `JHM` nebo `BY`. */
    val region: String = "",
    /** Vybraný turnus jarních prázdnin 1–6; 0 znamená výchozí turnus kraje. */
    val springTurnus: Int = 0,
)

@Serializable
data class AppState(
    val version: Int = 1,
    val subjects: List<Subject> = emptyList(),
    val schedule: List<Lesson> = emptyList(),
    val exceptions: List<DayException> = emptyList(),
    val holidays: List<Holiday> = emptyList(),
    val grades: List<Grade> = emptyList(),
    val exams: List<Exam> = emptyList(),
    val homework: List<Homework> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val reportGrades: List<ReportGrade> = emptyList(),
    val activities: List<Activity> = emptyList(),
    val schoolActions: List<SchoolAction> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val updatedAt: String? = null,
    val revision: Long = 0L,
) {
    val isEmpty: Boolean
        get() = subjects.isEmpty() && schedule.isEmpty() && grades.isEmpty() &&
            exams.isEmpty() && homework.isEmpty() && attendance.isEmpty() &&
            reportGrades.isEmpty() && holidays.isEmpty() && exceptions.isEmpty() &&
            activities.isEmpty() && schoolActions.isEmpty()

    /** Identifikátor aktuálního pololetí, např. `2025/2026-1`. */
    val periodId: String
        get() = SchoolPeriods.periodId(settings)

    /** Známky aktuálního pololetí. Starší pololetí zůstávají v [grades] jako archiv. */
    val currentGrades: List<Grade>
        get() = grades.filter { it.periodId.isBlank() || it.periodId == periodId }

    /** Písemky aktuálního pololetí. */
    val currentExams: List<Exam>
        get() = exams.filter { it.periodId.isBlank() || it.periodId == periodId }

    /** Domácí úkoly aktuálního pololetí. */
    val currentHomework: List<Homework>
        get() = homework.filter { it.periodId.isBlank() || it.periodId == periodId }

    /** Absence aktuálního školního roku. */
    val currentAttendance: List<AttendanceRecord>
        get() = attendance.filter { it.schoolYear.isBlank() || it.schoolYear == settings.schoolYear }

    /** Výsledné známky z vysvědčení aktuálního školního roku. */
    val currentReportGrades: List<ReportGrade>
        get() = reportGrades.filter { it.schoolYear.isBlank() || it.schoolYear == settings.schoolYear }

    /** Školní akce aktuálního školního roku. Starší roky zůstávají v [schoolActions] jako archiv. */
    val currentSchoolActions: List<SchoolAction>
        get() = schoolActions.filter { it.schoolYear.isBlank() || it.schoolYear == settings.schoolYear }

    /**
     * Doplnění chybějících údajů o školním roce a přiřazení starých záznamů
     * (bez `periodId`) aktuálnímu pololetí. Díky tomu jde bezpečně načíst
     * zálohu z verze 1.0.0 i data po migraci Room databáze.
     */
    fun normalized(today: LocalDate = LocalDate.now()): AppState {
        val normalizedSettings = SchoolPeriods.normalize(settings, today)
        val currentId = SchoolPeriods.periodId(normalizedSettings)
        return copy(
            settings = normalizedSettings,
            grades = grades.map { if (it.periodId.isBlank()) it.copy(periodId = currentId) else it },
            exams = exams.map { if (it.periodId.isBlank()) it.copy(periodId = currentId) else it },
            homework = homework.map { if (it.periodId.isBlank()) it.copy(periodId = currentId) else it },
            attendance = attendance.map {
                if (it.schoolYear.isBlank()) it.copy(schoolYear = normalizedSettings.schoolYear) else it
            },
            reportGrades = reportGrades.map {
                if (it.schoolYear.isBlank()) it.copy(schoolYear = normalizedSettings.schoolYear) else it
            },
            schoolActions = schoolActions.map {
                if (it.schoolYear.isBlank()) it.copy(schoolYear = normalizedSettings.schoolYear) else it
            },
        )
    }

    fun subject(subjectId: String): Subject =
        subjects.firstOrNull { it.id == subjectId }
            ?: Subject(id = subjectId, name = "Neznámý předmět", abbr = "?")

    fun subjectName(subjectId: String): String = subject(subjectId).name
}

/** Hodina po složení výchozího rozvrhu, suplování a mimořádných hodin. */
data class ResolvedLesson(
    val id: String,
    val sourceId: String,
    val subjectId: String,
    val slot: Int,
    val teacher: String,
    val room: String,
    val start: String,
    val end: String,
    val note: String = "",
    val dropped: Boolean = false,
    val changed: Boolean = false,
    val extra: Boolean = false,
    val schoolActionName: String = "",
) {
    val isPractice: Boolean get() = note.isNotBlank()
    val excused: Boolean get() = schoolActionName.isNotBlank()
}

data class DaySchedule(
    val holiday: Holiday?,
    val lessons: List<ResolvedLesson>,
    val schoolActions: List<SchoolAction> = emptyList(),
)

data class AttachedExam(
    val exam: Exam,
    val lesson: ResolvedLesson?,
)

data class AttachedHomework(
    val homework: Homework,
    val lesson: ResolvedLesson?,
)

data class LessonChoice(
    val lessonId: String,
    val label: String,
)

data class LessonGroup(
    val lesson: ResolvedLesson,
    val end: String,
    val combined: Boolean,
    val combinedIds: List<String>,
    val secondSlot: Int?,
)

data class SubjectPalette(
    val hue: Int,
    val lightContainer: Int,
    val lightContent: Int,
    val darkContainer: Int,
    val darkContent: Int,
    val lightAccent: Int,
    val darkAccent: Int,
)
