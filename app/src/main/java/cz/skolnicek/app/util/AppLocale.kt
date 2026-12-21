package cz.skolnicek.app.util

import android.content.Context
import android.content.res.Configuration
import cz.skolnicek.app.data.model.Language
import cz.skolnicek.app.data.prefs.LanguagePreference
import java.util.Locale

/**
 * Aktuální jazyk aplikace pro formátování data, času a čísel.
 *
 * Obrazovky si locale řeší přes resources, ale data (widget, notifikace, PDF)
 * žádný kontext nemají, takže si drží poslední zvolený jazyk tady.
 */
object AppLocale {

    private val fallback: Locale = Locale.forLanguageTag("cs-CZ")

    @Volatile
    private var current: Locale = fallback

    val locale: Locale get() = current

    /** Jazyk ze synchronního úložiště; `SYSTEM` znamená jazyk zařízení. */
    fun apply(language: Language) {
        val resolved = language.locale ?: Locale.getDefault().takeUnless { it.language.isBlank() } ?: fallback
        current = resolved
        // Formátování čísel a data v celé aplikaci drží zvolený jazyk.
        Locale.setDefault(resolved)
    }

    fun apply(context: Context) = apply(LanguagePreference.get(context))

    /** Kontext s vynuceným jazykem aplikace pro `getString`/`getQuantityString`. */
    fun context(context: Context): Context {
        val configuration = Configuration(context.resources.configuration).apply { setLocale(locale) }
        return context.createConfigurationContext(configuration)
    }
}
