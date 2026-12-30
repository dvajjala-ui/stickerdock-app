package app.stickerdock.create

import androidx.compose.runtime.saveable.SaverScope
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import app.stickerdock.core.FrameRect
import app.stickerdock.core.StickerKind
import app.stickerdock.core.StickerRules
import app.stickerdock.core.Webp
import kotlin.math.abs
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.skia.Bitmap
import org.jetbrains.skia.Codec
import org.jetbrains.skia.Data
import org.jetbrains.skia.Image

/** Real stickers through Skia's real WebP encoder, the one the iPhone app uses, checked and decoded again. */
class StickerMakingTest {
    private val tools = SkiaTools()
    private val whole = FrameRect(0, 0, 512, 512)

    private fun cutOut(): Subject = Subject(StickerMaking.trim(assertNotNull(tools.cutOut(SkiaTools.photo()))), seeThrough = true)

    private fun pixels(image: ImageBitmap) = IntArray(image.width * image.height).also { image.readPixels(it) }

    private fun decode(webp: ByteArray) = Image.makeFromEncoded(webp).toComposeImageBitmap()

    private fun assertSticker(kind: StickerKind, bytes: ByteArray) =
        assertNull(StickerRules.problem(kind, Webp.inspect(bytes), bytes.size))

    @Test fun aCutOutWithOutlineAndCaptionIsAValidStillSticker() {
        val webp = assertNotNull(StickerMaking.still(tools, cutOut(), CreateRecipe(caption = "Kya baat hai!")))
        assertSticker(StickerKind.STATIC, webp)
        val info = assertNotNull(Webp.inspect(webp))
        assertTrue(info.hasAlpha, "the background stays clear")
        val back = decode(webp)
        SkiaTools.shot("still", back)
        val p = pixels(back)
        for (i in 0 until 512) for (edge in listOf(i, 15 * 512 + i, i * 512, i * 512 + 15, 497 * 512 + i, i * 512 + 497)) {
            assertTrue((p[edge] ushr 24) < 8, "WhatsApp's 16 px margin is clear at ${edge % 512},${edge / 512}")
        }
    }

    /** Condition for the pixels handed to Skia: soft white edges must stay white, not turn grey over a dark chat. */
    @Test fun theWhiteOutlineHasNoDarkFringe() {
        val webp = assertNotNull(StickerMaking.still(tools, cutOut(), CreateRecipe()))
        val p = pixels(decode(webp))
        val row = 200
        val edge = (0 until 512).first { (p[row * 512 + it] ushr 24) > 40 }
        val soft = (edge until edge + 8).map { p[row * 512 + it] }
        assertTrue(soft.any { (it ushr 24) < 255 } || (soft.first() ushr 24) == 255, "an edge was found")
        soft.forEach { c -> for (shift in 0..16 step 8) assertTrue(((c ushr shift) and 255) > 225, "edge colour ${c.toUInt().toString(16)}") }
    }

    /** What Skia does with quality 100 here: still lossy, so it only grows the file; the ladder starts below it. */
    @Test fun lowerQualityMeansASmallerFileAndNoProfileIsAdded() {
        val picture = StickerPainter.render(Subject(SkiaTools.photo(), false), CreateRecipe(), StickerPainter.Words(tools.measurer, CreateRecipe()))
        val sizes = listOf(100, 92, 62, 22).map { q ->
            val webp = assertNotNull(tools.encode(picture, whole, q))
            assertTrue(!webp.decodeToString(0, 4000.coerceAtMost(webp.size)).contains("ICCP"), "no colour profile at $q")
            assertTrue(webp.decodeToString(12, 16) != "VP8L", "lossy at $q")
            webp.size
        }
        assertEquals(sizes.sortedDescending(), sizes)
        println("quality 100, 92, 62, 22 → $sizes bytes")
    }

