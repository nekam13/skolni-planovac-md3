import SwiftUI

/// Ruční záznam docházky pro jeden předmět a hodinu.
struct AttendanceRecordFormView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss

    let subject: Subject
    let record: AttendanceRecord?

    @State private var date = Day.today
    @State private var slot = 1
    @State private var status = AttendanceStatus.absent
    @State private var planned = false
    @State private var note = ""
    @State private var showDelete = false

    private var availableSlots: [Int] {
        ScheduleEngine.lessonsForDate(store.state, day: date)
            .filter { !$0.dropped && !$0.excused && $0.subjectId == subject.id }
            .map(\.slot)
    }

    private var slotOptions: [Int] {
        var values = availableSlots
        if let existing = record?.slot, !values.contains(existing) {
            values.append(existing)
        }
        return values.sorted()
    }

    private var canSave: Bool {
        record != nil || !availableSlots.isEmpty
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    Text(subject.name)
                        .font(.headline)
                    DatePicker(
                        L10n.t("attendance.date"),
                        selection: Binding(get: { date.date }, set: { date = Day(date: $0) }),
                        displayedComponents: .date
                    )
                    if slotOptions.isEmpty {
                        Text(L10n.t("attendance.noLesson"))
                            .foregroundStyle(.secondary)
                    } else {
                        Picker(L10n.t("attendance.slot"), selection: $slot) {
                            ForEach(slotOptions, id: \.self) { value in
                                Text(L10n.f("attendance.slotValue", value)).tag(value)
                            }
                        }
                    }
                    Picker(L10n.t("attendance.status"), selection: $status) {
                        ForEach(AttendanceStatus.allCases, id: \.self) { value in
                            Text(label(value)).tag(value)
                        }
                    }
                    if status != .present {
                        Toggle(L10n.t("attendance.planned"), isOn: $planned)
                    }
                }
                Section {
                    TextField(L10n.t("attendance.note"), text: $note, axis: .vertical)
                }
                if record != nil {
                    Section {
                        Button(role: .destructive) {
                            showDelete = true
                        } label: {
                            Label(L10n.t("attendance.delete"), systemImage: "trash")
                        }
                    }
                }
            }
            .navigationTitle(record == nil ? L10n.t("attendance.add") : L10n.t("attendance.edit"))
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
            .onChange(of: note) { _, value in
                if value.count > 200 { note = String(value.prefix(200)) }
            }
            .onChange(of: date) { _, _ in
                if !availableSlots.contains(slot), let first = availableSlots.first {
                    slot = first
                }
            }
            .confirmationDialog(
                L10n.t("attendance.deleteTitle"),
                isPresented: $showDelete,
                titleVisibility: .visible
            ) {
                Button(L10n.t("common.delete"), role: .destructive) {
                    if let record {
                        store.deleteAttendance(record)
                        store.message = L10n.t("attendance.deleted")
                    }
                    dismiss()
                }
                Button(L10n.t("common.cancel"), role: .cancel) {}
            }
        }
    }

    private func label(_ status: AttendanceStatus) -> String {
        switch status {
        case .present: return L10n.t("attendance.present")
        case .absent: return L10n.t("attendance.absent")
        case .late: return L10n.t("attendance.late")
        case .early: return L10n.t("attendance.early")
        }
    }

    private func load() {
        guard let record else {
            slot = availableSlots.first ?? 1
            return
        }
        date = Day(iso: record.date) ?? .today
        slot = record.slot ?? availableSlots.first ?? 1
        status = record.status
        planned = record.planned
        note = record.note
    }

    private func save() {
        let lesson = ScheduleEngine.lessonsForDate(store.state, day: date).first {
            !$0.dropped && $0.subjectId == subject.id && $0.slot == slot
        }
        let saved = AttendanceRecord(
            id: record?.id ?? UUID().uuidString,
            date: date.iso,
            subjectId: subject.id,
            lessonId: lesson?.sourceId,
            slot: slot,
            status: status,
            planned: status != .present && (planned || date > Day.today),
            note: note.trimmingCharacters(in: .whitespacesAndNewlines),
            schoolYear: record?.schoolYear ?? ""
        )
        store.saveAttendance(saved)
        store.message = L10n.t("attendance.saved")
        dismiss()
    }
}
