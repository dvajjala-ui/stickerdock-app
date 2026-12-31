package app.stickerdock

import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import app.stickerdock.core.OggOpus
import app.stickerdock.core.SoundFormat
import app.stickerdock.core.SoundPcm
import app.stickerdock.core.SoundRules
import app.stickerdock.core.StickerKind
import app.stickerdock.db.StickerDatabase
import app.stickerdock.library.AddResult
import app.stickerdock.library.Library
import app.stickerdock.library.Origin
import app.stickerdock.library.StickerFiles
import java.util.Properties
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** WhatsApp refuses a whole pack over one bad sound, so these rules have to be at least as strict as its own. */
class StickerSoundTest {
    private fun file(name: String) = requireNotNull(javaClass.getResourceAsStream("/sounds/$name")).readBytes()
    /** Packets of 20 ms with [salt] in them: the container does not care what is inside. */
    private fun packets(count: Int, salt: Int = 0, size: Int = 80) = List(count) { i -> ByteArray(size) { (it + i + salt).toByte() }.also { it[0] = 0x78 } }

    @Test fun realFilesAreRead() {
        val opus = assertNotNull(SoundRules.inspect(file("tone.opus")))
        assertEquals(SoundFormat.OPUS, opus.format)
        assertTrue(opus.durationMs in 1190..1210, "${opus.durationMs}")
        assertNull(SoundRules.problem(file("tone.opus")))
        val m4a = assertNotNull(SoundRules.inspect(file("tone.m4a")))
        assertEquals(SoundFormat.M4A, m4a.format)
        assertTrue(m4a.durationMs in 580..680, "${m4a.durationMs}")
    }

    @Test fun whatWhatsAppRefusesIsRefusedFirst() {
        assertNotNull(SoundRules.problem(file("edit-list.m4a")))
        assertEquals("The sound must be 10 seconds or shorter", SoundRules.problem(file("eleven-seconds.opus")))
        assertNotNull(SoundRules.problem(ByteArray(0)))
        assertNotNull(SoundRules.problem("not a sound at all, only words in a file".encodeToByteArray()))
        assertTrue("too large" in SoundRules.problem(ByteArray(SoundRules.MAX_BYTES + 1)).orEmpty())
        val good = file("tone.opus")
        assertNotNull(SoundRules.problem(good.copyOf(good.size - 100)), "cut off")
        assertNotNull(SoundRules.problem(good.copyOf().also { it[good.size / 2] = (it[good.size / 2] + 1).toByte() }), "damaged")
    }

    @Test fun ourOwnFilesHaveNoGapAndTheRightLength() {
        for (count in listOf(1, 49, 50, 51, 175, 495)) {
            val bytes = OggOpus.write(packets(count), preSkip = 312)
            assertEquals((count * 960 - 312) * 1000 / 48_000, OggOpus.durationMs(bytes), "$count packets")
            assertNull(SoundRules.problem(bytes))
        }
        assertNotNull(OggOpus.durationMs(OggOpus.write(packets(60, size = 255), 312)), "a packet of exactly one full segment")
        assertNotNull(OggOpus.durationMs(OggOpus.write(packets(60, size = 1200), 312)), "more segments than one page holds")
        // Packets that say 40 ms between two pages of a file whose time only counts 20 is what a gap looks like.
        val short = OggOpus.write(packets(100), 312)
        val long = OggOpus.write(packets(100).map { p -> p.copyOf().also { it[0] = 0x79 } }, 312)
        val firstPage = OggOpus.write(packets(1), 312).size - (27 + 1 + 80)
        val page = (short.size - firstPage) / 2
        assertNull(OggOpus.durationMs(short.copyOf(firstPage + page) + long.copyOfRange(firstPage + page, long.size)))
    }

    @Test fun soundIsMadeShortMonoAndEvenlyLoud() {
        fun tone(rate: Int, seconds: Double, loud: Double, channels: Int) = ShortArray((rate * seconds).toInt() * channels) {
            (sin(2 * PI * 440 * (it / channels) / rate) * loud * 32767).toInt().toShort()
        }
        val quiet = assertNotNull(SoundPcm.prepare(tone(44_100, 1.0, 0.03, 2), 2, 44_100))
        assertTrue(abs(quiet.size - 48_000) <= 2, "${quiet.size}")
        fun rms(s: ShortArray) = sqrt(s.sumOf { (it / 32768.0) * (it / 32768.0) } / s.size)
        assertTrue(rms(quiet) in 0.12..0.18, "${rms(quiet)}")
        assertTrue(rms(assertNotNull(SoundPcm.prepare(tone(48_000, 1.0, 0.9, 1), 1, 48_000))) in 0.12..0.18)
        assertEquals(0, quiet.last().toInt() / 1000, "fades out, so that it does not click")
        assertEquals(SoundRules.MAKE_MS * 48, assertNotNull(SoundPcm.prepare(tone(48_000, 14.0, 0.3, 1), 1, 48_000)).size)
        assertNull(SoundPcm.prepare(ShortArray(48_000), 1, 48_000), "silence")
        assertNull(SoundPcm.prepare(tone(48_000, 0.02, 0.3, 1), 1, 48_000), "a click")
    }

