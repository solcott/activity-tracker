package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.SignedOutTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton

/**
 * The one card a shared page shows someone who isn't signed in (feed/signed-out-pages): whose page it is and what signing in gives, worded
 * by [SignedOutTexts], then Sign in and Create an account side by side, or in a [compact] window (under 600dp) Sign in full width with
 * Create an account a link under it.
 */
@Composable
fun SignedOutCard(
    title: AppText,
    line: AppText,
    onSignIn: () -> Unit,
    onCreateAccount: () -> Unit,
    compact: Boolean,
    modifier: Modifier = Modifier,
) {
    val signIn = SignedOutTexts.signIn.string()
    val createAccount = SignedOutTexts.createAccount.string()
    AppCard(modifier.testTag(SIGN_IN_CARD_TAG)) {
        Column(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title.string(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text(line.string(), style = MaterialTheme.typography.bodyMedium)
                if (compact) {
                    AppButton(onSignIn, Modifier.fillMaxWidth().padding(top = 4.dp)) { Text(signIn) }
                    AppTextButton(onCreateAccount, Modifier.fillMaxWidth()) { Text(createAccount) }
                } else {
                    Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppButton(onSignIn) { Text(signIn) }
                        AppSecondaryButton(onCreateAccount) { Text(createAccount) }
                    }
                }
            }
        }
    }
}

/** [SignedOutCard]'s test tag. */
const val SIGN_IN_CARD_TAG = "signInCard"
