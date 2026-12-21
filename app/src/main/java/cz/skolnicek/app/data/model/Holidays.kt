package cz.skolnicek.app.data.model

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Země, pro kterou aplikace počítá svátky a školní volno.
 *
 * [timeZone] se používá pro výpočet „dneška“ a pro formátování dat, aby se
 * prázdniny počítaly ve správném pásmu i při cestování.
 */
data class Country(
    val id: String,
    val label: String,
    val labelRes: Int,
    val timeZone: String,
    val regions: List<CountryRegion>,
) {
    data class CountryRegion(
        val id: String,
        val label: String,
    )
}

/**
 * Společné rozhraní pro výpočet svátků a prázdnin. Každá země má vlastní
 * implementaci, takže data jde aktualizovat bez zásahu do zbytku aplikace.
 *
 * U každé země je v dokumentaci třídy uvedený zdroj dat. Kde se termíny
 * školního volna stanovují regionálně a každý rok jinak, vrací provider jen
 * státní svátky a v kódu je `TODO` s chybějícím zdrojem – data se nevymýšlejí.
 */
interface HolidayProvider {
    val country: Country

    /** Státní svátky a dny pracovního klidu v daném kalendářním roce. */
    fun publicHolidays(year: Int): List<Holiday>

    /** Svátky, které platí jen v některých regionech (spolkové země, části UK). */
    fun regionalHolidays(year: Int, regionId: String?): List<Holiday> = emptyList()

    /** Školní volno pro školní rok končící rokem [schoolYearEnd]. */
    fun schoolBreaks(schoolYearEnd: Int, regionId: String?, springTurnus: Int?): List<Holiday> = emptyList()
}

/**
 * Databáze zemí a jejich providerů. Neznámá země se chová jako Česko,
 * takže chybějící nebo neplatná hodnota v datech aplikaci neshodí.
 */
object HolidayCatalog {

    const val SOURCE = CzechCalendar.SOURCE

    val countries: List<Country> = listOf(
        Country(
            id = "CZ",
            labelRes = cz.skolnicek.app.R.string.zeme_cz,
            label = "Česká republika",
            timeZone = "Europe/Prague",
            regions = CzechCalendar.regions.map { Country.CountryRegion(it.id, it.label) },
        ),
        Country(
            id = "SK",
            labelRes = cz.skolnicek.app.R.string.zeme_sk,
            label = "Slovensko",
            timeZone = "Europe/Bratislava",
            regions = listOf(
                "BA" to "Bratislavský kraj",
                "TT" to "Trnavský kraj",
                "TN" to "Trenčiansky kraj",
                "NR" to "Nitriansky kraj",
                "ZA" to "Žilinský kraj",
                "BB" to "Banskobystrický kraj",
                "PO" to "Prešovský kraj",
                "KE" to "Košický kraj",
            ).map { Country.CountryRegion(it.first, it.second) },
        ),
        Country(
            id = "PL",
            labelRes = cz.skolnicek.app.R.string.zeme_pl,
            label = "Polsko",
            timeZone = "Europe/Warsaw",
            regions = listOf(
                "PL-MZ" to "Mazowieckie",
                "PL-MA" to "Małopolskie",
                "PL-SL" to "Śląskie",
                "PL-WP" to "Wielkopolskie",
                "PL-DS" to "Dolnośląskie",
                "PL-PM" to "Pomorskie",
            ).map { Country.CountryRegion(it.first, it.second) },
        ),
        Country(
            id = "DE",
            labelRes = cz.skolnicek.app.R.string.zeme_de,
            label = "Německo",
            timeZone = "Europe/Berlin",
            regions = listOf(
                "BW" to "Baden-Württemberg",
                "BY" to "Bayern",
                "BE" to "Berlin",
                "BB" to "Brandenburg",
                "HB" to "Bremen",
                "HH" to "Hamburg",
                "HE" to "Hessen",
                "MV" to "Mecklenburg-Vorpommern",
                "NI" to "Niedersachsen",
                "NW" to "Nordrhein-Westfalen",
                "RP" to "Rheinland-Pfalz",
                "SL" to "Saarland",
                "SN" to "Sachsen",
                "ST" to "Sachsen-Anhalt",
                "SH" to "Schleswig-Holstein",
                "TH" to "Thüringen",
            ).map { Country.CountryRegion(it.first, it.second) },
        ),
        Country(
            id = "AT",
            labelRes = cz.skolnicek.app.R.string.zeme_at,
            label = "Rakousko",
            timeZone = "Europe/Vienna",
            regions = listOf(
                "AT-1" to "Burgenland",
                "AT-2" to "Kärnten",
                "AT-3" to "Niederösterreich",
                "AT-4" to "Oberösterreich",
                "AT-5" to "Salzburg",
                "AT-6" to "Steiermark",
                "AT-7" to "Tirol",
                "AT-8" to "Vorarlberg",
                "AT-9" to "Wien",
            ).map { Country.CountryRegion(it.first, it.second) },
        ),
        Country(
            id = "US",
            labelRes = cz.skolnicek.app.R.string.zeme_us,
            label = "Spojené státy",
            timeZone = "America/New_York",
            regions = listOf(
                "US-NY" to "New York",
                "US-CA" to "California",
                "US-IL" to "Illinois",
                "US-TX" to "Texas",
                "US-FL" to "Florida",
                "US-WA" to "Washington",
            ).map { Country.CountryRegion(it.first, it.second) },
        ),
        Country(
            id = "UK",
            labelRes = cz.skolnicek.app.R.string.zeme_gb,
            label = "Velká Británie",
            timeZone = "Europe/London",
            regions = listOf(
                "UK-ENG" to "England",
                "UK-WLS" to "Wales",
                "UK-SCT" to "Scotland",
                "UK-NIR" to "Northern Ireland",
            ).map { Country.CountryRegion(it.first, it.second) },
        ),
    )

