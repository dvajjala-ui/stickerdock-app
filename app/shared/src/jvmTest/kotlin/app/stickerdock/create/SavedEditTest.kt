package app.stickerdock.create

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class SavedEditTest {
    private val recipe = CreateRecipe("Kya scene hai 😂", captionAtTop = true, captionScale = 1.3f, outline = false, zoom = 1.7f, offsetX = -0.2f,
        offsetY = 0.1f, captionStyle = CaptionLook.LABEL, backdrop = Backdrop.NIGHT, stamp = "🔥", frame = PhotoFrame.ROUND,
        captionFont = CaptionFont.TYPEWRITER, captionX = 0.1f, captionY = -0.3f)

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

    @Test fun damagedFilesAreRefused() {
        val good = EditFile(recipe.toSaved(true), byteArrayOf(1, 2, 3)).encode()
        listOf(ByteArray(0), good.copyOf(6), good.copyOf(40), good.copyOf(good.size - 3), "RIFFxxxxWEBP".encodeToByteArray(),
            good.copyOf().also { it[4] = 0x7f }, good.copyOf().also { it[4] = -1 }).forEach { assertNull(EditFile.decode(it)) }
    }

    @Test fun styleNumbersThisVersionDoesNotKnowFallBack() {
        val odd = SavedEdit(captionStyle = 99, backdrop = -4, frame = "HEXAGON", captionFont = 40).toRecipe()
        assertEquals(CaptionLook.labels.lastIndex, odd.captionStyle)
        assertEquals(Backdrop.NONE, odd.backdrop)
        assertEquals(PhotoFrame.NONE, odd.frame)
        assertEquals(CaptionFont.labels.lastIndex, odd.captionFont)
    }
}
