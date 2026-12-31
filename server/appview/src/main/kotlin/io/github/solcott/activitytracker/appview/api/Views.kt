package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.ProfileSportRules
import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ActivityMoves
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.Follows
import io.github.solcott.activitytracker.appview.db.FormyActivities
import io.github.solcott.activitytracker.appview.db.GearItems
import io.github.solcott.activitytracker.appview.db.Likes
import io.github.solcott.activitytracker.appview.db.Posts
import io.github.solcott.activitytracker.appview.db.Reposts
import io.github.solcott.activitytracker.appview.db.eqIfGiven
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.MAX_DEVICE_LENGTH
import io.github.solcott.activitytracker.appview.index.formyCoreDeletesOf
import io.github.solcott.activitytracker.appview.index.movedSiteUri
import io.github.solcott.activitytracker.appview.net.FormyClients
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ActivityViewerState
import io.github.solcott.activitytracker.lexicon.app.ActorGearItem
import io.github.solcott.activitytracker.lexicon.app.FeedFilterParams
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActorGear
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivities
import io.github.solcott.activitytracker.lexicon.app.GetAuthorActivitiesByStart
import io.github.solcott.activitytracker.lexicon.app.GetAuthorPosts
import io.github.solcott.activitytracker.lexicon.app.GetClubFeed
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.lexicon.app.GetDiveSiteDives
import io.github.solcott.activitytracker.lexicon.app.GetEventActivities
import io.github.solcott.activitytracker.lexicon.app.GetGear
import io.github.solcott.activitytracker.lexicon.app.GetGearActivities
import io.github.solcott.activitytracker.lexicon.app.GetImportBatch
import io.github.solcott.activitytracker.lexicon.app.GetLikes
import io.github.solcott.activitytracker.lexicon.app.GetPost
import io.github.solcott.activitytracker.lexicon.app.GetQuotes
import io.github.solcott.activitytracker.lexicon.app.GetReposts
import io.github.solcott.activitytracker.lexicon.app.GetSharedCoreDeletes
import io.github.solcott.activitytracker.lexicon.app.GetSiteVisits
import io.github.solcott.activitytracker.lexicon.app.GetTimeline
import io.github.solcott.activitytracker.lexicon.app.HighlightKind
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RecordingView
import io.github.solcott.activitytracker.lexicon.app.RepostedPostView
import io.github.solcott.activitytracker.lexicon.app.SharedCore
import io.github.solcott.activitytracker.lexicon.app.SharedCoreDelete
import io.github.solcott.activitytracker.lexicon.app.ofActivities
import io.ktor.http.HttpStatusCode
import kotlin.time.Clock
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.Coalesce
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ColumnSet
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.longLiteral
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Read side: turns indexed rows into lexicon views. */
// One per feed, activity, profile and gear query, and the hydrate they share; and one parameter per optional source the views draw on.
@Suppress("TooManyFunctions", "LongParameterList")
class Views(
    private val db: Database,
    private val avatars: AvatarUrls,
    private val mediaUrls: MediaUrls,
    /** The apps that wrote shared activities; with none, each is "Another app" (feed/formy-activities). */
    private val formyClients: FormyClients? = null,
    /** Whether a shared record naming a client is another app's (`AppViewConfig.isForeignClient`; feed/formy-adoption). */
    private val formyForeignClient: (String?) -> Boolean = { it != null },
    private val clock: Clock = Clock.System,
    /** Organization accounts' profile side (clubs/organization-accounts); none without it. */
    private val stewards: TrailStewardViews? = null,
) {
    /** [features] are the client's ([ClientFeatures]): shared activities join the timeline only for a client that names them. */
    suspend fun timeline(viewer: Did, params: GetTimeline.Params, features: Set<String> = emptySet()): GetTimeline.Output {
        val output = db.tx {
            val filtered = params.type != null || params.since != null || params.until != null
            // The unfiltered timeline reads the follows once for the request where a statement is no slower for it (timeline-p95 D4); a
            // filtered one names them by subquery.
            val walk = if (filtered) null else TimelineWalk(viewer.value, firstPage = params.cursor == null)
            val activityFollows = walk?.followSet(TimelineWalk.FollowUse.ACTIVITIES) ?: FollowSet(viewer.value, null)
            val filter = { columns: FeedColumns -> feedFilter(params.type, params.since, params.until, columns) }
            // A muted athlete's activities leave only the muter's timeline; their profile still lists them.
            val shown =
                activityFollows.ownOrAdmits(Activities.authorDid) and filter(ActivityColumns) and notMuted(viewer, Activities.authorDid)
            val shared =
                sharedRows(
                    features,
                    ownOrFollowed(FormyActivities.authorDid, viewer.value) and formyListedTo(viewer),
                    FormyActivities.sortAt,
                    filter,
                )
            if (walk == null) {
                // A filtered timeline lists matching activities on their own (feed/import-cards).
                val (views, cursor) = activityPage(shown, params.limit, params.cursor, viewer, shared = shared)
                return@tx GetTimeline.Output.ofActivities(views, cursor)
            }
            // Posts and reposts only unfiltered: they have no sport or start (feed/feed-filter).
            val postFollows = walk.followSet(TimelineWalk.FollowUse.POSTS)
            val postAuthors = postFollows.ownOrAdmits(Posts.authorDid)
            val posts = postAuthors and notMuted(viewer, Posts.authorDid) and postRows(viewer)
            cardedTimeline(
                shown and timelineFeedRows(viewer),
                TimelinePosts(posts, postAuthors, postFollows),
                shared,
                walk,
                params.limit,
                params.cursor,
                viewer,
            )
        }
        val named = named(output.feed.filterIsInstance<ActivityView>()).associateBy { it.uri }
        return if (named.isEmpty()) output
        else output.copy(feed = output.feed.map { (it as? ActivityView)?.let { v -> named[v.uri] } ?: it })
    }

    /** [GetAuthorPosts]: an athlete's posts the viewer may see, newest first; blocks hide them, mutes don't (feed/posts). */
    suspend fun authorPosts(viewer: Did?, params: GetAuthorPosts.Params): GetAuthorPosts.Output = db.tx {
        val did = requireShownActor(viewer, params.actor)
        val pageSize = Paging.clamp(params.limit)
        val rows = postPage((Posts.authorDid eq did) and postRows(viewer), pageSize, params.cursor)
        val next = nextCursor(rows, pageSize) { cursorOf(it[Posts.sortAt], it[Posts.uri]) }
        GetAuthorPosts.Output(postViews(rows, viewer, avatars), cursor = next)
    }

    /** [GetPost]: one post the viewer may see, by [postRows] like every other read of posts (feed/post-page); `NotFound` otherwise. */
    suspend fun post(viewer: Did?, params: GetPost.Params): GetPost.Output = db.tx {
        val row = Posts.selectAll().where { (Posts.uri eq params.uri.value) and postRows(viewer) }.singleOrNull() ?: throw postNotFound()
        GetPost.Output(postViews(listOf(row), viewer, avatars).singleOrNull() ?: throw postNotFound())
    }

    /**
     * A page of the unfiltered timeline over [rows]: activities, with each batch whose backfilled activities [viewer] may see number at
     * least [MIN_CARD_ACTIVITIES] collapsed into one import card at its latest post time (feed/import-cards), the [posts] rows
     * (feed/posts), and reposts (feed/reposts), each post coming once, at the latest of its own position and its reposts' there
     * (feed/timeline-order). All four share one keyset on (feed position, key) descending, with cursor `"<position>::<key>"`; a card's key
     * ([CardBatch.key]) is never a URI, and a post's, a repost's and an activity's URIs are in different collections, so the order is
     * total. [walk] reads the activity page and holds the viewer's follows for the request.
     */
    @Suppress("LongParameterList") // The page's rows, posts, shared activities and walk, and the request.
    private fun JdbcTransaction.cardedTimeline(
        rows: Op<Boolean>,
        posts: TimelinePosts,
        shared: SharedRows?,
        walk: TimelineWalk,
        limit: Int?,
        cursor: String?,
        viewer: Did,
    ): GetTimeline.Output {
        val pageSize = Paging.clamp(limit)
        val after = cursor?.let(::parseCursor)
        val batches = PageCards(this, rows, walk::read, walk.named(Activities.authorDid))
        val activityRows = batches.activityPage(pageSize, cursor)
        val postRows = postPage(posts.rows and notRepostedLater(viewer, posts.followed) and walk.named(Posts.authorDid), pageSize, cursor)
        val repostRows = timelineRepostPage(viewer, walk.followSet(TimelineWalk.FollowUse.REPOSTS), posts.authors, pageSize, cursor)
        val sharedEntries =
            shared
                ?.let { sharedEntries(SharedRows(it.filter and walk.named(FormyActivities.authorDid), it.sort), pageSize, cursor) }
                .orEmpty()
        val others =
            (activityRows.map { PageEntry(it[Activities.sortAt], it[Activities.uri], it) } +
                    postRows.map { PageEntry(it[Posts.sortAt], it[Posts.uri], PostRow(it)) } +
                    repostRows.map { PageEntry(it[Reposts.sortAt], it[Reposts.uri], RepostRow(it)) } +
                    sharedEntries)
                .sortedWith(PageEntry.order)
        // Cards below the page's lowest other entry can't be on it, so only those at or above it are needed (timeline-at-scale D2).
        val lowest = others.getOrNull(pageSize - 1)?.let { SortCursor(it.sort, it.key) }
        val cards = batches.cardsBefore(after, lowest)
        val entries = (others + cards.map { PageEntry(it.postedAt, it.key, it) }).sortedWith(PageEntry.order)
        val page = entries.take(pageSize)
        val views = activityViewsOf(page, viewer)
        val pageReposts = page.mapNotNull { (it.row as? RepostRow)?.row }
        // A post comes once a page, as itself or through a repost, so one pass builds every post's view.
        val postViews = postViews(page.mapNotNull { (it.row as? PostRow)?.row } + pageReposts, viewer, avatars).associateBy { it.uri.value }
        val reasons = repostReasons(pageReposts, viewer, posts.followed, basicProfiles(pageReposts.map { it[Reposts.authorDid] }, avatars))
        val pageCards = page.mapNotNull { it.row as? CardBatch }
        val authors = basicProfiles(pageCards.map { it.author }, avatars)
        val feed = page.mapNotNull { (_, key, entry) ->
            when (entry) {
                is CardBatch -> authors[entry.author]?.let { importCardView(entry, rows, it) }
                is PostRow -> postViews[key]
                is RepostRow ->
                    postViews[entry.row[Posts.uri]]?.let { post ->
                        reasons[key]?.let { RepostedPostView(post, reason = it) }
                    }
                else -> views[key]
            }
        }
        val next =
            mergedNextCursor(
                entries,
                pageSize,
                reads = listOf(activityRows.size, postRows.size, repostRows.size, sharedEntries.size),
                // Only cards may lie past a page of other entries; asked last, since it reads the whole history.
                more = { lowest != null && batches.anyBefore(lowest) },
            ) {
                cursorOf(it.sort, it.key)
            }
        return GetTimeline.Output(feed, cursor = next)
    }

    /** [features] as for [timeline]: an athlete's shared activities are listed only to a client that names them. */
    suspend fun authorActivities(
        viewer: Did?,
        params: GetAuthorActivities.Params,
        features: Set<String> = emptySet(),
    ): GetAuthorActivities.Output {
        val output = db.tx {
            val did = requireShownActor(viewer, params.actor)
            val filter = { columns: FeedColumns -> feedFilter(params.type, params.since, params.until, columns) }
            // Mutes don't apply to an athlete's own page.
            val shared =
                sharedRows(features, (FormyActivities.authorDid eq did) and formyShownTo(viewer), FormyActivities.startedAt, filter)
            val (views, cursor) =
                activityPage(
                    (Activities.authorDid eq did) and filter(ActivityColumns),
                    params.limit,
                    params.cursor,
                    viewer,
                    Activities.startedAt,
                    shared,
                )
            GetAuthorActivities.Output(views, cursor = cursor)
        }
        return output.copy(activities = named(output.activities))
    }

    /**
     * [GetClubFeed]: the activities of [members] (a club's, as [ClubViews.feedAuthors] gives them) the viewer may see, newest started
     * first, less those kept off club feeds and from athletes the viewer muted (clubs/club-feed).
     */
    suspend fun clubFeed(viewer: Did, params: GetClubFeed.Params, members: JdbcTransaction.() -> Op<Boolean>): GetClubFeed.Output = db.tx {
        val filter = members() and (Activities.clubsHidden eq false) and notMuted(viewer, Activities.authorDid)
        val (views, cursor) = activityPage(filter, params.limit, params.cursor, viewer, Activities.startedAt)
        GetClubFeed.Output(views, cursor = cursor)
    }

    /**
     * [GetEventActivities]: the activities linked to a club event that [viewer] may see as [linked] (the caller's link rule) gives them,
     * newest started first (clubs/club-events "Who went").
     */
    suspend fun eventActivities(
        viewer: Did,
        params: GetEventActivities.Params,
        linked: JdbcTransaction.() -> Op<Boolean>,
    ): GetEventActivities.Output = db.tx {
        val (views, cursor) = activityPage(linked(), params.limit, params.cursor, viewer, Activities.startedAt)
        GetEventActivities.Output(views, cursor = cursor)
    }

    /** [GetImportBatch]: an athlete's activities from one batch the viewer may see, newest started first (feed/import-cards). */
    suspend fun importBatch(viewer: Did?, params: GetImportBatch.Params): GetImportBatch.Output = db.tx {
        val did = requireShownActor(viewer, params.actor)
        if (!Tid.isValid(params.batch)) return@tx GetImportBatch.Output(emptyList())
        val inBatch = (Activities.authorDid eq did) and (Activities.importBatch eq params.batch)
        val (views, cursor) = activityPage(inBatch, params.limit, params.cursor, viewer, Activities.startedAt)
        GetImportBatch.Output(views, cursor = cursor)
    }

    suspend fun authorActivitiesByStart(
        viewer: Did?,
        params: GetAuthorActivitiesByStart.Params,
    ): GetAuthorActivitiesByStart.Output = db.tx {
        val did = requireShownActor(viewer, params.actor)
        // When an activity was recorded, once corrected, is found only by its own athlete (feed/time-correction).
        val recorded = params.recorded == true
        if (recorded && viewer?.value != did) return@tx GetAuthorActivitiesByStart.Output(emptyList())
        val since = params.since.toEpochMilliseconds()
        val until = params.until.toEpochMilliseconds()
        if (until <= since) invalidRequest("until must be after since")
        val sport = eqIfGiven(Activities.sport, params.sport)
        val pageSize = Paging.clamp(params.limit)
        // A combined activity has no recorded start of its own, so the range leaves it out.
        val start = if (recorded) Coalesce(ActivityMoves.recordedAt, longLiteral(Long.MIN_VALUE)) else Activities.startedAt
        val source = if (recorded) Activities.join(ActivityMoves, JoinType.INNER, Activities.uri, ActivityMoves.activityUri) else Activities
        val rows =
            source
                .select(Activities.columns + start)
                .where {
                    (Activities.authorDid eq did) and
                        listedActivityRows(viewer) and
                        (start greaterEq since) and
                        (start less until) and
                        sport and
                        keysetAfter(start, Activities.uri, params.cursor)
                }
                .orderBy(start to SortOrder.ASC, Activities.uri to SortOrder.ASC)
                .limit(pageSize)
                .toList()
        val next = nextCursor(rows, pageSize) { cursorOf(it[start], it[Activities.uri]) }
        GetAuthorActivitiesByStart.Output(hydrate(rows, viewer), cursor = next)
    }

    /** One gear item and its usage for [viewer] (`gear/gear-usage`); `NotFound` when they may not see it. */
    suspend fun gear(viewer: Did?, params: GetGear.Params): GetGear.Output = db.tx {
        val item = requireVisibleGear(params.uri.value, viewer)
        val author = item[GearItems.authorDid]
        GetGear.Output(
            gear = item.gearView(mediaUrls, viewer),
            usage = gearUsage(item, viewer),
            retired = item[GearItems.retiredAt] != null,
            visibility = item[GearItems.visibility].takeIf { viewer?.value == author },
            components = gearComponents(item[GearItems.uri], viewer, mediaUrls).ifEmpty { null },
            mounts = gearMountViews(item[GearItems.uri], viewer, mediaUrls).ifEmpty { null },
        )
    }

    /** A page of an athlete's gear items [viewer] may see, each with its totals for them, in use first, then by name. */
    suspend fun actorGear(viewer: Did?, params: GetActorGear.Params): GetActorGear.Output = db.tx {
        val did = requireShownActor(viewer, params.actor)
        val pageSize = Paging.clamp(params.limit)
        val items = actorGearPage(did, viewer, params.cursor, pageSize)
        val totals = gearTotals(items, viewer)
        val next = nextCursor(items, pageSize, ::actorGearCursor)
        GetActorGear.Output(
            items.map {
                ActorGearItem(
                    it.gearView(mediaUrls, viewer),
                    totals = totals.getValue(it[GearItems.uri]),
                    retired = it[GearItems.retiredAt] != null,
                )
            },
            cursor = next,
        )
    }

    /** The activities counted in an item's usage for [viewer], newest first by start, cursor `"<startedAt>::<uri>"`. */
    suspend fun gearActivities(viewer: Did?, params: GetGearActivities.Params): GetGearActivities.Output = db.tx {
        requireVisibleGear(params.uri.value, viewer)
        val pageSize = Paging.clamp(params.limit)
        val rows = countedActivities(viewer, params.uri.value, params.cursor, pageSize).toList()
        val next = nextCursor(rows, pageSize) { cursorOf(it[Activities.startedAt], it[Activities.uri]) }
        GetGearActivities.Output(hydrate(rows, viewer), cursor = next)
    }

    /**
     * A site's visits [viewer] may see, newest first, as their activities (sites/site-visits); a moved dive site's old URI finds its
     * `feed.site`. `NotFound` for a site not served.
     */
    suspend fun siteVisits(viewer: Did?, params: GetSiteVisits.Params): GetSiteVisits.Output = db.tx {
        val site = movedSiteUri(params.site.value)
        requireServedPlace(SitePlace, viewer, site)
        val pageSize = Paging.clamp(params.limit, max = GetSiteVisits.MAX_LIMIT, default = Paging.DEFAULT_LIMIT)
        val rows = siteVisitRows(viewer, site, pageSize, params.cursor, params.sport)
        val next = nextCursor(rows, pageSize) { cursorOf(it[Activities.startedAt], it[Activities.uri]) }
        GetSiteVisits.Output(hydrate(rows, viewer), cursor = next)
    }

    /** [siteVisits] under the dive-named query released apps call, for a site of kind dive only. */
    suspend fun diveSiteDives(viewer: Did?, params: GetDiveSiteDives.Params): GetDiveSiteDives.Output =
        db.diveOnly(params.site) {
            val visits = siteVisits(viewer, GetSiteVisits.Params(site = params.site, limit = params.limit, cursor = params.cursor))
            GetDiveSiteDives.Output(visits.visits, cursor = visits.cursor)
        }

    /** The activity alone; its comments come from [comments]. `comments` is still written, empty, for clients from before that. */
    suspend fun activity(viewer: Did?, params: GetActivity.Params, features: Set<String> = emptySet()): GetActivity.Output {
        if (params.uri.collection == Nsid.FORMY_ACTIVITY) return sharedActivity(viewer, params.uri, features)
        return db.tx {
                // An activity the viewer may not see answers as if it didn't exist.
                val row =
                    Activities.selectAll().where { (Activities.uri eq params.uri.value) and visibleTo(viewer) }.singleOrNull()
                        ?: throw notFound()
                GetActivity.Output(hydrate(listOf(row), viewer, withTicks = true).single())
            }
            .let { GetActivity.Output(named(listOf(it.activity)).single(), comments = it.comments) }
    }

    /** [GetSharedCoreDeletes]: [viewer]'s own tombstones, the rkeys of their activities whose shared record another app deleted. */
    suspend fun sharedCoreDeletes(viewer: Did): GetSharedCoreDeletes.Output = db.tx {
        GetSharedCoreDeletes.Output(
            formyCoreDeletesOf(viewer, clock.now().toEpochMilliseconds()).map {
                SharedCoreDelete(rkey = it.rkey, seenAt = Instant.fromEpochMilliseconds(it.seenAt))
            },
        )
    }

    /**
     * [views] named after their transaction: each shared activity's app ([FormyClients.named]), and the app behind each owner's
     * [ActivityViewerState.sharedCore] (feed/formy-adoption), read again by activity URI and asked once per app.
     */
    private suspend fun named(views: List<ActivityView>): List<ActivityView> {
        val shared = formyClients.named(views)
        val cored = shared.filter { it.viewer?.sharedCore != null }.map { it.uri.value }
        if (cored.isEmpty() || formyClients == null) return shared
        val clientIds = db.tx { foreignCoresOf(cored) }
        val apps = formyClients.apps(clientIds.values)
        return shared.map { view ->
            val core = view.viewer?.sharedCore ?: return@map view
            val name = clientIds[view.uri.value]?.let(apps::get)?.name
            view.copy(viewer = view.viewer?.copy(sharedCore = core.copy(name = name)))
        }
    }

    /** Of [activityUris], those another app's shared record shares an rkey with, and that app's client id. */
    private fun JdbcTransaction.foreignCoresOf(activityUris: List<String>): Map<String, String> =
        FormyActivities.select(FormyActivities.activityUri, FormyActivities.clientId)
            .where { FormyActivities.activityUri inList activityUris }
            .mapNotNull { row -> row[FormyActivities.clientId]?.takeIf(formyForeignClient)?.let { row[FormyActivities.activityUri] to it } }
            .toMap()

    /** A shared activity, to a client that shows them, while none of the athlete's own stands for it (feed/formy-activities). */
    private suspend fun sharedActivity(viewer: Did?, uri: AtUri, features: Set<String>): GetActivity.Output {
        val view =
            if (!servesShared(features)) null
            else
                db.tx {
                    FormyActivities.selectAll()
                        .where { (FormyActivities.uri eq uri.value) and formyShownTo(viewer) }
                        .singleOrNull()
                        ?.let { formyViews(listOf(it), avatars).singleOrNull() }
                }
        return GetActivity.Output(named(listOf(view ?: throw notFound())).single())
    }

    /**
     * An activity's or a post's comments listed for the viewer ([commentsListedFor], the rule [hydrate] and [postViews] count by), oldest
     * first, in one of three modes: a page of threads ([threadPage]), the `uris` asked for, or with `root` a page of that thread's replies.
     * Comment keysets are on (created_at, uri) ascending, cursor `"<createdAt>::<uri>"`, taken from the last row read rather than the last
     * view built, since a view is built for every row read.
     */
    suspend fun comments(viewer: Did?, params: GetComments.Params): GetComments.Output = db.tx {
        val uris = params.uris
        if (uris != null && uris.size > GetComments.MAX_URIS)
            invalidRequest("At most ${GetComments.MAX_URIS} uris may be given, not ${uris.size}")
        if (uris != null && params.root != null) invalidRequest("uris and root can't be given together")
        val on = requireInteractable(params.uri, viewer)
        val athlete = on.author
        val listed = (Comments.subjectUri inList on.uris) and (on.subject.uri inList on.uris) and commentsListedFor(viewer, on.subject)
        val root = params.root
        when {
            uris != null -> {
                val rows = listedRows(on.subject, listed and (Comments.uri inList uris.map { it.value }))
                GetComments.Output(params.uri, comments = commentViews(rows, on.subject, viewer, athlete, avatars))
            }

            root != null -> {
                val pageSize = Paging.clamp(params.limit)
                val replies = (Comments.threadUri eq root.value) and (Comments.uri neq root.value)
                val rows =
                    listedRows(on.subject, listed and replies and keysetAfter(Comments.createdAt, Comments.uri, params.cursor), pageSize)
                val next = nextCursor(rows, pageSize, ::commentCursor)
                GetComments.Output(params.uri, comments = commentViews(rows, on.subject, viewer, athlete, avatars), cursor = next)
            }

            else -> threadPage(params, avatars, listed, athlete, on.subject, viewer)
        }
    }

    /**
     * Athletes who liked an activity or a post, each once (a repo may hold duplicate like records), most recent like first, counting only
     * givers who may see it now ([admittedLikes]). Keyset pagination over authors on (latest indexed_at, author_did) descending; cursor is
     * `"<indexedAt>::<authorDid>"`.
     */
    suspend fun likes(viewer: Did?, params: GetLikes.Params): GetLikes.Output = db.tx {
        // A subject the viewer may not see answers as if it didn't exist, revealing none of its likes.
        val on = requireInteractable(params.uri, viewer)
        val listed = (Likes.subjectUri inList on.uris) and (on.subject.uri inList on.uris) and likesShownTo(viewer, on.subject)
        val (likers, next) =
            latestAuthorsPage(admittedLikes(on.subject), Likes.authorDid, Likes.indexedAt, listed, params.limit, params.cursor)
        GetLikes.Output(params.uri, likes = likers, cursor = next)
    }

    /**
     * [GetReposts]: who reposted a post the viewer may see (feed/reposts), most recently indexed first, by the rule its `repostCount`
     * counts by; `NotFound` for a post they may not see and for anything but a post.
     */
    suspend fun reposts(viewer: Did?, params: GetReposts.Params): GetReposts.Output = db.tx {
        if (Subject.of(params.uri) != Subject.POST) throw postNotFound()
        requireVisiblePost(params.uri.value, viewer)
        val listed = (Reposts.subjectUri eq params.uri.value) and repostsShownTo(viewer)
        val (reposters, next) =
            latestAuthorsPage(admittedReposts(), Reposts.authorDid, Reposts.indexedAt, listed, params.limit, params.cursor)
        GetReposts.Output(params.uri, reposts = reposters, cursor = next)
    }

    /**
     * A page of the [author]s of the rows of [rows] that [listed] admits, each once, by their latest [indexedAt], newest first. Keyset on
     * (latest indexed_at, author_did) descending; the cursor is `"<indexedAt>::<authorDid>"`. [listed] is the whole privacy rule: the
     * caller's.
     */
    @Suppress("LongParameterList") // The table's two columns, the caller's rule and the page.
    private fun JdbcTransaction.latestAuthorsPage(
        rows: ColumnSet,
        author: Column<String>,
        indexedAt: Column<Long>,
        listed: Op<Boolean>,
        limit: Int?,
        cursor: String?,
    ): Pair<List<ProfileViewBasic>, String?> {
        val pageSize = Paging.clamp(limit)
        val latest = indexedAt.max()
        val page =
            rows
                .select(author, latest)
                .where { listed }
                .groupBy(author)
                .having { havingBefore(latest, author, cursor) }
                .orderBy(latest to SortOrder.DESC, author to SortOrder.DESC)
                .limit(pageSize)
                .toList()
        val next = nextCursor(page, pageSize) { cursorOf(it[latest], it[author]) }
        val profiles = basicProfiles(page.map { it[author] }, avatars)
        return page.mapNotNull { profiles[it[author]] } to next
    }

    /**
     * [GetQuotes]: quotes of a post the viewer may see (feed/quote-posts), newest first by feed position, by the rule its `quoteCount`
     * counts by; `NotFound` for a post they may not see and for anything but a post.
     */
    suspend fun quotes(viewer: Did?, params: GetQuotes.Params): GetQuotes.Output = db.tx {
        if (Subject.of(params.uri) != Subject.POST) throw postNotFound()
        requireVisiblePost(params.uri.value, viewer)
        val pageSize = Paging.clamp(params.limit)
        val rows = postPage((Posts.quotedUri eq params.uri.value) and postRows(viewer), pageSize, params.cursor)
        val next = nextCursor(rows, pageSize) { cursorOf(it[Posts.sortAt], it[Posts.uri]) }
        GetQuotes.Output(postViews(rows, viewer, avatars), cursor = next)
    }

    suspend fun profile(viewer: Did?, actor: String): ProfileView = db.tx {
        // Silent: an athlete who blocks the viewer, or whose account isn't served, answers exactly as an unknown one. So does one whose
        // profile record is taken down, except to itself.
        val did =
            resolveShownActor(viewer, actor)?.takeUnless { viewer?.value != it && isProfileTakenDown(it) }
                ?: throw XrpcError(HttpStatusCode.BadRequest.value, "ProfileNotFound", "Unknown actor $actor")
        val row = Actors.selectAll().where { Actors.did eq did }.single()
        val identity = shownIdentity(IdentityOf(did, row[Actors.handle], row[Actors.displayName]))
        val paused = identity.pausedFor(did, viewer)
        ProfileView(
            did = Did(row[Actors.did]),
            handle = Handle(row[Actors.handle]),
            displayName = identity.name,
            description = row[Actors.description],
            descriptionFacets = servedMentions(listOf(row), BioText, viewer)[did],
            avatar = avatars.url(did, row[Actors.avatarCid]),
            details = publicDetails(row),
            units = row[Actors.units],
            followPolicy = row[Actors.followPolicy] ?: FollowPolicy.OPEN,
            sports = ProfileSportRules.decodeSports(row[Actors.sports]),
            createdAt = row[Actors.profileCreatedAt]?.let(Instant::fromEpochMilliseconds),
            // A member counts only as its combined activity.
            activitiesCount =
                Activities.selectAll()
                    .where {
                        (Activities.authorDid eq did) and countedActivityRows(viewer)
                    }
                    .count(),
            followersCount = Follows.selectAll().where { (Follows.subjectDid eq did) and followShownTo(viewer, Follows.authorDid) }.count(),
            followsCount = Follows.selectAll().where { (Follows.authorDid eq did) and followShownTo(viewer, Follows.subjectDid) }.count(),
            viewer = viewer?.let { v -> viewerState(v.value, did) },
            labels = profileLabels(did),
            organization =
                stewards
                    ?.run { organizationProfileOf(did, viewer) }
                    ?.copy(
                        verifiedBy = identity.verifiedBy,
                        verificationPaused = paused,
                        nameReserved = identity.nameReserved,
                        vouched = vouchedCounts(listOf(did))[did],
                    ),
            verifiedBy = identity.verifiedBy,
            verificationPaused = paused,
            nameReserved = identity.nameReserved,
            // Their own Bluesky choice (profile/signed-out-visibility), for their Settings alone.
            signedOutLabel = row[Actors.bskyNoUnauthenticated].takeIf { it && viewer?.value == did },
        )
    }

    /**
     * Keyset pagination on ([sort], uri) descending: the feed position for the timeline, the start for an athlete's activities
     * (feed/timeline-order). Cursor is `"<sort>::<uri>"`.
     */
    @Suppress("LongParameterList") // The filter, the page, the viewer, the order, and shared activities to merge in.
    private fun JdbcTransaction.activityPage(
        filter: Op<Boolean>,
        limit: Int?,
        cursor: String?,
        viewer: Did?,
        sort: Column<Long> = Activities.sortAt,
        shared: SharedRows? = null,
    ): Pair<List<ActivityView>, String?> {
        val pageSize = Paging.clamp(limit)
        val rows = Activities.selectAll().keysetPage(filter and feedRows(viewer), sort, Activities.uri, cursor, pageSize).toList()
        if (shared == null) {
            val next = nextCursor(rows, pageSize) { cursorOf(it[sort], it[Activities.uri]) }
            return hydrate(rows, viewer) to next
        }
        // Shared activities merge in on the same keyset: their URIs are in another collection, so the order stays total.
        val sharedEntries = sharedEntries(shared, pageSize, cursor)
        val entries = (rows.map { PageEntry(it[sort], it[Activities.uri], it) } + sharedEntries).sortedWith(PageEntry.order)
        val page = entries.take(pageSize)
        val views = activityViewsOf(page, viewer)
        val next = mergedNextCursor(entries, pageSize, listOf(rows.size, sharedEntries.size)) { cursorOf(it.sort, it.key) }
        return page.mapNotNull { views[it.key] } to next
    }

    /**
     * Shared activities for a client sending [features] ([servesShared]), else null: those [rows] admits that [filter] passes on their
     * columns ([FormyColumns]), ordered by [sort].
     */
    private fun sharedRows(
        features: Set<String>,
        rows: Op<Boolean>,
        sort: Column<Long>,
        filter: (FeedColumns) -> Op<Boolean>,
    ): SharedRows? = if (!servesShared(features)) null else SharedRows(rows and filter(FormyColumns), sort)

    /** A keyset page of the shared activities [shared] admits, as entries to merge into a page of activities (feed/formy-activities). */
    private fun sharedEntries(shared: SharedRows, pageSize: Int, cursor: String?): List<PageEntry> =
        FormyActivities.selectAll().keysetPage(shared.filter, shared.sort, FormyActivities.uri, cursor, pageSize).map {
            PageEntry(it[shared.sort], it[FormyActivities.uri], SharedRow(it))
        }

    /** Views of [page]'s activities and shared activities, by URI; its other entries (posts, reposts, cards) have none here. */
    private fun JdbcTransaction.activityViewsOf(page: List<PageEntry>, viewer: Did?): Map<String, ActivityView> =
        (hydrate(page.mapNotNull { it.row as? ResultRow }, viewer) + formyViews(page.mapNotNull { (it.row as? SharedRow)?.row }, avatars))
            .associateBy { it.uri.value }

    /**
     * Views of activity [rows] as [viewer] sees them, photo links signed for [mediaViewer] (a moderator reading as the athlete), with the
     * ticks the viewer may see summarised ([ticksOf]) and, [withTicks] (`getActivity` alone, climbing/route-ticks), listed.
     */
    @Suppress("LongMethod") // One view's fields, each read for the whole page and judged for the viewer.
    internal fun JdbcTransaction.hydrate(
        rows: List<ResultRow>,
        viewer: Did?,
        mediaViewer: Did? = viewer,
        withTicks: Boolean = false,
    ): List<ActivityView> {
        if (rows.isEmpty()) return emptyList()
        val uris = rows.map { it[Activities.uri] }
        val authors = basicProfiles(rows.map { it[Activities.authorDid] }, avatars)
        val members = membersOf(uris, viewer)
        val combinedInto = combinedIntoShownTo(uris, viewer)
        // A combined activity's likes and comments include its members': each subject counts toward the activity it's shown as.
        val countedAs = uris.associateWith { it } + members.flatMap { (combined, its) -> its.map { it.uri.value to combined } }
        // Every row is one the viewer may see, and members share their combined activity's visibility, so a like counts once its giver
        // may see the activity too.
        val likes = likeCounts(Subject.ACTIVITY, countedAs, viewer)
        val comments = commentCounts(Subject.ACTIVITY, countedAs, viewer)
        val viewerLikes = viewer?.let { viewerLikes(it, uris) }.orEmpty()

        val recordings =
            recordingsOf(
                rows.filter { it[Activities.recordingOf] == null }.associate { it[Activities.uri] to it[Activities.visibility] },
                viewer,
            )
        val details = detailsOf(uris, viewer)
        val gear = gearOf(uris, viewer, mediaUrls, mediaViewer)
        val labels = labelViews(rows.associate { it[Activities.uri] to it[Activities.cid] })
        val partners = partnersOf(uris, viewer, avatars)
        val marks = pageHighlights(uris)
        val sites = sitesOf(uris, viewer).mapValues { (uri, visited) -> marks.marked(uri, visited) }
        val ticks = ticksOf(uris, viewer, marks.of(HighlightKind.HARDEST_SEND))
        val highlights = highlightsOf(marks, viewer, sites, ticks)
        val clubEvents = viewer?.let { clubEventsOf(uris, it) }.orEmpty()
        // The author's own races, on getActivity alone (segments/race-boards).
        val races =
            if (!withTicks || viewer == null) emptyMap()
            else ownRacesOf(viewer, rows.filter { it[Activities.authorDid] == viewer.value }.map { it[Activities.uri] })
        // Served wherever its activity is, whatever its goal's tier: these rows are already ones the viewer may see.
        val goalsMet = goalMetMarksOf(uris)
        // Only the author learns that another app keeps a copy at their activity's rkey; named after the transaction ([named]).
        val sharedCores =
            viewer
                ?.let { v -> foreignCoresOf(rows.filter { it[Activities.authorDid] == v.value }.map { it[Activities.uri] }).keys }
                .orEmpty()

        val records = rows.associate { it[Activities.uri] to AtJson.decodeFromString(ActivityRecord.serializer(), it[Activities.record]) }
        val mentions = descriptionMentions(records, viewer)

        return rows.mapNotNull { row ->
            val uri = row[Activities.uri]
            val record = records.getValue(uri)
            val visibility = row[Activities.visibility]
            ActivityView(
                    uri = AtUri(uri),
                    cid = Cid(row[Activities.cid]),
                    author = authors[row[Activities.authorDid]] ?: return@mapNotNull null,
                    // A moderator reads as the athlete, and isn't them.
                    record = record.servedTo(mediaViewer, row[Activities.authorDid]),
                    descriptionFacets = mentions[uri],
                    likeCount = likes[uri] ?: 0,
                    commentCount = comments[uri] ?: 0,
                    indexedAt = Instant.fromEpochMilliseconds(row[Activities.indexedAt]),
                    visibility = visibility,
                    viewer =
                        viewer?.let {
                            ActivityViewerState(
                                like = viewerLikes[uri]?.let(::AtUri),
                                sharedCore = SharedCore(public = true).takeIf { uri in sharedCores },
                                races = races[uri],
                            )
                        },
                    recordings = recordings[uri],
                    members = members[uri],
                    combinedInto = combinedInto[uri]?.let(::AtUri),
                    media = mediaViews(mediaUrls, row[Activities.authorDid], record.media, visibility, mediaViewer),
                    details = details[uri],
                    labels = labels[uri],
                    group = partners[uri],
                    clubEvent = clubEvents[uri],
                    goalsMet = goalsMet[uri],
                    highlights = highlights[uri],
                    ticks = ticks[uri]?.views?.takeIf { withTicks && it.isNotEmpty() },
                    tickSummary = ticks[uri]?.summary,
                )
                .withGearOnly(gear[uri])
                .withSite(sites[uri])
                .let { withSiteSession(it, row, viewer, withTicks) }
        }
    }

    /**
     * Each of [primaries]' other recordings, oldest first, given each primary's visibility: a recording counts only at its primary's
     * visibility, so it never shows anyone more than the primary does, and only while it's [served] to [viewer] (a taken-down recording is
     * listed only to its author). It must also be [visibleTo] the viewer: the indexer keeps `recording_of` only within one author, so at
     * the primary's tier that always holds, but the read doesn't rest on that.
     */
    private fun JdbcTransaction.recordingsOf(primaries: Map<String, String>, viewer: Did?): Map<String, List<RecordingView>> =
        if (primaries.isEmpty()) {
            emptyMap()
        } else {
            Activities.select(Activities.uri, Activities.recordingOf, Activities.startedAt, Activities.record, Activities.visibility)
                .where { (Activities.recordingOf inList primaries.keys) and visibleTo(viewer) }
                .orderBy(Activities.startedAt to SortOrder.ASC, Activities.uri to SortOrder.ASC)
                .filter { primaries[it[Activities.recordingOf]] == it[Activities.visibility] }
                .groupBy({ it[Activities.recordingOf].orEmpty() }) {
                    val record = AtJson.decodeFromString(ActivityRecord.serializer(), it[Activities.record])
                    RecordingView(
                        AtUri(it[Activities.uri]),
                        startedAt = Instant.fromEpochMilliseconds(it[Activities.startedAt]),
                        device = record.device?.take(MAX_DEVICE_LENGTH),
                    )
                }
        }
}

