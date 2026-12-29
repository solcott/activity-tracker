package io.github.solcott.activitytracker.app.login

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import io.github.solcott.activitytracker.lexicon.Did

/**
 * What someone who isn't signed in tried to do on a shared page (feed/signed-out-pages), which the front page names in its heading: "Sign
 * in to like this activity".
 */
@Immutable
sealed interface SignInReason {
    data object Like : SignInReason

    data object Comment : SignInReason

    data object Repost : SignInReason

    /** Opened the author, or chose Sign in on the page's card: "Sign in to see more from [author]". */
    data class MoreFrom(val author: String) : SignInReason

    /** Chose Follow on a signed-out profile (profile/signed-out-profile): "Sign in to follow [name]". */
    data class Follow(val name: String) : SignInReason

    /** Chose Report conditions on a signed-out segment or trail (segments/signed-out-segment-pages). */
    data object ReportConditions : SignInReason

    /** Opened a signed-out segment's Leaderboard card (segments/signed-out-segment-pages). */
    data object Leaderboard : SignInReason

    /** Opened anything else on the page: a photo, the map, a segment, a list. */
    data object Open : SignInReason
}

/** A shared page's ask to sign in: why, and whether the viewer chose Create an account rather than Sign in. */
@Immutable data class SignInAsk(val reason: SignInReason, val createAccount: Boolean = false)

/**
 * The ask that put the front page over a shared page (feed/signed-out-pages): the shared page sets it before pushing [LoginScreen], which
 * reads it into its notice. Snapshot state; null when the front page opened on its own (a link not served signed out, or no link).
 */
@Stable
interface SignInAsks {
    var ask: SignInAsk?
}

/**
 * The viewer of a shared page who isn't signed in (feed/signed-out-pages), set in its state only then: every act on the page asks them to
 * sign in, and the page shows a card that does. [authorName] is the author's name as the card says it ("See more from alice").
 */
@Immutable
data class SignedOutViewer(val authorName: String) {
    companion object {
        /**
         * The viewer a state names when no one is signed in: a DID no account has (the `.invalid` top-level name is reserved), so nothing
         * on the page is ever the viewer's own.
         */
        val NO_ONE: Did = Did("did:web:signed-out.invalid")
    }
}
