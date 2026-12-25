package de.planer.app

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import de.planer.app.data.PlanerDatabase
import de.planer.app.data.TaskRepository
import de.planer.app.data.themeWeekStart
import de.planer.app.reminder.ReminderScheduler
import de.planer.app.ui.components.ReorderableLists
import de.planer.app.ui.components.themeRange
import de.planer.app.ui.screens.ThemeDetailScreen
import de.planer.app.ui.screens.WeekThemesScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w411dp-h891dp")
class WeekThemesTest {
    @get:Rule val compose = createComposeRule()

    private val context: Context get() = RuntimeEnvironment.getApplication()
    private lateinit var db: PlanerDatabase
    private lateinit var repository: TaskRepository
    private val thisWeek = themeWeekStart(LocalDate.now())

    private fun open() {
        db = PlanerDatabase.create(context)
        repository = TaskRepository(db, ReminderScheduler(context))
    }

    @Before fun setUp() = open()

    @After fun tearDown() = db.close()

    private fun themes() = runBlocking { repository.observeThemes().first() }

    private fun waitForText(text: String) =
        compose.waitUntil(5_000) { compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test fun migrationKeepsThemesFromVersion6() {
        // Datenbank auf den Stand von v6 zurückbauen; beim Öffnen prüft Room das migrierte Schema.
        themes()
        db.close()
        SQLiteDatabase.openDatabase(context.getDatabasePath("planer.db").path, null, SQLiteDatabase.OPEN_READWRITE).use {
            it.execSQL("DROP TABLE theme_weeks")
            it.execSQL("DROP TABLE week_themes")
            it.execSQL("CREATE TABLE `week_themes` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `startEpochDay` INTEGER NOT NULL)")
            it.execSQL("INSERT INTO week_themes (title, startEpochDay) VALUES ('Spät', 20819), ('Früh', 20805), ('Doppelt', 20819)")
            it.version = 6
        }
        open()
        assertEquals(
            listOf("Früh" to listOf(20805L), "Spät" to listOf(20819L), "Doppelt" to emptyList()),
            themes().map { t -> t.theme.title to t.weeks.map { it.startEpochDay } },
        )
    }

    @Test fun weekBelongsToOneThemeOnly() = runBlocking {
        assertTrue(repository.addTheme("A", thisWeek))
        assertTrue(repository.addTheme("B", null))
        val b = themes().last().theme
        assertFalse(repository.addThemeWeek(b.id, thisWeek))
        assertFalse(repository.addTheme("C", thisWeek))
        assertTrue(repository.addThemeWeek(b.id, thisWeek.plusWeeks(1)))
        assertTrue(repository.addThemeWeek(b.id, thisWeek.minusWeeks(1)))
        assertEquals(listOf("A" to 1, "B" to 2), themes().map { it.theme.title to it.weeks.size })
        repository.deleteTheme(b)
        assertTrue(repository.addTheme("D", thisWeek.plusWeeks(1)))
    }

    @Test fun themeCanBeCreatedWithoutDate() {
        compose.setContent { WeekThemesScreen(repository, onOpenTheme = {}) }
        compose.onNodeWithContentDescription("Thema hinzufügen").performClick()
        // Text direkt setzen: Ein fokussiertes Textfeld im Dialog kommt unter Robolectric nicht zur Ruhe.
        compose.onNode(hasSetTextAction()).performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString("Ordnung")) }
        compose.onNodeWithText("Speichern").performClick()
        waitForText("nicht zugeordnet")
        assertEquals(0, themes().single().weeks.size)
    }

    @Test fun takenWeekShowsErrorAndPastWeeksAreListed() {
        runBlocking {
            repository.addTheme("Garten", thisWeek)
            repository.addTheme("Ordnung", thisWeek.minusWeeks(2))
        }
        val id = themes().last().theme.id
        compose.setContent { ThemeDetailScreen(repository, id, onBack = {}) }
        waitForText("Vergangen")
        waitForText(themeRange(thisWeek.minusWeeks(2)))
        compose.onNodeWithText("Zeitraum", useUnmergedTree = true).performClick()
        compose.onNodeWithContentDescription("Anfangstag wählen", useUnmergedTree = true).performClick()
        val label = thisWeek.format(java.time.format.DateTimeFormatter.ofPattern("EEEE, d. MMMM yyyy", java.util.Locale.GERMAN))
        compose.onNodeWithText(label).performClick()
        waitForText("schon mit dem Thema „Garten“ belegt")
        compose.onNodeWithText("Zuordnen").assertIsNotEnabled()
    }

    @Test fun dragMovesItemAcrossSeveralRows() {
        var items by mutableStateOf(listOf(1L, 2L, 3L))
        compose.setContent {
            ReorderableLists(lists = items, idOf = { it }, onReorder = { items = it }) { item, handle ->
                Text("Zeile $item", handle.testTag("row$item").size(200.dp, 50.dp))
            }
        }
        compose.onNodeWithTag("row1").performTouchInput {
            down(center)
            repeat(26) { moveBy(Offset(0f, height / 10f)) }
            up()
        }
        compose.waitForIdle()
        assertEquals(listOf(2L, 3L, 1L), items)
    }
}
