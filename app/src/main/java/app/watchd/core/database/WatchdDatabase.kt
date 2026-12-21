package app.watchd.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        UpNextEntity::class,
        UpcomingEntity::class,
        WatchlistEntity::class,
        AnimeMappingEntity::class,
        HistoryEntity::class,
        LibraryEntity::class,
        LibraryFts::class,
    ],
    version = 5,
    exportSchema = true,
)
abstract class WatchdDatabase : RoomDatabase() {
    companion object {
        /** 4 adds up_next.runtime; keeping the rest of the cache (history especially) saves a full resync. */
        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE up_next ADD COLUMN runtime INTEGER")
            }
        }

        /** 5 adds the library table and its full-text index for instant local search. */
        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                LIBRARY_SQL.forEach(db::execSQL)
            }
        }

        private val LIBRARY_SQL = listOf(
            "CREATE TABLE IF NOT EXISTS `library` (`key` TEXT NOT NULL, `kind` TEXT NOT NULL, `title` TEXT NOT NULL, " +
                "`year` INTEGER, `posterUrl` TEXT, `externalId` INTEGER NOT NULL, `source` TEXT NOT NULL, " +
                "`touchedAt` INTEGER NOT NULL, `indexedAt` INTEGER NOT NULL, PRIMARY KEY(`key`))",
            "CREATE VIRTUAL TABLE IF NOT EXISTS `library_fts` " +
                "USING FTS4(`title` TEXT NOT NULL, tokenize=unicode61, content=`library`)",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_library_fts_BEFORE_UPDATE BEFORE UPDATE ON `library` " +
                "BEGIN DELETE FROM `library_fts` WHERE `docid`=OLD.`rowid`; END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_library_fts_BEFORE_DELETE BEFORE DELETE ON `library` " +
                "BEGIN DELETE FROM `library_fts` WHERE `docid`=OLD.`rowid`; END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_library_fts_AFTER_UPDATE AFTER UPDATE ON `library` " +
                "BEGIN INSERT INTO `library_fts`(`docid`, `title`) VALUES (NEW.`rowid`, NEW.`title`); END",
            "CREATE TRIGGER IF NOT EXISTS room_fts_content_sync_library_fts_AFTER_INSERT AFTER INSERT ON `library` " +
                "BEGIN INSERT INTO `library_fts`(`docid`, `title`) VALUES (NEW.`rowid`, NEW.`title`); END",
        )
    }

    abstract fun progressDao(): ProgressDao
    abstract fun animeMappingDao(): AnimeMappingDao
    abstract fun historyDao(): HistoryDao
    abstract fun libraryDao(): LibraryDao
}
