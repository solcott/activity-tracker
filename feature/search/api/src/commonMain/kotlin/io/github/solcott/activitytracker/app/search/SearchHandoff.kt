package io.github.solcott.activitytracker.app.search

/**
 * A query handed to Find athletes from outside it (ui/app-shell): desktop's toolbar field and the feed's Find athletes put what the athlete
 * typed here on Return and open the page, whose presenter takes it into its own field. One per signed-in session.
 */
interface SearchHandoff {
    /** The query waiting for Find athletes, or null; snapshot state, so a presenter reading it hears one arrive. */
    val pending: String?

    /** Hands [query] to Find athletes, replacing one not taken yet. */
    fun handOff(query: String)

    /** Find athletes has taken [query]: clears it, unless a newer one has replaced it. */
    fun taken(query: String)
}
