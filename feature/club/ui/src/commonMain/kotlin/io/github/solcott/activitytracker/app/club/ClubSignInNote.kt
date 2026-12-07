package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.string

/** What Manage club and Invite people show without a session as the club here: why, and Sign in as the club (design D6). */
@Composable
internal fun ClubSignInNote(
    signingIn: Boolean,
    onSignIn: () -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
) {
    Column(modifier.padding(contentPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ErrorText(UiError(UiError.Kind.ClubSessionMissing))
        AppButton(onClick = onSignIn, enabled = !signingIn) {
            Text(ClubSettingsTexts.signIn(signingIn).string())
        }
    }
}
