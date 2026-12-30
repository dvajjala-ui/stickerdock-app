package app.stickerdock.android.create

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import app.stickerdock.android.AppGraph
import app.stickerdock.android.imports.readBounded
import app.stickerdock.android.media.AnimatedReencoder
import app.stickerdock.android.media.AnimatedReencoder.MovingPicture
import app.stickerdock.android.media.AnimatedReencoder.VideoResult
import app.stickerdock.android.media.StickerNormalizer
import app.stickerdock.android.media.TrimMath
import app.stickerdock.android.media.TrimMath.Grab
import app.stickerdock.android.media.VideoStickerMath
import app.stickerdock.android.sound.SoundMade
import app.stickerdock.android.sound.SoundMaker
import app.stickerdock.core.StickerKind
import app.stickerdock.core.StickerRules
import app.stickerdock.create.ClipAgain
import app.stickerdock.create.ClipControls
import app.stickerdock.create.CreateRecipe
import app.stickerdock.create.CreateText
import app.stickerdock.create.CreatorLayout
import app.stickerdock.create.DrawingArea
import app.stickerdock.create.EditFile
import app.stickerdock.create.LeaveDialog
import app.stickerdock.create.SavedEdit
import app.stickerdock.create.SecondLine
import app.stickerdock.create.movesOnClip
import app.stickerdock.create.previewSquare
import app.stickerdock.create.rememberClipEdit
import app.stickerdock.library.AddResult
import app.stickerdock.library.Origin
import app.stickerdock.library.StickerSound
import app.stickerdock.ui.StickerDockTheme
import coil3.compose.AsyncImage
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * A part of a video or GIF → moving sticker: a filmstrip trimmer picks 0.5–5 s, words, emoji and drawing go on every frame,
 * and the encoder (10 fps) lowers frame rate or length when that is what it takes to fit WhatsApp's 500 KB.
 */
class CreateVideoStickerActivity : ComponentActivity() {
    /** Raised by "Stop and leave"; the encoder checks it before every frame. */
    private val stop = AtomicBoolean(false)

