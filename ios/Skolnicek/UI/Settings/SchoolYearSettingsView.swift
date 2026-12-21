import SwiftUI

/// Školní rok, pololetí a archivace do nového roku.
struct SchoolYearSettingsView: View {
    @EnvironmentObject private var store: AppStore

    @State private var confirmNewYear = false
    @State private var keepSubjects = true

    var body: some View {
        Form {
            Section {
                DatePicker(
                    L10n.t("settings.schoolYearEnd"),
                    selection: Binding(
                        get: { Day(iso: store.state.settings.schoolYearEnd)?.date ?? Date() },
                        set: { store.setSchoolYearEnd(Day(date: $0)) }
                    ),
                    displayedComponents: .date
                )
                Picker(L10n.t("settings.semester"), selection: Binding(
                    get: { store.state.settings.semester },
                    set: { store.setSemester($0) }
                )) {
                    Text(L10n.t("period.semester1")).tag(1)
                    Text(L10n.t("period.semester2")).tag(2)
                }
            } header: {
                Text(L10n.t("settings.schoolYear"))
            } footer: {
                Text(SchoolPeriods.label(settings: store.state.settings))
            }

            Section {
                Toggle(L10n.t("settings.keepSubjects"), isOn: $keepSubjects)
                Button {
                    confirmNewYear = true
                } label: {
                    Label(L10n.t("settings.newSchoolYear"), systemImage: "calendar.badge.plus")
                }
            } header: {
                Text(L10n.t("settings.archive"))
            } footer: {
                Text(L10n.t("settings.archiveText"))
            }
        }
        .navigationTitle(L10n.t("settings.schoolYear"))
        .alert(L10n.t("settings.newSchoolYear"), isPresented: $confirmNewYear) {
            Button(L10n.t("common.cancel"), role: .cancel) {}
            Button(L10n.t("settings.newSchoolYear")) {
                store.startNextSchoolYear(keepSubjects: keepSubjects)
                store.message = L10n.t("settings.newSchoolYearDone")
            }
        } message: {
            Text(L10n.t("settings.newSchoolYearText"))
        }
    }
}
