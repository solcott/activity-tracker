package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ClubPins
import io.github.solcott.activitytracker.appview.db.ClubThreads
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.greatest
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.EMBED_ACTIVITY
import io.github.solcott.activitytracker.appview.index.EMBED_DIVE_SITE
import io.github.solcott.activitytracker.appview.index.EMBED_SEGMENT
import io.github.solcott.activitytracker.appview.index.EMBED_SITE
import io.github.solcott.activitytracker.appview.index.IMAGES
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ClubThreadEmbedView
import io.github.solcott.activitytracker.lexicon.app.ClubThreadView
import io.github.solcott.activitytracker.lexicon.app.ClubThreadViewerState
import io.github.solcott.activitytracker.lexicon.app.GetThread
import io.github.solcott.activitytracker.lexicon.app.GetThreads
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.clampText
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.Coalesce
import org.jetbrains.exposed.v1.core.Expression
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.longLiteral
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.core.notInList
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * Club discussions (clubs/club-discussions): `club.getThreads` and `club.getThread`. Both are read only by viewers who may read the club's
 * feed (clubs/club-feed, [requireDiscussionReader]); threads by athletes in a block with the viewer, or muted by them, are left out, and
 * comments and likes are counted by the thread rules in `Subject.kt` and `CommentQueries.kt`, so counts match `getComments`. An embed is
 * shown only while the viewer may see what it names, else as unavailable.
 */
