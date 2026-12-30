package app.stickerdock.create

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * What the maker was set to when a sticker was saved, so it can be opened and changed again (task 39). Both phones have
 * a recipe class of their own; this is the form they share. A field added later needs a default, or older stickers
 * can't be opened.
 */
@Serializable
data class SavedEdit(
    val caption: String = "",
    val captionAtTop: Boolean = false,
    val captionScale: Float = 1f,
    val outline: Boolean = true,
    val zoom: Float = 1f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val captionStyle: Int = 0,
    val backdrop: Int = 0,
    val stamp: String = "",
    val textOnly: Boolean = false,
    /** A [PhotoFrame] name. */
    val frame: String = "",
    /** The picture is a cut-out or has clear parts, so it has a shape to outline and no background left to remove. */
    val seeThrough: Boolean = false,
    /** A [CaptionFont] number. */
    val captionFont: Int = 0,
    /** How far the words were dragged from their usual place, as a fraction of the canvas. */
    val captionX: Float = 0f,
    val captionY: Float = 0f,
    /** Drawn by hand, over everything else. */
    val lines: List<DrawnLine> = emptyList(),
    /** Emoji put on by hand, over the words and under the lines. */
    val emojis: List<PlacedEmoji> = emptyList(),
    val second: SecondLine = SecondLine(),
    val photo: PlacedPhoto? = null,
    /** How many bytes the first picture takes when a second one follows it; 0 without a second. */
    val firstPicture: Int = 0,
    /** A moving sticker: the picture is a clip, and the sticker shows the part of it between these two moments. */
    val moving: Boolean = false,
    val fromMs: Long = 0,
    val toMs: Long = 0,
)

/**
 * [edit] and the picture it was made from, before words and frame were drawn on it. A text sticker has no picture; [second]
 * is the second photo, when there is one.
 */
class EditFile(val edit: SavedEdit, val picture: ByteArray?, val second: ByteArray? = null) {
    /** Four letters, the length of the settings, the settings, then the picture as it is, then the second one. */
    fun encode(): ByteArray {
        val both = picture != null && second != null
        val settings = FORMAT.encodeToString(SavedEdit.serializer(), if (both) edit.copy(firstPicture = picture.size) else edit.copy(photo = null, firstPicture = 0)).encodeToByteArray()
        val size = ByteArray(4) { (settings.size ushr (24 - it * 8)).toByte() }
        return MAGIC + size + settings + (picture ?: ByteArray(0)) + (if (both) second else ByteArray(0))
    }

    companion object {
        /** The picture's quality: drawn over and saved again, so better than the finished sticker's own. */
        const val QUALITY = 92
        /** Where a full backup keeps the edit of the sticker with this checksum, the same on both phones. */
        const val BACKUP_FOLDER = "edits/"
        const val BACKUP_ENDING = ".edit"
        fun backupPath(sha256: String) = BACKUP_FOLDER + sha256 + BACKUP_ENDING

        /** The sticker's checksum when [path] is an edit in a backup. */
        fun shaOf(path: String): String? = path.takeIf { it.startsWith(BACKUP_FOLDER) && it.endsWith(BACKUP_ENDING) }
            ?.removePrefix(BACKUP_FOLDER)?.removeSuffix(BACKUP_ENDING)

        private val MAGIC = "SDE1".encodeToByteArray()
        private val FORMAT = Json { ignoreUnknownKeys = true }

        /** Null when [bytes] are damaged or come from something else: then the sticker simply can't be edited. */
        fun decode(bytes: ByteArray): EditFile? {
            if (bytes.size < 8 || !bytes.copyOf(4).contentEquals(MAGIC)) return null
            val size = (4 until 8).fold(0) { sum, i -> (sum shl 8) or (bytes[i].toInt() and 0xff) }
            if (size <= 0 || size > bytes.size - 8) return null
            val edit = runCatching { FORMAT.decodeFromString(SavedEdit.serializer(), bytes.decodeToString(8, 8 + size)) }.getOrNull() ?: return null
            val picture = bytes.copyOfRange(8 + size, bytes.size).takeIf { it.isNotEmpty() }
            if (picture == null) return if (edit.textOnly) EditFile(edit, null) else null
            val first = edit.firstPicture
            return if (edit.photo == null || first !in 1 until picture.size) EditFile(edit.copy(photo = null), picture)
                else EditFile(edit, picture.copyOf(first), picture.copyOfRange(first, picture.size))
        }
    }
}

internal fun CreateRecipe.toSaved(seeThrough: Boolean) = SavedEdit(caption, captionAtTop, captionScale, outline, zoom, offsetX, offsetY,
    captionStyle, backdrop, stamp, textOnly, frame.name, seeThrough, captionFont, captionX, captionY, lines, emojis, second, photo)

private const val HOUR_MS = 3_600_000L

/** Settings from a file, inside what the maker itself can set. */
fun SavedEdit.checked(): SavedEdit {
    fun Float.within(low: Float, high: Float, usual: Float) = if (isNaN()) usual else coerceIn(low, high)
    return copy(caption = caption.take(80), captionScale = captionScale.within(0.6f, 1.6f, 1f), zoom = zoom.within(0.5f, 3f, 1f),
        offsetX = offsetX.within(-0.5f, 0.5f, 0f), offsetY = offsetY.within(-0.5f, 0.5f, 0f), stamp = stamp.take(16),
        captionX = captionX.within(-1f, 1f, 0f), captionY = captionY.within(-1f, 1f, 0f),
        lines = Pen.checked(lines), emojis = PlacedEmoji.checked(emojis), second = second.checked(), photo = photo?.checked(),
        fromMs = fromMs.coerceIn(0, HOUR_MS), toMs = toMs.coerceIn(0, HOUR_MS))
}

internal fun SavedEdit.toRecipe() = checked().run { CreateRecipe(caption, captionAtTop, captionScale, outline, zoom, offsetX, offsetY,
    captionStyle.coerceIn(CaptionLook.labels.indices), backdrop.coerceIn(Backdrop.labels.indices), stamp, textOnly, photoFrame(),
    captionFont.coerceIn(CaptionFont.labels.indices), captionX, captionY, lines, emojis, second, photo) }

fun SavedEdit.photoFrame(): PhotoFrame = PhotoFrame.entries.firstOrNull { it.name == frame } ?: PhotoFrame.NONE