    /** The worst case, colour noise: comes back as null or fits, never as an oversized sticker. */
    @Test fun noiseIsNeverSavedOverTheLimit() {
        val random = Random(7)
        val noise = ImageBitmap(1024, 1024).also { StickerPainter.onto(it) {
            for (y in 0 until 1024 step 4) for (x in 0 until 1024 step 4)
                drawRect(Color(0xFF000000.toInt() or random.nextInt(0x1000000)), Offset(x.toFloat(), y.toFloat()), Size(4f, 4f))
        } }
        StickerMaking.still(tools, noise)?.let { assertSticker(StickerKind.STATIC, it) }
    }

    @Test fun aTextStickerAndEveryLookFit() {
        val sheet = ImageBitmap(4 * 256, 6 * 256)
        val subject = cutOut()
        val recipes = Look.ALL.map { it.applyTo(CreateRecipe()) } +
            CreateRecipe(textOnly = true, caption = "Chai peete hain yaar", stamp = "🔥", backdrop = Backdrop.SUNBURST) +
            Look.ALL.take(10).map { it.applyTo(CreateRecipe(textOnly = true, caption = "Supercalifragilistic mood")) } +
            CreateRecipe(textOnly = true, caption = "मन नहीं है", captionStyle = CaptionLook.LABEL)
        val shown = ImageBitmap(sheet.width, sheet.height)
        StickerPainter.onto(shown) {
            drawRect(Color(0xFF3A4A44))
            recipes.forEachIndexed { i, recipe ->
                val picture = StickerPainter.render(subject, recipe, StickerPainter.Words(tools.measurer, recipe), 256)
                drawImage(picture, Offset((i % 4) * 256f, (i / 4) * 256f))
            }
        }
        SkiaTools.shot("looks", shown)
        for (recipe in recipes) assertSticker(StickerKind.STATIC, assertNotNull(StickerMaking.still(tools, subject, recipe), recipe.toString()))
    }

    /** Long and Hindi words in every font, on a photo and alone: none may leave WhatsApp's margin or its size. */
    @Test fun everyFontStaysInsideTheSticker() {
        val words = listOf("Supercalifragilistic mood", "मन नहीं है", "Wah ji wah")
        val recipes = CaptionFont.labels.indices.flatMap { font ->
            words.flatMap { listOf(CreateRecipe(it, captionFont = font, captionScale = 1.6f), CreateRecipe(it, captionFont = font, textOnly = true)) }
        }
        val subject = cutOut()
        val shown = ImageBitmap(6 * 256, 4 * 256)
        StickerPainter.onto(shown) {
            drawRect(Color(0xFF3A4A44))
            recipes.forEachIndexed { i, recipe ->
                drawImage(StickerPainter.render(subject, recipe, StickerPainter.Words(tools.measurer, recipe), 256), Offset((i % 6) * 256f, (i / 6) * 256f))
            }
        }
        SkiaTools.shot("fonts", shown)
        for (recipe in recipes) assertSticker(StickerKind.STATIC, assertNotNull(StickerMaking.still(tools, subject, recipe), recipe.toString()))
    }

    /** Only what the line goes around stays, at its place; a tap or a straight line cuts nothing. */
    @Test fun aPhotoIsCutAlongALineDrawnByHand() {
        val photo = SkiaTools.photo()
        val line = listOf(Offset(100f, 100f), Offset(400f, 100f), Offset(400f, 500f), Offset(100f, 500f))
        val cut = pixels(Lasso.cut(photo, line)!!)
        val whole = pixels(photo)
        for (y in 0 until 800 step 7) for (x in 0 until 600 step 7) {
            val inside = x in 102..397 && y in 102..497
            val outside = x !in 98..401 || y !in 98..501
            if (inside) assertEquals(whole[y * 600 + x], cut[y * 600 + x], "kept at $x, $y") else if (outside) assertEquals(0, cut[y * 600 + x] ushr 24, "clear at $x, $y")
        }
        assertTrue(Lasso.encloses(line, 600, 800))
        assertTrue(Lasso.encloses(listOf(Offset(0f, 0f), Offset(300f, 300f), Offset(300f, 0f), Offset(0f, 300f)), 600, 800), "a line that crosses itself")
        assertTrue(!Lasso.encloses(listOf(Offset(5f, 5f)), 600, 800), "a tap")
        assertTrue(!Lasso.encloses(List(50) { Offset(it * 10f, it * 12f) }, 600, 800), "a straight line")
        assertNull(Lasso.cut(ImageBitmap(600, 800), line), "nothing there")
    }

