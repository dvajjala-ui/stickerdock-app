package app.stickerdock.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import app.stickerdock.host.Prefs

private const val PROFILE_ID = "profile_local_id"
internal const val PROFILE_PORTRAIT = "profile_portrait"

@OptIn(ExperimentalUuidApi::class)
internal fun profilePortrait(prefs: Prefs): Int {
    prefs.getString(PROFILE_PORTRAIT)?.toIntOrNull()?.takeIf { it in Portrait.entries.indices }?.let { return it }
    val id = prefs.getString(PROFILE_ID) ?: Uuid.random().toString().also { prefs.putString(PROFILE_ID, it) }
    return id.hashCode().mod(Portrait.entries.size)
}

internal fun nextPortrait(index: Int) = (index + 1) % Portrait.entries.size

private enum class Portrait(val paper: Color, val face: Color) {
    CAT(Color(0xFFFFD88C), Color(0xFFFFA852)),
    RABBIT(Color(0xFFE3D5FC), Color(0xFFFFF5EA)),
    BEAR(Color(0xFFCAE9D8), Color(0xFFB77756)),
    FOX(Color(0xFFD8E8FF), Color(0xFFEE854E)),
    PANDA(Color(0xFFFFE1E7), Color(0xFFFFF8EA)),
    PUP(Color(0xFFFFE2A0), Color(0xFFC98D5E)),
    TIGER(Color(0xFFDFEACC), Color(0xFFF5AB50)),
    KOALA(Color(0xFFD5E7FF), Color(0xFFACABBD)),
    CURLS(Color(0xFFE5D9FF), Color(0xFFA96145)),
    BOW(Color(0xFFFFDCBE), Color(0xFFC6825A)),
    BINDI(Color(0xFFF8D7E6), Color(0xFFB26F56)),
    BRAIDS(Color(0xFFCCE8D4), Color(0xFF985A46)),
    TURBAN(Color(0xFFD9E4FE), Color(0xFFC2805B)),
    GLASSES(Color(0xFFFFDE95), Color(0xFFEBB183)),
    FLOWER(Color(0xFFF7D7EB), Color(0xFFD99A70)),
    QUIFF(Color(0xFFCFEFE8), Color(0xFFF1BE93)),
}