    @Test fun onlyNewEnoughWhatsAppPlaysThem() {
        assertEquals(false, SoundRules.plays("2.26.39.74"))
        assertEquals(false, SoundRules.plays("2.26.48.9"))
        assertEquals(true, SoundRules.plays("2.26.48.10"))
        assertEquals(true, SoundRules.plays("2.27.1.3"))
        assertEquals(true, SoundRules.plays("3.0.0"))
        assertNull(SoundRules.plays("beta")); assertNull(SoundRules.plays(null))
    }

    // ---------------- in the library ----------------

    private class MemoryFiles : StickerFiles {
        val data = mutableMapOf<String, ByteArray>()
        override fun write(id: String, bytes: ByteArray) { data[id] = bytes }
        override fun read(id: String) = data[id]
        override fun delete(id: String) { data.remove(id) }
        override fun path(id: String) = "/mem/$id.webp"
    }

    private var clock = 1_000L
    private var seq = 0
    private val lib = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties().apply { put("foreign_keys", "true") }).let {
        StickerDatabase.Schema.create(it)
        Library(StickerDatabase(it), MemoryFiles(), now = { clock++ }, newId = { "id-${++seq}" })
    }
    private fun sticker(salt: Int) = (lib.addSticker(TestWebp.vp8(salt = salt), Origin.CREATE) as AddResult.Added).id

    @Test fun aSoundRaisesThePackVersionAndGetsANewNameWhenItChanges() {
        val ids = (1..3).map(::sticker)
        val pack = lib.createPack("Loud", StickerKind.STATIC).also { lib.addToPack(it, ids) }
        val before = lib.pack(pack)!!.dataVersion
        assertNull(lib.setSound(ids[0], OggOpus.write(packets(50), 312)))
        val first = lib.packSounds(pack)
        assertEquals(setOf(ids[0]), first.keys)
        assertEquals(lib.sound(ids[0])!!.fileName, first[ids[0]])
        assertTrue(lib.pack(pack)!!.dataVersion > before, "WhatsApp reads the pack again only for a higher version")

        assertNull(lib.setSound(ids[0], OggOpus.write(packets(50, salt = 9), 312)))
        assertNotEquals(first[ids[0]], lib.packSounds(pack)[ids[0]])
        val changed = lib.pack(pack)!!.dataVersion
        lib.removeSound(ids[0])
        assertTrue(lib.packSounds(pack).isEmpty() && lib.pack(pack)!!.dataVersion > changed)
    }

    @Test fun aLibraryFromBeforeSoundsKeepsItsStickersAndCanHaveThem() {
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY, Properties().apply { put("foreign_keys", "true") })
        StickerDatabase.Schema.create(driver)
        driver.execute(null, "DROP TABLE sticker_sound", 0)
        driver.execute(null, "DROP TABLE excluded_sticker", 0)   // v9 table, newer than sounds; a before-sounds library has neither
        driver.execute(null, "DROP TABLE sticker_use", 0)        // v11 table, newer than sounds
        driver.execute(null, "DROP TABLE library_reset", 0)      // v10 table, newer than sounds
        driver.execute(null, "INSERT INTO sticker(id,sha256,kind,byte_size,origin,created_at,updated_at) VALUES ('old','h','STATIC',1,'IMPORT',1,1)", 0)
        StickerDatabase.Schema.migrate(driver, 7, StickerDatabase.Schema.version)
        val old = Library(StickerDatabase(driver), MemoryFiles(), now = { 1L }, newId = { "new" })
        assertNull(old.sound("old"))
        assertNull(old.setSound("old", OggOpus.write(packets(50), 312)))
        assertNotNull(old.sound("old"))
    }

    @Test fun aBadSoundLeavesTheOldOneAlone() {
        val id = sticker(1)
        val good = OggOpus.write(packets(50), 312)
        assertNull(lib.setSound(id, good))
        assertNotNull(lib.setSound(id, file("eleven-seconds.opus")))
        assertContentEquals(good, lib.sound(id)!!.bytes)
        assertEquals("This sticker is gone", lib.setSound("nobody", good))
    }

    @Test fun mergingCopiesKeepsTheSoundAndUndoGivesItBack() {
        val (keeper, copy) = sticker(1) to sticker(2)
        val sound = OggOpus.write(packets(50), 312)
        lib.setSound(copy, sound)
        val merged = lib.mergeDuplicates(keeper, listOf(copy))
        assertContentEquals(sound, lib.sound(keeper)!!.bytes)
        lib.undoMerge(merged)
        assertNull(lib.sound(keeper))
        assertContentEquals(sound, lib.sound(copy)!!.bytes)
    }

    @Test fun aSoundOutlivesUndoAndGoesWithTheStickerForGood() {
        val id = sticker(1)
        lib.setSound(id, OggOpus.write(packets(50), 312))
        lib.deleteStickers(listOf(id)); lib.undoDelete(listOf(id))
        assertNotNull(lib.sound(id))
        lib.deleteStickers(listOf(id)); lib.purgeDeleted(Long.MAX_VALUE)
        assertNull(lib.sound(id))
        assertFalse(lib.stickers(app.stickerdock.library.StickerFilter()).any { it.id == id })
    }
}
