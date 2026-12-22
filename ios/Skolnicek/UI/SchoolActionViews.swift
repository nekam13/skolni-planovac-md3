import SwiftUI

/// Přehled školních akcí v nastavení.
struct SchoolActionsSettingsView: View {
    @EnvironmentObject private var store: AppStore
    @State private var editing: SchoolAction?
    @State private var adding = false
    @State private var deleting: SchoolAction?

    var body: some View {
        List {
            Section {
                if store.state.currentSchoolActions.isEmpty {
                    VStack(alignment: .leading, spacing: 4) {
                        Text(L10n.t("schoolAction.empty"))
                            .font(.headline)
                        Text(L10n.t("schoolAction.emptyText"))
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                    .padding(.vertical, 4)
                } else {
                    ForEach(store.state.currentSchoolActions) { action in
                        Button {
                            editing = action
                        } label: {
                            VStack(alignment: .leading, spacing: 3) {
                                Text(action.name)
                                    .foregroundStyle(.primary)
                                Text(SchoolActions.rangeLabel(action))
                                    .font(.caption)
                                    .foregroundStyle(.secondary)
                                if !action.note.isEmpty {
                                    Text(action.note)
                                        .font(.caption)
                                        .foregroundStyle(.secondary)
                                }
                            }
                        }
                        .swipeActions {
                            Button(role: .destructive) {
                                deleting = action
                            } label: {
                                Label(L10n.t("common.delete"), systemImage: "trash")
                            }
                        }
                    }
                }
            } footer: {
                Text(L10n.t("settings.schoolActionsText"))
            }
        }
        .navigationTitle(L10n.t("settings.schoolActions"))
        .toolbar {
            ToolbarItem(placement: .primaryAction) {
                Button {
                    adding = true
                } label: {
                    Image(systemName: "plus")
                }
                .accessibilityLabel(L10n.t("schoolAction.add"))
            }
        }
        .sheet(isPresented: $adding) {
            SchoolActionFormView(action: nil, defaultDay: store.selectedDay)
                .environmentObject(store)
        }
        .sheet(item: $editing) { action in
            SchoolActionFormView(action: action, defaultDay: store.selectedDay)
                .environmentObject(store)
        }
        .confirmationDialog(
            L10n.t("schoolAction.deleteTitle"),
            isPresented: Binding(get: { deleting != nil }, set: { if !$0 { deleting = nil } }),
            titleVisibility: .visible
        ) {
            Button(L10n.t("common.delete"), role: .destructive) {
                if let deleting {
                    store.deleteSchoolAction(deleting)
                    store.message = L10n.t("schoolAction.deleted")
                }
                deleting = nil
            }
            Button(L10n.t("common.cancel"), role: .cancel) { deleting = nil }
        } message: {
            if let deleting {
                Text(L10n.f("schoolAction.deleteText", deleting.name))
            }
        }
    }
}

/// Přidání a úprava školní akce.
struct SchoolActionFormView: View {
    @EnvironmentObject private var store: AppStore
    @Environment(\.dismiss) private var dismiss

    let action: SchoolAction?
    let defaultDay: Day

    private enum Scope: String, CaseIterable, Identifiable {
        case days
        case slots
        var id: String { rawValue }
        var label: String {
            self == .days ? L10n.t("schoolAction.days") : L10n.t("schoolAction.slots")
        }
    }

    @State private var name = ""
    @State private var note = ""
    @State private var scope: Scope = .days
    @State private var from = Day.today
    @State private var to = Day.today
    @State private var fromSlot = 1
    @State private var toSlot = 1
    @State private var showDelete = false

    private var valid: Bool {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, from <= to else { return false }
        if scope == .slots {
            return from == to && fromSlot <= toSlot
        }
        return true
    }

    var body: some View {
        NavigationStack {
            Form {
                Section {
                    TextField(L10n.t("schoolAction.name"), text: $name)
                    Text(L10n.t("schedule.notCounted"))
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                }
                Section {
                    Picker(L10n.t("schoolAction.scope"), selection: $scope) {
                        ForEach(Scope.allCases) { item in
                            Text(item.label).tag(item)
                        }
                    }
                    .pickerStyle(.segmented)
                    if scope == .days {
                        DatePicker(
                            L10n.t("schoolAction.from"),
                            selection: Binding(get: { from.date }, set: { from = Day(date: $0); if to < from { to = from } }),
                            displayedComponents: .date
                        )
                        DatePicker(
                            L10n.t("schoolAction.to"),
                            selection: Binding(get: { to.date }, set: { to = Day(date: $0) }),
                            in: from.date...,
                            displayedComponents: .date
                        )
                    } else {
                        DatePicker(
                            L10n.t("schoolAction.from"),
                            selection: Binding(get: { from.date }, set: { from = Day(date: $0); to = from }),
                            displayedComponents: .date
                        )
                        Picker(L10n.t("schoolAction.fromSlot"), selection: $fromSlot) {
                            ForEach(0...9, id: \.self) { slot in
                                Text("H\(slot)").tag(slot)
                            }
                        }
                        Picker(L10n.t("schoolAction.toSlot"), selection: $toSlot) {
                            ForEach(fromSlot...9, id: \.self) { slot in
                                Text("H\(slot)").tag(slot)
                            }
                        }
                        .onChange(of: fromSlot) { _, value in
                            if toSlot < value { toSlot = value }
                        }
                    }
                    TextField(L10n.t("schoolAction.note"), text: $note, axis: .vertical)
                }
                if action != nil {
                    Section {
                        Button(role: .destructive) {
                            showDelete = true
                        } label: {
                            Label(L10n.t("common.delete"), systemImage: "trash")
                        }
                    }
                }
            }
            .navigationTitle(action == nil ? L10n.t("schoolAction.add") : L10n.t("schoolAction.edit"))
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
            .onChange(of: name) { _, value in
                if value.count > 80 { name = String(value.prefix(80)) }
            }
            .onChange(of: note) { _, value in
                if value.count > 200 { note = String(value.prefix(200)) }
            }
            .confirmationDialog(
                L10n.t("schoolAction.deleteTitle"),
                isPresented: $showDelete,
                titleVisibility: .visible
            ) {
                Button(L10n.t("common.delete"), role: .destructive) {
                    if let action {
                        store.deleteSchoolAction(action)
                        store.message = L10n.t("schoolAction.deleted")
                    }
                    dismiss()
                }
                Button(L10n.t("common.cancel"), role: .cancel) {}
            }
        }
    }

    private func load() {
        guard let action else {
            from = defaultDay
            to = defaultDay
            return
        }
        name = action.name
        note = action.note
        scope = action.allDay ? .days : .slots
        from = Day(iso: action.from) ?? defaultDay
        to = Day(iso: action.to) ?? defaultDay
        fromSlot = action.fromSlot ?? 1
        toSlot = action.toSlot ?? 1
    }

    private func save() {
        let saved = SchoolAction(
            id: action?.id ?? UUID().uuidString,
            name: name.trimmingCharacters(in: .whitespacesAndNewlines),
            from: from.iso,
            to: scope == .slots ? from.iso : to.iso,
            fromSlot: scope == .slots ? fromSlot : nil,
            toSlot: scope == .slots ? toSlot : nil,
            note: note.trimmingCharacters(in: .whitespacesAndNewlines),
            schoolYear: action?.schoolYear ?? ""
        )
        store.saveSchoolAction(saved)
        store.message = L10n.t("schoolAction.saved")
        dismiss()
    }
}
