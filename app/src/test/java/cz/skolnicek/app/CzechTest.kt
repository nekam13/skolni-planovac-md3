package cz.skolnicek.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import cz.skolnicek.app.data.model.Language
import cz.skolnicek.app.util.AppLocale
import cz.skolnicek.app.util.Plurals
import cz.skolnicek.app.util.Texts
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "cs-rCZ")
class CzechTest {

    private val context: Context = ApplicationProvider.getApplicationContext()

    private val original: java.util.Locale = java.util.Locale.getDefault()

    @Before
    fun setUp() {
        AppLocale.apply(Language.CS)
    }

    @After
    fun tearDown() {
        java.util.Locale.setDefault(original)
        org.robolectric.RuntimeEnvironment.setQualifiers("+cs-rCZ")
    }

    @Test
    fun `time ago uses correct day forms`() {
        val now = 1_800_000_000_000L
        assertEquals("před 1 dnem", Texts.timeAgo(context, now - 86_400_000L, now))
        assertEquals("před 2 dny", Texts.timeAgo(context, now - 2 * 86_400_000L, now))
        assertEquals("před 5 dny", Texts.timeAgo(context, now - 5 * 86_400_000L, now))
        assertEquals("před 15 min", Texts.timeAgo(context, now - 15 * 60_000L, now))
        assertEquals("právě teď", Texts.timeAgo(context, now - 5_000L, now))
        assertEquals("zatím nikdy", Texts.timeAgo(context, 0L, now))
    }

    @Test
    fun `zero slot is labelled as extra lesson`() {
        assertEquals("H0 (nultá hodina)", Texts.slotLabel(context, 0))
        assertEquals("H3", Texts.slotLabel(context, 3))
    }

    @Test
    fun `plurals follow the selected language`() {
        assertEquals("hodina", Plurals.lessons(context, 1))
        assertEquals("hodiny", Plurals.lessons(context, 3))
        assertEquals("hodin", Plurals.lessons(context, 5))

        AppLocale.apply(Language.EN)
        org.robolectric.RuntimeEnvironment.setQualifiers("+en-rUS")
        assertEquals("lesson", Plurals.lessons(context, 1))
        assertEquals("lessons", Plurals.lessons(context, 3))
        assertEquals("subject", Plurals.subjects(context, 1))
        assertEquals("subjects", Plurals.subjects(context, 2))
    }

    @Test
    fun `english locale formats dates without czech patterns`() {
        val date = LocalDate.of(2026, 3, 2)
        val czech = cz.skolnicek.app.util.Czech.longDate(date)
        AppLocale.apply(Language.EN)
        org.robolectric.RuntimeEnvironment.setQualifiers("+en-rUS")
        val english = cz.skolnicek.app.util.Czech.longDate(date)

        assertEquals("2. března 2026", czech)
        assertEquals("March 2, 2026", english)
    }
}
