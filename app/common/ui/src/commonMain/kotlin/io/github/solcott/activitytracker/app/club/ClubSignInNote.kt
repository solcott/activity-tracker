package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.string

/**
 * What a club owner's page (Manage club, Invite people, the club's forms, New club goal) shows without a session as the club here: why, and
 * Sign in as the club (design D6). It is a step to take, not a failure, so it's a notice and never in the error colour.
 */
@Composable
fun ClubSignInNote(
    signingIn: Boolean,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
) {
    AppNotice(
        title = ClubTexts.signInNeeded.string(),
        line = ClubTexts.signInNeededLine.string(),
        modifier = modifier.padding(contentPadding),
        action = {
            AppButton(onClick = onSignIn, enabled = !signingIn) {
                Text(ClubTexts.signIn(signingIn).string())
            }
        },
    )
}
