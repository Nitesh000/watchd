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
    ],
    version = 4,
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
    }

    abstract fun progressDao(): ProgressDao
    abstract fun animeMappingDao(): AnimeMappingDao
    abstract fun historyDao(): HistoryDao
}
