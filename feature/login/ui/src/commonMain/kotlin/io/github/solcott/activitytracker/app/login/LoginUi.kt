package io.github.solcott.activitytracker.app.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexAlignItems
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexJustifyContent
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import dev.zacsweers.metro.AppScope
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppExplanation
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppNumeral
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.app_name
import io.github.solcott.activitytracker.composeApp.resources.login_handle_label
import io.github.solcott.activitytracker.composeApp.resources.login_waiting_for_browser
import io.github.solcott.activitytracker.data.auth.AuthCoordinator.Status
import org.jetbrains.compose.resources.stringResource

/**
 * Sign-in (DESIGN.md "Sign-in"): the wordmark and headline, then one card, the three numbered promises or the one notice that says why the
 * athlete is here ([LoginState.notice]), then the handle field, a failure under it, Sign in (or the waiting line with Cancel) and Create an
 * account: pinned at the bottom above the keyboard on a phone, under the card in a centred column on a wider window. The card scrolls above
 * the controls, so a notice never moves the field.
 */
@CircuitInject(LoginScreen::class, AppScope::class)
@Composable
fun LoginUi(state: LoginState, modifier: Modifier = Modifier) {
    WithWindowWidth(modifier.fillMaxSize()) { width ->
        // At thumb height on a phone; a wider window has no thumb, so there the column sits centred with the controls under the card.
        val pinned = width == WindowWidth.Compact
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().readableWidth(LOGIN_MAX_WIDTH).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = if (pinned) Arrangement.Top else Arrangement.Center,
        ) {
            Column(
                (if (pinned) Modifier.weight(1f) else Modifier)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(Res.string.app_name),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    LoginTexts.headline.string(),
                    Modifier.semantics { heading() }.padding(top = 8.dp),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                when (val notice = state.notice) {
                    null -> Promises()
                    else -> AppNotice(title = LoginTexts.noticeTitle(notice).string(), line = LoginTexts.noticeLine(notice).string())
                }
            }
            SignInControls(state)
        }
    }
    state.createAccount?.let { CreateAccountSheet(it) }
}

/** The three numbered promises, one card of rows: a grey numeral disc, a semibold title and a muted line, with More where it has more. */
@Composable
private fun Promises() {
    AppCard {
        Column {
            LoginTexts.promises.forEachIndexed { index, promise ->
                if (index > 0) AppStripDivider()
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppNumeral(index + 1)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(promise.title.string(), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        AppExplanation(
                            promise.line.string(),
                            more = promise.more?.string(),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
            }
        }
    }
}

/** The bottom of sign-in: the field, its failure, Sign in or the waiting line with Cancel, then Create an account. */
@Composable
private fun SignInControls(state: LoginState) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppTextField(
            state = state.handle,
            label = stringResource(Res.string.login_handle_label),
            lineLimits = TextFieldLineLimits.SingleLine,
            enabled = !state.busy,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go,
                ),
            onKeyboardAction = { state.eventSink(LoginEvent.Submit) },
            modifier = Modifier.fillMaxWidth(),
        )
        (state.status as? Status.Failed)?.let {
            Text(LoginTexts.failure(it).string(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        when {
            state.status == Status.WaitingForBrowser -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(Res.string.login_waiting_for_browser), Modifier.weight(1f))
                    AppTextButton(onClick = { state.eventSink(LoginEvent.Cancel) }) { Text(stringResource(Res.string.action_cancel)) }
                }
            }

            state.busy -> {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { AppProgressIndicator() }
            }

            else -> {
                AppButton(onClick = { state.eventSink(LoginEvent.Submit) }, enabled = state.canSubmit, modifier = Modifier.fillMaxWidth()) {
                    Text(LoginTexts.signIn(state).string())
                }
            }
        }
        // Kept in the layout while it's withdrawn, so waiting for the browser doesn't move the field. One centred line that wraps as a
        // sentence: the link drops under the question when large text leaves no room.
        val offered = state.offersCreateAccount
        FlexBox(
            Modifier.fillMaxWidth().alpha(if (offered) 1f else 0f).then(if (offered) Modifier else Modifier.clearAndSetSemantics {}),
            config = {
                wrap(FlexWrap.Wrap)
                justifyContent(FlexJustifyContent.Center)
                alignItems(FlexAlignItems.Center)
            },
        ) {
            Text(
                LoginTexts.newToAtproto.string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            AppTextButton(onClick = { state.eventSink(LoginEvent.CreateAccount) }, enabled = offered) {
                Text(LoginTexts.createAccount.string(), textAlign = TextAlign.Center)
            }
        }
    }
}

/** A phone-width form, centred, on desktop and web. */
private val LOGIN_MAX_WIDTH = 420.dp
