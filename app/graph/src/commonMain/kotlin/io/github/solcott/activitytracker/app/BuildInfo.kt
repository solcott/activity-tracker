package io.github.solcott.activitytracker.app

/** What kind of build this is, generated per build (`NativeOAuthConventionPlugin`). */
object BuildInfo {
    /**
     * True in a debug or development build (Android debug, desktop `run` and `hotRun`, the web's development tasks, tests), false in a
     * release, packaged or distribution build (`wasmJsBrowserDistribution`). Debug builds show what only the people building the app need,
     * such as the footer's Source code link.
     */
    val isDebug: Boolean = GeneratedNetworkConfig.DEBUG

    /**
     * Whether the maintainer has approved the privacy page's text (ui/privacy-page; approved 2026-12-12). While false, release builds leave
     * the footer's Privacy link out and debug builds still show it, so a reworded draft can be reviewed before it ships.
     */
    const val PRIVACY_PAGE_APPROVED: Boolean = true

    /** Whether the footer links to the AppView's privacy page: in debug builds, and in release ones once its text is approved. */
    val linksPrivacyPage: Boolean
        get() = isDebug || PRIVACY_PAGE_APPROVED
}
