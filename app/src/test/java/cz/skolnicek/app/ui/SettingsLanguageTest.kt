package cz.skolnicek.app.ui

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.skolnicek.app.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "en-rUS-w411dp-h891dp")
class SettingsLanguageTest {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    private fun waitForText(text: String, timeout: Long = 60_000) {
        compose.waitUntil(timeoutMillis = timeout) {
            compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun switchingToCzechKeepsSettingsAliveAndTranslatesIt() {
        compose.waitUntil(timeoutMillis = 60_000) {
            compose.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty() ||
                compose.onAllNodesWithText("Settings").fetchSemanticsNodes().isNotEmpty()
        }
        if (compose.onAllNodesWithText("Skip").fetchSemanticsNodes().isNotEmpty()) {
            compose.onNodeWithText("Skip").performClick()
        }
        waitForText("Settings")
        compose.onNodeWithText("Settings").performClick()
        compose.waitUntil(timeoutMillis = 60_000) {
            compose.onAllNodesWithTag("settings-list").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("settings-list").performScrollToNode(hasText("Appearance and bells"))
        compose.onNodeWithText("Appearance and bells").performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
        compose.onNodeWithTag("settings-list").performScrollToNode(hasTestTag("language-CS"))
        compose.onNodeWithTag("language-CS").performClick()
        // Robolectric ignoruje locale v `attachBaseContext`, takže změnu konfigurace
        // simuluje přepnutí kvalifikátorů zařízení.
        org.robolectric.RuntimeEnvironment.setQualifiers("+cs-rCZ")
        // Po přepnutí jazyka se aktivita znovu vytvoří, Nastavení zůstanou otevřená a v češtině.
        waitForText("Nastavení")
        compose.waitUntil(timeoutMillis = 60_000) {
            compose.onAllNodesWithTag("settings-list").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("settings-list").performScrollToIndex(0)
        compose.waitForIdle()
        compose.onNodeWithTag("settings-list").assertExists()
        compose.waitUntil(timeoutMillis = 60_000) {
            compose.onAllNodesWithText("Vzhled a zvonění").fetchSemanticsNodes().isNotEmpty()
        }
    }
}
