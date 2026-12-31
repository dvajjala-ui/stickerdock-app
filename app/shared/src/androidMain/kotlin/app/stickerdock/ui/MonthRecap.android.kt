package app.stickerdock.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.io.ByteArrayOutputStream

internal actual fun ImageBitmap.toPng(): ByteArray =
    ByteArrayOutputStream().also { check(asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)) }.toByteArray()
