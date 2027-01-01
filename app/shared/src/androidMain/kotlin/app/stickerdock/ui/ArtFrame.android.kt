package app.stickerdock.ui

import android.graphics.Bitmap
import android.os.Build
import coil3.BitmapImage
import coil3.Image

internal actual fun alphaOf(image: Image): ((x: Int, y: Int) -> Int)? {
    val loaded = (image as? BitmapImage)?.bitmap ?: return null
    // A bitmap that lives in the graphics card has no pixels to read; a copy in memory has.
    val bitmap = if (Build.VERSION.SDK_INT >= 26 && loaded.config == Bitmap.Config.HARDWARE) {
        loaded.copy(Bitmap.Config.ARGB_8888, false) ?: return null
    } else loaded
    return { x, y -> bitmap.getPixel(x, y) ushr 24 }
}
