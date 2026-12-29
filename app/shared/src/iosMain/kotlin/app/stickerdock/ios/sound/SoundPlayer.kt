@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package app.stickerdock.ios.sound

import app.stickerdock.ios.toNSData
import app.stickerdock.library.StickerSound
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import platform.AVFAudio.AVAudioPlayer
import platform.AVFAudio.AVAudioPlayerDelegateProtocol
import platform.darwin.NSObject

/**
 * Plays a sticker's sound inside the app. It keeps to the phone's silent switch. An iPhone whose iOS can't read Opus files
 * gets a sentence instead; WhatsApp has its own player and is not affected.
 */
internal class SoundPlayer(private val say: (String) -> Unit) {
    private val _playing = MutableStateFlow<String?>(null)
    val playing: StateFlow<String?> = _playing
    private var player: AVAudioPlayer? = null

    // The player holds its delegate weakly, so it is kept here.
    private val ended = object : NSObject(), AVAudioPlayerDelegateProtocol {
        override fun audioPlayerDidFinishPlaying(player: AVAudioPlayer, successfully: Boolean) = stop()
    }

    fun play(sound: StickerSound) {
        stop()
        val made = runCatching { AVAudioPlayer(data = sound.bytes.toNSData(), error = null) }.getOrNull()
        made?.delegate = ended
        if (made == null || !made.play()) return say("This iPhone can't play the sound here. It plays in WhatsApp.")
        player = made
        _playing.value = sound.stickerId
    }

    fun stop() {
        player?.stop()
        player = null
        _playing.value = null
    }
}
