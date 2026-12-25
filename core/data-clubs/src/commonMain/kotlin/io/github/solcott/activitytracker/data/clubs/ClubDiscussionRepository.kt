package io.github.solcott.activitytracker.data.clubs

import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.space.SpaceRead
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.AppSpaceScopes
import io.github.solcott.activitytracker.data.PENDING_CID
import io.github.solcott.activitytracker.data.activity.HeldPhotos
import io.github.solcott.activitytracker.data.activity.NewPhoto
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.clubDiscussionSpace
import io.github.solcott.activitytracker.data.activity.requireClubDiscussionsFor
import io.github.solcott.activitytracker.data.activity.storedAlt
import io.github.solcott.activitytracker.data.activity.undoingOnFailure
import io.github.solcott.activitytracker.data.activity.upload
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.ClubDiscussionSeenEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.toggleDelta
import io.github.solcott.activitytracker.data.isPendingCid
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.data.updateAt
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.AppViewErrors
import io.github.solcott.activitytracker.lexicon.app.ClubPinKind
import io.github.solcott.activitytracker.lexicon.app.ClubPinRecord
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbed
import io.github.solcott.activitytracker.lexicon.app.ClubThreadRecord
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.ClubThreadViewerState
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.GetThread
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.askedOf
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.publishedText
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.github.solcott.activitytracker.lexicon.keepingUnknown
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pageOf
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonObject

/** A photo for a new thread: picked and re-encoded on the device without its metadata, and its alt text. */
data class ThreadPhoto(val photo: NewPhoto, val alt: String? = null)

/** What this session changed in one club's discussions, laid over the AppView's reads until it catches up. */
data class ClubDiscussionChanges(
    /** Threads the athlete posted, newest last, until the AppView lists them. */
    val posted: List<ClubThreadView> = emptyList(),
    /** Thread URIs the athlete deleted. */
    val deleted: Set<String> = emptySet(),
    /** Pins set ([ClubPinKind]) or taken off (null) as the club, by thread URI. */
    val pins: Map<String, String?> = emptyMap(),
)

/**
 * A club's discussions (clubs/club-discussions):
 * - reads from the AppView: a page of threads ([threadsPage]) and one thread ([thread]), with this session's changes laid over them;
 * - as the athlete, into their own copy of the club's discussion space through the outbox: posting ([postThread]) and deleting
 *   ([deleteThread]) their threads, refused up front when the session's `space:` scope doesn't cover it. Comments and likes on threads go
 *   through `ActivityRepository` with the thread as their subject;
 * - as the club, through the athlete's session as it ([GroupSessions]): pinning ([pin]) and unpinning ([unpin]) threads;
 * - on this device only: when Discussions were last opened ([markOpened]) and how many threads have moved since ([unreadCount]).
 */
