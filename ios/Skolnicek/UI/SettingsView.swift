import SwiftUI
import UniformTypeIdentifiers

/// Nastavení: přehled s rychlými přepínači a podstránkami.
struct SettingsView: View {
    @EnvironmentObject private var store: AppStore

    private var appVersion: String {
        let version = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.1.0"
        let build = Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "12"
        return "\(version) (\(build))"
    }

    var body: some View {
        NavigationStack {
            Form {
                quickSection
                navigationSection
                aboutSection
            }
            .navigationTitle(L10n.t("settings.title"))
        }
    }

    private var quickSection: some View {
        Section {
            Toggle(L10n.t("settings.notifications"), isOn: Binding(
                get: { store.state.settings.notifications.enabled },
                set: { value in
                    store.setNotifications(
                        enabled: value,
                        lessonLead: store.state.settings.notifications.lessonLead,
                        testReminderHour: store.state.settings.notifications.testReminderHour
                    )
                    ReminderScheduler.reschedule(state: store.state)
                }
            ))
            Toggle(L10n.t("settings.attendance"), isOn: Binding(
                get: { store.state.settings.attendance.enabled },
                set: { store.setAttendanceEnabled($0) }
            ))
        } header: {
            Text(L10n.t("settings.quickSwitches"))
        } footer: {
            Text(L10n.t("settings.overviewText"))
        }
    }

    private var navigationSection: some View {
        Section {
            NavigationLink {
                AppearanceSettingsView()
            } label: {
                Label(L10n.t("settings.appearance"), systemImage: "paintpalette")
            }
            NavigationLink {
                SyncSettingsView(sync: store.sync)
            } label: {
                Label(L10n.t("settings.sync"), systemImage: "arrow.triangle.2.circlepath")
            }
            NavigationLink {
                DefaultScheduleSettingsView()
            } label: {
                Label(L10n.t("settings.defaultSchedule"), systemImage: "clock")
            }
            NavigationLink {
                HolidaySettingsView()
            } label: {
                Label(L10n.t("settings.holidaysTitle"), systemImage: "sun.max")
            }
            NavigationLink {
                AttendanceSettingsView()
            } label: {
                Label(L10n.t("settings.attendance"), systemImage: "checkmark.circle")
            }
            NavigationLink {
                SchoolActionsSettingsView()
            } label: {
                Label(L10n.t("settings.schoolActions"), systemImage: "figure.walk")
            }
            NavigationLink {
                NotificationSettingsView()
            } label: {
                Label(L10n.t("settings.notifications"), systemImage: "bell")
            }
            NavigationLink {
                SchoolYearSettingsView()
            } label: {
                Label(L10n.t("settings.schoolYear"), systemImage: "calendar")
            }
        } header: {
            Text(L10n.t("settings.title"))
        } footer: {
            Text(SchoolPeriods.label(settings: store.state.settings))
        }
    }

    private var aboutSection: some View {
        Section {
            LabeledContent(L10n.t("settings.version"), value: appVersion)
            LabeledContent(L10n.t("settings.platform"), value: "iOS · iPadOS")
            Text(L10n.t("settings.aboutText"))
                .font(.caption)
                .foregroundStyle(.secondary)
        } header: {
            Text(L10n.t("settings.about"))
        }
    }
}

/// Dokument pro export zálohy do souboru.
struct BackupDocument: FileDocument {
    static var readableContentTypes: [UTType] { [.json] }

    var text: String

    init(text: String) {
        self.text = text
    }

    init(configuration: ReadConfiguration) throws {
        guard let data = configuration.file.regularFileContents else {
            throw CocoaError(.fileReadCorruptFile)
        }
        text = String(decoding: data, as: UTF8.self)
    }

    func fileWrapper(configuration: WriteConfiguration) throws -> FileWrapper {
        FileWrapper(regularFileWithContents: Data(text.utf8))
    }
}
