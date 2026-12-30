package app.stickerdock.create

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SavedEditTest {
    private val recipe = CreateRecipe("Kya scene hai 😂", captionAtTop = true, captionScale = 1.3f, outline = false, zoom = 1.7f, offsetX = -0.2f,
        offsetY = 0.1f, captionStyle = CaptionLook.LABEL, backdrop = Backdrop.NIGHT, stamp = "🔥", frame = PhotoFrame.ROUND,
        captionFont = CaptionFont.TYPEWRITER, captionX = 0.1f, captionY = -0.3f,
        lines = listOf(DrawnLine(2, 0.05f, listOf(0.1f, 0.2f, 0.35f, 0.4f)), DrawnLine(points = listOf(0.5f, 0.5f))),
        emojis = listOf(PlacedEmoji("🔥", 0.3f, 0.4f, 0.2f)), second = SecondLine("Bas kar", 0.8f, 0.1f, -0.2f))

    @Test fun everySettingAndThePictureComeBack() {
        val picture = ByteArray(300) { it.toByte() }
        val back = assertNotNull(EditFile.decode(EditFile(recipe.toSaved(seeThrough = true), picture).encode()))
        assertEquals(recipe, back.edit.toRecipe())
        assertEquals(true, back.edit.seeThrough)
        assertContentEquals(picture, back.picture)
    }

    @Test fun aTextStickerNeedsNoPicture() {
        val text = CreateRecipe("Bas", textOnly = true)
        val back = assertNotNull(EditFile.decode(EditFile(text.toSaved(false), null).encode()))
        assertEquals(text, back.edit.toRecipe())
        assertNull(back.picture)
    }

    @Test fun theSecondPhotoComesBackBesideTheFirst() {
        val first = ByteArray(300) { it.toByte() }
        val other = ByteArray(70) { (it * 3).toByte() }
        val both = recipe.copy(photo = PlacedPhoto(0.2f, 0.6f, 0.5f, cut = true))
        val back = assertNotNull(EditFile.decode(EditFile(both.toSaved(false), first, other).encode()))
        assertEquals(both, back.edit.toRecipe())
        assertContentEquals(first, back.picture)
        assertContentEquals(other, back.second)
        // A place without its picture, or a picture that was cut off, is a sticker with one photo.
        val alone = assertNotNull(EditFile.decode(EditFile(both.toSaved(false), first).encode()))
        assertNull(alone.edit.photo)
        assertContentEquals(first, alone.picture)
        val short = EditFile(both.toSaved(false), first, other).encode().let { it.copyOf(it.size - other.size) }
        assertNull(assertNotNull(EditFile.decode(short)).second)
    }

    @Test fun anOddSecondPhotoIsMadeSafeToDraw() {
        assertEquals(PlacedPhoto(0.9f, 0.1f, 1f), SavedEdit(photo = PlacedPhoto(40f, -3f, 900f)).toRecipe().photo)
        assertEquals(PlacedPhoto(cut = true), SavedEdit(photo = PlacedPhoto(Float.NaN, cut = true)).toRecipe().photo)
        assertNull(PlacedPhoto.decode("not a photo"))
        assertNull(PlacedPhoto.decode(PlacedPhoto.encode(null)))
        assertEquals(PlacedPhoto(0.3f), PlacedPhoto.decode(PlacedPhoto.encode(PlacedPhoto(0.3f))))
    }

    @Test fun damagedFilesAreRefused() {
        val good = EditFile(recipe.toSaved(true), byteArrayOf(1, 2, 3)).encode()
        listOf(ByteArray(0), good.copyOf(6), good.copyOf(40), good.copyOf(good.size - 3), "RIFFxxxxWEBP".encodeToByteArray(),
            good.copyOf().also { it[4] = 0x7f }, good.copyOf().also { it[4] = -1 }).forEach { assertNull(EditFile.decode(it)) }
    }

    @Test fun oddEmojiAreMadeSafeToDraw() {
        val odd = SavedEdit(emojis = listOf(PlacedEmoji("", 0.5f), PlacedEmoji("x".repeat(99)), PlacedEmoji("🔥", 9f, Float.NaN), PlacedEmoji("🔥", -4f, 0.5f, 50f))).toRecipe()
        assertEquals(1, odd.emojis.size)
        assertEquals(odd.emojis, PlacedEmoji.checked(odd.emojis), "already as it should be")
        assertEquals(true, odd.emojis[0].let { it.x - it.size / 2 >= 0.03f && it.size <= 0.8f })
    }

    @Test fun anOddSecondLineIsMadeSafeToDraw() {
        val odd = SavedEdit(second = SecondLine("x".repeat(500), Float.NaN, 40f, Float.NEGATIVE_INFINITY)).toRecipe()
        assertEquals(SecondLine("x".repeat(80), 1f, 1f, -1f), odd.second)
        assertEquals(SecondLine(), SecondLine.decode("not a line"))
        assertEquals("Haan ji", SecondLine.both("Haan ", SecondLine(" ji")))
        assertEquals("ji", SecondLine.both("", SecondLine("ji")))
    }

    @Test fun oddLinesAreMadeSafeToDraw() {
        val odd = SavedEdit(lines = listOf(DrawnLine(99, 7f, listOf(-1f, 2f, 0.5f)), DrawnLine(points = listOf(0.3f)), DrawnLine())).toRecipe()
        assertEquals(listOf(DrawnLine(Pen.COLORS.lastIndex, Pen.WIDTHS.endInclusive, listOf(0f, 1f))), odd.lines)
        assertEquals(Pen.MAX_LINES, SavedEdit(lines = List(500) { DrawnLine(points = listOf(0.1f, 0.1f)) }).toRecipe().lines.size)
        assertEquals(emptyList(), Pen.decode("not lines"))
    }

    /** Android closes an app whose saved screen is near half a megabyte; a letter takes two bytes there. */
    @Test fun aFullDrawingFitsInAndroidsSavedScreen() {
        val full = List(Pen.MAX_LINES) { DrawnLine(it % 8, 0.0471f, List(2 * Pen.MAX_POINTS) { i -> Pen.place(i / 599f) }) }
        val text = Pen.encode(full)
        assertEquals(full, Pen.decode(text))
        assertEquals(true, text.length * 2 < 100_000, "${text.length} letters")
        assertEquals(emptyList(), Pen.decode(text.dropLast(5)), "cut short")
    }

    @Test fun oddPlacesAndSizesAreBroughtBack() {
        val odd = SavedEdit("x".repeat(500), captionScale = 1e9f, zoom = 0f, offsetX = -40f, offsetY = Float.NaN, captionX = Float.POSITIVE_INFINITY,
            stamp = "y".repeat(500)).toRecipe()
        assertEquals(CreateRecipe("x".repeat(80), captionScale = 1.6f, zoom = 0.5f, offsetX = -0.5f, offsetY = 0f, captionX = 1f, stamp = "y".repeat(16)), odd)
    }

    @Test fun styleNumbersThisVersionDoesNotKnowFallBack() {
        val odd = SavedEdit(captionStyle = 99, backdrop = -4, frame = "HEXAGON", captionFont = 40).toRecipe()
        assertEquals(CaptionLook.labels.lastIndex, odd.captionStyle)
        assertEquals(Backdrop.NONE, odd.backdrop)
        assertEquals(PhotoFrame.NONE, odd.frame)
        assertEquals(CaptionFont.labels.lastIndex, odd.captionFont)
    }
}
