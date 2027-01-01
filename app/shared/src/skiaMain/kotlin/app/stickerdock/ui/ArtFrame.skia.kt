package app.stickerdock.ui

import coil3.BitmapImage
import coil3.Image

internal actual fun alphaOf(image: Image): ((x: Int, y: Int) -> Int)? {
    val bitmap = (image as? BitmapImage)?.bitmap ?: return null
    return { x, y -> bitmap.getColor(x, y) ushr 24 }
}
