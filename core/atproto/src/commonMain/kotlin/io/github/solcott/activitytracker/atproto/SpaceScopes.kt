package io.github.solcott.activitytracker.atproto

import io.ktor.http.parseQueryString

/**
 * Reads what a granted OAuth scope allows in spaces of one type: its `space:<type>?…` grants, matched on the whole type, so a grant for
 * `space.club` doesn't cover `space.clubDiscussion`. A session lacking a grant reports the scope as missing before anything is written.
 *
 * [declared] is each space type's declared collections, which the PDS fills a bare grant with: the app passes those of the types it writes
 * to.
 */
class SpaceScopes(private val declared: Map<String, List<String>>) {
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
                    declared[spaceType]?.contains(collection) ?: true
                } else {
                    "*" in collections || collection in collections
                }
            named && (actions.isEmpty() || "create" in actions)
        }

    /** Whether [granted] lets the session create spaces of [spaceType] (the grant's `manage=create`). */
    fun canCreate(granted: String, spaceType: String): Boolean =
        grants(granted, spaceType).any { "create" in it.getAll("manage").orEmpty() }

    private fun grants(granted: String, spaceType: String) =
        granted
            .split(' ')
            .filter { it.substringBefore('?') == "space:$spaceType" }
            .map { parseQueryString(it.substringAfter('?', ""), decode = false) }
}
