package app.stickerdock.create

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A second line of words, as memes have one above and one below. It stands at the edge across from the first line, in the
 * same look and font, and is dragged and sized by itself. [x] and [y] are how far it was dragged from there.
 */
@Serializable
data class SecondLine(val text: String = "", val scale: Float = 1f, val x: Float = 0f, val y: Float = 0f) {
    fun moved(box: WordsBox, pan: Offset, zoom: Float) =
        copy(scale = (scale * zoom).coerceIn(SIZES), x = box.movedX(x, pan.x), y = box.movedY(y, pan.y))

    /** Back at its usual place, for when the first line changes sides. */
    fun home() = copy(x = 0f, y = 0f)

    /** From a file, inside what the maker itself can set. */
    fun checked(): SecondLine {
        fun Float.within(range: ClosedFloatingPointRange<Float>, usual: Float) = if (isNaN()) usual else coerceIn(range)
        return SecondLine(text.take(MAX), scale.within(SIZES, 1f), x.within(-1f..1f, 0f), y.within(-1f..1f, 0f))
    }

    companion object {
        const val MAX = 80
        val SIZES = 0.6f..1.6f
        /** In a text sticker the big words leave this much free below them, in canvas pixels. */
        const val ROOM = 130f

        fun encode(line: SecondLine): String = Json.encodeToString(serializer(), line)
        fun decode(text: String?): SecondLine =
            runCatching { Json.decodeFromString(serializer(), text.orEmpty()) }.getOrDefault(SecondLine())

        /** Everything written on a sticker, for its name and its search words. */
        fun both(first: String, second: SecondLine) = listOf(first.trim(), second.text.trim()).filter { it.isNotEmpty() }.joinToString(" ")
    }
}

object SecondLineText {
    const val ADD = "Add a second line"
    const val LABEL = "Second line"
    const val SIZE = "Second line size"
    const val REMOVE = "Remove"
}

/** The second line's button, then its field, size and way out. It is offered once there is a first line. */
@Composable
fun SecondLineControls(first: String, second: SecondLine, enabled: Boolean = true, onChange: (SecondLine, StickerEditGroup?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    // Only right after the button: a screen that comes back must not open the keyboard by itself.
    var asked by remember { mutableStateOf(false) }
    val field = remember { FocusRequester() }
    if (second.text.isEmpty() && !open) {
        if (first.isNotBlank()) OutlinedButton({ open = true; asked = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = enabled) { Text(SecondLineText.ADD) }
        return
    }
    OutlinedTextField(second.text, { onChange(second.copy(text = it.take(SecondLine.MAX)), StickerEditGroup.SECOND_LINE) }, Modifier.fillMaxWidth().focusRequester(field),
        enabled = enabled, label = { Text(SecondLineText.LABEL) }, maxLines = 3)
    LaunchedEffect(asked) { if (asked) { asked = false; field.requestFocus() } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Size", style = MaterialTheme.typography.bodyMedium)
        Slider(second.scale, { onChange(second.copy(scale = it), StickerEditGroup.SECOND_SIZE) },
            Modifier.weight(1f).semantics { contentDescription = SecondLineText.SIZE }, enabled = enabled, valueRange = SecondLine.SIZES)
        TextButton({ open = false; onChange(SecondLine(), null) }, Modifier.heightIn(min = 48.dp), enabled = enabled) { Text(SecondLineText.REMOVE) }
    }
}
