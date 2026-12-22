import Foundation

/// Skládání rozvrhu: výchozí hodiny, suplování, volno, dvojhodinovky.
/// Chování je shodné s Androidem, aby obě platformy ukazovaly stejný den.
enum ScheduleEngine {

    static func shortDay(_ weekday: Int) -> String { L10n.t("day.short.\(clamp(weekday))") }
    static func fullDay(_ weekday: Int) -> String { L10n.t("day.full.\(clamp(weekday))") }

    private static func clamp(_ weekday: Int) -> Int { min(max(weekday, 1), 7) }

    static func holidayFor(_ state: AppState, day: Day) -> Holiday? {
        let iso = day.iso
        return state.holidays
            .filter { $0.from <= iso && $0.to >= iso }
            .min { first, second in
                rank(first.name) < rank(second.name)
            }
    }

    private static func rank(_ name: String) -> Int {
        name.lowercased().contains("prázdnin") || name.lowercased().contains("break") ? 0 : 1
    }

    static func scheduleForDate(_ state: AppState, day: Day) -> DaySchedule {
        let actions = SchoolActions.forDay(state, day: day)
        if let holiday = holidayFor(state, day: day) {
            return DaySchedule(holiday: holiday, lessons: [], schoolActions: actions)
        }
        let weekday = day.weekday
        if weekday > 5 { return DaySchedule(holiday: nil, lessons: [], schoolActions: actions) }

        var lessons = state.schedule
            .filter { $0.weekday == weekday }
            .map { resolved($0) }

        if let exception = state.exceptions.first(where: { $0.date == day.iso }) {
            for change in exception.lessons {
                if change.extra {
                    guard let id = change.id else { continue }
                    lessons.append(
                        ResolvedLesson(
                            id: id,
                            sourceId: id,
                            subjectId: change.subjectId ?? "",
                            slot: change.slot ?? 0,
                            teacher: change.teacher ?? "",
                            room: change.room ?? "",
                            start: change.start ?? "",
                            end: change.end ?? "",
                            note: change.note ?? "",
                            dropped: change.dropped,
                            changed: true,
                            extra: true
                        )
                    )
                } else if let index = lessons.firstIndex(where: { $0.sourceId == change.sourceId }) {
                    var target = lessons[index]
                    target.subjectId = change.subjectId ?? target.subjectId
                    target.slot = change.slot ?? target.slot
                    target.teacher = change.teacher ?? target.teacher
                    target.room = change.room ?? target.room
                    target.start = change.start ?? target.start
                    target.end = change.end ?? target.end
                    target.note = change.note ?? target.note
                    target.dropped = change.dropped
                    target.changed = true
                    lessons[index] = target
                }
            }
        }
        let marked = lessons.map { lesson -> ResolvedLesson in
            guard let action = actions.first(where: { $0.covers(day, slot: lesson.slot) }) else { return lesson }
            var copy = lesson
            copy.schoolActionName = action.name
            return copy
        }
        return DaySchedule(
            holiday: nil,
            lessons: marked.sorted { ($0.start, $0.slot) < ($1.start, $1.slot) },
            schoolActions: actions
        )
    }

    static func lessonsForDate(_ state: AppState, day: Day) -> [ResolvedLesson] {
        scheduleForDate(state, day: day).lessons
    }

    /// Mimoškolní aktivity dne. Nejsou součástí vyučování ani docházky.
    static func activitiesForDate(_ state: AppState, day: Day) -> [Activity] {
        state.activities
            .filter { $0.occursOn(day) }
            .sorted { ($0.start, $0.name.lowercased()) < ($1.start, $1.name.lowercased()) }
    }

