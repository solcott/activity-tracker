package io.github.solcott.activitytracker.data.inbox

import androidx.compose.runtime.Immutable

/**
 * What the athlete's Inbox holds, kept for the session (graph/people-inbox, graph/inbox-updates): what waits for an answer, by kind, and
 * what is new to read. The profile's entry, the Inbox's lead and the mark on You all read this one value. Each part stays as last read when
 * it can't be read again, and is zero until first read.
 */
@Immutable
data class InboxCounts(
    /** Follow requests waiting, less those declined and those answered in this session. */
    val followRequests: Int = 0,
    /** There are more follow requests than were read. */
    val moreFollowRequests: Boolean = false,
    /** Invites to other athletes' activities, less those declined. */
    val activityInvites: Int = 0,
    /** Club invites waiting for an answer. */
    val clubInvites: Int = 0,
    /** Open reports in the clubs the athlete moderates. */
    val clubReports: Int = 0,
    /** Comments, replies and mentions the athlete hasn't seen, at most what one count says. */
    val new: Int = 0,
    /** There are more than [new] of them. */
    val moreNew: Boolean = false,
    /** Whether any comment, reply or mention is listed at all, seen or not. */
    val anyListed: Boolean = false,
) {
    /** How many things wait for an answer. */
    val waiting: Int
        get() = followRequests + activityInvites + clubInvites + clubReports

    /** What waits and what's new together, as the profile's entry and the mark on You say it. */
    val total: Int
        get() = waiting + new

    /** Whether [total] is short of all there is. */
    val more: Boolean
        get() = moreFollowRequests || moreNew

    /** [total] as every place shows it, "100+" when there's more; null while there's nothing. */
    val shown: String?
        get() = if (total == 0) null else if (more) "$total+" else "$total"
}
