package app.stickerdock.create

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.v2.runDesktopComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.stickerdock.core.StickerKind
import app.stickerdock.core.StickerRules
import app.stickerdock.core.Webp
import app.stickerdock.ui.StickerDockTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.CompletableDeferred

/** The iPhone creator screens, driven as a person would. */
@OptIn(ExperimentalTestApi::class)
class CreatorScreensTest {
    private var saved: Pair<ByteArray, String>? = null
    private var closed = 0

    private fun screen(content: @androidx.compose.runtime.Composable () -> Unit, width: Int = 390, height: Int = 844,
                       script: ComposeUiTest.() -> Unit) =
        runDesktopComposeUiTest(width * 2, height * 2, testTimeout = 3.minutes) {
            mainClock.autoAdvance = false // progress bars and the preview animate for ever
            setContent { CompositionLocalProvider(LocalDensity provides Density(2f)) { StickerDockTheme(dark = false) { content() } } }
            script()
        }

    /** Lets background work finish while the test clock is driven by hand. */
    private fun ComposeUiTest.until(what: String, done: () -> Boolean) {
        repeat(400) {
            mainClock.advanceTimeBy(100)
            if (done()) return
            Thread.sleep(25)
        }
        throw AssertionError("still waiting for: $what")
    }

    private fun ComposeUiTest.has(text: String) = onAllNodes(hasText(text)).fetchSemanticsNodes().isNotEmpty()
    /**
     * Scrolls [node] to the middle of every scrolling area around it. The library's performScrollTo never returns here: it
     * asks again and again until the scroll has happened, and the scroll waits for the clock this test drives by hand.
     */
    private fun ComposeUiTest.show(node: SemanticsNodeInteraction): SemanticsNodeInteraction {
        val target = node.fetchSemanticsNode()
        for (area in generateSequence(target.parent) { it.parent }) {
            val scroll = area.config.getOrNull(SemanticsActions.ScrollBy)?.action ?: continue
            runOnUiThread {
                scroll(target.positionInRoot.x + target.size.width / 2f - area.positionInRoot.x - area.size.width / 2f,
                    target.positionInRoot.y + target.size.height / 2f - area.positionInRoot.y - area.size.height / 2f)
            }
            mainClock.advanceTimeBy(1_000)
        }
        return node
    }
    private fun ComposeUiTest.tap(text: String) {
        show(onAllNodes(hasText(text) and hasClickAction()).onFirst()).performClick()
        mainClock.advanceTimeBy(300)
    }
    private fun ComposeUiTest.shot(name: String) = SkiaTools.shot(name, onAllNodes(isRoot()).onFirst().captureToImage())
    private fun problem(kind: StickerKind) = saved?.first.let { StickerRules.problem(kind, it?.let(Webp::inspect), it?.size ?: 0) }

    @Test fun aSavedStickerOpensAgainWithItsPictureAndWords() {
        val tools = SkiaTools()
        var kept: EditFile? = null
        screen({
            PhotoCreatorScreen(tools, { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ }) { kept = it }
        }) {
            until("the editor") { has("Remove background") }
            show(onAllNodes(hasSetTextAction()).onFirst()).performTextInput("Pehle")
            tap("Save sticker")
            until("the save") { saved != null }
        }
        val file = EditFile.decode(kept!!.encode())!!
        assertEquals("Pehle", file.edit.caption)
        val first = saved!!.first
        saved = null
        val picture = org.jetbrains.skia.Image.makeFromEncoded(file.picture!!).toComposeImageBitmap()
        assertEquals(600 to 800, picture.width to picture.height, "the whole photo, not the finished sticker")
        screen({
            PhotoCreatorScreen(tools, { PhotoLoad.Ready(Subject(picture, file.edit.seeThrough)) }, { b, c -> saved = b to c }, { closed++ }, file.edit)
        }) {
            until("the words from before") { has("Pehle") }
            show(onAllNodes(hasSetTextAction()).onFirst()).performTextReplacement("Baad mein")
            tap("Save sticker")
            until("the second save") { saved != null }
        }
        assertEquals("Baad mein", saved?.second)
        assertNull(problem(StickerKind.STATIC))
        assertTrue(!first.contentEquals(saved!!.first), "a new sticker, so the first one stays")
    }