    val defaultCountry: Country = countries.first()

    fun country(id: String?): Country = countries.firstOrNull { it.id == id } ?: defaultCountry

    fun provider(id: String?): HolidayProvider = when (country(id).id) {
        "SK" -> SlovakHolidays()
        "PL" -> PolishHolidays()
        "DE" -> GermanHolidays()
        "AT" -> AustrianHolidays()
        "US" -> UnitedStatesHolidays()
        "UK" -> UnitedKingdomHolidays()
        else -> CzechHolidays()
    }

    fun regionLabel(countryId: String?, regionId: String?): String? =
        country(countryId).regions.firstOrNull { it.id == regionId }?.label

    fun region(countryId: String?, regionId: String?): Country.CountryRegion? =
        country(countryId).regions.firstOrNull { it.id == regionId }

    /**
     * Všechny svátky a prázdniny školního roku končícího [schoolYearEnd]
     * (od 1. 9. do 31. 8. následujícího roku).
     */
    fun holidaysForSchoolYear(
        schoolYearEnd: String,
        countryId: String?,
        regionId: String?,
        springTurnus: Int? = null,
    ): List<Holiday> {
        val end = runCatching { LocalDate.parse(schoolYearEnd) }.getOrNull() ?: return emptyList()
        val provider = provider(countryId)
        val from = LocalDate.of(end.year - 1, 9, 1)
        val to = LocalDate.of(end.year, 8, 31)
        return (
            provider.publicHolidays(end.year - 1) +
                provider.publicHolidays(end.year) +
                provider.regionalHolidays(end.year - 1, regionId) +
                provider.regionalHolidays(end.year, regionId) +
                provider.schoolBreaks(end.year, regionId, springTurnus)
            )
            .filter { holiday ->
                val start = runCatching { LocalDate.parse(holiday.from) }.getOrNull() ?: return@filter false
                val finish = runCatching { LocalDate.parse(holiday.to) }.getOrNull() ?: return@filter false
                !finish.isBefore(from) && !start.isAfter(to)
            }
            .distinctBy { "${it.name}|${it.from}|${it.to}" }
            .sortedWith(compareBy({ it.from }, { it.to }, { it.name }))
    }
}

/** Společné pomocné výpočty pro providery. */
internal object HolidayMath {

