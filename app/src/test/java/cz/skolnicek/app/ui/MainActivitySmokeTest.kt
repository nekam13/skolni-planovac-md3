package cz.skolnicek.app.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.skolnicek.app.MainActivity
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "cs-w411dp-h891dp")
class MainActivitySmokeTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitForText(text: String) {
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Before
    fun ensureDemoData() {
        compose.waitUntil(timeoutMillis = 15_000) {
            compose.onAllNodesWithText("Přeskočit").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Tvůj rozvrh").fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodesWithText("Přeskočit").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("Přeskočit").performClick()
        }
        waitForText("Tvůj rozvrh")
        compose.onNodeWithText("Nastavení").performClick()
        compose.onNodeWithTag("settings-list").performScrollToIndex(0)
        waitForText("Rychlé přepínače")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Synchronizace a záloha"))
        compose.onNodeWithText("Synchronizace a záloha").performSemanticsAction(SemanticsActions.OnClick)
        waitForText("Synchronizace zařízení")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Načíst ukázková data"))
        compose.onNodeWithText("Načíst ukázková data").performClick()
        waitForText("Smazat vzor")
        compose.onNodeWithText("Rozvrh").performClick()
        waitForText("Tvůj rozvrh")
    }

    @Test
    fun appStartsOnScheduleWithBottomNavigation() {
        waitForText("Tvůj rozvrh")
        compose.onAllNodesWithText("Rozvrh")[0].assertIsDisplayed()
        compose.onNodeWithText("Písemky").assertIsDisplayed()
        compose.onNodeWithText("Předměty").assertIsDisplayed()
        compose.onNodeWithText("Nastavení").assertIsDisplayed()
        compose.onNodeWithText("Dnes").assertIsDisplayed()
    }

    @Test
    fun navigatingBetweenScreensWorks() {
        waitForText("Tvůj rozvrh")
        compose.onNodeWithText("Předměty").performClick()
        waitForText("Celkový vážený průměr")
        compose.onNodeWithTag("subjects-list").performScrollToNode(hasText("Matematika"))
        compose.onNodeWithText("Matematika").assertExists()

        compose.onNodeWithText("Písemky").performClick()
        waitForText("Čeká tě")

        compose.onNodeWithText("Nastavení").performClick()
        compose.onNodeWithTag("settings-list").performScrollToIndex(0)
        waitForText("Rychlé přepínače")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Vzhled a zvonění"))
        compose.onNodeWithText("Vzhled a zvonění").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Režim motivu"))
        waitForText("Režim motivu")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Vzhled"))
        compose.onNodeWithText("Vzhled").assertExists()
    }

    @Test
    fun deletingDemoDataOpensConfirmationAndClearsSchedule() {
        waitForText("Tvůj rozvrh")
        compose.onNodeWithText("Nastavení").performClick()
        compose.onNodeWithTag("settings-list").performScrollToIndex(0)
        waitForText("Rychlé přepínače")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Synchronizace a záloha"))
        compose.onNodeWithText("Synchronizace a záloha").performSemanticsAction(SemanticsActions.OnClick)
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Synchronizace zařízení"))
        waitForText("Synchronizace zařízení")
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Smazat vzor"))
        compose.onNodeWithText("Smazat vzor").performSemanticsAction(SemanticsActions.OnClick)
        waitForText("Smazat vzorová data?")

        compose.onNodeWithTag("confirm-dialog-confirm").performClick()

        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Smazat vzorová data?").fetchSemanticsNodes().isEmpty()
        }
        compose.waitUntil(timeoutMillis = 10_000) {
            compose.onAllNodesWithText("Smazat vzor").fetchSemanticsNodes().isEmpty()
        }
        compose.onNodeWithContentDescription("Dnes").performClick()
        waitForText("Nejprve si přidej předmět")
        compose.onNodeWithText("Nejprve si přidej předmět").assertIsDisplayed()
    }
}
