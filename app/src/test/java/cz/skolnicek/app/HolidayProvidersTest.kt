package cz.skolnicek.app

import cz.skolnicek.app.data.model.CzechCalendar
import cz.skolnicek.app.data.model.HolidayCatalog
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HolidayProvidersTest {

    private val schoolYearEnds = listOf("2025-08-31", "2026-08-31", "2027-08-31", "2028-08-31")

    private fun holidays(country: String, region: String? = null, year: String = "2026-08-31") =
        HolidayCatalog.holidaysForSchoolYear(year, country, region)

    @Test
    fun `czech provider is identical to CzechCalendar for 2024 to 2027`() {
        for (end in listOf("2024-08-31", "2025-08-31", "2026-08-31", "2027-08-31")) {
            for (region in CzechCalendar.regions.map { it.id }) {
                val expected = CzechCalendar.holidaysForSchoolYear(end, region, CzechCalendar.defaultTurnus(region))
                val actual = HolidayCatalog.holidaysForSchoolYear(end, "CZ", region, null)
                assertEquals("CZ $end $region", expected, actual)
            }
        }
    }

    @Test
    fun `every country returns holidays for the current and next school year`() {
        for (country in HolidayCatalog.countries) {
            for (end in schoolYearEnds) {
                val region = country.regions.firstOrNull()?.id
                val entries = holidays(country.id, region, end)
                assertTrue("${country.id} $end", entries.isNotEmpty())
                assertTrue("${country.id} $end sorted", entries == entries.sortedWith(compareBy({ it.from }, { it.to }, { it.name })))
            }
        }
    }

    @Test
    fun `slovakia has easter based days and spring turnus`() {
        val entries = holidays("SK", "BA", "2026-08-31")
        assertTrue(entries.any { it.name == "Veľký piatok" })
        assertTrue(entries.any { it.name.startsWith("Jarné prázdniny") })
    }

    @Test
    fun `poland and austria use algorithmic easter`() {
        val poland = holidays("PL")
        val austria = holidays("AT")
        assertTrue(poland.any { it.name == "Wielkanoc" && it.from == "2026-04-05" })
        assertTrue(austria.any { it.name == "Fronleichnam" && it.from == "2026-06-04" })
    }

    @Test
    fun `german regional holidays follow the bundesland`() {
        val bavaria = holidays("DE", "BY")
        val berlin = holidays("DE", "BE")
        assertTrue(bavaria.any { it.name == "Heilige Drei Könige" })
        assertTrue(bavaria.none { it.name == "Internationaler Frauentag" })
        assertTrue(berlin.any { it.name == "Internationaler Frauentag" })
        assertTrue(berlin.none { it.name == "Heilige Drei Könige" })
    }

    @Test
    fun `united states use moving monday holidays`() {
        val entries = holidays("US")
        assertTrue(entries.any { it.name == "Thanksgiving Day" && it.from == "2025-11-27" })
        assertTrue(entries.any { it.name == "Memorial Day" && it.from == "2026-05-25" })
    }

    @Test
    fun `united kingdom substitutes weekend holidays`() {
        // 1. 1. 2027 je pátek, 25. 12. 2027 je sobota a posouvá se na 27. 12.
        assertTrue(holidays("UK", null, "2027-08-31").any { it.name == "New Year's Day" && it.from == "2027-01-01" })
        assertTrue(holidays("UK", null, "2028-08-31").any { it.name == "Christmas Day" && it.from == "2027-12-27" })
        assertTrue(holidays("UK", "UK-SCT", "2028-08-31").any { it.name == "St Andrew's Day" })
    }

    @Test
    fun `unknown country falls back to czechia`() {
        assertEquals("CZ", HolidayCatalog.country("XX").id)
        assertEquals("CZ", HolidayCatalog.country(null).id)
        assertEquals(
            HolidayCatalog.holidaysForSchoolYear("2026-08-31", "CZ", "PHA", 1),
            HolidayCatalog.holidaysForSchoolYear("2026-08-31", "XX", "PHA", 1),
        )
    }

    @Test
    fun `school year filter keeps only the requested window`() {
        val entries = holidays("CZ", "PHA")
        for (holiday in entries) {
            assertTrue(holiday.from <= "2027-08-31")
            assertTrue(holiday.to >= "2025-09-01")
        }
        val start = LocalDate.parse(entries.first().from)
        assertTrue(!start.isBefore(LocalDate.of(2025, 9, 1)))
    }
}
