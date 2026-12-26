package app.stickerdock.android.sound

import android.content.Context
import app.stickerdock.library.StickerSound
import java.io.File
import java.util.UUID

/** Sounds live in the library's database; WhatsApp and the player want a file, so one is written when it is asked for. */
object SoundFiles {
    fun file(context: Context, sound: StickerSound): File {
        val dir = File(context.cacheDir, "sounds").apply { mkdirs() }
        val target = File(dir, sound.fileName)
        if (target.length() == sound.bytes.size.toLong()) return target
        val part = File(dir, "${UUID.randomUUID()}.part")
        part.writeBytes(sound.bytes)
        if (!part.renameTo(target)) { part.delete(); check(target.isFile) { "Could not write the sound" } }
        dir.listFiles { f -> f.name.startsWith("${sound.stickerId}.") && f.name != sound.fileName }?.forEach { it.delete() }
        return target
    }
}
