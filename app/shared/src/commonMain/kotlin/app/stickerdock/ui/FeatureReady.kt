package app.stickerdock.ui

/** Entry points held for device verification. See docs/status/not-ready.md. */
internal object FeatureReady {
    const val STICKER_TWINS = false
    const val SECOND_WHATSAPP_SETUP = false
    const val NEW_PACK_NOTIFICATIONS = false
    const val FIND_DUPLICATES = false
    const val TIDY_PACKS = false
    const val WEEKLY_RECAP = false
    const val MONTH_RECAP = true
    const val PACK_HISTORY = false
    const val OTHER_APP_PACKS = false
    const val NEW_SYNC_SETUP = false
    /** The database keeps report mails back until `report_clock.mail` is on, so the app must not promise one before. */
    const val REPORT_MAIL = false
}