/** Original sticker-style portraits, drawn in a 100-unit square. */
@Composable
internal fun ProfilePortrait(index: Int, modifier: Modifier = Modifier) {
    val portrait = Portrait.entries[index]
    Canvas(modifier) {
        val ink = Color(0xFF302630)
        val cream = Color(0xFFFFF3E2)
        val rose = Color(0xFFE36583)
        val deepBlue = Color(0xFF53599F)
        val animal = index < Portrait.CURLS.ordinal
        scale(size.width / 100f, size.height / 100f, Offset.Zero) {
            fun dot(color: Color, radius: Float, x: Float, y: Float) = drawCircle(color, radius, Offset(x, y))
            fun oval(color: Color, x: Float, y: Float, w: Float, h: Float) =
                drawOval(color, Offset(x, y), Size(w, h))
            fun line(color: Color, x: Float, y: Float, x2: Float, y2: Float, width: Float = 3f) =
                drawLine(color, Offset(x, y), Offset(x2, y2), width, StrokeCap.Round)
            fun ear(x: Float, tip: Float, inside: Color) {
                val shape = Path().apply {
                    moveTo(x - 12f, 46f)
                    quadraticTo(x - 11f, tip + 2f, x - 7f, tip)
                    quadraticTo(x, tip - 2f, x + 13f, 42f)
                    close()
                }
                drawPath(shape, portrait.face)
                line(inside, x - 5f, tip + 9f, x + 1f, 37f, 5f)
            }
            dot(portrait.paper, 50f, 50f, 50f)
            if (animal) {
                when (portrait) {
                    Portrait.CAT, Portrait.FOX -> { ear(29f, 19f, rose); ear(71f, 19f, rose) }
                    Portrait.RABBIT -> {
                        oval(portrait.face, 28f, 9f, 17f, 39f); oval(portrait.face, 55f, 9f, 17f, 39f)
                        oval(rose, 33f, 14f, 7f, 22f); oval(rose, 60f, 14f, 7f, 22f)
                    }
                    Portrait.PUP -> { oval(ink, 13f, 28f, 21f, 40f); oval(ink, 66f, 28f, 21f, 40f) }
                    else -> {
                        val earColor = if (portrait == Portrait.PANDA) ink else portrait.face
                        dot(earColor, 13f, 24f, 34f); dot(earColor, 13f, 76f, 34f)
                        dot(rose, 6f, 24f, 34f); dot(rose, 6f, 76f, 34f)
                    }
                }
            } else {
                oval(if (portrait == Portrait.TURBAN) deepBlue else ink, 20f, 19f, 60f, 65f)
                oval(if (portrait == Portrait.BOW) rose else deepBlue, 29f, 73f, 42f, 27f)
                if (portrait == Portrait.BRAIDS) {
                    oval(ink, 18f, 51f, 13f, 36f); oval(ink, 69f, 51f, 13f, 36f)
                    line(rose, 20f, 79f, 27f, 79f); line(rose, 73f, 79f, 80f, 79f)
                }
            }
            oval(portrait.face, if (animal) 21f else 25f, 31f, if (animal) 58f else 50f, 49f)
            when (portrait) {
                Portrait.PANDA -> { oval(ink, 29f, 42f, 18f, 22f); oval(ink, 53f, 42f, 18f, 22f) }
                Portrait.TIGER -> {
                    line(ink, 45f, 32f, 49f, 39f); line(ink, 55f, 32f, 51f, 39f)
                    line(ink, 24f, 50f, 30f, 53f); line(ink, 76f, 50f, 70f, 53f)
                }
                Portrait.CURLS -> for (x in 31..67 step 9) dot(ink, 8f, x.toFloat(), 31f)
                Portrait.BOW -> { oval(rose, 58f, 20f, 13f, 14f); oval(rose, 71f, 20f, 13f, 14f); dot(cream, 4f, 71f, 27f) }
                Portrait.BINDI -> dot(rose, 3f, 50f, 44f)
                Portrait.TURBAN -> { oval(deepBlue, 21f, 21f, 58f, 22f); line(cream, 33f, 28f, 51f, 37f); line(cream, 66f, 28f, 51f, 37f) }
                Portrait.FLOWER -> {
                    dot(cream, 5f, 71f, 27f); dot(cream, 5f, 77f, 32f); dot(cream, 5f, 71f, 37f)
                    dot(cream, 5f, 65f, 32f); dot(rose, 4f, 71f, 32f)
                }
                Portrait.QUIFF -> oval(ink, 29f, 23f, 39f, 16f)
                else -> Unit
            }
            val eyes = if (portrait == Portrait.PANDA) cream else ink
            dot(eyes, 3.4f, 39f, 53f); dot(eyes, 3.4f, 61f, 53f)
            if (portrait == Portrait.GLASSES) {
                drawCircle(ink, 8f, Offset(39f, 53f), style = Stroke(2f))
                drawCircle(ink, 8f, Offset(61f, 53f), style = Stroke(2f))
                line(ink, 47f, 53f, 53f, 53f, 2f)
            }
            oval(rose.copy(alpha = 0.72f), 29f, 61f, 9f, 5f)
            oval(rose.copy(alpha = 0.72f), 62f, 61f, 9f, 5f)
            if (animal) oval(ink, 46f, 59f, 8f, if (portrait == Portrait.KOALA) 10f else 5f)
            drawArc(ink, 24f, 132f, false, Offset(44f, 63f), Size(12f, 9f),
                style = Stroke(2.5f, cap = StrokeCap.Round))
        }
    }
}
