package cz.skolnicek.app.ui

import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import cz.skolnicek.app.data.model.Language

/**
 * Přebíjí jazyk celého Compose stromu podle volby v nastavení. Bez volby
 * ([Language.SYSTEM]) se používá jazyk zařízení.
 */
@Composable
fun LocalizedContent(language: Language, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val locale = language.locale
    if (locale == null) {
        content()
        return
    }
    val localized = remember(language, configuration) {
        val config = Configuration(configuration).apply { setLocale(locale) }
        context.createConfigurationContext(config)
    }
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalConfiguration provides localized.resources.configuration,
        LocalResources provides localized.resources,
    ) {
        content()
    }
}
