package io.github.solcott.activitytracker.app.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.presenter.Presenter
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.auth.AuthCoordinator
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.auth.AuthStatus
import io.github.solcott.activitytracker.data.auth.EndedSession
import io.github.solcott.activitytracker.data.auth.HostCheck
import io.github.solcott.activitytracker.data.auth.SignUpHost
import io.github.solcott.activitytracker.data.auth.SignUpHostChecker
import io.github.solcott.activitytracker.data.auth.SignUpHosts
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch

@CircuitInject(LoginScreen::class, AppScope::class)
@Inject
@Suppress("LongParameterList") // Sign-in, sign-up and the handle suggestions, each from what it asks.
class LoginPresenter(
    private val coordinator: AuthCoordinator,
    private val auth: AuthRepository,
    private val recorder: ActivityRecorder,
    private val hostChecker: SignUpHostChecker,
    private val waiting: WaitingLinks,
    private val asks: SignInAsks,
    private val suggestionSources: HandleSuggestionSources,
) : Presenter<LoginState> {
    @Composable
    override fun present(): LoginState {
        val lastEnd by auth.lastEnd.collectAsState()
        // After an expiry or a chosen Sign in again the athlete signs back in to the same account, so its handle is filled in
        // (auth/oauth-session). After leaving, signing in again starts the account afresh, so nothing is filled in (auth/leaving).
        val left = lastEnd?.takeIf { it.reason == EndedSession.Reason.Left }
        val prefill = if (left != null) "" else lastEnd?.handle?.value.orEmpty()
        val handle = key(lastEnd) { rememberTextFieldState(prefill) }
        val suggestionsHolder = rememberHandleSuggestions(handle, prefill, suggestionSources)
        val recording by recorder.state.collectAsState()
        val expired =
            lastEnd?.takeIf { it.reason == EndedSession.Reason.Expired }?.let { Expiry(recording = recording.inProgressFor(it.did.value)) }
        val signingInAgain = lastEnd?.reason == EndedSession.Reason.SignInAgain
        val status by coordinator.status.collectAsState()
        val flights = rememberSingleFlight()
        var creatingAccount by rememberSaveable { mutableStateOf(false) }
        val createAccount = if (creatingAccount) presentCreateAccount(status, flights) { creatingAccount = false } else null
        // A shared link waiting for sign-in, named in the promises' place when no other notice is (auth/oauth-session).
        val shared = waiting.shared
        // What the viewer tried on the shared page under this one, which the notice names (feed/signed-out-pages); its Create an account
        // opens that page here at once.
        val ask = asks.ask
        // Used once: a later front page keeps the reason but opens on sign-in itself.
        SideEffect(ask) {
            if (ask?.createAccount == true && status !is AuthStatus.WaitingForBrowser) {
                creatingAccount = true
                asks.ask = ask.copy(createAccount = false)
            }
        }
        return LoginState(
            handle,
            status,
            expired,
            signingInAgain,
            left?.handle?.value,
            createAccount,
            shared,
            reason = ask?.reason,
            suggestions =
                suggestionsHolder.suggestions(active = !status.inFlight) { picked ->
                    flights.launch(LoginEvent.Submit) { coordinator.signIn(picked.lowercase()) }
                },
            // A sign-in that failed says why itself (design D6).
            handleMissing = suggestionsHolder.handleMissing && status !is AuthStatus.Failed,
        ) { event ->
            when (event) {
                LoginEvent.Submit -> {
                    val typed = handle.text.trim()
                    if (typed.isNotEmpty()) flights.launch(LoginEvent.Submit) { coordinator.signIn(typed.toString().lowercase()) }
                }

                LoginEvent.Cancel -> {
                    coordinator.cancelled()
                }

                LoginEvent.CreateAccount -> {
                    if (status !is AuthStatus.WaitingForBrowser && status !is AuthStatus.Completing) {
                        // A failure or an opened sign-up page from before isn't this page's to show.
                        if (!status.inFlight) coordinator.cancelled()
                        creatingAccount = true
                    }
                }
            }
        }
    }

    /**
     * The Create an account page (auth/create-account): checks each listed host once it opens, checks a typed address the same way, and
     * signs up through the coordinator, one sign-up at a time.
     */
    @Composable
    private fun presentCreateAccount(status: AuthStatus, flights: SingleFlight, onClose: () -> Unit): CreateAccountState {
        val checks = remember { mutableStateMapOf<String, HostCheck>() }
        LaunchedEffect(Unit) { SignUpHosts.listed.forEach { host -> launch { checks[host.url] = hostChecker.check(host) } } }
        val address = rememberTextFieldState("")
        // What Check last found, and the text it found it in: typing anything else drops it.
        var checked by remember { mutableStateOf<Pair<String, SignUpHost?>?>(null) }
        val shownAddress = address.text.toString()
        val current = checked?.takeIf { it.first == shownAddress }
        val typed = current?.second
        // A typed host's check runs while it's the one typed.
        typed?.let { host -> LaunchedEffect(host) { checks[host.url] = hostChecker.check(host) } }
        val hosts = SignUpHosts.listed.map { HostRow(it, checks[it.url]) }.toImmutableList()
        val refused = current != null && typed == null
        return CreateAccountState(hosts, address, typed?.let { HostRow(it, checks[it.url]) }, refused, status) { event ->
            when (event) {
                is CreateAccountEvent.SignUp -> {
                    flights.launch(LoginEvent.Submit) { coordinator.signUp(event.host.url, event.host.signUpPage) }
                }

                CreateAccountEvent.CheckAddress -> {
                    val text = address.text.toString()
                    checked = text to SignUpHosts.addressOf(text)
                }

                CreateAccountEvent.Close -> {
                    // A sign-up on its way keeps its status: the sign-in page follows it from here.
                    if (!status.inFlight) coordinator.cancelled()
                    onClose()
                }
            }
        }
    }
}

/** Whether a sign-in or sign-up is on its way, so its status isn't this page's to clear. */
private val AuthStatus.inFlight: Boolean
    get() = this is AuthStatus.Starting || this is AuthStatus.WaitingForBrowser || this is AuthStatus.Completing
