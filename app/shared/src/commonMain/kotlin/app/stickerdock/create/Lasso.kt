package app.stickerdock.create

import androidx.compose.foundation.Canvas as DrawArea
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

/** Cutting a picture out along a line drawn by hand. Points are pixels of the picture. */
object Lasso {
    /** A smaller area than this part of the picture is a slip of the finger. */
    private const val SMALLEST = 0.002f

    /** Whether [points] go around enough of a [width] by [height] picture: a tap or a straight line doesn't. */
    fun encloses(points: List<Offset>, width: Int, height: Int): Boolean {
        if (points.size < 3) return false
        val area = points.zipWithNext { a, b -> abs((a - points[0]).cross(b - points[0])) }.sum() / 2f
        return area >= SMALLEST * width * height
    }

    /** [image] at its own size with everything outside [points] clear; null when nothing is left. Slow: not on the main thread. */
    fun cut(image: ImageBitmap, points: List<Offset>): ImageBitmap? {
        val out = ImageBitmap(image.width, image.height)
        val whole = IntSize(image.width, image.height)
        // The shape first and the picture into it, because a filled shape has a smooth edge and a clip may not.
        Canvas(out).apply {
            drawPath(path(points), Paint().apply { isAntiAlias = true; color = Color.Black })
            drawImageRect(image, IntOffset.Zero, whole, IntOffset.Zero, whole, Paint().apply { blendMode = BlendMode.SrcIn })
        }
        val pixels = IntArray(out.width * out.height).also { out.readPixels(it) }
        return out.takeIf { StickerMaking.solidBox(pixels, out.width, out.height) != null }
    }

    internal fun path(points: List<Offset>, close: Boolean = true) = Path().apply {
        points.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) }
        if (close) close()
    }

    private fun Offset.cross(other: Offset) = x * other.y - y * other.x
}

object LassoText {
    const val OPEN = "Cut out by hand"
    const val HINT = "Draw a line around what you want to keep. Draw again to change it."
    const val AREA = "Photo. Draw around the part to keep."
    const val CUT = "Cut out"
    const val NOTHING = "There was nothing inside that line. Draw around part of the photo."
}

/** Full screen over the maker: a line drawn around part of [source]. [onDone] gets the line, for [Lasso.cut]. */
@Composable
fun LassoEditor(source: ImageBitmap, onDone: (List<Offset>) -> Unit, onCancel: () -> Unit) {
    var line by remember { mutableStateOf<List<Offset>>(emptyList()) }
    var drawing by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    val good = !drawing && Lasso.encloses(line, source.width, source.height)
    Surface(Modifier.fillMaxSize()) {
        TouchUpLayout(words = {
            Text(LassoText.OPEN, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(LassoText.HINT, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }, picture = {
            Box(Modifier.previewSquare()) {
                DrawArea(Modifier.fillMaxSize().semantics { contentDescription = LassoText.AREA }.pointerInput(source, leaving) {
                    if (leaving) return@pointerInput
                    // A finger beside the photo draws along its edge, so a corner is easy to take in.
                    fun at(p: Offset): Offset {
                        val fit = BrushMath.fit(source.width, source.height, size.width.toFloat(), size.height.toFloat())
                        return Offset(((p.x - fit.left) / fit.scale).coerceIn(0f, source.width.toFloat()),
                            ((p.y - fit.top) / fit.scale).coerceIn(0f, source.height.toFloat()))
                    }
                    val step = max(source.width, source.height) * 0.004f
                    awaitEachGesture {
                        val down = awaitFirstDown()
                        down.consume()
                        drawing = true
                        line = listOf(at(down.position))
                        try {
                            while (true) {
                                val finger = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                                val next = at(finger.position)
                                if ((next - line.last()).getDistance() >= step) line = line + next
                                finger.consume()
                                if (!finger.pressed) break
                            }
                        } finally {
                            drawing = false
                        }
                    }
                }) {
                    drawCheckerboard()
                    val fit = BrushMath.fit(source.width, source.height, size.width, size.height)
                    drawImage(source, IntOffset.Zero, IntSize(source.width, source.height), IntOffset(fit.left.roundToInt(), fit.top.roundToInt()),
                        IntSize((source.width * fit.scale).roundToInt(), (source.height * fit.scale).roundToInt()), filterQuality = FilterQuality.Medium)
                    if (line.size > 1) {
                        val shape = Lasso.path(line.map { Offset(fit.left + it.x * fit.scale, fit.top + it.y * fit.scale) }, close = good)
                        // What will go is darkened once the finger is up.
                        if (good) clipPath(shape, ClipOp.Difference) { drawRect(Color.Black.copy(alpha = 0.6f)) }
                        // White on black, to be seen on any photo.
                        for ((color, width) in listOf(Color.Black to 5.dp, Color.White to 2.5.dp))
                            drawPath(shape, color, style = Stroke(width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                    }
                }
            }
        }, tools = {}, buttons = {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onCancel, Modifier.weight(1f).heightIn(min = 48.dp), enabled = !leaving) { Text("Cancel") }
                Button({ leaving = true; onDone(line) }, Modifier.weight(1f).heightIn(min = 48.dp), enabled = good && !leaving) { Text(LassoText.CUT) }
            }
        })
    }
}