/**
 * The activity rows feeds show [viewer]: those they may see, not hidden from them by a label, and not shown as another activity. A people
 * list's latest activity ([latestActivities]) follows it too, so a list row never shows an activity a feed leaves out.
 */
internal fun feedRows(viewer: Did?): Op<Boolean> = listedActivityRows(viewer) and shownInFeeds()

/**
 * [feedRows] for the unfiltered timeline, whose rows are already limited to the viewer and their effective follows: [timelineVisibleTo] in
 * place of [visibleTo] (timeline-at-scale D3).
 */
private fun timelineFeedRows(viewer: Did): Op<Boolean> =
    listedActivityRows(viewer, visible = if (TimelineWalk.scopedAdmits) timelineVisibleTo(viewer) else visibleTo(viewer)) and shownInFeeds()

/**
 * The activity rows a list or count may show [viewer]: those they may see ([visibleTo]) and not hidden from them by a label on the activity
 * or its athlete ([unhidden], their own excepted). Feeds also leave out recordings and members ([feedRows]). [visible] replaces [visibleTo]
 * only with a rule that admits the same rows over the caller's rows, such as the timeline's [timelineVisibleTo].
 */
internal fun listedActivityRows(
    viewer: Did?,
    viewerSets: Boolean = false,
    visible: Op<Boolean> = visibleTo(viewer, viewerSets = viewerSets),
): Op<Boolean> = visible and unhidden(viewer, Activities.authorDid, Activities.uri)

