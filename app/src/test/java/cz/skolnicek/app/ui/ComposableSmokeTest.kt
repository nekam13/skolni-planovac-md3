package cz.skolnicek.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EventBusy
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import cz.skolnicek.app.data.model.Activity
import cz.skolnicek.app.data.model.ActivityIcon
import cz.skolnicek.app.data.model.Exam
import cz.skolnicek.app.data.model.Homework
import cz.skolnicek.app.data.model.LessonGroup
import cz.skolnicek.app.data.model.ResolvedLesson
import cz.skolnicek.app.data.model.Subject
import cz.skolnicek.app.data.prefs.AccentChoice
import cz.skolnicek.app.data.prefs.ThemeMode
import cz.skolnicek.app.ui.components.ActivityCard
import cz.skolnicek.app.ui.components.CalendarStrip
import cz.skolnicek.app.ui.components.DragDropState
import cz.skolnicek.app.ui.components.EmptyState
import cz.skolnicek.app.ui.components.ExamCard
import cz.skolnicek.app.ui.components.ExpandableFabMenu
import cz.skolnicek.app.ui.components.FabMenuAction
import cz.skolnicek.app.ui.components.LessonCard
import cz.skolnicek.app.ui.theme.SkolnicekTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@Config(sdk = [34], qualifiers = "cs-w411dp-h891dp")
class ComposableSmokeTest {

    @get:Rule
    val compose = createComposeRule()

    private val subject = Subject("mat", "Matematika", "M")

    @Test
    fun lessonCardShowsSubjectTeacherAndDoubleLesson() {
        val lesson = ResolvedLesson("a", "a", "mat", 1, "Nováková", "204", "08:00", "08:45")
        val group = LessonGroup(lesson, "09:40", true, listOf("a", "b"), 2)
        compose.setContent {
            SkolnicekTheme(ThemeMode.LIGHT, AccentChoice.TEAL, false) {
                val drag = remember { DragDropState() }
                LessonCard(group, subject, emptyList(), drag) {}
            }
        }
        compose.onNodeWithText("Matematika").assertIsDisplayed()
        compose.onNodeWithText("Nováková · H1–H2").assertIsDisplayed()
        compose.onNodeWithText("Dvojhodinovka").assertIsDisplayed()
    }

    @Test
    fun currentLessonIsMarkedInTheList() {
        val lesson = ResolvedLesson("a", "a", "mat", 1, "Nováková", "204", "08:00", "08:45")
        val group = LessonGroup(lesson, "08:45", false, listOf("a"), 1)
        compose.setContent {
            SkolnicekTheme(ThemeMode.LIGHT, AccentChoice.TEAL, false) {
                val drag = remember { DragDropState() }
                LessonCard(group, subject, emptyList(), drag, current = true) {}
            }
        }
        compose.onNodeWithText("Právě probíhá").assertIsDisplayed()
    }

    @Test
    fun lessonCardShowsHomework() {
        val lesson = ResolvedLesson("a", "a", "mat", 1, "Nováková", "204", "08:00", "08:45")
        val group = LessonGroup(lesson, "08:45", false, listOf("a"), 1)
        val homework = Homework("h", "Pracovní list", "", "mat", "2026-03-02")
        compose.setContent {
            SkolnicekTheme(ThemeMode.LIGHT, AccentChoice.TEAL, false) {
                val drag = remember { DragDropState() }
                LessonCard(group, subject, emptyList(), drag, homework = listOf(homework)) {}
            }
        }
        compose.onNodeWithText("DÚ: Pracovní list").assertIsDisplayed()
    }
    @Test
    fun examCardShowsSubjectAndDate() {
        val exam = Exam("e", "Čtvrtletní práce", "Kapitola 4", "mat", "2026-03-04")
        compose.setContent {
            SkolnicekTheme(ThemeMode.DARK, AccentChoice.BLUE, false) {
                ExamCard(exam, subject, null, null)
            }
        }
        compose.onNodeWithText("Čtvrtletní práce").assertIsDisplayed()
        compose.onNodeWithText("Matematika · 4. března 2026").assertIsDisplayed()
    }

