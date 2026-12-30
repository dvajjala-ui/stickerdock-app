package app.stickerdock.android.create

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.geometry.Offset
import app.stickerdock.core.StickerRules
import app.stickerdock.create.CaptionFont
import app.stickerdock.create.WordsBox
import kotlin.math.max

/**
 * Bold white caption with a dark outline, auto-sized to ≤3 lines, at the top or bottom of a 512² sticker. With a
 * [band] (a text sticker) it is sized to fill that stretch of the canvas instead, up to 5 lines, and centred in it.
 * Layouts are built once, so drawing it on every frame of an animation is cheap.
 */
class CaptionLayer(
    caption: String,
    private val atTop: Boolean = false,
    scale: Float = 1f,
    private val look: Int = CLASSIC,
    private val band: ClosedFloatingPointRange<Float>? = null,
    font: Int = CaptionFont.BOLD,
    private val x: Float = 0f,
    private val y: Float = 0f,
) {
    private val text = caption.trim().take(80)
    private val width = (StickerRules.PIXELS - 2 * MARGIN).toInt()
    private val maxLines = if (band != null) 5 else 3
    private val fill: StaticLayout
    private val stroke: StaticLayout
    private val top: Float
    /** Half the width of the words with their outline or label box. */
    private val half: Float
    val box: WordsBox

    init {
        var size = (if (band != null) 112f else 64f) * scale.coerceIn(0.6f, 1.6f)
        val tallest = band?.let { it.endInclusive - it.start - PAD } ?: (StickerRules.PIXELS * 0.3f)
        val fillPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (look == MEME_YELLOW) Color.parseColor("#FFE14D") else Color.WHITE; typeface = face(font); textSize = size
        }
        var layout = build(fillPaint)
        // A line leaves room for its own outline (half the stroke on each side), so the outline never reaches into
        // WhatsApp's 16 px margin: a 112 px text-sticker line otherwise put it 10 px from the edge.
        while ((layout.height > tallest || (0 until layout.lineCount).any { layout.getLineWidth(it) > width - strokeFor(size) }) && size > 26f) {
            size -= 4f; fillPaint.textSize = size; layout = build(fillPaint)
        }
        fill = layout
        stroke = build(TextPaint(fillPaint).apply {
            style = Paint.Style.STROKE; strokeWidth = strokeFor(size); color = Color.parseColor("#12130F")
            strokeJoin = Paint.Join.ROUND
        })
        // The label's box reaches PAD / 2 past the text, so the text moves in by that much to keep the box inside the margin.
        val label = look == LABEL
        val inset = if (label) PAD / 2f else 0f
        top = when {
            band != null -> band.start + (band.endInclusive - band.start - fill.height) / 2f
            atTop -> MARGIN + inset
            else -> StickerRules.PIXELS - MARGIN - inset - fill.height
        }
        val widest = (0 until fill.lineCount).maxOf { fill.getLineWidth(it) }
        half = if (label) minOf(CENTER - SAFE, widest / 2f + PAD) else (widest + strokeFor(size)) / 2f
        val reach = if (label) inset else strokeFor(size) / 2f
        box = WordsBox(CENTER - half, top - reach, CENTER + half, top + fill.height + reach)
    }

    /** Whether a finger at [at], a fraction of the canvas, is on the words. */
    fun holds(at: Offset): Boolean = text.isNotEmpty() && box.holds(at, x, y)

    val height: Int get() = fill.height

    fun draw(canvas: Canvas) {
        if (text.isEmpty()) return
        canvas.save()
        canvas.translate(MARGIN + box.shiftX(x), top + box.shiftY(y))
        if (look == LABEL) {
            // A dark rounded box hugging the widest line, white text on it, never past WhatsApp's 16 px margin.
            canvas.drawRoundRect(width / 2f - half, -PAD / 2f, width / 2f + half,
                fill.height + PAD / 2f, 22f, 22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E6121212") })
        } else stroke.draw(canvas)
        fill.draw(canvas)
        canvas.restore()
    }

    private fun build(paint: TextPaint) = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(Layout.Alignment.ALIGN_CENTER).setLineSpacing(0f, 0.92f).setMaxLines(maxLines).build()

    companion object {
        /** Android names its handwriting font "cursive"; a phone without one falls back to its usual letters. */
        private fun face(font: Int): Typeface = Typeface.create(when (font) {
            CaptionFont.SERIF -> Typeface.SERIF
            CaptionFont.HANDWRITING -> Typeface.create("cursive", Typeface.NORMAL)
            CaptionFont.TYPEWRITER -> Typeface.MONOSPACE
            else -> Typeface.DEFAULT
        }, Typeface.BOLD)

        /** The dark outline's width for a text size. */
        private fun strokeFor(size: Float) = max(6f, size / 7f)

        const val MARGIN = 18f
        private const val PAD = 14f
        private const val CENTER = StickerRules.PIXELS / 2f
        /** WhatsApp's transparent margin, as in [StickerPlacement.SAFE_MARGIN]. */
        private const val SAFE = StickerPlacement.SAFE_MARGIN
        /** White with a dark outline, the classic WhatsApp look. */
        const val CLASSIC = 0
        /** Yellow with a dark outline, like old-school memes. */
        const val MEME_YELLOW = 1
        /** White on a dark rounded box. */
        const val LABEL = 2
        val labels = listOf("Classic", "Meme yellow", "Label")
    }
}
