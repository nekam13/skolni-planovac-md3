package cz.skolnicek.app

import cz.skolnicek.app.data.model.DemoData
import cz.skolnicek.app.data.model.Holiday
import cz.skolnicek.app.ui.ScheduleGreeting
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.time.LocalDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "cs")
class ScheduleGreetingTest {

    private val context: android.content.Context =
        org.robolectric.RuntimeEnvironment.getApplication()
    private val monday = LocalDate.of(2026, 3, 2)

    @Test
    fun `morning greeting names today's lesson count`() {
        val text = ScheduleGreeting.message(
            context,
            DemoData.create(monday),
            monday,
            LocalDateTime.of(2026, 3, 2, 7, 30),
        )
        assertTrue(text.startsWith("Dobré ráno!"))
        assertTrue(text.contains("5 hodin"))
    }

    @Test
    fun `afternoon greeting looks at tomorrow`() {
        val text = ScheduleGreeting.message(
            context,
            DemoData.create(monday),
            monday,
            LocalDateTime.of(2026, 3, 2, 16, 0),
        )
        assertTrue(text.startsWith("Hezké odpoledne!"))
        assertTrue(text.contains("Zítra"))
    }

    @Test
    fun `holiday is reflected in the greeting`() {
        val state = DemoData.create(monday).copy(
            holidays = listOf(Holiday("Jarní prázdniny", "2026-03-02", "2026-03-06")),
        )
        val text = ScheduleGreeting.message(context, state, monday, LocalDateTime.of(2026, 3, 2, 9, 0))
        assertTrue(text.contains("Jarní prázdniny"))
        assertTrue(text.contains("odpočiň"))
    }

    @Test
    fun `selected future day includes exams and homework`() {
        val state = DemoData.create(monday)
        val text = ScheduleGreeting.message(context, state, LocalDate.of(2026, 3, 4), LocalDateTime.of(2026, 3, 2, 8, 0))
        assertTrue(text.startsWith("Přehled na středu"))
        assertTrue(text.contains("1 písemka"))
        assertTrue(text.contains("1 domácí úkol"))
    }

    @Test
    fun `czech plurals are used for homework`() {
        assertEquals("domácí úkol", cz.skolnicek.app.util.Plurals.homework(context, 1))
        assertEquals("domácí úkoly", cz.skolnicek.app.util.Plurals.homework(context, 3))
        assertEquals("domácích úkolů", cz.skolnicek.app.util.Plurals.homework(context, 7))
    }
}
