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
     * Whether the maintainer has approved the privacy page's text (ui/privacy-page). Until then, release builds leave the footer's Privacy
     * link out; debug builds always show it, so the draft can be reviewed.
     */
    const val PRIVACY_PAGE_APPROVED: Boolean = false

    /** Whether the footer links to the AppView's privacy page: in debug builds, and in release ones once its text is approved. */
    val linksPrivacyPage: Boolean
        get() = isDebug || PRIVACY_PAGE_APPROVED
}
