package app.stickerdock.create

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.stickerdock.core.StickerRules
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.serialization.Serializable

/** One line drawn with a finger. [points] are x, y, x, y… as fractions of the sticker, so it is the same at any size. */
@Serializable
data class DrawnLine(val color: Int = 0, val width: Float = Pen.USUAL, val points: List<Float> = emptyList()) {
    /** This line, drawn on to [at]; a spot next to the last one, or past the longest line, adds nothing. */
    fun to(at: Offset): DrawnLine {
        val x = Pen.place(at.x)
        val y = Pen.place(at.y)
        if (points.size >= 2 * Pen.MAX_POINTS) return this
        if (points.size >= 2 && abs(points[points.size - 2] - x) + abs(points.last() - y) < Pen.STEP) return this
        return copy(points = points + listOf(x, y))
    }
}

/** What a line is drawn with, and how much a sticker holds. */
data class Pen(val color: Int = 0, val width: Float = USUAL) {
    companion object {
        const val USUAL = 0.025f
        val WIDTHS = 0.01f..0.08f
        const val MAX_LINES = 60
        const val MAX_POINTS = 300
        const val STEP = 0.006f
        /** The numbers are kept with a sticker, so a new colour goes at the end. */
        val COLORS = listOf("White" to 0xFFFFFFFF, "Black" to 0xFF12130F, "Red" to 0xFFE5322D, "Orange" to 0xFFFF8A1F,
            "Yellow" to 0xFFFFE14D, "Green" to 0xFF2FB457, "Blue" to 0xFF2F6BFF, "Pink" to 0xFFFF5FA8)

        /** Three decimals: finer than a pixel of a sticker needs, and short to keep. */
        fun place(at: Float): Float = (at.coerceIn(0f, 1f) * 1000).roundToInt() / 1000f

        /**
         * [lines] for Android's saved screen state, one letter for each number: colour, width, how many numbers follow, those.
         * Android closes an app that saves too much, and as written-out numbers a full sticker would come close to that.
         */
        fun encode(lines: List<DrawnLine>): String = buildString {
            for (line in lines) {
                append(line.color.toChar()); append((line.width * 10_000).roundToInt().toChar()); append(line.points.size.toChar())
                line.points.forEach { append((it * 1000).roundToInt().toChar()) }
            }
        }

        fun decode(text: String?): List<DrawnLine> = runCatching {
            val from = text.orEmpty()
            var at = 0
            buildList {
                while (at < from.length) {
                    val end = at + 3 + from[at + 2].code
                    add(DrawnLine(from[at].code, from[at + 1].code / 10_000f, from.substring(at + 3, end).map { it.code / 1000f }))
                    at = end
                }
            }
        }.getOrDefault(emptyList())

        /** Lines from a file, made safe to draw: known colours, sensible widths, whole points. */
        fun checked(lines: List<DrawnLine>): List<DrawnLine> = lines.take(MAX_LINES).map { line ->
            DrawnLine(line.color.coerceIn(COLORS.indices), line.width.coerceIn(WIDTHS.start, WIDTHS.endInclusive),
                line.points.take(2 * MAX_POINTS).let { it.take(it.size / 2 * 2) }.map { place(if (it.isNaN()) 0f else it) })
        }.filter { it.points.isNotEmpty() }
    }
}

object DrawText {
    const val DRAW = "Draw"
    const val HINT = "Draw on the picture with your finger. Tap Draw again to move things."
    const val FULL = "This sticker is full of lines. Undo or clear some to draw more."
    const val CLEAR = "Clear drawing"
    const val AREA = "Drawing area"
    const val EMOJI = "Emoji"
    const val EMOJI_HINT = "Tap an emoji to add it. Then drag it on the picture, or pinch to resize."
    const val EMOJI_FULL = "This sticker is full of emoji. Undo or clear some to add more."
    const val CLEAR_EMOJI = "Clear emoji"
}

