package io.github.solcott.activitytracker.data.inbox

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.app.NotificationClubs
import kotlin.time.Instant

/**
 * What the Inbox's list says besides its items: how far the athlete had read when it was asked for ([seenAt]), null for a session that may
 * not list it, and, with its first page, what their clubs tell them ([clubs], clubs/club-updates), null for nothing.
 */
@Immutable data class InboxHead(val seenAt: Instant? = null, val clubs: NotificationClubs? = null)
