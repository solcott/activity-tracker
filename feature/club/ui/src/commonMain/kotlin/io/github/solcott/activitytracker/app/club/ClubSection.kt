package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader

/** One section of a club's page or settings: its heading, when it has one, over its [content], inset like the page's other sections. */
@Composable
internal fun ClubSection(title: String?, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        title?.let { AppSectionHeader(it) }
        content()
    }
}

/** A heading over a list's group of rows (Upcoming, Who's coming), inset like the list's rows. */
@Composable
internal fun ClubListHeading(title: String) {
    AppSectionHeader(title, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
}

/**
 * A club space that isn't on yet (Events, Discussions): a member's [note], and for an owner or admin who [canTurnOn] it, the button
 * [turnOnLabel] or, when their session as the club predates the space, the sign-in-as-the-club note ([ClubSignInNote], inset by
 * [signInPadding]) first.
 */
@Composable
@Suppress("LongParameterList") // The note, the owner's choice and what each of its two steps does.
internal fun ClubSpaceOff(
    note: String,
    canTurnOn: Boolean,
    needsClubSignIn: Boolean,
    signingIn: Boolean,
    turningOn: Boolean,
    turnOnLabel: String,
    onTurnOn: () -> Unit,
    onSignIn: () -> Unit,
    signInPadding: PaddingValues = PaddingValues(16.dp),
) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (canTurnOn) {
            if (needsClubSignIn) {
                ClubSignInNote(signingIn, onSignIn = onSignIn, contentPadding = signInPadding)
            } else {
                AppButton(onClick = onTurnOn, enabled = !turningOn) { Text(turnOnLabel) }
            }
        }
    }
}
