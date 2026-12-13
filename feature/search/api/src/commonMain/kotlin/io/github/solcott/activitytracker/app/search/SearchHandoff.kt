package io.github.solcott.activitytracker.app.search

/**
 * A query handed to the Search tab from outside it (ui/app-shell): desktop's toolbar field puts what the athlete typed here on Return and
 * selects Search, whose presenter takes it into its own field. One per signed-in session.
 */
interface SearchHandoff {
    /** The query waiting for Search, or null; snapshot state, so a presenter reading it hears one arrive. */
    val pending: String?

    /** Hands [query] to Search, replacing one not taken yet. */
    fun handOff(query: String)

    /** Search has taken [query]: clears it, unless a newer one has replaced it. */
    fun taken(query: String)
}
