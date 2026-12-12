package io.github.solcott.activitytracker.app

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.auth.AuthBrowser
import kotlinx.browser.window

/**
 * The tab's storage key for the link to open once the page loads again, which `webApp`'s start-up reads after an OAuth redirect: a link
 * waiting for sign-in, or the page a sign-in as a club left from (ui/deep-links).
 */
const val PENDING_LINK_KEY = "activitytracker.pendingLink"

/**
 * Full-page redirect; the pending authorization was persisted before leaving. The page's own path, which follows the stack
 * (ui/web-history), is kept as the link to open on the way back, so a sign-in started from a page (as a club, from a form) comes back to
 * it, not the feed.
 */
@ContributesBinding(AppScope::class)
@Inject
class WebAuthBrowser : AuthBrowser {
    override fun open(url: String) {
        val path = window.location.pathname + window.location.search
        // Storage can be unavailable (private browsing, quota): then sign-in still goes, and comes back to the feed.
        if (window.location.pathname != "/") runCatching { window.sessionStorage.setItem(PENDING_LINK_KEY, path) }.onFailure {}
        window.location.href = url
    }
}
