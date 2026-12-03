package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_sign_in_again
import io.github.solcott.activitytracker.composeApp.resources.login_sign_in_again
import io.github.solcott.activitytracker.composeApp.resources.notice_permissions_title
import org.jetbrains.compose.resources.stringResource

/** A small explanatory line in a list, inset like its rows. */
@Composable
fun ListNote(text: String, modifier: Modifier = Modifier) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

/** What a list says when it lists nothing, centred where its rows would be; [textAlign] lines up text that wraps. */
@Composable
fun EmptyListText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
) {
    Box(modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { Text(text, color = color, textAlign = textAlign) }
}

/** Why a list's action failed, as an item inset like its rows (as [ListNote] is), under [key]. Nothing when there's no [error]. */
fun LazyListScope.errorItem(error: UiError?, key: String = "error") {
    if (error == null) return
    item(key = key) { ErrorText(error, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) }
}

/**
 * Why a list's action failed, or that the session must sign in again ([needsSignIn]) when there's no [error], with Sign in again
 * ([onSignInAgain]) where [SignInAgainNotice] offers it. Nothing when there's neither. Signing in again is a notice (DESIGN.md "Notices"):
 * ink, its reasons under More; a failure stays in the error colour.
 */
fun LazyListScope.signInAgainItem(
    error: UiError?,
    needsSignIn: Boolean,
    kind: UiError.Kind = UiError.Kind.SignInAgain,
    onSignInAgain: () -> Unit,
) {
    val notice = SignInAgainNotice.of(error, needsSignIn, kind) ?: return
    item(key = "error") { SignInAgainNoticeUi(notice, onSignInAgain, Modifier.padding(16.dp)) }
}

/**
 * [notice] outside a list (a form's top, a page's column), as [signInAgainItem] draws it in one: signing in again (the account's or a
 * club's) as a notice card with Sign in again ([onSignInAgain]) and [more] (by default the error's own words) under More, any other failure
 * in the error colour, with Sign in again under it when [notice] offers it.
 */
@Composable
fun SignInAgainNoticeUi(notice: SignInAgainNotice, onSignInAgain: () -> Unit, modifier: Modifier = Modifier, more: String? = null) {
    if (notice.error.kind == UiError.Kind.SignInAgain || notice.error.kind == UiError.Kind.ClubSignInAgain) {
        SignInAgainCard(notice.error, onSignInAgain, modifier, more ?: errorText(notice.error))
    } else {
        Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            ErrorText(notice.error)
            if (notice.offersSignInAgain) {
                AppSecondaryButton(onClick = onSignInAgain) { Text(stringResource(Res.string.action_sign_in_again)) }
            }
        }
    }
}

/** That the session must sign in again for what [error] says ([more]), as a notice with Sign in again ([onSignInAgain]). */
@Composable
fun SignInAgainCard(error: UiError, onSignInAgain: () -> Unit, modifier: Modifier = Modifier, more: String = errorText(error)) {
    AppNotice(
        title = stringResource(Res.string.notice_permissions_title),
        line = stringResource(Res.string.login_sign_in_again),
        more = more,
        modifier = modifier,
    ) {
        AppSecondaryButton(onClick = onSignInAgain) { Text(stringResource(Res.string.action_sign_in_again)) }
    }
}
