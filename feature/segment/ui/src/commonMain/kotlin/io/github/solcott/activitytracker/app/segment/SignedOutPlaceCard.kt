package io.github.solcott.activitytracker.app.segment

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.solcott.activitytracker.app.SignedOutTexts
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.ui.SignedOutCard
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth

/**
 * The one sign-in card on a segment or a trail shared with someone who isn't signed in (segments/signed-out-segment-pages): find your place
 * on it, asking with [reason]: the leaderboard's on a segment, the general one on a trail, which has no board of its own. [onAsk] gets the
 * reason and whether the viewer chose to create an account.
 */
@Composable
internal fun SignedOutPlaceCard(
    viewer: SignedOutViewer,
    reason: SignInReason,
    onAsk: (SignInReason, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    WithWindowWidth { width ->
        SignedOutCard(
            title = SignedOutTexts.place(viewer.authorName),
            line = SignedOutTexts.placeLine,
            onSignIn = { onAsk(reason, false) },
            onCreateAccount = { onAsk(reason, true) },
            compact = width == WindowWidth.Compact,
            modifier = modifier,
        )
    }
}
