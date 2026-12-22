import Foundation

/// Synchronizace přes soubor JSON, stejně jako na Androidu: aplikace si pamatuje
/// bezpečnostní záložku na vybraný soubor a při každé změně do něj zapíše data.
/// Konflikt rozhoduje `updatedAt`, takže vyhrává novější záloha.
@MainActor
final class SyncManager: ObservableObject {

    enum Status: Equatable {
        case off
        case idle
        case busy
        case failed(String)
    }

    @Published private(set) var status: Status = .off
    @Published private(set) var fileName: String?
    @Published private(set) var lastSyncAt: Date?

    private let defaults = UserDefaults.standard
    private var bookmark: Data?
    private var pushTask: Task<Void, Never>?

    private var localText: @MainActor () -> String = { "" }
    private var localUpdatedAt: @MainActor () -> String = { "" }
    private var applyRemote: @MainActor (String) -> Bool = { _ in false }

    private enum Keys {
        static let bookmark = "skolnicek.sync.bookmark"
        static let name = "skolnicek.sync.name"
        static let lastSync = "skolnicek.sync.last"
    }

    init() {
        bookmark = defaults.data(forKey: Keys.bookmark)
        fileName = defaults.string(forKey: Keys.name)
        if let stamp = defaults.object(forKey: Keys.lastSync) as? Date {
            lastSyncAt = stamp
        }
        status = bookmark == nil ? .off : .idle
    }

    var isOn: Bool { bookmark != nil }

    /// Propojí správce s úložištěm, aby nemusel znát `AppStore`.
    func attach(
        localText: @escaping @MainActor () -> String,
        localUpdatedAt: @escaping @MainActor () -> String,
        applyRemote: @escaping @MainActor (String) -> Bool
    ) {
        self.localText = localText
        self.localUpdatedAt = localUpdatedAt
        self.applyRemote = applyRemote
    }

    func choose(_ url: URL) {
        do {
            let accessing = url.startAccessingSecurityScopedResource()
            defer {
                if accessing { url.stopAccessingSecurityScopedResource() }
            }
            bookmark = try url.bookmarkData()
            fileName = url.lastPathComponent
            defaults.set(bookmark, forKey: Keys.bookmark)
            defaults.set(fileName, forKey: Keys.name)
            status = .idle
            Task { await syncNow() }
        } catch {
            status = .failed(L10n.t("settings.syncFailed"))
        }
    }

    func disable() {
        pushTask?.cancel()
        pushTask = nil
        bookmark = nil
        fileName = nil
        lastSyncAt = nil
        defaults.removeObject(forKey: Keys.bookmark)
        defaults.removeObject(forKey: Keys.name)
        defaults.removeObject(forKey: Keys.lastSync)
        status = .off
    }

    /// Volá se po každém uložení; zápis se slije do jednoho za 1,2 s.
    func schedulePush() {
        guard isOn else { return }
        pushTask?.cancel()
        pushTask = Task { [weak self] in
            try? await Task.sleep(nanoseconds: 1_200_000_000)
            guard !Task.isCancelled else { return }
            await self?.push()
        }
    }

    func syncNow() async {
        guard isOn else { return }
        status = .busy
        defer { status = isOn ? .idle : .off }
        guard let url = resolvedURL() else {
            status = .failed(L10n.t("settings.syncFailed"))
            return
        }
        let accessing = url.startAccessingSecurityScopedResource()
        defer {
            if accessing { url.stopAccessingSecurityScopedResource() }
        }
        guard FileManager.default.fileExists(atPath: url.path) else {
            await push()
            return
        }
        let remote: String
        do {
            remote = try BackupCodec.readText(from: url, limit: BackupCodec.maxBytes)
        } catch BackupCodec.ReadError.tooLarge {
            status = .failed(L10n.t("backup.tooLarge"))
            return
        } catch {
            status = .failed(L10n.t("settings.syncFailed"))
            return
        }
        if remote.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            await push()
            return
        }
        if remoteUpdatedAt(remote) > localUpdatedAt() {
            if applyRemote(remote) {
                touch()
            } else {
                status = .failed(L10n.t("settings.syncFailed"))
            }
        } else {
            await push()
        }
    }

    private func push() async {
        guard isOn else { return }
        guard let url = resolvedURL() else {
            status = .failed(L10n.t("settings.syncFailed"))
            return
        }
        let accessing = url.startAccessingSecurityScopedResource()
        defer {
            if accessing { url.stopAccessingSecurityScopedResource() }
        }
        do {
            try localText().write(to: url, atomically: true, encoding: .utf8)
            touch()
        } catch {
            status = .failed(L10n.t("settings.syncFailed"))
        }
    }

    private func touch() {
        lastSyncAt = Date()
        defaults.set(lastSyncAt, forKey: Keys.lastSync)
    }

    private func resolvedURL() -> URL? {
        guard let bookmark else { return nil }
        var stale = false
        guard let url = try? URL(
            resolvingBookmarkData: bookmark,
            options: [],
            relativeTo: nil,
            bookmarkDataIsStale: &stale
        ) else { return nil }
        if stale, let refreshed = try? url.bookmarkData() {
            self.bookmark = refreshed
            defaults.set(refreshed, forKey: Keys.bookmark)
        }
        return url
    }

    /// `updatedAt` je ISO 8601, takže ho jde porovnávat jako text.
    private func remoteUpdatedAt(_ text: String) -> String {
        guard let data = text.data(using: .utf8),
              let object = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return "" }
        return object["updatedAt"] as? String ?? ""
    }
}
