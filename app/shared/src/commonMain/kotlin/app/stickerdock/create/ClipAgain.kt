package app.stickerdock.create

import app.stickerdock.core.OggOpus
import app.stickerdock.core.SoundFormat
import app.stickerdock.core.Webp
import app.stickerdock.library.StickerSound

/**
 * Opening a moving sticker again (task 39). The video itself is far too large to keep, so a copy of the chosen part without
 * words is: a moving WebP that may be larger than a sticker, or the picked GIF itself when it is small. Every later edit
 * starts from that same copy, so it doesn't get worse each time.
 */
object ClipAgain {
    /** Mostly fits at the first try, so keeping it costs one more pass; well under what a backup may hold per file. */
    const val MAX_BYTES = 1_500_000

    /**
     * What to keep beside the sticker showing [fromMs] to [toMs]: [file], the picked picture itself, or else [copy], which
     * holds just that part. Null when there is neither; then the sticker can't be opened again.
     */
    fun file(recipe: CreateRecipe, fromMs: Long, toMs: Long, file: ByteArray?, copy: ByteArray?): EditFile? {
        if (file != null) return EditFile(recipe.toClip(fromMs, toMs), file)
        val length = copy?.let(Webp::inspect)?.durationMs ?: return null
        return EditFile(recipe.toClip(0, length.toLong()), copy)
    }

    private fun CreateRecipe.toClip(fromMs: Long, toMs: Long) = toSaved(seeThrough = false).copy(moving = true, fromMs = fromMs, toMs = toMs)

    fun recipe(edit: SavedEdit): CreateRecipe = edit.toRecipe()

    /**
     * The sound for a sticker that shows the part in [now], made from one with [sound] that showed the part in [was]. The clip's
     * own sound is cut along with it. One that is longer than the clip was added by hand and stays whole. Null when nothing of it is left.
     */
    fun sound(sound: StickerSound, was: SavedEdit, now: SavedEdit): ByteArray? {
        val samePart = was.fromMs == now.fromMs && was.toMs == now.toMs
        if (samePart || sound.durationMs > was.toMs - was.fromMs + ADDED_BY_HAND_MS || now.fromMs < was.fromMs) return sound.bytes
        val packets = if (sound.format == SoundFormat.OPUS) OggOpus.packets(sound.bytes) else null
        if (packets == null) return sound.bytes
        return packets.cut((now.fromMs - was.fromMs).toInt(), (now.toMs - now.fromMs).toInt())
    }

    private const val ADDED_BY_HAND_MS = 300
}