    /** A drag that starts on the words moves the words; one that starts on the photo moves the photo. */
    @Test fun aDragMovesTheWordsOrThePhotoItStartsOn() {
        var kept: EditFile? = null
        screen({
            PhotoCreatorScreen(SkiaTools(), { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ }) { kept = it }
        }) {
            until("the editor") { has("Remove background") }
            show(onAllNodes(hasSetTextAction()).onFirst()).performTextInput("Haan ji")
            until("the hint") { has(MoveText.PHOTO_AND_WORDS) }
            // Typing scrolled the page down; only the part of the picture that is on screen can be touched.
            show(onAllNodes(hasContentDescription("Sticker preview")).onFirst())
            fun drag(fromY: Float, toY: Float) {
                onAllNodes(hasContentDescription("Sticker preview")).onFirst().performTouchInput {
                    swipe(center.copy(y = height * fromY), center.copy(y = height * toY), 300)
                }
                mainClock.advanceTimeBy(300)
            }
            drag(0.88f, 0.5f)
            shot("words-dragged")
            drag(0.2f, 0.3f)
            tap("Save sticker")
            until("the save") { saved != null }
        }
        val edit = kept!!.edit
        assertTrue(edit.captionY < -0.25f, "the words went up: ${edit.captionY}")
        assertTrue(edit.offsetY in 0.02f..0.15f, "the photo went down a little: ${edit.offsetY}")
        assertNull(problem(StickerKind.STATIC))
    }

    /** With Draw on a drag draws, moves nothing, and each line is one step to undo. */
    @Test fun linesAreDrawnUndoneAndKeptWithTheSticker() {
        var kept: EditFile? = null
        screen({
            PhotoCreatorScreen(SkiaTools(), { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ }) { kept = it }
        }) {
            until("the editor") { has(DrawText.DRAW) }
            tap(DrawText.DRAW)
            until("the hint") { has(DrawText.HINT) }
            fun draw(fromX: Float, toX: Float, y: Float) {
                show(onAllNodes(hasContentDescription(DrawText.AREA)).onFirst())
                onAllNodes(hasContentDescription(DrawText.AREA)).onFirst().performTouchInput {
                    swipe(center.copy(x = width * fromX, y = height * y), center.copy(x = width * toX, y = height * y), 300)
                }
                mainClock.advanceTimeBy(300)
            }
            draw(0.2f, 0.8f, 0.4f)
            show(onAllNodes(hasContentDescription("Red line")).onFirst()).performClick()
            mainClock.advanceTimeBy(300)
            draw(0.3f, 0.7f, 0.6f)
            draw(0.3f, 0.7f, 0.8f)
            shot("drawing")
            tap("Undo")
            tap("Save sticker")
            until("the save") { saved != null }
        }
        val edit = kept!!.edit
        assertEquals(listOf(0, 2), edit.lines.map { it.color }, "the third line was undone")
        assertTrue(edit.lines.all { it.points.size > 4 }, "a line, not a dot")
        assertEquals(0f, edit.offsetX, "the photo stayed where it was")
        assertNull(problem(StickerKind.STATIC))
    }

    /** An emoji is added with a tap and dragged by itself: the photo under it stays. */
    @Test fun anEmojiIsAddedAndDragged() {
        var kept: EditFile? = null
        screen({
            PhotoCreatorScreen(SkiaTools(), { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ }) { kept = it }
        }) {
            until("the editor") { has(DrawText.EMOJI) }
            tap(DrawText.EMOJI)
            until("the emoji") { has(DrawText.EMOJI_HINT) }
            tap("😂")
            tap("🔥")
            until("the hint") { has(MoveText.ANYTHING) }
            val first = PlacedEmoji.next("😂", 0)
            show(onAllNodes(hasContentDescription("Sticker preview")).onFirst()).performTouchInput {
                swipe(center.copy(x = width * first.x, y = height * first.y), center.copy(x = width * first.x, y = height * 0.75f), 300)
            }
            mainClock.advanceTimeBy(300)
            shot("emoji")
            // The other one is dragged too, and one Undo takes back only that.
            val second = PlacedEmoji.next("🔥", 1)
            show(onAllNodes(hasContentDescription("Sticker preview")).onFirst()).performTouchInput {
                swipe(center.copy(x = width * second.x, y = height * second.y), center.copy(x = width * 0.7f, y = height * 0.5f), 300)
            }
            mainClock.advanceTimeBy(300)
            tap("Undo")
            tap("Save sticker")
            until("the save") { saved != null }
        }
        val edit = kept!!.edit
        assertEquals(listOf("😂", "🔥"), edit.emojis.map { it.text })
        assertTrue(edit.emojis[0].y > 0.55f, "the first one went down: ${edit.emojis[0]}")
        assertEquals(PlacedEmoji.next("🔥", 1), edit.emojis[1], "the other stayed")
        assertEquals(0f, edit.offsetY, "so did the photo")
        assertNull(problem(StickerKind.STATIC))
    }

