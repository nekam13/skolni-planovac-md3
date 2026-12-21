import Foundation

/// Kalendářní den bez času. Všechna data se ukládají jako ISO `yyyy-MM-dd`,
/// takže JSON zůstává shodný s Androidem i webovým prototypem.
struct Day: Hashable, Comparable, Codable, CustomStringConvertible {

    /// Časové pásmo země, pro kterou se počítají prázdniny a svátky.
    static var timeZone: TimeZone = TimeZone(identifier: "Europe/Prague") ?? .current

    static var calendar: Calendar {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        calendar.locale = Locale(identifier: "en_US_POSIX")
        return calendar
    }

    let date: Date

    init(date: Date) {
        self.date = Day.calendar.startOfDay(for: date)
    }

    init(year: Int, month: Int, day: Int) {
        var components = DateComponents()
        components.year = year
        components.month = month
        components.day = day
        let calendar = Day.calendar
        self.date = calendar.startOfDay(for: calendar.date(from: components) ?? Date())
    }

    init?(iso: String) {
        let parts = iso.split(separator: "-")
        guard parts.count == 3,
              let year = Int(parts[0]),
              let month = Int(parts[1]),
              let day = Int(parts[2]),
              (1...12).contains(month),
              (1...31).contains(day) else { return nil }
        let candidate = Day(year: year, month: month, day: day)
        guard candidate.year == year, candidate.month == month, candidate.dayOfMonth == day else { return nil }
        self = candidate
    }

    static var today: Day { Day(date: Date()) }

    var iso: String { description }

    var description: String {
        String(format: "%04d-%02d-%02d", year, month, dayOfMonth)
    }

    var components: DateComponents { Day.calendar.dateComponents([.year, .month, .day, .weekday], from: date) }
    var year: Int { components.year ?? 0 }
    var month: Int { components.month ?? 1 }
    var dayOfMonth: Int { components.day ?? 1 }

    /// 1 = pondělí, 7 = neděle.
    var weekday: Int {
        let raw = components.weekday ?? 2
        return raw == 1 ? 7 : raw - 1
    }

    var isWeekend: Bool { weekday > 5 }

    func adding(days: Int) -> Day {
        let calendar = Day.calendar
        return Day(date: calendar.date(byAdding: .day, value: days, to: date) ?? date)
    }

    func adding(weeks: Int) -> Day { adding(days: weeks * 7) }

    /// Pondělí daného týdne.
    var weekStart: Day { adding(days: -(weekday - 1)) }

    // ------------------------------------------------------------------ časy hodin

    /// `7:55`, `07:55` i `7.55` se čtou jako čas hodiny.
    static func clock(_ value: String) -> (hour: Int, minute: Int)? {
        let normalized = value.trimmingCharacters(in: .whitespaces).replacingOccurrences(of: ".", with: ":")
        let parts = normalized.split(separator: ":")
        guard parts.count == 2,
              let hour = Int(parts[0]),
              let minute = Int(parts[1]),
              (0...23).contains(hour),
              (0...59).contains(minute) else { return nil }
        return (hour, minute)
    }

    static func isClock(_ value: String) -> Bool { clock(value) != nil }

    /// Čas jako `Date` v dnešním dni, aby ho mohl zobrazit `DatePicker`.
    static func time(_ value: String, on day: Day = .today) -> Date? {
        guard let parts = clock(value) else { return nil }
        var components = DateComponents()
        components.year = day.year
        components.month = day.month
        components.day = day.dayOfMonth
        components.hour = parts.hour
        components.minute = parts.minute
        return Day.calendar.date(from: components)
    }

    /// Naopak `HH:mm` pro uložení do modelu.
    static func clockString(_ date: Date) -> String {
        let components = Day.calendar.dateComponents([.hour, .minute], from: date)
        return String(format: "%02d:%02d", components.hour ?? 0, components.minute ?? 0)
    }

    static func < (lhs: Day, rhs: Day) -> Bool { lhs.date < rhs.date }

    func encode(to encoder: Encoder) throws {
        var container = encoder.singleValueContainer()
        try container.encode(iso)
    }

    init(from decoder: Decoder) throws {
        let container = try decoder.singleValueContainer()
        let text = try container.decode(String.self)
        guard let day = Day(iso: text) else {
            throw DecodingError.dataCorruptedError(in: container, debugDescription: "Neplatné datum \(text)")
        }
        self = day
    }
}

/// Hodiny a minuty z textu `HH:mm`.
enum ClockTime {
    static func minutes(_ value: String) -> Int {
        let parts = value.split(separator: ":")
        guard parts.count == 2,
              let hours = Int(parts[0]),
              let minutes = Int(parts[1]) else { return Int.max }
        return hours * 60 + minutes
    }

    static func isValid(_ value: String) -> Bool {
        let parts = value.split(separator: ":")
        guard parts.count == 2,
              let hours = Int(parts[0]),
              let minutes = Int(parts[1]) else { return false }
        return (0...23).contains(hours) && (0...59).contains(minutes)
    }
}
