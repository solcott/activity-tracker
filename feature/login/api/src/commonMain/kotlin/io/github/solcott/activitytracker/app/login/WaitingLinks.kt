package io.github.solcott.activitytracker.app.login

/**
 * The kind of page a shared link opens, named on the login screen while the link waits for sign-in (auth/oauth-session). It's read from the
 * link's path alone, before sign-in resolves anything, so a link to a deleted activity still names an activity.
 */
enum class SharedPage {
    Activity,
    Profile,
    Club,
    Place,
    Post,
    Page,
}

/**
 * The link waiting for sign-in, as the login screen names it (auth/oauth-session): [shared] is the kind of page someone shared, or null
 * while no link waits or the waiting one is the app's own (a recording's notification, the Account page).
 */
interface WaitingLinks {
    /** Snapshot state, so a presenter reading it hears a link arrive or open. */
    val shared: SharedPage?
}
