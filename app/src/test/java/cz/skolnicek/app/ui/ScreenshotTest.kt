package cz.skolnicek.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.semantics.SemanticsActions
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.skolnicek.app.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.DayOfWeek
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "cs-w411dp-h891dp-420dpi")
class ScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun capture(name: String) {
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val width = view.width.takeIf { it > 0 } ?: 1080
        val height = view.height.takeIf { it > 0 } ?: 2340
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        compose.runOnUiThread { view.draw(Canvas(bitmap)) }
        val dir = File("build/screenshots").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
    }

    @Test
    fun captureStoreScreenshots() {
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithText("Přeskočit").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Tvůj rozvrh").fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodesWithText("Přeskočit").fetchSemanticsNodes().isNotEmpty()) {
            capture("05-uvitani")
            compose.onNodeWithText("Pokračovat").performClick()
            waitForText("Krok 2 · Zvonění, rozvrh a oblast")
            compose.onNodeWithText("Moravskoslezský kraj").performScrollTo()
            compose.waitForIdle()
            capture("12-uvitani-oblast")
            compose.onNodeWithText("Pokračovat").performClick()
            waitForText("Krok 3 · Sledování absence")
            capture("13-uvitani-absence")
            compose.onNodeWithText("Přeskočit").performClick()
        }
        waitForText("Tvůj rozvrh")
        val friday = LocalDate.now().with(DayOfWeek.FRIDAY)
        compose.onNodeWithTag("date:$friday").performClick()
        compose.waitForIdle()
        capture("01-rozvrh")
        compose.onNodeWithTag("expandable-fab-toggle").performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(600)
        capture("10-rozvrh-fab")
        compose.onNodeWithTag("expandable-fab-toggle").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("schedule-list").performScrollToNode(hasText("Kroužek robotiky"))
        compose.onNodeWithTag("schedule-list").performTouchInput { swipeUp() }
        compose.waitForIdle()
        capture("11-rozvrh-aktivity")
        compose.onNodeWithText("Písemky").performClick()
        waitForText("Čeká tě")
        capture("02-pisemky")
        compose.onNodeWithTag("exams-list").performScrollToNode(hasTestTag("daily-quote"))
        compose.waitForIdle()
        capture("15-citat-dne")
        compose.onNodeWithTag("exams-list").performScrollToNode(hasText("Čeká tě"))
        compose.waitForIdle()
        compose.onNodeWithTag("expandable-fab-toggle").performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(600)
        capture("07-fab-menu")
        compose.onNodeWithTag("expandable-fab-toggle").performSemanticsAction(SemanticsActions.OnClick)

        compose.onNodeWithText("Předměty").performClick()
        waitForText("Celkový vážený průměr")
        capture("03-predmety")
        compose.onNodeWithTag("subjects-summary-pager").performTouchInput { swipeLeft() }
        compose.mainClock.advanceTimeBy(800)
        compose.waitForIdle()
        capture("09-predmety-absence")
        compose.onNodeWithTag("expandable-fab-toggle").performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(600)
        capture("08-fab-menu-predmety")
        compose.onNodeWithTag("expandable-fab-toggle").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("subjects-list").performScrollToNode(hasText("Matematika"))
        compose.onAllNodesWithText("Matematika").onFirst().performClick()
        waitForText("Předvídač známek")
        capture("06-predmet")

        compose.onNodeWithText("Nastavení").performClick()
        waitForText("Rychlé přepínače")
        capture("04-nastaveni")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Synchronizace a záloha"))
        compose.onNodeWithText("Synchronizace a záloha").performSemanticsAction(SemanticsActions.OnClick)
        waitForText("Rozvrh do PDF")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Rozvrh do PDF"))
        compose.waitForIdle()
        capture("17-nastaveni-pdf")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Synchronizace a záloha"))
        compose.onNodeWithContentDescription("Zpět do nastavení").performClick()
        waitForText("Rychlé přepínače")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Docházka a prázdniny"))
        compose.onNodeWithText("Docházka a prázdniny").performSemanticsAction(SemanticsActions.OnClick)
        waitForText("Oblast pro svátky a prázdniny")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Moravskoslezský kraj"))
        compose.onNodeWithText("Moravskoslezský kraj").performClick()
        waitForText("Turnus jarních prázdnin")
        compose.mainClock.advanceTimeBy(5_000)
        compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("spring-turnus-range"))
        compose.waitForIdle()
        capture("14-nastaveni-oblast")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Docházka a prázdniny"))
        compose.onNodeWithContentDescription("Zpět do nastavení").performClick()
        waitForText("Rychlé přepínače")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Vzhled a zvonění"))
        compose.onNodeWithText("Vzhled a zvonění").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Režim motivu"))
        waitForText("Režim motivu")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Vzhled"))
        compose.waitForIdle()
        capture("16-nastaveni-vzhled")

    }
}
