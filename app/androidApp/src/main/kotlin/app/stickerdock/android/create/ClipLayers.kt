package app.stickerdock.android.create

import android.graphics.Bitmap
import android.graphics.Canvas
import app.stickerdock.core.StickerRules
import app.stickerdock.create.CreateRecipe

/** The words, emoji and drawn lines that lie over every frame of a moving sticker, measured once. */
class ClipLayers(private val recipe: CreateRecipe) {
    val words: CaptionLayer? = recipe.caption.takeIf { it.isNotBlank() }?.let {
        CaptionLayer(it, recipe.captionAtTop, recipe.captionScale, recipe.captionStyle, font = recipe.captionFont, x = recipe.captionX, y = recipe.captionY)
    }
    /** Across from the first line, in the same look. */
    val second: CaptionLayer? = recipe.second.takeIf { it.text.isNotBlank() }?.let {
        CaptionLayer(it.text, atTop = !recipe.captionAtTop, it.scale, recipe.captionStyle, font = recipe.captionFont, x = it.x, y = it.y)
    }

    /** Draws them on a canvas of 512 by 512. */
    fun draw(canvas: Canvas) {
        words?.draw(canvas)
        second?.draw(canvas)
        StickerComposer.drawByHand(canvas, recipe.emojis, recipe.lines)
    }

    /** All of it as one clear picture for the encoder, or null when there is nothing. */
    fun picture(): Bitmap? =
        if (words == null && second == null && recipe.emojis.isEmpty() && recipe.lines.isEmpty()) null
        else Bitmap.createBitmap(StickerRules.PIXELS, StickerRules.PIXELS, Bitmap.Config.ARGB_8888).also { draw(Canvas(it)) }
}
