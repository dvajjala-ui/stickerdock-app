package app.stickerdock

import app.stickerdock.ui.artFrame
import app.stickerdock.ui.inCircle
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** How a sticker is placed in one of Home's circles: a photo fills it, a cut-out stays whole. */
class ArtFrameTest {
    private val size = 320

    /** Whether the art that [shown] says is there still is there at a point of the circle, after the fit is applied. */
    private fun covers(shown: (Int, Int) -> Boolean): Boolean {
        val fit = artFrame(size, size) { x, y -> if (shown(x, y)) 255 else 0 }!!.inCircle()
        // The circle's edge, taken back to the sticker: p = middle + (edge - shift) / scale.
        return (0 until 360 step 5).all { degrees ->
            val angle = degrees * kotlin.math.PI / 180
            val x = 0.5 + (0.49 * kotlin.math.cos(angle) - fit.x) / fit.scale
            val y = 0.5 + (0.49 * kotlin.math.sin(angle) - fit.y) / fit.scale
            shown((x * size).toInt().coerceIn(0, size - 1), (y * size).toInt().coerceIn(0, size - 1))
        }
    }

    @Test fun aSquareAWideAndATallPhotoFillTheCircle() {
        assertTrue(covers { _, _ -> true }, "square")
        assertTrue(covers { _, y -> y in 70..249 }, "wide, with clear bands above and below")
        assertTrue(covers { x, _ -> x in 90..230 }, "tall")
        assertTrue(covers { x, y -> x in 20..260 && y in 100..290 }, "off the middle")
    }

    @Test fun aCutOutStaysWholeInsideTheCircle() {
        val shapes = mapOf<String, (Int, Int) -> Boolean>(
            "a round one" to { x, y -> hypot(x - 160.0, y - 160.0) < 150 },
            "a head with a wide caption under it" to { x, y -> hypot(x - 160.0, y - 110.0) < 80 || (y in 250..310 && x in 10..310) },
            "a small one in a corner" to { x, y -> hypot(x - 60.0, y - 60.0) < 40 },
        )
        shapes.forEach { (name, shown) ->
            val frame = artFrame(size, size) { x, y -> if (shown(x, y)) 255 else 0 }!!
            assertFalse(frame.photo, name)
            val fit = frame.inCircle()
            for (y in 0 until size step 3) for (x in 0 until size step 3) if (shown(x, y)) {
                val far = hypot((x / size.toDouble() - 0.5) * fit.scale + fit.x, (y / size.toDouble() - 0.5) * fit.scale + fit.y)
                assertTrue(far <= 0.5, "$name: a point lands $far from the middle")
            }
        }
    }

    @Test fun roundedCornersStillCountAsAPhotoAndNothingHasNoFrame() {
        val corner = 36
        val rounded = artFrame(size, size) { x, y ->
            val dx = maxOf(corner - x, x - (size - 1 - corner), 0); val dy = maxOf(corner - y, y - (size - 1 - corner), 0)
            if (hypot(dx.toDouble(), dy.toDouble()) <= corner) 255 else 0
        }!!
        assertTrue(rounded.photo)
        assertNull(artFrame(size, size) { _, _ -> 0 })
        assertNull(artFrame(0, 0) { _, _ -> 255 })
        // A small or a large picture of the same thing gives the same answer.
        val small = artFrame(64, 64) { _, y -> if (y in 16..47) 255 else 0 }!!.inCircle()
        val large = artFrame(640, 640) { _, y -> if (y in 160..479) 255 else 0 }!!.inCircle()
        assertTrue(abs(small.scale - large.scale) < 0.1f)
        assertEquals(small.x, large.x, 0.02f)
    }
}
