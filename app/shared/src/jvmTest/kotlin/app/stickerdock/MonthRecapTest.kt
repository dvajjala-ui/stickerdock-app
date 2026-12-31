package app.stickerdock

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.stickerdock.core.LocalDates
import app.stickerdock.core.Rating
import app.stickerdock.db.StickerDatabase
import app.stickerdock.library.AddResult
import app.stickerdock.library.Library
import app.stickerdock.library.Origin
import app.stickerdock.library.StickerFiles
import app.stickerdock.library.StickerMonth
import app.stickerdock.ui.MonthRecap
import java.util.Properties
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The month in stickers (owner, 9 Dec, TODO 13): what is counted, when Home shows it, and what it says. */
class MonthRecapTest {
    private class MemoryFiles : StickerFiles {
        val data = mutableMapOf<String, ByteArray>()
        override fun write(id: String, bytes: ByteArray) { data[id] = bytes }
        override fun read(id: String) = data[id]
        override fun delete(id: String) { data.remove(id) }
        override fun path(id: String) = "/mem/$id.webp"
    }

    private val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties().apply { put("foreign_keys", "true") })
    private var clock = 0L
    private var seq = 0
    private val lib by lazy {
        StickerDatabase.Schema.create(driver)
        Library(StickerDatabase(driver), MemoryFiles(), now = { clock }, newId = { "id-${++seq}" })
    }

    /** Noon on that day, on this computer's clock. */
    private fun at(year: Int, month: Int, day: Int) {
        clock = java.time.LocalDateTime.of(year, month, day, 12, 0).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    private fun sticker(salt: Int, rating: Rating = Rating.GENERAL, vault: Boolean = false) =
        (lib.addSticker(TestWebp.vp8(salt = salt), Origin.IMPORT, label = "S$salt", rating = rating, vault = vault) as AddResult.Added).id

    @Test fun usesCountInTheMonthTheyHappened() {
        at(2026, 11, 30); val a = sticker(1); val b = sticker(2)
        lib.markUsed(a)
        at(2026, 12, 1); lib.markUsed(b); val c = sticker(3)
        at(2026, 12, 31); lib.markUsed(b); lib.markUsed(b); lib.markUsed(c)
        at(2027, 1, 1); lib.markUsed(a); lib.markUsed(c)

        val december = lib.month(202612)
        assertEquals(StickerMonth(202612, used = 2, sends = 4, added = 1, busiest = 20261231, top = listOf(lib.sticker(b)!!, lib.sticker(c)!!)), december)
        assertEquals(1, lib.month(202611).used)
        assertNull(lib.month(202611).busiest, "one day is no busiest day")
        assertEquals(listOf(202701, 202612, 202611), lib.usedMonths())
        assertEquals(0, lib.month(202610).used)
    }

    @Test fun theVaultDeletedStickersAnd18PlusStayOut() {
        at(2026, 12, 10)
        val open = sticker(1); val gone = sticker(2); val adult = sticker(3, Rating.ADULT); val hidden = sticker(4, vault = true)
        listOf(open, gone, adult, hidden).forEach(lib::markUsed)
        lib.deleteStickers(listOf(gone))
        assertEquals(listOf(open), lib.month(202612).top.map { it.id })
        assertEquals(setOf(open, adult), lib.month(202612, includeAdult = true).top.map { it.id }.toSet())
        lib.undoDelete(listOf(gone))
        assertEquals(2, lib.month(202612).used, "bringing it back brings its uses back")
        lib.deleteStickersForever(listOf(gone))
        assertEquals(0L, count("SELECT COUNT(*) FROM sticker_use WHERE sticker_id = '$gone'"), "gone for good takes its uses along")
        lib.markUsed("nobody")
        assertEquals(1, lib.month(202612).used)
    }

    @Test fun aLibraryFromBeforeKeepsItsLastUsesWithoutMakingUpHowOften() {
        StickerDatabase.Schema.create(driver)
        driver.execute(null, "DROP TABLE sticker_use", 0)
        at(2026, 12, 5)
        driver.execute(null, "INSERT INTO sticker(id,sha256,kind,byte_size,origin,created_at,updated_at,use_count,last_used_at) VALUES " +
            "('old','h','STATIC',1,'IMPORT',1,1,9,$clock),('never','n','STATIC',1,'IMPORT',1,1,0,NULL)", 0)
        StickerDatabase.Schema.migrate(driver, 10, StickerDatabase.Schema.version)
        val old = Library(StickerDatabase(driver), MemoryFiles(), now = { clock }, newId = { "new" })
        val month = old.month(202612)
        assertEquals(listOf(1, listOf("old")), listOf(month.used, month.top.map { it.id }))
        assertNull(month.sends)
        assertEquals("You used 1 sticker", MonthRecap.line(month))
        at(2026, 12, 5); old.markUsed("old")
        assertNull(old.month(202612).sends, "used again on the day of the update: how often that day stays unknown")
        at(2027, 1, 2); old.markUsed("old"); old.markUsed("old")
        assertEquals(2L, old.month(202701).sends)
    }

    @Test fun homeShowsLastMonthInTheFirstWeekUntilItsX() {
        assertEquals(202612, MonthRecap.due(LocalDates.Day(2027, 1, 1)))
        assertEquals(202701, MonthRecap.due(LocalDates.Day(2027, 2, 7)))
        assertNull(MonthRecap.due(LocalDates.Day(2027, 1, 8)))
        val prefs = object : app.stickerdock.host.Prefs {
            val map = mutableMapOf<String, String?>()
            override fun getBoolean(key: String, default: Boolean) = default
            override fun putBoolean(key: String, value: Boolean) {}
            override fun getString(key: String) = map[key]
            override fun putString(key: String, value: String?) { map[key] = value }
        }
        at(2026, 12, 20)
        val ids = (1..3).map { sticker(it) }
        ids.take(2).forEach(lib::markUsed)
        at(2027, 1, 3)
        assertNull(MonthRecap.load(prefs, lib, false), "two stickers are a quiet month")
        at(2026, 12, 21); lib.markUsed(ids[2]); at(2027, 1, 3)
        assertEquals(202612, MonthRecap.load(prefs, lib, false)?.month)
        MonthRecap.close(prefs, 202612)
        assertNull(MonthRecap.load(prefs, lib, false))
    }

    @Test fun itSaysWhatIsKnownAndNothingElse() {
        val month = StickerMonth(202612, used = 12, sends = 40, added = 3, busiest = 20261224, top = emptyList())
        assertEquals("December 2026", MonthRecap.name(202612))
        assertEquals("You used 12 stickers 40 times", MonthRecap.line(month))
        assertEquals(listOf("3 new stickers saved", "Busiest day: 24 Dec"), MonthRecap.facts(month))
        assertEquals(emptyList(), MonthRecap.facts(month.copy(added = 0, busiest = null)))
    }

    private fun count(sql: String): Long =
        driver.executeQuery(null, sql, { cursor -> cursor.next(); app.cash.sqldelight.db.QueryResult.Value(cursor.getLong(0)!!) }, 0).value
}
