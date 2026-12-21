import Foundation

struct AttendanceSummary: Hashable {
    var totalLessons: Int = 0
    var missed: Int = 0
    var late: Int = 0
    var early: Int = 0
    var planned: Int = 0
    var percent: Double = 0
    var thresholdPercent: Int = 25

    var overThreshold: Bool { percent > Double(thresholdPercent) }
    var hasData: Bool { totalLessons > 0 }
}

/// Docházka se počítá z rozvrhu, takže respektuje volno, suplování i odpadlé hodiny.
enum AttendanceEngine {

    static func fullRange(_ state: AppState, scope: AttendanceScope) -> (from: Day, to: Day) {
        SchoolPeriods.range(settings: state.settings, scope: scope)
    }

    static func range(_ state: AppState, scope: AttendanceScope, today: Day = .today) -> (from: Day, to: Day) {
        let full = fullRange(state, scope: scope)
        return (full.from, full.to < today ? full.to : today)
    }

    static func occurrences(
        _ state: AppState,
        subjectId: String?,
        from: Day,
        to: Day
    ) -> [(day: Day, lesson: ResolvedLesson)] {
        guard from <= to else { return [] }
        var result: [(day: Day, lesson: ResolvedLesson)] = []
        var day = from
        while day <= to {
            for lesson in ScheduleEngine.lessonsForDate(state, day: day).filter({ !$0.dropped }) {
                if let subjectId, lesson.subjectId != subjectId { continue }
                result.append((day, lesson))
            }
            day = day.adding(days: 1)
        }
        return result
    }

    static func summary(
        _ state: AppState,
        subjectId: String?,
        scope: AttendanceScope? = nil,
        today: Day = .today
    ) -> AttendanceSummary {
        let scope = scope ?? state.settings.attendance.scope
        let range = range(state, scope: scope, today: today)
        let occurrences = occurrences(state, subjectId: subjectId, from: range.from, to: range.to)
        let records = state.currentAttendance.filter { record in
            guard let day = Day(iso: record.date) else { return false }
            return day >= range.from && day <= range.to && (subjectId == nil || record.subjectId == subjectId)
        }
        let full = fullRange(state, scope: scope)
        let planned = state.currentAttendance.filter { record in
            guard let day = Day(iso: record.date) else { return false }
            return record.planned && day > today && day >= full.from && day <= full.to &&
                (subjectId == nil || record.subjectId == subjectId)
        }.count

        var missed = 0
        var late = 0
        var early = 0
        for occurrence in occurrences {
            guard let record = recordFor(records, day: occurrence.day, lesson: occurrence.lesson) else { continue }
            if record.planned && occurrence.day > today { continue }
            switch record.status {
            case .absent: missed += 1
            case .late: late += 1
            case .early: early += 1
            case .present: break
            }
        }
        let percent = occurrences.isEmpty ? 0 : Double(missed) * 100 / Double(occurrences.count)
        return AttendanceSummary(
            totalLessons: occurrences.count,
            missed: missed,
            late: late,
            early: early,
            planned: planned,
            percent: percent,
            thresholdPercent: state.settings.attendance.thresholdPercent
        )
    }

    static func recordFor(_ records: [AttendanceRecord], day: Day, lesson: ResolvedLesson) -> AttendanceRecord? {
        let iso = day.iso
        if let exact = records.first(where: {
            $0.date == iso && $0.subjectId == lesson.subjectId &&
                ($0.lessonId == lesson.sourceId || $0.lessonId == lesson.id)
        }) {
            return exact
        }
        return records.first {
            $0.date == iso && $0.subjectId == lesson.subjectId && $0.lessonId == nil &&
                ($0.slot == nil || $0.slot == lesson.slot)
        }
    }

    /// Hodina skončila – docházku lze zapsat až po konci.
    static func hasEnded(day: Day, end: String, now: Date = Date()) -> Bool {
        let today = Day(date: now)
        if day < today { return true }
        if day > today { return false }
        let calendar = Day.calendar
        let components = calendar.dateComponents([.hour, .minute], from: now)
        let minutes = (components.hour ?? 0) * 60 + (components.minute ?? 0)
        return minutes >= ClockTime.minutes(end)
    }
}
