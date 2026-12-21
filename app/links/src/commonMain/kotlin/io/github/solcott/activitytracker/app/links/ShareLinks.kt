package io.github.solcott.activitytracker.app.links

import com.slack.circuit.runtime.screen.Screen

/**
 * The links Share hands on (ui/share-link), on this build's link [host] (the AppView's public host; null when the build has no https one,
 * and then nothing offers Share). Presenters fill their states' `shareLink` from it, so no UI, Swift included, builds a link.
 */
class ShareLinks(private val host: String?) {
    /** [screen]'s shared link, or null: see [AppLinkRoutes.shareUrl]. */
    fun of(screen: Screen): String? = AppLinkRoutes.shareUrl(screen, host)
}