    /** The second line stands across from the first, inside the margin, and changes sides with it. */
    @Test fun theSecondLineStandsAcrossFromTheFirst() {
        fun rows(recipe: CreateRecipe): Set<Int> {
            val p = pixels(StickerPainter.render(null, recipe, StickerPainter.Words(tools.measurer, recipe), 512))
            val inked = p.indices.filter { p[it] ushr 24 > 8 }
            assertTrue(inked.all { it % 512 in 15..496 && it / 512 in 15..496 }, "the margin is clear")
            return inked.map { it / 512 }.toSet()
        }
        val only = CreateRecipe(second = SecondLine("Bas kar"))
        assertTrue(rows(only).let { it.isNotEmpty() && it.all { y -> y < 200 } }, "above, when the first is below")
        assertTrue(rows(only.copy(captionAtTop = true)).all { it > 312 }, "below, when the first is above")
        // The big words of a text sticker make room for it.
        val text = CreateRecipe("Pagle bas kar de ab bahut ho gaya", textOnly = true, second = SecondLine("Haan ji"))
        val big = StickerPainter.Words(tools.measurer, text)
        assertTrue(big.second!!.holds(Offset(0.5f, 0.92f)) && !big.caption!!.holds(Offset(0.5f, 0.92f)))
        assertTrue(rows(text).max() > 440)
        val pulled = only.second.moved(StickerPainter.Words(tools.measurer, only).second!!.box, Offset(-3f, 3f), 9f)
        assertTrue(rows(only.copy(second = pulled)).min() > 200, "dragged down, and stopped at the margin")
    }

    /** An emoji is drawn where it was put, and never in WhatsApp's margin, even pulled into a corner at its largest. */
    @Test fun emojiAreDrawnWhereTheyWerePut() {
        fun inked(emoji: PlacedEmoji): List<Int> {
            val recipe = CreateRecipe(textOnly = true, emojis = listOf(emoji))
            val p = pixels(StickerPainter.render(null, recipe, StickerPainter.Words(tools.measurer, recipe), 512))
            return p.indices.filter { p[it] ushr 24 > 8 }
        }
        val left = inked(PlacedEmoji("🔥", 0.25f, 0.5f))
        assertTrue(left.isNotEmpty() && left.all { it % 512 < 256 }, "on the left half")
        for (pull in listOf(Offset(-1f, -1f), Offset(1f, 1f))) {
            val corner = inked(PlacedEmoji("🔥").moved(pull, 9f))
            assertTrue(corner.isNotEmpty() && corner.all { it % 512 in 15..496 && it / 512 in 15..496 }, "the margin is clear")
        }
        val two = listOf(PlacedEmoji("🔥", 0.5f, 0.5f), PlacedEmoji("😂", 0.55f, 0.5f))
        assertEquals(1, two.touched(Offset(0.52f, 0.5f)), "the one on top")
        assertNull(two.touched(Offset(0.1f, 0.1f)))
        assertEquals(two, two.moved(7, Offset(0.1f, 0f), 1f), "one that is gone moves nothing")
    }

