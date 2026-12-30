package io.github.solcott.activitytracker.data.feed

import co.touchlab.kermit.Logger
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.activity.ActivityViews
import io.github.solcott.activitytracker.data.activity.HeldPhotos
import io.github.solcott.activitytracker.data.activity.OwnActivity
import io.github.solcott.activitytracker.data.activity.pendingActivities
import io.github.solcott.activitytracker.data.cachedOutcomes
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.db.FeedItemEntity
import io.github.solcott.activitytracker.data.db.KeyValueEntity
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.feedstate.CachedLike
import io.github.solcott.activitytracker.data.feedstate.CommentCountMoves
import io.github.solcott.activitytracker.data.feedstate.FeedState
import io.github.solcott.activitytracker.data.feedstate.LocalBlocks
import io.github.solcott.activitytracker.data.feedstate.LocalComments
import io.github.solcott.activitytracker.data.feedstate.LocalDeletes
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.feedstate.LocalPosts
import io.github.solcott.activitytracker.data.feedstate.LocalQuotes
import io.github.solcott.activitytracker.data.feedstate.LocalReposts
import io.github.solcott.activitytracker.data.feedstate.LocalRewrites
import io.github.solcott.activitytracker.data.feedstate.LocalStreams
import io.github.solcott.activitytracker.data.feedstate.POST_KEY
import io.github.solcott.activitytracker.data.feedstate.REPOST_KEY
import io.github.solcott.activitytracker.data.feedstate.withQuoteOverrides
import io.github.solcott.activitytracker.data.feedstate.withToggles
import io.github.solcott.activitytracker.data.nullWhenNotFound
import io.github.solcott.activitytracker.data.outcomeFlow
import io.github.solcott.activitytracker.data.outcomeOf
import io.github.solcott.activitytracker.data.readPages
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.AppViewErrors
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivitiesByStart
import io.github.solcott.activitytracker.lexicon.app.GetAuthorPosts
import io.github.solcott.activitytracker.lexicon.app.GetClubFeed
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetImportBatch
import io.github.solcott.activitytracker.lexicon.app.GetLikes
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.GetPost
import io.github.solcott.activitytracker.lexicon.app.GetProfile
import io.github.solcott.activitytracker.lexicon.app.GetQuotes
import io.github.solcott.activitytracker.lexicon.app.GetReposts
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.ImportCardView
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.PostEmbedView
import io.github.solcott.activitytracker.lexicon.app.PostView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RepostedPostView
import io.github.solcott.activitytracker.lexicon.app.ThreadView
import io.github.solcott.activitytracker.lexicon.app.TimelineItem
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.activities
import io.github.solcott.activitytracker.lexicon.app.askedOf
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.github.solcott.activitytracker.lexicon.app.uriOrNull
import io.github.solcott.activitytracker.lexicon.app.visibilityOrPublic
import io.github.solcott.activitytracker.lexicon.decodeOrNull
import io.github.solcott.activitytracker.lexicon.formy.isSharedActivity
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import io.github.solcott.uistate.pageOf
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/** AppView reads, cached in Room so feeds render offline and instantly on launch. */
@SingleIn(SessionScope::class)
@Inject
@ContributesBinding(SessionScope::class)
@Suppress("TooManyFunctions") // Every read of the feed, with the athlete's own changes laid over it.
class FeedRepository(
    private val db: AppDatabase,
    private val clients: SessionClients,
    /** The session's local changes this lays over every read, which lower domains write to directly. */
    val state: FeedState,
    logger: Logger,
) : ActivityViews {
    /**
     * For callers that build the feed by hand, such as tests: [localLikes] and [localPosts] in a [FeedState] of its own, which is [state].
     * Hand that [state] to anything built beside it (`ActivityRepository`, `ActivityManager`), never a second [FeedState], or their changes
     * won't show in this feed's reads.
     */
    constructor(
        db: AppDatabase,
        clients: SessionClients,
        localLikes: LocalLikes,
        logger: Logger,
        localPosts: LocalPosts = LocalPosts(),
    ) : this(db, clients, FeedState(db, clients, localLikes, localPosts), logger)

    private val log = logger.withTag("FeedRepository")
    private val localLikes = state.localLikes

    /** Posts the athlete shared, changed or took back this session (feed/posts), laid over the timeline and their profile. */
    val localPosts: LocalPosts
        get() = state.localPosts

    /** Photos this device uploaded this session, shown until the AppView serves them. */
    val heldPhotos: HeldPhotos
        get() = state.heldPhotos

    /** Records the athlete rewrote this session ([FeedState.rewrites]). */
    val rewrites: LocalRewrites
        get() = state.rewrites

    /** Streams the athlete rebuilt this session ([FeedState.localStreams]). */
    val localStreams: LocalStreams
        get() = state.localStreams

    /** Activities deleted and recordings split off this session ([FeedState.deletes]). */
    val deletes: LocalDeletes
        get() = state.deletes

    /** Comments the viewer changed this session ([FeedState.localComments]). */
    val localComments: LocalComments
        get() = state.localComments

    /** How far the viewer's comment actions moved each subject's count this session ([FeedState.commentMoves]). */
    val commentMoves: CommentCountMoves
        get() = state.commentMoves

    /** Accounts the viewer blocked, muted or let back this session ([FeedState.localBlocks]). */
    val localBlocks: LocalBlocks
        get() = state.localBlocks

    /** The viewer's reposts toggled this session ([FeedState.localReposts]). */
    val localReposts: LocalReposts
        get() = state.localReposts

    /** The viewer's quotes posted or deleted this session ([FeedState.localQuotes]). */
    val localQuotes: LocalQuotes
        get() = state.localQuotes

    /** The viewer's like toggles this session ([LocalLikes]), for a screen that lays them over posts it has already loaded. */
    val likeOverrides: StateFlow<Map<String, AtUri?>>
        get() = state.likeOverrides

    /** The cached timeline's activities, without its import cards ([timelineItems]). */
    fun timeline(filter: ActivityFilter = ActivityFilter.None): Flow<List<ActivityView>> =
        timelineItems(filter).map { items -> items.mapNotNull { (it as? ActivityView) } }

    /**
     * The cached timeline: activities and, unfiltered, import cards (feed/import-cards), posts (feed/posts) and reposted posts
     * (feed/reposts), in the AppView's order, with the athlete's own new posts first until it lists them.
     */
    fun timelineItems(filter: ActivityFilter = ActivityFilter.None): Flow<List<TimelineItem>> =
        combine(
            db.feed().observe(filter.cacheKey(TIMELINE)),
            localBlocks.entries,
            localPosts.changes,
            localLikes.overrides,
            combine(localReposts.overrides, localQuotes.overrides, ::Pair),
        ) { items, blocks, posts, likes, (reposts, quotes) ->
            val decoded = items.mapNotNull { item ->
                runCatching {
                    when {
                            item.uri.startsWith(CARD_KEY) -> AtJson.decodeFromString(ImportCardView.serializer(), item.json)
                            item.uri.startsWith(POST_KEY) -> AtJson.decodeFromString(PostView.serializer(), item.json)
                            item.uri.startsWith(REPOST_KEY) -> AtJson.decodeFromString(RepostedPostView.serializer(), item.json)
                            else -> AtJson.decodeFromString(ActivityView.serializer(), item.json)
                        }
                        .withToggles(likes, reposts)
                        .withQuoteOverrides(quotes)
                }
                    .onFailure { log.w(it) { "Skipping undecodable cached timeline item ${item.uri}" } }
                    .getOrNull()
            }
            localPosts.applyToTimeline(decoded, includeNew = filter == ActivityFilter.None, at = posts).filter { item ->
                when (item) {
                    is ActivityView -> localBlocks.filter(listOf(item), timeline = true, blocks).isNotEmpty()
                    is ImportCardView -> !localBlocks.hidesOnTimeline(item.author.did, blocks)
                    is PostView -> !localBlocks.hidesOnTimeline(item.author.did, blocks)
                    // Gone when the viewer blocked or muted either the post's author or the reposter (graph/blocks, graph/mutes).
                    is RepostedPostView ->
                        !localBlocks.hidesOnTimeline(item.post.author.did, blocks) &&
                            !localBlocks.hidesOnTimeline(item.reason.by.did, blocks)
                    is TimelineItem.Unknown -> false
                }
            }
        }

    /**
     * A page of [actor]'s posts the viewer may see after [cursor] (feed/posts), for their profile, with this session's post changes laid
     * over it: on the athlete's own first page, their new posts first until listed. Blocks made this session hide them; mutes don't.
     */
    suspend fun authorPostsPage(actor: Did, cursor: String?): Outcome<Page<PostView, Unit>> = outcomeOf {
        val output = clients.appView.query(GetAuthorPosts.method, GetAuthorPosts.Params(actor.value, cursor = cursor))
        val own = actor == clients.did
        val shown =
            localPosts
                .applyTo(output.posts, includeNew = own && cursor == null)
                .filterNot { localBlocks.entries.value.blocks[it.author.did]?.on == true }
                .map { localQuotes.applyTo(localReposts.applyTo(localLikes.applyTo(it))) }
        pageOf(shown, output.cursor)
    }

    /**
     * A page of the quotes of the post [uri] the viewer is shown after [cursor] (feed/quote-posts), newest first, with this session's post
     * changes and toggles laid over them: on the first page, the viewer's own quotes of it the AppView doesn't list yet go first. Blocks
     * made this session hide them. `NotFound` once the viewer may not see the post.
     */
    suspend fun quotesPage(uri: AtUri, cursor: String?): Outcome<Page<PostView, Unit>> = outcomeOf {
        val output = clients.appView.query(GetQuotes.method, GetQuotes.Params(uri, cursor = cursor))
        val sent = localPosts.changes.value.filterValues { it == null || it.quotes(uri) }
        val shown =
            localPosts
                .applyTo(output.posts, includeNew = cursor == null, at = sent)
                .filterNot { localBlocks.entries.value.blocks[it.author.did]?.on == true }
                .map { localQuotes.applyTo(localReposts.applyTo(localLikes.applyTo(it))) }
        pageOf(shown, output.cursor)
    }

    fun authorActivities(did: String, filter: ActivityFilter = ActivityFilter.None): Flow<List<ActivityView>> =
        observe(filter.cacheKey(authorKey(did)), timeline = false)

    /**
     * [timeline] and its refresh as one stream ([cachedOutcomes]): each collection refreshes once, after [beforeRefresh], whose failure
     * fails the refresh.
     */
    fun timelineOutcomes(
        filter: ActivityFilter = ActivityFilter.None,
        beforeRefresh: suspend () -> Unit = {},
    ): Flow<Outcome<List<ActivityView>>> =
        cachedOutcomes(timeline(filter), List<ActivityView>::isEmpty) {
            beforeRefresh()
            refreshTimeline(filter)
        }

    /** [timelineItems] and its refresh as one stream, as [timelineOutcomes]. */
    fun timelineItemOutcomes(
        filter: ActivityFilter = ActivityFilter.None,
        beforeRefresh: suspend () -> Unit = {},
    ): Flow<Outcome<List<TimelineItem>>> =
        cachedOutcomes(timelineItems(filter), List<TimelineItem>::isEmpty) {
            beforeRefresh()
            refreshTimeline(filter)
        }

    /** [view] with this session's changes laid over it, as cached feeds show it: for a paged list after a like toggle, say. */
    fun withLocalChanges(view: ActivityView): ActivityView = shownInFeed(view)

    /** A page of [actor]'s activities from import [batch] after [cursor] (feed/import-cards), for a paged list. */
    suspend fun importBatchPage(actor: String, batch: String, cursor: String?): Outcome<Page<ActivityView, Unit>> = outcomeOf {
        val output = clients.appView.query(GetImportBatch.method, GetImportBatch.Params(actor, batch = batch, cursor = cursor))
        pageOf(deletes.filter(output.activities).map(shownInFeed), output.cursor)
    }

    /** A page of [club]'s feed after [cursor] (clubs/club-feed), for a paged list. */
    suspend fun clubFeedPage(club: Did, cursor: String?): Outcome<Page<ActivityView, Unit>> = outcomeOf {
        val output = clients.appView.query(GetClubFeed.method, GetClubFeed.Params(club, cursor = cursor))
        pageOf(deletes.filter(output.activities).map(shownInFeed), output.cursor)
    }

    /** [authorActivities] and its refresh as one stream, as [timelineOutcomes]. */
    fun authorOutcomes(
        did: String,
        filter: ActivityFilter = ActivityFilter.None,
        beforeRefresh: suspend () -> Unit = {},
    ): Flow<Outcome<List<ActivityView>>> =
        cachedOutcomes(authorActivities(did, filter), List<ActivityView>::isEmpty) {
            beforeRefresh()
            refreshAuthor(did, filter)
        }

    suspend fun refreshTimeline(filter: ActivityFilter = ActivityFilter.None) {
        val params = GetTimeline.Params(type = filter.typeTokens().ifEmpty { null }, since = filter.since, until = filter.until)
        val output = clients.appView.query(GetTimeline.method, params)
        val key = filter.cacheKey(TIMELINE)
        // Activities deleted or combined this session are left out, and recordings split off are dropped from the rest.
        val kept = deletes.filter(output.activities).associateBy { it.uri }
        val items =
            output.feed.mapNotNull { item ->
                when (item) {
                    is ActivityView -> kept[item.uri]?.let { shownInFeed(it) }
                    is ImportCardView -> item
                    is PostView -> item
                    is RepostedPostView -> item
                    is TimelineItem.Unknown -> null
                }
            }
        db.feed().replace(key, items.toTimelineFeedItems(key))
        if (filter != ActivityFilter.None) db.trackFilteredFeed(key)
    }

    suspend fun refreshAuthor(actor: String, filter: ActivityFilter = ActivityFilter.None) {
        val params =
            GetAuthorActivities.Params(actor, type = filter.typeTokens().ifEmpty { null }, since = filter.since, until = filter.until)
        val output = clients.appView.query(GetAuthorActivities.method, params)
        val did = output.activities.firstOrNull()?.author?.did?.value ?: actor
        val key = filter.cacheKey(authorKey(did))
        db.feed().replace(key, deletes.filter(output.activities).toFeedItems(key, shownInFeed))
        if (filter != ActivityFilter.None) db.trackFilteredFeed(key)
    }

    /** [activity] as a stream ([outcomeFlow]): loading, then the activity or why it couldn't be read. Each collection reads it again. */
    fun activityOutcome(uri: AtUri): Flow<Outcome<ActivityView>> = outcomeFlow { activity(uri) }

    /**
     * [uri] as the viewer left it, its comment count included. When the viewer changed comments on it this session, the AppView is asked,
     * alongside, which of those it lists ([LocalComments.lookup]), so the count is moved only by the changes it hasn't caught up with,
     * wherever on the activity's pages they are.
     */
    override suspend fun activity(uri: AtUri): ActivityView =
        withCommentCount(
            uri,
            read = {
                val view = clients.appView.query(GetActivity.method, GetActivity.Params(uri)).activity
                heldPhotos.dropServed(view)
                localLikes.applyTo(deletes.applyTo(rewrites.applyTo(view)))
            },
            count = ActivityView::commentCount,
            withCount = { view, count -> view.copy(commentCount = count) },
            cache = { counted -> updateCached(uri) { counted } },
        )

    /**
     * Whom and what an @ and [q] after it suggest in a comment on [subject], an activity or a post (feed/mentions): with a blank [q], its
     * conversation and the places it covered. [q] is what the viewer is typing, so nothing keeps or logs it.
     */
    suspend fun mentionSuggestions(subject: AtUri, q: String): GetMentionSuggestions.Output =
        // Another app's shared activity has no comments here.
        if (subject.isSharedActivity) GetMentionSuggestions.Output(people = emptyList(), places = emptyList())
        else
            clients.appView.query(
                GetMentionSuggestions.method,
                GetMentionSuggestions.Params(subject, q = GetMentionSuggestions.askedOf(q)),
            )

    /**
     * Whom and what an @ and [q] after it suggest in a text of the athlete's own (feed/mentions): a description of their [activity], or one
     * of an activity not saved yet, a post, a bio or a report (null), for which only what's typed finds anyone.
     */
    suspend fun ownMentionSuggestions(activity: AtUri?, q: String): GetMentionSuggestions.Output =
        aboutOwn(activity) { GetMentionSuggestions.Params(it, q = GetMentionSuggestions.askedOf(q)) }

    /**
     * Those of [people], whom a text of the athlete's own about [activity] (or about none) already mentions, they are shown, each with the
     * narrowest audience of the athlete's they're in (feed/mentions). One left out can't be told of, whatever the reason.
     */
    suspend fun alreadyMentioned(activity: AtUri?, people: List<Did>): List<GetMentionSuggestions.Person> {
        val asked = people.distinct().take(GetMentionSuggestions.MAX_MENTIONED)
        return if (asked.isEmpty()) emptyList() else aboutOwn(activity) { GetMentionSuggestions.Params(it, mentioned = asked) }.people
    }

    /** The answer about [activity], and about none while the AppView doesn't hold it: one still waiting to upload. */
    private suspend fun aboutOwn(activity: AtUri?, params: (AtUri?) -> GetMentionSuggestions.Params): GetMentionSuggestions.Output =
        try {
            clients.appView.query(GetMentionSuggestions.method, params(activity))
        } catch (e: XrpcException) {
            if (activity == null || e.error != AppViewErrors.NOT_FOUND) throw e
            clients.appView.query(GetMentionSuggestions.method, params(null))
        }

    /**
     * A page of [activity]'s comment threads from the AppView, oldest first, after [cursor] (the first page when null), as it serves them;
     * with [root], a page of that thread's replies instead, after [cursor]. Everything it lists, top-level comments and replies alike, is
     * reported to [localComments]; lay [LocalComments.applyTo] over the threads or replies to show them as the viewer left them. [limit]:
     * how many threads or replies a page holds, the AppView's own size when null.
     */
    suspend fun comments(activity: AtUri, cursor: String? = null, root: AtUri? = null, limit: Int? = null): GetComments.Output =
        // Another app's shared activity has no comments here.
        if (activity.isSharedActivity) GetComments.Output(activity, comments = emptyList())
        else
            clients.appView.query(GetComments.method, GetComments.Params(activity, limit = limit, cursor = cursor, root = root)).also { page
                ->
                val listed = page.comments + page.threads.orEmpty().flatMap { listOfNotNull(it.root) + it.replies }
                localComments.report(listed)
                localBlocks.report(activity, listed)
            }

    /** A page of [activity]'s comment threads after [cursor] ([comments]), for a paged list. */
    suspend fun commentsPage(activity: AtUri, cursor: String?, limit: Int? = null): Outcome<Page<ThreadView, Unit>> = outcomeOf {
        comments(activity, cursor, limit = limit).let { pageOf(it.threads.orEmpty(), it.cursor) }
    }

    /** [post] as a stream ([outcomeFlow]): loading, then the post or why it couldn't be read. Each collection reads it again. */
    fun postOutcome(uri: AtUri): Flow<Outcome<PostView>> = outcomeFlow { post(uri) }

    /**
     * The post [uri] (feed/post-page) as the viewer left it: their like toggles and post changes, and their comment changes moved into its
     * count as [activity] does, asking the AppView alongside which of those it lists.
     */
    suspend fun post(uri: AtUri): PostView =
        withCommentCount(
            uri,
            read = {
                val view = clients.appView.query(GetPost.method, GetPost.Params(uri)).post
                // A post the athlete took back this session answers as the AppView will once it catches up.
                val kept =
                    localPosts.applyTo(listOf(view), includeNew = false).firstOrNull()
                        ?: throw XrpcException(HTTP_BAD_REQUEST, AppViewErrors.NOT_FOUND, "Post not found")
                localQuotes.applyTo(localReposts.applyTo(localLikes.applyTo(kept)))
            },
            count = PostView::commentCount,
            withCount = { view, count -> view.copy(commentCount = count) },
            cache = { counted -> updateCachedPost(uri) { counted } },
        )

    /**
     * What [read] gives for [uri] (the view with the viewer's other changes laid over it), with their comment changes moved into its count
     * ([count], [withCount]) and stored by [cache]. When the viewer changed comments on [uri] this session, the AppView is asked,
     * alongside, which of those it lists ([LocalComments.lookup]), so the count moves only by the changes it hasn't caught up with; and a
     * block or mute it already serves no longer moves it.
     */
    suspend fun <V> withCommentCount(
        uri: AtUri,
        read: suspend () -> V,
        count: (V) -> Long,
        withCount: (V, Long) -> V,
        cache: suspend (V) -> Unit,
    ): V = coroutineScope {
        val pending = localComments.pending(uri)
        val lookup =
            if (pending.isEmpty()) null
            else async { runSuspendCatching { clients.appView.query(GetComments.method, GetComments.Params(uri, uris = pending)) } }
        // Ask about blocks and mutes not known to be settled yet.
        val settling = localBlocks.unsettled().map { did -> async { settleBlock(did) } }
        val view = read()
        settling.forEach { it.await() }
        // Without an answer, each change still counts as not caught up.
        val answer =
            lookup?.await()?.onFailure { log.w(it) { "Couldn't look up the viewer's comment changes on $uri" } }?.getOrNull()?.comments
        val lookedUp = answer?.let { localComments.lookup(uri, pending, it) }
        val delta = (lookedUp?.delta ?: localComments.delta(uri)) + localBlocks.commentDelta(uri, localComments::isHidden)
        val counted = withCount(view, (count(view) + delta).coerceAtLeast(0))
        cache(counted)
        // Reported last, with nothing suspending before the caller has the view, so a screen showing [uri] loaded before and
        // [LocalComments.delta] now never shows the one moved by the other's catch-up.
        lookedUp?.report()
        counted
    }

    /** A page of thread [root]'s replies on [activity] after [cursor] ([comments]), for a paged list. */
    suspend fun repliesPage(activity: AtUri, root: AtUri, cursor: String?, limit: Int? = null): Outcome<Page<CommentView, Unit>> =
        outcomeOf {
            comments(activity, cursor, root, limit).let { pageOf(it.comments, it.cursor) }
        }

    /** The comment or reply [uri] on [subject] alone, wherever it is in the list; null when it isn't listed for the viewer. */
    suspend fun comment(subject: AtUri, uri: AtUri): Outcome<CommentView?> = outcomeOf {
        clients.appView.query(GetComments.method, GetComments.Params(subject, uris = listOf(uri))).comments.firstOrNull { it.uri == uri }
    }

    /**
     * Asks the AppView whether it serves the viewer's block or mute of [did] yet ([LocalBlocks.applyTo] settles it if so). An athlete it
     * answers as unknown blocks the viewer, so the AppView already leaves them out: that settles it too.
     */
    private suspend fun settleBlock(did: Did) {
        runSuspendCatching { clients.appView.query(GetProfile.method, GetProfile.Params(did.value)) }
            .onSuccess { localBlocks.applyTo(it) }
            .onFailure { e ->
                if (e is XrpcException && e.error == PROFILE_NOT_FOUND) localBlocks.settleAll(did)
                else log.w(e) { "Couldn't ask whether the AppView serves the viewer's block of $did" }
            }
    }

    /**
     * [uri]'s streams, or null when it has none or the viewer may not see them. Always from the AppView, never the author's PDS, so it's
     * the same wherever they're stored (the repo, or a tier space; see `ActivityStreamsStore`), with any the athlete rebuilt this session
     * laid over them until it serves those ([localStreams]).
     */
    override suspend fun streams(uri: AtUri): GetActivityStreams.Output? {
        // Another app's shared activity has no streams here.
        if (uri.isSharedActivity) return null
        val served = nullWhenNotFound { clients.appView.query(GetActivityStreams.method, GetActivityStreams.Params(uri)) }
        return localStreams.applyTo(uri, served)
    }

    /**
     * The first [Paging.MAX_LIMIT] athletes who reposted the post [uri] (feed/reposts), straight from the AppView, so it lags the viewer's
     * own toggles (see [LocalReposts]), without accounts the viewer blocked this session. None for a post the viewer may no longer see.
     */
    suspend fun reposts(uri: AtUri): List<ProfileViewBasic> = nullWhenNotFound {
        clients.appView.query(GetReposts.method, GetReposts.Params(uri, limit = Paging.MAX_LIMIT))
    }
        ?.reposts
        ?.filterNot { localBlocks.blocked(it.did) == true }
        .orEmpty()

    /**
     * The first [Paging.MAX_LIMIT] athletes who liked [uri], straight from the AppView, so it lags the viewer's own toggles (see
     * [LocalLikes]).
     */
    /** [uri]'s likers, without accounts the viewer blocked this session ([localBlocks]). */
    suspend fun likes(uri: AtUri): List<ProfileViewBasic> =
        if (uri.isSharedActivity) emptyList()
        else
            clients.appView.query(GetLikes.method, GetLikes.Params(uri, limit = Paging.MAX_LIMIT)).likes.filterNot {
                localBlocks.blocked(it.did) == true
            }

    /**
     * The signed-in athlete's own activities that started in [since, until), oldest first, optionally of one [sport]: every page the
     * AppView has, plus those only this device knows of yet ([localOwnActivitiesInRange]). Throws when the AppView can't be read. An
     * import, whose activities may be years apart, looks around each of them with [ownActivitiesAround] instead.
     */
    suspend fun ownActivitiesStartedBetween(since: Instant, until: Instant, sport: String? = null): List<OwnActivity> {
        val indexed = viewsStartedBetween(since, until, sport).map { it.toOwnActivity() }
        return mergeOwn(indexed, localOwnActivitiesInRange(since, until, sport))
    }

    /**
     * The signed-in athlete's own activities that started in [since, until), oldest first, optionally of one [sport], as this device knows
     * them without the network: still in the outbox, in the cached feeds, or logged in the upload queue (kept 7 days), one per URI in that
     * order of precedence. With [orRecorded], also those recorded then whose start was corrected since (feed/time-correction). Never
     * throws: a source that can't be read adds nothing.
     */
    suspend fun localOwnActivitiesInRange(
        since: Instant,
        until: Instant,
        sport: String? = null,
        orRecorded: Boolean = false,
    ): List<OwnActivity> {
        val did = clients.did
        val pending = localRead("outbox") { db.outbox().pending(did.value).pendingActivities(did) }
        val cached =
            localRead("feed cache") {
                val prefix = "at://${did.value}/${Nsid.FEED_ACTIVITY}/"
                db.feed()
                    .byUriPrefix(prefix)
                    .mapNotNull { item -> AtJson.decodeOrNull(ActivityView.serializer(), item.json) }
                    // Deleted this session: no longer in the log. A member combined meanwhile still is, so it stays.
                    .filter { it.author.did == did && it.uri !in deletes }
                    .map { it.toOwnActivity() }
            }
        val logged =
            localRead("upload log") {
                db.uploads().loggedRecords(did.value, since.toEpochMilliseconds(), until.toEpochMilliseconds()).mapNotNull { row ->
                    AtJson.decodeOrNull(ActivityRecord.serializer(), row.recordJson)
                        // Its visibility isn't logged, and with no CID it can't be combined into yet: Only me, the narrowest, if ever read.
                        ?.let { OwnActivity(AtUri.of(did, Nsid.FEED_ACTIVITY, row.rkey), cid = null, it, Visibility.SELF) }
                }
            }
        return mergeOwn(pending, cached, logged).filter { (_, _, record) ->
            val starts = listOfNotNull(record.startedAt, record.recordedStart?.at?.takeIf { orRecorded })
            starts.any { it >= since && it < until } && (sport == null || record.sport == sport)
        }
    }

    /**
     * Where the signed-in athlete's latest activity with a map started, as the AppView serves its line (privacy zones already cut out), in
     * degrees: from the cached feeds, else the first page of their activities from the AppView. Null when none has a line or neither can be
     * read. Explore opens there when it has no location (places/explore).
     */
    suspend fun latestOwnStart(): GeoPoint? {
        val did = clients.did
        fun startOf(views: List<ActivityView>): GeoPoint? =
            views
                // Another app's shared activity isn't one of the athlete's own here (feed/formy-activities).
                .filter { it.author.did == did && it.uri !in deletes && it.sharedFrom == null }
                .map { it.effectiveRecord() }
                .sortedByDescending { it.startedAt }
                .firstNotNullOfOrNull { record -> record.polyline?.let(TrackMath::decodePolylineOrNull)?.firstOrNull() }
        val cached = runSuspendCatching {
            db.feed().byUriPrefix("at://${did.value}/${Nsid.FEED_ACTIVITY}/").mapNotNull { item ->
                AtJson.decodeOrNull(ActivityView.serializer(), item.json)
            }
        }
            .getOrDefault(emptyList())
        return startOf(cached)
            ?: runSuspendCatching { clients.appView.query(GetAuthorActivities.method, GetAuthorActivities.Params(did.value)).activities }
                .onFailure { e -> log.w(e) { "Couldn't read the latest activities for a start" } }
                .getOrNull()
                ?.let(::startOf)
    }

    private suspend fun localRead(source: String, read: suspend () -> List<OwnActivity>): List<OwnActivity> = runSuspendCatching {
        read()
    }
        .onFailure { e -> log.w(e) { "Couldn't read own activities from the $source" } }
        .getOrDefault(emptyList())

    /**
     * The signed-in athlete's own activities as the AppView serves them, that started in [since, until), oldest first, every page it has,
     * without those deleted or combined into another this session. Members of a combined activity come too, naming it (`combinedInto`).
     */
    override suspend fun ownViewsStartedBetween(since: Instant, until: Instant): List<ActivityView> {
        return deletes.filter(viewsStartedBetween(since, until, sport = null))
    }

    /** The signed-in athlete's activities the AppView serves that started in [since, until), of [sport] if given. */
    private suspend fun viewsStartedBetween(since: Instant, until: Instant, sport: String?): List<ActivityView> =
        readPages(MAX_RANGE_PAGES) { cursor -> viewsStartedPage(since, until, sport, cursor) }.items

    /**
     * One page, as large as the AppView gives, of the signed-in athlete's activities it serves that started in
     * [since, until), oldest first by the served record's start (its local day's when the start time is hidden), of [sport] if given. With
     * [recorded], those with a corrected start that were recorded then instead, by when they were.
     */
    internal suspend fun viewsStartedPage(
        since: Instant,
        until: Instant,
        sport: String?,
        cursor: String?,
        recorded: Boolean = false,
    ): Page<ActivityView, Unit> {
        val page =
            clients.appView.query(
                GetAuthorActivitiesByStart.method,
                GetAuthorActivitiesByStart.Params(
                    clients.did.value,
                    since = since,
                    until = until,
                    sport = sport,
                    recorded = true.takeIf { recorded },
                    limit = Paging.MAX_LIMIT,
                    cursor = cursor,
                ),
            )
        return pageOf(page.activities, page.cursor)
    }

    /**
     * Replaces every cached copy of [uri] with what the AppView serves now, or drops them when it serves nothing or can't be reached: after
     * the athlete discarded a change to it that was never sent (data/outbox).
     */
    suspend fun reloadCached(uri: AtUri) {
        if (db.feed().byUri(uri.value).isEmpty()) return
        val served = runSuspendCatching { clients.appView.query(GetActivity.method, GetActivity.Params(uri)).activity }.getOrNull()
        if (served == null) db.feed().deleteByUri(uri.value) else updateCached(uri) { served }
    }

    /** Moves every cached copy of [subject]'s counts ([FeedState.updateCachedCounts]). */
    suspend fun updateCachedCounts(subject: AtUri, likes: Long = 0, comments: Long = 0, like: CachedLike = CachedLike.Keep) =
        state.updateCachedCounts(subject, likes, comments, like)

    /** Rewrites every cached copy of the post [uri] ([FeedState.updateCachedPost]). */
    suspend fun updateCachedPost(uri: AtUri, transform: (PostView) -> PostView) = state.updateCachedPost(uri, transform)

    /** Rewrites every cached copy of [uri] ([FeedState.updateCached]). */
    suspend fun updateCached(uri: AtUri, transform: (ActivityView) -> ActivityView) = state.updateCached(uri, transform)

    // AppView reads lag the viewer's own like toggles until Jetstream catches up, so local ones win. Photos they serve needn't be held.
    private val shownInFeed: (ActivityView) -> ActivityView = {
        heldPhotos.dropServed(it)
        localLikes.applyTo(rewrites.applyTo(it))
    }

    /** The cached feed [key], without the accounts the viewer blocked this session, and on the [timeline] muted ([localBlocks]). */
    private fun observe(key: String, timeline: Boolean): Flow<List<ActivityView>> =
        combine(db.feed().observe(key), localBlocks.entries) { items, blocks ->
            val views = items.mapNotNull { item ->
                runCatching { AtJson.decodeFromString(ActivityView.serializer(), item.json) }
                    .onFailure { log.w(it) { "Skipping undecodable cached activity ${item.uri}" } }
                    .getOrNull()
            }
            localBlocks.filter(views, timeline, blocks)
        }

    private companion object {
        const val PROFILE_NOT_FOUND = "ProfileNotFound"
        const val TIMELINE = "timeline"

        fun authorKey(did: String) = "author:$did"
    }
}

