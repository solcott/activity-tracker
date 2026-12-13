package io.github.solcott.activitytracker.app.links

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.runtime.screen.Screen
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.app.login.SharedPage
import io.github.solcott.activitytracker.app.login.WaitingLinks
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.settings.AccountScreen
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** A link to open, and whether it opens on the tab shown whatever tab its page belongs to (a notification's: Record, Account). */
data class LinkRequest(val link: AppLink, val onShownTab: Boolean = false)

/**
 * The links the app was asked to open from outside the UI (ui/deep-links): a tapped https or `activitytracker` link, the web app's URL, a
 * notification. Both shells open [pending] while a session is open, the Compose shell in `App` and the presenter host in `SessionHost`, and
 * mark it [handled]; until then it waits, through sign-in, a restore or a leave. Only the newest waits. While one waits, the login screen
 * names the kind of page it opens ([shared]), unless it's one the app opened itself (auth/oauth-session).
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
class LinkRequests(private val links: AppLinks) : WaitingLinks {
    /** The link waiting to be opened, or null. */
    val pending: StateFlow<LinkRequest?>
        field = MutableStateFlow<LinkRequest?>(null)

    /** [pending] as snapshot state, which the login presenter reads. */
    private var waiting by mutableStateOf<LinkRequest?>(null)

    override val shared: SharedPage?
        get() = waiting?.takeUnless { it.onShownTab }?.let { AppLinkRoutes.sharedPageOf(it.link) }

    /** Opens [url] if it is one of the app's links, and says whether it was. */
    fun request(url: String): Boolean {
        val link = links.parse(url) ?: return false
        open(link)
        return true
    }

    /** Opens [link]; with [onShownTab], on the tab shown rather than the one its page belongs to. */
    fun open(link: AppLink, onShownTab: Boolean = false) {
        pending.value = LinkRequest(link, onShownTab)
        waiting = pending.value
    }

    /** The recording notification was tapped: Record, over the tab shown (record/gps-recording). */
    fun openRecord() = open(linkOf(RecordScreen), onShownTab = true)

    /** The "export ready" notification was tapped: Settings and its Account page, on the tab shown (auth/data-export). */
    fun openAccount() = open(linkOf(AccountScreen), onShownTab = true)

    private fun linkOf(screen: Screen): AppLink = checkNotNull(AppLinkRoutes.linkOf(screen)) { "$screen has a link" }

    /** Marks [request] opened, unless a newer one has replaced it meanwhile. */
    fun handled(request: LinkRequest) {
        pending.compareAndSet(request, null)
        waiting = pending.value
    }
}
