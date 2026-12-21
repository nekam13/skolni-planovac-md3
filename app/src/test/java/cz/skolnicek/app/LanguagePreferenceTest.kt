package cz.skolnicek.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.skolnicek.app.data.model.Language
import cz.skolnicek.app.data.prefs.LanguagePreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-rUS-w411dp-h891dp")
class LanguagePreferenceTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    @Test
    fun `language is system by default`() {
        assertEquals(Language.SYSTEM, LanguagePreference.get(context))
        assertEquals("en", LanguagePreference.wrap(context).resources.configuration.locales[0].language)
    }

    @Test
    fun `stored czech language is applied to resources`() {
        LanguagePreference.set(context, Language.CS)
        assertEquals(Language.CS, LanguagePreference.get(context))
        val wrapped = LanguagePreference.wrap(context)
        assertEquals("cs", wrapped.resources.configuration.locales[0].language)
        assertNotEquals(
            context.getString(cz.skolnicek.app.R.string.nastaveni),
            wrapped.getString(cz.skolnicek.app.R.string.nastaveni),
        )
    }

    @Test
    fun `stored english language survives a reload`() {
        LanguagePreference.set(context, Language.EN)
        assertEquals(Language.EN, LanguagePreference.get(context))
        assertEquals("en", LanguagePreference.wrap(context).resources.configuration.locales[0].language)
    }
}