    @Test
    fun calendarShowsWeekAndTodayButton() {
        val monday = LocalDate.of(2026, 3, 2)
        compose.setContent {
            SkolnicekTheme(ThemeMode.LIGHT, AccentChoice.DYNAMIC, false) {
                val drag = remember { DragDropState() }
                CalendarStrip(
                    weekStart = monday,
                    selectedDate = monday,
                    dragState = drag,
                    onSelectDate = {},
                    onPreviousWeek = {},
                    onNextWeek = {},
                    onToday = {},
                )
            }
        }
        compose.onNodeWithText("Dnes").assertIsDisplayed()
        compose.onNodeWithText("Po").assertIsDisplayed()
        compose.onNodeWithText("Ne").assertIsDisplayed()
        compose.onNodeWithText("březen 2026").assertIsDisplayed()
    }

    @Test
    fun lessonCardShowsAttendanceFooterOnlyWhenEnabled() {
        val lesson = ResolvedLesson("a", "a", "mat", 1, "Nováková", "204", "08:00", "08:45")
        val group = LessonGroup(lesson, "08:45", false, listOf("a"), null)
        compose.setContent {
            SkolnicekTheme(ThemeMode.LIGHT, AccentChoice.TEAL, false) {
                val drag = remember { DragDropState() }
                LessonCard(group, subject, emptyList(), drag, onAttendance = {}) {}
            }
        }
        compose.onNodeWithText("Pozdní").assertIsDisplayed()
        compose.onNodeWithText("Absence").assertIsDisplayed()
        compose.onNodeWithText("Brzký").assertIsDisplayed()
    }

    @Test
    fun expandableFabMenuRevealsActions() {
        compose.setContent {
            SkolnicekTheme(ThemeMode.LIGHT, AccentChoice.TEAL, false) {
                var expanded by remember { mutableStateOf(false) }
                Box(Modifier.fillMaxSize()) {
                    ExpandableFabMenu(
                        expanded = expanded,
                        onExpandedChange = { expanded = it },
                        contentDescription = "Přidat známku nebo absenci",
                        actions = listOf(
                            FabMenuAction("Přidat známku", Icons.Rounded.Add) {},
                            FabMenuAction("Přidat absenci", Icons.Rounded.EventBusy) {},
                        ),
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )
                }
            }
        }
        compose.onNodeWithTag("expandable-fab-toggle")
            .performSemanticsAction(SemanticsActions.OnClick)
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNodeWithText("Přidat známku", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Přidat absenci", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun emptyStateShowsAction() {
        compose.setContent {
            SkolnicekTheme(ThemeMode.SYSTEM, AccentChoice.GREEN, false) {
                EmptyState(
                    icon = Icons.Rounded.Add,
                    title = "Žádné hodiny",
                    text = "Přidej si hodinu.",
                    actionLabel = "Přidat",
                    onAction = {},
                )
            }
        }
        compose.onNodeWithText("Žádné hodiny").assertIsDisplayed()
        compose.onNodeWithText("Přidat").assertIsDisplayed()
    }
    @Test
    fun activityCardShowsNameTimeAndType() {
        val activity = Activity(
            id = "act-1",
            name = "Fotbal",
            weekday = 2,
            start = "17:00",
            end = "18:30",
            place = "Hřiště",
            icon = ActivityIcon.SPORT,
        )
        compose.setContent {
            SkolnicekTheme(ThemeMode.LIGHT, AccentChoice.TEAL, false) {
                ActivityCard(activity = activity, onClick = {})
            }
        }
        compose.onNodeWithText("Fotbal").assertIsDisplayed()
        compose.onNodeWithText("17:00").assertIsDisplayed()
        compose.onNodeWithText("Mimoškolní · každý týden").assertIsDisplayed()
        compose.onNodeWithText("Hřiště").assertIsDisplayed()
    }

}
