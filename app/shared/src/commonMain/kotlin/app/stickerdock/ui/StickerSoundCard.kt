package app.stickerdock.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.stickerdock.core.SoundRules
import app.stickerdock.host.HostActions
import app.stickerdock.host.SoundWork
import app.stickerdock.library.Library

/** The words of the sound card, so that a test can hold them. */
internal object SoundText {
    const val EMPTY = "Record your voice or pick a sound, up to 10 seconds. Use only sounds you made or may use."
    const val HOW = "It plays in WhatsApp when someone taps the sticker. It goes along when you add the pack, not with Send."
    const val OLD = "Your WhatsApp is too old to play it. Update WhatsApp to ${SoundRules.ANDROID_SINCE} or newer, then add the pack."

    /** "2.4 s", one digit after the point. */
    fun seconds(ms: Int): String = "${ms / 1000}.${ms % 1000 / 100} s"
}

/** A sticker's sound: record it, pick a file, hear it, take it off. Only where the phone can make one. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StickerSoundCard(host: HostActions, library: Library, stickerId: String) {
    if (!host.canMakeSounds) return
    val sound by remember(stickerId) { library.soundFlow(stickerId) }.collectAsState(remember(stickerId) { library.sound(stickerId) })
    val state by host.soundWork.collectAsState()
    val work = state.takeIf { it.stickerId == stickerId }
    // Closing the sticker stops the microphone and the player; a sound that is being made is still finished.
    DisposableEffect(stickerId) { onDispose { host.leaveSound() } }

    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(Radius.md), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            val has = sound
            Text(if (has == null) "Sound" else "Sound · ${SoundText.seconds(has.durationMs)}", style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold)
            when {
                work is SoundWork.Recording -> {
                    LinearProgressIndicator({ (work.elapsedMs / SoundRules.MAKE_MS.toFloat()).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
                    Text("Recording ${SoundText.seconds(work.elapsedMs)}", style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        Button(host::finishRecording, Modifier.heightIn(min = 48.dp)) { Text("Done") }
                        TextButton(host::leaveSound, Modifier.heightIn(min = 48.dp)) { Text("Cancel") }
                    }
                }
                work is SoundWork.Making -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("Making the sound…", style = MaterialTheme.typography.bodyMedium)
                }
                else -> {
                    Text(when { has == null -> SoundText.EMPTY; host.whatsAppPlaysSounds == false -> SoundText.OLD; else -> SoundText.HOW },
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        if (has != null) Button({ host.playSound(stickerId) }, Modifier.heightIn(min = 48.dp)) { Text("Play") }
                        OutlinedButton({ host.recordSound(stickerId) }, Modifier.heightIn(min = 48.dp)) { Text(if (has == null) "Record" else "Record again") }
                        OutlinedButton({ host.pickSound(stickerId) }, Modifier.heightIn(min = 48.dp)) { Text("Pick a file") }
                        if (has != null) TextButton({ library.removeSound(stickerId) }, Modifier.heightIn(min = 48.dp)) { Text("Remove") }
                    }
                }
            }
        }
    }
}
