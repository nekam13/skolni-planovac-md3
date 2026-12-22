import SwiftUI
import UniformTypeIdentifiers

/// Synchronizace přes soubor JSON a zálohy.
struct SyncSettingsView: View {
    @EnvironmentObject private var store: AppStore
    @ObservedObject var sync: SyncManager

    @State private var showSyncPicker = false
    @State private var showSyncCreator = false
    @State private var showExporter = false
    @State private var showImporter = false
    @State private var confirmClearDemo = false
    @State private var confirmDisableSync = false

    var body: some View {
        Form {
            Section {
                if sync.isOn {
                    LabeledContent(L10n.t("settings.syncFile"), value: sync.fileName ?? "")
                    LabeledContent(L10n.t("settings.syncStatus"), value: statusLabel)
                    Button {
                        Task { await sync.syncNow() }
                    } label: {
                        Label(L10n.t("settings.syncNow"), systemImage: "arrow.triangle.2.circlepath")
                    }
                    Button(role: .destructive) {
                        confirmDisableSync = true
                    } label: {
                        Label(L10n.t("settings.syncOff"), systemImage: "xmark.circle")
                    }
                } else {
                    Button {
                        showSyncPicker = true
                    } label: {
                        Label(L10n.t("settings.syncChoose"), systemImage: "folder")
                    }
                    Button {
                        showSyncCreator = true
                    } label: {
                        Label(L10n.t("settings.syncCreate"), systemImage: "doc.badge.plus")
                    }
                }
            } header: {
                Text(L10n.t("settings.sync"))
            } footer: {
                Text(L10n.t("settings.syncText"))
            }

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
            } header: {
                Text(L10n.t("settings.data"))
            }

            Section {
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
                Text(L10n.t("settings.demo"))
            }
        }
        .navigationTitle(L10n.t("settings.sync"))
        .fileImporter(isPresented: $showSyncPicker, allowedContentTypes: [.json]) { result in
            switch result {
            case let .success(url):
                Task { @MainActor in sync.choose(url) }
            case .failure:
                store.message = L10n.t("settings.importFailed")
            }
        }
        .fileExporter(
            isPresented: $showSyncCreator,
            document: BackupDocument(text: store.exportBackup()),
            contentType: .json,
            defaultFilename: "skolnicek-sync"
        ) { result in
            switch result {
            case let .success(url):
                Task { @MainActor in sync.choose(url) }
            case .failure:
                store.message = L10n.t("settings.exportFailed")
            }
        }
        .fileExporter(
            isPresented: $showExporter,
            document: BackupDocument(text: store.exportBackup()),
            contentType: .json,
            defaultFilename: "skolnicek-zaloha"
        ) { result in
            switch result {
            case .success:
                store.message = L10n.t("settings.exportDone")
            case .failure:
                store.message = L10n.t("settings.exportFailed")
            }
        }
        .fileImporter(isPresented: $showImporter, allowedContentTypes: [.json]) { result in
            importBackup(result)
        }
        .alert(L10n.t("settings.demoClear"), isPresented: $confirmClearDemo) {
            Button(L10n.t("common.cancel"), role: .cancel) {}
            Button(L10n.t("common.delete"), role: .destructive) {
                store.clearDemoData()
            }
        }
        .alert(L10n.t("settings.syncOff"), isPresented: $confirmDisableSync) {
            Button(L10n.t("common.cancel"), role: .cancel) {}
            Button(L10n.t("common.delete"), role: .destructive) {
                sync.disable()
            }
        } message: {
            Text(L10n.t("settings.syncOffText"))
        }
    }

    private var statusLabel: String {
        switch sync.status {
        case .off:
            return L10n.t("settings.syncNever")
        case .busy:
            return L10n.t("settings.syncRunning")
        case let .failed(text):
            return text
        case .idle:
            guard let date = sync.lastSyncAt else { return L10n.t("settings.syncNever") }
            return date.formatted(date: .abbreviated, time: .shortened)
        }
    }

    private func importBackup(_ result: Result<URL, Error>) {
        switch result {
        case let .success(url):
            let accessed = url.startAccessingSecurityScopedResource()
            defer {
                if accessed { url.stopAccessingSecurityScopedResource() }
            }
            do {
                let text = try BackupCodec.readText(from: url)
                switch BackupCodec.validate(text) {
                case let .valid(state):
                    store.message = store.importValidated(state)
                        ? L10n.t("settings.importDone")
                        : L10n.t("settings.importFailed")
                case let .invalid(errors):
                    store.message = errors.joined(separator: "\n")
                }
            } catch BackupCodec.ReadError.tooLarge {
                store.message = L10n.t("backup.tooLarge")
            } catch {
                store.message = L10n.t("settings.importFailed")
            }
        case .failure:
            store.message = L10n.t("settings.importFailed")
        }
    }
}