/** Filtered feed cache keys, most recently refreshed first. */
private const val FILTERED_FEEDS = "feed.filteredKeys"
private const val MAX_FILTERED_FEEDS = 10
private val recentKeys = ListSerializer(String.serializer())

/**
 * The athlete's own activity as served: its record with narrower categories' details laid over it, so a hidden start time or map still
 * reads as stored (duplicate checks, Compare).
 */
internal fun ActivityView.toOwnActivity() = OwnActivity(uri, cid, effectiveRecord(), visibilityOrPublic, combinedInto)

/** [sources]' activities oldest first, one per URI: the first source to list one wins. */
internal fun mergeOwn(vararg sources: List<OwnActivity>): List<OwnActivity> {
    return sources.asList().flatten().distinctBy { it.uri }.sortedBy { it.record.startedAt }
}

/**
 * Makes [key] the most recently refreshed filtered feed and drops the cached pages of those beyond the [MAX_FILTERED_FEEDS] most recent, so
 * trying filters doesn't grow the cache without bound. Unfiltered feeds are never tracked, so never evicted.
 */
private suspend fun AppDatabase.trackFilteredFeed(key: String) {
    val recent = keyValue().get(FILTERED_FEEDS)?.let { AtJson.decodeFromString(recentKeys, it) }.orEmpty()
    val updated = listOf(key) + (recent - key)
    updated.drop(MAX_FILTERED_FEEDS).forEach { feed().clear(it) }
    keyValue().put(KeyValueEntity(FILTERED_FEEDS, AtJson.encodeToString(recentKeys, updated.take(MAX_FILTERED_FEEDS))))
}

