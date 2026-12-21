import Foundation

/// Země, pro kterou aplikace počítá svátky a školní volno.
struct Country: Identifiable, Hashable {
    struct Region: Identifiable, Hashable {
        let id: String
        let label: String
    }

    let id: String
    let label: String
    let timeZoneIdentifier: String
    let regions: [Region]

    var timeZone: TimeZone { TimeZone(identifier: timeZoneIdentifier) ?? .current }
}

/// Společné rozhraní pro výpočet svátků a prázdnin. Každá země má vlastní
/// implementaci, takže se data dají aktualizovat bez zásahu do zbytku aplikace.
protocol HolidayProvider {
    var country: Country { get }
    /// Státní svátky a dny pracovního klidu v kalendářním roce.
    func publicHolidays(year: Int) -> [Holiday]
    /// Školní volno pro školní rok končící `schoolYearEnd`. Prázdné pole znamená,
    /// že země nemá školní volno v datech (doplní se jen svátky).
    func schoolBreaks(schoolYearEnd: Day, regionId: String?, springTurnus: Int) -> [Holiday]
}

extension HolidayProvider {
    /// Svátky, které platí jen v některých regionech země (spolkové země, části UK).
    func regionalHolidays(year: Int, regionId: String?) -> [Holiday] { [] }
}

/// Databáze zemí a jejich providerů. Neznámá země spadne na Česko.
enum HolidayCatalog {

    static let source = "calendar"

    static let countries: [Country] = [
        Country(
            id: "CZ",
            label: "Česká republika",
            timeZoneIdentifier: "Europe/Prague",
            regions: [
                .init(id: "PHA", label: "Praha"),
                .init(id: "STC", label: "Středočeský kraj"),
                .init(id: "JHC", label: "Jihočeský kraj"),
                .init(id: "PLK", label: "Plzeňský kraj"),
                .init(id: "KVK", label: "Karlovarský kraj"),
                .init(id: "ULK", label: "Ústecký kraj"),
                .init(id: "LBK", label: "Liberecký kraj"),
                .init(id: "HKK", label: "Královéhradecký kraj"),
                .init(id: "PAK", label: "Pardubický kraj"),
                .init(id: "VYS", label: "Kraj Vysočina"),
                .init(id: "JHM", label: "Jihomoravský kraj"),
                .init(id: "OLK", label: "Olomoucký kraj"),
                .init(id: "ZLK", label: "Zlínský kraj"),
                .init(id: "MSK", label: "Moravskoslezský kraj"),
            ],
        ),
        Country(
            id: "SK",
            label: "Slovensko",
            timeZoneIdentifier: "Europe/Bratislava",
            regions: [
                .init(id: "BA", label: "Bratislavský kraj"),
                .init(id: "TT", label: "Trnavský kraj"),
                .init(id: "TN", label: "Trenčiansky kraj"),
                .init(id: "NR", label: "Nitriansky kraj"),
                .init(id: "ZA", label: "Žilinský kraj"),
                .init(id: "BB", label: "Banskobystrický kraj"),
                .init(id: "PO", label: "Prešovský kraj"),
                .init(id: "KE", label: "Košický kraj"),
            ],
        ),
        Country(
            id: "PL",
            label: "Polsko",
            timeZoneIdentifier: "Europe/Warsaw",
            regions: [
                .init(id: "PL-MZ", label: "Mazowieckie"),
                .init(id: "PL-MA", label: "Małopolskie"),
                .init(id: "PL-SL", label: "Śląskie"),
                .init(id: "PL-WP", label: "Wielkopolskie"),
                .init(id: "PL-DS", label: "Dolnośląskie"),
                .init(id: "PL-PM", label: "Pomorskie"),
            ],
        ),
        Country(
            id: "DE",
            label: "Německo",
            timeZoneIdentifier: "Europe/Berlin",
            regions: [
                .init(id: "BW", label: "Baden-Württemberg"),
                .init(id: "BY", label: "Bayern"),
                .init(id: "BE", label: "Berlin"),
                .init(id: "BB", label: "Brandenburg"),
                .init(id: "HB", label: "Bremen"),
                .init(id: "HH", label: "Hamburg"),
                .init(id: "HE", label: "Hessen"),
                .init(id: "MV", label: "Mecklenburg-Vorpommern"),
                .init(id: "NI", label: "Niedersachsen"),
                .init(id: "NW", label: "Nordrhein-Westfalen"),
                .init(id: "RP", label: "Rheinland-Pfalz"),
                .init(id: "SL", label: "Saarland"),
                .init(id: "SN", label: "Sachsen"),
                .init(id: "ST", label: "Sachsen-Anhalt"),
                .init(id: "SH", label: "Schleswig-Holstein"),
                .init(id: "TH", label: "Thüringen"),
            ],
        ),
        Country(
            id: "AT",
            label: "Rakousko",
            timeZoneIdentifier: "Europe/Vienna",
            regions: [
                .init(id: "AT-1", label: "Burgenland"),
                .init(id: "AT-2", label: "Kärnten"),
                .init(id: "AT-3", label: "Niederösterreich"),
                .init(id: "AT-4", label: "Oberösterreich"),
                .init(id: "AT-5", label: "Salzburg"),
                .init(id: "AT-6", label: "Steiermark"),
                .init(id: "AT-7", label: "Tirol"),
                .init(id: "AT-8", label: "Vorarlberg"),
                .init(id: "AT-9", label: "Wien"),
            ],
        ),
        Country(
            id: "US",
            label: "Spojené státy",
            timeZoneIdentifier: "America/New_York",
            regions: [
                .init(id: "US-NY", label: "New York"),
                .init(id: "US-CA", label: "California"),
                .init(id: "US-IL", label: "Illinois"),
                .init(id: "US-TX", label: "Texas"),
                .init(id: "US-FL", label: "Florida"),
                .init(id: "US-WA", label: "Washington"),
            ],
        ),
        Country(
            id: "UK",
            label: "Velká Británie",
            timeZoneIdentifier: "Europe/London",
            regions: [
                .init(id: "UK-ENG", label: "England"),
                .init(id: "UK-WLS", label: "Wales"),
                .init(id: "UK-SCT", label: "Scotland"),
                .init(id: "UK-NIR", label: "Northern Ireland"),
            ],
        ),
    ]

