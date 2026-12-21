package cz.skolnicek.app.data.model

import java.text.Collator
import java.time.LocalDate
import java.util.Locale

enum class SubjectSort { NAME, AVERAGE, ABSENCE }

/** Řazení předmětů na obrazovce Předměty. Drží se stranou od UI, aby šlo testovat. */
object SubjectSorting {

    fun sort(
        state: AppState,
        sort: SubjectSort,
        today: LocalDate = LocalDate.now(),
        locale: Locale = ScheduleEngine.czechLocale,
    ): List<Subject> {
        val byName = Collator.getInstance(locale).apply { strength = Collator.PRIMARY }
            .let { collator -> Comparator<Subject> { a, b -> collator.compare(a.name, b.name) } }
        val subjects = state.subjects
        return when (sort) {
            SubjectSort.NAME -> subjects.sortedWith(byName)
            SubjectSort.AVERAGE -> subjects.sortedWith(
                compareBy(nullsLast(), { subject: Subject -> average(state, subject.id) }).then(byName),
            )

            SubjectSort.ABSENCE -> subjects.sortedWith(
                compareByDescending<Subject> { absencePercent(state, it.id, today) }.then(byName),
            )
        }
    }

    fun average(state: AppState, subjectId: String): Double? =
        Grades.weightedAverage(state.currentGrades.filter { it.subjectId == subjectId })

    fun absencePercent(state: AppState, subjectId: String, today: LocalDate = LocalDate.now()): Double =
        AttendanceEngine.summary(state, subjectId, today = today).percent
}
