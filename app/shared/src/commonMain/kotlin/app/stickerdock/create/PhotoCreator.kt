package app.stickerdock.create

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Photo → sticker: background removal, touch-up, white outline, caption, pinch and drag to place, and a strip of
 * ready-made looks drawn with the user's own photo. Without [load] it makes a text sticker. [onDone] gets a finished,
 * checked sticker and its caption; [onClose] leaves with nothing.
 */
@Composable
internal fun PhotoCreatorScreen(tools: CreatorTools, load: (suspend () -> PhotoLoad)?, onDone: (ByteArray, String) -> Unit, onClose: () -> Unit,
                                again: SavedEdit? = null, more: MorePhotos? = null, drafts: Drafts? = null, onKeep: (EditFile) -> Unit = {}) {
    var loaded by remember { mutableStateOf<PhotoLoad?>(null) }
    LaunchedEffect(Unit) { if (load != null) loaded = load() }
    Surface(Modifier.fillMaxSize()) {
        val state = loaded
        when {
            load == null -> Editor(tools, null, onDone, onClose, again, null, drafts, onKeep)
            state is PhotoLoad.Ready -> Editor(tools, state.photo, onDone, onClose, again, more, drafts, onKeep)
            else -> Column(Modifier.safeDrawingPadding()) {
                CreatorTopBar("Make a sticker", onClose)
                if (state is PhotoLoad.Failed) CantOpenScreen(state.message, onClose) else OpeningScreen()
            }
        }
    }
}

/**
 * The second photo from the phone's own picker: [pick] opens it and calls back with a way to load what was chosen, or not at
 * all when nothing was. [kept] loads the one that was saved with a sticker opened again.
 */
internal class MorePhotos(val kept: (suspend () -> PhotoLoad)? = null, val pick: (chosen: (suspend () -> PhotoLoad) -> Unit) -> Unit)

/** The cut-out at the photo's own size (for the touch-up brush) and trimmed (for the sticker). */
private class CutOut(val full: ImageBitmap, val trimmed: Subject)

