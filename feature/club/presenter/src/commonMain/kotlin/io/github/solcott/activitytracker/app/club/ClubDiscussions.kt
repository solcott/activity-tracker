package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.PhotoDescriber
import io.github.solcott.activitytracker.app.edit.PhotoReminder
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.edit.toNewPhoto
import io.github.solcott.activitytracker.app.mentions.rememberMentionComposer
import io.github.solcott.activitytracker.app.mentions.stateInClub
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.clubs.ClubDiscussionRepository
import io.github.solcott.activitytracker.data.clubs.ClubDiscussionScopeMissingException
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ThreadPhoto
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubThreadRecord
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.github.solcott.activitytracker.textfield.clearText
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.uistate.OnKeyChange
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The club page's Discussions as the presenter fills [ClubState] with them, and its handler for their events. */
@Suppress("LongParameterList") // What the club page's Discussions show, and the presenter's handler.
internal class ClubDiscussions(
    val threads: PagedState<ClubThreadView, Unit>,
    val discussionsOn: Boolean?,
    val canWrite: Boolean,
    val unread: Int,
    val newThreads: ImmutableList<String>,
    val turningOn: Boolean,
    val turnOnNeedsClubSignIn: Boolean,
    val signingInAsClub: Boolean,
    val compose: ClubThreadDraft?,
    /** Handles a Discussions event; false for any other. */
    val on: (ClubEvent) -> Boolean,
)

/**
 * The club page's Discussions (clubs/club-discussions): whether the club has them, its threads (pinned first, then by last activity, loaded
 * whenever the viewer may read them, so the control counts what's new on any tab), the unread count and new marks of this device, Turn on
 * discussions for owners and admins (signing in as the club again first when their session predates discussions), and the New thread sheet.
 * [club] is null until the club loads or while the viewer may not read its discussions, [clubName] what it's called; [shown] while
 * Discussions is the tab.
 */
