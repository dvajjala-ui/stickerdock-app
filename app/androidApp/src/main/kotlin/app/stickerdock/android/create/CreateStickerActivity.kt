package app.stickerdock.android.create

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.AtomicFile
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import app.stickerdock.android.AppGraph
import app.stickerdock.android.keyboard.KeyboardData
import app.stickerdock.android.media.StickerNormalizer
import app.stickerdock.core.StickerKind
import app.stickerdock.core.StickerRules
import app.stickerdock.create.CaptionFont
import app.stickerdock.create.CreateText
import app.stickerdock.create.CreatorLayout
import app.stickerdock.create.DraftText
import app.stickerdock.create.EditFile
import app.stickerdock.create.LeaveDialog
import app.stickerdock.create.MoreMakerStyles
import app.stickerdock.create.PhotoFrame
import app.stickerdock.create.SavedEdit
import app.stickerdock.create.checked
import app.stickerdock.create.photoFrame
import app.stickerdock.create.DrawControls
import app.stickerdock.create.DrawingArea
import app.stickerdock.create.Lasso
import app.stickerdock.create.LassoEditor
import app.stickerdock.create.LassoText
import app.stickerdock.create.MoveText
import app.stickerdock.create.Pen
import app.stickerdock.create.PlacedEmoji
import app.stickerdock.create.SecondLine
import app.stickerdock.create.PlacedPhoto
import app.stickerdock.create.SecondLineControls
import app.stickerdock.create.SecondPhoto
import app.stickerdock.create.SecondPhotoControls
import app.stickerdock.create.StickerPart
import app.stickerdock.create.moved
import app.stickerdock.create.touched
import app.stickerdock.create.StickerEditGroup
import app.stickerdock.create.movesParts
import app.stickerdock.create.StickerEditHistory
import app.stickerdock.create.previewSquare
import app.stickerdock.library.AddResult
import app.stickerdock.library.Origin
import app.stickerdock.ui.StickerDockTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

/**
 * Photo → sticker: optional background removal, white outline, outlined caption, pinch/drag to place, and a strip of
 * ready-made looks drawn with the user's own photo. Started without a photo ([startText]) it makes a text sticker.
 */
