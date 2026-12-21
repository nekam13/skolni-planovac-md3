package cz.skolnicek.app.notify

import android.content.Context
import cz.skolnicek.app.R
import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.Exam
import cz.skolnicek.app.data.model.ResolvedLesson
import cz.skolnicek.app.data.model.ScheduleEngine
import java.time.LocalDate

/** Lidské texty upozornění. Drží se mimo WorkManager, aby šly snadno testovat. */
object NotificationText {

    data class Message(val title: String, val body: String)

    /** Texty jdou z resources; `context` je nullable kvůli testům čisté logiky. */
    private fun t(context: Context?, id: Int, fallback: String, vararg args: Any): String =
        context?.getString(id, *args) ?: fallback

    fun lesson(
        state: AppState,
        date: LocalDate,
        lesson: ResolvedLesson,
        context: Context? = null,
    ): Message {
        val subject = state.subjectName(lesson.subjectId)
        val range = ScheduleEngine.lessonRange(state, date, lesson)
        val room = lesson.room.ifBlank { t(context, R.string.notifikace_bez_mistnosti, "bez místnosti") }
        val exams = ScheduleEngine.attachExams(state, date)
            .filter { attached ->
                attached.lesson?.let { it.id == lesson.id || it.sourceId == lesson.sourceId } == true
            }
        val homework = ScheduleEngine.attachHomework(state, date)
            .filter { attached ->
                !attached.homework.done &&
                    attached.lesson?.let { it.id == lesson.id || it.sourceId == lesson.sourceId } == true
            }

        val title = if (exams.isNotEmpty()) {
            t(context, R.string.notifikace_za_chvili_pisemka, "Za chvíli písemka: $subject", subject)
        } else {
            t(context, R.string.notifikace_za_chvili_zacina, "Za chvíli začíná $subject", subject)
        }
        val lines = mutableListOf("$range · $room")
        exams.forEach {
            lines += t(
                context,
                R.string.notifikace_pisemka_radek,
                "Písemka: ${it.exam.title}. Hodně štěstí!",
                it.exam.title,
            )
        }
        homework.forEach { attached ->
            val description = attached.homework.description.takeIf { it.isNotBlank() }?.let { " – $it" }.orEmpty()
            lines += t(
                context,
                R.string.notifikace_du_radek,
                "Domácí úkol: ${attached.homework.title}$description",
                attached.homework.title,
                description,
            )
        }
        return Message(title, lines.joinToString("\n"))
    }

    fun examEve(state: AppState, exam: Exam, context: Context? = null): Message {
        val date = ScheduleEngine.parseDate(exam.date)
        val range = date?.let { ScheduleEngine.lessonRange(state, it, exam.lessonId) }
        val whenText = range?.let { " · $it" }.orEmpty()
        return Message(
            title = t(context, R.string.notifikace_zitra_pisemka, "Zítra píšeš písemku"),
            body = "${exam.title} · ${state.subjectName(exam.subjectId)} · " +
                "${date?.let(ScheduleEngine::formattedDateShort).orEmpty()}$whenText\n" +
                t(context, R.string.notifikace_hodne_stesti, "Hodně štěstí!"),
        )
    }

    fun examWeekend(state: AppState, exam: Exam, context: Context? = null): Message {
        val date = ScheduleEngine.parseDate(exam.date)
        val range = date?.let { ScheduleEngine.lessonRange(state, it, exam.lessonId) }
        val whenText = range?.let { " · $it" }.orEmpty()
        return Message(
            title = t(context, R.string.notifikace_pristi_tyden_pisemka, "Příští týden tě čeká písemka"),
            body = "${exam.title} · ${state.subjectName(exam.subjectId)} · " +
                "${date?.let(ScheduleEngine::formattedDateShort).orEmpty()}$whenText\n" +
                t(context, R.string.notifikace_hodne_stesti, "Hodně štěstí!"),
        )
    }
}
