import Foundation

/// Německo. Zdroj: Einigungsvertrag (3. 10.) a zákony jednotlivých spolkových zemí
/// o svátcích (Feiertagsgesetze). Školní prázdniny se v každé zemi stanovují jinak,
/// proto je aplikace zatím nepočítá – viz `TODO` níže.
struct GermanHolidays: HolidayProvider {

    let country = HolidayCatalog.country("DE")

    /// Svátky, které platí jen v některých spolkových zemích.
    static let regional: [String: Set<String>] = [
        "6.1.": ["BW", "BY", "ST"],
        "8.3.": ["BE", "MV"],
        "Fronleichnam": ["BW", "BY", "HE", "NW", "RP", "SL"],
        "15.8.": ["BY", "SL"],
        "20.9.": ["TH"],
        "31.10.": ["BB", "HB", "HH", "MV", "NI", "SN", "ST", "SH", "TH"],
        "1.11.": ["BW", "BY", "NW", "RP", "SL"],
        "Buß- und Bettag": ["SN"],
    ]

    func publicHolidays(year: Int) -> [Holiday] {
        let easter = Easter.sunday(year: year)
        return [
            HolidayFactory.day("Neujahr", Day(year: year, month: 1, day: 1)),
            HolidayFactory.day("Karfreitag", easter.adding(days: -2)),
            HolidayFactory.day("Ostermontag", easter.adding(days: 1)),
            HolidayFactory.day("Tag der Arbeit", Day(year: year, month: 5, day: 1)),
            HolidayFactory.day("Christi Himmelfahrt", easter.adding(days: 39)),
            HolidayFactory.day("Pfingstmontag", easter.adding(days: 50)),
            HolidayFactory.day("Tag der Deutschen Einheit", Day(year: year, month: 10, day: 3)),
            HolidayFactory.day("1. Weihnachtstag", Day(year: year, month: 12, day: 25)),
            HolidayFactory.day("2. Weihnachtstag", Day(year: year, month: 12, day: 26)),
        ]
    }

    /// Svátky, které platí jen v některých spolkových zemích.
    func regionalHolidays(year: Int, regionId: String?) -> [Holiday] {
        guard let regionId else { return [] }
        let easter = Easter.sunday(year: year)
        let candidates: [(String, Day, String)] = [
            ("Heilige Drei Könige", Day(year: year, month: 1, day: 6), "6.1."),
            ("Internationaler Frauentag", Day(year: year, month: 3, day: 8), "8.3."),
            ("Fronleichnam", easter.adding(days: 60), "Fronleichnam"),
            ("Mariä Himmelfahrt", Day(year: year, month: 8, day: 15), "15.8."),
            ("Weltkindertag", Day(year: year, month: 9, day: 20), "20.9."),
            ("Reformationstag", Day(year: year, month: 10, day: 31), "31.10."),
            ("Allerheiligen", Day(year: year, month: 11, day: 1), "1.11."),
            ("Buß- und Bettag", repentanceDay(year: year), "Buß- und Bettag"),
        ]
        return candidates
            .filter { Self.regional[$0.2]?.contains(regionId) == true }
            .map { HolidayFactory.day($0.0, $0.1) }
    }

    /// Buß- und Bettag: středa před 23. listopadem.
    private func repentanceDay(year: Int) -> Day {
        var date = Day(year: year, month: 11, day: 22)
        while date.weekday != 3 { date = date.adding(days: -1) }
        return date
    }

    /// TODO: doplnit letní, podzimní a vánoční prázdniny podle jednotlivých
    /// spolkových zemí (zdroj: KMK – Kultusministerkonferenz, ferienwiki.de).
    func schoolBreaks(schoolYearEnd: Day, regionId: String?, springTurnus: Int) -> [Holiday] {
        []
    }
}
