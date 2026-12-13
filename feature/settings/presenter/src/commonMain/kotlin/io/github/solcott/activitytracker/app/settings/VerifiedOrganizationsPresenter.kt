package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSearchPaging
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.clubs.VouchRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.OwnVouch
import io.github.solcott.activitytracker.lexicon.app.VouchScope
import io.github.solcott.activitytracker.lexicon.app.VouchStatus
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.flow.flow

/** How long typing must pause before Verified organizations searches: each answer judges every match against the scope. */
internal val VOUCH_SEARCH_DEBOUNCE = 500.milliseconds

@CircuitInject(VerifiedOrganizationsScreen::class, SessionScope::class)
@Composable
@Suppress("CyclomaticComplexMethod") // One branch per event; each hands off to the repository or the navigator.
fun VerifiedOrganizationsPresenter(
    screen: VerifiedOrganizationsScreen,
    navigator: Navigator,
    vouches: VouchRepository,
    clock: Clock,
): VerifiedOrganizationsState {
    val author = screen.club?.let(::Did)
    val reload = rememberReload()
    val list =
        rememberRetainedPaging(screen, reload.key, idOf = OwnVouch::subject) { cursor ->
            flow { emit(vouches.ownPage(author, cursor)) }
        }
    val scope: VouchScope? = list.state.meta
    val query = rememberTextFieldState()
    // Search only once the scope is known: with none, nothing may be verified.
    val text = query.text.toString().trim()
    val results =
        rememberSearchPaging(
            text,
            screen,
            idOf = { it.organization.did },
            enabled = text.isNotEmpty() && scope != null,
            debounce = VOUCH_SEARCH_DEBOUNCE,
        ) { _ ->
            vouches.searchPage(text, author)
        }
    var draft by rememberRetained { mutableStateOf<VouchDraft?>(null) }
    var revoking by rememberRetained { mutableStateOf<OwnVouch?>(null) }
    var error by rememberRetained { mutableStateOf<UiError?>(null) }
    val flights = rememberSingleFlight()
    val own = scope?.delegateKinds != null

    fun save(shown: VouchDraft) {
        flights.launchAction(WRITE, UiError.Kind.SaveVouch, { error = it }) {
            val mayVouch = shown.mayVouch.filter { it in shown.delegateKinds }
            vouches.vouch(
                subject = Did(shown.subject),
                handle = Handle(shown.handle),
                displayName = shown.name,
                kind = shown.kind,
                relation = shown.relation,
                mayVouch = mayVouch,
                author = author,
            )
            draft = null
            error = null
            // The AppView reads the record from the firehose a moment later; until it does, the list shows it as written.
            val written =
                OwnVouch(
                    subject = Did(shown.subject),
                    handle = Handle(shown.handle),
                    kind = shown.kind,
                    isClub = shown.isClub,
                    relation = shown.relation,
                    createdAt = clock.now(),
                    vouchedHandle = Handle(shown.handle),
                    vouchedName = shown.name,
                    vouchedKind = shown.kind,
                    status = VouchStatus.COUNTED,
                    displayName = shown.name,
                    mayVouch = mayVouch.ifEmpty { null },
                )
            list.update { items -> listOf(written) + items.filterNot { it.subject == written.subject } }
        }
    }

    return VerifiedOrganizationsState(
        vouches = list.state,
        query = query,
        results = results.state,
        draft = draft,
        revoking = revoking,
        saving = flights.isRunning(WRITE),
        error = error,
    ) { event ->
        when (event) {
            VerifiedOrganizationsEvent.Back -> navigator.pop()
            VerifiedOrganizationsEvent.LoadMore -> list.loadMore()
            VerifiedOrganizationsEvent.Retry -> list.retry()
            VerifiedOrganizationsEvent.RetrySearch -> results.retry()
            is VerifiedOrganizationsEvent.Pick -> if (event.found.allowed) draft = VouchDraft.of(event.found, scope, own)
            is VerifiedOrganizationsEvent.VerifyAgain -> draft = VouchDraft.again(event.vouch, scope, own)
            is VerifiedOrganizationsEvent.SetRelation -> draft = draft?.copy(relation = event.relation)
            is VerifiedOrganizationsEvent.SetMayVouch -> draft = draft?.let { shown ->
                    val kinds = if (event.on) shown.mayVouch + event.kind else shown.mayVouch - event.kind
                    shown.copy(mayVouch = kinds.filter { it in shown.delegateKinds }.toImmutableSet())
                }
            VerifiedOrganizationsEvent.Confirm -> draft?.let(::save)
            VerifiedOrganizationsEvent.CancelDraft -> if (!flights.isRunning(WRITE)) draft = null
            is VerifiedOrganizationsEvent.AskRevoke -> revoking = event.vouch
            VerifiedOrganizationsEvent.CancelRevoke -> revoking = null
            VerifiedOrganizationsEvent.Revoke -> {
                val shown = revoking ?: return@VerifiedOrganizationsState
                flights.launchAction(WRITE, UiError.Kind.RevokeVouch, { error = it }) {
                    vouches.revoke(shown.subject, author)
                    revoking = null
                    error = null
                    list.update { items -> items.filterNot { it.subject == shown.subject } }
                }
            }
            is VerifiedOrganizationsEvent.Open -> navigator.goTo(if (event.isClub) ClubScreen(event.did) else ProfileScreen(event.did))
            VerifiedOrganizationsEvent.DismissError -> error = null
        }
    }
}

/** The one write at a time: a vouch or a revoke. */
private const val WRITE = "vouch-write"