/** Where a cached import card is kept in its feed: never an activity URI, so activity updates and deletes never touch it. */
private const val CARD_KEY = "importCard:"

/** The AppView's answer for a post the viewer may not see, which [FeedRepository.post] gives for one taken back locally too. */
private const val HTTP_BAD_REQUEST = 400

/** [this] as the cached items of timeline [key], in order. */
private fun List<TimelineItem>.toTimelineFeedItems(key: String) = mapIndexedNotNull { index, item ->
    when (item) {
        is ActivityView -> FeedItemEntity(key, item.uri.value, index, AtJson.encodeToString(ActivityView.serializer(), item))
        is ImportCardView ->
            FeedItemEntity(
                key,
                "$CARD_KEY${item.author.did.value}/${item.batch}",
                index,
                AtJson.encodeToString(ImportCardView.serializer(), item),
            )
        is PostView -> FeedItemEntity(key, "$POST_KEY${item.uri.value}", index, AtJson.encodeToString(PostView.serializer(), item))
        is RepostedPostView ->
            FeedItemEntity(
                key,
                "$REPOST_KEY${item.post.uri.value}",
                index,
                AtJson.encodeToString(RepostedPostView.serializer(), item),
            )
        is TimelineItem.Unknown -> null
    }
}

/** [this] as the cached items of feed [key], in order, each as [shown] makes it. */
private fun List<ActivityView>.toFeedItems(key: String, shown: (ActivityView) -> ActivityView) = mapIndexed { index, view ->
    FeedItemEntity(key, view.uri.value, index, AtJson.encodeToString(ActivityView.serializer(), shown(view)))
}

/** 5,000 activities: far more than one range read holds, and a bound on a misbehaving cursor. */
private const val MAX_RANGE_PAGES = 50

/** Whether this post quotes [post] (feed/quote-posts). */
private fun PostView.quotes(post: AtUri): Boolean = (embed as? PostEmbedView.Quote)?.quoted?.uriOrNull() == post
