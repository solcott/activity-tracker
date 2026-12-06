package io.github.solcott.activitytracker.atproto

import io.github.solcott.activitytracker.lexicon.app.AthleteSpaceType
import io.github.solcott.activitytracker.lexicon.app.ClubDiscussionSpaceType
import io.github.solcott.activitytracker.lexicon.app.ClubSpaceType
import io.github.solcott.activitytracker.lexicon.community.CalendarCollectionSpaceType
import io.ktor.http.parseQueryString

/**
 * Reads what a granted OAuth scope allows in spaces of one type: its `space:<type>?…` grants, matched on the whole type, so a grant for
 * `space.club` doesn't cover `space.clubDiscussion`. A session lacking a grant reports the scope as missing before anything is written.
 */
object SpaceScopes {
    /**
     * Whether [granted] lets the session write [collection] into spaces of [spaceType]: a grant for the type whose `collection`s name it or
     * hold `*`, or are absent and the type's declaration lists it (the PDS fills them from the declaration), and whose `action`s include
     * `create` or are absent. A space may hold collections its type doesn't declare, like our details in a club's calendar space
     * (clubs/club-events), and a bare grant never covers those.
     */
    fun canWrite(granted: String, spaceType: String, collection: String): Boolean =
        grants(granted, spaceType).any { params ->
            val collections = params.getAll("collection").orEmpty()
            val actions = params.getAll("action").orEmpty()
            val named =
                if (collections.isEmpty()) {
                    DECLARED[spaceType]?.contains(collection) ?: true
                } else {
                    "*" in collections || collection in collections
                }
            named && (actions.isEmpty() || "create" in actions)
        }

    /** Whether [granted] lets the session create spaces of [spaceType] (the grant's `manage=create`). */
    fun canCreate(granted: String, spaceType: String): Boolean =
        grants(granted, spaceType).any { "create" in it.getAll("manage").orEmpty() }

    /** The declared collections of the space types we write to and generate, which a bare grant is filled in with. */
    private val DECLARED: Map<String, List<String>> =
        mapOf(
            AthleteSpaceType.NSID to AthleteSpaceType.collections,
            ClubSpaceType.NSID to ClubSpaceType.collections,
            ClubDiscussionSpaceType.NSID to ClubDiscussionSpaceType.collections,
            CalendarCollectionSpaceType.NSID to CalendarCollectionSpaceType.collections,
        )

    private fun grants(granted: String, spaceType: String) =
        granted
            .split(' ')
            .filter { it.substringBefore('?') == "space:$spaceType" }
            .map { parseQueryString(it.substringAfter('?', ""), decode = false) }
}
