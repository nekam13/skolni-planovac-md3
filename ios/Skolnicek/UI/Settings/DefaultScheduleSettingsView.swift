import SwiftUI

/// Výchozí rozvrh: zvonění a hodiny pro jednotlivé dny v týdnu.
struct DefaultScheduleSettingsView: View {
    @EnvironmentObject private var store: AppStore

    @State private var editingBell: Bell?
    @State private var newLessonWeekday: Int?
    @State private var editingLesson: Lesson?

    var body: some View {
        Form {
            Section {
                ForEach(store.state.settings.bells, id: \.slot) { bell in
                    Button {
                        editingBell = bell
                    } label: {
                        HStack {
                            Text("\(bell.slot). \(L10n.t("settings.lessonUnit"))")
                                .foregroundStyle(.primary)
                            Spacer()
                            Text("\(bell.start)–\(bell.end)")
                                .foregroundStyle(.secondary)
                                .monospacedDigit()
                        }
                    }
                }
                .onDelete { offsets in
                    let bells = store.state.settings.bells
                    for index in offsets where index < bells.count {
                        store.removeBell(slot: bells[index].slot)
                    }
                }
                Button {
                    addBell()
                } label: {
                    Label(L10n.t("settings.addBell"), systemImage: "plus")
                }
            } header: {
                Text(L10n.t("settings.bells"))
            } footer: {
                Text(L10n.t("settings.bellsText"))
            }

            ForEach(1...5, id: \.self) { weekday in
                Section {
                    let lessons = store.lessons(weekday: weekday)
                    if lessons.isEmpty {
                        Text(L10n.t("settings.noLessons"))
                            .foregroundStyle(.secondary)
                    }
                    ForEach(lessons) { lesson in
                        Button {
                            editingLesson = lesson
                        } label: {
                            LessonRow(lesson: lesson, subject: store.state.subject(lesson.subjectId).name)
                        }
                        .swipeActions(edge: .trailing) {
                            Button(role: .destructive) {
                                store.deleteLesson(lesson)
                            } label: {
                                Label(L10n.t("common.delete"), systemImage: "trash")
                            }
                        }
                    }
                    Button {
                        newLessonWeekday = weekday
                    } label: {
                        Label(L10n.t("settings.addLesson"), systemImage: "plus")
                    }
                } header: {
                    Text(ScheduleEngine.fullDay(weekday))
                }
            }
        }
        .navigationTitle(L10n.t("settings.defaultSchedule"))
        .sheet(item: $editingBell) { bell in
            BellEditorView(bell: bell)
                .environmentObject(store)
        }
        .sheet(isPresented: Binding(
            get: { newLessonWeekday != nil },
            set: { if !$0 { newLessonWeekday = nil } }
        )) {
            LessonEditorView(lesson: nil, weekday: newLessonWeekday ?? 1)
                .environmentObject(store)
        }
        .sheet(item: $editingLesson, onDismiss: { editingLesson = nil }) { lesson in
            LessonEditorView(lesson: lesson, weekday: lesson.weekday)
                .environmentObject(store)
        }
    }

    private func addBell() {
        let bells = store.state.settings.bells
        let slot = (bells.map(\.slot).max() ?? 0) + 1
        let lastEnd = bells.max { $0.slot < $1.slot }?.end ?? "07:55"
        let start = Self.add(minutes: 10, to: lastEnd) ?? "08:00"
        let end = Self.add(minutes: 45, to: start) ?? "08:45"
        store.saveBell(slot: slot, start: start, end: end)
    }


    static func add(minutes: Int, to clock: String) -> String? {
        guard let parts = Day.clock(clock) else { return nil }
        let total = (parts.hour * 60 + parts.minute + minutes) % (24 * 60)
        return String(format: "%02d:%02d", total / 60, total % 60)
    }
}

private struct LessonRow: View {
    let lesson: Lesson
    let subject: String

    var body: some View {
        HStack(spacing: 12) {
            RoundedRectangle(cornerRadius: 4, style: .continuous)
                .fill(SkTheme.subjectColor(subject))
                .frame(width: 4, height: 32)
            VStack(alignment: .leading, spacing: 2) {
                Text(subject)
                    .foregroundStyle(.primary)
                Text(details)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
            Spacer()
            Text("\(lesson.start)–\(lesson.end)")
                .font(.caption)
                .foregroundStyle(.secondary)
                .monospacedDigit()
        }
    }

    private var details: String {
        var parts = ["\(lesson.slot). \(L10n.t("settings.lessonUnit"))"]
        if !lesson.room.isEmpty { parts.append(lesson.room) }
        if !lesson.teacher.isEmpty { parts.append(lesson.teacher) }
        return parts.joined(separator: " · ")
    }
}

/// Úprava jednoho zvonění.
struct BellEditorView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss

