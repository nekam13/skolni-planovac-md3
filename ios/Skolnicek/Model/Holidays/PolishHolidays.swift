import Foundation

/// Polsko. Zdroj: ustawa z 18. 1. 1951 o dniach wolnych od pracy (Dz. U. 1951 nr 4 poz. 28).
/// Školní prázdniny (ferie zimowe) vyhlašuje každý rok ministerstvo školství pro
/// jednotlivá vojvodství, proto je aplikace zatím nepočítá – viz `TODO` níže.
struct PolishHolidays: HolidayProvider {

    let country = HolidayCatalog.country("PL")

    func publicHolidays(year: Int) -> [Holiday] {
        let easter = Easter.sunday(year: year)
        return [
            HolidayFactory.day("Nowy Rok", Day(year: year, month: 1, day: 1)),
            HolidayFactory.day("Święto Trzech Króli", Day(year: year, month: 1, day: 6)),
            HolidayFactory.day("Wielkanoc", easter),
            HolidayFactory.day("Poniedziałek Wielkanocny", easter.adding(days: 1)),
            HolidayFactory.day("Święto Pracy", Day(year: year, month: 5, day: 1)),
            HolidayFactory.day("Święto Konstytucji 3 Maja", Day(year: year, month: 5, day: 3)),
            HolidayFactory.day("Boże Ciało", easter.adding(days: 60)),
            HolidayFactory.day("Wniebowzięcie Najświętszej Maryi Panny", Day(year: year, month: 8, day: 15)),
            HolidayFactory.day("Wszystkich Świętych", Day(year: year, month: 11, day: 1)),
            HolidayFactory.day("Narodowe Święto Niepodległości", Day(year: year, month: 11, day: 11)),
            HolidayFactory.day("Boże Narodzenie", Day(year: year, month: 12, day: 25)),
            HolidayFactory.day("Drugi dzień Bożego Narodzenia", Day(year: year, month: 12, day: 26)),
        ]
    }

    /// TODO: doplnit termíny ferie zimowe a przerwa świąteczna z rozporządzenia
    /// ministra edukacji pro daný školní rok; data se každoročně mění.
    func schoolBreaks(schoolYearEnd: Day, regionId: String?, springTurnus: Int) -> [Holiday] {
        []
    }
}
