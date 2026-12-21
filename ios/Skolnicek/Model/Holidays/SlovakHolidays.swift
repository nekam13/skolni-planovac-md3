import Foundation

/// Slovensko. Zdroj: zákon č. 241/1993 Z. z. o štátnych sviatkoch, dňoch pracovného
/// pokoja a pamätných dňoch. Termíny jarných prázdnin určuje MŠVVaŠ SR každý rok
/// podľa krajov, proto se počítají stejnou turnusovou rotací jako v Česku.
struct SlovakHolidays: HolidayProvider {

    let country = HolidayCatalog.country("SK")

    static let turnusByRegion: [String: Int] = [
        "BA": 1, "TT": 1, "TN": 2, "NR": 2, "ZA": 3, "BB": 3, "PO": 4, "KE": 4,
    ]

    func publicHolidays(year: Int) -> [Holiday] {
        let easter = Easter.sunday(year: year)
        return [
            HolidayFactory.day("Deň vzniku Slovenskej republiky", Day(year: year, month: 1, day: 1)),
            HolidayFactory.day("Zjavenie Pána", Day(year: year, month: 1, day: 6)),
            HolidayFactory.day("Veľký piatok", easter.adding(days: -2)),
            HolidayFactory.day("Veľkonočný pondelok", easter.adding(days: 1)),
            HolidayFactory.day("Sviatok práce", Day(year: year, month: 5, day: 1)),
            HolidayFactory.day("Deň víťazstva nad fašizmom", Day(year: year, month: 5, day: 8)),
            HolidayFactory.day("Sviatok svätého Cyrila a Metoda", Day(year: year, month: 7, day: 5)),
            HolidayFactory.day("Výročie Slovenského národného povstania", Day(year: year, month: 8, day: 29)),
            HolidayFactory.day("Deň Ústavy Slovenskej republiky", Day(year: year, month: 9, day: 1)),
            HolidayFactory.day("Sedembolestná Panna Mária", Day(year: year, month: 9, day: 15)),
            HolidayFactory.day("Sviatok všetkých svätých", Day(year: year, month: 11, day: 1)),
            HolidayFactory.day("Deň boja za slobodu a demokraciu", Day(year: year, month: 11, day: 17)),
            HolidayFactory.day("Štedrý deň", Day(year: year, month: 12, day: 24)),
            HolidayFactory.day("Prvý sviatok vianočný", Day(year: year, month: 12, day: 25)),
            HolidayFactory.day("Druhý sviatok vianočný", Day(year: year, month: 12, day: 26)),
        ]
    }

    func schoolBreaks(schoolYearEnd: Day, regionId: String?, springTurnus: Int) -> [Holiday] {
        let year = schoolYearEnd.year
        let startYear = year - 1
        let easter = Easter.sunday(year: year)
        var result = [
            HolidayFactory.range("Jesenné prázdniny", Day(year: startYear, month: 10, day: 30), Day(year: startYear, month: 10, day: 31)),
            HolidayFactory.range("Vianočné prázdniny", Day(year: startYear, month: 12, day: 23), Day(year: year, month: 1, day: 7)),
            HolidayFactory.range("Polročné prázdniny", Day(year: year, month: 2, day: 2), Day(year: year, month: 2, day: 2)),
            HolidayFactory.range("Veľkonočné prázdniny", easter.adding(days: -3), easter.adding(days: 1)),
            HolidayFactory.range("Letné prázdniny", Day(year: year, month: 7, day: 1), Day(year: year, month: 8, day: 31)),
        ]
        if let region = country.regions.first(where: { $0.id == regionId }) {
            let turnus = (1...4).contains(springTurnus) ? springTurnus : (Self.turnusByRegion[region.id] ?? 1)
            let start = Day(year: year, month: 2, day: 16).adding(weeks: turnus - 1)
            result.append(
                HolidayFactory.range("Jarné prázdniny · \(region.label) · turnus \(turnus)", start, start.adding(days: 4))
            )
        }
        return result
    }
}