    fun day(name: String, date: LocalDate, source: String = HolidayCatalog.SOURCE): Holiday =
        Holiday(name, date.toString(), date.toString(), source)

    fun range(name: String, from: LocalDate, to: LocalDate, source: String = HolidayCatalog.SOURCE): Holiday =
        Holiday(name, from.toString(), to.toString(), source)

    /** N-té pondělí v měsíci (např. Martin Luther King Day). */
    fun nthMonday(year: Int, month: Int, n: Int): LocalDate {
        var date = LocalDate.of(year, month, 1)
        while (date.dayOfWeek != DayOfWeek.MONDAY) date = date.plusDays(1)
        return date.plusWeeks((n - 1).toLong())
    }

    /** Poslední pondělí v měsíci (Memorial Day, Spring bank holiday). */
    fun lastMonday(year: Int, month: Int): LocalDate {
        val last = LocalDate.of(year, month, 1).withDayOfMonth(LocalDate.of(year, month, 1).lengthOfMonth())
        var date = last
        while (date.dayOfWeek != DayOfWeek.MONDAY) date = date.minusDays(1)
        return date
    }

    /** Pondělí v týdnu, který obsahuje zadaný den. */
    fun mondayOf(date: LocalDate): LocalDate = date.minusDays((date.dayOfWeek.value - 1).toLong())
}

/**
 * Česká republika. Zdroj: zákon č. 245/2000 Sb. (státní svátky) a vyhláška
 * č. 217/2019 Sb. (termíny jarních prázdnin podle krajů). Provider pouze
 * deleguje na [CzechCalendar], aby výstup zůstal shodný s verzí 1.0.7.
 */
class CzechHolidays : HolidayProvider {

    override val country: Country = HolidayCatalog.country("CZ")

    override fun publicHolidays(year: Int): List<Holiday> = CzechCalendar.publicHolidays(year)

    override fun schoolBreaks(schoolYearEnd: Int, regionId: String?, springTurnus: Int?): List<Holiday> =
        CzechCalendar.schoolBreaks(schoolYearEnd, regionId, springTurnus)
}

/**
 * Slovensko. Zdroj: zákon č. 241/1993 Z. z. o štátnych sviatkoch a dňoch
 * pracovného pokoja. Termíny jarných prázdnin určuje MŠVVaŠ SR každý rok
 * podle krajů, proto se počítají turnusovou rotací jako v Česku.
 */
class SlovakHolidays : HolidayProvider {

    override val country: Country = HolidayCatalog.country("SK")

    override fun publicHolidays(year: Int): List<Holiday> {
        val easter = CzechCalendar.easterSunday(year)
        return listOf(
            HolidayMath.day("Deň vzniku Slovenskej republiky", LocalDate.of(year, 1, 1)),
            HolidayMath.day("Zjavenie Pána", LocalDate.of(year, 1, 6)),
            HolidayMath.day("Veľký piatok", easter.minusDays(2)),
            HolidayMath.day("Veľkonočný pondelok", easter.plusDays(1)),
            HolidayMath.day("Sviatok práce", LocalDate.of(year, 5, 1)),
            HolidayMath.day("Deň víťazstva nad fašizmom", LocalDate.of(year, 5, 8)),
            HolidayMath.day("Sviatok svätého Cyrila a Metoda", LocalDate.of(year, 7, 5)),
            HolidayMath.day("Výročie Slovenského národného povstania", LocalDate.of(year, 8, 29)),
            HolidayMath.day("Deň Ústavy Slovenskej republiky", LocalDate.of(year, 9, 1)),
            HolidayMath.day("Sedembolestná Panna Mária", LocalDate.of(year, 9, 15)),
            HolidayMath.day("Sviatok všetkých svätých", LocalDate.of(year, 11, 1)),
            HolidayMath.day("Deň boja za slobodu a demokraciu", LocalDate.of(year, 11, 17)),
            HolidayMath.day("Štedrý deň", LocalDate.of(year, 12, 24)),
            HolidayMath.day("Prvý sviatok vianočný", LocalDate.of(year, 12, 25)),
            HolidayMath.day("Druhý sviatok vianočný", LocalDate.of(year, 12, 26)),
        )
    }

