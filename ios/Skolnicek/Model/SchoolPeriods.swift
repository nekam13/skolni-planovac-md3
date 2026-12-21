import Foundation

/// Výpočty školního roku a pololetí. Všechna data jsou uložená jako ISO datum.
enum SchoolPeriods {

    private static let yearPattern = try! NSRegularExpression(pattern: "^\\d{4}/\\d{4}$")

    static func normalize(settings: AppSettings, today: Day = .today) -> AppSettings {
        var normalized = settings
        let end = Day(iso: settings.schoolYearEnd) ?? schoolYearEnd(today: today)
        normalized.schoolYearEnd = end.iso
        normalized.schoolYear = isYear(settings.schoolYear) ? settings.schoolYear : schoolYearFor(end: end)
        normalized.semester = min(max(settings.semester, 1), 2)
        normalized.semesterBreak = Day(iso: settings.semesterBreak).map { $0.iso }
            ?? semesterBreakFor(end: end).iso
        return normalized
    }

    static func isYear(_ value: String) -> Bool {
        let range = NSRange(value.startIndex..<value.endIndex, in: value)
        return yearPattern.firstMatch(in: value, range: range) != nil
    }

    static func periodId(settings: AppSettings) -> String {
        let normalized = normalize(settings: settings)
        return periodId(schoolYear: normalized.schoolYear, semester: normalized.semester)
    }

    static func periodId(schoolYear: String, semester: Int) -> String {
        "\(schoolYear)-\(min(max(semester, 1), 2))"
    }

    static func label(settings: AppSettings) -> String {
        let normalized = normalize(settings: settings)
        return "\(normalized.schoolYear) · \(semesterLabel(normalized.semester))"
    }

    static func semesterLabel(_ semester: Int) -> String {
        L10n.t(min(max(semester, 1), 2) == 1 ? "period.semester1" : "period.semester2")
    }

    static func schoolYearFor(end: Day) -> String {
        "\(end.year - 1)/\(end.year)"
    }

    static func semesterFor(end: Day, today: Day = .today) -> Int {
        today > semesterBreakFor(end: end) ? 2 : 1
    }

    static func semesterBreakFor(end: Day) -> Day {
        Day(year: end.year, month: 1, day: 31)
    }

    static func nextSchoolYearEnd(end: Day) -> Day {
        Day(year: end.year + 1, month: 6, day: 30)
    }

    static func schoolYearEnd(today: Day) -> Day {
        let year = today.year + (today.month >= 7 ? 1 : 0)
        return Day(year: year, month: 6, day: 30)
    }

    /// Rozsah školního roku: 1. 9. až konec roku.
    static func schoolYearRange(settings: AppSettings) -> (from: Day, to: Day) {
        let normalized = normalize(settings: settings)
        let end = Day(iso: normalized.schoolYearEnd) ?? .today
        return (Day(year: end.year - 1, month: 9, day: 1), end)
    }

    /// Rozsah aktuálního pololetí.
    static func semesterRange(settings: AppSettings) -> (from: Day, to: Day) {
        let normalized = normalize(settings: settings)
        let range = schoolYearRange(settings: normalized)
        let breakDate = Day(iso: normalized.semesterBreak)
            ?? semesterBreakFor(end: Day(iso: normalized.schoolYearEnd) ?? .today)
        if normalized.semester == 1 {
            return (range.from, breakDate < range.to ? breakDate : range.to)
        }
        let secondStart = breakDate.adding(days: 1)
        return (secondStart > range.from ? secondStart : range.from, range.to)
    }

    static func range(settings: AppSettings, scope: AttendanceScope) -> (from: Day, to: Day) {
        switch scope {
        case .semester: return semesterRange(settings: settings)
        case .schoolYear: return schoolYearRange(settings: settings)
        }
    }
}
