package cz.skolnicek.app.ui

import android.content.Context
import cz.skolnicek.app.R
import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.ScheduleEngine
import cz.skolnicek.app.util.Plurals
import java.time.LocalDate
import java.time.LocalDateTime

/** Přirozená uvítací věta podle denní doby a skutečného obsahu dne. */
object ScheduleGreeting {

    fun message(
        context: Context,
        state: AppState,
        date: LocalDate,
        now: LocalDateTime = LocalDateTime.now(),
    ): String {
        return if (date != now.toLocalDate()) overview(context, state, date) else todayMessage(context, state, now)
    }

    private fun todayMessage(context: Context, state: AppState, now: LocalDateTime): String {
        val today = now.toLocalDate()
        val greeting = greeting(context, now.hour)
        if (now.hour >= 12) return tomorrowMessage(context, state, today.plusDays(1), greeting)

        val day = ScheduleEngine.scheduleForDate(state, today)
        day.holiday?.let { return context.getString(R.string.t_1_s_dnes_je_2_s_tak_si_odpocin, greeting, it.name) }
        val lessons = day.lessons.count { !it.dropped }
        if (lessons == 0) {
            return if (ScheduleEngine.isWeekend(today)) {
                context.getString(R.string.t_1_s_dnes_je_vikend_zadne_hodiny, greeting)
            } else {
                context.getString(R.string.t_1_s_dnes_nemas_zadne_hodiny, greeting)
            }
        }
        val parts = mutableListOf("$lessons ${Plurals.lessons(context, lessons)}")
        val exams = examsOn(state, today)
        val homework = homeworkOn(state, today)
        if (exams > 0) parts += "$exams ${Plurals.exams(context, exams)}"
        if (homework > 0) parts += "$homework ${Plurals.homework(context, homework)}"
        return context.getString(R.string.t_1_s_dnes_te_ceka_2_s, greeting, join(parts))
    }

    private fun tomorrowMessage(context: Context, state: AppState, tomorrow: LocalDate, greeting: String): String {
        val day = ScheduleEngine.scheduleForDate(state, tomorrow)
        day.holiday?.let { return context.getString(R.string.t_1_s_zitra_je_2_s_tak_si_odpocin, greeting, it.name) }
        val lessons = day.lessons.count { !it.dropped }
        if (lessons == 0) {
            return if (ScheduleEngine.isWeekend(tomorrow)) {
                context.getString(R.string.t_1_s_zitra_je_vikend_zadne_hodiny, greeting)
            } else {
                context.getString(R.string.t_1_s_zitra_nemas_zadne_hodiny, greeting)
            }
        }
        val parts = mutableListOf("$lessons ${Plurals.lessons(context, lessons)}")
        val exams = examsOn(state, tomorrow)
        val homework = homeworkOn(state, tomorrow)
        if (exams > 0) parts += "$exams ${Plurals.exams(context, exams)}"
        if (homework > 0) parts += "$homework ${Plurals.homework(context, homework)}"
        return context.getString(R.string.t_1_s_zitra_te_ceka_2_s, greeting, join(parts))
    }

    private fun overview(context: Context, state: AppState, date: LocalDate): String {
        val day = ScheduleEngine.scheduleForDate(state, date)
        val prefix = context.getString(R.string.prehled_na_1_s, ScheduleEngine.accusativeDay(date.dayOfWeek.value)) +
            ScheduleEngine.formattedDateDayMonth(date)
        day.holiday?.let { return context.getString(R.string.volno_prefix, prefix, it.name) }
        val lessons = day.lessons.count { !it.dropped }
        if (lessons == 0) {
            return if (ScheduleEngine.isWeekend(date)) context.getString(R.string.t_1_s_vikend, prefix) else context.getString(R.string.t_1_s_zadne_hodiny, prefix)
        }
        val parts = mutableListOf("$lessons ${Plurals.lessons(context, lessons)}")
        val exams = examsOn(state, date)
        val homework = homeworkOn(state, date)
        if (exams > 0) parts += "$exams ${Plurals.exams(context, exams)}"
        if (homework > 0) parts += "$homework ${Plurals.homework(context, homework)}"
        return "$prefix: ${join(parts)}."
    }

    private fun examsOn(state: AppState, date: LocalDate): Int =
        state.currentExams.count { it.date == date.toString() && it.gradeId == null }

    private fun homeworkOn(state: AppState, date: LocalDate): Int =
        state.currentHomework.count { it.date == date.toString() && !it.done }

    private fun greeting(context: Context, hour: Int): String = when (hour) {
        in 5..8 -> context.getString(R.string.dobre_rano)
        in 9..11 -> context.getString(R.string.hezke_dopoledne)
        in 12..17 -> context.getString(R.string.hezke_odpoledne)
        else -> context.getString(R.string.hezky_vecer)
    }

    private fun join(parts: List<String>): String = when (parts.size) {
        1 -> parts[0]
        2 -> "${parts[0]} a ${parts[1]}"
        else -> "${parts.dropLast(1).joinToString(", ")} a ${parts.last()}"
    }
}