    /** A line to every corner is seen, and WhatsApp's margin stays clear. */
    @Test fun drawnLinesAreSeenAndStayInsideTheMargin() {
        val cross = listOf(DrawnLine(2, Pen.WIDTHS.endInclusive, listOf(0f, 0f, 1f, 1f)), DrawnLine(6, 0.03f, listOf(1f, 0f, 0f, 1f)), DrawnLine(4, 0.08f, listOf(0.5f, 0.2f)))
        val recipe = CreateRecipe(textOnly = true, lines = cross)
        val p = pixels(StickerPainter.render(null, recipe, StickerPainter.Words(tools.measurer, recipe), 512))
        val inked = p.indices.filter { p[it] ushr 24 > 8 }
        assertTrue(inked.all { it % 512 in 15..496 && it / 512 in 15..496 }, "the margin is clear")
        assertEquals(0xFFE5322D.toInt(), p[100 * 512 + 100], "the red line")
        assertEquals(0xFFFFE14D.toInt(), p[102 * 512 + 256], "a tap is a dot")
        assertSticker(StickerKind.STATIC, assertNotNull(StickerMaking.still(tools, cutOut(), recipe.copy(textOnly = false))))
    }

    /** Words dragged as far as they go in every look: they move, and WhatsApp's 16 px margin stays clear. */
    @Test fun draggedWordsStopAtTheMargin() {
        for (style in CaptionLook.labels.indices) for (textOnly in listOf(false, true)) {
            val usual = CreateRecipe("Haan ji", captionStyle = style, textOnly = textOnly, captionScale = 0.7f)
            fun drawn(recipe: CreateRecipe) = pixels(StickerPainter.render(null, recipe, StickerPainter.Words(tools.measurer, recipe), 512))
            val before = drawn(usual)
            for ((x, y) in listOf(-1f to -1f, 1f to -1f, 1f to 1f, -1f to 1f)) {
                val moved = drawn(usual.copy(captionX = x, captionY = y))
                val inked = moved.indices.filter { moved[it] ushr 24 > 8 }
                val where = "style $style, text only $textOnly, to $x $y"
                assertTrue(inked.isNotEmpty() && !moved.contentEquals(before), where)
                assertTrue(inked.all { it % 512 in 15..496 && it / 512 in 15..496 }, "$where stays inside the margin")
                assertTrue(if (x < 0) inked.minOf { it % 512 } < 40 else inked.maxOf { it % 512 } > 472, "$where reaches the side")
            }
        }
    }

    /** A drag past the edge isn't remembered, so dragging back moves the words at once. */
    @Test fun aDragBackFromTheEdgeAnswersAtOnce() {
        val box = WordsBox(156f, 400f, 356f, 480f)
        val atEdge = box.movedX(0f, 3f)
        assertEquals((496f - 356f) / 512f, atEdge, 0.001f)
        assertEquals(atEdge - 0.1f, box.movedX(atEdge, -0.1f), 0.001f)
        assertTrue(box.holds(Offset(0.5f, 0.86f), 0f, 0f))
        assertFalse(box.holds(Offset(0.5f, 0.4f), 0f, 0f), "the photo above the words")
        assertTrue(box.holds(Offset(0.5f, 0.36f), 0f, -0.5f), "where the words were dragged to")
    }

    /** A talking face, 100 ms per frame unless [still]. */
    private class FakeClip(override val durationMs: Long = 2_000, private val still: Boolean = false, private val damagedAfter: Long = Long.MAX_VALUE) : MovingClip {
        var closed = false
        override fun frame(ms: Long, side: Int, exact: Boolean): ImageBitmap? =
            if (ms >= damagedAfter) null
            else SkiaTools.photo(side * 3 / 4, side, mood = if (still) 0f else abs((ms / 100) % 10 - 5) / 5f)
        override fun close() { closed = true }
    }

    @Test fun theFontReachesAMovingSticker() {
        val made = CaptionFont.labels.indices.map { font ->
            val recipe = CreateRecipe("Wah ji wah", captionFont = font, captionAtTop = true)
            assertIs<StickerFit.Moving.Made>(StickerMaking.moving(tools, FakeClip(), 0, 1_000, recipe)).bytes
        }
        made.forEach { assertSticker(StickerKind.ANIMATED, it) }
        assertFalse(made[CaptionFont.BOLD].contentEquals(made[CaptionFont.TYPEWRITER]), "typewriter letters look different")
    }