    let bell: Bell

    @State private var start = ""
    @State private var end = ""

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TimeRow(title: L10n.t("settings.timeFrom"), value: $start)
                    TimeRow(title: L10n.t("settings.timeTo"), value: $end)
                } header: {
                    Text("\(bell.slot). \(L10n.t("settings.lessonUnit"))")
                }
            }
            .navigationTitle(L10n.t("settings.bell"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.t("common.cancel")) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(L10n.t("common.save")) {
                        store.saveBell(slot: bell.slot, start: start, end: end)
                        dismiss()
                    }
                    .disabled(!orderedClock(start, end))
                }
            }
            .onAppear {
                start = bell.start
                end = bell.end
            }
        }
    }
}

/// Přidání a úprava hodiny ve výchozím rozvrhu.
struct LessonEditorView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss

    let lesson: Lesson?
    let weekday: Int

    @State private var subjectId = ""
    @State private var slot = 1
    @State private var teacher = ""
    @State private var room = ""
    @State private var start = "08:00"
    @State private var end = "08:45"

    private var subjects: [Subject] { store.state.subjects }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker(L10n.t("settings.subject"), selection: $subjectId) {
                        ForEach(subjects) { subject in
                            Text(subject.name).tag(subject.id)
                        }
                    }
                    LabeledContent(L10n.t("settings.weekday"), value: ScheduleEngine.fullDay(weekday))
                    Picker(L10n.t("settings.slot"), selection: $slot) {
                        ForEach(1...12, id: \.self) { value in
                            Text("\(value). \(L10n.t("settings.lessonUnit"))").tag(value)
                        }
                    }
                }

                Section {
                    TimeRow(title: L10n.t("settings.timeFrom"), value: $start)
                    TimeRow(title: L10n.t("settings.timeTo"), value: $end)
                    TextField(L10n.t("settings.room"), text: $room)
                        .textInputAutocapitalization(.characters)
                    TextField(L10n.t("settings.teacher"), text: $teacher)
                }

                if lesson != nil {
                    Section {
                        Button(role: .destructive) {
                            if let lesson {
                                store.deleteLesson(lesson)
                            }
                            dismiss()
                        } label: {
                            Label(L10n.t("common.delete"), systemImage: "trash")
                        }
                    }
                }
            }
            .navigationTitle(lesson == nil ? L10n.t("settings.addLesson") : L10n.t("settings.editLesson"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.t("common.cancel")) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(L10n.t("common.save")) { save() }
                        .disabled(!canSave)
                }
            }
            .onAppear(perform: load)
            .onChange(of: slot) { _, newValue in
                guard lesson == nil, let bell = store.bell(slot: newValue) else { return }
                start = bell.start
                end = bell.end
            }
        }
    }

    private var canSave: Bool {
        !subjectId.isEmpty && orderedClock(start, end)
    }

    private func load() {
        if let lesson {
            subjectId = lesson.subjectId
            slot = lesson.slot
            teacher = lesson.teacher
            room = lesson.room
            start = lesson.start
            end = lesson.end
            return
        }
        subjectId = subjects.first?.id ?? ""
        let used = Set(store.state.schedule.filter { $0.weekday == weekday }.map(\.slot))
        let slot = (1...12).first { !used.contains($0) } ?? 1
        self.slot = slot
        if let bell = store.bell(slot: slot) {
            start = bell.start
            end = bell.end
        }
    }

    private func save() {
        if let lesson {
            store.updateLesson(
                lesson,
                weekday: weekday,
                slot: slot,
                subjectId: subjectId,
                teacher: teacher,
                room: room,
                start: start,
                end: end
            )
        } else {
            store.addLesson(
                weekday: weekday,
                slot: slot,
                subjectId: subjectId,
                teacher: teacher,
                room: room,
                start: start,
                end: end
            )
        }
        dismiss()
    }
}

/// Výběr času jako `DatePicker`, uložený zpátky do `HH:mm`.
struct TimeRow: View {
    let title: String
    @Binding var value: String

    var body: some View {
        DatePicker(
            title,
            selection: Binding(
                get: { Day.time(value) ?? Date() },
                set: { value = Day.clockString($0) }
            ),
            displayedComponents: .hourAndMinute
        )
    }
}

private func orderedClock(_ start: String, _ end: String) -> Bool {
    guard let from = Day.clock(start), let to = Day.clock(end) else { return false }
    return from.hour * 60 + from.minute < to.hour * 60 + to.minute
}