class CreateStickerActivity : ComponentActivity() {
    private lateinit var checkpointId: String
    /** The second photo just chosen, until the screen has read it. */
    private var chosenPhoto by mutableStateOf<Uri?>(null)
    private val photoPicker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { if (it != null) chosenPhoto = it }
    private fun checkpoint(stage: String) = AtomicFile(File(cacheDir, "cutout-$checkpointId-$stage.png"))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        checkpointId = savedInstanceState?.getString("cutoutCheckpoint") ?: UUID.randomUUID().toString()
        enableEdgeToEdge()
        // After process death the system brings this activity back with the same intent, so the photo is still known.
        val textOnly = intent.getBooleanExtra(EXTRA_TEXT, false)
        val uri = intent.data
        val editId = intent.getStringExtra(EXTRA_EDIT)
        val draft = intent.getBooleanExtra(EXTRA_DRAFT, false)
        if (uri == null && !textOnly && editId == null && !draft) { finish(); return }
        setContent {
            StickerDockTheme {
                ThemedSystemBars()
                if (editId == null && !draft) CreateScreen(uri, textOnly, null, draft = false) else {
                    val again by produceState<EditFile?>(null) {
                        value = withContext(Dispatchers.IO) { AppGraph.get(this@CreateStickerActivity).library.run { if (editId == null) draft() else edit(editId) } }
                        if (value == null) {
                            Toast.makeText(this@CreateStickerActivity, if (draft) DraftText.DAMAGED else CreateText.CANT_EDIT, Toast.LENGTH_LONG).show()
                            finish()
                        }
                    }
                    again?.let { CreateScreen(null, it.edit.textOnly, it, draft) } ?: Surface(Modifier.fillMaxSize()) {}
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString("cutoutCheckpoint", checkpointId)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) {
            intent.data?.let { PickedMedia.release(this, it) }
            checkpoint("brush").delete()
            checkpoint("applied").delete()
            checkpoint("second").delete()
            checkpoint("second-cut").delete()
        }
    }

    private fun readCheckpoint(stage: String, photo: Bitmap): Bitmap? =
        readCheckpoint(stage)?.takeIf { it.width == photo.width && it.height == photo.height }

    private fun readCheckpoint(stage: String): Bitmap? =
        runCatching { checkpoint(stage).openRead().use { BitmapFactory.decodeStream(it) } }.getOrNull()

    private fun writeCheckpoint(stage: String, bitmap: Bitmap): Boolean {
        val file = checkpoint(stage)
        try {
            val stream = file.startWrite()
            try {
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream))
                file.finishWrite(stream)
            } catch (failure: Exception) {
                file.failWrite(stream)
                throw failure
            }
            return true
        } catch (_: Exception) {
            Toast.makeText(this, "Couldn't keep your touch-ups. Save the sticker before leaving.", Toast.LENGTH_LONG).show()
            return false
        }
    }

    private fun noCutout(outcome: Cutout.Result?): String =
        if (outcome == Cutout.Result.ModelDownloading) "Still setting up background removal. Try again in a moment."
        else "Couldn't find a subject in this photo. Try another one."

    @Composable
    private fun CreateScreen(uri: Uri?, textOnly: Boolean, again: EditFile?, draft: Boolean) {
        val graph = remember { AppGraph.get(this) }
        val scope = rememberCoroutineScope()
        var source by remember { mutableStateOf<Bitmap?>(null) }
        var cutout by remember { mutableStateOf<Bitmap?>(null) }
        // The subject at the photo's own size (untrimmed), kept so the touch-up brush can line it up with the
        // original photo; [cutout] is this trimmed for framing.
        var rawForeground by remember { mutableStateOf<Bitmap?>(null) }
        var touchUp by rememberSaveable { mutableStateOf(false) }
        var lasso by rememberSaveable { mutableStateOf(false) }
        var brushCheckpoint by remember { mutableStateOf<Bitmap?>(null) }
        // The caption, placement and background choice survive when Android restores this screen.
        var useCutout by rememberSaveable { mutableStateOf(false) }
        var cutoutBusy by remember { mutableStateOf(false) }
        val blank = remember { again?.edit?.toRecipe() ?: CreateRecipe(textOnly = textOnly) }
        var recipe by rememberSaveable(stateSaver = RecipeSaver) { mutableStateOf(blank) }
        val history = remember { StickerEditHistory<CreateRecipe>() }
        var drawing by rememberSaveable { mutableStateOf(false) }
        var pen by remember { mutableStateOf(Pen()) }
        fun edit(next: CreateRecipe, group: StickerEditGroup? = null) {
            if (next == recipe) return
            history.record(recipe, group)
            recipe = next
        }
        var preview by remember { mutableStateOf<Bitmap?>(null) }
        var saving by remember { mutableStateOf(false) }
        var leaveAsked by remember { mutableStateOf(false) }
        var packMenu by remember { mutableStateOf(false) }
        // 18+ packs only show when the 18+ setting is on (review A16).
        val packs = remember { graph.library.packs(includeAdult = KeyboardData.adultEnabled(this)).filter { it.kind == StickerKind.STATIC && it.count < StickerRules.MAX_PACK } }
        var targetPackId by rememberSaveable { mutableStateOf(packs.firstOrNull { it.origin == "CREATED" }?.id) }
        val targetPack = packs.firstOrNull { it.id == targetPackId }

        LaunchedEffect(uri) {
            // Edited again: the picture was kept beside the sticker.
            if (again?.picture != null) {
                source = withContext(Dispatchers.IO) { BitmapFactory.decodeByteArray(again.picture, 0, again.picture!!.size) }
                if (source == null) {
                    Toast.makeText(this@CreateStickerActivity, CreateText.CANT_EDIT, Toast.LENGTH_LONG).show()
                    finish()
                }
                return@LaunchedEffect
            }
            // A text sticker has no photo: a clear 1 px subject stands in, and the composer draws only the words.
            if (uri == null) { source = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888); return@LaunchedEffect }
            // Empty, huge, not a picture, or a read grant that is gone: a sentence and back out, never a crash (review A2).
            when (val read = withContext(Dispatchers.IO) { PickedMedia.readImage(this@CreateStickerActivity, uri) }) {
                is PickedMedia.Image.Ok -> source = read.bitmap
                is PickedMedia.Image.Failed -> {
                    graph.events.record("create", "couldn't open image: ${read.log}")
                    Toast.makeText(this@CreateStickerActivity, read.message, Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }
        // Runs when the switch is turned on, and again after process death if it was on (the cutout itself isn't saved).
        LaunchedEffect(source, useCutout) {
            val photo = source ?: return@LaunchedEffect
            if (!useCutout || cutout != null) return@LaunchedEffect
            cutoutBusy = true
            val applied = withContext(Dispatchers.IO) { readCheckpoint("applied", photo) }
            val outcome = if (applied == null) withContext(Dispatchers.Default) { Cutout.subject(photo) } else null
            val found = applied ?: (outcome as? Cutout.Result.Found)?.bitmap
            brushCheckpoint = if (touchUp && found != null) withContext(Dispatchers.IO) {
                readCheckpoint("brush", photo)
            } else null
            rawForeground = found
            cutout = found?.let { withContext(Dispatchers.Default) { Cutout.trim(it) } }
            cutoutBusy = false
            if (cutout == null) {
                useCutout = false
                val message = noCutout(outcome)
                touchUp = false
                graph.events.record("create", "cutout: ${outcome?.let { it::class.simpleName }}")
                Toast.makeText(this@CreateStickerActivity, message, Toast.LENGTH_LONG).show()
            }
        }
        val second = remember { SecondPhoto() }
        LaunchedEffect(Unit) {
            // Opened again, or brought back by Android: the second photo is in the sticker's file or in this screen's own.
            val placed = recipe.photo ?: return@LaunchedEffect
            val (whole, cut) = withContext(Dispatchers.IO) {
                (readCheckpoint("second") ?: again?.second?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }) to readCheckpoint("second-cut")
            }
            if (whole == null) { recipe = recipe.copy(photo = null); return@LaunchedEffect }
            second.set(whole.asImageBitmap(), clear = placed.cut && cut == null)
            if (cut != null) second.cut = cut.asImageBitmap()
        }
        LaunchedEffect(chosenPhoto) {
            val chosen = chosenPhoto ?: return@LaunchedEffect
            second.busy = true
            val read = try {
                withContext(Dispatchers.IO) { PickedMedia.readImage(this@CreateStickerActivity, chosen) }
            } finally {
                second.busy = false
            }
            when (read) {
                is PickedMedia.Image.Ok -> {
                    val (picture, clear) = withContext(Dispatchers.Default) {
                        val clear = read.bitmap.hasClearPixels()
                        (if (clear) Cutout.trim(read.bitmap) else read.bitmap) to clear
                    }
                    withContext(Dispatchers.IO) { checkpoint("second-cut").delete(); writeCheckpoint("second", picture) }
                    second.set(picture.asImageBitmap(), clear)
                    edit(recipe.copy(photo = PlacedPhoto(cut = clear)))
                }
                is PickedMedia.Image.Failed -> Toast.makeText(this@CreateStickerActivity, read.message, Toast.LENGTH_LONG).show()
            }
            chosenPhoto = null
        }
        val cutSecond: (Boolean) -> Unit = cut@{ on ->
            val whole = second.whole
            if (!on || second.cut != null || whole == null) { recipe.photo?.let { edit(recipe.copy(photo = it.copy(cut = on))) }; return@cut }
            second.busy = true
            scope.launch {
                val outcome = withContext(Dispatchers.Default) { Cutout.subject(whole.asAndroidBitmap()) }
                val found = (outcome as? Cutout.Result.Found)?.let { withContext(Dispatchers.Default) { Cutout.trim(it.bitmap) } }
                second.busy = false
                if (found == null) {
                    Toast.makeText(this@CreateStickerActivity, noCutout(outcome), Toast.LENGTH_LONG).show()
                    return@launch
                }
                second.cut = found.asImageBitmap()
                recipe.photo?.let { edit(recipe.copy(photo = it.copy(cut = true))) }
                withContext(Dispatchers.IO) { writeCheckpoint("second-cut", found) }
            }
        }
        val subject = if (useCutout) cutout ?: source else source
        // A draft asks each time: it can only be thrown away here.
        val changed = recipe != blank || useCutout || draft
        val leave: () -> Unit = {
            when (leaveRule(changed, making = false, saving = saving)) {
                Leave.NOW -> finish()
                Leave.WAIT -> Unit // the write takes a moment; the screen closes itself when it is done
                else -> leaveAsked = true
            }
        }
        // Only intercept system back when there is something to ask, so an untouched creator closes as usual.
        BackHandler(enabled = leaveRule(changed, making = false, saving = saving) != Leave.NOW, onBack = leave)
        fun Bitmap.isSeeThrough() = useCutout || again?.edit?.seeThrough == true || hasClearPixels()
        val keepDraft: () -> Unit = {
            saving = true
            lifecycleScope.launch {
                snapshotFlow { cutoutBusy || second.waiting(recipe.photo) }.first { !it }
                val picture = if (useCutout) cutout ?: source else source
                val kept = picture != null && withContext(NonCancellable + Dispatchers.IO) {
                    runCatching { graph.library.saveDraft(editFile(picture, recipe, picture.isSeeThrough(), second.shown(recipe.photo))) }.isSuccess
                }
                saving = false; leaveAsked = false
                Toast.makeText(this@CreateStickerActivity, if (kept) DraftText.KEPT else DraftText.FAILED, Toast.LENGTH_LONG).show()
                if (kept) finish()
            }
        }
        if (leaveAsked && !saving) LeaveDialog(stopping = false, onStay = { leaveAsked = false },
            onLeave = { if (draft) graph.library.deleteDraft(); finish() },
            draft = DraftText.question(replaces = remember { graph.library.hasDraft() }, resumed = draft), onDraft = keepDraft)
        LaunchedEffect(subject) {
            val s = subject ?: return@LaunchedEffect
            // Draws the newest settings as soon as the last picture is done, so a drag is followed while it goes on.
            snapshotFlow { recipe to second.shown(recipe.photo) }.collect { (now, other) ->
                preview = withContext(Dispatchers.Default) { StickerComposer.render(s, now, other) }
            }
        }
        val words = remember(recipe) { StickerComposer.words(recipe) }
        val secondWords = remember(recipe) { StickerComposer.secondWords(recipe) }
        // Every look drawn with this photo and caption (Sticker.ly's step 2); typing waits a moment before eleven redraws.
        val lookPreviews by produceState(emptyList<Bitmap>(), subject, recipe.caption, recipe.captionScale, recipe.zoom,
            recipe.offsetX, recipe.offsetY, recipe.captionFont, recipe.captionX, recipe.captionY, recipe.second) {
            val s = subject ?: return@produceState
            delay(250)
            val base = recipe.copy(lines = emptyList(), emojis = emptyList(), photo = null) // the strip shows looks; it isn't redrawn for each of these
            // Stops between looks once the text or photo has moved on, so an outdated strip doesn't hold a core.
            value = withContext(Dispatchers.Default) {
                Look.ALL.map { ensureActive(); StickerComposer.thumbnail(s, it.applyTo(base)) }
            }
        }

        // Full-screen touch-up over the cutout; returns an edited subject (or keeps the original on cancel).
        val foregroundForEdit = rawForeground
        val sourceForEdit = source
        if (touchUp && foregroundForEdit != null && sourceForEdit != null) {
            val closeBrush = {
                checkpoint("brush").delete()
                brushCheckpoint = null
                touchUp = false
            }
            // Back from the touch-up returns to the sticker (same as its Cancel), not out of the creator.
            BackHandler(onBack = closeBrush)
            TouchUpEditor(sourceForEdit, foregroundForEdit, resumed = brushCheckpoint, lifecycle = lifecycle,
                checkpoint = { bitmap ->
                    // Keep the cutout the brush started from, so recovery can still offer Cancel or Reset.
                    writeCheckpoint("applied", foregroundForEdit) && writeCheckpoint("brush", bitmap)
                },
                onDone = { edited ->
                    // Trim first, then apply the new cutout and leave the editor together, so the main screen
                    // never briefly shows — or a quick Save never uses — the pre-touch-up cutout.
                    scope.launch {
                        val trimmed = withContext(Dispatchers.Default) { Cutout.trim(edited) }
                        writeCheckpoint("applied", edited)
                        rawForeground = edited
                        cutout = trimmed
                        useCutout = true
                        closeBrush()
                    }
                },
                onCancel = closeBrush)
            return
        }

        if (lasso && sourceForEdit != null) {
            BackHandler { lasso = false }
            LassoEditor(remember(sourceForEdit) { sourceForEdit.asImageBitmap() }, onDone = { line ->
                scope.launch {
                    val cut = withContext(Dispatchers.Default) { Lasso.cut(sourceForEdit.asImageBitmap(), line)?.asAndroidBitmap() }
                    if (cut == null) Toast.makeText(this@CreateStickerActivity, LassoText.NOTHING, Toast.LENGTH_LONG).show() else {
                        val trimmed = withContext(Dispatchers.Default) { Cutout.trim(cut) }
                        withContext(Dispatchers.IO) { writeCheckpoint("applied", cut) }
                        // The cut-out first, so turning the switch on finds it and doesn't look for one itself.
                        rawForeground = cut
                        cutout = trimmed
                        useCutout = true
                    }
                    lasso = false
                }
            }, onCancel = { lasso = false })
            return
        }

        val saveSticker: () -> Unit = save@{
            val picture = subject
            if (saving || picture == null) return@save
            saving = true
            val chosen = recipe
            val other = second.shown(chosen.photo)
            val pack = targetPack?.id
            val seeThrough = picture.isSeeThrough()
            // Leaving the screen must not cut the write short.
            lifecycleScope.launch {
                val saved = withContext(NonCancellable + Dispatchers.IO) { runCatching { save(picture, chosen, pack, seeThrough, other) } }
                saving = false
                val message = saved.getOrElse {
                    graph.events.record("create", "save failed: ${it.javaClass.simpleName}")
                    "Couldn't save the sticker. Try again."
                }
                Toast.makeText(this@CreateStickerActivity, message, Toast.LENGTH_LONG).show()
                if (saved.isSuccess && message.startsWith("Saved")) {
                    if (draft) graph.library.deleteDraft()
                    finish()
                }
            }
        }
        Surface(Modifier.fillMaxSize()) {
            CreatorLayout(topBar = { CreatorTopBar(if (again != null && !draft) CreateText.EDIT else if (textOnly) "Make a text sticker" else "Make a sticker", leave) }, picture = {
                Box(Modifier.previewSquare()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .movesParts(!saving && !drawing, {
                        history.settle()
                        recipe.emojis.touched(it) ?: when {
                            secondWords?.holds(it) == true -> StickerPart.SECOND
                            textOnly || words?.holds(it) == true -> StickerPart.WORDS
                            second.shown(recipe.photo)?.let { picture -> recipe.photo?.holds(it, picture.width, picture.height) } == true -> StickerPart.SECOND_PHOTO
                            else -> StickerPart.PHOTO
                        }
                    }) { part, pan, zoom ->
                        if (part >= 0) {
                            edit(recipe.copy(emojis = recipe.emojis.moved(part, pan, zoom)), StickerEditGroup.EMOJI_POSITION)
                        } else if (part == StickerPart.SECOND) {
                            if (secondWords != null) edit(recipe.copy(second = recipe.second.moved(secondWords.box, pan, zoom)), StickerEditGroup.SECOND_POSITION)
                        } else if (part == StickerPart.SECOND_PHOTO) {
                            edit(recipe.copy(photo = recipe.photo?.moved(pan, zoom)), StickerEditGroup.SECOND_PHOTO)
                        } else if (part == StickerPart.PHOTO) {
                            val minZoom = if (recipe.frame != PhotoFrame.NONE) 1f else 0.5f
                            edit(recipe.copy(zoom = (recipe.zoom * zoom).coerceIn(minZoom, 3f),
                                offsetX = (recipe.offsetX + pan.x).coerceIn(-0.5f, 0.5f),
                                offsetY = (recipe.offsetY + pan.y).coerceIn(-0.5f, 0.5f)), StickerEditGroup.PHOTO_POSITION)
                        } else if (words != null) {
                            edit(recipe.copy(captionX = words.box.movedX(recipe.captionX, pan.x), captionY = words.box.movedY(recipe.captionY, pan.y),
                                captionScale = (recipe.captionScale * zoom).coerceIn(0.6f, 1.6f)), StickerEditGroup.TEXT_POSITION)
                        }
                    }, contentAlignment = Alignment.Center) {
                    preview?.let { Image(it.asImageBitmap(), "Sticker preview", Modifier.fillMaxSize()) }
                        ?: Text("Loading…")
                    if (drawing && !saving && preview != null) DrawingArea(recipe.lines, pen) { line ->
                        if (recipe.lines.size < Pen.MAX_LINES) edit(recipe.copy(lines = recipe.lines + line))
                    }
                }
            }, actions = {
                Button(onClick = saveSticker, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    enabled = preview != null && !saving && !cutoutBusy && !second.waiting(recipe.photo) &&
                        (!textOnly || recipe.caption.isNotBlank() || recipe.second.text.isNotBlank() || recipe.emojis.isNotEmpty() || recipe.lines.isNotEmpty())) {
                    Text(if (saving) "Saving…" else "Save sticker")
                }
            }) {
                if (!drawing && (!textOnly || recipe.caption.isNotBlank() || recipe.second.text.isNotBlank() || recipe.emojis.isNotEmpty())) Text(when {
                    recipe.emojis.isNotEmpty() || recipe.photo != null -> MoveText.ANYTHING
                    textOnly -> MoveText.WORDS
                    recipe.caption.isBlank() && recipe.second.text.isBlank() -> MoveText.PHOTO
                    else -> MoveText.PHOTO_AND_WORDS
                }, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ history.undo(recipe)?.let { recipe = it } }, Modifier.heightIn(min = 48.dp), enabled = !saving && history.canUndo) { Text("Undo") }
                    OutlinedButton({ history.redo(recipe)?.let { recipe = it } }, Modifier.heightIn(min = 48.dp), enabled = !saving && history.canRedo) { Text("Redo") }
                }
                DrawControls(drawing, { drawing = it }, pen, { pen = it }, recipe.lines, { edit(recipe.copy(lines = emptyList())) },
                    recipe.emojis, { edit(recipe.copy(emojis = it)) }, enabled = !saving)
                LooksRow(lookPreviews, recipe) { edit(it.applyTo(recipe)) }
                if (!textOnly) {
                    // A picture kept as a cut-out has no background left to remove.
                    if (again?.edit?.seeThrough != true || useCutout) Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (cutoutBusy) "Removing background…" else "Remove background", Modifier.weight(1f))
                        Switch(useCutout, { useCutout = it }, enabled = !cutoutBusy && !saving && source != null)
                    }
                    OutlinedButton({ lasso = true }, Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        enabled = !cutoutBusy && !saving && source != null) { Text(LassoText.OPEN) }
                    if (useCutout && rawForeground != null && !cutoutBusy) {
                        OutlinedButton({ touchUp = true }, Modifier.fillMaxWidth()) { Text("Touch up cutout (erase / bring back)") }
                    }
                    SecondPhotoControls(recipe.photo, second, enabled = !saving, onAdd = {
                        runCatching { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                    }, onCut = cutSecond) { edit(recipe.copy(photo = null)) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("White outline", Modifier.weight(1f))
                        Switch(recipe.outline, { edit(recipe.copy(outline = it)) })
                    }
                }
                OutlinedTextField(recipe.caption, { edit(recipe.copy(caption = it.take(80)), StickerEditGroup.CAPTION) }, Modifier.fillMaxWidth(),
                    label = { Text(if (textOnly) "Your text (Hinglish welcome)" else "Caption (Hinglish welcome)") },
                    singleLine = false, maxLines = if (textOnly) 5 else 3)
                if (recipe.caption.isNotBlank()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (!textOnly) {
                            FilterChip(recipe.captionAtTop, { edit(recipe.copy(captionAtTop = true, captionX = 0f, captionY = 0f, second = recipe.second.home())) }, { Text("Top") })
                            FilterChip(!recipe.captionAtTop, { edit(recipe.copy(captionAtTop = false, captionX = 0f, captionY = 0f, second = recipe.second.home())) }, { Text("Bottom") })
                        } else Text("Size")
                        Slider(recipe.captionScale, { edit(recipe.copy(captionScale = it), StickerEditGroup.TEXT_SIZE) },
                            Modifier.weight(1f), valueRange = 0.6f..1.6f)
                    }
                    ChoiceRow(if (textOnly) "Text style" else "Caption style", CaptionLayer.labels, recipe.captionStyle) {
                        edit(recipe.copy(captionStyle = it))
                    }
                    ChoiceRow("Font", CaptionFont.labels, recipe.captionFont) { edit(recipe.copy(captionFont = it)) }
                }
                SecondLineControls(recipe.caption, recipe.second, enabled = !saving) { next, group -> edit(recipe.copy(second = next), group) }
                MoreMakerStyles(enabled = !saving) {
                    if (!textOnly) ChoiceRow("Frame", PhotoFrame.entries.map { it.title }, recipe.frame.ordinal) {
                        edit(recipe.copy(frame = PhotoFrame.entries[it]))
                    }
                    ChoiceRow("Backdrop", Backdrop.labels, recipe.backdrop) { edit(recipe.copy(backdrop = it)) }
                    ChoiceRow("Stamp", STAMPS.map { it.ifEmpty { "None" } }, STAMPS.indexOf(recipe.stamp).coerceAtLeast(0)) {
                        edit(recipe.copy(stamp = STAMPS[it]))
                    }
                }
                Box {
                    OutlinedButton({ packMenu = true }, Modifier.fillMaxWidth()) {
                        Text("Save to: " + (targetPack?.name ?: "New pack “My creations”"))
                    }
                    DropdownMenu(packMenu, { packMenu = false }) {
                        DropdownMenuItem({ Text("New pack “My creations”") }, { targetPackId = null; packMenu = false })
                        packs.forEach { p -> DropdownMenuItem({ Text("${p.name} (${p.count}/30)") }, { targetPackId = p.id; packMenu = false }) }
                    }
                }
                if (saving) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
    }

    private fun save(subject: Bitmap, recipe: CreateRecipe, packId: String?, seeThrough: Boolean, second: ImageBitmap?): String {
        val library = AppGraph.get(this).library
        val rendered = StickerComposer.render(subject, recipe, second)
        val bytes = try { StickerNormalizer.encodeStatic(rendered) } finally { rendered.recycle() } ?: return "Couldn't fit the sticker under 100 KB. Try another photo."
        val written = SecondLine.both(recipe.caption, recipe.second)
        val tags = written.lowercase().split(Regex("\\W+")).filter { it.length > 1 }.joinToString(" ")
        val result = library.addSticker(bytes, Origin.CREATE, originRef = "Created", label = written, tags = tags,
            dhash = StickerNormalizer.dhash(bytes))
        val id = when (result) {
            is AddResult.Added -> result.id
            is AddResult.Duplicate -> return "You already have this sticker"
            is AddResult.Rejected -> return result.reason
        }
        // Best effort: a sticker that can't be opened again is still a sticker.
        runCatching { library.saveEdit(id, editFile(subject, recipe, seeThrough, second)) }
        val target = packId ?: library.packs(includeAdult = KeyboardData.adultEnabled(this)).firstOrNull { it.origin == "CREATED" && it.kind == StickerKind.STATIC && it.count < 30 }?.id
            ?: library.createPack("My creations", StickerKind.STATIC, origin = "CREATED")
        library.addToPack(target, listOf(id))
        return "Saved to ${library.pack(target)?.name}"
    }

    /**
     * Ready-made looks, each drawn with the user's own photo and caption; a tap takes the look's style (and its sample
     * line while the caption is empty). The chosen look is outlined.
     */
    @Composable
    private fun LooksRow(previews: List<Bitmap>, recipe: CreateRecipe, onPick: (Look) -> Unit) {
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
                            previews.getOrNull(index)?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize().padding(4.dp)) }
                        }
                        Text(look.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    /** A label and a scrolling row of chips, one of them chosen. */
    @Composable
    private fun ChoiceRow(label: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                options.forEachIndexed { index, option -> FilterChip(index == selected, { onSelect(index) }, { Text(option) }) }
            }
        }
    }

    companion object {
        /** Emoji stamps for the chest, like Sticker.ly's "Emotion" templates. */
        private val STAMPS = listOf("", "💔", "🔥", "😂", "💀", "👉👈", "🙏", "❤️", "😭", "🤡")

        /** [CreateRecipe] as a plain list, so the caption, placement and look come back after process death. */
        private val RecipeSaver = listSaver<CreateRecipe, Any>(
            save = { listOf(it.caption, it.captionAtTop, it.captionScale, it.outline, it.zoom, it.offsetX, it.offsetY,
                it.captionStyle, it.backdrop, it.stamp, it.textOnly, it.frame.name, it.captionFont, it.captionX, it.captionY,
                Pen.encode(it.lines), PlacedEmoji.encode(it.emojis), SecondLine.encode(it.second), PlacedPhoto.encode(it.photo)) },
            restore = {
                CreateRecipe(it[0] as String, it[1] as Boolean, it[2] as Float, it[3] as Boolean, it[4] as Float,
                    it[5] as Float, it[6] as Float, it.getOrNull(7) as? Int ?: 0, it.getOrNull(8) as? Int ?: 0,
                    it.getOrNull(9) as? String ?: "", it.getOrNull(10) as? Boolean ?: false,
                    PhotoFrame.entries.firstOrNull { frame -> frame.name == it.getOrNull(11) } ?: PhotoFrame.NONE,
                    it.getOrNull(12) as? Int ?: CaptionFont.BOLD,
                    it.getOrNull(13) as? Float ?: 0f, it.getOrNull(14) as? Float ?: 0f,
                    Pen.decode(it.getOrNull(15) as? String), PlacedEmoji.decode(it.getOrNull(16) as? String),
                    SecondLine.decode(it.getOrNull(17) as? String), PlacedPhoto.decode(it.getOrNull(18) as? String))
            },
        )

        private fun CreateRecipe.toSaved(seeThrough: Boolean) = SavedEdit(caption, captionAtTop, captionScale, outline, zoom, offsetX, offsetY,
            captionStyle, backdrop, stamp, textOnly, frame.name, seeThrough, captionFont, captionX, captionY, lines, emojis, second, photo)

        private fun SavedEdit.toRecipe() = checked().run { CreateRecipe(caption, captionAtTop, captionScale, outline, zoom, offsetX, offsetY,
            captionStyle.coerceIn(CaptionLayer.labels.indices), backdrop.coerceIn(Backdrop.labels.indices), stamp, textOnly, photoFrame(),
            captionFont.coerceIn(CaptionFont.labels.indices), captionX, captionY, lines, emojis, second, photo) }

        private fun editFile(subject: Bitmap, recipe: CreateRecipe, seeThrough: Boolean, second: ImageBitmap?) =
            EditFile(recipe.toSaved(seeThrough), if (recipe.textOnly) null else subject.kept(),
                second?.takeIf { recipe.photo != null }?.asAndroidBitmap()?.kept())

        /** The picture as it is kept beside the sticker for editing it again. */
        private fun Bitmap.kept(): ByteArray = ByteArrayOutputStream().also {
            @Suppress("DEPRECATION")
            val format = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
            check(compress(format, EditFile.QUALITY, it)) { "Couldn't keep the picture" }
        }.toByteArray()

        /** Some of it is at least half clear: a picture that came without a background. */
        private fun Bitmap.hasClearPixels(): Boolean {
            if (!hasAlpha()) return false
            val row = IntArray(width)
            return (0 until height).any { y -> getPixels(row, 0, width, 0, y, width, 1); row.any { (it ushr 24) < 128 } }
        }

        private const val EXTRA_TEXT = "text_sticker"
        private const val EXTRA_EDIT = "edit_sticker"
        private const val EXTRA_DRAFT = "draft"

        /** The creator with the sticker left half-made. */
        fun startDraft(context: Context) {
            context.startActivity(Intent(context, CreateStickerActivity::class.java).putExtra(EXTRA_DRAFT, true))
        }

        /** The creator with what the sticker was made from. Saving makes a new sticker and leaves this one as it is. */
        fun startEdit(context: Context, stickerId: String) {
            context.startActivity(Intent(context, CreateStickerActivity::class.java).putExtra(EXTRA_EDIT, stickerId))
        }

        /** The creator with no photo: a text sticker. */
        fun startText(context: Context) {
            context.startActivity(Intent(context, CreateStickerActivity::class.java).putExtra(EXTRA_TEXT, true))
        }

        fun start(context: Context, image: Uri) {
            PickedMedia.keep(context, image)
            context.startActivity(Intent(context, CreateStickerActivity::class.java).setData(image)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }
    }
}
