package app.watchd.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [UpNextEntity::class, UpcomingEntity::class, WatchlistEntity::class, AnimeMappingEntity::class],
    version = 2,
    exportSchema = true,
)
abstract class WatchdDatabase : RoomDatabase() {
    abstract fun progressDao(): ProgressDao
    abstract fun animeMappingDao(): AnimeMappingDao
}
