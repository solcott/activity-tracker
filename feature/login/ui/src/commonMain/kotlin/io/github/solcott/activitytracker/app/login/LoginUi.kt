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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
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
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.LocalWebChrome
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.theme.LocalUiPlatform
import io.github.solcott.activitytracker.app.ui.theme.UiPlatform
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.app_name
import io.github.solcott.activitytracker.composeApp.resources.login_handle_label
import io.github.solcott.activitytracker.composeApp.resources.login_sign_in
import io.github.solcott.activitytracker.composeApp.resources.login_waiting_for_browser
import io.github.solcott.activitytracker.data.auth.AuthStatus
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
    if (LocalWebChrome.current != null) {
        WebLogin(state, modifier)
        state.createAccount?.let { CreateAccountSheet(it) }
        return
    }
    if (LocalUiPlatform.current == UiPlatform.Android) {
        SkyLogin(state, modifier)
        state.createAccount?.let { CreateAccountSheet(it) }
        return
    }
    WithWindowWidth(modifier.fillMaxSize()) { width ->
        // At thumb height on a phone; a wider window has no thumb, so there the column sits centred with the controls under the card.
        val pinned = width == WindowWidth.Compact
        Column(
            Modifier.fillMaxSize().safeDrawingPadding().readableWidth(LOGIN_MAX_WIDTH).padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = if (pinned) Arrangement.Top else Arrangement.Center,
        ) {
            if (pinned && suggestionsInSlot(state)) {
                SuggestionsOverField(state, Modifier.weight(1f))
            } else {
                Column(
                    (if (pinned) Modifier.weight(1f) else Modifier)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    LoginHeader(compact = pinned)
                    NoticeOrPromises(state)
                }
            }
            SignInControls(state)
        }
    }
    state.createAccount?.let { CreateAccountSheet(it) }
}

/** The app's name over the headline, at the top of desktop's centred column. */
@Composable
internal fun LoginHeader(compact: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(stringResource(Res.string.app_name), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(
            LoginTexts.headline(compact = compact).string(),
            Modifier.semantics { heading() }.padding(top = 8.dp),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/**
 * Sign-in as the web's front page (ui/web-shell), under the shell's header: the headline and what the app is as the page's heading in the
 * sky (what a waiting shared link opens, when one does: [LoginTexts.heading]), then the promises or the notice beside a sign-in card from
 * 840dp, above it narrower (on a phone, above the bare field and buttons), and the site footer. The header's Sign in and Create an account
 * reach the card through [LoginShellActions].
 */
@Composable
private fun WebLogin(state: LoginState, modifier: Modifier = Modifier) {
    val actions = LocalLoginShellActions.current
    // Back from the account's server, sign-in finishes on a page of its own rather than the front page, which would flash.
    if (state.status == AuthStatus.Completing) {
        WebSigningIn(actions, modifier)
        return
    }
    val current by rememberUpdatedState(state)
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    if (actions != null) {
        DisposableEffect(actions, scrollBehavior) {
            actions.onCreateAccount = { if (current.offersCreateAccount) current.eventSink(LoginEvent.CreateAccount) }
            actions.barState = scrollBehavior.state
            actions.fieldShown = true
            onDispose {
                actions.onCreateAccount = null
                actions.barState = null
                actions.fieldShown = false
            }
        }
    }
    WithWindowWidth(modifier.fillMaxSize()) { width ->
        val heading = LoginTexts.heading(state)
        val title =
            if (heading == LoginTexts.headline) LoginTexts.headline(compact = width == WindowWidth.Compact).string() else heading.string()
        AppScaffold(
            modifier = Modifier.fillMaxSize().nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = { AppTopBar(title, subtitle = LoginTexts.lede(state)?.string(), scrollBehavior = scrollBehavior) },
        ) { padding ->
            ReadableScrollColumn(padding, state = actions?.scroll ?: rememberScrollState()) {
                when (width) {
                    WindowWidth.Expanded ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            Box(Modifier.weight(WEB_PROMISES_WEIGHT)) { NoticeOrPromises(state) }
                            SignInCard(state, actions, Modifier.weight(1f))
                        }
                    WindowWidth.Medium ->
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            NoticeOrPromises(state)
                            SignInCard(state, actions, Modifier.fillMaxWidth())
                        }
                    // A phone: the field, Sign in and Create an account bare under the promises, as sign-in is on a phone.
                    WindowWidth.Compact ->
                        Column(verticalArrangement = Arrangement.spacedBy(24.dp)) {
                            NoticeOrPromises(state)
                            SignInControls(state, actions)
                        }
                }
            }
        }
    }
}

/**
 * The web while sign-in finishes, back from the account's server: "Signing you in…" in the sky over a spinner, under a header showing only
 * the mark ([LoginShellActions.signingIn]). A failure brings the front page back with it under the field.
 */
@Composable
private fun WebSigningIn(actions: LoginShellActions?, modifier: Modifier = Modifier) {
    if (actions != null) {
        DisposableEffect(actions) {
            actions.signingIn = true
            onDispose { actions.signingIn = false }
        }
    }
    AppScaffold(modifier = modifier, topBar = { AppTopBar(LoginTexts.signingIn.string()) }) { padding ->
        ReadableScrollColumn(padding) {
            Box(Modifier.fillMaxWidth().padding(vertical = 48.dp), contentAlignment = Alignment.Center) { AppProgressIndicator() }
        }
    }
}

/**
 * The slot above the field: on a phone the handle's suggestions while they show (design D7), else the one notice, else the promises.
 * Desktop and web show the suggestions in a menu under the field instead.
 */
@Composable
internal fun NoticeOrPromises(state: LoginState, modifier: Modifier = Modifier) {
    val notice = state.notice
    when {
        suggestionsInSlot(state) -> HandleSuggestionsCard(state.suggestions, modifier)
        notice == null -> Box(modifier) { Promises() }
        else ->
            AppNotice(title = LoginTexts.noticeTitle(notice).string(), line = LoginTexts.noticeLine(notice).string(), modifier = modifier)
    }
}

/** Whether the suggestions take the promises' place: on a phone, whose keyboard leaves no room for a menu under the field. */
@Composable
@ReadOnlyComposable
internal fun suggestionsInSlot(state: LoginState): Boolean = state.suggestions.shown && LocalUiPlatform.current.isMobile

/** The web's sign-in card: Sign in, then the field, Sign in and Create an account, which the header's Sign in brings into view. */
@Composable
private fun SignInCard(state: LoginState, actions: LoginShellActions?, modifier: Modifier = Modifier) {
    AppCard(modifier) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                stringResource(Res.string.login_sign_in),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            SignInControls(state, actions)
        }
    }
}

