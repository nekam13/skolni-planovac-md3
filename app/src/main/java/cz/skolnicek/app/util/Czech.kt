package cz.skolnicek.app.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * Formátování data a času v jazyce aplikace. Čeština používá české vzory,
 * ostatní jazyky systémové lokalizované formáty, takže angličtina nevypadá česky.
 */
object Czech {

    val locale: Locale get() = AppLocale.locale

    private fun isCzech(): Boolean = locale.language == "cs"

    private fun localizedDate(pattern: String, style: FormatStyle): DateTimeFormatter =
        if (isCzech()) {
            DateTimeFormatter.ofPattern(pattern, locale)
        } else {
            DateTimeFormatter.ofLocalizedDate(style).withLocale(locale)
        }

    fun longDate(date: LocalDate): String = date.format(localizedDate("d. MMMM yyyy", FormatStyle.LONG))

    fun shortDate(date: LocalDate): String = date.format(localizedDate("d. M. yyyy", FormatStyle.MEDIUM))

    fun dayMonth(date: LocalDate): String = date.format(localizedDate("d. MMMM", FormatStyle.MEDIUM))

    fun monthYear(date: LocalDate): String =
        date.format(DateTimeFormatter.ofPattern("LLLL yyyy", locale))

    fun today(): String = longDate(LocalDate.now())

    fun clock(epochMillis: Long): String {
        val date = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDateTime()
        val formatter = if (isCzech()) {
            DateTimeFormatter.ofPattern("d. M. yyyy HH:mm", locale)
        } else {
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(locale)
        }
        return date.format(formatter)
    }

    fun decimal(value: Double): String = String.format(locale, "%.2f", value)
}
