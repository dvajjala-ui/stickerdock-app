package app.stickerdock.ui

import coil3.Image
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Where the art is inside a sticker's square, in parts of the square. A sticker is always 512 by 512, but what it shows
 * often is not: a wide photo has clear bands above and below it. [photo] is art that fills its own box, as a picture
 * with four edges does; a cut-out leaves parts of it clear. [reach] is how far the art goes from the middle of its box.
 */
internal data class ArtFrame(val left: Float, val top: Float, val right: Float, val bottom: Float, val photo: Boolean, val reach: Float)

/** How much larger to draw a sticker and where to move it, in parts of its tile, so it sits well in a circle. */
internal data class CircleFit(val scale: Float, val x: Float, val y: Float) {
    companion object { val PLAIN = CircleFit(1f, 0f, 0f) }
}

private const val SAMPLES = 96
private const val SEEN = 40
private const val SOLID = 128
private const val PHOTO_FILL = 0.94f

/** Finds the art by looking at how see-through the picture is; null for one with nothing to see. */
internal fun artFrame(width: Int, height: Int, alpha: (x: Int, y: Int) -> Int): ArtFrame? {
    if (width <= 0 || height <= 0) return null
    val step = max(1, max(width, height) / SAMPLES)
    val seen = ArrayList<Pair<Int, Int>>()
    var solid = 0
    for (y in 0 until height step step) for (x in 0 until width step step) {
        val a = alpha(x, y)
        if (a >= SEEN) seen += x to y
        if (a >= SOLID) solid++
    }
    if (seen.isEmpty()) return null
    val left = seen.minOf { it.first }; val right = seen.maxOf { it.first }
    val top = seen.minOf { it.second }; val bottom = seen.maxOf { it.second }
    val inBox = ((right - left) / step + 1) * ((bottom - top) / step + 1)
    val midX = (left + right + step) / 2f / width
    val midY = (top + bottom + step) / 2f / height
    val reach = seen.maxOf { (x, y) -> hypot((x + step / 2f) / width - midX, (y + step / 2f) / height - midY) }
    return ArtFrame(left.toFloat() / width, top.toFloat() / height, min(1f, (right + step).toFloat() / width),
        min(1f, (bottom + step).toFloat() / height), photo = solid >= inBox * PHOTO_FILL, reach = reach)
}

/** A photo covers the circle, as a profile picture does. A cut-out fits inside it whole, so no caption loses its ends. */
internal fun ArtFrame.inCircle(): CircleFit {
    val scale = if (photo) (1.06f / min(right - left, bottom - top)).coerceIn(1f, 2.5f) else (0.47f / reach.coerceAtLeast(0.01f)).coerceIn(0.6f, 1.6f)
    return CircleFit(scale, (0.5f - (left + right) / 2f) * scale, (0.5f - (top + bottom) / 2f) * scale)
}

/** Reads how solid a loaded picture is at a point, 0 to 255; null for a picture that can't be read. */
internal expect fun alphaOf(image: Image): ((x: Int, y: Int) -> Int)?

/** The fits found so far, by sticker id, so a circle that comes back is right at once. Used from the main thread only. */
internal object CircleFits {
    private const val KEEP = 64
    private val known = LinkedHashMap<String, CircleFit>()
    operator fun get(id: String): CircleFit? = known[id]
    operator fun set(id: String, fit: CircleFit) {
        known[id] = fit
        if (known.size > KEEP) known.remove(known.keys.first())
    }
}
