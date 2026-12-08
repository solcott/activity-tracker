package io.github.solcott.activitytracker.lexicon.app

/**
 * Error names the AppView's `app.activitytracker.*` queries answer with, beside those one query declares itself (`GetClub.CLUB_NOT_FOUND`).
 */
object AppViewErrors {
    /** What was asked for isn't served to this viewer: never indexed, deleted, taken down, or not theirs to see. */
    const val NOT_FOUND = "NotFound"
}