/**
 * The activity rows a total counts for [viewer]: those a list may show them ([listedActivityRows]), less the members of a combined activity
 * ([isMember]), which count as that one. A profile's `activitiesCount` and a gear item's usage count by it.
 */
internal fun countedActivityRows(viewer: Did?): Op<Boolean> = listedActivityRows(viewer) and not(isMember())

/**
 * Leaves out a member of a combined activity ([isMember]): the feed shows the combined activity, listing its members. Leaves out another
 * recording of an activity that's indexed, is an activity in its own right and has the same visibility too: the feed shows that one,
 * listing its recordings. A recording whose activity is gone, is itself a recording, or is at another visibility shows on its own.
 */
private fun shownInFeeds(): Op<Boolean> = standsAlone()

class XrpcError(val status: Int, val error: String, override val message: String, override val cause: Throwable? = null) :
    Exception(message, cause)

/**
 * The indexer kept only photos it can serve (see `Indexer.boundedPhotos`). A non-public activity's photos get URLs signed for [viewer];
 * with no viewer (or no way to sign) they're left out.
 */
private fun mediaViews(
    urls: MediaUrls,
    author: String,
    media: List<ActivityMedia>?,
    visibility: String,
    viewer: Did?,
): List<ActivityMediaView>? =
    imageViews(media?.filterIsInstance<ActivityMedia.Image>()) { cid -> urls.forTier(author, cid, visibility, viewer) }

