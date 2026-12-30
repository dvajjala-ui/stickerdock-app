package app.stickerdock.create

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import app.stickerdock.core.StickerRules
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * The area a sticker's words cover at their usual place (top, bottom or centred), outline and label box included, in
 * canvas pixels. A move is kept as a fraction of the canvas, nought for the usual place. The words stop at WhatsApp's
 * margin, also when they grow after they were moved.
 */
class WordsBox(private val left: Float, private val top: Float, private val right: Float, private val bottom: Float) {
    /** How far the words are drawn from their usual place, in pixels, when the person moved them by [x]. */
    fun shiftX(x: Float): Float = within(x, left, right)
    fun shiftY(y: Float): Float = within(y, top, bottom)

    /** [x] after a drag of [by], both fractions; it stops where the words stop, so dragging back answers at once. */
    fun movedX(x: Float, by: Float): Float = shiftX(shiftX(x) / SIZE + by) / SIZE
    fun movedY(y: Float, by: Float): Float = shiftY(shiftY(y) / SIZE + by) / SIZE

    /** Whether a finger at [at] (a fraction of the canvas) is on words that were moved by [x] and [y]. */
    fun holds(at: Offset, x: Float, y: Float): Boolean {
        val px = at.x * SIZE - shiftX(x)
        val py = at.y * SIZE - shiftY(y)
        return px in left - REACH..right + REACH && py in top - REACH..bottom + REACH
    }

    /** Words already past the margin by a pixel or two at their usual place stay exactly there. */
    private fun within(moved: Float, low: Float, high: Float) =
        (moved * SIZE).coerceIn(minOf(MARGIN - low, 0f), maxOf(SIZE - MARGIN - high, 0f))

    private companion object {
        const val SIZE = StickerRules.PIXELS.toFloat()
        /** WhatsApp's clear margin. */
        const val MARGIN = 16f
        /** Small words are still easy to take hold of. */
        const val REACH = 24f
    }
}

object MoveText {
    const val PHOTO = "Pinch to zoom, drag to move"
    const val PHOTO_AND_WORDS = "Drag the photo or the words to move them. Pinch to resize."
    const val WORDS = "Drag the words to move them. Pinch to resize."
    const val ON_CLIP = "Drag the emoji or the words to move them. Pinch to resize."
    const val ANYTHING = "Drag anything on the picture to move it. Pinch to resize."
}

/** [recipe] with its words, covering [box], dragged by [pan] and pinched by [zoom]. */
fun CreateRecipe.wordsMoved(box: WordsBox, pan: Offset, zoom: Float): CreateRecipe = copy(
    captionX = box.movedX(captionX, pan.x), captionY = box.movedY(captionY, pan.y),
    captionScale = (captionScale * zoom).coerceIn(0.6f, 1.6f))

/**
 * Dragging and pinching on a sticker's square preview. What the finger first touches is what moves: [part] says what is at
 * that spot (a [StickerPart] or an emoji's number), and [onMove] gets it with the drag and the pinch. Places are fractions
 * of the square.
 */
@Composable
fun Modifier.movesParts(enabled: Boolean, part: (Offset) -> Int, onMove: (part: Int, pan: Offset, zoom: Float) -> Unit): Modifier {
    val touched by rememberUpdatedState(part)
    val move by rememberUpdatedState(onMove)
    return pointerInput(enabled) {
        if (!enabled) return@pointerInput
        fun place(at: Offset) = Offset(at.x / size.width, at.y / size.height)
        var held = StickerPart.PHOTO
        coroutineScope {
            // Listening from the very first touch, which is also what starts this block: launched later, it would miss it.
            launch(start = CoroutineStart.UNDISPATCHED) {
                awaitEachGesture {
                    // Looked at before the drag below sees it, and left for that to use.
                    held = touched(place(awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial).position))
                }
            }
            detectTransformGestures { _, pan, zoom, _ -> move(held, place(pan), zoom) }
        }
    }
}
