import Foundation

/// Školní akce (výlet, exkurze, kurz). Hodiny, které pokrývá, se do absence
/// nezapočítávají, ale výchozí rozvrh zůstává beze změny.
struct SchoolAction: Codable, Identifiable, Hashable {
    var id: String
    var name: String
    var from: String
    var to: String
    var fromSlot: Int? = nil
    var toSlot: Int? = nil
    var note: String = ""
    var schoolYear: String = ""

    var allDay: Bool { fromSlot == nil && toSlot == nil }

    func coversDay(_ day: Day) -> Bool {
        day.iso >= from && day.iso <= to
    }

    func covers(_ day: Day, slot: Int) -> Bool {
        guard coversDay(day) else { return false }
        guard let fromSlot, let toSlot else { return true }
        return slot >= fromSlot && slot <= toSlot
    }
}

enum SchoolActions {

    static func forDay(_ state: AppState, day: Day) -> [SchoolAction] {
        state.currentSchoolActions.filter { $0.coversDay(day) }
    }

    static func rangeLabel(_ action: SchoolAction) -> String {
        let from = Day(iso: action.from).map(ScheduleEngine.formattedDayMonthYear) ?? action.from
        let to = Day(iso: action.to).map(ScheduleEngine.formattedDayMonthYear) ?? action.to
        var parts = [action.from == action.to ? from : "\(from) – \(to)"]
        if let fromSlot = action.fromSlot, let toSlot = action.toSlot {
            parts.append(fromSlot == toSlot ? "H\(fromSlot)" : "H\(fromSlot)–H\(toSlot)")
        }
        return parts.joined(separator: " · ")
    }
}