    /** "Choose another one" on the couldn't-open screen: one video or GIF, then this creator again with it. */
    private val picker = registerForActivityResult(PickedMedia.PickClip()) { uri ->
        if (uri != null) { start(this, uri); finish() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // After process death the system brings this activity back with the same intent, so the clip is still known.
        val editId = intent.getStringExtra(EXTRA_EDIT)
        val uri = intent.data ?: if (editId != null) Uri.EMPTY else { finish(); return }
        setContent { StickerDockTheme { ThemedSystemBars(); Screen(uri, editId) } }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (isFinishing) intent.data?.let { PickedMedia.release(this, it) }
    }

    /** What is known about the picked clip. */
    private sealed interface Clip {
        data object Opening : Clip
        /** [picture] is set for a GIF or moving WebP, whose frames don't come from the video decoder. */
        data class Ready(val durationMs: Long, val hasSound: Boolean, val picture: MovingPicture? = null, val again: Again? = null) : Clip
        /** Can't be made into a sticker; [message] says why in plain words. */
        data class Broken(val message: String) : Clip
    }

    /** A sticker made here, opened again: its settings and the sound it has. Its clip is then the picture. */
    private class Again(val edit: SavedEdit, val sound: StickerSound?)

    /** The inputs one encode was made from. */
    private data class Inputs(val startMs: Long, val lengthMs: Long, val recipe: CreateRecipe) {
        val window get() = TrimMath.Window(startMs, startMs + lengthMs)
    }

    @Composable
    private fun Screen(uri: Uri, editId: String?) {
        var clip by remember { mutableStateOf<Clip>(Clip.Opening) }
        LaunchedEffect(uri) { clip = withContext(Dispatchers.IO) { if (editId == null) open(uri) else openAgain(editId) } }
        DisposableEffect(clip) { val picture = (clip as? Clip.Ready)?.picture; onDispose { picture?.close() } }

        Surface(Modifier.fillMaxSize()) {
            when (val c = clip) {
                Clip.Opening -> Column(Modifier.safeDrawingPadding()) {
                    CreatorTopBar("Make a moving sticker", ::finish)
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                }
                is Clip.Broken -> Column(Modifier.safeDrawingPadding()) {
                    CreatorTopBar("Make a moving sticker", ::finish)
                    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(c.message, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                        if (editId == null) Button({
                            runCatching { picker.launch(PickedMedia.PickClip.ANY) }
                                .onFailure { finish() }
                        }, Modifier.heightIn(min = 48.dp)) { Text("Choose another one") }
                        OutlinedButton(::finish, Modifier.heightIn(min = 48.dp)) { Text("Go back") }
                    }
                }
                is Clip.Ready -> Editor(uri, c.durationMs, c.hasSound && (c.again != null || SoundMaker.available), c.picture, c.again)
            }
        }
    }

    @Composable
    private fun Editor(uri: Uri, durationMs: Long, hasSound: Boolean, picture: MovingPicture?, again: Again?) {
        val scope = rememberCoroutineScope()
        // The trim and what was put on the clip survive process death; -1 means "not chosen yet".
        var startMs by rememberSaveable { mutableLongStateOf(-1L) }
        var endMs by rememberSaveable { mutableLongStateOf(-1L) }
        val edit = rememberClipEdit(remember { again?.let { ClipAgain.recipe(it.edit) } ?: CreateRecipe() })
        var keepSound by rememberSaveable { mutableStateOf(true) }
        val fresh = remember(durationMs) {
            again?.edit?.let { TrimMath.clamp(TrimMath.Window(it.fromMs, it.toMs), durationMs) } ?: TrimMath.initial(durationMs)
        }
        val window = if (startMs < 0) fresh else TrimMath.clamp(TrimMath.Window(startMs, endMs), durationMs)
        var grabbed by remember { mutableStateOf(Grab.NONE) }
        val setWindow: (TrimMath.Window, Grab) -> Unit = { w, edge -> startMs = w.startMs; endMs = w.endMs; grabbed = edge }

        // An encode is tagged with the inputs it was made from, so a clip finished after the user moved on is never
        // shown or saved for the new inputs (review A15).
        var encoded by remember { mutableStateOf<Pair<Inputs, VideoResult.Success>?>(null) }
        // What the sticker can be opened from again. A small GIF is kept itself; of anything else a copy of the chosen part, made once for it.
        val file = picture?.bytes?.takeIf { it.size <= ClipAgain.MAX_BYTES }
        var plain by remember { mutableStateOf<Pair<TrimMath.Window, ByteArray>?>(null) }
        fun keeps(made: Inputs) = file == null && plain?.first != made.window
        var making by remember { mutableStateOf(false) }
        var saving by remember { mutableStateOf(false) }
        var framesRead by remember { mutableStateOf<Pair<Int, Int>?>(null) }
        var leaveAsked by remember { mutableStateOf(false) }
        val busy = making || saving
        val inputs = Inputs(window.startMs, window.lengthMs, edit.recipe)
        val result = encoded?.takeIf { it.first == inputs }?.second
        val edited = window != fresh || edit.changed

        val leave: () -> Unit = {
            when (leaveRule(edited, making, saving)) {
                Leave.NOW -> finish()
                Leave.WAIT -> Unit // the write takes a moment; the screen closes itself when it is done
                else -> leaveAsked = true
            }
        }
        // Only intercept system back when there is something to ask, so an untouched creator closes as usual.
        BackHandler(enabled = leaveRule(edited, making, saving) != Leave.NOW, onBack = leave)
        if (leaveAsked && !saving) LeaveDialog(stopping = making, onStay = { leaveAsked = false },
            onLeave = { stop.set(true); finish() })

        // Filmstrip: 8–10 small frames, read off the main thread and dropped if the screen closes first.
        val stripCount = rememberStripFrames()
        val strip = remember(uri, durationMs, stripCount) { mutableStateListOf<Bitmap?>().apply { repeat(stripCount) { add(null) } } }
        LaunchedEffect(strip) { loadStrip(uri, picture, durationMs, strip) }

        // The big picture follows the handle being dragged (the end handle shows the last frame), else the start.
        var poster by remember { mutableStateOf<Bitmap?>(null) }
        var posterMissing by remember { mutableStateOf(false) }
        val posterMs = if (grabbed == Grab.END) max(window.startMs, window.endMs - TrimMath.SNAP_MS) else window.startMs
        LaunchedEffect(posterMs) {
            delay(120)
            val frame = withContext(Dispatchers.IO) {
                if (picture != null) picture.frame(posterMs, 512) else runCatching {
                    retrieve(uri) { r ->
                        r.getScaledFrameAtTime(posterMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST, 512, 512)
                            // A moment that won't decode exactly still has a key frame nearby: better than no picture.
                            ?: r.getScaledFrameAtTime(posterMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 512, 512)
                    }
                }.getOrNull()
            }
            if (frame != null) poster = frame
            posterMissing = frame == null
        }

        val onPreview: () -> Unit = preview@{
            // Read the live flags here: `busy` above is the value from the last time the screen was drawn, and two
            // taps can land before it is drawn again.
            if (making || saving) return@preview
            making = true; framesRead = null; stop.set(false)
            val made = inputs
            scope.launch {
                val outcome = encode(uri, picture, made, keeps(made)) { done, of -> framesRead = done to of }
                making = false
                when (outcome) {
                    is VideoResult.Success -> {
                        encoded = made to outcome
                        outcome.plain?.let { plain = made.window to it }
                        if (hasSound && keepSound) (sound(uri, made, again) as? SoundMade.Ready)?.let { hear(it.bytes) }
                    }
                    VideoResult.Cancelled -> Unit
                    else -> toast(failureMessage(outcome))
                }
            }
        }
        val onSave: () -> Unit = save@{
            if (making || saving) return@save // a second tap before the button greys out must not start a second save
            val made = inputs
            val ready = result
            making = ready == null; saving = ready != null; framesRead = null; stop.set(false)
            // The activity's scope, not the screen's: once the sticker is made, writing it must not be cut short.
            lifecycleScope.launch {
                val outcome = ready ?: encode(uri, picture, made, keeps(made)) { done, of -> framesRead = done to of }
                if (outcome !is VideoResult.Success) {
                    making = false
                    if (outcome != VideoResult.Cancelled) toast(failureMessage(outcome))
                    return@launch
                }
                // "Stop and leave" can land in the instant the encode finishes; leaving still means nothing is kept.
                if (stop.get()) { making = false; return@launch }
                encoded = made to outcome
                outcome.plain?.let { plain = made.window to it }
                making = false; saving = true
                val copy = plain?.takeIf { it.first == made.window }?.second
                // Sticker file and library rows are written as one step that leaving the screen can't interrupt.
                val saved = withContext(NonCancellable + Dispatchers.IO) {
                    runCatching {
                        store(outcome.bytes, SecondLine.both(made.recipe.caption, made.recipe.second), if (hasSound && keepSound) sound(uri, made, again) else null,
                            ClipAgain.file(made.recipe, made.window.startMs, made.window.endMs, file, copy))
                    }
                }
                saving = false
                val message = saved.getOrElse {
                    AppGraph.get(this@CreateVideoStickerActivity).events.record("create", "video save failed: ${it.javaClass.simpleName}")
                    "Couldn't save the sticker. Try again."
                }
                val done = saved.isSuccess && message.startsWith("Saved")
                toast(listOfNotNull(message, fitNote(outcome).takeIf { done }).joinToString(". "))
                if (done) finish()
            }
        }

        CreatorLayout(topBar = { CreatorTopBar("Make a moving sticker", leave) }, picture = {
            val layers = remember(edit.recipe) { ClipLayers(edit.recipe) }
            Box(Modifier.previewSquare()
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .movesOnClip(edit, !busy, layers.words?.box, layers.second?.box), contentAlignment = Alignment.Center) {
                val still = poster
                when {
                    result != null -> AsyncImage(result.bytes, "Moving sticker preview", Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                    still != null -> Image(remember(still) { still.asImageBitmap() }, "Frame from the clip", Modifier.fillMaxSize(CLIP_SHARE), contentScale = ContentScale.Fit)
                    // Never an endless spinner: say so when this moment of the clip has no picture to show.
                    posterMissing -> Text("This moment of the clip can't be shown.", Modifier.padding(24.dp),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center)
                    else -> CircularProgressIndicator()
                }
                // Words, emoji and lines as they will look; a finished sticker already has them on every frame.
                if (result == null && still != null) Canvas(Modifier.fillMaxSize()) {
                    drawIntoCanvas {
                        val canvas = it.nativeCanvas
                        canvas.save()
                        canvas.scale(size.width / StickerRules.PIXELS, size.height / StickerRules.PIXELS)
                        layers.draw(canvas)
                        canvas.restore()
                    }
                }
                if (edit.drawing && !busy && (still != null || result != null)) DrawingArea(edit.recipe.lines, edit.pen, edit::draw)
            }
        }, actions = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onPreview, Modifier.weight(1f).heightIn(min = 48.dp), enabled = !busy) { Text("Preview") }
                Button(onSave, Modifier.weight(1f).heightIn(min = 48.dp), enabled = !busy) { Text(if (saving) "Saving…" else "Save sticker") }
            }
        }) {
            if (hasSound) Row(Modifier.fillMaxWidth().toggleable(keepSound, enabled = !busy, role = Role.Switch) { keepSound = it },
                horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(if (again == null) "Keep the video's sound" else "Keep its sound", style = MaterialTheme.typography.bodyLarge)
                    Text("It plays in WhatsApp when someone taps the sticker. Use only sounds you made or may use.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(keepSound, null, enabled = !busy)
            } else Text("This sticker will have no sound.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (result != null) fitNote(result)?.let { Text(it, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium) }
            if (busy) {
                val read = framesRead
                if (making && read != null && read.first < read.second)
                    LinearProgressIndicator({ read.first / read.second.toFloat() }, Modifier.fillMaxWidth())
                else LinearProgressIndicator(Modifier.fillMaxWidth())
                Text(when {
                    saving -> "Saving…"
                    read == null || read.first < read.second -> "Reading the clip…"
                    else -> "Fitting it under 500 KB…"
                }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            FilmstripTrimmer(durationMs, window, strip, enabled = !busy, onChange = setWindow, onRelease = { grabbed = Grab.NONE })
            // After a fine-adjust tap the big picture stays on the edge that moved, so each 0.1 s step can be seen.
            TrimReadout(durationMs, window, enabled = !busy, onChange = setWindow)
            if (!TrimMath.adjustable(durationMs)) Text("This clip is under half a second, so all of it is used.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ClipControls(edit, enabled = !busy)
        }
    }

    private fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private fun fitNote(made: VideoResult.Success): String? = VideoStickerMath.fitNote(made.lengthMs, made.fps, made.shortened)

    /** Reads the clip's length and checks that a frame really decodes, so a bad file is caught before the editor. */
    private fun open(uri: Uri): Clip = try {
        if (contentResolver.getType(uri)?.startsWith("image/") == true) openPicture(uri) else retrieve(uri) { r ->
            val duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            when {
                duration <= 0 -> Clip.Broken(CANT_OPEN)
                duration < VideoStickerMath.MIN_CLIP_MS -> Clip.Broken(TOO_SHORT)
                r.getScaledFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 64, 64) == null -> Clip.Broken(CANT_OPEN)
                else -> Clip.Ready(duration, r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes")
            }
        }
    } catch (t: Throwable) {
        // Unsupported file, missing codec, a picker grant that is gone (SecurityException), even out of memory.
        AppGraph.get(this).events.record("create", "couldn't open video: ${t.javaClass.simpleName}")
        Clip.Broken(if (t is SecurityException) "StickerDock can't open this any more. Choose it again." else CANT_OPEN)
    }

    /** The clip kept beside a sticker made here. */
    private fun openAgain(stickerId: String): Clip = try {
        val library = AppGraph.get(this).library
        val kept = library.edit(stickerId)?.takeIf { it.edit.moving }
        val picture = kept?.picture?.let(MovingPicture::open)
        if (kept == null || picture == null) Clip.Broken(CreateText.CANT_EDIT)
        else library.sound(stickerId).let { Clip.Ready(picture.durationMs, it != null, picture, Again(kept.edit, it)) }
    } catch (_: OutOfMemoryError) {
        Clip.Broken(CreateText.CANT_EDIT)
    }

    /** A GIF or animated WebP. The picker can't tell a WebP that moves from one that doesn't, so that is said here. */
    private fun openPicture(uri: Uri): Clip {
        val stream = contentResolver.openInputStream(uri) ?: return Clip.Broken(CANT_OPEN)
        val bytes = stream.use { readBounded(it, StickerNormalizer.MAX_INPUT_BYTES) }
            ?: return Clip.Broken("That picture is larger than 20 MB. Choose a smaller one.")
        val picture = MovingPicture.open(bytes) ?: return Clip.Broken("That picture doesn't move. Pick a GIF or a video.")
        val problem = when {
            picture.durationMs < VideoStickerMath.MIN_CLIP_MS -> TOO_SHORT
            picture.frame(0, 64) == null -> CANT_OPEN
            else -> return Clip.Ready(picture.durationMs, hasSound = false, picture)
        }
        picture.close()
        return Clip.Broken(problem)
    }

    /** Fills [into] one frame at a time on a background thread; cancelling the caller stops it and frees the decoder. */
    private suspend fun loadStrip(uri: Uri, picture: MovingPicture?, durationMs: Long, into: MutableList<Bitmap?>) {
        val times = TrimMath.stripTimes(durationMs, into.size)
        // Exact frames for a short clip (its few key frames would repeat across the strip); key frames, which are
        // much quicker to reach, for a long one.
        val option = if (durationMs <= 15_000) MediaMetadataRetriever.OPTION_CLOSEST else MediaMetadataRetriever.OPTION_CLOSEST_SYNC
        withContext(Dispatchers.IO) {
            if (picture != null) {
                times.forEachIndexed { i, ms ->
                    coroutineContext.ensureActive()
                    val frame = picture.frame(ms, STRIP_FRAME_PX)
                    withContext(Dispatchers.Main) { if (i < into.size) into[i] = frame }
                }
                return@withContext
            }
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(this@CreateVideoStickerActivity, uri)
                times.forEachIndexed { i, ms ->
                    coroutineContext.ensureActive()
                    val frame = runCatching { retriever.getScaledFrameAtTime(ms * 1000, option, STRIP_FRAME_PX, STRIP_FRAME_PX) }.getOrNull()
                    withContext(Dispatchers.Main) { if (i < into.size) into[i] = frame }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Throwable) {
                // The strip is a guide only; the editor still works with empty cells.
            } finally {
                runCatching { retriever.release() }
            }
        }
    }

    /** Encodes off the main thread; stops early when the caller is cancelled or "Stop and leave" was chosen. */
    private suspend fun encode(uri: Uri, picture: MovingPicture?, inputs: Inputs, keep: Boolean, progress: (Int, Int) -> Unit): VideoResult =
        withContext(Dispatchers.Default) {
            val job = coroutineContext.job
            val over = ClipLayers(inputs.recipe).picture()
            val cancelled = { stop.get() || !job.isActive }
            if (picture != null) AnimatedReencoder.fromPicture(picture, inputs.startMs, inputs.lengthMs, over, keep,
                cancelled = cancelled, progress = progress)
            else AnimatedReencoder.fromVideo(this@CreateVideoStickerActivity, uri, inputs.startMs, inputs.lengthMs, over, keep,
                cancelled = cancelled, progress = progress)
        }

    /** A plain next step for each way a video can fail to become a sticker. */
    private fun failureMessage(result: VideoResult): String = when (result) {
        is VideoResult.Success -> "Saved"
        VideoResult.CantRead -> CANT_OPEN
        VideoResult.NoMotion -> "Pick a part where something moves."
        VideoResult.TooHeavy -> "This part is too busy to shrink. Try a shorter section."
        VideoResult.Cancelled -> "Stopped"
    }

    /** MediaMetadataRetriever is only AutoCloseable from API 29; release explicitly for API 28. */
    private fun <T> retrieve(uri: Uri, block: (MediaMetadataRetriever) -> T): T {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(this, uri)
            return block(r)
        } finally {
            runCatching { r.release() }
        }
    }

    private suspend fun sound(uri: Uri, inputs: Inputs, again: Again?): SoundMade =
        if (again?.sound != null) ClipAgain.sound(again.sound, again.edit, again.edit.copy(fromMs = inputs.window.startMs, toMs = inputs.window.endMs))
            ?.let(SoundMade::Ready) ?: SoundMade.Silent
        else withContext(Dispatchers.IO) { SoundMaker.fromMedia(this@CreateVideoStickerActivity, uri, inputs.startMs, inputs.lengthMs) }

    private var player: MediaPlayer? = null

    /** Plays the sound of a preview once. */
    private suspend fun hear(bytes: ByteArray) {
        quiet()
        val file = java.io.File(cacheDir, "preview.opus")
        withContext(Dispatchers.IO) { file.writeBytes(bytes) }
        if (!lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) return // left meanwhile
        player = MediaPlayer().also { p -> runCatching { p.setDataSource(file.path); p.prepare(); p.start() } }
    }

    private fun quiet() { player?.release(); player = null }

    override fun onStop() { super.onStop(); quiet() }

    /** Adds the finished sticker to the library and to the user's pack of moving creations. */
    private fun store(bytes: ByteArray, caption: String, sound: SoundMade?, edit: EditFile?): String {
        val library = AppGraph.get(this).library
        val tags = caption.lowercase().split(Regex("\\W+")).filter { it.length > 1 }.joinToString(" ")
        val id = when (val r = library.addSticker(bytes, Origin.CREATE, originRef = "Created", label = caption, tags = tags,
            dhash = StickerNormalizer.dhash(bytes))) {
            is AddResult.Added -> r.id
            is AddResult.Duplicate -> return if (sound is SoundMade.Ready && library.sound(r.id) == null && library.setSound(r.id, sound.bytes) == null)
                "Saved the sound to the sticker you already have" else "You already have this sticker"
            is AddResult.Rejected -> return r.reason
        }
        // Best effort: a sticker that can't be opened again is still a sticker.
        if (edit != null) runCatching { library.saveEdit(id, edit) }
        val pack = library.packs(includeAdult = app.stickerdock.android.keyboard.KeyboardData.adultEnabled(this)).firstOrNull { it.origin == "CREATED" && it.kind == StickerKind.ANIMATED && it.count < 30 }?.id
            ?: library.createPack("My moving creations", StickerKind.ANIMATED, origin = "CREATED")
        // The sound first: the pack then goes to WhatsApp once, with it.
        val heard = sound is SoundMade.Ready && library.setSound(id, sound.bytes) == null
        library.addToPack(pack, listOf(id))
        return "Saved to ${library.pack(pack)?.name}" + when {
            heard -> ", with its sound"
            sound == SoundMade.Silent -> ". This part of the video is silent"
            sound == SoundMade.Failed -> ". Its sound couldn't be used"
            else -> ""
        }
    }

    companion object {
        private const val CANT_OPEN = "This couldn't be opened. Try another one."
        private const val TOO_SHORT = "This clip is too short for a moving sticker. Try a longer one."

        /** How much of the sticker the clip fills, inside WhatsApp's margin: the still picture is then the size of the finished one. */
        private const val CLIP_SHARE = 1f - 2f * VideoStickerMath.VIDEO_MARGIN / StickerRules.PIXELS

        /** Filmstrip frames are fitted inside this square: sharp enough for a 56 dp cell, a few hundred KB in all. */
        private const val STRIP_FRAME_PX = 256

        private const val EXTRA_EDIT = "edit_sticker"

        /** The creator with what the sticker was made from. Saving makes a new sticker and leaves this one as it is. */
        fun startEdit(context: Context, stickerId: String) {
            context.startActivity(Intent(context, CreateVideoStickerActivity::class.java).putExtra(EXTRA_EDIT, stickerId))
        }

        fun start(context: Context, video: Uri) {
            PickedMedia.keep(context, video)
            context.startActivity(Intent(context, CreateVideoStickerActivity::class.java).setData(video)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }
    }
}