/** Views of stored [images], each with the URL [urlOf] gives its blob CID: an image it gives none is left out, and none at all is null. */
internal fun imageViews(images: List<ActivityMedia.Image>?, urlOf: (cid: String) -> String?): List<ActivityMediaView.Image>? =
    images
        ?.mapNotNull { photo ->
            urlOf(photo.image.ref.link)?.let { ActivityMediaView.Image(fullsize = it, alt = photo.alt, aspectRatio = photo.aspectRatio) }
        }
        ?.ifEmpty { null }

/**
 * The optional filters `getTimeline` and `getAuthorActivities` share: any of [types] (a sport matches every sub-sport, `sport:subSport`
 * only that pair), started in [since, until). Untrusted input, so it is capped and validated before any query.
 */
private fun feedFilter(types: List<String>?, since: Instant?, until: Instant?, columns: FeedColumns): Op<Boolean> {
    val tokens = types.orEmpty()
    if (tokens.size > FeedFilterParams.MAX_TYPES) invalidRequest("At most ${FeedFilterParams.MAX_TYPES} types")
    val typeOps = tokens.map { token ->
        val parts = token.split(FeedFilterParams.TYPE_SEPARATOR)
        if (token.length > FeedFilterParams.MAX_TYPE_LENGTH || parts.size > 2 || parts.any { it.isEmpty() }) {
            invalidRequest("Malformed type: expected 'sport' or 'sport:subSport'")
        }
        if (parts.size == 1) columns.sport eq parts[0] else (columns.sport eq parts[0]) and (columns.subSport eq parts[1])
    }
    if (since != null && until != null && until <= since) invalidRequest("until must be after since")
    return listOfNotNull(
            typeOps.reduceOrNull { a, b -> a or b },
            since?.let { columns.startedAt greaterEq it.toEpochMilliseconds() },
            until?.let { columns.startedAt less it.toEpochMilliseconds() },
        )
        .fold(Op.TRUE) { acc: Op<Boolean>, op -> acc and op }
}

