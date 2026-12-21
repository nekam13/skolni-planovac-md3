import Foundation

/// Rakousko. Zdroj: Arbeitsruhegesetz (ARG) § 7 a zákony spolkových zemí.
/// Školní prázdniny se stanovují vyhláškou ministerstva školství pro každou
/// spolkovou zemi zvlášť, proto je aplikace zatím nepočítá – viz `TODO` níže.
struct AustrianHolidays: HolidayProvider {

    let country = HolidayCatalog.country("AT")

    func publicHolidays(year: Int) -> [Holiday] {
        let easter = Easter.sunday(year: year)
        return [
            HolidayFactory.day("Neujahr", Day(year: year, month: 1, day: 1)),
            HolidayFactory.day("Heilige Drei Könige", Day(year: year, month: 1, day: 6)),
            HolidayFactory.day("Ostermontag", easter.adding(days: 1)),
            HolidayFactory.day("Staatsfeiertag", Day(year: year, month: 5, day: 1)),
            HolidayFactory.day("Christi Himmelfahrt", easter.adding(days: 39)),
            HolidayFactory.day("Pfingstmontag", easter.adding(days: 50)),
            HolidayFactory.day("Fronleichnam", easter.adding(days: 60)),
            HolidayFactory.day("Mariä Himmelfahrt", Day(year: year, month: 8, day: 15)),
            HolidayFactory.day("Nationalfeiertag", Day(year: year, month: 10, day: 26)),
            HolidayFactory.day("Allerheiligen", Day(year: year, month: 11, day: 1)),
            HolidayFactory.day("Mariä Empfängnis", Day(year: year, month: 12, day: 8)),
            HolidayFactory.day("Christtag", Day(year: year, month: 12, day: 25)),
            HolidayFactory.day("Stefanitag", Day(year: year, month: 12, day: 26)),
        ]
    }

    /// TODO: doplnit semestrální, velikonoční a letní prázdniny podle vyhlášky
    /// ministerstva školství (BMBWF) pro jednotlivé spolkové země.
    func schoolBreaks(schoolYearEnd: Day, regionId: String?, springTurnus: Int) -> [Holiday] {
        []
    }
}