/** Draws [lines] on a square area of any size, inside WhatsApp's margin. */
fun DrawScope.drawLines(lines: List<DrawnLine>) {
    if (lines.isEmpty()) return
    val side = StickerRules.PIXELS.toFloat()
    scale(size.minDimension / side, pivot = Offset.Zero) {
        val safe = StickerPlacement.SAFE
        clipRect(safe.left, safe.top, safe.right, safe.bottom) {
            for (line in lines) {
                val color = Color(Pen.COLORS[line.color.coerceIn(Pen.COLORS.indices)].second)
                val at = line.points.chunked(2) { Offset(it[0] * side, it[it.size - 1] * side) }
                if (at.size == 1) drawCircle(color, line.width * side / 2f, at[0])
                else if (at.isNotEmpty()) drawPath(Path().apply { at.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } },
                    color, style = Stroke(line.width * side, cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
    }
}

/**
 * Lies over the sticker's preview while Draw is on. The line under the finger is only drawn here; [onLine] gets it when
 * the finger lifts, so one line is one step to undo. [lines] are drawn too, so a line doesn't blink while the preview
 * catches up.
 */
@Composable
fun DrawingArea(lines: List<DrawnLine>, pen: Pen, onLine: (DrawnLine) -> Unit) {
    val with by rememberUpdatedState(pen)
    val done by rememberUpdatedState(onLine)
    var current by remember { mutableStateOf<DrawnLine?>(null) }
    Canvas(Modifier.fillMaxSize().semantics { contentDescription = DrawText.AREA }.pointerInput(Unit) {
        fun part(at: Offset) = Offset(at.x / size.width, at.y / size.height)
        awaitEachGesture {
            val down = awaitFirstDown()
            down.consume() // a line starts at once, and the page behind doesn't scroll
            var line = DrawnLine(with.color, with.width).to(part(down.position))
            current = line
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val finger = event.changes.firstOrNull { it.id == down.id }
                    event.changes.forEach { it.consume() }
                    if (finger == null || !finger.pressed) break
                    line = line.to(part(finger.position))
                    current = line
                }
                done(line)
            } finally {
                current = null
            }
        }
    }) { drawLines(lines + listOfNotNull(current)) }
}

/** The Draw switch, and while it is on the colours, the thickness and Clear; and beside it Emoji, with the ones to add. */
@Composable
fun DrawControls(on: Boolean, onSwitch: (Boolean) -> Unit, pen: Pen, onPen: (Pen) -> Unit, lines: List<DrawnLine>, onClear: () -> Unit,
                 emojis: List<PlacedEmoji>, onEmojis: (List<PlacedEmoji>) -> Unit, enabled: Boolean = true) {
    var adding by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        FilterChip(on, { adding = false; onSwitch(!on) }, { Text(DrawText.DRAW) }, enabled = enabled)
        // An emoji is dragged after it is added, so drawing stops.
        FilterChip(adding, { onSwitch(false); adding = !adding }, { Text(DrawText.EMOJI) }, enabled = enabled)
        if (adding) {
            if (emojis.isNotEmpty()) TextButton({ onEmojis(emptyList()) }, Modifier.heightIn(min = 48.dp), enabled = enabled) { Text(DrawText.CLEAR_EMOJI) }
        } else if (lines.isNotEmpty()) TextButton(onClear, Modifier.heightIn(min = 48.dp), enabled = enabled) { Text(DrawText.CLEAR) }
    }
    if (adding) {
        val full = emojis.size >= PlacedEmoji.MAX
        Text(if (full) DrawText.EMOJI_FULL else DrawText.EMOJI_HINT, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            PlacedEmoji.CHOICES.forEach { emoji ->
                Box(Modifier.size(48.dp).clip(CircleShape).clickable(enabled && !full, "Add", Role.Button) { onEmojis(emojis + PlacedEmoji.next(emoji, emojis.size)) },
                    contentAlignment = Alignment.Center) { Text(emoji, style = MaterialTheme.typography.headlineSmall) }
            }
        }
    }
    if (!on) return
    Text(if (lines.size >= Pen.MAX_LINES) DrawText.FULL else DrawText.HINT, style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant)
    Row(Modifier.horizontalScroll(rememberScrollState())) {
        Pen.COLORS.forEachIndexed { i, (name, color) ->
            val chosen = pen.color == i
            Box(Modifier.size(48.dp).clip(CircleShape).selectable(chosen, enabled, Role.RadioButton) { onPen(pen.copy(color = i)) }
                .semantics { contentDescription = "$name line" }, contentAlignment = Alignment.Center) {
                Box(Modifier.size(if (chosen) 40.dp else 30.dp)
                    .border(if (chosen) 3.dp else 1.dp, if (chosen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline, CircleShape),
                    contentAlignment = Alignment.Center) { Box(Modifier.size(28.dp).background(Color(color), CircleShape)) }
            }
        }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Thickness")
        Slider(pen.width, { onPen(pen.copy(width = it)) }, Modifier.weight(1f).semantics { contentDescription = "Line thickness" },
            enabled = enabled, valueRange = Pen.WIDTHS)
    }
}