    override fun schoolBreaks(schoolYearEnd: Int, regionId: String?, springTurnus: Int?): List<Holiday> {
        val year = schoolYearEnd
        val startYear = year - 1
        val easter = CzechCalendar.easterSunday(year)
        val result = mutableListOf(
            HolidayMath.range(
                "Jesenné prázdniny",
                LocalDate.of(startYear, 10, 30),
                LocalDate.of(startYear, 10, 31),
            ),
            HolidayMath.range(
                "Vianočné prázdniny",
                LocalDate.of(startYear, 12, 23),
                LocalDate.of(year, 1, 7),
            ),
            HolidayMath.day("Polročné prázdniny", LocalDate.of(year, 2, 2)),
            HolidayMath.range("Veľkonočné prázdniny", easter.minusDays(3), easter.plusDays(1)),
            HolidayMath.range(
                "Letné prázdniny",
                LocalDate.of(year, 7, 1),
                LocalDate.of(year, 8, 31),
            ),
        )
        val region = country.regions.firstOrNull { it.id == regionId }
        if (region != null) {
            val turnus = springTurnus?.takeIf { it in 1..4 }
                ?: when (region.id) {
                    "BA", "TT" -> 1
                    "TN", "NR" -> 2
                    "ZA", "BB" -> 3
                    else -> 4
                }
            val start = LocalDate.of(year, 2, 16).plusWeeks((turnus - 1).toLong())
            result += HolidayMath.range(
                "Jarné prázdniny · ${region.label} · turnus $turnus",
                start,
                start.plusDays(4),
            )
        }
        return result
    }
}

/**
 * Polsko. Zdroj: ustawa z 18. 1. 1951 o dniach wolnych od pracy
 * (Dz. U. 1951 nr 4 poz. 28).
 *
 * TODO: termíny ferie zimowe a przerwa świąteczna vyhlašuje každý rok
 * ministerstvo školství pro jednotlivá vojvodství – chybí zdroj, proto se
 * školní volno nepočítá a uživatel si ho může zadat ručně.
 */
class PolishHolidays : HolidayProvider {

    override val country: Country = HolidayCatalog.country("PL")

    override fun publicHolidays(year: Int): List<Holiday> {
        val easter = CzechCalendar.easterSunday(year)
        return listOf(
            HolidayMath.day("Nowy Rok", LocalDate.of(year, 1, 1)),
            HolidayMath.day("Święto Trzech Króli", LocalDate.of(year, 1, 6)),
            HolidayMath.day("Wielkanoc", easter),
            HolidayMath.day("Poniedziałek Wielkanocny", easter.plusDays(1)),
            HolidayMath.day("Święto Pracy", LocalDate.of(year, 5, 1)),
            HolidayMath.day("Święto Konstytucji 3 Maja", LocalDate.of(year, 5, 3)),
            HolidayMath.day("Boże Ciało", easter.plusDays(60)),
            HolidayMath.day("Wniebowzięcie Najświętszej Maryi Panny", LocalDate.of(year, 8, 15)),
            HolidayMath.day("Wszystkich Świętych", LocalDate.of(year, 11, 1)),
            HolidayMath.day("Narodowe Święto Niepodległości", LocalDate.of(year, 11, 11)),
            HolidayMath.day("Boże Narodzenie", LocalDate.of(year, 12, 25)),
            HolidayMath.day("Drugi dzień Bożego Narodzenia", LocalDate.of(year, 12, 26)),
        )
    }
}

/**
 * Německo. Zdroj: Einigungsvertrag (3. 10.) a zákony jednotlivých spolkových
 * zemí o svátcích (Feiertagsgesetze).
 *
 * TODO: letní, podzimní a vánoční prázdniny se v každé spolkové zemi stanovují
 * jinak (zdroj: Kultusministerkonferenz, ferienwiki.de) – chybí data, proto se
 * školní volno nepočítá.
 */
class GermanHolidays : HolidayProvider {

