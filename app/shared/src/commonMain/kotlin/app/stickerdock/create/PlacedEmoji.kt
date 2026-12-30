package app.stickerdock.create

import androidx.compose.ui.geometry.Offset
import app.stickerdock.core.StickerRules
import kotlin.math.abs
import kotlin.math.max
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/** An emoji put on the sticker. Its middle and its size are fractions of the sticker, so it is the same at any size. */
@Serializable
data class PlacedEmoji(val text: String, val x: Float = 0.5f, val y: Float = 0.5f, val size: Float = USUAL) {
    /** Whether a finger at [at] is on it; a small one is still easy to take hold of. */
    fun holds(at: Offset): Boolean = max(size / 2f, REACH).let { abs(at.x - x) <= it && abs(at.y - y) <= it }

    /** Dragged by [pan] and pinched by [zoom]; it stops at WhatsApp's margin. */
    fun moved(pan: Offset, zoom: Float): PlacedEmoji {
        val side = (size * zoom).coerceIn(SMALLEST, LARGEST)
        val edge = MARGIN + side / 2f
        return copy(x = (x + pan.x).coerceIn(edge, 1f - edge), y = (y + pan.y).coerceIn(edge, 1f - edge), size = side)
    }

    /** The text size that draws it [size] wide: the glyphs are a little wider than their text size. */
    val textPixels: Float get() = size * StickerRules.PIXELS * 0.84f

    companion object {
        const val USUAL = 0.25f
        const val MAX = 12
        private const val SMALLEST = 0.1f
        private const val LARGEST = 0.8f
        private const val REACH = 0.07f
        private const val MARGIN = 16f / StickerRules.PIXELS
        val CHOICES = listOf("😂", "😭", "🥺", "😎", "😡", "🤡", "💀", "👀", "🙏", "👏", "👉", "👈", "💪", "❤️", "💔", "🔥", "✨", "💯", "🎉", "☕", "👑", "💸")

        /** The next emoji's place: beside the ones before it, so none hides another. */
        fun next(text: String, already: Int) = PlacedEmoji(text, 0.5f + (already % 3 - 1) * 0.27f, 0.22f + already / 3 % 4 * 0.18f)

        private val LIST = ListSerializer(serializer())
        fun encode(emojis: List<PlacedEmoji>): String = Json.encodeToString(LIST, emojis)
        fun decode(text: String?): List<PlacedEmoji> = runCatching { Json.decodeFromString(LIST, text.orEmpty()) }.getOrDefault(emptyList())

        /** Emoji from a file, made safe to draw. */
        fun checked(emojis: List<PlacedEmoji>): List<PlacedEmoji> = emojis
            .filter { it.text.isNotBlank() && it.text.length <= 16 && !it.x.isNaN() && !it.y.isNaN() && !it.size.isNaN() }
            .take(MAX).map { it.moved(Offset.Zero, 1f) }
    }
}

/** What a finger on the preview takes hold of: the photo, the second photo, the first or second words, or an emoji by its place in the list. */
object StickerPart {
    const val PHOTO = -1
    const val WORDS = -2
    const val SECOND = -3
    const val SECOND_PHOTO = -4
}

/** The topmost emoji at [at], or null. */
fun List<PlacedEmoji>.touched(at: Offset): Int? = indices.lastOrNull { this[it].holds(at) }

/** [this] with emoji number [index] dragged by [pan] and pinched by [zoom]; unchanged when it is gone. */
fun List<PlacedEmoji>.moved(index: Int, pan: Offset, zoom: Float): List<PlacedEmoji> =
    mapIndexed { i, emoji -> if (i == index) emoji.moved(pan, zoom) else emoji }