@SingleIn(SessionScope::class)
@Inject
@Suppress("LongParameterList", "TooManyFunctions") // Injected collaborators; the reads, the writes as the athlete and as the club.
class ClubDiscussionRepository(
    private val clients: SessionClients,
    private val sessions: GroupSessions,
    private val writer: OutboxWriter,
    private val outbox: OutboxProcessor,
    private val feed: FeedRepository,
    private val db: AppDatabase,
    private val clock: Clock,
) {
    private val held: HeldPhotos = feed.heldPhotos
    private val mutex = Mutex()

    /** This session's changes, by club DID. */
    val changes: StateFlow<Map<String, ClubDiscussionChanges>>
        field = MutableStateFlow(emptyMap())

    /** Whether the session may write threads, comments and likes into clubs' discussion spaces; else New thread asks to sign in again. */
    val canWrite: Boolean
        get() = clients.canWriteToClubDiscussions(Nsid.CLUB_THREAD)

    /**
     * Whether [club] has a discussion space (turned on): one the athlete may not read still exists. Its owners and admins are offered "Turn
     * on discussions" when it hasn't ([ClubRepository.turnOnDiscussions]).
     */
    suspend fun hasDiscussions(club: Did): Boolean = clients.spaces.exists(clubDiscussionSpace(club)) !is SpaceRead.NotFound

    /**
     * A page of [club]'s threads after [cursor] (the first when null), as `club.getThreads` lists them: pinned first, then by last
     * activity. The first page starts with the athlete's threads the AppView hasn't listed yet; deleted ones are left out, and pins and
     * likes changed this session are shown as changed. Reply counts are as served: a screen moves them by its own comment moves.
     */
    suspend fun threadsPage(club: Did, cursor: String?): Outcome<Page<ClubThreadView, Unit>> = outcomeOf {
        val page = clients.appView.query(GetThreads.method, GetThreads.Params(club, cursor = cursor))
        // A posted thread the AppView lists, on any page, is no longer shown as posted, so it can't show twice.
        val listed = page.threads.mapTo(HashSet()) { it.uri }
        changeClub(club) { c -> if (c.posted.none { it.uri in listed }) c else c.copy(posted = c.posted.filterNot { it.uri in listed }) }
        pageOf(applyTo(club, page.threads, first = cursor == null), page.cursor)
    }

    /** [thread] as a stream: loading, then the thread or why it couldn't be read. */
    fun threadOutcome(uri: AtUri): Flow<Outcome<ClubThreadView>> = outcomeFlow { thread(uri) }

    /**
     * The thread [uri] with its whole text, with this session's changes laid over it, and the viewer's comment changes moved into its reply
     * count as an activity's are. One the athlete posted that the AppView hasn't indexed yet is shown as posted; one they deleted, or one
     * the AppView refuses, is `NotFound`.
     */
    suspend fun thread(uri: AtUri): ClubThreadView {
        val pending = changes.value.values.firstNotNullOfOrNull { c -> c.posted.firstOrNull { it.uri == uri } }
        if (changes.value.values.any { uri.value in it.deleted }) throw notFound()
        return feed.withCommentCount(
            uri,
            read = {
                val served =
                    try {
                        clients.appView.query(GetThread.method, GetThread.Params(uri)).thread
                    } catch (e: XrpcException) {
                        if (e.error != AppViewErrors.NOT_FOUND || pending == null) throw e
                        pending
                    }
                applyTo(served.club, listOf(served), first = false).single()
            },
            count = ClubThreadView::replyCount,
            withCount = { view, count -> view.copy(replyCount = count) },
            cache = {},
        )
    }

    /**
     * Posts a thread in [club] (clubs/club-discussions "A thread is a member's record in the discussion space") into the athlete's copy of
     * its discussion space, never their repo, through the outbox, and shows it at the top of [threadsPage] at once. [title] is trimmed and
     * must be 1 to [ClubThreadRecord.MAX_TITLE_GRAPHEMES] graphemes, [text] at most [ClubThreadRecord.MAX_TEXT_GRAPHEMES], and [photos] at
     * most [ClubThreadRecord.MAX_IMAGES]; anything over is refused, not cut. A session whose scope doesn't cover the space is refused
     * before anything is uploaded or queued (`ScopeMissingError`), so what was typed stays with the caller. Photos upload first, so a
     * thread with photos needs a connection. The mentions in [text] are its [facets] (feed/mentions). Returns its URI.
     */
    @Suppress("LongParameterList") // What a thread holds.
    suspend fun postThread(
        club: Did,
        title: String,
        text: String?,
        photos: List<ThreadPhoto>,
        embed: ClubThreadEmbed?,
        facets: List<RichTextFacet>? = null,
    ): AtUri {
        val trimmedTitle = title.trim()
        val trimmedText = text?.trim()?.ifEmpty { null }
        require(trimmedTitle.isNotEmpty()) { "A thread needs a title" }
        require(graphemeCount(trimmedTitle) <= ClubThreadRecord.MAX_TITLE_GRAPHEMES) { "The title is too long" }
        require(trimmedText == null || graphemeCount(trimmedText) <= ClubThreadRecord.MAX_TEXT_GRAPHEMES) { "The text is too long" }
        require(photos.size <= ClubThreadRecord.MAX_IMAGES) { "At most ${ClubThreadRecord.MAX_IMAGES} photos" }
        clients.requireClubDiscussionsFor(Nsid.CLUB_THREAD)
        val written = publishedText(text, facets, ClubThreadRecord.MAX_TEXT_GRAPHEMES)
        val images = photos.map { (photo, alt) ->
            clients.upload(photo, held).copy(alt = storedAlt(alt ?: photo.alt))
        }
        val rkey = Tid.next(clock)
        val uri = AtUri.of(clients.did, Nsid.CLUB_THREAD, rkey)
        val now = clock.now()
        val record =
            ClubThreadRecord(
                trimmedTitle,
                createdAt = now,
                text = written?.text,
                facets = written?.facets,
                images = images.ifEmpty { null },
                embed = embed,
            )
        val view =
            ClubThreadView(
                uri = uri,
                cid = Cid(PENDING_CID),
                club = club,
                author = ProfileViewBasic(did = clients.did, handle = clients.handle),
                title = trimmedTitle,
                createdAt = now,
                indexedAt = now,
                lastActivity = now,
                text = written?.text,
                facets = written?.facets,
                images =
                    images
                        .map { ActivityMediaView.Image(HeldPhotos.url(it.image.ref.link), alt = it.alt, aspectRatio = it.aspectRatio) }
                        .ifEmpty { null },
            )
        write(club, { it.copy(posted = it.posted + view) }) {
            writer.put(Nsid.CLUB_THREAD, rkey, ClubThreadRecord.serializer(), record, space = clubDiscussionSpace(club))
        }
        return uri
    }

    /**
     * Whom and what an @ and [q] after it suggest in a new thread's text in [club] (feed/mentions): with a blank [q], those who run the
     * club. A comment on a thread asks as any other does ([FeedRepository.mentionSuggestions]). [q] is what the athlete is typing, so
     * nothing keeps or logs it.
     */
    suspend fun mentionSuggestions(club: Did, q: String): GetMentionSuggestions.Output =
        clients.appView.query(
            GetMentionSuggestions.method,
            GetMentionSuggestions.Params(q = GetMentionSuggestions.askedOf(q), club = club, clubText = "thread"),
        )

    /**
     * Deletes the athlete's own [thread] from their copy of its club's discussion space, through the outbox; it leaves [threadsPage] at
     * once, and the AppView stops serving its comments and likes. Someone else's is left alone (taking threads down is moderation's).
     */
    suspend fun deleteThread(thread: ClubThreadView) {
        if (thread.author.did != clients.did) return
        clients.requireClubDiscussionsFor(Nsid.CLUB_THREAD)
        val rkey = requireNotNull(thread.uri.rkey)
        write(
            thread.club,
            { it.copy(deleted = it.deleted + thread.uri.value, posted = it.posted.filterNot { p -> p.uri == thread.uri }) },
        ) {
            writer.delete(Nsid.CLUB_THREAD, rkey, clubDiscussionSpace(thread.club))
        }
    }

    /**
     * Whether the athlete's session as [club] may pin threads there: they hold one, and it was granted with the widened club scope.
     * Without, the thread's menu asks them to sign in as the club again.
     */
    suspend fun canPin(club: Did): Boolean =
        sessions.scope(club)?.let { AppSpaceScopes.canWrite(it, Nsid.SPACE_CLUB_DISCUSSION, Nsid.CLUB_PIN) } ?: false

    /**
     * Pins [thread] in [club] as [kind] ([ClubPinKind]), or changes its kind: a `club.pin` written as the club, through the athlete's
     * session as it, into the club's copy of its discussion space, after which the club's older pins of the thread go, so one stands. A
     * session granted before discussions is refused first ([ClubDiscussionScopeMissingException]). Direct, not queued: a failure shows.
     */
    suspend fun pin(club: Did, thread: StrongRef, kind: String) {
        require(!isPendingCid(thread.cid.value)) { "A thread the AppView hasn't listed yet can't be pinned" }
        requirePinScope(club)
        val older = pinsOf(club, thread.uri)
        val rkey = Tid.next(clock)
        // A new kind is a new pin, which keeps the fields the newest older one holds that this version doesn't know (data/outbox).
        val built = ClubPinRecord(thread, kind = ClubPinKind.of(kind), createdAt = clock.now())
        val kept = AtJson.keepingUnknown(ClubPinRecord.serializer(), built, older.maxByOrNull { it.key }?.value)
        val record = AtJson.encodeToJsonElement(ClubPinRecord.serializer(), kept)
        sessions.asClub(club) { it.putRecord(clubDiscussionSpace(club), Nsid.CLUB_PIN, rkey, record) }
        older.keys.forEach { old -> sessions.asClub(club) { it.deleteRecord(clubDiscussionSpace(club), Nsid.CLUB_PIN, old) } }
        changeClub(club) { c -> c.copy(pins = c.pins + (thread.uri.value to ClubPinKind.of(kind))) }
    }

    /** Unpins [thread] in [club]: every `club.pin` of it the club holds goes, through the athlete's session as the club. */
    suspend fun unpin(club: Did, thread: AtUri) {
        requirePinScope(club)
        pinsOf(club, thread).keys.forEach { old ->
            sessions.asClub(club) { it.deleteRecord(clubDiscussionSpace(club), Nsid.CLUB_PIN, old) }
        }
        changeClub(club) { c -> c.copy(pins = c.pins + (thread.value to null)) }
    }

    /** When the athlete last opened [club]'s Discussions on this device; null when they never have. */
    fun lastOpened(club: Did): Flow<Instant?> =
        db.clubDiscussionSeen().observe(clients.did.value, club.value).map { it?.let(Instant::fromEpochMilliseconds) }

    /** Records that the athlete opened [club]'s Discussions now, which clears its unread count. */
    suspend fun markOpened(club: Did) {
        db.clubDiscussionSeen().put(ClubDiscussionSeenEntity(clients.did.value, club.value, clock.now().toEpochMilliseconds()))
    }

    /**
     * How many of [threads] (the first page) have had activity since the athlete last opened [club]'s Discussions on this device: all of
     * them when they never have. The athlete's own threads not listed by the AppView yet aren't counted.
     */
    suspend fun unreadCount(club: Did, threads: List<ClubThreadView>): Int {
        val since = db.clubDiscussionSeen().get(clients.did.value, club.value)?.let(Instant::fromEpochMilliseconds)
        return threads.count { isNew(it, since) }
    }

    /** Whether [thread] has had activity since [lastOpened] (never opened: null), so its row is marked new. */
    fun isNew(thread: ClubThreadView, lastOpened: Instant?): Boolean =
        !thread.isPending && (lastOpened == null || thread.lastActivity > lastOpened)

    /** [threads] of [club] with this session's changes: on the [first] page its unlisted posts first, then deletes, pins and likes. */
    private fun applyTo(club: Did, threads: List<ClubThreadView>, first: Boolean): List<ClubThreadView> {
        val change = changes.value[club.value]
        val likes = feed.likeOverrides.value
        val pending =
            if (first && change != null)
                change.posted.filterNot { p -> threads.any { it.uri == p.uri } }.sortedByDescending { it.indexedAt }
            else emptyList()
        return (pending + threads)
            .filterNot { change != null && it.uri.value in change.deleted }
            .map { thread ->
                val pinned = if (change != null && thread.uri.value in change.pins) change.pins[thread.uri.value] else thread.pin
                thread.copy(pin = pinned).withLikeOverrides(likes)
            }
    }

    /**
     * The rkeys of the club's own pins of [thread], read as the athlete with a member's credential: owners and admins read the space by
     * their role, while the club session's grant (read, not `read_self`) reads nothing without one, and the host refuses it ("missing space
     * credential"). A club without the space has none; one that refuses the athlete fails the pin rather than leaving older pins.
     */
    /** [club]'s pins of [thread], each record by its rkey. */
    private suspend fun pinsOf(club: Did, thread: AtUri): Map<String, JsonObject> {
        val records =
            when (val read = clients.spaces.listAllRecords(clubDiscussionSpace(club), club, Nsid.CLUB_PIN, PIN_PAGE)) {
                is SpaceRead.Found -> read.value
                SpaceRead.NotFound -> emptyList()
                SpaceRead.NoAccess -> throw XrpcException(FORBIDDEN, NOT_AUTHORIZED, "$club's discussions refused the athlete")
            }
        return records
            .mapNotNull { record -> record.value?.let { record.rkey to it } }
            .filter { (_, value) -> AtJson.decodeOrNull(ClubPinRecord.serializer(), value)?.subject?.uri == thread }
            .toMap()
    }

    private suspend fun requirePinScope(club: Did) {
        if (!canPin(club)) throw ClubDiscussionScopeMissingException(club)
    }

    /** Forgets that this session posted or deleted the athlete's [thread], since that refused write was discarded. */
    suspend fun discarded(thread: AtUri) {
        mutex.withLock {
            changes.update { all ->
                all.mapValues { (_, change) ->
                    change.copy(posted = change.posted.filterNot { it.uri == thread }, deleted = change.deleted - thread.value)
                }
            }
        }
    }

    private suspend fun write(club: Did, change: (ClubDiscussionChanges) -> ClubDiscussionChanges, queue: suspend () -> Unit) {
        mutex.withLock {
            val previous = changes.value[club.value]
            changes.updateAt(club.value, ClubDiscussionChanges(), change)
            // Only this club's changes go back: every change is made under the lock, so none of its own came meanwhile.
            undoingOnFailure({ changes.update { if (previous == null) it - club.value else it + (club.value to previous) } }) { queue() }
        }
        outbox.drain()
    }

    /** Changes [club]'s session changes by [change], under the lock [write] holds while it may undo one. */
    private suspend fun changeClub(club: Did, change: (ClubDiscussionChanges) -> ClubDiscussionChanges) {
        mutex.withLock { changes.updateAt(club.value, ClubDiscussionChanges(), change) }
    }

    private fun notFound() = XrpcException(NOT_FOUND_STATUS, AppViewErrors.NOT_FOUND, "Thread not found")

    private companion object {
        const val PIN_PAGE = 100
        const val NOT_FOUND_STATUS = 400
        const val FORBIDDEN = 403
        const val NOT_AUTHORIZED = "NotAuthorized"
    }
}

/**
 * Whether this is a thread the athlete posted that the AppView hasn't listed yet ([ClubDiscussionRepository.postThread]): its CID isn't
 * known, so nothing may name it with a strong ref until it is.
 */
val ClubThreadView.isPending: Boolean
    get() = isPendingCid(cid.value)

/** [ClubThreadView] with the viewer's like toggled this session, its count moved by the difference from what the view reported. */
fun ClubThreadView.withLikeOverrides(overrides: Map<String, AtUri?>): ClubThreadView {
    if (uri.value !in overrides) return this
    val mine = overrides[uri.value]
    val delta = toggleDelta(mine, reported = viewer?.like != null)
    return copy(likeCount = (likeCount + delta).coerceAtLeast(0), viewer = (viewer ?: ClubThreadViewerState()).copy(like = mine))
}
