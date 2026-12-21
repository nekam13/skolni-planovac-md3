import SwiftUI
import UniformTypeIdentifiers

/// Nastavení: vzhled, jazyk, země a oblast, školní rok, docházka a data.
struct SettingsView: View {
    @EnvironmentObject private var store: AppStore

    @State private var showExporter = false
    @State private var showImporter = false
    @State private var confirmClearDemo = false

    private var appVersion: String {
        let version = Bundle.main.infoDictionary?["CFBundleShortVersionString"] as? String ?? "1.0.8"
        let build = Bundle.main.infoDictionary?["CFBundleVersion"] as? String ?? "8"
        return "\(version) (\(build))"
    }

    var body: some View {
        NavigationStack {
            Form {
                appearanceSection
                regionSection
                schoolYearSection
                attendanceSection
                dataSection
                aboutSection
            }
            .navigationTitle(L10n.t("settings.title"))
            .fileExporter(
                isPresented: $showExporter,
                document: BackupDocument(text: store.exportBackup()),
                contentType: .json,
                defaultFilename: "skolnicek-zaloha"
            ) { _ in }
            .fileImporter(
                isPresented: $showImporter,
                allowedContentTypes: [.json]
            ) { result in
                importBackup(result)
            }
            .alert(L10n.t("settings.demoClear"), isPresented: $confirmClearDemo) {
                Button(L10n.t("common.cancel"), role: .cancel) {}
                Button(L10n.t("common.delete"), role: .destructive) {
                    store.clearDemoData()
                }
            }
        }
    }

    private var appearanceSection: some View {
        Section {
            Picker(L10n.t("settings.theme"), selection: $store.theme) {
                ForEach(ThemeChoice.allCases) { choice in
                    Text(choice.label).tag(choice)
                }
            }
            Picker(L10n.t("settings.language"), selection: $store.language) {
                ForEach(AppLanguage.allCases) { language in
                    Text(language.label).tag(language)
                }
            }
            LabeledContent(L10n.t("settings.glass"), value: glassLabel)
            Text(L10n.t("settings.glassText"))
                .font(.caption)
                .foregroundStyle(.secondary)
        } header: {
            Text(L10n.t("settings.appearance"))
        } footer: {
            Text(L10n.t("settings.languageText"))
        }
    }

    private var glassLabel: String {
        if #available(iOS 26.0, *) {
            return L10n.t("common.done")
        }
        return L10n.t("settings.theme.system")
    }

    private var regionSection: some View {
        let country = HolidayCatalog.country(store.state.settings.country)
        return Section {
            Picker(L10n.t("settings.country"), selection: Binding(
                get: { country.id },
                set: { store.setCountry($0) }
            )) {
                ForEach(HolidayCatalog.countries) { item in
                    Text(item.label).tag(item.id)
                }
            }
            Picker(L10n.t("settings.regionField"), selection: Binding(
                get: { store.state.settings.region },
                set: { store.setRegion($0) }
            )) {
                Text(L10n.t("common.all")).tag("")
                ForEach(country.regions) { region in
                    Text(region.label).tag(region.id)
                }
            }
            Button {
                store.reloadHolidays()
                store.message = L10n.t("settings.saved")
            } label: {
                Label(L10n.t("settings.reload"), systemImage: "arrow.clockwise")
            }
            Text(L10n.t("settings.holidaysText"))
                .font(.caption)
                .foregroundStyle(.secondary)
        } header: {
            Text(L10n.t("settings.region"))
        } footer: {
            Text(holidayCountLabel)
        }
    }

    private var holidayCountLabel: String {
        let count = store.state.holidays.count
        return "\(count) \(L10n.plural("unit.day", count))"
    }

    private var schoolYearSection: some View {
        Section {
            DatePicker(
                L10n.t("settings.schoolYearEnd"),
                selection: Binding(
                    get: {
                        Day(iso: store.state.settings.schoolYearEnd)?.date ?? Date()
                    },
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
    }

    private var attendanceSection: some View {
        Section {
            Toggle(L10n.t("settings.attendanceToggle"), isOn: Binding(
                get: { store.state.settings.attendance.enabled },
                set: { store.setAttendanceEnabled($0) }
            ))
            if store.state.settings.attendance.enabled {
                Picker(L10n.t("settings.attendanceScope"), selection: Binding(
                    get: { store.state.settings.attendance.scope },
                    set: { scope in
                        store.state.settings.attendance.scope = scope
                        store.save()
                    }
                )) {
                    Text(L10n.t("period.semester1")).tag(AttendanceScope.semester)
                    Text(L10n.t("settings.schoolYear")).tag(AttendanceScope.schoolYear)
                }
            }
        } header: {
            Text(L10n.t("settings.attendance"))
        }
    }

    private var dataSection: some View {
        Section {
            Button {
                showExporter = true
            } label: {
                Label(L10n.t("settings.export"), systemImage: "square.and.arrow.up")
            }
            Button {
                showImporter = true
            } label: {
                Label(L10n.t("settings.import"), systemImage: "square.and.arrow.down")
            }
            if store.demoPresent {
                Button(role: .destructive) {
                    confirmClearDemo = true
                } label: {
                    Label(L10n.t("settings.demoClear"), systemImage: "trash")
                }
            } else {
                Button {
                    store.fillDemoData()
                } label: {
                    Label(L10n.t("settings.demoFill"), systemImage: "wand.and.stars")
                }
            }
            Button {
                store.onboardingDone = false
            } label: {
                Label(L10n.t("settings.onboarding"), systemImage: "sparkles")
            }
        } header: {
            Text(L10n.t("settings.data"))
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

    private func importBackup(_ result: Result<URL, Error>) {
        switch result {
        case let .success(url):
            let accessed = url.startAccessingSecurityScopedResource()
            defer {
                if accessed { url.stopAccessingSecurityScopedResource() }
            }
            guard let data = try? Data(contentsOf: url),
                  let text = String(data: data, encoding: .utf8) else {
                store.message = L10n.t("settings.importFailed")
                return
            }
            store.message = store.importBackup(text) ? L10n.t("settings.importDone") : L10n.t("settings.importFailed")
        case .failure:
            store.message = L10n.t("settings.importFailed")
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
