package io.github.solcott.activitytracker.data.inbox

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.lexicon.app.ClubEventChange
import io.github.solcott.activitytracker.lexicon.app.GetUnreadCount
import io.github.solcott.activitytracker.lexicon.app.ListNotifications
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationReason
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import kotlin.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * What reached the athlete, from comments and mentions to likes and follows (graph/inbox-updates, graph/inbox-reactions), as the AppView
 * lists them for them now, and how far they've read: kept on this device, and in their `notification.seen` record for their other ones
 * ([InboxSeenSaves]).
 *
 * A session signed in before these queries existed is refused them by its PDS. That is a missing permission, not a failure: [mayList] turns
 * false, and stays so until the athlete signs in again.
 */
@SingleIn(SessionScope::class)
@Inject
class InboxRepository(private val db: AppDatabase, private val clients: SessionClients, private val saves: InboxSeenSaves) {
    private val did
        get() = clients.did.value

    /** Whether this session may read the list and its count: true until the PDS says otherwise. */
    val mayList: StateFlow<Boolean>
        field = MutableStateFlow(true)

    /**
     * Whether signing in again would bring the Inbox something this session lacks: the list itself, or saving what was seen for the
     * athlete's other devices. Never for the latter on a PDS without Spaces, where it couldn't help.
     */
    val needsSignIn: Boolean
        get() = !mayList.value || clients.canUseSpaces && !saves.canSave

    /**
     * A page of the list, newest first, with how far the athlete had read when it was asked for: what is later was new. The first page says
     * what their clubs tell them too. What this app can't show is left out ([isShown]). None, and an empty head, once [mayList] is false.
     */
    suspend fun page(cursor: String?): Outcome<Page<NotificationItem, InboxHead>> = outcomeOf {
        val params = ListNotifications.Params(limit = PAGE_SIZE, cursor = cursor, seenAt = seenAt())
        var output = ifAllowed { clients.appView.query(ListNotifications.method, params) }
        // Only the first answer has them, whichever answer's items the page is.
        val clubs = output?.clubs?.let { told -> told.copy(updates = told.updates.filter { it.change in ClubEventChange.all }) }
        // An empty page with a cursor only met what they may not read, or this app can't show, so what's after it is the page.
        var skipped = 0
        while (output?.goesOn() == true && skipped++ < MOST_SKIPPED) {
            output = clients.appView.query(ListNotifications.method, params.copy(cursor = output.cursor))
        }
        Page(output?.items.orEmpty().filter { it.isShown }, InboxHead(output?.seenAt, clubs), output?.cursor)
    }

    /** Whether it lists nothing, but not because there is nothing more. */
    private fun ListNotifications.Output.goesOn(): Boolean = items.none { it.isShown } && cursor != null

    /** Whether a row can say it: it has a comment, or is for a reason this app knows with someone to name. */
    private val NotificationItem.isShown: Boolean
        get() = comment != null || reason in NotificationReason.all && (text != null || people?.accounts?.isNotEmpty() == true)

    /** How many items are new; null for a session that may not ask. Throws when it can't be read now. */
    suspend fun unread(): GetUnreadCount.Output? = ifAllowed {
        clients.appView.query(GetUnreadCount.method, GetUnreadCount.Params(seenAt()))
    }

    /** The athlete was shown everything up to [at], a listed item's time: never moves back, and goes to their record when it may. */
    suspend fun seen(at: Instant) {
        db.inboxSeen().advance(did, at.toEpochMilliseconds())
        saves.queueIfAhead()
    }

    /** Sends a time this device kept while the session couldn't save it, once one that can has started. */
    suspend fun catchUp() = saves.queueIfAhead()

    private suspend fun seenAt(): Instant? = db.inboxSeen().get(did)?.let { Instant.fromEpochMilliseconds(it.seenAt) }

    private suspend fun <T> ifAllowed(query: suspend () -> T): T? {
        if (!mayList.value) return null
        return try {
            query()
        } catch (e: XrpcException) {
            if (e.error != SpaceErrors.SCOPE_MISSING) throw e
            mayList.value = false
            null
        }
    }

    companion object {
        const val PAGE_SIZE = 50

        /** How many empty pages [page] goes past before it gives back an empty one with its cursor. */
        const val MOST_SKIPPED = 5
    }
}
