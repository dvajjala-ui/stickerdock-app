package app.stickerdock.create

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import app.stickerdock.core.OggOpus
import app.stickerdock.core.SoundFormat
import app.stickerdock.core.StickerKind
import app.stickerdock.core.StickerRules
import app.stickerdock.core.Webp
import app.stickerdock.library.StickerSound
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.Image

/** A moving sticker opened and changed again (task 39). */
class ClipAgainTest {
    private val tools = SkiaTools()

    private object Clip : MovingClip {
        override val durationMs = 4_000L
        override fun frame(ms: Long, side: Int, exact: Boolean) = SkiaTools.photo(side * 3 / 4, side, mood = ((ms / 100) % 8) / 8f)
    }

    private fun pixels(image: ImageBitmap) = IntArray(image.width * image.height).also { image.readPixels(it) }
    private fun near(a: Int, b: Int) = listOf(16, 8, 0).sumOf { abs((a shr it and 0xFF) - (b shr it and 0xFF)) } < 60

    @Test fun theCopyHasNoWordsAndLooksTheSameWhenItIsUsedAgain() {
        val words = CreateRecipe("Kya baat hai")
        val made = assertIs<StickerFit.Moving.Made>(StickerMaking.moving(tools, Clip, 1_000, 1_000, words, keep = true))
        val copy = assertNotNull(made.plain)
        assertTrue(copy.size <= ClipAgain.MAX_BYTES)
        assertEquals(1_000, Webp.inspect(copy)?.durationMs)
        assertNull(assertIs<StickerFit.Moving.Made>(StickerMaking.moving(tools, Clip, 1_000, 1_000, words)).plain, "only when asked for")

        // Without words, what is made from the copy stands exactly where the clip itself would: no second margin.
        val straight = WebpClip(assertIs<StickerFit.Moving.Made>(StickerMaking.moving(tools, Clip, 1_000, 1_000, CreateRecipe())).bytes)
        val again = WebpClip(assertIs<StickerFit.Moving.Made>(StickerMaking.moving(tools, WebpClip(copy), 0, 1_000, CreateRecipe())).bytes)
        listOf(0L, 500L, 900L).forEach { ms ->
            val a = pixels(straight.frame(ms, 512, true)); val b = pixels(again.frame(ms, 512, true))
            val same = a.indices.count { near(a[it], b[it]) && abs((a[it] ushr 24) - (b[it] ushr 24)) < 100 }
            assertTrue(same > a.size * 0.97, "$ms ms: $same of ${a.size} alike")
        }
    }

    @Test fun theFileKeepsThePartThatWasChosen() {
        val gif = byteArrayOf(1, 2, 3)
        val own = assertNotNull(EditFile.decode(ClipAgain.file(CreateRecipe("Wah"), 300, 1_500, gif, null)!!.encode()))
        assertEquals(listOf(true, 300L, 1_500L), listOf(own.edit.moving, own.edit.fromMs, own.edit.toMs))
        assertEquals("Wah", ClipAgain.recipe(own.edit).caption)
        assertContentEquals(gif, own.picture)
        val copy = assertIs<StickerFit.Moving.Made>(StickerMaking.moving(tools, Clip, 2_000, 700, CreateRecipe(), keep = true)).plain
        val cut = assertNotNull(ClipAgain.file(CreateRecipe(), 2_000, 2_700, null, copy)).edit
        assertEquals(0L to 700L, cut.fromMs to cut.toMs, "a copy only holds the chosen part")
        assertNull(ClipAgain.file(CreateRecipe(), 0, 700, null, null))
        assertEquals(false, SavedEdit().moving, "stickers kept before this are stills")
    }

    /** Packets of 20 ms, each with its own number in it. */
    private fun sound(packets: Int) = OggOpus.write(List(packets) { byteArrayOf(0x78, it.toByte(), 7) }, preSkip = 312)
        .let { StickerSound("a", "b", SoundFormat.OPUS, assertNotNull(OggOpus.durationMs(it)), it) }
    private fun part(from: Long, to: Long) = SavedEdit(moving = true, fromMs = from, toMs = to)

    @Test fun theSoundIsCutWithTheClip() {
        val whole = sound(100) // 1993 ms
        assertContentEquals(whole.bytes, ClipAgain.sound(whole, part(0, 2_000), part(0, 2_000)))
        val cut = assertNotNull(ClipAgain.sound(whole, part(0, 2_000), part(500, 1_500)))
        assertTrue(assertNotNull(OggOpus.durationMs(cut)) in 1_000..1_020)
        // 500 ms and the 6.5 ms before them: heard from packet 25, decoded from four packets earlier.
        val preSkip = (cut[38].toInt() and 255) or ((cut[39].toInt() and 255) shl 8)
        val first = assertNotNull(cut.toList().windowed(3).firstOrNull { it[0] == 0x78.toByte() && it[2] == 7.toByte() })[1].toInt()
        assertEquals(312 + 500 * 48, first * 960 + preSkip, "to the sample")
        assertTrue(preSkip >= 80 * 48)
        val end = assertNotNull(ClipAgain.sound(whole, part(0, 2_000), part(1_600, 2_000)))
        assertTrue(assertNotNull(OggOpus.durationMs(end)) in 390..400)
        assertNull(ClipAgain.sound(sound(30), part(0, 2_000), part(1_000, 2_000)), "nothing is heard that late")
        assertContentEquals(whole.bytes, ClipAgain.sound(whole, part(0, 1_000), part(500, 1_000)), "longer than the clip, so added by hand")
        val music = StickerSound("a", "b", SoundFormat.M4A, 1_000, byteArrayOf(1))
        assertContentEquals(music.bytes, ClipAgain.sound(music, part(0, 1_000), part(500, 1_000)), "this kind can't be cut")
    }

    @Test fun aCutOfALongSoundIsStillOneWhatsAppTakes() {
        val long = OggOpus.write(List(480) { ByteArray(400).also { p -> p[0] = 0x78 } }, preSkip = 312)
        val cut = assertNotNull(OggOpus.packets(long)?.cut(1_000, 5_000))
        assertNull(app.stickerdock.core.SoundRules.problem(cut))
        assertNull(OggOpus.packets(long.copyOf(long.size - 1)))
    }
}

/** A moving WebP opened as a clip, as both phones do it. */
internal class WebpClip(bytes: ByteArray, override val file: ByteArray? = null) : MovingClip {
    private val codec = Codec.makeFromData(Data.makeFromBytes(bytes))
    private val durations = codec.framesInfo.map { it.duration }
    override val durationMs = durations.sumOf { it.toLong() }
    override fun frame(ms: Long, side: Int, exact: Boolean): ImageBitmap {
        val bitmap = Bitmap().apply { allocPixels(codec.imageInfo) }
        codec.readPixels(bitmap, ClipMath.frameAt(ms, durations))
        return Image.makeFromBitmap(bitmap).toComposeImageBitmap()
    }
}
