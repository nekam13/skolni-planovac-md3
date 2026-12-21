import Foundation

enum BackupValidation {
    case valid(AppState)
    case invalid([String])
}

/// JSON záloha a synchronizace. Formát je shodný s Androidem a webovým prototypem.
enum BackupCodec {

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
        if state.schedule.contains(where: { !(1...5).contains($0.weekday) || !(0...9).contains($0.slot) }) {
            errors.append(L10n.t("backup.scheduleInvalidSlot"))
        }
        if state.schedule.contains(where: { !subjectIds.contains($0.subjectId) }) {
            errors.append(L10n.t("backup.scheduleUnknownSubject"))
        }
        if state.schedule.contains(where: { !ClockTime.isValid($0.start) || !ClockTime.isValid($0.end) || $0.start >= $0.end }) {
            errors.append(L10n.t("backup.scheduleInvalidTime"))
        }
        if state.grades.contains(where: { !Grades.values.contains($0.value) }) {
            errors.append(L10n.t("backup.gradeInvalid"))
        }
        if state.grades.contains(where: { !(1...10).contains($0.weight) }) {
            errors.append(L10n.t("backup.gradeWeight"))
        }
        if state.grades.contains(where: { !subjectIds.contains($0.subjectId) }) {
            errors.append(L10n.t("backup.gradeUnknownSubject"))
        }
        if state.exams.contains(where: { !subjectIds.contains($0.subjectId) }) {
            errors.append(L10n.t("backup.examUnknownSubject"))
        }
        if state.homework.contains(where: { !subjectIds.contains($0.subjectId) }) {
            errors.append(L10n.t("backup.homeworkUnknownSubject"))
        }
        return errors
    }
}
