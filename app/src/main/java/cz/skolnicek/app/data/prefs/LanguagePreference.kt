package cz.skolnicek.app.data.prefs

import android.content.Context
import android.content.res.Configuration
import cz.skolnicek.app.data.model.Language
import cz.skolnicek.app.util.AppLocale

/**
 * Volba jazyka v synchronním úložišti. `Activity.attachBaseContext` ji potřebuje
 * dřív, než se stihne načíst DataStore, takže se sem zapisuje souběžně s [UserPrefs].
 */
object LanguagePreference {

    private const val PREFS = "skolnicek_language"
    private const val KEY = "language"

    fun get(context: Context): Language = Language.from(prefs(context).getString(KEY, ""))

    fun set(context: Context, language: Language) {
        prefs(context).edit().putString(KEY, language.code).apply()
        AppLocale.apply(language)
    }

    /** Obalí kontext zvoleným jazykem, aby resources celé aktivity používaly správný překlad. */
    fun wrap(context: Context): Context {
        val locale = get(context).locale ?: return context
        val configuration = Configuration(context.resources.configuration).apply { setLocale(locale) }
        return context.createConfigurationContext(configuration)
    }

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
