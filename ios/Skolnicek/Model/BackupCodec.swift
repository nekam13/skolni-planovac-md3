import Foundation

enum BackupValidation {
    case valid(AppState)
    case invalid([String])
}

/// JSON záloha a synchronizace. Formát je shodný s Androidem a webovým prototypem.
enum BackupCodec {

    static let maxBytes = 20 * 1024 * 1024

    enum ReadError: Error {
        case tooLarge
        case invalidEncoding
    }

    /// Načte nejvýš `maxBytes`, aby příliš velký soubor neshodil aplikaci.
    static func readText(from url: URL, limit: Int = maxBytes) throws -> String {
        let handle = try FileHandle(forReadingFrom: url)
        defer { try? handle.close() }
        let data = try handle.read(upToCount: limit + 1) ?? Data()
        guard data.count <= limit else { throw ReadError.tooLarge }
        guard let text = String(data: data, encoding: .utf8) else { throw ReadError.invalidEncoding }
        return text
    }

    static func encoder(pretty: Bool) -> JSONEncoder {
        let encoder = JSONEncoder()
        encoder.outputFormatting = pretty ? [.prettyPrinted, .withoutEscapingSlashes] : [.withoutEscapingSlashes]
        return encoder
    }

    static func encode(_ state: AppState, pretty: Bool = true) -> String {
        guard let data = try? encoder(pretty: pretty).encode(state) else { return "{}" }
        return String(decoding: data, as: UTF8.self)
    }

    static func decode(_ text: String) throws -> AppState {
        var cleaned = text.trimmingCharacters(in: .whitespacesAndNewlines)
        if cleaned.hasPrefix("\u{FEFF}") { cleaned.removeFirst() }
        return try JSONDecoder().decode(AppState.self, from: Data(cleaned.utf8))
    }

    static func validate(_ text: String) -> BackupValidation {
        guard text.utf8.count <= maxBytes else {
            return .invalid([L10n.t("backup.tooLarge")])
        }
        do {
            let state = try decode(text)
            let errors = validateState(state)
            return errors.isEmpty ? .valid(state) : .invalid(errors)
        } catch {
            return .invalid([L10n.t("backup.invalidJson")])
        }
    }

    static func validateState(_ state: AppState) -> [String] {
        var errors: [String] = []
        if state.version != 1 { errors.append(L10n.t("backup.unsupportedVersion")) }
        let subjectIds = Set(state.subjects.map { $0.id })
        if state.subjects.contains(where: { $0.id.isEmpty || $0.name.isEmpty || $0.abbr.isEmpty }) {
            errors.append(L10n.t("backup.subjectMissingFields"))
        }
        if state.schedule.contains(where: { $0.id.isEmpty }) {
            errors.append(L10n.t("backup.scheduleMissingId"))
        }
        if state.schedule.contains(where: { !(1...5).contains($0.weekday) || !(0...9).contains($0.slot) }) {
            errors.append(L10n.t("backup.scheduleInvalidSlot"))
        }
        if state.schedule.contains(where: { !subjectIds.contains($0.subjectId) }) {
            errors.append(L10n.t("backup.scheduleUnknownSubject"))
        }
        if state.schedule.contains(where: { !ClockTime.isValid($0.start) || !ClockTime.isValid($0.end) || $0.start >= $0.end }) {
            errors.append(L10n.t("backup.scheduleInvalidTime"))
        }
        if state.grades.contains(where: { $0.id.isEmpty || !subjectIds.contains($0.subjectId) }) {
            errors.append(L10n.t("backup.gradeUnknownSubject"))
        }
        if state.grades.contains(where: { !Grades.values.contains($0.value) }) {
            errors.append(L10n.t("backup.gradeInvalid"))
        }
        if state.grades.contains(where: { !(1...10).contains($0.weight) }) {
            errors.append(L10n.t("backup.gradeWeight"))
        }
        if state.exams.contains(where: { $0.id.isEmpty || !subjectIds.contains($0.subjectId) }) {
            errors.append(L10n.t("backup.examUnknownSubject"))
        }
        if state.homework.contains(where: { $0.id.isEmpty || !subjectIds.contains($0.subjectId) }) {
            errors.append(L10n.t("backup.homeworkUnknownSubject"))
        }
        if state.attendance.contains(where: {
            $0.id.isEmpty || !subjectIds.contains($0.subjectId) || Day(iso: $0.date) == nil
        }) {
            errors.append(L10n.t("backup.attendanceInvalid"))
        }
        if state.activities.contains(where: {
            $0.id.isEmpty || $0.name.isEmpty || !(1...7).contains($0.weekday) ||
                !ClockTime.isValid($0.start) || !ClockTime.isValid($0.end) || $0.start >= $0.end ||
                (!$0.date.isEmpty && Day(iso: $0.date) == nil)
        }) {
            errors.append(L10n.t("backup.activityInvalid"))
        }
        if state.schoolActions.contains(where: { action in
            let name = action.name.trimmingCharacters(in: .whitespacesAndNewlines)
            return action.id.isEmpty || name.isEmpty || name.count > 80 || action.note.count > 200 ||
                Day(iso: action.from) == nil || Day(iso: action.to) == nil || action.from > action.to
        }) {
            errors.append(L10n.t("backup.schoolActionInvalid"))
        }
        if state.schoolActions.contains(where: { action in
            switch (action.fromSlot, action.toSlot) {
            case let (from?, to?):
                return !(0...9).contains(from) || !(0...9).contains(to) || from > to || action.from != action.to
            case (nil, nil):
                return false
            default:
                return true
            }
        }) {
            errors.append(L10n.t("backup.schoolActionInvalid"))
        }
        if state.holidays.contains(where: {
            $0.name.isEmpty || Day(iso: $0.from) == nil || Day(iso: $0.to) == nil || $0.from > $0.to
        }) {
            errors.append(L10n.t("backup.holidayInvalid"))
        }
        if duplicates(state.subjects.map(\.id)) ||
            duplicates(state.schedule.map(\.id)) ||
            duplicates(state.grades.map(\.id)) ||
            duplicates(state.exams.map(\.id)) ||
            duplicates(state.homework.map(\.id)) ||
            duplicates(state.attendance.map(\.id)) ||
            duplicates(state.activities.map(\.id)) ||
            duplicates(state.schoolActions.map(\.id)) ||
            duplicates(state.exceptions.map(\.date)) ||
            duplicates(state.settings.bells.map(\.slot)) {
            errors.append(L10n.t("backup.duplicateIds"))
        }
        return errors
    }

    private static func duplicates<T: Hashable>(_ values: [T]) -> Bool {
        Set(values).count != values.count
    }
}
