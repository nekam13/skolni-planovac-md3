import SwiftUI

/// Týdenní rozvrh: výběr dne, hodiny se suplováním, písemky, úkoly a kroužky.
struct ScheduleView: View {
    @EnvironmentObject private var store: AppStore
    @State private var selectedDay: Day = .today
    @State private var weekStart: Day = Day.today.weekStart

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 12) {
                    PageHeader(
                        title: L10n.t("schedule.title"),
                        eyebrow: L10n.t("schedule.eyebrow"),
                        subtitle: L10n.t("schedule.subtitle"),
                        trailing: SchoolPeriods.semesterLabel(store.state.settings.semester)
                    )
                    weekStrip
                    if let holiday = store.schedule(for: selectedDay).holiday {
                        holidayCard(holiday)
                    } else if selectedDay.isWeekend {
                        EmptyCard(
                            systemImage: "beach.umbrella",
                            title: L10n.t("schedule.emptyTitle"),
                            text: nextSchoolDayText
                        )
                    } else {
                        lessonsSection
                    }
                    examsSection
                    activitiesSection
                    attendanceButton
                }
                .padding(16)
                .frame(maxWidth: 780)
                .frame(maxWidth: .infinity)
            }
            .background(Color(.systemGroupedBackground))
            .navigationBarTitleDisplayMode(.inline)
        }
    }

    // ------------------------------------------------------------------ výběr týdne

    private var weekStrip: some View {
        VStack(spacing: 8) {
            HStack {
                Button {
                    shiftWeek(-1)
                } label: {
                    Image(systemName: "chevron.left")
                        .font(.subheadline.weight(.semibold))
                }
                .accessibilityLabel(L10n.t("schedule.prevWeek"))
                Spacer()
                Text(ScheduleEngine.monthYear(weekStart))
                    .font(.subheadline.weight(.semibold))
                Spacer()
                Button {
                    shiftWeek(1)
                } label: {
                    Image(systemName: "chevron.right")
                        .font(.subheadline.weight(.semibold))
                }
                .accessibilityLabel(L10n.t("schedule.nextWeek"))
            }
            .padding(.horizontal, 4)

            HStack(spacing: 6) {
                ForEach(0..<7, id: \.self) { offset in
                    dayButton(weekStart.adding(days: offset))
                }
            }
        }
        .padding(12)
        .background(Color(.secondarySystemGroupedBackground).opacity(0.7), in: SkTheme.cardShape)
    }

    private func dayButton(_ day: Day) -> some View {
        let isSelected = day.iso == selectedDay.iso
        return Button {
            selectedDay = day
        } label: {
            VStack(spacing: 4) {
                Text(ScheduleEngine.shortDay(day.weekday))
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(isSelected ? Color.white : Color.secondary)
                Text("\(day.dayOfMonth)")
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(isSelected ? Color.white : Color.primary)
                Circle()
                    .fill(day.iso == Day.today.iso ? (isSelected ? Color.white : Color.accentColor) : Color.clear)
                    .frame(width: 5, height: 5)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 8)
            .background(
                isSelected ? Color.accentColor : Color(.tertiarySystemFill),
                in: SkTheme.smallShape
            )
        }
        .buttonStyle(.plain)
        .accessibilityLabel(ScheduleEngine.weekdayAndDate(day))
    }

    private func shiftWeek(_ direction: Int) {
        let start = weekStart.adding(weeks: direction)
        weekStart = start
        selectedDay = start
    }

    // ------------------------------------------------------------------ obsah dne

    private var lessonsSection: some View {
        VStack(spacing: 10) {
            SectionHeading(
                title: ScheduleEngine.weekdayAndDate(selectedDay),
                trailing: lessonCount
            )
            let groups = store.lessons(for: selectedDay)
            if groups.isEmpty {
                EmptyCard(
                    systemImage: "calendar.badge.exclamationmark",
                    title: L10n.t("schedule.emptyTitle"),
                    text: L10n.t("schedule.empty")
                )
            } else {
                ForEach(groups) { group in
                    lessonCard(group)
                }
            }
        }
    }

    private var lessonCount: String {
        let count = store.lessons(for: selectedDay).count
        return "\(count) \(L10n.plural("unit.lesson", count))"
    }

    private func lessonCard(_ group: LessonGroup) -> some View {
        let lesson = group.lesson
        let subject = store.state.subject(lesson.subjectId)
        let isCurrent = isCurrentLesson(group)
        let exams = ScheduleEngine.attachExams(store.state, day: selectedDay)
            .filter { $0.lesson?.id == lesson.id }
        let homework = ScheduleEngine.attachHomework(store.state, day: selectedDay)
            .filter { $0.homework.lessonId == lesson.sourceId || $0.homework.subjectId == lesson.subjectId }
        let record = store.attendanceRecord(selectedDay, lesson: lesson)

        return HStack(alignment: .top, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(lesson.start)
                    .font(.subheadline.weight(.bold).monospacedDigit())
                Text(group.end)
                    .font(.caption.monospacedDigit())
                    .foregroundStyle(.secondary)
            }
            .frame(width: 52, alignment: .leading)

            Rectangle()
                .fill(SkTheme.subjectColor(subject.name))
                .frame(width: 4)
                .clipShape(Capsule())

            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 6) {
                    Text(subject.name)
                        .font(.headline)
                        .strikethrough(lesson.dropped)
                    Spacer(minLength: 4)
                    if group.combined {
                        BadgeLabel(text: L10n.t("schedule.double"), systemImage: nil, tint: Color.secondary)
                    }
                }
                if !lesson.detail.isEmpty {
                    Text(lesson.detail)
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
                HStack(spacing: 6) {
                    Text("H\(lesson.slot)")
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(.secondary)
                    if lesson.changed && !lesson.dropped {
                        BadgeLabel(text: L10n.t("schedule.changed"), systemImage: "arrow.triangle.2.circlepath")
                    }
                    if lesson.dropped {
                        BadgeLabel(text: L10n.t("schedule.dropped"), systemImage: "xmark.circle", tint: Color.red)
                    }
                    if isCurrent {
                        BadgeLabel(text: L10n.t("schedule.current"), systemImage: "play.circle")
                    }
                    if record?.status == .absent {
                        BadgeLabel(text: L10n.t("subjects.attendance"), systemImage: "person.badge.minus", tint: Color.red)
                    }
                }
                ForEach(exams) { item in
                    BadgeLabel(text: item.exam.title, systemImage: "doc.text")
                }
                ForEach(homework) { item in
                    BadgeLabel(
                        text: item.homework.title,
                        systemImage: "checklist",
                        tint: item.homework.done ? Color.secondary : Color.orange
                    )
                }
            }
        }
        .glassCard(tint: isCurrent ? Color.accentColor.opacity(0.12) : nil)
    }

    private func isCurrentLesson(_ group: LessonGroup) -> Bool {
        let now = Date()
        let today = Day(date: now)
        guard today.iso == selectedDay.iso else { return false }
        let calendar = Day.calendar
        let components = calendar.dateComponents([.hour, .minute], from: now)
        let minutes = (components.hour ?? 0) * 60 + (components.minute ?? 0)
        return minutes >= ClockTime.minutes(group.lesson.start) && minutes < ClockTime.minutes(group.end)
    }

    private func holidayCard(_ holiday: Holiday) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack(spacing: 8) {
                Image(systemName: "sun.max")
                    .foregroundStyle(.orange)
                Text(L10n.t("schedule.holiday"))
                    .font(.headline)
            }
            Text(holiday.name)
                .font(.title3.weight(.semibold))
            Text(nextSchoolDayText)
                .font(.footnote)
                .foregroundStyle(.secondary)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .glassCard(tint: Color.orange.opacity(0.12))
    }

    private var nextSchoolDayText: String {
        guard let next = store.nextSchoolDay(after: selectedDay) else {
            return L10n.t("schedule.empty")
        }
        let lessons = store.lessons(for: next).filter { !$0.lesson.dropped }
        let first = lessons.first?.lesson
        let detail = first.map { "\(store.state.subjectName($0.subjectId)) · \($0.start)" } ?? L10n.t("schedule.empty")
        return "\(L10n.t("schedule.nextSchoolDay")): \(ScheduleEngine.weekdayAndDate(next)) · \(detail)"
    }

    private var examsSection: some View {
        let exams = ScheduleEngine.attachExams(store.state, day: selectedDay)
        let homework = ScheduleEngine.attachHomework(store.state, day: selectedDay).filter { !$0.homework.done }
        return Group {
            if !exams.isEmpty || !homework.isEmpty {
                VStack(spacing: 8) {
                    SectionHeading(title: L10n.t("schedule.examsToday"))
                    ForEach(exams) { item in
                        HStack(spacing: 10) {
                            Image(systemName: "doc.text")
                                .foregroundStyle(Color.accentColor)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(item.exam.title)
                                    .font(.subheadline.weight(.semibold))
                                Text(store.state.subjectName(item.exam.subjectId))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer(minLength: 4)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .glassCard(padding: 12)
                    }
                    ForEach(homework) { item in
                        HStack(spacing: 10) {
                            Image(systemName: "checklist")
                                .foregroundStyle(.orange)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(item.homework.title)
                                    .font(.subheadline.weight(.semibold))
                                Text(store.state.subjectName(item.homework.subjectId))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer(minLength: 4)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .glassCard(padding: 12)
                    }
                }
            }
        }
    }

    private var activitiesSection: some View {
        let activities = store.activities(for: selectedDay)
        return Group {
            if !activities.isEmpty {
                VStack(spacing: 8) {
                    SectionHeading(title: L10n.t("schedule.activities"))
                    ForEach(activities) { activity in
                        HStack(spacing: 10) {
                            Image(systemName: activityIcon(activity.icon))
                                .foregroundStyle(.purple)
                            VStack(alignment: .leading, spacing: 2) {
                                Text(activity.name)
                                    .font(.subheadline.weight(.semibold))
                                Text("\(activity.start)–\(activity.end) · \(activity.place)")
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                            }
                            Spacer(minLength: 4)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .glassCard(tint: Color.purple.opacity(0.08), padding: 12)
                    }
                }
            }
        }
    }

    private func activityIcon(_ icon: ActivityIcon) -> String {
        switch icon {
        case .sport: return "figure.run"
        case .music: return "music.note"
        case .art: return "paintpalette"
        case .club: return "person.3"
        case .school: return "building.columns"
        case .other: return "star"
        }
    }

    private var attendanceButton: some View {
        Group {
            if store.state.settings.attendance.enabled && selectedDay <= Day.today &&
                !store.schedule(for: selectedDay).lessons.isEmpty {
                Button {
                    store.markDayPresent(selectedDay)
                    store.message = L10n.t("settings.saved")
                } label: {
                    Label(L10n.t("subjects.attendance"), systemImage: "checkmark.circle")
                        .frame(maxWidth: .infinity)
                }
                .buttonStyle(.borderedProminent)
                .controlSize(.large)
            }
        }
    }
}
