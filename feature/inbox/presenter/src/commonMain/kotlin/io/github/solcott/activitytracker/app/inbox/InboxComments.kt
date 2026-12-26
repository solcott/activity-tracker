package io.github.solcott.activitytracker.app.inbox

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.referentialEqualityPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.screen.Screen
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.club.ClubTab
import io.github.solcott.activitytracker.app.club.ClubThreadScreen
import io.github.solcott.activitytracker.app.comments.CommentsScreen
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.post.PostPageScreen
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.segment.SiteReportsScreen
import io.github.solcott.activitytracker.app.segment.TrailReportsScreen
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.inbox.InboxCount
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import io.github.solcott.activitytracker.data.inbox.InboxHead
import io.github.solcott.activitytracker.data.inbox.InboxRepository
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventUpdate
import io.github.solcott.activitytracker.lexicon.app.NotificationItem
import io.github.solcott.activitytracker.lexicon.app.NotificationSubject
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.PagedState
import io.github.solcott.uistate.circuit.Paging
import io.github.solcott.uistate.circuit.rememberRetainedPaging
import io.github.solcott.uistate.hasAnswer
import io.github.solcott.uistate.updated
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flow

/** What the Inbox's Latest and Your clubs list, as the page shows them. */
@Suppress("LongParameterList") // What the two sections show, and how the presenter acts on them.
internal class InboxComments(
    /** Each item new as it was when the page opened. */
    val listed: PagedState<NotificationItem, InboxHead>,
    val clubs: InboxClubs,
    val new: Int,
    val moreNew: Boolean,
    val mayList: Boolean,
    val needsSignIn: Boolean,
    private val paging: Paging<NotificationItem, InboxHead>,
    private val onOpenClub: (Did) -> Unit,
) {
    /** The athlete opened a club that approved them, so its card goes. */
    fun openedClub(did: Did) = onOpenClub(did)

    fun loadMore() = paging.loadMore()

    fun retry() = paging.retry()

    fun refresh() = paging.refresh()
}

/** What the page opened with: how far the athlete had read, and how many were new. */
private data class Opened(val seenAt: Instant, val counted: InboxCounts)

/**
 * Latest (graph/inbox-updates, graph/inbox-reactions), a page at a time. Once the list has loaded, everything up to its newest is seen,
 * here and on the athlete's other devices. What was new as the page opened stays marked while they're on it, through opening one and coming
 * back: later pages and refreshes are asked for after the list was seen, so each item is judged by how far the athlete had read before.
 *
 * What the athlete's clubs tell them (clubs/club-updates) comes with the first page, and is seen and marked with it. A club they opened
 * goes at once, and is back when they return without having joined it. One they joined or left stays away for the session: the AppView may
 * list it until it has read that they did.
 */
@Composable
internal fun rememberInboxComments(count: InboxCount, inbox: InboxRepository, clubs: ClubRepository): InboxComments {
    val paging = rememberRetainedPaging(Unit, idOf = InboxTexts::id) { cursor -> flow { emit(inbox.page(cursor)) } }
    val mayList by inbox.mayList.collectAsState()
    var opened by rememberRetained { mutableStateOf<Opened?>(null) }
    var seenTo by rememberRetained { mutableStateOf<Instant?>(null) }
    var openedClubs by rememberRetained { mutableStateOf(emptySet<Did>()) }
    var countedClubs by rememberRetained { mutableStateOf<InboxHead?>(null, referentialEqualityPolicy()) }
    val loaded = paging.state
    val updates = loaded.meta?.clubs?.updates.orEmpty()
    val membershipsHere by clubs.membershipsHere.collectAsState()
    val waiting = loaded.meta?.clubs?.approved.orEmpty().filterNot { it.did in membershipsHere }
    val approved = waiting.filterNot { it.did in openedClubs }
    // Once each time the page is shown: the club's page they went to finishes joining, unless it failed or they left it too soon.
    SideEffect(Unit) {
        if (waiting.any { it.did in openedClubs }) count.approvedClubsWaitAgain(waiting.size)
        openedClubs = emptySet()
    }
    LaunchedEffect(loaded.items, loaded.meta, loaded.refresh) {
        if (!loaded.hasAnswer || loaded.refresh !is LoadStatus.Idle) return@LaunchedEffect
        val head = loaded.meta
        val readTo = head?.seenAt ?: return@LaunchedEffect
        // Once for each load: coming back shows an earlier one, and more clubs may have been counted since.
        if (countedClubs !== head) {
            count.approvedClubs(approved.size)
            countedClubs = head
        }
        // Before the count is told, which then holds nothing new.
        if (opened == null) opened = Opened(readTo, count.counts.value)
        val newest = (loaded.items.map { it.at } + updates.map { it.at }).maxOrNull()
        // Coming back shows what was loaded before: something newer may have been counted since.
        if (newest == null || seenTo.let { it != null && it >= newest }) return@LaunchedEffect
        count.seen(loaded.items, updates)
        seenTo = newest
    }
    val readTo = opened?.seenAt ?: loaded.meta?.seenAt
    val listed = remember(loaded, readTo) { loaded.newSince(readTo) }
    val yourClubs = InboxClubs(approved.toImmutableList(), updates.newSince(readTo))
    val new = listed.newOnes(yourClubs, opened?.counted)
    return InboxComments(
        listed = listed,
        clubs = yourClubs,
        new = new.count,
        moreNew = new.more,
        mayList = mayList,
        needsSignIn = inbox.needsSignIn,
        paging = paging,
        onOpenClub = { did ->
            if (approved.any { it.did == did }) {
                openedClubs = openedClubs + did
                count.openedApprovedClub()
            }
        },
    )
}

