package app.watchd.core.di

import android.content.Context
import androidx.room.Room
import app.watchd.core.database.AnimeMappingDao
import app.watchd.core.database.HistoryDao
import app.watchd.core.database.LibraryDao
import app.watchd.core.database.ProgressDao
import app.watchd.core.database.WatchdDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): WatchdDatabase =
        Room.databaseBuilder(context, WatchdDatabase::class.java, "watchd.db")
            .addMigrations(WatchdDatabase.MIGRATION_3_4, WatchdDatabase.MIGRATION_4_5)
            // Everything in the database is a cache of Trakt/TMDB/AniList data, so it is safe to rebuild.
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides
    fun progressDao(db: WatchdDatabase): ProgressDao = db.progressDao()

    @Provides
    fun animeMappingDao(db: WatchdDatabase): AnimeMappingDao = db.animeMappingDao()

    @Provides
    fun historyDao(db: WatchdDatabase): HistoryDao = db.historyDao()

    @Provides
    fun libraryDao(db: WatchdDatabase): LibraryDao = db.libraryDao()
}