/**
 * What [subject]'s likes and comments are on, by [author], counting those on [uris]: the subject itself, and a combined activity's members.
 */
internal class Interactable(val subject: Subject, val author: String, val uris: List<String>)

/**
 * The activity or post [uri] names, as its likes and comments are read: `NotFound` when the viewer may not see it, as if it didn't exist,
 * and for anything else, which has none. A combined activity's likes and comments include those on its members.
 */
internal fun JdbcTransaction.requireInteractable(uri: AtUri, viewer: Did?): Interactable =
    when (Subject.of(uri)) {
        Subject.ACTIVITY ->
            Interactable(Subject.ACTIVITY, requireVisibleActivity(uri.value, viewer), interactionSubjects(uri.value, viewer))
        Subject.POST -> Interactable(Subject.POST, requireVisiblePost(uri.value, viewer), listOf(uri.value))
        Subject.THREAD -> Interactable(Subject.THREAD, requireVisibleThread(uri.value, viewer), listOf(uri.value))
        null -> throw notFound()
    }

/** The athlete whose activity [uri] is; [notFound] when the viewer may not see it, as if it didn't exist. */
internal fun JdbcTransaction.requireVisibleActivity(uri: String, viewer: Did?): String =
    Activities.select(Activities.authorDid)
        .where { (Activities.uri eq uri) and visibleTo(viewer) }
        .singleOrNull()
        ?.get(Activities.authorDid) ?: throw notFound()

