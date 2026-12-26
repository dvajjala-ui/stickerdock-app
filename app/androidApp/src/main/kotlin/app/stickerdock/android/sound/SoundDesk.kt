package app.stickerdock.android.sound

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import app.stickerdock.android.AppGraph
import app.stickerdock.core.SoundRules
import app.stickerdock.host.SoundWork
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Records, picks and plays the sound of a sticker for one screen. The microphone is off as soon as the screen is left. */
class SoundDesk(private val activity: ComponentActivity, private val graph: AppGraph, private val say: (String) -> Unit) {
    private enum class Order { RECORD, KEEP, DROP }

    private val _work = MutableStateFlow<SoundWork>(SoundWork.None)
    val work: StateFlow<SoundWork> = _work
    @Volatile private var order = Order.DROP
    private var player: MediaPlayer? = null
    private var waiting: String? = null

    private val microphone = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        val id = waiting; waiting = null
        if (!allowed) say("The microphone is off for StickerDock. Allow it in Settings › Apps › StickerDock › Permissions, or pick a file.")
        else if (id != null) startRecording(id)
    }
    private val file = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = waiting; waiting = null
        if (uri != null && id != null) make(id) { SoundMaker.fromMedia(activity, uri) }
    }

    init {
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver { override fun onStop(owner: LifecycleOwner) = leave() })
    }

    /** True when a WhatsApp here plays sounds, false when all are too old, null when that can't be read. */
    fun whatsAppPlays(): Boolean? {
        val answers = listOf("com.whatsapp", "com.whatsapp.w4b").mapNotNull { name ->
            runCatching {
                if (Build.VERSION.SDK_INT >= 33) activity.packageManager.getPackageInfo(name, PackageManager.PackageInfoFlags.of(0))
                else @Suppress("DEPRECATION") activity.packageManager.getPackageInfo(name, 0)
            }.getOrNull()?.let { SoundRules.plays(it.versionName) }
        }
        return if (answers.isEmpty()) null else answers.any { it }
    }

    fun record(stickerId: String) {
        if (_work.value != SoundWork.None) return
        if (activity.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) return startRecording(stickerId)
        waiting = stickerId
        microphone.launch(Manifest.permission.RECORD_AUDIO)
    }

    fun pick(stickerId: String) {
        if (_work.value != SoundWork.None) return
        waiting = stickerId
        runCatching { file.launch(arrayOf("audio/*", "video/*")) }
            .onFailure { waiting = null; say("This phone has no app to choose a sound with") }
    }

    fun finish() { if (order == Order.RECORD) order = Order.KEEP }

    fun leave() {
        order = Order.DROP
        player?.release(); player = null
    }

    fun play(stickerId: String) {
        player?.release(); player = null
        activity.lifecycleScope.launch {
            val file = withContext(Dispatchers.IO) { runCatching { graph.library.sound(stickerId)?.let { SoundFiles.file(activity, it) } }.getOrNull() }
            if (!activity.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@launch // left meanwhile
            player?.release() // a second tap meanwhile
            player = file?.let { runCatching { started(it.path) }.getOrNull() }
            if (player == null) say("This sound can't be played")
        }
    }

    private fun started(path: String): MediaPlayer = MediaPlayer().apply {
        try { setDataSource(path); prepare(); start() } catch (e: Exception) { release(); throw e }
    }

    @SuppressLint("MissingPermission") // asked for in record()
    private fun startRecording(stickerId: String) {
        player?.release(); player = null
        order = Order.RECORD
        _work.value = SoundWork.Recording(stickerId, 0)
        activity.lifecycleScope.launch {
            val pcm = withContext(Dispatchers.IO) { runCatching { listen(stickerId) }.onFailure {
                graph.events.record("sound", "recording failed: ${it.javaClass.simpleName}: ${it.message}")
            } }
            _work.value = SoundWork.None
            pcm.fold({ taken -> if (taken != null) make(stickerId) { SoundMaker.fromPcm(activity, taken, 1, SoundRules.RATE) } },
                { say("The microphone couldn't be used. Another app may be using it.") })
        }
    }

    /** Null when the person cancelled. */
    @SuppressLint("MissingPermission")
    private fun listen(stickerId: String): ShortArray? {
        val rate = SoundRules.RATE
        val smallest = AudioRecord.getMinBufferSize(rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        val recorder = AudioRecord(MediaRecorder.AudioSource.MIC, rate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(smallest, rate / 2))
        try {
            check(recorder.state == AudioRecord.STATE_INITIALIZED) { "no microphone" }
            val taken = ShortArray(SoundRules.MAKE_MS * rate / 1000)
            var used = 0
            recorder.startRecording()
            while (order == Order.RECORD && used < taken.size) {
                val read = recorder.read(taken, used, minOf(rate / 20, taken.size - used))
                check(read > 0) { "microphone stopped ($read)" }
                used += read
                _work.value = SoundWork.Recording(stickerId, (used * 1000L / rate).toInt())
            }
            return if (order == Order.DROP) null else taken.copyOf(used)
        } finally {
            runCatching { recorder.stop() }
            recorder.release()
        }
    }

    private fun make(stickerId: String, how: () -> SoundMade) {
        _work.value = SoundWork.Making(stickerId)
        activity.lifecycleScope.launch {
            val problem = withContext(Dispatchers.IO) {
                when (val made = how()) {
                    is SoundMade.Ready -> graph.library.setSound(stickerId, made.bytes)
                    SoundMade.Silent -> "Nothing could be heard. Try again, a little louder or with another file."
                    SoundMade.Failed -> "This sound couldn't be used. Try another one."
                }
            }
            _work.value = SoundWork.None
            say(problem ?: "Sound added")
        }
    }
}