    /** A second line is added, dragged by itself, and named with the first; Remove takes it away and Undo brings it back. */
    @Test fun aSecondLineIsAddedAndDragged() {
        var kept: EditFile? = null
        screen({
            PhotoCreatorScreen(SkiaTools(), { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ }) { kept = it }
        }) {
            until("the editor") { has("Remove background") }
            assertTrue(!has(SecondLineText.ADD), "first a first line")
            show(onAllNodes(hasSetTextAction()).onFirst()).performTextInput("Pehle")
            until("the button") { has(SecondLineText.ADD) }
            tap(SecondLineText.ADD)
            until("its field") { has(SecondLineText.LABEL) }
            show(onAllNodes(hasSetTextAction())[1]).performTextInput("Baad mein")
            mainClock.advanceTimeBy(500)
            // It stands at the top, since the first line is at the bottom.
            show(onAllNodes(hasContentDescription("Sticker preview")).onFirst()).performTouchInput {
                swipe(center.copy(y = height * 0.1f), center.copy(y = height * 0.4f), 300)
            }
            mainClock.advanceTimeBy(300)
            shot("second-line")
            tap(SecondLineText.REMOVE)
            until("the button again") { has(SecondLineText.ADD) }
            tap("Undo")
            until("the line again") { has("Baad mein") }
            tap("Save sticker")
            until("the save") { saved != null }
        }
        val edit = kept!!.edit
        assertEquals("Baad mein", edit.second.text)
        assertTrue(edit.second.y > 0.15f, "it went down: ${edit.second}")
        assertEquals(listOf(0f, 0f, 0f), listOf(edit.captionY, edit.offsetY, edit.captionX), "the first line and the photo stayed")
        assertEquals("Pehle Baad mein", saved!!.second)
        assertNull(problem(StickerKind.STATIC))
    }

    /** A second photo is added, dragged by itself, cut out, and is there again when the sticker is opened again. */
    @Test fun aSecondPhotoIsAddedDraggedAndKept() {
        val tools = SkiaTools()
        var kept: EditFile? = null
        val more = MorePhotos { chosen -> chosen { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) } }
        screen({
            PhotoCreatorScreen(tools, { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ }, more = more) { kept = it }
        }) {
            until("the editor") { has(SecondPhotoText.ADD) }
            tap(SecondPhotoText.ADD)
            until("its controls") { has(SecondPhotoText.REMOVE) }
            assertTrue(has(MoveText.ANYTHING))
            val at = PlacedPhoto()
            show(onAllNodes(hasContentDescription("Sticker preview")).onFirst()).performTouchInput {
                swipe(center.copy(x = width * at.x, y = height * at.y), center.copy(x = width * 0.35f, y = height * 0.6f), 300)
            }
            mainClock.advanceTimeBy(300)
            shot("second-photo")
            show(onAllNodes(hasContentDescription(SecondPhotoText.CUT)).onFirst()).performClick()
            until("the cut-out") { has("White outline") }
            repeat(5) { mainClock.advanceTimeBy(100); Thread.sleep(40) }
            shot("second-photo-cut")
            tap(SecondPhotoText.REMOVE)
            until("the button again") { has(SecondPhotoText.ADD) }
            tap("Undo")
            until("the photo again") { has(SecondPhotoText.REMOVE) }
            tap("Save sticker")
            until("the save") { saved != null }
        }
        val file = EditFile.decode(kept!!.encode())!!
        val placed = assertNotNull(file.edit.photo)
        assertTrue(placed.cut && placed.x < 0.55f && placed.y > 0.4f, "it went down and left: $placed")
        assertEquals(listOf(0f, 0f), listOf(file.edit.offsetX, file.edit.offsetY), "the first photo stayed")
        assertNull(problem(StickerKind.STATIC))

