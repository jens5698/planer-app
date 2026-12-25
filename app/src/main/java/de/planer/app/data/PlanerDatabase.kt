package de.planer.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class Converters {
    @TypeConverter fun priorityToInt(p: Priority): Int = p.ordinal
    @TypeConverter fun intToPriority(i: Int): Priority = Priority.entries[i]
    @TypeConverter fun repeatToInt(r: Repeat): Int = r.ordinal
    @TypeConverter fun intToRepeat(i: Int): Repeat = Repeat.entries[i]
}

/** v8: Definitionsliste je Wochenthema. SQL entspricht dem, was Room für [ThemeDefinition] erzeugt. */
val MIGRATION_7_8 = object : Migration(7, 8) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `theme_definitions` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `themeId` INTEGER NOT NULL, " +
                "`text` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, " +
                "FOREIGN KEY(`themeId`) REFERENCES `week_themes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_theme_definitions_themeId` ON `theme_definitions` (`themeId`)")
    }
}

/**
 * v7: Zeiträume in eigener Tabelle, Reihenfolge der Themen. Hatten in v6 mehrere Themen
 * dieselbe Woche, behält sie das zuerst angelegte; die übrigen bleiben ohne Zeitraum erhalten.
 */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `week_themes` RENAME TO `week_themes_old`")
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `week_themes` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL)",
        )
        db.execSQL(
            "INSERT INTO `week_themes` (`id`, `title`, `sortOrder`) SELECT a.`id`, a.`title`, " +
                "(SELECT COUNT(*) FROM `week_themes_old` b WHERE b.`startEpochDay` < a.`startEpochDay` " +
                "OR (b.`startEpochDay` = a.`startEpochDay` AND b.`id` < a.`id`)) FROM `week_themes_old` a",
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `theme_weeks` (" +
                "`startEpochDay` INTEGER NOT NULL, `themeId` INTEGER NOT NULL, PRIMARY KEY(`startEpochDay`), " +
                "FOREIGN KEY(`themeId`) REFERENCES `week_themes`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_theme_weeks_themeId` ON `theme_weeks` (`themeId`)")
        db.execSQL(
            "INSERT INTO `theme_weeks` (`startEpochDay`, `themeId`) " +
                "SELECT `startEpochDay`, MIN(`id`) FROM `week_themes_old` GROUP BY `startEpochDay`",
        )
        db.execSQL("DROP TABLE `week_themes_old`")
    }
}

/** v6: Wochenthemen. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `week_themes` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `startEpochDay` INTEGER NOT NULL)",
        )
    }
}

/** v5: Wochentage, Monatstag und Monat für Serien. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tasks ADD COLUMN repeatWeekdays INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE tasks ADD COLUMN repeatMonthDay INTEGER")
        db.execSQL("ALTER TABLE tasks ADD COLUMN repeatMonth INTEGER")
    }
}

/** v4: Notizen je Liste. SQL entspricht dem, was Room für [ListNote] erzeugt. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `list_notes` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `listId` INTEGER NOT NULL, " +
                "`title` TEXT NOT NULL, `body` TEXT NOT NULL, `updatedAt` INTEGER NOT NULL, " +
                "FOREIGN KEY(`listId`) REFERENCES `task_lists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_list_notes_listId` ON `list_notes` (`listId`)")
    }
}

/** v3: Enddatum für Serien. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE tasks ADD COLUMN repeatUntil INTEGER")
    }
}

/** v2: Listensymbol und Wiederholung. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE task_lists ADD COLUMN icon TEXT NOT NULL DEFAULT 'LIST'")
        db.execSQL("ALTER TABLE tasks ADD COLUMN repeat INTEGER NOT NULL DEFAULT 0")
    }
}

@Database(
    entities = [TaskList::class, Task::class, ChecklistItem::class, Tag::class, TaskTagCrossRef::class, ListNote::class, WeekTheme::class, ThemeWeek::class, ThemeDefinition::class],
    version = 8,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class PlanerDatabase : RoomDatabase() {
    abstract fun taskListDao(): TaskListDao
    abstract fun taskDao(): TaskDao
    abstract fun checklistDao(): ChecklistDao
    abstract fun tagDao(): TagDao
    abstract fun listNoteDao(): ListNoteDao
    abstract fun weekThemeDao(): WeekThemeDao

    companion object {
        fun create(context: Context): PlanerDatabase =
            Room.databaseBuilder(context, PlanerDatabase::class.java, "planer.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
                .build()
    }
}
