import Foundation
import UserNotifications

/// Místní připomínky hodin a písemek. Všechno se plánuje offline, žádná data neopouštějí zařízení.
enum ReminderScheduler {

    private static let prefix = "skolnicek-reminder-"

    static func reschedule(state: AppState) {
        let center = UNUserNotificationCenter.current()
        center.getPendingNotificationRequests { pending in
            let stale = pending
                .map(\.identifier)
                .filter { $0.hasPrefix(prefix) }
            center.removePendingNotificationRequests(withIdentifiers: stale)
            guard state.settings.notifications.enabled else { return }
            schedule(state: state, center: center)
        }
    }

    private static func schedule(state: AppState, center: UNUserNotificationCenter) {
        let notifications = state.settings.notifications
        let today = Day.today
        for offset in 0...7 {
            let day = today.adding(days: offset)
            for lesson in ScheduleEngine.lessonsForDate(state, day: day) where !lesson.dropped {
                guard let start = Day.time(lesson.start, on: day) else { continue }
                let fireDate = start.addingTimeInterval(-Double(notifications.lessonLead) * 60)
                guard fireDate > Date() else { continue }
                let subject = state.subjectName(lesson.subjectId)
                add(
                    center: center,
                    id: "\(prefix)lesson-\(day.iso)-\(lesson.id)",
                    title: subject,
                    body: L10n.f("settings.notificationLessonBody", lesson.start, lesson.room.isEmpty ? subject : lesson.room),
                    date: fireDate
                )
            }
        }

        for exam in state.currentExams where exam.gradeId == nil {
            guard let day = Day(iso: exam.date) else { continue }
            let reminderDay = day.adding(days: -1)
            var components = DateComponents()
            components.year = reminderDay.year
            components.month = reminderDay.month
            components.day = reminderDay.dayOfMonth
            components.hour = notifications.testReminderHour
            guard let fireDate = Day.calendar.date(from: components), fireDate > Date() else { continue }
            add(
                center: center,
                id: "\(prefix)exam-\(exam.id)",
                title: L10n.t("settings.notificationExamTitle"),
                body: "\(exam.title) · \(state.subjectName(exam.subjectId))",
                date: fireDate
            )
        }
    }

    private static func add(
        center: UNUserNotificationCenter,
        id: String,
        title: String,
        body: String,
        date: Date
    ) {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = .default
        let components = Day.calendar.dateComponents([.year, .month, .day, .hour, .minute], from: date)
        let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
        center.add(UNNotificationRequest(identifier: id, content: content, trigger: trigger))
    }
}
