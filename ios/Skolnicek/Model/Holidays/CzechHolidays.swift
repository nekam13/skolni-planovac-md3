import Foundation

/// Česká republika. Zdroj: zákon č. 245/2000 Sb. (státní svátky) a vyhláška
/// č. 217/2019 Sb. (termíny jarních prázdnin podle krajů).
struct CzechHolidays: HolidayProvider {

    let country = HolidayCatalog.country("CZ")

    /// Kraj a turnus jarních prázdnin. Turnus je pořadí týdne v roce 2026
    /// a v dalších letech se cyklicky posouvá.
    static let turnusByRegion: [String: Int] = [
        "PHA": 3, "STC": 6, "JHC": 2, "PLK": 5, "KVK": 4, "ULK": 1, "LBK": 6,
        "HKK": 5, "PAK": 2, "VYS": 6, "JHM": 3, "OLK": 1, "ZLK": 5, "MSK": 2,
    ]

    func publicHolidays(year: Int) -> [Holiday] {
        let easter = Easter.sunday(year: year)
        return [
            HolidayFactory.day("Den obnovy samostatného českého státu", Day(year: year, month: 1, day: 1)),
            HolidayFactory.day("Velký pátek", easter.adding(days: -2)),
            HolidayFactory.day("Velikonoční pondělí", easter.adding(days: 1)),
            HolidayFactory.day("Svátek práce", Day(year: year, month: 5, day: 1)),
            HolidayFactory.day("Den vítězství", Day(year: year, month: 5, day: 8)),
            HolidayFactory.day("Den slovanských věrozvěstů Cyrila a Metoděje", Day(year: year, month: 7, day: 5)),
            HolidayFactory.day("Den upálení mistra Jana Husa", Day(year: year, month: 7, day: 6)),
            HolidayFactory.day("Den české státnosti", Day(year: year, month: 9, day: 28)),
            HolidayFactory.day("Den vzniku samostatného československého státu", Day(year: year, month: 10, day: 28)),
            HolidayFactory.day("Den boje za svobodu a demokracii", Day(year: year, month: 11, day: 17)),
            HolidayFactory.day("Štědrý den", Day(year: year, month: 12, day: 24)),
            HolidayFactory.day("1. svátek vánoční", Day(year: year, month: 12, day: 25)),
            HolidayFactory.day("2. svátek vánoční", Day(year: year, month: 12, day: 26)),
        ]
    }

    /// Pořadí turnusů po týdnech; každý rok se cyklicky posune.
    static func springOrder(year: Int) -> [Int] {
        let delta = year - 2026
        return (0..<6).map { index in
            let shifted = ((index - delta) % 6 + 6) % 6
            return shifted + 1
        }
    }

    static func springBreak(year: Int, turnus: Int) -> (from: Day, to: Day) {
        var firstMonday = Day(year: year, month: 2, day: 1)
        while firstMonday.weekday != 1 { firstMonday = firstMonday.adding(days: 1) }
        let week = springOrder(year: year).firstIndex(of: turnus) ?? 0
        let start = firstMonday.adding(weeks: week)
        return (start, start.adding(days: 6))
    }

    func schoolBreaks(schoolYearEnd: Day, regionId: String?, springTurnus: Int) -> [Holiday] {
        let year = schoolYearEnd.year
        let startYear = year - 1
        let easter = Easter.sunday(year: year)
        var result = [
            HolidayFactory.range("Podzimní prázdniny", Day(year: startYear, month: 10, day: 29), Day(year: startYear, month: 10, day: 30)),
            HolidayFactory.range("Vánoční prázdniny", Day(year: startYear, month: 12, day: 23), Day(year: year, month: 1, day: 2)),
            HolidayFactory.range("Pololetní prázdniny", halfYearBreak(year: year), halfYearBreak(year: year)),
            HolidayFactory.range("Velikonoční prázdniny", easter.adding(days: -3), easter.adding(days: -2)),
            HolidayFactory.range("Letní prázdniny", Day(year: year, month: 7, day: 1), Day(year: year, month: 8, day: 31)),
        ]
        if let region = country.regions.first(where: { $0.id == regionId }) {
            let turnus = (1...6).contains(springTurnus) ? springTurnus : (Self.turnusByRegion[region.id] ?? 1)
            let range = Self.springBreak(year: year, turnus: turnus)
            result.append(HolidayFactory.range("Jarní prázdniny · \(region.label) · turnus \(turnus)", range.from, range.to))
        }
        return result
    }

    private func halfYearBreak(year: Int) -> Day {
        var date = Day(year: year, month: 1, day: 29)
        while date.weekday != 5 { date = date.adding(days: 1) }
        return date
    }
}