    @Test fun aClipBecomesAValidMovingStickerWithItsCaptionOnEveryFrame() {
        var last = 0 to 0
        val made = assertIs<StickerFit.Moving.Made>(StickerMaking.moving(tools, FakeClip(), 0, 2_000, CreateRecipe(caption = "Bolte raho")) { done, of -> last = done to of })
        assertSticker(StickerKind.ANIMATED, made.bytes)
        val info = assertNotNull(Webp.inspect(made.bytes))
        assertEquals(2_000, info.durationMs)
        assertNull(made.note, "nothing had to be given up")
        assertEquals(20, last.second)
        // Skia reads it back as an animation, and the last frame still has the caption at the bottom.
        val codec = Codec.makeFromData(Data.makeFromBytes(made.bytes))
        assertEquals(info.frames, codec.frameCount)
        val bitmap = Bitmap().apply { allocPixels(codec.imageInfo) }
        codec.readPixels(bitmap, codec.frameCount - 1)
        val frame = Image.makeFromBitmap(bitmap).toComposeImageBitmap()
        SkiaTools.shot("moving-last-frame", frame)
        val p = pixels(frame)
        assertTrue((420 until 490).any { y -> (100 until 412).any { x -> p[y * 512 + x] == -1 || (p[y * 512 + x] and 0xF0F0F0) == 0xF0F0F0 } }, "white words")
        println("moving sticker: ${made.bytes.size} bytes, ${info.frames} frames")
    }

    /** Drawing, emoji and both lines of words are on the first frame and still on the last. */
    @Test fun whatIsPutOnAClipIsOnEveryFrame() {
        val recipe = CreateRecipe("Neeche", second = SecondLine("Upar"), emojis = listOf(PlacedEmoji("🔥", 0.2f, 0.5f)),
            lines = listOf(DrawnLine(2, 0.06f, listOf(0.3f, 0.65f, 0.7f, 0.65f))))
        val made = assertIs<StickerFit.Moving.Made>(StickerMaking.moving(tools, FakeClip(), 0, 1_000, recipe))
        val plain = assertIs<StickerFit.Moving.Made>(StickerMaking.moving(tools, FakeClip(), 0, 1_000, CreateRecipe()))
        assertSticker(StickerKind.ANIMATED, made.bytes)
        fun frames(sticker: ByteArray): List<IntArray> {
            val codec = Codec.makeFromData(Data.makeFromBytes(sticker))
            return listOf(0, codec.frameCount - 1).map { at ->
                val bitmap = Bitmap().apply { allocPixels(codec.imageInfo) }
                codec.readPixels(bitmap, at)
                val frame = Image.makeFromBitmap(bitmap).toComposeImageBitmap()
                SkiaTools.shot("moving-dressed-$at", frame)
                pixels(frame)
            }
        }
        fun far(a: Int, b: Int) = listOf(16, 8, 0).sumOf { abs((a shr it and 0xFF) - (b shr it and 0xFF)) } > 120
        val bare = frames(plain.bytes)
        frames(made.bytes).forEachIndexed { i, p ->
            fun changed(x: IntRange, y: IntRange) = y.sumOf { row -> x.count { far(p[row * 512 + it], bare[i][row * 512 + it]) } }
            val line = p[(0.65f * 512).toInt() * 512 + 256]
            assertTrue((line shr 16 and 0xFF) > 180 && (line shr 8 and 0xFF) < 100 && (line and 0xFF) < 100, "the red line, frame $i")
            assertTrue(changed(60..140, 210..300) > 300, "the emoji, frame $i")
            assertTrue(changed(150..360, 18..90) > 300, "the second line, frame $i")
            assertTrue(changed(150..360, 420..494) > 300, "the first line, frame $i")
        }
        assertNull(StickerPainter.over(CreateRecipe(), StickerPainter.Words(tools.measurer, CreateRecipe())), "nothing to lay over a plain clip")
    }

