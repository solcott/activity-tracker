package io.github.solcott.activitytracker.app.text

import io.github.solcott.activitytracker.data.inbox.InboxCounts

/** How many things the Inbox holds, in words every place shares: the Inbox's lead, the profile's entry and the mark on You. */
object InboxCountTexts {
    /** All of [counts] as one number, "100+" when there's more; null while there's nothing. */
    fun text(counts: InboxCounts): AppText? = if (counts.total == 0) null else number(counts.total, counts.more)

    /** "3", or "100+" when there are [more] than that. */
    fun number(count: Int, more: Boolean): AppText =
        if (more) AppText.named("inbox_more_than", AppText.whole(count)) else AppText.whole(count)
}
