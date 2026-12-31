package app.stickerdock

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import app.stickerdock.core.Rating
import app.stickerdock.core.StickerKind
import app.stickerdock.library.PackInfo
import app.stickerdock.library.StickerItem
import app.stickerdock.ui.PackCard
import app.stickerdock.ui.StickerDockTheme
import app.stickerdock.ui.StickerTile
import app.stickerdock.ui.TileBadges
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Screen review 9 Dec: the word "Moving" covered half the top of a small tile, so moving and saved are round icons now.
 * TalkBack still hears them, after the sticker's own name, and a plain tile says none. Sound joined them on 28 Dec.
 */
@OptIn(ExperimentalTestApi::class)
class TileBadgesTest {
    @Test fun aMovingSavedTileWithSoundSaysSoWithoutWordsOverTheArt() = runDesktopComposeUiTest(300, 400) {
        // A real picture, so no retry mark joins what the tile says.
        val picture = Surface.makeRasterN32Premul(16, 16).run {
            canvas.clear(0xFF2E7D32.toInt())
            makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes
        }
        setContent {
            StickerDockTheme(dark = false) {
                Column {
                    StickerTile(picture, "Arre yaar", Modifier.size(80.dp), animated = true, sound = true, favorite = true, onClick = {})
                    StickerTile(picture, "Kya baat hai", Modifier.size(80.dp), onClick = {})
                }
            }
        }
        val badges = setOf(TileBadges.SOUND, TileBadges.MOVING, TileBadges.LIKED)
        fun said(name: String) = onNode(hasContentDescription(name) and hasClickAction()).fetchSemanticsNode()
            .config[SemanticsProperties.ContentDescription]

        val moving = said("Arre yaar")
        assertEquals("Arre yaar", moving.first(), "the sticker's name comes first")
        assertEquals(listOf(TileBadges.SOUND, TileBadges.MOVING, TileBadges.LIKED), moving.filter { it in badges })
        assertEquals(emptyList(), said("Kya baat hai").filter { it in badges }, "a still, unsaved tile says neither")
        assertTrue(onAllNodes(hasText("Moving") or hasText(TileBadges.SOUND) or hasText("★")).fetchSemanticsNodes().isEmpty(), "no badge words over the art")
    }

    /** Phone check, 8 Dec: the fifth thumbnail of a pack stayed empty. On the narrowest phone all five are seen. */
    @Test fun aPackCardDrawsAllFiveThumbnails() = runDesktopComposeUiTest(320, 400) {
        val colours = listOf(0xFFE02020, 0xFF20C020, 0xFF2020E0, 0xFFE0E020, 0xFFE020E0).map { it.toInt() }
        val pictures = colours.map { colour ->
            Surface.makeRasterN32Premul(64, 64).run { canvas.clear(colour); makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes }
        }
        val stickers = List(5) { i ->
            StickerItem(id = "$i", sha256 = "", kind = StickerKind.STATIC, rating = Rating.GENERAL, vault = false, bytes = 1, frames = 1, label = "",
                tags = "", emojis = "", origin = "IMPORT", originRef = null, favorite = false, createdAt = 0)
        }
        val pack = PackInfo("p", "Office", "", StickerKind.STATIC, Rating.GENERAL, vault = false, count = 6, onShelf = true, dataVersion = 1,
            trayStickerId = null, origin = "USER", remoteId = null, followUpdates = false, updatedAt = 0)
        setContent { StickerDockTheme(dark = false) { PackCard(pack, stickers, { pictures[it.id.toInt()] }, addedTo = emptyList(), onClick = {}) } }
        fun seen(): Set<Int> {
            val screen = onAllNodes(isRoot()).onFirst().captureToImage().asSkiaBitmap()
            return buildSet { for (y in 0 until screen.height step 4) for (x in 0 until screen.width step 4) add(screen.getColor(x, y)) }
        }
        waitUntil("five pictures, seen ${colours.count { it in seen() }}", 10_000) { seen().containsAll(colours) }
    }
}
