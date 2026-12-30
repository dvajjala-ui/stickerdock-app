package app.stickerdock.android

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Pictures, sticker files and pack links from other apps. Android may open this inside the other app's task, so it only
 * hands them to [MainActivity] in StickerDock's own task and closes: there is never a second main screen.
 */
class ReceiveActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) forward(intent)
        finish()
    }

    private fun forward(incoming: Intent) {
        val target = Intent(incoming).setClass(this, MainActivity::class.java)
        target.selector = null
        target.flags = MainActivity.IN_OWN_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
        try {
            startActivity(target)
        } catch (_: SecurityException) {
            // Some files are readable without a grant to pass on. The import says so when one can't be read.
            target.flags = MainActivity.IN_OWN_TASK
            startActivity(target)
        }
    }
}
