package cz.skolnicek.app.data.model

import java.util.Locale

/**
 * Jazyk rozhraní. [SYSTEM] se řídí nastavením zařízení, ostatní hodnoty ho
 * přebíjejí. Čeština je výchozí a záložní jazyk aplikace.
 */
enum class Language(val code: String) {
    SYSTEM(""),
    CS("cs"),
    EN("en"),
    ;

    val locale: Locale?
        get() = code.takeIf { it.isNotBlank() }?.let(Locale::forLanguageTag)

    companion object {
        fun from(code: String?): Language = entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}
