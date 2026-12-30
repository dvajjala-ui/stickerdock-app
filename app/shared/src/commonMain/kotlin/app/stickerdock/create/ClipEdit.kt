package app.stickerdock.create

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp

/**
 * What lies over a moving sticker's frames: words, emoji and lines, with the steps to undo. Both phones' video makers use
 * this one, and it is kept when Android closes the screen in the background (without the steps). [start] is what a sticker
 * opened again already had.
 */
@Stable
class ClipEdit(private val start: CreateRecipe = CreateRecipe(), recipe: CreateRecipe = start, drawing: Boolean = false) {
    var recipe by mutableStateOf(recipe)
        private set
    var drawing by mutableStateOf(drawing)
    var pen by mutableStateOf(Pen())
    private val history = StickerEditHistory<CreateRecipe>()

    /** Whether there is anything on the clip that would be lost. */
    val changed get() = recipe != start
    val canUndo get() = history.canUndo
    val canRedo get() = history.canRedo

    fun edit(next: CreateRecipe, group: StickerEditGroup? = null) {
        if (next == recipe) return
        history.record(recipe, group)
        recipe = next
    }

    fun undo() { history.undo(recipe)?.let { recipe = it } }
    fun redo() { history.redo(recipe)?.let { recipe = it } }

    fun draw(line: DrawnLine) { if (recipe.lines.size < Pen.MAX_LINES) edit(recipe.copy(lines = recipe.lines + line)) }

    /** What a finger at a spot takes hold of. The clip itself stays where it is. */
    internal fun touched(spot: Offset, words: WordsBox?, second: WordsBox?): Int {
        history.settle() // each drag is a step of its own
        return recipe.emojis.touched(spot) ?: when {
            second?.holds(spot, recipe.second.x, recipe.second.y) == true -> StickerPart.SECOND
            words?.holds(spot, recipe.captionX, recipe.captionY) == true -> StickerPart.WORDS
            else -> StickerPart.PHOTO
        }
    }

    internal fun moved(part: Int, pan: Offset, zoom: Float, words: WordsBox?, second: WordsBox?) {
        when {
            part >= 0 -> edit(recipe.copy(emojis = recipe.emojis.moved(part, pan, zoom)), StickerEditGroup.EMOJI_POSITION)
            part == StickerPart.SECOND && second != null -> edit(recipe.copy(second = recipe.second.moved(second, pan, zoom)), StickerEditGroup.SECOND_POSITION)
            part == StickerPart.WORDS && words != null -> edit(recipe.wordsMoved(words, pan, zoom), StickerEditGroup.TEXT_POSITION)
        }
    }

    companion object {
        fun saver(start: CreateRecipe = CreateRecipe()) = listSaver<ClipEdit, Any>(
            save = { edit -> edit.recipe.let { listOf(it.caption, it.captionAtTop, it.captionScale, it.captionStyle, it.captionFont, it.captionX, it.captionY,
                Pen.encode(it.lines), PlacedEmoji.encode(it.emojis), SecondLine.encode(it.second), edit.drawing) } },
            restore = { ClipEdit(start, CreateRecipe(it[0] as String, it[1] as Boolean, it[2] as Float, captionStyle = it[3] as Int, captionFont = it[4] as Int,
                captionX = it[5] as Float, captionY = it[6] as Float, lines = Pen.decode(it[7] as String), emojis = PlacedEmoji.decode(it[8] as String),
                second = SecondLine.decode(it[9] as String)), it[10] as Boolean) },
        )
    }
}

@Composable
fun rememberClipEdit(start: CreateRecipe = CreateRecipe()): ClipEdit = rememberSaveable(saver = ClipEdit.saver(start)) { ClipEdit(start) }

/** Drags what lies on the clip; [words] and [second] are where the two lines stand, null without them. */
@Composable
fun Modifier.movesOnClip(edit: ClipEdit, enabled: Boolean, words: WordsBox?, second: WordsBox?): Modifier =
    movesParts(enabled && !edit.drawing && (words != null || second != null || edit.recipe.emojis.isNotEmpty()),
        { edit.touched(it, words, second) }) { part, pan, zoom -> edit.moved(part, pan, zoom, words, second) }

/** Undo and redo, drawing, emoji, the caption and the second line, below the trimmer. */
@Composable
fun ClipControls(edit: ClipEdit, enabled: Boolean) {
    val recipe = edit.recipe
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(edit::undo, Modifier.heightIn(min = 48.dp), enabled = enabled && edit.canUndo) { Text("Undo") }
        OutlinedButton(edit::redo, Modifier.heightIn(min = 48.dp), enabled = enabled && edit.canRedo) { Text("Redo") }
    }
    DrawControls(edit.drawing, { edit.drawing = it }, edit.pen, { edit.pen = it }, recipe.lines, { edit.edit(recipe.copy(lines = emptyList())) },
        recipe.emojis, { edit.edit(recipe.copy(emojis = it)) }, enabled = enabled)
    OutlinedTextField(recipe.caption, { edit.edit(recipe.copy(caption = it.take(60)), StickerEditGroup.CAPTION) }, Modifier.fillMaxWidth(), enabled = enabled,
        label = { Text("Caption (optional)") }, maxLines = 3)
    val words = recipe.caption.isNotBlank() || recipe.second.text.isNotBlank()
    if (!edit.drawing && (words || recipe.emojis.isNotEmpty())) Text(if (recipe.emojis.isEmpty()) MoveText.WORDS else MoveText.ON_CLIP,
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (recipe.caption.isNotBlank()) CaptionControls(recipe, enabled = enabled) { next ->
        edit.edit(next, StickerEditGroup.TEXT_SIZE.takeIf { next.captionScale != recipe.captionScale })
    }
    SecondLineControls(recipe.caption, recipe.second, enabled = enabled) { next, group -> edit.edit(recipe.copy(second = next), group) }
}
