package app.stickerdock.create

/**
 * Where a sticker left half-made goes; there is room for one. [resumed]: this one came from there, so leaving asks each time
 * what becomes of it. [replaces]: another draft would make way for this one. [keep] is called off the main thread and may
 * throw; [discard] throws the resumed one away.
 */
internal class Drafts(val resumed: Boolean, val replaces: Boolean, val keep: (EditFile) -> Unit, val discard: () -> Unit)

object DraftText {
    const val KEEP = "Keep as a draft"
    const val RESUME = "Carry on with your draft"
    const val RESUME_LINE = "The sticker you left half-made"
    const val KEPT = "Draft kept. Find it under Make a sticker."
    const val FAILED = "Couldn't keep the draft. Check your phone has free space and try again."
    const val DAMAGED = "This draft can't be opened any more."

    fun question(replaces: Boolean, resumed: Boolean) = when {
        resumed -> "Keep the draft to finish it later, or discard it for good."
        replaces -> "Keep it as a draft to finish it later. It takes the place of the draft you have now."
        else -> "Keep it as a draft to finish it later, or discard it."
    }
}