    static func groupLessons(_ lessons: [ResolvedLesson]) -> [LessonGroup] {
        var groups: [LessonGroup] = []
        var index = 0
        while index < lessons.count {
            let first = lessons[index]
            let second = index + 1 < lessons.count ? lessons[index + 1] : nil
            let combines: Bool
            if let second {
                combines = !first.dropped && !second.dropped &&
                    first.excused == second.excused &&
                    first.schoolActionName == second.schoolActionName &&
                    first.slot + 1 == second.slot &&
                    first.subjectId == second.subjectId &&
                    first.teacher == second.teacher &&
                    first.room == second.room &&
                    first.end <= second.start
            } else {
                combines = false
            }
            if combines, let second {
                groups.append(
                    LessonGroup(
                        lesson: first,
                        end: second.end,
                        combined: true,
                        combinedIds: [first.sourceId, second.sourceId],
                        secondSlot: second.slot
                    )
                )
                index += 2
            } else {
                groups.append(
                    LessonGroup(
                        lesson: first,
                        end: first.end,
                        combined: false,
                        combinedIds: [first.sourceId],
                        secondSlot: nil
                    )
                )
                index += 1
            }
        }
        return groups
    }

    static func attachExams(_ state: AppState, day: Day) -> [AttachedExam] {
        let iso = day.iso
        let lessons = lessonsForDate(state, day: day).filter { !$0.dropped }
        return state.currentExams
            .filter { $0.date == iso && $0.gradeId == nil }
            .map { AttachedExam(exam: $0, lesson: lesson(for: $0.lessonId, subjectId: $0.subjectId, lessons: lessons)) }
            .sorted { $0.exam.title.lowercased() < $1.exam.title.lowercased() }
    }

    static func attachHomework(_ state: AppState, day: Day) -> [AttachedHomework] {
        let iso = day.iso
        let lessons = lessonsForDate(state, day: day).filter { !$0.dropped }
        return state.currentHomework
            .filter { $0.date == iso }
            .map {
                AttachedHomework(
                    homework: $0,
                    lesson: lesson(for: $0.lessonId, subjectId: $0.subjectId, lessons: lessons)
                )
            }
            .sorted { $0.homework.title.lowercased() < $1.homework.title.lowercased() }
    }

    /// Písemka i úkol se vážou na zvolenou hodinu; když zanikne, použije se první hodina předmětu.
    static func lesson(for lessonId: String?, subjectId: String, lessons: [ResolvedLesson]) -> ResolvedLesson? {
        if let lessonId, let selected = lessons.first(where: { $0.id == lessonId || $0.sourceId == lessonId }) {
            return selected
        }
        return lessons.first { $0.subjectId == subjectId }
    }

    static func lessonRange(_ state: AppState, day: Day, lesson: ResolvedLesson) -> String {
        let group = groupLessons(lessonsForDate(state, day: day))
            .first { lesson.id == $0.lesson.id || lesson.sourceId == $0.lesson.sourceId }
        if let group {
            return "\(group.lesson.start)–\(group.end)"
        }
        return "\(lesson.start)–\(lesson.end)"
    }

    static func resolved(_ lesson: Lesson) -> ResolvedLesson {
        ResolvedLesson(
            id: lesson.id,
            sourceId: lesson.id,
            subjectId: lesson.subjectId,
            slot: lesson.slot,
            teacher: lesson.teacher,
            room: lesson.room,
            start: lesson.start,
            end: lesson.end
        )
    }

    // ------------------------------------------------------------------ formátování

    static func formattedDate(_ day: Day) -> String {
        formatter("d. MMMM yyyy").string(from: day.date)
    }

    static func formattedDayMonth(_ day: Day) -> String {
        formatter("d. MMMM").string(from: day.date)
    }

    static func formattedDayMonthYear(_ day: Day) -> String {
        formatter("d. M. yyyy").string(from: day.date)
    }

    static func weekdayAndDate(_ day: Day) -> String {
        "\(fullDay(day.weekday)) \(formattedDayMonth(day))"
    }

    static func monthYear(_ day: Day) -> String {
        formatter("LLLL yyyy").string(from: day.date)
    }

    private static func formatter(_ pattern: String) -> DateFormatter {
        let formatter = DateFormatter()
        formatter.locale = L10n.locale
        formatter.timeZone = Day.timeZone
        formatter.dateFormat = pattern
        return formatter
    }
}