/** The items, each new when it came after [readTo], or as served while that isn't known. */
private fun PagedState<NotificationItem, InboxHead>.newSince(readTo: Instant?): PagedState<NotificationItem, InboxHead> =
    if (readTo == null) this else updated(InboxTexts::id) { items -> items.map { it.copy(isNew = true.takeIf { _ -> it.at > readTo }) } }

/** These updates, each new when it came after [readTo], or as served while that isn't known. */
private fun List<ClubEventUpdate>.newSince(readTo: Instant?): ImmutableList<ClubEventUpdate> =
    (if (readTo == null) this else map { it.copy(isNew = true.takeIf { _ -> it.at > readTo }) }).toImmutableList()

private data class NewOnes(val count: Int, val more: Boolean)

/**
 * How many are new with the [clubs]' updates, likes and reposts left out: those marked, or, while all it has loaded are and there's more to
 * load, the count as the page opened ([counted]). There may be more than those once a refresh has brought more than that count knew of.
 */
private fun PagedState<NotificationItem, *>.newOnes(clubs: InboxClubs, counted: InboxCounts?): NewOnes {
    val marked = items.count { it.isNew == true && InboxTexts.callsForAttention(it) } + clubs.updates.count { it.isNew == true }
    val mayGoOn = counted != null && items.isNotEmpty() && items.all { it.isNew == true } && !endReached
    return when {
        !mayGoOn || counted.new == marked -> NewOnes(marked, more = mayGoOn && counted.moreNew)
        counted.new > marked -> NewOnes(counted.new, counted.moreNew)
        else -> NewOnes(marked, more = true)
    }
}

/**
 * What [item] is about: its comment where it was written, opened at it, the page its text is on, a report's list opened at that report, or
 * the page of what was liked, joined or followed. Null for a place this app doesn't know.
 */
internal fun screenOf(item: NotificationItem): Screen? {
    val comment = item.comment?.uri?.value ?: return pageOf(item.subject)
    return when (val on = item.subject) {
        is NotificationSubject.Activity -> CommentsScreen(on.uri.value, comment = comment)
        is NotificationSubject.Post -> CommentsScreen(on.uri.value, comment = comment)
        is NotificationSubject.Discussion -> ClubThreadScreen(on.club.value, on.uri.value, comment = comment)
        is NotificationSubject.Report,
        is NotificationSubject.Profile,
        is NotificationSubject.Club,
        is NotificationSubject.Unknown -> null
    }
}

/** The page a text on [subject] is shown whole on. */
private fun pageOf(subject: NotificationSubject): Screen? =
    when (subject) {
        is NotificationSubject.Activity -> ActivityDetailScreen(subject.uri.value)
        is NotificationSubject.Post -> PostPageScreen(subject.uri.value)
        is NotificationSubject.Profile -> ProfileScreen(subject.account.did.value)
        is NotificationSubject.Report ->
            if (subject.place.collection == Nsid.FEED_SEGMENT) {
                TrailReportsScreen(subject.place.value, subject.placeName, report = subject.uri.value)
            } else {
                SiteReportsScreen(subject.place.value, subject.placeName, report = subject.uri.value)
            }
        is NotificationSubject.Discussion -> ClubThreadScreen(subject.club.value, subject.uri.value)
        // A member's club page opens on Feed, and the words are on About.
        is NotificationSubject.Club -> ClubScreen(subject.club.value, ClubTab.About)
        is NotificationSubject.Unknown -> null
    }