private fun notFound() = notFound("Activity not found")

/** A post's row among the timeline's entries, told apart from an activity's [ResultRow]. */
private class PostRow(val row: ResultRow)

/**
 * One entry of a page merged from several keyset reads on ([sort], [key]) descending: an activity's [ResultRow], a [SharedRow], a
 * [PostRow], a [RepostRow] or a [CardBatch] as its [row].
 */
private data class PageEntry(val sort: Long, val key: String, val row: Any) {
    companion object {
        /** The merged page's order, the keyset's: [sort], then [key], descending. */
        val order: Comparator<PageEntry> = compareByDescending<PageEntry> { it.sort }.thenByDescending { it.key }
    }
}

/** A shared activity's row among a page's entries (feed/formy-activities). */
private class SharedRow(val row: ResultRow)

/** Shared activities to merge into a page: those [filter] admits, ordered by [sort] as the page's activities are by theirs. */
private class SharedRows(val filter: Op<Boolean>, val sort: Column<Long>)

/** The columns [feedFilter] reads: an activity's, or a shared activity's. */
private class FeedColumns(val sport: Column<String>, val subSport: Column<String?>, val startedAt: Column<Long>)

private val ActivityColumns = FeedColumns(Activities.sport, Activities.subSport, Activities.startedAt)
private val FormyColumns = FeedColumns(FormyActivities.sport, FormyActivities.subSport, FormyActivities.startedAt)

/** A repost's row, joined to its post's, among the timeline's entries (feed/reposts). */
private class RepostRow(val row: ResultRow)

/**
 * The timeline's posts (feed/posts): its own post [rows], the [authors] whose posts it holds as themselves, and the athletes [followed],
 * whose reposts it holds too (feed/reposts).
 */
private class TimelinePosts(val rows: Op<Boolean>, val authors: Op<Boolean>, val followed: FollowSet)
