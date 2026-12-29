package app.stickerdock.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.stickerdock.discover.RemoteSticker
import app.stickerdock.library.SoundMarks
import kotlinx.coroutines.launch

/** Which of the person's stickers and packs have a sound; every tile and pack card reads it for its speaker mark. */
val LocalSoundMarks = compositionLocalOf { SoundMarks() }

/** The words around hearing a sticker; tests read them from here. */
internal object ListenText {
    const val LISTEN = "Listen"
    const val LOADING = "One moment…"
    const val STOP = "Stop"
    const val FAILED = "Couldn't load the sound. Check your connection and try again."
    /** A sticker sent on its own is silent: WhatsApp takes a sound only with a pack. */
    const val NOT_WITH_SEND = "WhatsApp plays the sound from a pack. Send alone leaves it out."
    const val PACK = "Stickers with the speaker mark play a sound in WhatsApp once you add the pack."

    fun listen(ms: Int?) = if (ms == null || ms <= 0) LISTEN else "$LISTEN · ${SoundText.seconds(ms)}"
}

internal enum class ListenState { READY, LOADING, PLAYING }

/** Hearing one sticker: [toggle] plays its sound, or stops it. */
internal class Listen(val state: ListenState, val toggle: () -> Unit)

/**
 * For a Discover sticker with a sound; null when it has none, or where the app can't play one. A sound starts only when
 * somebody asks for it, never by itself: people open the app in class and at work.
 */
@Composable
internal fun rememberListen(app: AppModel, sticker: RemoteSticker): Listen? {
    if (!sticker.hasSound || !app.host.canPlaySounds) return null
    val scope = rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    val playing by app.host.soundPlaying.collectAsState()
    var loading by remember(sticker.id) { mutableStateOf(false) }
    DisposableEffect(sticker.id) { onDispose { if (app.host.soundPlaying.value == sticker.id) app.host.leaveSound() } }
    return Listen(if (loading) ListenState.LOADING else if (playing == sticker.id) ListenState.PLAYING else ListenState.READY) {
        when {
            loading -> Unit
            app.host.soundPlaying.value == sticker.id -> app.host.leaveSound()
            else -> {
                loading = true
                scope.launch {
                    val sound = try { app.discoverUi.sound(sticker) } finally { loading = false }
                    if (sound != null) app.host.hearSound(sound) else scope.notify(snackbar, ListenText.FAILED)
                }
            }
        }
    }
}

/** The dark pill under a sticker with a sound: a speaker and how long it is, or Stop while it plays. */
@Composable
internal fun ListenPill(listen: Listen, durationMs: Int?, modifier: Modifier = Modifier) {
    val sd = MaterialTheme.sd
    Box(modifier.minimumInteractiveComponentSize().clip(RoundedCornerShape(Radius.pill)).clickable(role = Role.Button, onClick = listen.toggle),
        contentAlignment = Alignment.Center) {
        Row(Modifier.height(40.dp).clip(RoundedCornerShape(Radius.pill)).background(sd.ink).padding(horizontal = Spacing.lg),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            when (listen.state) {
                ListenState.LOADING -> CircularProgressIndicator(Modifier.size(18.dp), color = sd.onInk, strokeWidth = 2.dp)
                ListenState.PLAYING -> Icon(DockIcons.Stop, null, Modifier.size(18.dp), tint = sd.onInk)
                ListenState.READY -> Icon(DockIcons.Sound, null, Modifier.size(20.dp), tint = sd.onInk)
            }
            Text(when (listen.state) {
                ListenState.LOADING -> ListenText.LOADING
                ListenState.PLAYING -> ListenText.STOP
                ListenState.READY -> ListenText.listen(durationMs)
            }, style = MaterialTheme.typography.labelLarge, color = sd.onInk, maxLines = 1)
        }
    }
}

/**
 * "Add voice" on a Discover sticker: it is saved first, because a voice belongs to a sticker of one's own, and then
 * [VoiceSheet] opens on it. Null where the phone can't make sounds, so the action is not offered.
 */
@Composable
internal fun rememberVoice(app: AppModel): ((RemoteSticker) -> Unit)? {
    if (!app.host.canMakeSounds) return null
    val scope = LocalAppScope.current ?: rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    var openId by rememberSaveable { mutableStateOf<String?>(null) }
    var getting by remember { mutableStateOf(false) }
    openId?.let { id -> VoiceSheet(app, id, onDismiss = { openId = null }) }
    val start by rememberUpdatedState<(RemoteSticker) -> Unit> { sticker ->
        if (!getting) {
            getting = true
            SendFirst.saveForVoice(app, sticker, scope, snackbar) { id -> getting = false; openId = id }
        }
    }
    return remember { { sticker -> start(sticker) } }
}

/** One sticker and its sound, nothing else: record or pick, hear it, and put it in WhatsApp. No editor in between. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VoiceSheet(app: AppModel, stickerId: String, onDismiss: () -> Unit) {
    val item = remember(stickerId) { app.library.sticker(stickerId) }
    if (item == null || item.vault) { LaunchedEffect(stickerId) { onDismiss() }; return }
    val scope = LocalAppScope.current ?: rememberCoroutineScope()
    val snackbar = LocalSnackbar.current
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg).padding(bottom = Spacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            LiveSticker(app, item, Modifier.size(148.dp), playing = true)
            StickerSoundCard(app.host, app.library, item.id, onAdd = { onDismiss(); SendFirst.addToTray(app, item.id, scope, snackbar) })
        }
    }
}
