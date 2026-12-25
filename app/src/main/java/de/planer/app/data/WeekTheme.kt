package de.planer.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/** Wochenthema. Die zugeordneten Wochen stehen in [ThemeWeek]; ein Thema darf auch keine haben. */
@Entity(tableName = "week_themes")
data class WeekTheme(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val sortOrder: Int = 0,
)

/**
 * Eine Themenwoche von Samstag [startEpochDay] bis zum folgenden Freitag.
 * Der Anfangstag ist der Schlüssel, daher gibt es je Woche höchstens ein Thema.
 */
@Entity(
    tableName = "theme_weeks",
    foreignKeys = [
        ForeignKey(entity = WeekTheme::class, parentColumns = ["id"], childColumns = ["themeId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("themeId")],
)
data class ThemeWeek(
    /** Immer ein Samstag, als Epoch-Day. */
    @PrimaryKey val startEpochDay: Long,
    val themeId: Long,
)

/** Ein Punkt der Definitionsliste, die ein Wochenthema genauer beschreibt. */
@Entity(
    tableName = "theme_definitions",
    foreignKeys = [
        ForeignKey(entity = WeekTheme::class, parentColumns = ["id"], childColumns = ["themeId"], onDelete = ForeignKey.CASCADE),
    ],
    indices = [Index("themeId")],
)
data class ThemeDefinition(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val themeId: Long,
    val text: String,
    val sortOrder: Int = 0,
)

data class ThemeWithWeeks(
    @Embedded val theme: WeekTheme,
    @Relation(parentColumn = "id", entityColumn = "themeId") val weeks: List<ThemeWeek>,
) {
    /** Anfangstage aller zugeordneten Wochen, älteste zuerst. */
    val starts: List<LocalDate> get() = weeks.map { LocalDate.ofEpochDay(it.startEpochDay) }.sorted()
}

/** Ein Thema in einer bestimmten Woche. */
data class ThemePeriod(val title: String, val start: LocalDate)

sealed interface ThemeStatus {
    data object Current : ThemeStatus
    data object Past : ThemeStatus
    data object Unassigned : ThemeStatus

    /** Nächste künftige Woche ab [start]; [more] weitere folgen. */
    data class Planned(val start: LocalDate, val more: Int) : ThemeStatus
}

/** Samstag, mit dem die Themenwoche von [day] beginnt. */
fun themeWeekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY))

/** Freitag nach dem Samstag [start]. */
fun themeEnd(start: LocalDate): LocalDate = start.plusDays(6)

/** Status eines Themas mit den Wochen [starts]. Aktuell geht vor künftig, künftig vor vergangen. */
fun themeStatus(starts: List<LocalDate>, today: LocalDate): ThemeStatus {
    val thisWeek = themeWeekStart(today)
    val future = starts.filter { it.isAfter(thisWeek) }.sorted()
    return when {
        thisWeek in starts -> ThemeStatus.Current
        future.isNotEmpty() -> ThemeStatus.Planned(future.first(), future.size - 1)
        starts.isNotEmpty() -> ThemeStatus.Past
        else -> ThemeStatus.Unassigned
    }
}

/** Thema, dem die Woche ab [start] bereits gehört, oder null, wenn sie frei ist. */
fun themeAt(themes: List<ThemeWithWeeks>, start: LocalDate): WeekTheme? =
    themes.firstOrNull { start in it.starts }?.theme

/** Die nächsten [count] möglichen Anfangstage, beginnend mit dem Samstag der laufenden Woche. */
fun upcomingSaturdays(today: LocalDate, count: Int): List<LocalDate> =
    (0 until count).map { themeWeekStart(today).plusWeeks(it.toLong()) }

/** Themenwochen, die sich mit [from, toExclusive) überschneiden, nach Anfang sortiert. */
fun themesIn(themes: List<ThemeWithWeeks>, from: LocalDate, toExclusive: LocalDate): List<ThemePeriod> =
    themes.flatMap { t -> t.starts.map { ThemePeriod(t.theme.title, it) } }
        .filter { it.start.isBefore(toExclusive) && !themeEnd(it.start).isBefore(from) }
        .sortedBy { it.start }

@Dao
interface WeekThemeDao {
    @Transaction
    @Query("SELECT * FROM week_themes ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<ThemeWithWeeks>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM week_themes")
    suspend fun nextSortOrder(): Int

    @Query("UPDATE week_themes SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setSortOrder(id: Long, sortOrder: Int)

    @Query("UPDATE week_themes SET title = :title WHERE id = :id")
    suspend fun rename(id: Long, title: String)

    @Insert
    suspend fun insert(theme: WeekTheme): Long

    @Delete
    suspend fun delete(theme: WeekTheme)

    @Query("SELECT COUNT(*) FROM theme_weeks WHERE startEpochDay = :startEpochDay")
    suspend fun countAt(startEpochDay: Long): Int

    @Insert
    suspend fun insertWeek(week: ThemeWeek)

    @Query("DELETE FROM theme_weeks WHERE startEpochDay = :startEpochDay AND themeId = :themeId")
    suspend fun deleteWeek(themeId: Long, startEpochDay: Long)

    @Query("SELECT * FROM theme_definitions WHERE themeId = :themeId ORDER BY sortOrder, id")
    fun observeDefinitions(themeId: Long): Flow<List<ThemeDefinition>>

    @Query("SELECT COALESCE(MAX(sortOrder), -1) + 1 FROM theme_definitions WHERE themeId = :themeId")
    suspend fun nextDefinitionOrder(themeId: Long): Int

    @Query("UPDATE theme_definitions SET sortOrder = :sortOrder WHERE id = :id")
    suspend fun setDefinitionOrder(id: Long, sortOrder: Int)

    @Query("UPDATE theme_definitions SET text = :text WHERE id = :id")
    suspend fun updateDefinition(id: Long, text: String)

    @Insert
    suspend fun insertDefinition(definition: ThemeDefinition)

    @Query("DELETE FROM theme_definitions WHERE id = :id")
    suspend fun deleteDefinition(id: Long)
}
