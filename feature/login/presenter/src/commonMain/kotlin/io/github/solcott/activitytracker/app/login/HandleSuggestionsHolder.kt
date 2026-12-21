package io.github.solcott.activitytracker.app.login

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.auth.BlueskyPublicAppView
import io.github.solcott.activitytracker.data.auth.BlueskySearchSetting
import io.github.solcott.activitytracker.data.auth.BlueskySuggestions
import io.github.solcott.activitytracker.data.auth.HandleCheck
import io.github.solcott.activitytracker.data.auth.KnownAccount
import io.github.solcott.activitytracker.data.auth.KnownAccounts
import io.github.solcott.activitytracker.data.feed.AnonymousAppView
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Where sign-in's suggestions come from, injected into the login presenter. */
@Inject
class HandleSuggestionSources(
    val known: KnownAccounts,
    val appView: AnonymousAppView,
    val bluesky: BlueskyPublicAppView,
    val setting: BlueskySearchSetting,
    val check: HandleCheck,
)

/**
 * The handle field's suggestions and its check on pause (auth/handle-typeahead, design D3 and D6), for the field [handle] that a notice
 * filled with [prefill]. [active] is false while sign-in runs. A Pick fills the field and calls [onPick] to sign in.
 */
@Stable
class HandleSuggestionsHolder
internal constructor(
    private val handle: TextFieldState,
    private val prefill: String,
    private val sources: HandleSuggestionSources,
    private val flights: SingleFlight,
) {
    internal var focused by mutableStateOf(false)
    internal var explaining by mutableStateOf(false)
    internal var blueskyOn by mutableStateOf(false)
    internal var accounts by mutableStateOf<List<KnownAccount>>(emptyList())

    /** The text a Pick put in the field: no suggestions or check for it. */
    internal var picked by mutableStateOf<String?>(null)

    /** Whether the athlete has changed what a notice filled in. */
    internal var edited by mutableStateOf(prefill.isEmpty())
    internal var remote by mutableStateOf(Remote())
    internal var missing by mutableStateOf(false)

    /** What the AppView and Bluesky last answered, for [query]. */
    internal data class Remote(
        val query: String = "",
        val appView: List<SuggestionAccount> = emptyList(),
        val bluesky: List<SuggestionAccount> = emptyList(),
        val loading: Boolean = false,
        val unavailable: Boolean = false,
    )

    internal data class SuggestionAccount(val did: String, val handle: String, val displayName: String?, val avatar: String?)

    private val typed: String
        get() = handle.text.toString().trim().removePrefix("@")

    /** The suggestions as the field shows them now. */
    fun suggestions(active: Boolean, onPick: (String) -> Unit): HandleSuggestions {
        val text = typed
        val query = text.lowercase()
        val device = deviceMatches(query)
        val deviceDids = device.mapTo(mutableSetOf()) { it.did }
        val searching = query.length >= MIN_QUERY
        val shownRemote = remote.takeIf { searching } ?: Remote()
        val appView = shownRemote.appView.filter { it.did !in deviceDids }.map { it.row(HandleSuggestion.Source.AppView) }.toImmutableList()
        val taken = deviceDids + appView.map { it.did }
        val bluesky = shownRemote.bluesky.filter { it.did !in taken }.map { it.row(HandleSuggestion.Source.Bluesky) }.toImmutableList()
        val offer = offerOf(searching)
        val empty = device.isEmpty() && appView.isEmpty() && bluesky.isEmpty()
        val status = statusOf(searching, shownRemote, query, empty)
        val anything = !empty || offer != BlueskyOffer.None || status != SuggestionStatus.Idle
        val shown = active && focused && edited && picked != text && anything
        return HandleSuggestions(shown, device, appView, bluesky, offer, status) { event -> onEvent(event, onPick) }
    }

    private fun offerOf(searching: Boolean): BlueskyOffer =
        when {
            !searching -> BlueskyOffer.None
            blueskyOn -> BlueskyOffer.On
            explaining -> BlueskyOffer.Explaining
            else -> BlueskyOffer.Offer
        }

    private fun statusOf(searching: Boolean, shown: Remote, query: String, empty: Boolean): SuggestionStatus =
        when {
            !searching -> SuggestionStatus.Idle
            shown.unavailable -> SuggestionStatus.Unavailable
            !empty -> SuggestionStatus.Idle
            shown.loading -> SuggestionStatus.Loading
            shown.query == query -> SuggestionStatus.NoMatches
            else -> SuggestionStatus.Idle
        }

    /** Whether the check found no account for what's typed. */
    val handleMissing: Boolean
        get() = missing

    private fun deviceMatches(query: String): ImmutableList<HandleSuggestion> {
        val rows = if (query.isEmpty()) accounts else accounts.filter { it.matches(query) }
        return rows
            .map { HandleSuggestion(it.did.value, it.handle.value, it.displayName, it.avatarUrl, HandleSuggestion.Source.Device) }
            .toImmutableList()
    }

    private fun KnownAccount.matches(query: String): Boolean =
        handle.value.startsWith(query) ||
            displayName.orEmpty().lowercase().let { name -> name.startsWith(query) || name.split(' ').any { it.startsWith(query) } }

    private fun SuggestionAccount.row(source: HandleSuggestion.Source) = HandleSuggestion(did, handle, displayName, avatar, source)

    private fun onEvent(event: HandleSuggestionsEvent, onPick: (String) -> Unit) {
        when (event) {
            is HandleSuggestionsEvent.Focus -> focused = event.focused
            is HandleSuggestionsEvent.Pick -> {
                picked = event.handle
                missing = false
                handle.setTextAndPlaceCursorAtEnd(event.handle)
                onPick(event.handle)
            }
            is HandleSuggestionsEvent.Forget -> flights.launch(event) { sources.known.forget(Did(event.did)) }
            HandleSuggestionsEvent.OfferBluesky -> explaining = true
            HandleSuggestionsEvent.NotNow -> explaining = false
            HandleSuggestionsEvent.SearchBluesky -> {
                explaining = false
                flights.launch(HandleSuggestionsEvent.SearchBluesky) { sources.setting.set(true) }
            }
            HandleSuggestionsEvent.TurnOffBluesky -> {
                remote = remote.copy(bluesky = emptyList())
                flights.launch(HandleSuggestionsEvent.TurnOffBluesky) { sources.setting.set(false) }
            }
        }
    }

    /** Queries the AppView and, while it's on, Bluesky for each pause in typing, newest first. */
    internal suspend fun runQueries() {
        snapshotFlow { typed.lowercase() to blueskyOn }
            .distinctUntilChanged()
            .collectLatest { (query, bluesky) ->
                if (query.length < MIN_QUERY || picked?.lowercase() == query) return@collectLatest
                delay(DEBOUNCE)
                query(query, bluesky)
            }
    }

    private suspend fun query(query: String, bluesky: Boolean) = coroutineScope {
        remote = remote.copy(loading = false, unavailable = false)
        val showLoading = launch {
            delay(LOADING_AFTER)
            remote = remote.copy(query = query, loading = true)
        }
        val fromAppView = async { runSuspendCatching { sources.appView.suggestActors(query) }.getOrNull() }
        val fromBluesky = async { if (bluesky) sources.bluesky.suggest(query) else BlueskySuggestions.Off }
        val app = fromAppView.await()
        val bsky = fromBluesky.await()
        showLoading.cancel()
        remote =
            Remote(
                query = query,
                appView = app?.map { SuggestionAccount(it.did.value, it.handle.value, it.displayName, it.avatar) } ?: remote.appView,
                bluesky =
                    when (bsky) {
                        is BlueskySuggestions.Found ->
                            bsky.actors.map { SuggestionAccount(it.did.value, it.handle.value, it.displayName, it.avatar) }
                        BlueskySuggestions.Off -> emptyList()
                        BlueskySuggestions.Unavailable -> remote.bluesky
                    },
                unavailable = app == null || bsky == BlueskySuggestions.Unavailable,
            )
    }

    /** Checks a full-looking handle once typing pauses; any edit clears what it found. */
    internal suspend fun runCheck() {
        snapshotFlow { handle.text.toString() }
            .map { it.trim() }
            .distinctUntilChanged()
            .collectLatest { text ->
                missing = false
                if (text != prefill) edited = true
                // A handle a notice filled in came from a session, and a picked one from a list: neither needs asking about.
                if (!edited || !HandleCheck.looksLikeHandle(text) || text == picked) return@collectLatest
                delay(CHECK_AFTER)
                missing = sources.check.check(text) == HandleCheck.Result.Missing
            }
    }

    companion object {
        const val MIN_QUERY = 2
        val DEBOUNCE = 250.milliseconds
        val LOADING_AFTER = 300.milliseconds
        val CHECK_AFTER = 600.milliseconds
    }
}

/** The holder for [handle]'s suggestions, following this device's accounts and its Bluesky choice. */
@Composable
fun rememberHandleSuggestions(handle: TextFieldState, prefill: String, sources: HandleSuggestionSources): HandleSuggestionsHolder {
    val flights = rememberSingleFlight()
    val holder = remember(handle) { HandleSuggestionsHolder(handle, prefill, sources, flights) }
    val accounts by sources.known.accounts.collectAsState(emptyList())
    val blueskyOn by sources.setting.enabled.collectAsState(false)
    holder.accounts = accounts
    holder.blueskyOn = blueskyOn
    LaunchedEffect(holder) { holder.runQueries() }
    LaunchedEffect(holder) { holder.runCheck() }
    return holder
}
