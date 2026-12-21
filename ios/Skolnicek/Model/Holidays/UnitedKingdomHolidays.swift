import Foundation

/// Velká Británie. Zdroj: gov.uk – bank holidays (England, Wales, Scotland,
/// Northern Ireland). Školní prázdniny určují místní úřady, proto je aplikace
/// nepočítá – viz `TODO` níže.
struct UnitedKingdomHolidays: HolidayProvider {

    let country = HolidayCatalog.country("UK")

    func publicHolidays(year: Int) -> [Holiday] {
        let easter = Easter.sunday(year: year)
        var result = [
            HolidayFactory.day("New Year's Day", substitute(Day(year: year, month: 1, day: 1))),
            HolidayFactory.day("Good Friday", easter.adding(days: -2)),
            HolidayFactory.day("Easter Monday", easter.adding(days: 1)),
            HolidayFactory.day("Early May bank holiday", HolidayFactory.nthMonday(year: year, month: 5, n: 1)),
            HolidayFactory.day("Spring bank holiday", HolidayFactory.lastMonday(year: year, month: 5)),
            HolidayFactory.day("Summer bank holiday", HolidayFactory.lastMonday(year: year, month: 8)),
            HolidayFactory.day("Christmas Day", substitute(Day(year: year, month: 12, day: 25))),
            HolidayFactory.day("Boxing Day", substitute(Day(year: year, month: 12, day: 26))),
        ]
        return result
    }

    /// Skotsko a Severní Irsko mají navíc vlastní bank holidays.
    func regionalHolidays(year: Int, regionId: String?) -> [Holiday] {
        switch regionId {
        case "UK-SCT":
            return [
                HolidayFactory.day("2nd January", substitute(Day(year: year, month: 1, day: 2))),
                HolidayFactory.day("St Andrew's Day", substitute(Day(year: year, month: 11, day: 30))),
            ]
        case "UK-NIR":
            return [
                HolidayFactory.day("St Patrick's Day", substitute(Day(year: year, month: 3, day: 17))),
                HolidayFactory.day("Battle of the Boyne", substitute(Day(year: year, month: 7, day: 12))),
            ]
        default:
            return []
        }
    }

    /// Volno o víkendu se přesouvá na nejbližší pracovní den.
    private func substitute(_ date: Day) -> Day {
        switch date.weekday {
        case 6: return date.adding(days: 2)
        case 7: return date.adding(days: 1)
        default: return date
        }
    }

    /// TODO: doplnit školní prázdniny podle místních úřadů (England: term dates,
    /// Scotland: school holidays), termíny se každý rok mění.
    func schoolBreaks(schoolYearEnd: Day, regionId: String?, springTurnus: Int) -> [Holiday] {
        []
    }
}
