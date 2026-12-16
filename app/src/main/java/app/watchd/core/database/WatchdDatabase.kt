package app.watchd.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [UpNextEntity::class, UpcomingEntity::class, WatchlistEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class WatchdDatabase : RoomDatabase() {
    abstract fun progressDao(): ProgressDao
}