class ClubDiscussionViews(
    private val db: Database,
    private val views: Views,
    private val avatars: AvatarUrls,
    private val media: MediaUrls,
) {
    /**
     * Pinned threads first, newest pin first, then the rest by last activity (the later of indexing and the newest comment the viewer is
     * shown), newest first. Cursor `"p::<pinTime>::<uri>"` while in the pinned ones, `"a::<lastActivity>::<uri>"` after.
     */
    suspend fun threads(viewer: Did, params: GetThreads.Params): GetThreads.Output = db.tx {
        val club = requireDiscussionReader(params.club.value, viewer)[Clubs.did]
        val pageSize = Paging.clamp(params.limit)
        val cursor = params.cursor?.let { cursorParts(it, 2) }
        val phase = cursor?.get(0)
        val rest = cursor?.get(1)
        val listed = (ClubThreads.clubDid eq club) and threadsListedTo(viewer)
        val pins = pinsOf(club)
        val page = mutableListOf<Pair<ResultRow, String>>()
        // Each unpinned thread's last activity, read with the page, so its views don't read it again.
        val lastKnown = mutableMapOf<String, Long>()
        if (phase != ACTIVITY_PHASE) {
            val after = rest?.let(::parseCursor)
            val pinned =
                ClubThreads.selectAll()
                    .where { listed and (ClubThreads.uri inList pins.keys) }
                    .map { it to pins.getValue(it[ClubThreads.uri]) }
                    .sortedWith(compareByDescending<Pair<ResultRow, Pin>> { it.second.at }.thenByDescending { it.first[ClubThreads.uri] })
                    .filter { (row, pin) ->
                        after.admitsBefore(pin.at, row[ClubThreads.uri])
                    }
            pinned.take(pageSize).forEach { (row, pin) -> page += row to cursorOf(PINNED_PHASE, pin.at, row[ClubThreads.uri]) }
        }
        if (page.size < pageSize) {
            val last = lastActivity()
            val unpinned =
                threadsWithComments(viewer)
                    .select(ClubThreads.uri, ClubThreads.indexedAt, last)
                    .where { listed and (ClubThreads.uri notInList pins.keys) }
                    .groupBy(ClubThreads.uri, ClubThreads.indexedAt)
                    .having { havingBefore(last, ClubThreads.uri, rest.takeIf { phase == ACTIVITY_PHASE }) }
                    .orderBy(last to SortOrder.DESC, ClubThreads.uri to SortOrder.DESC)
                    .limit(pageSize - page.size)
                    .map { it[ClubThreads.uri] to (it[last] ?: it[ClubThreads.indexedAt]) }
            val rows =
                ClubThreads.selectAll().where { ClubThreads.uri inList unpinned.map { it.first } }.associateBy { it[ClubThreads.uri] }
            unpinned.forEach { (uri, at) -> rows[uri]?.let { page += it to cursorOf(ACTIVITY_PHASE, at, uri) } }
            lastKnown += unpinned
        }
        val next = nextCursor(page, pageSize) { it.second }
        GetThreads.Output(threadViews(page.map { it.first }, viewer, pins, whole = false, lastKnown), cursor = next)
    }

    /** One thread with its whole text; `NotFound` to a viewer who may not read its club's discussions, as if it didn't exist. */
    suspend fun thread(viewer: Did, params: GetThread.Params): GetThread.Output = db.tx {
        requireVisibleThread(params.uri.value, viewer)
        val row = ClubThreads.selectAll().where { ClubThreads.uri eq params.uri.value }.single()
        GetThread.Output(threadViews(listOf(row), viewer, pinsOf(row[ClubThreads.clubDid]), whole = true).single())
    }

    @Suppress("LongMethod") // One view's fields, each judged for the viewer.
    private fun JdbcTransaction.threadViews(
        rows: List<ResultRow>,
        viewer: Did,
        pins: Map<String, Pin>,
        whole: Boolean,
        lastKnown: Map<String, Long> = emptyMap(),
    ): List<ClubThreadView> {
        if (rows.isEmpty()) return emptyList()
        val uris = rows.map { it[ClubThreads.uri] }
        val last = lastKnown + lastActivities(uris.filter { it !in lastKnown }, viewer)
        val countedAs = uris.associateWith { it }
        val replies = commentCounts(Subject.THREAD, countedAs, viewer)
        val likes = likeCounts(Subject.THREAD, countedAs, viewer)
        val viewerLikes = viewerLikes(viewer, uris)
        val authors = basicProfiles(rows.map { it[ClubThreads.authorDid] }, avatars)
        val embeds = embedsOf(rows, viewer)
        val labels =
            clubRecordLabels(
                rows.associate {
                    it[ClubThreads.uri] to HeldClubRecord(it[ClubThreads.cid], it[ClubThreads.origin], it[ClubThreads.authorDid])
                },
                viewer,
            )
        // A thread the club took down keeps its place for members, with nothing of what it said; its author still sees it whole.
        val blankedUris =
            rows
                .filter { it[ClubThreads.authorDid] != viewer.value }
                .map { it[ClubThreads.uri] }
                .filterTo(mutableSetOf()) { uri -> labels[uri].orEmpty().any { it.value == LabelValues.TAKEDOWN } }
        val texts =
            rows
                .filter { it[ClubThreads.uri] !in blankedUris }
                .mapNotNull { row -> row[ClubThreads.text]?.let { row to it } }
                .associate { (row, text) ->
                    val shown = if (whole) text else ActivityRecord.clampText(text, LIST_TEXT_GRAPHEMES)
                    row[ClubThreads.uri] to
                        WrittenText(row[ClubThreads.authorDid], shown, row[ClubThreads.facets], club = row[ClubThreads.clubDid])
                }
        val mentions = servedMentions(texts, viewer)
        return rows.map { row ->
            val uri = row[ClubThreads.uri]
            val author = row[ClubThreads.authorDid]
            val blanked = uri in blankedUris
            ClubThreadView(
                uri = AtUri(uri),
                cid = Cid(row[ClubThreads.cid]),
                club = Did(row[ClubThreads.clubDid]),
                author = authors[author] ?: unknownProfile(author),
                title = if (blanked) "" else row[ClubThreads.title],
                createdAt = Instant.fromEpochMilliseconds(row[ClubThreads.createdAt]),
                indexedAt = Instant.fromEpochMilliseconds(row[ClubThreads.indexedAt]),
                lastActivity = Instant.fromEpochMilliseconds(last[uri] ?: row[ClubThreads.indexedAt]),
                text = texts[uri]?.text,
                facets = mentions[uri],
                images = if (blanked) null else imagesOf(row, viewer),
                embed = if (blanked) null else embeds[uri],
                replyCount = replies[uri] ?: 0,
                likeCount = likes[uri] ?: 0,
                viewer = ClubThreadViewerState(like = viewerLikes[uri]?.let(::AtUri)),
                pin = pins[uri]?.kind,
                labels = labels[uri],
            )
        }
    }

    /** Each thread's last activity for [viewer]: the later of its indexing and the newest comment on it they're shown. */
    private fun lastActivities(uris: List<String>, viewer: Did): Map<String, Long> {
        if (uris.isEmpty()) return emptyMap()
        val last = lastActivity()
        return threadsWithComments(viewer)
            .select(ClubThreads.uri, ClubThreads.indexedAt, last)
            .where { ClubThreads.uri inList uris }
            .groupBy(ClubThreads.uri, ClubThreads.indexedAt)
            .associate { it[ClubThreads.uri] to (it[last] ?: it[ClubThreads.indexedAt]) }
    }

    /** Photos through the space media route, signed for [viewer] (one route for every discussion space, public or not). */
    private fun imagesOf(row: ResultRow, viewer: Did): List<ActivityMediaView.Image>? =
        imageViews(row[ClubThreads.images]?.let { AtJson.decodeFromString(IMAGES, it) }) { cid ->
            media.privateUrl(row[ClubThreads.authorDid], cid, viewer)
        }

    /**
     * Each embed as [viewer] may see it now: the activity, segment or dive site's view, or unavailable (also for a kind this AppView can't
     * show), saying nothing of what it was.
     */
    private fun JdbcTransaction.embedsOf(rows: List<ResultRow>, viewer: Did): Map<String, ClubThreadEmbedView> {
        val named = rows.filter { it[ClubThreads.embedKind] != null }
        if (named.isEmpty()) return emptyMap()
        val byKind = named.groupBy({ it[ClubThreads.embedKind] }) { it[ClubThreads.embedUri] }.mapValues { it.value.filterNotNull() }
        val activityRows =
            byKind[EMBED_ACTIVITY]
                ?.takeIf { it.isNotEmpty() }
                ?.let { Activities.selectAll().where { (Activities.uri inList it) and visibleTo(viewer) }.toList() }
                .orEmpty()
        val activities = with(views) { hydrate(activityRows, viewer) }.associateBy { it.uri.value }
        val segments = byKind[EMBED_SEGMENT]?.let { segmentsAmong(it, viewer) }.orEmpty()
        val sites = (byKind[EMBED_SITE].orEmpty() + byKind[EMBED_DIVE_SITE].orEmpty()).let { sitesAmong(it, viewer) }
        return named.associate { row ->
            val uri = row[ClubThreads.embedUri]
            val view =
                when (row[ClubThreads.embedKind]) {
                    EMBED_ACTIVITY -> activities[uri]?.let { ClubThreadEmbedView.Activity(it) }
                    EMBED_SEGMENT -> segments[uri]?.let { ClubThreadEmbedView.Segment(it) }
                    EMBED_SITE -> sites[uri]?.let { ClubThreadEmbedView.Site(it) }
                    // A released app's embed of a dive site, served as it reads it while the site is still of kind dive.
                    EMBED_DIVE_SITE -> sites[uri]?.asDiveSiteBasic()?.let { ClubThreadEmbedView.DiveSite(it) }
                    else -> null
                }
            row[ClubThreads.uri] to (view ?: ClubThreadEmbedView.Unavailable())
        }
    }

    /** A club's pin, as the latest `club.pin` on a thread says it. */
    private class Pin(val kind: String, val at: Long)

    /** [club]'s pinned threads: the latest pin on each, by subject URI. */
    private fun pinsOf(club: String): Map<String, Pin> =
        ClubPins.selectAll()
            .where { ClubPins.clubDid eq club }
            .orderBy(ClubPins.indexedAt to SortOrder.ASC, ClubPins.uri to SortOrder.ASC)
            .associate { it[ClubPins.subjectUri] to Pin(it[ClubPins.kind], it[ClubPins.indexedAt]) }

    private companion object {
        const val PINNED_PHASE = "p"
        const val ACTIVITY_PHASE = "a"

        /** How much of a thread's text a list shows. */
        const val LIST_TEXT_GRAPHEMES = 280

        /** The later of a thread's indexing and its newest comment in [threadsWithComments]. */
        fun lastActivity() = greatest<Long?>(ClubThreads.indexedAt, Coalesce(Comments.indexedAt.max(), longLiteral(0)))

        /** Threads, each with the comments on it [viewer] is shown, if any (the rule `getComments` lists by). */
        fun threadsWithComments(viewer: Did) =
            ClubThreads.join(
                Comments,
                JoinType.LEFT,
                ClubThreads.uri,
                Comments.subjectUri,
                additionalConstraint = { commentsVisibleTo(viewer, Subject.THREAD) },
            )
    }
}

