import Foundation

/// Spojené státy. Zdroj: 5 U.S.C. § 6103 (federal holidays). Školní kalendář
/// určuje každý distrikt sám, proto ho aplikace nepočítá – viz `TODO` níže.
struct UnitedStatesHolidays: HolidayProvider {

    let country = HolidayCatalog.country("US")

    func publicHolidays(year: Int) -> [Holiday] {
        [
            HolidayFactory.day("New Year's Day", Day(year: year, month: 1, day: 1)),
            HolidayFactory.day("Martin Luther King Jr. Day", HolidayFactory.nthMonday(year: year, month: 1, n: 3)),
            HolidayFactory.day("Washington's Birthday", HolidayFactory.nthMonday(year: year, month: 2, n: 3)),
            HolidayFactory.day("Memorial Day", HolidayFactory.lastMonday(year: year, month: 5)),
            HolidayFactory.day("Juneteenth", Day(year: year, month: 6, day: 19)),
            HolidayFactory.day("Independence Day", Day(year: year, month: 7, day: 4)),
            HolidayFactory.day("Labor Day", HolidayFactory.nthMonday(year: year, month: 9, n: 1)),
            HolidayFactory.day("Columbus Day", HolidayFactory.nthMonday(year: year, month: 10, n: 2)),
            HolidayFactory.day("Veterans Day", Day(year: year, month: 11, day: 11)),
            HolidayFactory.day("Thanksgiving Day", HolidayFactory.nthMonday(year: year, month: 11, n: 4).adding(days: 3)),
            HolidayFactory.day("Christmas Day", Day(year: year, month: 12, day: 25)),
        ]
    }

    /// TODO: doplnit prázdniny podle konkrétního školního distriktu; federální
    /// vláda je nestanovuje a termíny se každý rok mění.
    func schoolBreaks(schoolYearEnd: Day, regionId: String?, springTurnus: Int) -> [Holiday] {
        []
    }
}