        fun picture(bytes: ByteArray?) = org.jetbrains.skia.Image.makeFromEncoded(bytes!!).toComposeImageBitmap()
        saved = null
        val again = MorePhotos({ PhotoLoad.Ready(Subject(picture(file.second), true)) }) {}
        var second: EditFile? = null
        screen({
            PhotoCreatorScreen(tools, { PhotoLoad.Ready(Subject(picture(file.picture), false)) }, { b, c -> saved = b to c }, { closed++ }, file.edit, again) { second = it }
        }) {
            until("the second photo") { has(SecondPhotoText.REMOVE) }
            repeat(5) { mainClock.advanceTimeBy(100); Thread.sleep(40) }
            assertFalse(has(SecondPhotoText.CUT), "its background is already gone")
            shot("second-photo-again")
            tap("Save sticker")
            until("the second save") { saved != null }
        }
        assertEquals(placed, second!!.edit.photo)
        assertNotNull(second!!.second)
    }

    /** Save waits for the second photo, so a sticker opened again can't lose it to a quick tap. */
    @Test fun saveWaitsForTheSecondPhoto() {
        val slow = CompletableDeferred<PhotoLoad>()
        screen({
            PhotoCreatorScreen(SkiaTools(), { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ },
                SavedEdit(photo = PlacedPhoto()), MorePhotos({ slow.await() }) {})
        }) {
            until("the editor") { has("Save sticker") }
            onAllNodes(hasText("Save sticker")).onFirst().assertIsNotEnabled()
            slow.complete(PhotoLoad.Ready(Subject(SkiaTools.photo(), false)))
            until("the photo") { onAllNodes(hasText("Save sticker") and isEnabled()).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    /** A picture that can't be read leaves the sticker as it was, with a sentence. */
    @Test fun aSecondPhotoThatCantBeReadIsSaidSo() = screen({
        PhotoCreatorScreen(SkiaTools(), { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ },
            more = MorePhotos { chosen -> chosen { PhotoLoad.Failed("That picture couldn't be read.") } })
    }) {
        until("the editor") { has(SecondPhotoText.ADD) }
        tap(SecondPhotoText.ADD)
        until("the sentence") { has("That picture couldn't be read.") }
        assertTrue(has(SecondPhotoText.ADD))
    }

    /** Emoji alone make a sticker too: no words are needed. */
    @Test fun aTextStickerOfOnlyEmojiCanBeSaved() = screen({
        PhotoCreatorScreen(SkiaTools(), null, { b, c -> saved = b to c }, { closed++ })
    }) {
        until("the editor") { has(DrawText.EMOJI) }
        tap(DrawText.EMOJI)
        until("the emoji") { has(DrawText.EMOJI_HINT) }
        tap("😂")
        until("the hint") { has(MoveText.ANYTHING) }
        tap("Save sticker")
        until("the save") { saved != null }
        assertEquals("", saved!!.second)
        assertNull(problem(StickerKind.STATIC))
    }

    /** A line drawn around the face keeps the face, with an outline to choose and the brush to touch it up. */
    @Test fun aPhotoIsCutOutByHand() {
        var kept: EditFile? = null
        screen({
            PhotoCreatorScreen(SkiaTools(), { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ }) { kept = it }
        }) {
            until("the editor") { has(LassoText.OPEN) }
            tap(LassoText.OPEN)
            until("the photo") { has(LassoText.HINT) }
            onAllNodes(hasContentDescription(LassoText.AREA)).onFirst().performTouchInput {
                down(center.copy(y = height * 0.2f))
                for ((x, y) in listOf(0.7f to 0.3f, 0.75f to 0.5f, 0.6f to 0.7f, 0.4f to 0.7f, 0.25f to 0.5f, 0.3f to 0.3f)) moveTo(Offset(width * x, height * y))
                up()
            }
            mainClock.advanceTimeBy(300)
            shot("lasso")
            tap(LassoText.CUT)
            until("the sticker again") { has("White outline") && has("Touch up cutout (erase / bring back)") }
            repeat(10) { mainClock.advanceTimeBy(100); Thread.sleep(40) }
            shot("lasso-cut")
            tap("Save sticker")
            until("the save") { saved != null }
        }
        assertTrue(kept!!.edit.seeThrough)
        val picture = org.jetbrains.skia.Image.makeFromEncoded(kept!!.picture!!)
        assertTrue(picture.width in 250..450 && picture.height in 300..500, "only the part inside the line: ${picture.width} x ${picture.height}")
        assertNull(problem(StickerKind.STATIC))
    }

    @Test fun aPhotoIsCutOutTouchedUpAndSaved() = screen({
        PhotoCreatorScreen(SkiaTools(), { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ })
    }) {
        until("the editor") { has("Remove background") }
        assertTrue(!has("White outline"), "a full photo has no shape to outline")
        shot("1-photo")
        show(onAllNodes(hasContentDescription("Remove background")).onFirst()).performClick()
        until("the cut-out") { has("Touch up cutout (erase / bring back)") }
        tap("Touch up cutout (erase / bring back)")
        onAllNodes(hasContentDescription("Cutout. Drag to paint.")).onFirst().performTouchInput { swipe(center, center.copy(x = width * 0.9f), 200) }
        mainClock.advanceTimeBy(300)
        shot("2-touch-up")
        tap("Undo"); tap("Done")
        until("the sticker again") { has("White outline") }
        show(onAllNodes(hasSetTextAction()).onFirst()).performTextInput("Kya scene hai")
        until("the looks") { has("Caption style") }
        repeat(20) { mainClock.advanceTimeBy(100); Thread.sleep(40) }
        show(onAllNodes(hasContentDescription("Sticker preview")).onFirst())
        mainClock.advanceTimeBy(300)
        shot("3-cut-out")
        tap("Save sticker")
        until("the save") { saved != null }
        assertEquals("Kya scene hai", saved?.second)
        assertNull(problem(StickerKind.STATIC))
        assertEquals(0, closed)
    }

    /** Small and large phones and tablets, upright and sideways: the picture is in sight and never covers the controls. */
    @Test fun thePictureAndTheControlsFitEveryScreen() {
        for ((width, height) in listOf(320 to 568, 667 to 375, 844 to 390, 768 to 1024, 1024 to 768, 1366 to 1024)) {
            val size = "${width}x$height"
            screen({
                PhotoCreatorScreen(SkiaTools(), { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ })
            }, width, height) {
                fun box(node: SemanticsNodeInteraction) = node.fetchSemanticsNode().boundsInRoot
                until("the editor") { has("Remove background") }
                repeat(10) { mainClock.advanceTimeBy(100); Thread.sleep(30) } // the look pictures
                shot("size-$size")
                val picture = box(onNode(hasContentDescription("Sticker preview")))
                val firstLine = box(onNode(hasText("Pinch to zoom, drag to move")))
                assertTrue(picture.width >= 2 * 160f && picture.bottom <= height * 2f, "$size: the picture is at $picture")
                if (width > height) assertTrue(firstLine.left >= picture.right, "$size: the controls are not beside the picture")
                else assertTrue(firstLine.top >= picture.bottom && firstLine.bottom <= height * 2f, "$size: the controls start at $firstLine")
                val save = box(onNode(hasText("Save sticker") and hasClickAction()))
                assertTrue(save.bottom <= height * 2f && save.height >= 2 * 40f, "$size: Save is at $save")
                assertTrue(!save.overlaps(picture), "$size: Save overlaps the preview")
                show(onNode(hasContentDescription("Remove background"))).performClick()
                until("the cut-out") { has("Touch up cutout (erase / bring back)") }
                tap("Touch up cutout (erase / bring back)")
                shot("size-$size-touch-up")
                val paint = box(onNode(hasContentDescription("Cutout. Drag to paint.")))
                val done = box(onNode(hasText("Done") and hasClickAction()))
                assertTrue(done.bottom <= height * 2f && !done.overlaps(paint), "$size: Done is at $done, the picture at $paint")
                val brush = box(onNode(hasText("Erase")))
                assertTrue(brush.height > 0f && !brush.overlaps(paint), "$size: Erase is at $brush")
            }
        }
    }

    @Test fun aTextStickerNeedsWordsThenSaves() = screen({
        PhotoCreatorScreen(SkiaTools(), null, { b, c -> saved = b to c }, { closed++ })
    }) {
        mainClock.advanceTimeBy(300)
        tap("Save sticker") // greyed out: nothing happens
        assertNull(saved)
        show(onAllNodes(hasContentDescription("Sunburst look")).onFirst()).performClick()
        until("the sample line") { has("Kya baat hai!") }
        shot("4-text")
        tap("Save sticker")
        until("the save") { saved != null }
        assertNull(problem(StickerKind.STATIC))
    }

    @Test fun withoutAnEncoderItSaysSoAndKeepsTheSticker() = screen({
        PhotoCreatorScreen(SkiaTools(encoder = false), null, { b, c -> saved = b to c }, { closed++ })
    }) {
        mainClock.advanceTimeBy(300)
        show(onAllNodes(hasSetTextAction()).onFirst()).performTextInput("Hello ji")
        mainClock.advanceTimeBy(300)
        tap("Save sticker")
        until("the reason") { has(CreateText.NO_ENCODER) }
        assertNull(saved)
        // Leaving now asks first, because the words would be lost.
        onAllNodes(hasContentDescription("Back")).onFirst().performClick()
        until("the question") { has("Leave without saving?") }
        tap("Discard")
        assertEquals(1, closed)
    }

    /** Leaving can keep the sticker half-made; opened again it is as it was, and only Discard throws it away. */
    @Test fun aHalfMadeStickerIsKeptAsADraftAndCarriedOn() {
        var draft: EditFile? = null
        var thrownAway = 0
        fun drafts(resumed: Boolean) = Drafts(resumed, replaces = false, keep = { draft = it }, discard = { thrownAway++ })
        fun ComposeUiTest.leave() {
            onAllNodes(hasContentDescription("Back")).onFirst().performClick()
            until("the question") { has(DraftText.KEEP) }
        }
        screen({
            PhotoCreatorScreen(SkiaTools(), { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ }, drafts = drafts(false))
        }) {
            until("the editor") { has("Remove background") }
            show(onAllNodes(hasSetTextAction()).onFirst()).performTextInput("Aadha")
            leave()
            shot("draft-question")
            tap(DraftText.KEEP)
            until("the draft") { closed == 1 }
        }
        val file = EditFile.decode(draft!!.encode())!!
        assertEquals("Aadha", file.edit.caption)
        assertNotNull(file.picture)
        assertNull(saved)
        screen({
            PhotoCreatorScreen(SkiaTools(), { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ }, file.edit, drafts = drafts(true))
        }) {
            until("the words from before") { has("Aadha") }
            assertTrue(has("Make a sticker"), "a draft is still being made")
            leave() // asks although nothing changed
            assertTrue(has(DraftText.question(replaces = false, resumed = true)))
            tap("Discard")
            assertEquals(2, closed)
        }
        assertEquals(1, thrownAway)
    }

    @Test fun aDraftThatCantBeKeptIsSaidSoAndStays() = screen({
        PhotoCreatorScreen(SkiaTools(), null, { b, c -> saved = b to c }, { closed++ },
            drafts = Drafts(resumed = false, replaces = true, keep = { error("full") }, discard = {}))
    }) {
        mainClock.advanceTimeBy(300)
        show(onAllNodes(hasSetTextAction()).onFirst()).performTextInput("Hello ji")
        onAllNodes(hasContentDescription("Back")).onFirst().performClick()
        until("the question") { has(DraftText.question(replaces = true, resumed = false)) }
        tap(DraftText.KEEP)
        until("the reason") { has(DraftText.FAILED) }
        assertTrue(has("Hello ji"))
        assertEquals(0, closed)
    }

    @Test fun aClipIsTrimmedPreviewedAndSaved() = screen({
        VideoCreatorScreen(SkiaTools(), { ClipLoad.Ready(TalkingClip) }, { b, c -> saved = b to c }, { closed++ })
    }) {
        until("the editor") { has("0.0 to 2.0 s · 2.0 s") }
        show(onAllNodes(hasContentDescription("End 0.1 seconds later")).onFirst())
        assertFalse(has("Typewriter"), "no choices for words that aren't there")
        show(onAllNodes(hasSetTextAction()).onFirst()).performTextInput("Wah ji wah")
        until("the choices") { has("Typewriter") }
        tap("Typewriter")
        tap("Preview")
        until("the sticker") { onAllNodes(hasContentDescription("Moving sticker preview")).fetchSemanticsNodes().isNotEmpty() }
        shot("5-video")
        tap("Save sticker")
        until("the save") { saved != null }
        assertNull(problem(StickerKind.ANIMATED))
        assertNotNull(saved)
    }

    /** The picture stays in sight above the scrolling controls, and when the keyboard takes the room the field keeps its cursor. */
    @Test fun thePictureStaysInSightWhileTheControlsScroll() {
        var room by mutableStateOf(844.dp)
        screen({
            Box(Modifier.height(room)) {
                PhotoCreatorScreen(SkiaTools(), { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ })
            }
        }) {
            until("the editor") { has("Remove background") }
            fun picture() = onAllNodes(hasContentDescription("Sticker preview")).onFirst().fetchSemanticsNode()
            val before = picture().boundsInRoot
            show(onAllNodes(hasSetTextAction()).onFirst()).performTextInput("Pehle")
            until("the button") { has(SecondLineText.ADD) }
            tap(SecondLineText.ADD)
            until("the cursor in the new field") { onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().isNotEmpty() }
            onAllNodes(hasSetTextAction() and isFocused()).onFirst().performTextInput("Baad mein")
            mainClock.advanceTimeBy(300)
            assertTrue(has("Baad mein") && has("Pehle"), "the second line has its own words")
            assertEquals(before, picture().boundsInRoot, "it didn't scroll away")
            fun assertTyping(at: String) {
                val field = onAllNodes(hasSetTextAction() and isFocused()).fetchSemanticsNodes().singleOrNull()
                assertTrue(field != null && field.boundsInRoot.height > field.size.height * 0.6f, "the field typed in is in sight, $at: ${field?.boundsInRoot}")
            }
            for ((height, name) in listOf(480.dp to "keyboard", 300.dp to "keyboard-low")) {
                room = height
                mainClock.advanceTimeBy(1_000)
                shot("maker-$name")
                assertTyping("$height")
            }
            room = 480.dp
            mainClock.advanceTimeBy(1_000)
            assertTyping("back at 480")
            val low = picture().boundsInRoot
            assertTrue(low.width == low.height && low.width in 220f..before.width - 1f, "a smaller, whole picture: $low")
        }
    }

    @Test fun theControlsScrollAtTheVeryEdgeToo() = screen({
        PhotoCreatorScreen(SkiaTools(), { PhotoLoad.Ready(Subject(SkiaTools.photo(), false)) }, { b, c -> saved = b to c }, { closed++ })
    }) {
        until("the editor") { has("Remove background") }
        fun top() = onAllNodes(hasText("Remove background")).onFirst().fetchSemanticsNode().positionInRoot.y
        val before = top()
        onAllNodes(isRoot()).onFirst().performTouchInput { swipe(Offset(6f, height * 0.8f), Offset(6f, height * 0.65f), 300) }
        mainClock.advanceTimeBy(1_000)
        assertTrue(top() < before - 100f, "a thumb at the edge scrolls: $before to ${top()}")
    }

    @Test fun aClipIsDrawnOnAndGetsEmojiAndASecondLine() = screen({
        VideoCreatorScreen(SkiaTools(), { ClipLoad.Ready(TalkingClip) }, { b, c -> saved = b to c }, { closed++ })
    }) {
        until("the editor") { has(DrawText.DRAW) && onAllNodes(hasContentDescription("Frame from the clip")).fetchSemanticsNodes().isNotEmpty() }
        tap(DrawText.DRAW)
        until("the hint") { has(DrawText.HINT) }
        fun swipeOn(what: String, fromX: Float, fromY: Float, toX: Float, toY: Float) {
            show(onAllNodes(hasContentDescription(what)).onFirst())
            onAllNodes(hasContentDescription(what)).onFirst().performTouchInput {
                swipe(Offset(width * fromX, height * fromY), Offset(width * toX, height * toY), 300)
            }
            mainClock.advanceTimeBy(300)
        }
        swipeOn(DrawText.AREA, 0.2f, 0.4f, 0.8f, 0.4f)
        swipeOn(DrawText.AREA, 0.2f, 0.6f, 0.8f, 0.6f)
        tap("Undo")
        until("one line left to clear") { has(DrawText.CLEAR) }
        tap(DrawText.EMOJI)
        until("the emoji") { has(DrawText.EMOJI_HINT) }
        tap("😂")
        until("how to move it") { has(MoveText.ON_CLIP) }
        val first = PlacedEmoji.next("😂", 0)
        swipeOn("Frame from the clip", first.x, first.y, first.x, 0.7f)
        show(onAllNodes(hasSetTextAction()).onFirst()).performTextInput("Pehle")
        until("the button") { has(SecondLineText.ADD) }
        tap(SecondLineText.ADD)
        until("its field") { has(SecondLineText.LABEL) }
        show(onAllNodes(hasSetTextAction())[1]).performTextInput("Baad mein")
        mainClock.advanceTimeBy(500)
        shot("5-video-dressed")
        tap("Preview")
        until("the sticker") { onAllNodes(hasContentDescription("Moving sticker preview")).fetchSemanticsNodes().isNotEmpty() }
        tap("Save sticker")
        until("the save") { saved != null }
        assertNull(problem(StickerKind.ANIMATED))
        assertEquals("Pehle Baad mein", saved!!.second)
    }

    @Test fun aSavedMovingStickerOpensAgainWithItsClipAndWords() {
        val tools = SkiaTools()
        var kept: EditFile? = null
        screen({
            VideoCreatorScreen(tools, { ClipLoad.Ready(TalkingClip) }, { b, c -> saved = b to c }, { closed++ }) { kept = it }
        }) {
            until("the editor") { has("0.0 to 2.0 s · 2.0 s") }
            show(onAllNodes(hasSetTextAction()).onFirst()).performTextInput("Pehle")
            tap("Preview")
            until("the sticker") { onAllNodes(hasContentDescription("Moving sticker preview")).fetchSemanticsNodes().isNotEmpty() }
            show(onAllNodes(hasSetTextAction()).onFirst()).performTextInput("!")
            tap("Save sticker")
            until("the save") { saved != null }
        }
        val file = EditFile.decode(kept!!.encode())!!
        assertEquals(listOf("Pehle!", true, 0L, 2_000L), file.edit.run { listOf(caption, moving, fromMs, toMs) })
        val first = saved!!.first
        fun again(edit: SavedEdit, script: ComposeUiTest.() -> Unit) {
            saved = null; kept = null
            screen({
                VideoCreatorScreen(tools, { ClipLoad.Ready(WebpClip(file.picture!!, file.picture)) }, { b, c -> saved = b to c }, { closed++ }, edit, sound = true) { kept = it }
            }, script = script)
        }
        again(file.edit) {
            until("the words from before") { has("Pehle!") && has("0.0 to 2.0 s · 2.0 s") }
            assertTrue(has(CreateText.SOUND_STAYS))
            show(onAllNodes(hasContentDescription("Start 0.1 seconds later")).onFirst()).performClick()
            show(onAllNodes(hasSetTextAction()).onFirst()).performTextReplacement("Baad mein")
            mainClock.advanceTimeBy(300)
            shot("5-video-again")
            tap("Save sticker")
            until("the second save") { saved != null }
        }
        assertEquals("Baad mein", saved?.second)
        assertNull(problem(StickerKind.ANIMATED))
        assertTrue(!first.contentEquals(saved!!.first), "a new sticker, so the first one stays")
        assertTrue(file.picture!!.contentEquals(kept!!.picture!!), "the copy is used as it is, however often it is edited")
        assertEquals(100L to 2_000L, kept!!.edit.fromMs to kept!!.edit.toMs)
        val trimmed = kept!!.edit
        again(trimmed) {
            until("the part from before") { has("0.1 to 2.0 s · 1.9 s") }
            onAllNodes(hasContentDescription("Back")).onFirst().performClick()
            mainClock.advanceTimeBy(300)
            assertEquals(1, closed, "nothing was changed, so nothing is asked")
        }
    }

    @Test fun aClipThatCantBeOpenedSaysWhy() = screen({
        VideoCreatorScreen(SkiaTools(), { ClipLoad.Failed(CreateText.CANT_OPEN_CLIP) }, { b, c -> saved = b to c }, { closed++ })
    }) {
        until("the reason") { has(CreateText.CANT_OPEN_CLIP) }
        tap("Go back")
        assertEquals(1, closed)
    }

    private object TalkingClip : MovingClip {
        override val durationMs = 4_000L
        override fun frame(ms: Long, side: Int, exact: Boolean) = SkiaTools.photo(side * 3 / 4, side, mood = ((ms / 100) % 8) / 8f)
    }
}