@Composable
private fun Editor(tools: CreatorTools, photo: Subject?, onDone: (ByteArray, String) -> Unit, onClose: () -> Unit, again: SavedEdit?,
                   more: MorePhotos?, drafts: Drafts?, onKeep: (EditFile) -> Unit) {
    val scope = rememberCoroutineScope()
    val textOnly = photo == null
    val blank = remember { again?.toRecipe() ?: CreateRecipe(textOnly = textOnly) }
    var recipe by remember { mutableStateOf(blank) }
    val history = remember { StickerEditHistory<CreateRecipe>() }
    var drawing by remember { mutableStateOf(false) }
    var pen by remember { mutableStateOf(Pen()) }
    fun edit(next: CreateRecipe, group: StickerEditGroup? = null) {
        if (next == recipe) return
        history.record(recipe, group)
        recipe = next
    }
    val second = remember { SecondPhoto() }
    LaunchedEffect(Unit) {
        val placed = recipe.photo ?: return@LaunchedEffect
        val photo = (more?.kept?.invoke() as? PhotoLoad.Ready)?.photo
        if (photo != null) second.set(photo.image, placed.cut) else recipe = recipe.copy(photo = null)
    }
    var cutOut by remember { mutableStateOf<CutOut?>(null) }
    var useCutOut by remember { mutableStateOf(false) }
    var cutting by remember { mutableStateOf(false) }
    var touchUp by remember { mutableStateOf(false) }
    var lasso by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var leaveAsked by remember { mutableStateOf(false) }
    val subject = if (useCutOut) cutOut?.trimmed ?: photo else photo
    val leave: () -> Unit = {
        when (leaveRule(recipe != blank || useCutOut || drafts?.resumed == true, making = false, saving = saving)) {
            Leave.NOW -> onClose()
            Leave.WAIT -> Unit // a moment's work; the screen closes itself when it is done
            else -> leaveAsked = true
        }
    }

    suspend fun prepared(full: ImageBitmap): CutOut = withContext(StickerWork) {
        CutOut(tools.seal(full), Subject(tools.seal(StickerMaking.trim(full)), seeThrough = true))
    }

    LaunchedEffect(useCutOut) {
        if (!useCutOut || cutOut != null || photo == null) return@LaunchedEffect
        cutting = true; problem = null
        val found = try {
            withContext(StickerWork) { tools.cutOut(photo.image) }?.let { prepared(it) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Throwable) {
            null // said below like a photo without a subject; the photo itself can still be used
        } finally {
            cutting = false
        }
        cutOut = found
        if (found == null) { useCutOut = false; problem = CreateText.NO_SUBJECT }
    }

    val addPhoto: () -> Unit = {
        more?.pick { load -> scope.launch {
            problem = null; second.busy = true
            val read = try { load() } finally { second.busy = false }
            when (read) {
                is PhotoLoad.Ready -> {
                    val clear = read.photo.seeThrough
                    val image = if (clear) withContext(StickerWork) { tools.seal(StickerMaking.trim(read.photo.image)) } else read.photo.image
                    second.set(image, clear)
                    edit(recipe.copy(photo = PlacedPhoto(cut = clear)))
                }
                is PhotoLoad.Failed -> problem = read.message
            }
        } }
    }
    val cutSecond: (Boolean) -> Unit = cut@{ on ->
        val whole = second.whole
        if (!on || second.cut != null || whole == null) { recipe.photo?.let { edit(recipe.copy(photo = it.copy(cut = on))) }; return@cut }
        second.busy = true; problem = null
        scope.launch {
            val found = try {
                withContext(StickerWork) { tools.cutOut(whole)?.let { tools.seal(StickerMaking.trim(it)) } }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Throwable) {
                null
            } finally {
                second.busy = false
            }
            if (found == null) { problem = CreateText.NO_SUBJECT; return@launch }
            second.cut = found
            recipe.photo?.let { edit(recipe.copy(photo = it.copy(cut = true))) }
        }
    }

    val full = cutOut?.full
    if (touchUp && full != null && photo != null) {
        TouchUpEditor(photo.image, full, onDone = { edited ->
            // Trimmed first, then swapped in together with leaving the editor, so the sticker never shows the old cut-out.
            scope.launch { cutOut = prepared(edited); useCutOut = true; touchUp = false }
        }, onCancel = { touchUp = false })
        return
    }

    if (lasso && photo != null) {
        LassoEditor(photo.image, onDone = { line ->
            scope.launch {
                val cut = withContext(StickerWork) { Lasso.cut(photo.image, line) }?.let { prepared(it) }
                // The cut-out first, so turning the switch on finds it and doesn't look for one itself.
                if (cut == null) problem = LassoText.NOTHING else { cutOut = cut; useCutOut = true; problem = null }
                lasso = false
            }
        }, onCancel = { lasso = false })
        return
    }

    val keepDraft: () -> Unit = {
        saving = true; problem = null
        scope.launch {
            snapshotFlow { cutting || second.waiting(recipe.photo) }.first { !it }
            val picture = if (useCutOut) cutOut?.trimmed ?: photo else photo
            val kept = withContext(StickerWork) {
                runCatching { drafts!!.keep(StickerMaking.editFile(tools, picture, recipe, second.shown(recipe.photo))!!) }.isSuccess
            }
            if (kept) onClose() else { saving = false; leaveAsked = false; problem = DraftText.FAILED }
        }
    }
    if (leaveAsked && !saving) LeaveDialog(stopping = false, onStay = { leaveAsked = false },
        onLeave = { if (drafts?.resumed == true) drafts.discard(); onClose() },
        draft = drafts?.let { DraftText.question(it.replaces, it.resumed) }, onDraft = keepDraft)
    val save: () -> Unit = save@{
        if (saving) return@save // a second tap before the button greys out must not save twice
        saving = true; problem = null
        val chosen = recipe
        val other = second.shown(chosen.photo)
        scope.launch {
            val made = try {
                Result.success(withContext(StickerWork) { StickerMaking.still(tools, subject, chosen, other) })
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Result.failure(e)
            }
            val sticker = made.getOrNull()
            if (sticker != null) {
                // Best effort: a sticker that can't be opened again is still a sticker.
                withContext(StickerWork) { runCatching { StickerMaking.editFile(tools, subject, chosen, other) }.getOrNull() }?.let(onKeep)
                onDone(sticker, SecondLine.both(chosen.caption, chosen.second)) // the button stays grey while the screen closes
                return@launch
            }
            saving = false
            problem = when {
                made.isSuccess -> CreateText.TOO_BIG
                made.exceptionOrNull() is NoEncoderException -> CreateText.NO_ENCODER
                else -> CreateText.FAILED
            }
        }
    }

    CreatorLayout(topBar = { CreatorTopBar(if (again != null && drafts?.resumed != true) CreateText.EDIT else if (textOnly) "Make a text sticker" else "Make a sticker", leave) },
        picture = {
            Box(Modifier.previewSquare()) {
                StickerPreview(subject, recipe, second.shown(recipe.photo), movable = !saving && !drawing, onTouch = history::settle) { group, change -> edit(change(recipe), group) }
                if (drawing && !saving) DrawingArea(recipe.lines, pen) { line ->
                    if (recipe.lines.size < Pen.MAX_LINES) edit(recipe.copy(lines = recipe.lines + line))
                }
            }
        },
        actions = {
            Button(save, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                enabled = !saving && !cutting && !second.waiting(recipe.photo) && (!textOnly || recipe.caption.isNotBlank() || recipe.second.text.isNotBlank() || recipe.emojis.isNotEmpty() || recipe.lines.isNotEmpty())) {
                Text(if (saving) "Saving…" else "Save sticker")
            }
        }) {
        if (!drawing) MoveHint(recipe)
        problem?.let { Problem(it) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ history.undo(recipe)?.let { recipe = it } }, Modifier.heightIn(min = 48.dp), enabled = !saving && history.canUndo) { Text("Undo") }
            OutlinedButton({ history.redo(recipe)?.let { recipe = it } }, Modifier.heightIn(min = 48.dp), enabled = !saving && history.canRedo) { Text("Redo") }
        }
        DrawControls(drawing, { drawing = it }, pen, { pen = it }, recipe.lines, { edit(recipe.copy(lines = emptyList())) },
            recipe.emojis, { edit(recipe.copy(emojis = it)) }, enabled = !saving)
        LooksRow(tools, subject, recipe) { edit(it.applyTo(recipe)) }
        if (!textOnly) {
            // A picture kept as a cut-out has no background left to remove.
            if (again?.seeThrough != true || useCutOut) SwitchRow(if (cutting) "Removing background…" else "Remove background", useCutOut, enabled = !cutting && !saving) { useCutOut = it }
            OutlinedButton({ lasso = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !cutting && !saving) { Text(LassoText.OPEN) }
            if (useCutOut && cutOut != null && !cutting) {
                OutlinedButton({ touchUp = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !saving) {
                    Text("Touch up cutout (erase / bring back)")
                }
            }
            if (more != null) SecondPhotoControls(recipe.photo, second, enabled = !saving, addPhoto, cutSecond) { edit(recipe.copy(photo = null)) }
            // Only a cut-out or a clear picture has a shape to trace.
            if (subject?.seeThrough == true || recipe.photo?.cut == true) SwitchRow("White outline", recipe.outline) { edit(recipe.copy(outline = it)) }
        }
        OutlinedTextField(recipe.caption, { edit(recipe.copy(caption = it.take(80)), StickerEditGroup.CAPTION) }, Modifier.fillMaxWidth(),
            label = { Text(if (textOnly) "Your text (Hinglish welcome)" else "Caption (Hinglish welcome)") },
            singleLine = false, maxLines = if (textOnly) 5 else 3)
        if (recipe.caption.isNotBlank()) CaptionControls(recipe, textOnly) { next ->
            val group = StickerEditGroup.TEXT_SIZE.takeIf { next.captionScale != recipe.captionScale }
            edit(next, group)
        }
        SecondLineControls(recipe.caption, recipe.second, enabled = !saving) { next, group -> edit(recipe.copy(second = next), group) }
        MoreMakerStyles(enabled = !saving) {
            if (!textOnly) ChoiceRow("Frame", PhotoFrame.entries.map { it.title }, recipe.frame.ordinal, enabled = !saving) {
                edit(recipe.copy(frame = PhotoFrame.entries[it]))
            }
            ChoiceRow("Backdrop", Backdrop.labels, recipe.backdrop, enabled = !saving) { edit(recipe.copy(backdrop = it)) }
            ChoiceRow("Stamp", STAMPS.map { it.ifEmpty { "None" } }, STAMPS.indexOf(recipe.stamp).coerceAtLeast(0), enabled = !saving) {
                edit(recipe.copy(stamp = STAMPS[it]))
            }
        }
        if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

/** The sticker exactly as it will be saved, drawn live while it is pinched, dragged or typed on. */
@Composable
private fun StickerPreview(subject: Subject?, recipe: CreateRecipe, second: ImageBitmap?, movable: Boolean, onTouch: () -> Unit,
                           onChange: (StickerEditGroup, (CreateRecipe) -> CreateRecipe) -> Unit) {
    val measurer = rememberCanvasMeasurer()
    val words = remember(measurer, recipe.caption, recipe.captionAtTop, recipe.captionScale, recipe.captionStyle, recipe.stamp, recipe.captionFont,
        recipe.captionX, recipe.captionY, recipe.emojis.map { it.text }, recipe.second, recipe.textOnly) {
        StickerPainter.Words(measurer, recipe)
    }
    Canvas(Modifier.fillMaxSize()
        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        .semantics { contentDescription = "Sticker preview" }
        .movesParts(movable, {
            onTouch()
            recipe.emojis.touched(it) ?: when {
                words.second?.holds(it) == true -> StickerPart.SECOND
                recipe.textOnly || words.caption?.holds(it) == true -> StickerPart.WORDS
                second != null && recipe.photo?.holds(it, second.width, second.height) == true -> StickerPart.SECOND_PHOTO
                else -> StickerPart.PHOTO
            }
        }) { part, pan, zoom ->
            val caption = words.caption
            val secondWords = words.second
            // Changes what is there now, not what was drawn last: two moves can come before the next drawing.
            if (part >= 0) onChange(StickerEditGroup.EMOJI_POSITION) { it.copy(emojis = it.emojis.moved(part, pan, zoom)) }
            else if (part == StickerPart.SECOND) {
                if (secondWords != null) onChange(StickerEditGroup.SECOND_POSITION) { it.copy(second = it.second.moved(secondWords.box, pan, zoom)) }
            } else if (part == StickerPart.SECOND_PHOTO) onChange(StickerEditGroup.SECOND_PHOTO) { it.copy(photo = it.photo?.moved(pan, zoom)) }
            else if (part == StickerPart.PHOTO) onChange(StickerEditGroup.PHOTO_POSITION) {
                it.copy(zoom = (it.zoom * zoom).coerceIn(if (it.frame != PhotoFrame.NONE) 1f else 0.5f, 3f),
                    offsetX = (it.offsetX + pan.x).coerceIn(-0.5f, 0.5f),
                    offsetY = (it.offsetY + pan.y).coerceIn(-0.5f, 0.5f))
            } else if (caption != null) onChange(StickerEditGroup.TEXT_POSITION) { it.wordsMoved(caption.box, pan, zoom) }
        }) { StickerPainter.draw(this, subject, recipe, words, second) }
}

/** What can be dragged on the picture above it; nothing while a text sticker has no words. */
@Composable
private fun MoveHint(recipe: CreateRecipe) {
    if (recipe.textOnly && recipe.caption.isBlank() && recipe.second.text.isBlank() && recipe.emojis.isEmpty()) return
    Text(when {
        recipe.emojis.isNotEmpty() || recipe.photo != null -> MoveText.ANYTHING
        recipe.textOnly -> MoveText.WORDS
        recipe.caption.isBlank() && recipe.second.text.isBlank() -> MoveText.PHOTO
        else -> MoveText.PHOTO_AND_WORDS
    }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun SwitchRow(label: String, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(on, onChange, Modifier.semantics { contentDescription = label }, enabled = enabled)
    }
}

/** Where the caption goes (Top and Bottom also put back words that were dragged away), how big it is, how it looks and its font. */
@Composable
fun CaptionControls(recipe: CreateRecipe, textOnly: Boolean = false, enabled: Boolean = true, onChange: (CreateRecipe) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!textOnly) {
            FilterChip(recipe.captionAtTop, { onChange(recipe.copy(captionAtTop = true, captionX = 0f, captionY = 0f, second = recipe.second.home())) }, { Text("Top") }, enabled = enabled)
            FilterChip(!recipe.captionAtTop, { onChange(recipe.copy(captionAtTop = false, captionX = 0f, captionY = 0f, second = recipe.second.home())) }, { Text("Bottom") }, enabled = enabled)
        } else Text("Size")
        Slider(recipe.captionScale, { onChange(recipe.copy(captionScale = it)) },
            Modifier.weight(1f).semantics { contentDescription = "Text size" }, enabled = enabled, valueRange = 0.6f..1.6f)
    }
    ChoiceRow(if (textOnly) "Text style" else "Caption style", CaptionLook.labels, recipe.captionStyle, enabled) {
        onChange(recipe.copy(captionStyle = it))
    }
    ChoiceRow("Font", CaptionFont.labels, recipe.captionFont, enabled) { onChange(recipe.copy(captionFont = it)) }
}

/**
 * Ready-made looks, each drawn with the user's own photo and caption; a tap takes the look's style (and its sample line
 * while the caption is empty). The chosen look is outlined.
 */
@Composable
private fun LooksRow(tools: CreatorTools, subject: Subject?, recipe: CreateRecipe, onPick: (Look) -> Unit) {
    val previews by produceState(emptyList<ImageBitmap>(), subject, recipe.caption, recipe.captionScale, recipe.zoom,
        recipe.offsetX, recipe.offsetY, recipe.captionFont, recipe.captionX, recipe.captionY, recipe.second) {
        delay(250) // typing and dragging wait a moment before eleven redraws
        val drawn = mutableListOf<ImageBitmap>()
        // One look at a time, so saving never waits behind an outdated strip.
        for (look in Look.ALL) drawn += withContext(StickerWork) {
            val styled = look.applyTo(recipe).copy(lines = emptyList(), emojis = emptyList(), photo = null) // not redrawn for each of them, so without
            tools.seal(StickerPainter.render(subject, styled, StickerPainter.Words(tools.measurer, styled), LOOK_PIXELS))
        }
        value = drawn
    }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(if (recipe.textOnly) "Looks" else "Templates", style = MaterialTheme.typography.labelLarge)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Look.ALL.forEachIndexed { index, look ->
                val chosen = look.matches(recipe)
                val shape = RoundedCornerShape(14.dp)
                Column(Modifier.width(84.dp).clip(shape).clickable(role = Role.Button) { onPick(look) }
                    .semantics { contentDescription = "${look.name} look"; selected = chosen },
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(84.dp).clip(shape).background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(if (chosen) 3.dp else 1.dp,
                            if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant, shape)) {
                        previews.getOrNull(index)?.let { Image(it, null, Modifier.fillMaxSize().padding(4.dp)) }
                    }
                    Text(look.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** 84 dp at a phone's three pixels per dp. */
private const val LOOK_PIXELS = 252
