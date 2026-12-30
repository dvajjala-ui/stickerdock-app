package app.stickerdock.create

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.stickerdock.core.StickerRules
import kotlin.math.abs
import kotlin.math.max
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Where the second photo stands: over the first one, under the words. Its middle and its longer side ([size]) are fractions
 * of the sticker. [cut] is the photo without its background; with it, the photo gets rounded corners and a white edge.
 */
@Serializable
data class PlacedPhoto(val x: Float = 0.72f, val y: Float = 0.3f, val size: Float = USUAL, val cut: Boolean = false) {
    /** The canvas area of a picture of [width] by [height] pixels. */
    fun box(width: Int, height: Int): StickerPlacement.Box {
        val scale = size * StickerRules.PIXELS / max(width, height)
        val w = width * scale / 2f
        val h = height * scale / 2f
        val cx = x * StickerRules.PIXELS
        val cy = y * StickerRules.PIXELS
        return StickerPlacement.Box(cx - w, cy - h, cx + w, cy + h)
    }

    /** Whether a finger at [at], a fraction of the sticker, is on it; a small one is still easy to take hold of. */
    fun holds(at: Offset, width: Int, height: Int): Boolean = box(width, height).let {
        abs(at.x - x) <= max(it.width / 2f / StickerRules.PIXELS, REACH) && abs(at.y - y) <= max(it.height / 2f / StickerRules.PIXELS, REACH)
    }

    /** Dragged by [pan] and pinched by [zoom]. Its middle stays on the sticker, so it can always be pulled back. */
    fun moved(pan: Offset, zoom: Float) = copy(x = (x + pan.x).coerceIn(PLACES), y = (y + pan.y).coerceIn(PLACES), size = (size * zoom).coerceIn(SIZES))

    /** From a file, inside what the maker itself can set. */
    fun checked(): PlacedPhoto =
        if (x.isNaN() || y.isNaN() || size.isNaN()) PlacedPhoto(cut = cut) else moved(Offset.Zero, 1f)

    companion object {
        const val USUAL = 0.45f
        private const val REACH = 0.07f
        private val SIZES = 0.15f..1f
        private val PLACES = 0.1f..0.9f

        fun encode(photo: PlacedPhoto?): String = photo?.let { Json.encodeToString(serializer(), it) }.orEmpty()
        fun decode(text: String?): PlacedPhoto? = runCatching { Json.decodeFromString(serializer(), text.orEmpty()) }.getOrNull()
    }
}

/** The second photo itself, as picked and without its background. Undo only moves it or takes it off; the pictures stay here. */
@Stable
class SecondPhoto {
    var whole by mutableStateOf<ImageBitmap?>(null)
        private set
    var cut by mutableStateOf<ImageBitmap?>(null)
    /** It is being opened, or its background is being removed. */
    var busy by mutableStateOf(false)

    /** Saving now would leave it out: it is still being worked on, or a sticker opened again hasn't read it yet. */
    fun waiting(placed: PlacedPhoto?) = busy || placed != null && whole == null

    /** A picture that came [clear], without a background, has none to remove. */
    fun set(picture: ImageBitmap, clear: Boolean) {
        whole = picture
        cut = if (clear) picture else null
    }

    val alwaysClear get() = whole != null && whole === cut

    /** The picture to draw for [placed]; null when there is none. */
    fun shown(placed: PlacedPhoto?): ImageBitmap? = placed?.let { if (it.cut) cut ?: whole else whole }
}

object SecondPhotoText {
    const val ADD = "Add a second photo"
    const val OPENING = "Opening the photo…"
    const val CUT = "Remove the second photo's background"
    const val CUTTING = "Removing background…"
    const val REMOVE = "Take off the second photo"
}

/** The second photo's button, then its background switch and the way to take it off. */
@Composable
fun SecondPhotoControls(placed: PlacedPhoto?, photo: SecondPhoto, enabled: Boolean, onAdd: () -> Unit, onCut: (Boolean) -> Unit, onRemove: () -> Unit) {
    if (placed == null) {
        OutlinedButton(onAdd, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled && !photo.busy) {
            Text(if (photo.busy) SecondPhotoText.OPENING else SecondPhotoText.ADD)
        }
        return
    }
    if (!photo.alwaysClear) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(if (photo.busy) SecondPhotoText.CUTTING else SecondPhotoText.CUT, Modifier.weight(1f))
        Switch(placed.cut || photo.busy, onCut, Modifier.semantics { contentDescription = SecondPhotoText.CUT }, enabled = enabled && !photo.busy)
    }
    TextButton(onRemove, Modifier.heightIn(min = 48.dp), enabled = enabled && !photo.busy) { Text(SecondPhotoText.REMOVE) }
}