@Composable
@Suppress("LongParameterList", "LongMethod", "CyclomaticComplexMethod") // The repositories it reads and writes through; one event each.
internal fun rememberClubDiscussions(
    pagingKey: Any,
    club: Did?,
    clubName: String,
    shown: Boolean,
    reloadKey: Int,
    navigator: Navigator,
    discussions: ClubDiscussionRepository,
    clubs: ClubRepository,
    signIn: ClubSignIn,
    embedSources: ClubThreadEmbedSources,
    auth: AuthRepository,
    clock: Clock,
    flights: SingleFlight,
    reminder: PhotoReminder = PhotoReminder.Off,
    onError: (UiError?) -> Unit,
): ClubDiscussions {
    // Turn on discussions, as the club; a session as it from before discussions signs in as it again, then turns them on.
    val toggle =
        rememberClubSpaceToggle(
            club,
            reloadKey,
            flights,
            TurnOn,
            UiError.Kind.TurnOnDiscussions,
            has = discussions::hasDiscussions,
            turnOn = clubs::turnOnDiscussions,
            isScopeMissing = { it is ClubDiscussionScopeMissingException },
            onError = onError,
        )
    val on = toggle.on
    val changes by discussions.changes.collectAsState()
    val clubChanges = club?.let { changes[it.value] }
    // Until the club is known to have discussions, the list shows that being read, or why it couldn't be.
    val listed = club?.takeIf { on != false }
    val threads =
        rememberRetainedPaging(
            pagingKey,
            listed,
            on,
            toggle.failure,
            reloadKey,
            clubChanges,
            idOf = { thread: ClubThreadView -> thread.uri.value },
            onKeyChange = OnKeyChange.KeepItems,
            enabled = listed != null,
        ) { cursor ->
            listed?.let { toggle.page { discussions.threadsPage(it, cursor) } } ?: emptyFlow()
        }

    // When Discussions were last opened on this device; Seen(null) when never, null until read.
    val seen by remember(club) { club?.let { did -> discussions.lastOpened(did).map(::Seen) } ?: emptyFlow() }.collectAsState(null)
    // The visit before this one, which the rows' new marks count from; taken when Discussions opens and dropped when it closes.
    var marksSince by rememberRetained(club) { mutableStateOf<Seen?>(null) }
    SideEffect(shown, club, seen != null) {
        val did = club ?: return@SideEffect
        val last = seen ?: return@SideEffect
        if (!shown) {
            marksSince = null
            return@SideEffect
        }
        if (marksSince == null) marksSince = last
        // A flight, which leaving Discussions at once can't cancel before the write lands (as restarting an effect did).
        flights.launch(MarkOpened) { runSuspendCatching { discussions.markOpened(did) } }
    }
    val items = threads.state.items
    val unread = if (shown) 0 else seen?.let { last -> items.count { discussions.isNew(it, last.at) } } ?: 0
    val newThreads =
        marksSince?.takeIf { shown }?.let { since -> items.filter { discussions.isNew(it, since.at) }.map { it.uri.value } }.orEmpty()

    val signInFlow =
        rememberClubSignInFlow(club, signIn, flights, onSignedIn = { if (toggle.needsClubSignIn) toggle.turnOn() }, onError = onError)

    // The New thread sheet: open while composing, its fields kept through a refused post.
    var composing by rememberRetained { mutableStateOf(false) }
    val title = rememberTextFieldState()
    val text = rememberTextFieldState()
    val mentions =
        rememberMentionComposer(text) { q ->
            club?.let { discussions.mentionSuggestions(it, q) } ?: GetMentionSuggestions.Output(emptyList(), places = emptyList())
        }
    var photos by rememberRetained { mutableStateOf<ImmutableList<PickedPhoto>>(persistentListOf()) }
    val describer = remember {
        PhotoDescriber({ photos.map { it.alt } }) { index, alt ->
            photos = photos.mapIndexed { i, p -> if (i == index) p.copy(alt = alt) else p }.toImmutableList()
        }
    }
    // What it can share, by kind, each filled as it loads (embedSources): a kind that fails or has nothing is left out.
    var activityChoices by rememberRetained { mutableStateOf<List<ClubThreadEmbedChoice>>(emptyList()) }
    var segmentChoices by rememberRetained { mutableStateOf<List<ClubThreadEmbedChoice>>(emptyList()) }
    var diveSiteChoices by rememberRetained { mutableStateOf<List<ClubThreadEmbedChoice>>(emptyList()) }
    val embedChoices =
        remember(activityChoices, segmentChoices, diveSiteChoices) {
            (activityChoices + segmentChoices + diveSiteChoices).toImmutableList()
        }
    var embed by rememberRetained { mutableStateOf<ClubThreadEmbedChoice?>(null) }
    var draftError by rememberRetained { mutableStateOf<UiError?>(null) }
    LaunchedEffect(composing) {
        if (!composing) return@LaunchedEffect
        launch { runSuspendCatching { embedSources.segments() }.onSuccess { segmentChoices = it } }
        val activities = runSuspendCatching { embedSources.activities(clock.now()) }.getOrNull() ?: return@LaunchedEffect
        activityChoices = activities
        runSuspendCatching { embedSources.diveSites(activities.map { it.activity }) }.onSuccess { diveSiteChoices = it }
    }

    fun closeDraft() {
        composing = false
        title.clearText()
        text.clearText()
        photos = persistentListOf()
        embed = null
        draftError = null
    }

    fun post() {
        val did = club ?: return
        draftError = null
        val written = mentions.savedOver(null)
        flights.launch(Post) {
            runSuspendCatching {
                discussions.postThread(
                    did,
                    title.text.toString(),
                    written.text,
                    photos.map { ThreadPhoto(it.toNewPhoto()) },
                    embed?.toEmbed(),
                    written.facets,
                )
            }
                .onSuccess { closeDraft() }
                .onFailure { draftError = uiErrorOf(UiError.Kind.PostClubThread, it) }
        }
    }

    val titleLength = graphemeCount(title.text.toString().trim())
    val textLength = graphemeCount(text.text.toString().trim())
    val draft =
        if (!composing) {
            null
        } else {
            ClubThreadDraft(
                title = title,
                text = text,
                titleLength = titleLength,
                textLength = textLength,
                photos = photos,
                descriptions = describer.state(reminder),
                embedChoices = embedChoices,
                embed = embed,
                mentions = mentions.stateInClub(clubName),
                posting = flights.isRunning(Post),
                error = draftError,
            ) { event ->
                when (event) {
                    is ClubThreadDraftEvent.PhotosPicked ->
                        photos = (photos + event.photos).take(ClubThreadRecord.MAX_IMAGES).toImmutableList()
                    is ClubThreadDraftEvent.RemovePhoto ->
                        photos = photos.filterIndexed { index, _ -> index != event.index }.toImmutableList()
                    is ClubThreadDraftEvent.ChooseEmbed -> embed = event.uri?.let { uri -> embedChoices.firstOrNull { it.key == uri } }
                    ClubThreadDraftEvent.Post -> post()
                    ClubThreadDraftEvent.Cancel -> if (!flights.isRunning(Post)) closeDraft()
                    ClubThreadDraftEvent.SignInAgain -> flights.launch(ClubThreadDraftEvent.SignInAgain) { auth.signInAgain() }
                }
            }
        }

    return ClubDiscussions(
        threads = threads.state,
        discussionsOn = on,
        canWrite = discussions.canWrite,
        unread = unread,
        newThreads = newThreads.toImmutableList(),
        turningOn = toggle.turningOn,
        turnOnNeedsClubSignIn = toggle.needsClubSignIn,
        signingInAsClub = signInFlow.signingIn,
        compose = draft,
    ) { event ->
        when (event) {
            ClubEvent.LoadMoreThreads -> threads.loadMore()
            ClubEvent.RetryThreads -> if (toggle.failure != null) toggle.retry() else threads.retry()
            is ClubEvent.OpenThread -> club?.let { navigator.goTo(ClubThreadScreen(it.value, event.uri)) }
            ClubEvent.NewThread -> {
                composing = true
                // A session from before discussions can't post: the sheet says so over its fields, with Sign in again.
                draftError = if (discussions.canWrite) null else UiError(UiError.Kind.SignInAgain)
            }
            ClubEvent.TurnOnDiscussions -> toggle.turnOn()
            ClubEvent.SignInAsClub -> signInFlow.start()
            else -> return@ClubDiscussions false
        }
        true
    }
}

/** When Discussions were last opened on this device, [at] null for never. */
private class Seen(val at: Instant?)

/** Recording that Discussions were opened on this device. */
private object MarkOpened

/** Turning discussions on, in flight. */
private object TurnOn

/** A thread posting, in flight. */
private object Post
