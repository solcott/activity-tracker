package io.github.solcott.activitytracker.lexicon

/**
 * What a client can show beyond what every client the AppView serves can, sent on each AppView call in [HEADER] as comma-separated tokens.
 * The AppView serves something older clients would show wrongly only to a client that names it.
 */
object ClientFeatures {
    const val HEADER = "Activitytracker-Features"

    /** Shared activities: other apps' `space.for-my.activity` records, as an `activityView` with `sharedFrom` (feed/formy-activities). */
    const val SHARED_ACTIVITIES = "shared-activities"

    /** Mentions in texts that aren't comments: Inbox items with a `text` and no `comment` (graph/inbox-updates). */
    const val TEXT_MENTIONS = "text-mentions"

    /** Mentions in a club's threads and its description: Inbox items whose `text` is a club's (graph/inbox-updates). */
    const val CLUB_MENTIONS = "club-mentions"

    /** What people did: Inbox items with `people`, and quotes (graph/inbox-reactions). */
    const val INBOX_REACTIONS = "inbox-reactions"

    /** What the athlete's clubs tell them: `clubs` beside the Inbox's items, and `waitingClubs` in the count (clubs/club-updates). */
    const val INBOX_CLUBS = "inbox-clubs"

    /** Every feature this build of the client can show. */
    val supported: List<String> = listOf(SHARED_ACTIVITIES, TEXT_MENTIONS, CLUB_MENTIONS, INBOX_REACTIONS, INBOX_CLUBS)

    /** The tokens in a [HEADER] value; a missing header names none. */
    fun parse(header: String?): Set<String> =
        header?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() }?.take(MAX_TOKENS)?.toSet().orEmpty()

    private const val MAX_TOKENS = 32
}