    override val country: Country = HolidayCatalog.country("DE")

    override fun publicHolidays(year: Int): List<Holiday> {
        val easter = CzechCalendar.easterSunday(year)
        return listOf(
            HolidayMath.day("Neujahr", LocalDate.of(year, 1, 1)),
            HolidayMath.day("Karfreitag", easter.minusDays(2)),
            HolidayMath.day("Ostermontag", easter.plusDays(1)),
            HolidayMath.day("Tag der Arbeit", LocalDate.of(year, 5, 1)),
            HolidayMath.day("Christi Himmelfahrt", easter.plusDays(39)),
            HolidayMath.day("Pfingstmontag", easter.plusDays(50)),
            HolidayMath.day("Tag der Deutschen Einheit", LocalDate.of(year, 10, 3)),
            HolidayMath.day("1. Weihnachtstag", LocalDate.of(year, 12, 25)),
            HolidayMath.day("2. Weihnachtstag", LocalDate.of(year, 12, 26)),
        )
    }

    override fun regionalHolidays(year: Int, regionId: String?): List<Holiday> {
        if (regionId.isNullOrBlank()) return emptyList()
        val easter = CzechCalendar.easterSunday(year)
        val candidates = listOf(
            Triple("Heilige Drei Könige", LocalDate.of(year, 1, 6), listOf("BW", "BY", "ST")),
            Triple("Internationaler Frauentag", LocalDate.of(year, 3, 8), listOf("BE", "MV")),
            Triple("Fronleichnam", easter.plusDays(60), listOf("BW", "BY", "HE", "NW", "RP", "SL")),
            Triple("Mariä Himmelfahrt", LocalDate.of(year, 8, 15), listOf("BY", "SL")),
            Triple("Weltkindertag", LocalDate.of(year, 9, 20), listOf("TH")),
            Triple("Reformationstag", LocalDate.of(year, 10, 31), listOf("BB", "HB", "HH", "MV", "NI", "SN", "ST", "SH", "TH")),
            Triple("Allerheiligen", LocalDate.of(year, 11, 1), listOf("BW", "BY", "NW", "RP", "SL")),
            Triple("Buß- und Bettag", repentanceDay(year), listOf("SN")),
        )
        return candidates
            .filter { regionId in it.third }
            .map { HolidayMath.day(it.first, it.second) }
    }

    /** Buß- und Bettag: středa před 23. listopadem. */
    private fun repentanceDay(year: Int): LocalDate {
        var date = LocalDate.of(year, 11, 22)
        while (date.dayOfWeek != DayOfWeek.WEDNESDAY) date = date.minusDays(1)
        return date
    }
}

/**
 * Rakousko. Zdroj: Arbeitsruhegesetz (ARG) § 7 a zákony spolkových zemí.
 *
 * TODO: semestrální, velikonoční a letní prázdniny stanovuje vyhláška
 * ministerstva školství (BMBWF) pro každou spolkovou zemi – chybí data.
 */
class AustrianHolidays : HolidayProvider {

    override val country: Country = HolidayCatalog.country("AT")

    override fun publicHolidays(year: Int): List<Holiday> {
        val easter = CzechCalendar.easterSunday(year)
        return listOf(
            HolidayMath.day("Neujahr", LocalDate.of(year, 1, 1)),
            HolidayMath.day("Heilige Drei Könige", LocalDate.of(year, 1, 6)),
            HolidayMath.day("Ostermontag", easter.plusDays(1)),
            HolidayMath.day("Staatsfeiertag", LocalDate.of(year, 5, 1)),
            HolidayMath.day("Christi Himmelfahrt", easter.plusDays(39)),
            HolidayMath.day("Pfingstmontag", easter.plusDays(50)),
            HolidayMath.day("Fronleichnam", easter.plusDays(60)),
            HolidayMath.day("Mariä Himmelfahrt", LocalDate.of(year, 8, 15)),
            HolidayMath.day("Nationalfeiertag", LocalDate.of(year, 10, 26)),
            HolidayMath.day("Allerheiligen", LocalDate.of(year, 11, 1)),
            HolidayMath.day("Mariä Empfängnis", LocalDate.of(year, 12, 8)),
            HolidayMath.day("Christtag", LocalDate.of(year, 12, 25)),
            HolidayMath.day("Stefanitag", LocalDate.of(year, 12, 26)),
        )
    }
}

