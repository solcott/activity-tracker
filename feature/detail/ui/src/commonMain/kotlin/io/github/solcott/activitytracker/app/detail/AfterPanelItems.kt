package io.github.solcott.activitytracker.app.detail

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.SignedOutTexts
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.ui.SignedOutCard

internal const val SOCIAL_KEY = "social"
internal const val TRAINING_LOAD_KEY = "trainingLoad"
internal const val SIGN_IN_KEY = "signIn"
internal const val RACES_KEY = "races"

/**
 * The items after the header, in both layouts' first list: on the athlete's own activity the races it finished, right under the panel and
 * its club event line (segments/race-boards), the owner's lines about the recording, likes and comments (or where it was shared from), the
 * sign-in card when no one is signed in, who it was done with, and the training load. [afterPanelKeys] lists their keys.
 */
internal fun LazyListScope.afterPanel(state: ActivityDetailPage, editMembers: (() -> Unit)?, compact: Boolean = false) {
    if (state.shownRaces.isNotEmpty()) item(key = RACES_KEY) { RaceCards(state) }
    if (ActivityPageTexts.showsManageLines(state)) item(key = MANAGE_KEY) { ManageLines(state, editMembers) }
    item(key = SOCIAL_KEY) { SocialOrShared(state) }
    // Signed out (feed/signed-out-pages): the one card that asks, right after the counts it explains.
    state.signedOut?.let { viewer -> item(key = SIGN_IN_KEY) { SignedOutActivityCard(state, viewer, compact) } }
    if (state.showsGroup) item(key = PageJump.GROUP) { TogetherWith(state) }
    item(key = TRAINING_LOAD_KEY) { TrainingLoadCard(state.page.trainingLoad) }
}

/** The keys of [afterPanel]'s items, in order. */
internal fun afterPanelKeys(state: ActivityDetailPage): List<String> = buildList {
    if (state.shownRaces.isNotEmpty()) add(RACES_KEY)
    if (ActivityPageTexts.showsManageLines(state)) add(MANAGE_KEY)
    add(SOCIAL_KEY)
    if (state.signedOut != null) add(SIGN_IN_KEY)
    if (state.showsGroup) add(PageJump.GROUP)
    add(TRAINING_LOAD_KEY)
}

/** The sign-in card on a page shared with someone who isn't signed in: its Sign in asks for more from the author. */
@Composable
private fun SignedOutActivityCard(state: ActivityDetailPage, viewer: SignedOutViewer, compact: Boolean) {
    SignedOutCard(
        title = SignedOutTexts.author(viewer.authorName),
        line = SignedOutTexts.authorLine,
        onSignIn = { state.eventSink(ActivityDetailEvent.AskSignIn(SignInReason.MoreFrom(viewer.authorName))) },
        onCreateAccount = {
            state.eventSink(ActivityDetailEvent.AskSignIn(SignInReason.MoreFrom(viewer.authorName), createAccount = true))
        },
        modifier = Modifier.padding(top = 16.dp),
        compact = compact,
    )
}