    static var defaultCountry: Country { countries[0] }

    static func country(_ id: String?) -> Country {
        countries.first { $0.id == id } ?? defaultCountry
    }

    static func provider(_ id: String?) -> HolidayProvider {
        switch country(id).id {
        case "SK": return SlovakHolidays()
        case "PL": return PolishHolidays()
        case "DE": return GermanHolidays()
        case "AT": return AustrianHolidays()
        case "US": return UnitedStatesHolidays()
        case "UK": return UnitedKingdomHolidays()
        default: return CzechHolidays()
        }
    }

    /// Všechny svátky a prázdniny školního roku končícího `schoolYearEnd`.
    static func holidays(
        schoolYearEnd: Day,
        countryId: String?,
        regionId: String?,
        springTurnus: Int = 0
    ) -> [Holiday] {
        let provider = provider(countryId)
        let startYear = schoolYearEnd.year - 1
        let endYear = schoolYearEnd.year
        let from = Day(year: startYear, month: 9, day: 1)
        let to = Day(year: endYear, month: 8, day: 31)
        let all = provider.publicHolidays(year: startYear)
            + provider.publicHolidays(year: endYear)
            + provider.regionalHolidays(year: startYear, regionId: regionId)
            + provider.regionalHolidays(year: endYear, regionId: regionId)
            + provider.schoolBreaks(
                schoolYearEnd: schoolYearEnd,
                regionId: regionId,
                springTurnus: springTurnus
            )
        var seen = Set<String>()
        return all
            .filter { holiday in
                guard let start = Day(iso: holiday.from), let finish = Day(iso: holiday.to) else { return false }
                return finish >= from && start <= to
            }
            .filter { seen.insert($0.id).inserted }
            .sorted { ($0.from, $0.to, $0.name) < ($1.from, $1.to, $1.name) }
    }
}

/// Výpočet Velikonoc (gregoriánský kalendář, algoritmus Anonymous Gregorian).
enum Easter {

    static func sunday(year: Int) -> Day {
        let a = year % 19
        let b = year / 100
        let c = year % 100
        let d = b / 4
        let e = b % 4
        let f = (b + 8) / 25
        let g = (b - f + 1) / 3
        let h = (19 * a + b - d - g + 15) % 30
        let i = c / 4
        let k = c % 4
        let l = (32 + 2 * e + 2 * i - h - k) % 7
        let m = (a + 11 * h + 22 * l) / 451
        let month = (h + l - 7 * m + 114) / 31
        let day = ((h + l - 7 * m + 114) % 31) + 1
        return Day(year: year, month: month, day: day)
    }
}

enum HolidayFactory {

    static func day(_ name: String, _ date: Day, source: String = HolidayCatalog.source) -> Holiday {
        Holiday(name: name, from: date.iso, to: date.iso, source: source)
    }

    static func range(_ name: String, _ from: Day, _ to: Day, source: String = HolidayCatalog.source) -> Holiday {
        Holiday(name: name, from: from.iso, to: to.iso, source: source)
    }

    /// N-té pondělí v měsíci (např. Martin Luther King Day, Memorial Day).
    static func nthMonday(year: Int, month: Int, n: Int) -> Day {
        var date = Day(year: year, month: month, day: 1)
        while date.weekday != 1 { date = date.adding(days: 1) }
        return date.adding(weeks: n - 1)
    }

    /// Poslední pondělí v měsíci (Memorial Day, Labor Day má vlastní pravidlo).
    static func lastMonday(year: Int, month: Int) -> Day {
        var date = Day(year: year, month: month, day: 28)
        while date.adding(days: 1).month == month { date = date.adding(days: 1) }
        while date.weekday != 1 { date = date.adding(days: -1) }
        return date
    }

    /// Pondělí v týdnu, který obsahuje zadaný den.
    static func monday(of date: Day) -> Day { date.weekStart }
}