    /** Android closes the screen in the background; what was put on the clip comes back. Its steps to undo don't. */
    @Test fun whatIsOnAClipSurvivesAClosedScreen() {
        val edit = ClipEdit()
        assertFalse(edit.changed)
        edit.edit(CreateRecipe("Wah", captionAtTop = true, captionScale = 1.2f, captionStyle = 1, captionFont = 2, captionX = 0.1f, captionY = 0.2f,
            emojis = listOf(PlacedEmoji("😂", 0.3f, 0.4f)), second = SecondLine("Ji", 0.8f, 0.1f, -0.1f)))
        edit.drawing = true
        edit.draw(DrawnLine(2, 0.05f, listOf(0.1f, 0.2f, 0.3f, 0.4f)))
        val back = with(ClipEdit.saver()) { restore(assertNotNull(SaverScope { true }.save(edit)))!! }
        assertEquals(edit.recipe, back.recipe)
        assertTrue(back.drawing && back.changed && !back.canUndo)
        edit.undo()
        assertEquals(emptyList(), edit.recipe.lines)
        assertEquals("Wah", edit.recipe.caption, "one line is one step")
    }

    @Test fun clipsThatCantWorkSayWhy() {
        val plain = CreateRecipe()
        assertIs<StickerFit.Moving.NoMotion>(StickerMaking.moving(tools, FakeClip(still = true), 0, 2_000, plain))
        assertIs<StickerFit.Moving.CantRead>(StickerMaking.moving(tools, FakeClip(damagedAfter = 0), 0, 2_000, plain))
        assertIs<StickerFit.Moving.NoEncoder>(StickerMaking.moving(SkiaTools(encoder = false), FakeClip(), 0, 2_000, plain))
        // Damaged from half way on: the last good picture stays, and the sticker is still made.
        assertIs<StickerFit.Moving.Made>(StickerMaking.moving(tools, FakeClip(damagedAfter = 1_000), 0, 2_000, plain))
    }

    @Test fun anImportedAnimationKeepsItsTiming() {
        val times = listOf(70, 130, 200, 100)
        val made = assertIs<StickerFit.Moving.Made>(StickerMaking.animation(tools, times) { SkiaTools.photo(240, 240, mood = it / 4f) })
        assertSticker(StickerKind.ANIMATED, made.bytes)
        assertEquals(500, Webp.inspect(made.bytes)?.durationMs)
    }

    @Test fun theBrushErasesAndBringsBack() {
        val photo = SkiaTools.photo(200, 200)
        val work = StickerMaking.copy(photo)
        val centre = BrushMath.Dot(100f, 100f)
        stamp(work, photo, erase = true, centre, radius = 30f)
        assertEquals(0, pixels(work)[100 * 200 + 100])
        assertEquals(pixels(photo)[10], pixels(work)[10], "outside the brush nothing changes")
        stamp(work, photo, erase = false, centre, radius = 20f)
        assertEquals(pixels(photo)[100 * 200 + 100], pixels(work)[100 * 200 + 100])
        assertEquals(0, pixels(work)[100 * 200 + 126], "only where the smaller brush went")
    }

    @Test fun trimCutsTheClearBorder() {
        val picture = ImageBitmap(100, 80).also { StickerPainter.onto(it) { drawRect(Color.Red, Offset(20f, 10f), Size(30f, 40f)) } }
        val trimmed = StickerMaking.trim(picture)
        assertEquals(30 to 40, trimmed.width to trimmed.height)
        assertTrue(pixels(trimmed).all { it == 0xFFFF0000.toInt() })
        assertNull(StickerMaking.solidBox(IntArray(16), 4, 4))
    }
}
