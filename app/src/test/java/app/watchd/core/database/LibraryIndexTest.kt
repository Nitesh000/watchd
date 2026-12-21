package app.watchd.core.database

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import app.watchd.core.data.library.ftsQuery
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class LibraryIndexTest {
    private val context: android.content.Context = RuntimeEnvironment.getApplication()

    private fun row(key: String, title: String, touched: Long = 0, at: Long = 1) =
        LibraryEntity(
            key,
            key.substringBefore(
                ':',
            ),
            title, null, null, key.substringAfter(':').toLong(), "history", touched, at,
        )

    @Test
    fun ftsQueryMatchesWordPrefixes() {
        assertEquals(""""spy*" "fam*"""", ftsQuery("Spy  fam!"))
        assertEquals(""""pokémon*"""", ftsQuery("Pokémon"))
        assertNull(ftsQuery("  -- "))
    }

    @Test
    fun searchesByWordPrefixAndReplacesSnapshots() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, WatchdDatabase::class.java).allowMainThreadQueries().build()
        val dao = db.libraryDao()
        dao.replaceAll(
            listOf(row("tv:1", "Spy x Family"), row("tv:2", "Family Guy"), row("movie:3", "Spirited Away")),
            now = 1,
        )
        assertEquals(listOf("Spy x Family"), dao.search(ftsQuery("spy fam")!!, 10).map { it.title })
        assertEquals(setOf("Spy x Family", "Spirited Away"), dao.search(ftsQuery("sp")!!, 10).map { it.title }.toSet())
        // A new snapshot updates titles in place and drops what's gone.
        dao.replaceAll(listOf(row("tv:1", "SPY×FAMILY", at = 2), row("movie:3", "Spirited Away", at = 2)), now = 2)
        assertEquals(2, dao.count())
        assertTrue(dao.search(ftsQuery("guy")!!, 10).isEmpty())
        assertEquals(listOf("SPY×FAMILY"), dao.search(ftsQuery("family")!!, 10).map { it.title })
        db.close()
    }

    @Test
    fun staysFastWithALargeLibrary() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(context, WatchdDatabase::class.java).allowMainThreadQueries().build()
        val dao = db.libraryDao()
        val words = listOf("Dark", "Star", "Night", "Moon", "River", "Ghost", "Iron", "Silver", "Blue", "Last")
        val rows = (1..200_000L).map { i ->
            row("tv:$i", "${words[(i % 10).toInt()]} ${words[(i / 10 % 10).toInt()]} Chronicle $i", touched = i)
        }
        dao.replaceAll(rows, now = 1)
        dao.search(ftsQuery("ghost")!!, 20) // warm up
        val start = System.nanoTime()
        val hits = dao.search(ftsQuery("chron 199999")!!, 20)
        val ms = (System.nanoTime() - start) / 1_000_000
        assertEquals(listOf("tv:199999"), hits.map { it.key })
        assertTrue("search took $ms ms", ms < 200)
        db.close()
    }

    @Test
    fun migratesFromVersion4() {
        val file = context.getDatabasePath("migrate-test.db").also {
            it.parentFile?.mkdirs()
            it.delete()
        }
        val schema = Json.parseToJsonElement(File("schemas/app.watchd.core.database.WatchdDatabase/4.json").readText())
            .jsonObject["database"]!!.jsonObject
        SQLiteDatabase.openOrCreateDatabase(file, null).use { sql ->
            schema["entities"]!!.jsonArray.forEach { entity ->
                val table = entity.jsonObject["tableName"]!!.jsonPrimitive.content
                sql.execSQL(entity.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                entity.jsonObject["indices"]?.jsonArray?.forEach { index ->
                    sql.execSQL(index.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                }
            }
            schema["setupQueries"]!!.jsonArray.forEach { sql.execSQL(it.jsonPrimitive.content) }
            sql.execSQL(
                "INSERT INTO history VALUES (1, 1000, 'episode', 10, 20, NULL, 'Frieren', 2023, 1, 1, 24, 'anime')",
            )
            sql.version = 4
        }
        val db = Room.databaseBuilder(context, WatchdDatabase::class.java, file.absolutePath)
            .addMigrations(WatchdDatabase.MIGRATION_3_4, WatchdDatabase.MIGRATION_4_5)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            assertEquals(1, db.historyDao().all().size)
            db.libraryDao().replaceAll(listOf(row("tv:20", "Frieren")), now = 1)
            assertEquals(1, db.libraryDao().search(ftsQuery("fri")!!, 5).size)
        }
        db.close()
    }
}
