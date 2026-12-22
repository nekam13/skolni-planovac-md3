import SwiftUI

/// Týdenní rozvrh: výběr dne, hodiny se suplováním, písemky, úkoly a kroužky.
struct ScheduleView: View {
    @EnvironmentObject private var store: AppStore
    @State private var selectedDay: Day = .today
    @State private var weekStart: Day = Day.today.weekStart
    @State private var addingAction = false
    @State private var editingAction: SchoolAction?
    @State private var editingLesson: ResolvedLesson?
    @State private var addingExtra = false
    @State private var confirmResetDay = false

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
                    schoolActionsSection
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
                        lessonTools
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
        .sheet(isPresented: $addingAction) {
            SchoolActionFormView(action: nil, defaultDay: selectedDay)
                .environmentObject(store)
        }
        .sheet(item: $editingAction) { action in
            SchoolActionFormView(action: action, defaultDay: selectedDay)
                .environmentObject(store)
        }
        .sheet(item: $editingLesson) { lesson in
            LessonChangeFormView(
                day: selectedDay,
                lesson: lesson,
                change: change(for: lesson),
                extra: false
            )
            .environmentObject(store)
        }
        .sheet(isPresented: $addingExtra) {
            LessonChangeFormView(day: selectedDay, lesson: nil, change: nil, extra: true)
                .environmentObject(store)
        }
        .confirmationDialog(
            L10n.t("exception.reset"),
            isPresented: $confirmResetDay,
            titleVisibility: .visible
        ) {
            Button(L10n.t("exception.reset"), role: .destructive) {
                store.clearLessonChanges(selectedDay)
                store.message = L10n.t("exception.deleted")
            }
            Button(L10n.t("common.cancel"), role: .cancel) {}
        }
    }

    private func change(for lesson: ResolvedLesson) -> LessonChange? {
        store.lessonChanges(for: selectedDay).first {
            !$0.extra && $0.sourceId == lesson.sourceId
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

    private var schoolActionsSection: some View {
        let actions = store.schoolActions(for: selectedDay)
        return Group {
            if !actions.isEmpty {
                VStack(spacing: 8) {
                    SectionHeading(title: L10n.t("schedule.actions"))
                    ForEach(actions) { action in
                        Button {
                            editingAction = action
                        } label: {
                            VStack(alignment: .leading, spacing: 4) {
                                HStack(spacing: 8) {
                                    Image(systemName: "figure.walk")
                                        .foregroundStyle(.orange)
                                    Text(action.name)
                                        .font(.headline)
                                    Spacer(minLength: 4)
                                    Text(SchoolActions.rangeLabel(action))
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                                Text(L10n.t("attendance.schoolAction"))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                                if !action.note.isEmpty {
                                    Text(action.note)
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .glassCard(tint: Color.orange.opacity(0.12), padding: 12)
                        }
                        .buttonStyle(.plain)
                    }
                }
            }
        }
    }

    private var lessonTools: some View {
        HStack(spacing: 8) {
            Button {
                addingExtra = true
            } label: {
                Label(L10n.t("schedule.addChange"), systemImage: "plus")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.bordered)
            Button {
                addingAction = true
            } label: {
                Label(L10n.t("schoolAction.add"), systemImage: "figure.walk")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.bordered)
            if !store.lessonChanges(for: selectedDay).isEmpty {
                Button(role: .destructive) {
                    confirmResetDay = true
                } label: {
                    Image(systemName: "arrow.uturn.backward")
                }
                .buttonStyle(.bordered)
                .accessibilityLabel(L10n.t("exception.reset"))
            }
        }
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
                .fill(lesson.excused ? Color.orange : SkTheme.subjectColor(subject.name))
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
                    lessonMenu(lesson)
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
                    if isCurrent && !lesson.dropped {
                        BadgeLabel(text: L10n.t("schedule.current"), systemImage: "play.circle")
                    }
                    if lesson.excused {
                        BadgeLabel(
                            text: lesson.schoolActionName.isEmpty ? L10n.t("schedule.notCounted") : lesson.schoolActionName,
                            systemImage: "figure.walk",
                            tint: Color.orange
                        )
                    } else if let status = record?.status, !lesson.dropped {
                        attendanceBadge(status, planned: record?.planned == true)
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
        .glassCard(tint: lesson.excused ? Color.orange.opacity(0.14) : (isCurrent ? Color.accentColor.opacity(0.12) : nil))
    }

    private func attendanceBadge(_ status: AttendanceStatus, planned: Bool) -> BadgeLabel {
        switch status {
        case .present:
            return BadgeLabel(text: L10n.t("attendance.present"), systemImage: "checkmark.circle", tint: Color.green)
        case .absent:
            return BadgeLabel(
                text: planned ? L10n.t("subjects.planned") : L10n.t("attendance.absent"),
                systemImage: "person.badge.minus",
                tint: planned ? Color.orange : Color.red
            )
        case .late:
            return BadgeLabel(text: L10n.t("attendance.late"), systemImage: "clock.badge.exclamationmark", tint: Color.orange)
        case .early:
            return BadgeLabel(text: L10n.t("attendance.early"), systemImage: "clock.badge.checkmark", tint: Color.orange)
        }
    }

    @ViewBuilder
    private func lessonMenu(_ lesson: ResolvedLesson) -> some View {
        Menu {
            Button {
                editingLesson = lesson
            } label: {
                Label(L10n.t("exception.edit"), systemImage: "pencil")
            }
            if store.state.settings.attendance.enabled && !lesson.excused && !lesson.dropped &&
                (selectedDay < Day.today || AttendanceEngine.hasEnded(day: selectedDay, end: lesson.end)) {
                Divider()
                Button {
                    store.markAbsence(selectedDay, lesson: lesson, status: .present)
                    store.message = L10n.t("attendance.saved")
                } label: {
                    Label(L10n.t("attendance.present"), systemImage: "checkmark.circle")
                }
                Button {
                    store.markAbsence(selectedDay, lesson: lesson, status: .absent)
                    store.message = L10n.t("attendance.saved")
                } label: {
                    Label(L10n.t("attendance.absent"), systemImage: "person.badge.minus")
                }
                Button {
                    store.markAbsence(selectedDay, lesson: lesson, status: .late)
                    store.message = L10n.t("attendance.saved")
                } label: {
                    Label(L10n.t("attendance.late"), systemImage: "clock.badge.exclamationmark")
                }
                Button {
                    store.markAbsence(selectedDay, lesson: lesson, status: .early)
                    store.message = L10n.t("attendance.saved")
                } label: {
                    Label(L10n.t("attendance.early"), systemImage: "clock.badge.checkmark")
                }
                if store.attendanceRecord(selectedDay, lesson: lesson) != nil {
                    Button(role: .destructive) {
                        store.clearAttendance(selectedDay, lesson: lesson)
                        store.message = L10n.t("attendance.saved")
                    } label: {
                        Label(L10n.t("attendance.clear"), systemImage: "trash")
                    }
                }
            }
        } label: {
            Image(systemName: "ellipsis.circle")
                .font(.subheadline)
                .foregroundStyle(.secondary)
        }
        .accessibilityLabel(L10n.t("exception.edit"))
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
                store.schedule(for: selectedDay).lessons.contains(where: { !$0.dropped && !$0.excused }) {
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