/** The three numbered promises, one card of rows: a grey numeral disc, a semibold title and a muted line, with More where it has more. */
@Composable
private fun Promises() {
    AppCard {
        Column {
            AppStripRows(LoginTexts.promises) { index, promise ->
                // More's own touch target (48dp tall, its text at the top) already leaves the row's inset under its text, so a promise
                // with More adds none of its own below, and all three end the same distance above the next.
                val bottom = if (promise.more != null) 0.dp else 16.dp
                Row(
                    Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = bottom),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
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

/**
 * The bottom of sign-in: the field, its failure, Sign in or the waiting line with Cancel, then Create an account. Under the web shell
 * ([actions]) the header's Sign in focuses the field and brings it into view.
 */
@Composable
internal fun SignInControls(state: LoginState, actions: LoginShellActions? = null) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        HandleField(state, actions)
        (state.status as? AuthStatus.Failed)?.let {
            Text(LoginTexts.failure(it).string(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
        }
        when {
            state.status == AuthStatus.WaitingForBrowser -> {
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

/**
 * The handle field, which the web shell's header Sign in focuses ([actions]), and on desktop and web the suggestions menu under it: the
 * arrow keys move through the menu's rows, Enter picks the one they're on and Escape closes it until the next edit.
 */
@Composable
private fun HandleField(state: LoginState, actions: LoginShellActions?) {
    val fieldModifier =
        if (actions != null) Modifier.focusRequester(actions.field).bringIntoViewRequester(actions.fieldInView) else Modifier
    val suggestions = state.suggestions
    val inMenu = !LocalUiPlatform.current.isMobile
    val typed = state.handle.text.toString()
    var dismissed by remember(typed) { mutableStateOf(false) }
    var highlighted by remember(suggestions.rows) { mutableStateOf<Int?>(null) }
    val menuShown = inMenu && suggestions.shown && !dismissed
    var fieldWidth by remember { mutableStateOf(0.dp) }
    val density = LocalDensity.current
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.fillMaxWidth()) {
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
                modifier =
                    fieldModifier
                        .fillMaxWidth()
                        .onSizeChanged { fieldWidth = with(density) { it.width.toDp() } }
                        .onFocusChanged { suggestions.eventSink(HandleSuggestionsEvent.Focus(it.isFocused)) }
                        .onPreviewKeyEvent { event ->
                            if (!menuShown || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                            when (val move = suggestionKey(event.key, suggestions.rows.lastIndex, highlighted)) {
                                null -> false
                                SuggestionKey.Close -> true.also { dismissed = true }
                                SuggestionKey.Pick -> {
                                    val row = highlighted?.let(suggestions.rows::getOrNull) ?: return@onPreviewKeyEvent false
                                    suggestions.eventSink(HandleSuggestionsEvent.Pick(row.handle))
                                    true
                                }
                                is SuggestionKey.Move -> {
                                    highlighted = move.to
                                    move.handled
                                }
                            }
                        },
            )
            if (inMenu) {
                HandleSuggestionsMenu(state, menuShown, highlighted, onDismiss = { dismissed = true }, Modifier.width(fieldWidth))
            }
        }
        // Under the field while the menu is closed; the open menu, which would cover it there, leads with it instead.
        HandleMissingText(shown = state.handleMissing && !menuShown)
    }
}

private sealed interface SuggestionKey {
    data class Move(val to: Int?, val handled: Boolean) : SuggestionKey

    data object Pick : SuggestionKey

    data object Close : SuggestionKey
}

/** What a key pressed in the handle field does to the open suggestions menu, or null when the field keeps it. */
private fun suggestionKey(key: Key, lastIndex: Int, highlighted: Int?): SuggestionKey? =
    when (key) {
        Key.DirectionDown -> SuggestionKey.Move(((highlighted ?: -1) + 1).coerceAtMost(lastIndex), handled = lastIndex >= 0)
        Key.DirectionUp -> SuggestionKey.Move(highlighted?.minus(1)?.takeIf { it >= 0 }, handled = true)
        Key.Enter,
        Key.NumPadEnter -> SuggestionKey.Pick
        Key.Escape -> SuggestionKey.Close
        else -> null
    }

/** A phone-width form, centred, on desktop and web. */
internal val LOGIN_MAX_WIDTH = 420.dp

/** The web's promises card beside the sign-in card, a little the wider. */
private const val WEB_PROMISES_WEIGHT = 1.25f