/**
 * Spojené státy. Zdroj: 5 U.S.C. § 6103 (federal holidays).
 *
 * TODO: školní kalendář určuje každý distrikt sám, federální vláda ho
 * nestanovuje – chybí zdroj, proto se školní volno nepočítá.
 */
class UnitedStatesHolidays : HolidayProvider {

    override val country: Country = HolidayCatalog.country("US")

    override fun publicHolidays(year: Int): List<Holiday> = listOf(
        HolidayMath.day("New Year's Day", LocalDate.of(year, 1, 1)),
        HolidayMath.day("Martin Luther King Jr. Day", HolidayMath.nthMonday(year, 1, 3)),
        HolidayMath.day("Washington's Birthday", HolidayMath.nthMonday(year, 2, 3)),
        HolidayMath.day("Memorial Day", HolidayMath.lastMonday(year, 5)),
        HolidayMath.day("Juneteenth", LocalDate.of(year, 6, 19)),
        HolidayMath.day("Independence Day", LocalDate.of(year, 7, 4)),
        HolidayMath.day("Labor Day", HolidayMath.nthMonday(year, 9, 1)),
        HolidayMath.day("Columbus Day", HolidayMath.nthMonday(year, 10, 2)),
        HolidayMath.day("Veterans Day", LocalDate.of(year, 11, 11)),
        HolidayMath.day("Thanksgiving Day", HolidayMath.nthMonday(year, 11, 4).plusDays(3)),
        HolidayMath.day("Christmas Day", LocalDate.of(year, 12, 25)),
    )
}

/**
 * Velká Británie. Zdroj: gov.uk – bank holidays pro England, Wales, Scotland
 * a Northern Ireland. Volno o víkendu se přesouvá na nejbližší pracovní den.
 *
 * TODO: školní prázdniny určují místní úřady, termíny se každý rok mění –
 * chybí zdroj, proto se školní volno nepočítá.
 */
class UnitedKingdomHolidays : HolidayProvider {

    override val country: Country = HolidayCatalog.country("UK")

    override fun publicHolidays(year: Int): List<Holiday> {
        val easter = CzechCalendar.easterSunday(year)
        return listOf(
            HolidayMath.day("New Year's Day", substitute(LocalDate.of(year, 1, 1))),
            HolidayMath.day("Good Friday", easter.minusDays(2)),
            HolidayMath.day("Easter Monday", easter.plusDays(1)),
            HolidayMath.day("Early May bank holiday", HolidayMath.nthMonday(year, 5, 1)),
            HolidayMath.day("Spring bank holiday", HolidayMath.lastMonday(year, 5)),
            HolidayMath.day("Summer bank holiday", HolidayMath.lastMonday(year, 8)),
            HolidayMath.day("Christmas Day", substitute(LocalDate.of(year, 12, 25))),
            HolidayMath.day("Boxing Day", substitute(LocalDate.of(year, 12, 26))),
        )
    }

    override fun regionalHolidays(year: Int, regionId: String?): List<Holiday> = when (regionId) {
        "UK-SCT" -> listOf(
            HolidayMath.day("2nd January", substitute(LocalDate.of(year, 1, 2))),
            HolidayMath.day("St Andrew's Day", substitute(LocalDate.of(year, 11, 30))),
        )
        "UK-NIR" -> listOf(
            HolidayMath.day("St Patrick's Day", substitute(LocalDate.of(year, 3, 17))),
            HolidayMath.day("Battle of the Boyne", substitute(LocalDate.of(year, 7, 12))),
        )
        else -> emptyList()
    }

    private fun substitute(date: LocalDate): LocalDate = when (date.dayOfWeek) {
        DayOfWeek.SATURDAY -> date.plusDays(2)
        DayOfWeek.SUNDAY -> date.plusDays(1)
        else -> date
    }
}
