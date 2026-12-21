package cz.skolnicek.app.notify

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import cz.skolnicek.app.SkolnicekApp
import cz.skolnicek.app.data.model.AppState
import cz.skolnicek.app.data.model.ScheduleEngine
import cz.skolnicek.app.data.prefs.UserPrefs
import java.time.Duration
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_TYPE = "type"
        const val KEY_KEY = "key"
        const val KEY_DATE = "date"
        const val KEY_LESSON = "lesson"
        const val KEY_EXAM = "exam"

        const val TYPE_LESSON = "lesson"
        const val TYPE_EXAM_EVE = "exam-eve"
        const val TYPE_EXAM_WEEKEND = "exam-weekend"
        const val TYPE_SCAN = "scan"
        const val TYPE_REFRESH = "refresh"
    }

    override suspend fun doWork(): Result {
        val app = applicationContext as? SkolnicekApp ?: return Result.success()
        val container = app.container
        val state = container.repository.snapshot()
        if (!state.settings.notifications.enabled) return Result.success()
        if (!Notifications.hasPermission(applicationContext)) return Result.success()

        val prefs = container.prefs
        when (inputData.getString(KEY_TYPE) ?: TYPE_SCAN) {
            TYPE_REFRESH -> ReminderScheduler.reschedule(applicationContext, state)
            TYPE_LESSON -> notifyLesson(state, prefs)
            TYPE_EXAM_EVE, TYPE_EXAM_WEEKEND -> notifyExam(state, prefs, inputData.getString(KEY_TYPE)!!)
            else -> scan(state, prefs)
        }
        return Result.success()
    }

    private suspend fun notifyLesson(state: AppState, prefs: UserPrefs) {
        val date = inputData.getString(KEY_DATE)?.let(ScheduleEngine::parseDate) ?: return
        val lessonKey = inputData.getString(KEY_LESSON) ?: return
        val lesson = ScheduleEngine.findLesson(state, date, lessonKey) ?: return
        if (lesson.dropped) return
        val start = ScheduleEngine.dateTime(date, lesson.start) ?: return
        val minutes = Duration.between(LocalDateTime.now(), start).toMinutes()
        val lead = state.settings.notifications.lessonLead.toLong()
        if (minutes < -5 || minutes > lead + 10) return

        val key = inputData.getString(KEY_KEY) ?: return
        if (!prefs.claimNotificationKey(key)) return
        val message = NotificationText.lesson(state, date, lesson, applicationContext)
        Notifications.post(
            applicationContext,
            Notifications.CHANNEL_LESSONS,
            key,
            message.title,
            message.body,
        )
    }

    private suspend fun notifyExam(state: AppState, prefs: UserPrefs, type: String) {
        val examId = inputData.getString(KEY_EXAM) ?: return
        val exam = state.exams.firstOrNull { it.id == examId } ?: return
        if (exam.gradeId != null) return
        val examDate = ScheduleEngine.parseDate(exam.date) ?: return
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val reminderHour = state.settings.notifications.testReminderHour

        when (type) {
            TYPE_EXAM_EVE -> {
                if (examDate != today.plusDays(1) || now.hour < reminderHour) return
            }
            TYPE_EXAM_WEEKEND -> {
                val days = ChronoUnit.DAYS.between(today, examDate)
                if (days !in 1..8 || today.dayOfWeek.value < 6 || now.hour < 10) return
            }
        }

        val key = inputData.getString(KEY_KEY) ?: return
        if (!prefs.claimNotificationKey(key)) return
        val message = when (type) {
            TYPE_EXAM_EVE -> NotificationText.examEve(state, exam, applicationContext)
            else -> NotificationText.examWeekend(state, exam, applicationContext)
        }
        Notifications.post(
            applicationContext,
            Notifications.CHANNEL_EXAMS,
            key,
            message.title,
            message.body,
        )
    }

    private suspend fun scan(state: AppState, prefs: UserPrefs) {
        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val lead = state.settings.notifications.lessonLead.toLong()
        val reminderHour = state.settings.notifications.testReminderHour

        ScheduleEngine.lessonsForDate(state, today).filter { !it.dropped }.forEach { lesson ->
            val start = ScheduleEngine.dateTime(today, lesson.start) ?: return@forEach
            val minutes = Duration.between(now, start).toMinutes()
            if (minutes !in 0..lead) return@forEach
            val key = "lesson-$today-${lesson.id}"
            if (!prefs.claimNotificationKey(key)) return@forEach
            val message = NotificationText.lesson(state, today, lesson, applicationContext)
            Notifications.post(
                applicationContext,
                Notifications.CHANNEL_LESSONS,
                key,
                message.title,
                message.body,
            )
        }

        state.exams.filter { it.gradeId == null }.forEach { exam ->
            val examDate = ScheduleEngine.parseDate(exam.date) ?: return@forEach

            if (examDate == today.plusDays(1) && now.hour >= reminderHour) {
                val key = "exam-eve-${exam.id}"
                if (prefs.claimNotificationKey(key)) {
                    val message = NotificationText.examEve(state, exam, applicationContext)
                    Notifications.post(
                        applicationContext,
                        Notifications.CHANNEL_EXAMS,
                        key,
                        message.title,
                        message.body,
                    )
                }
            }

            val days = ChronoUnit.DAYS.between(today, examDate)
            if (days in 1..8 && today.dayOfWeek.value >= 6 && now.hour >= 10) {
                val key = "exam-weekend-${exam.id}"
                if (prefs.claimNotificationKey(key)) {
                    val message = NotificationText.examWeekend(state, exam, applicationContext)
                    Notifications.post(
                        applicationContext,
                        Notifications.CHANNEL_EXAMS,
                        key,
                        message.title,
                        message.body,
                    )
                }
            }
        }
    }
}
