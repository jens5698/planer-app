package de.planer.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters

/**
 * Thema, das eine ganze Woche aktiv bleibt: von Samstag [startEpochDay] bis zum folgenden Freitag.
 */
@Entity(tableName = "week_themes")
data class WeekTheme(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    /** Immer ein Samstag, als Epoch-Day. */
    val startEpochDay: Long,
) {
    val start: LocalDate get() = LocalDate.ofEpochDay(startEpochDay)
    val end: LocalDate get() = themeEnd(start)

    fun isActiveOn(day: LocalDate) = !day.isBefore(start) && !day.isAfter(end)

    /** Überschneidet sich mit dem Bereich [from, toExclusive). */
    fun overlaps(from: LocalDate, toExclusive: LocalDate) = start.isBefore(toExclusive) && !end.isBefore(from)
}

/** Samstag, mit dem die Themenwoche von [day] beginnt. */
fun themeWeekStart(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.SATURDAY))

/** Freitag nach dem Samstag [start]. */
fun themeEnd(start: LocalDate): LocalDate = start.plusDays(6)

/** Die nächsten [count] möglichen Anfangstage, beginnend mit dem Samstag der laufenden Woche. */
fun upcomingSaturdays(today: LocalDate, count: Int): List<LocalDate> =
    (0 until count).map { themeWeekStart(today).plusWeeks(it.toLong()) }

/** Themen, die im Bereich [from, toExclusive) aktiv sind, nach Anfang sortiert. */
fun themesIn(themes: List<WeekTheme>, from: LocalDate, toExclusive: LocalDate): List<WeekTheme> =
    themes.filter { it.overlaps(from, toExclusive) }.sortedWith(compareBy({ it.startEpochDay }, { it.id }))

@Dao
interface WeekThemeDao {
    @Query("SELECT * FROM week_themes ORDER BY startEpochDay DESC, id")
    fun observeAll(): Flow<List<WeekTheme>>

    @Insert
    suspend fun insert(theme: WeekTheme): Long

    @Update
    suspend fun update(theme: WeekTheme)

    @Delete
    suspend fun delete(theme: WeekTheme)
}