/**
 * Threads [viewer] is shown: by an author in no block with them, not muted by them, and not taken down, nor by an account the club took
 * down (clubs/club-moderation), which only its author still sees.
 */
internal fun threadsListedTo(viewer: Did?): Op<Boolean> =
    recordListedTo(viewer, ClubThreads.authorDid, ClubThreads.uri, ClubThreads.cid) and
        clubAccountServed(viewer, ClubThreads.clubDid, ClubThreads.authorDid)

/**
 * The author of the thread [uri], if [viewer] may read its club's discussions and is shown it ([threadsListedTo]); otherwise `NotFound`, as
 * if it didn't exist.
 */
internal fun JdbcTransaction.requireVisibleThread(uri: String, viewer: Did?): String =
    threadsShownTo(viewer, ClubThreads.authorDid) { ClubThreads.uri eq uri }.singleOrNull()?.get(ClubThreads.authorDid)
        ?: throw notFound("Thread not found")

/**
 * The threads [where] picks that [viewer] is shown: listed to them ([threadsListedTo]) in a club whose discussions they may read
 * ([readsDiscussion]). Each row holds [columns] and the thread's club. The one rule for "may see this thread", whatever asks it.
 */
internal fun JdbcTransaction.threadsShownTo(viewer: Did?, vararg columns: Expression<*>, where: () -> Op<Boolean>): Sequence<ResultRow> {
    val rows =
        ClubThreads.select((listOf<Expression<*>>(ClubThreads.clubDid) + columns).distinct())
            .where { where() and threadsListedTo(viewer) }
            .toList()
    val clubs = rows.mapTo(mutableSetOf()) { it[ClubThreads.clubDid] }
    val read =
        if (viewer != null && clubs.size > 1) discussionsReadBy(viewer).toSet()
        else clubs.filterTo(mutableSetOf()) { readsDiscussion(it, viewer) }
    return rows.asSequence().filter { it[ClubThreads.clubDid] in read }
}
