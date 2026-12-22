package cz.skolnicek.app.data.model

import java.time.LocalDate

/**
 * Školní akce pokrývají konkrétní hodiny, ale nikdy nemění výchozí rozvrh.
 * Docházka je z těchto hodin vylučuje, takže nezvyšují počet ani procento absence.
 */
object SchoolActions {

    fun forDate(state: AppState, date: LocalDate): List<SchoolAction> =
        state.currentSchoolActions
            .filter { it.coversDay(date) }
            .sortedWith(compareBy({ it.from }, { it.fromSlot ?: -1 }, { it.name.lowercase() }))

    /** Popisek rozsahu pro seznam akcí, např. `12. 5. – 16. 5.` nebo `H2–H4`. */
    fun rangeLabel(action: SchoolAction): String {
        val from = ScheduleEngine.parseDate(action.from)
        val to = ScheduleEngine.parseDate(action.to)
        val days = when {
            from == null || to == null -> "${action.from} – ${action.to}"
            action.from == action.to -> ScheduleEngine.formattedDateShort(from)
            else -> "${ScheduleEngine.formattedDateShort(from)} – ${ScheduleEngine.formattedDateShort(to)}"
        }
        if (action.allDay) return days
        val slots = if (action.fromSlot == action.toSlot) "H${action.fromSlot}" else "H${action.fromSlot}–H${action.toSlot}"
        return "$days · $slots"
    }
}
