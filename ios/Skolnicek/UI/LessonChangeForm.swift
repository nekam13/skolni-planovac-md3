import SwiftUI

/// Suplování a změny se ukládají k datu, takže výchozí rozvrh zůstává beze změny.
struct LessonChangeFormView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss

    let day: Day
    let lesson: ResolvedLesson?
    let change: LessonChange?
    let extra: Bool

    @State private var subjectId = ""
    @State private var slot = 1
    @State private var teacher = ""
    @State private var room = ""
    @State private var start = "08:00"
    @State private var end = "08:45"
    @State private var note = ""
    @State private var dropped = false

    private var valid: Bool {
        !subjectId.isEmpty && (0...9).contains(slot) &&
            ClockTime.isValid(start) && ClockTime.isValid(end) &&
            ClockTime.minutes(start) < ClockTime.minutes(end)
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Picker(L10n.t("exception.subject"), selection: $subjectId) {
                        ForEach(store.state.subjects) { subject in
                            Text(subject.name).tag(subject.id)
                        }
                    }
                    Picker(L10n.t("exception.slot"), selection: $slot) {
                        ForEach(0...9, id: \.self) { value in
                            Text("H\(value)").tag(value)
                        }
                    }
                    TimeRow(title: L10n.t("exception.timeFrom"), value: $start)
                    TimeRow(title: L10n.t("exception.timeTo"), value: $end)
                }
                Section {
                    TextField(L10n.t("exception.teacher"), text: $teacher)
                    TextField(L10n.t("exception.room"), text: $room)
                    TextField(L10n.t("exception.note"), text: $note, axis: .vertical)
                    Toggle(L10n.t("exception.dropped"), isOn: $dropped)
                }
                if let lesson, !extra {
                    Section {
                        Button(role: .destructive) {
                            if let change {
                                store.removeLessonChange(day, change: change)
                            } else {
                                store.removeLessonChange(
                                    day,
                                    change: LessonChange(sourceId: lesson.sourceId)
                                )
                            }
                            store.message = L10n.t("exception.deleted")
                            dismiss()
                        } label: {
                            Label(L10n.t("exception.remove"), systemImage: "arrow.uturn.backward")
                        }
                    }
                }
                if extra, let change {
                    Section {
                        Button(role: .destructive) {
                            store.removeLessonChange(day, change: change)
                            store.message = L10n.t("exception.deleted")
                            dismiss()
                        } label: {
                            Label(L10n.t("common.delete"), systemImage: "trash")
                        }
                    }
                }
            }
            .navigationTitle(extra ? L10n.t("exception.extra") : L10n.t("exception.edit"))
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(L10n.t("common.cancel")) { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(L10n.t("common.save")) { save() }
                        .disabled(!valid)
                }
            }
            .onAppear(perform: load)
        }
    }

    private func load() {
        if let change {
            subjectId = change.subjectId ?? store.state.subjects.first?.id ?? ""
            slot = change.slot ?? lesson?.slot ?? 1
            teacher = change.teacher ?? lesson?.teacher ?? ""
            room = change.room ?? lesson?.room ?? ""
            start = change.start ?? lesson?.start ?? "08:00"
            end = change.end ?? lesson?.end ?? "08:45"
            note = change.note ?? ""
            dropped = change.dropped
            return
        }
        if let lesson {
            subjectId = lesson.subjectId
            slot = lesson.slot
            teacher = lesson.teacher
            room = lesson.room
            start = lesson.start
            end = lesson.end
        } else {
            subjectId = store.state.subjects.first?.id ?? ""
            if let bell = store.bell(slot: slot) {
                start = bell.start
                end = bell.end
            }
        }
    }

    private func save() {
        let saved = LessonChange(
            id: extra ? (change?.id ?? UUID().uuidString) : change?.id,
            sourceId: extra ? nil : (lesson?.sourceId ?? change?.sourceId),
            extra: extra,
            subjectId: subjectId,
            slot: slot,
            teacher: teacher.trimmingCharacters(in: .whitespacesAndNewlines),
            room: room.trimmingCharacters(in: .whitespacesAndNewlines),
            start: start,
            end: end,
            note: note.trimmingCharacters(in: .whitespacesAndNewlines),
            dropped: dropped
        )
        store.saveLessonChange(day, change: saved)
        store.message = L10n.t("exception.saved")
        dismiss()
    }
}
