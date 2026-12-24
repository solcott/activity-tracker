package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.Comments
import io.github.solcott.activitytracker.appview.db.PathSegments
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.SegmentEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.SiteVisits
import io.github.solcott.activitytracker.appview.db.Sites
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.LIVE_STATUSES
import io.github.solcott.activitytracker.appview.segments.visibleEfforts
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.MENTIONED_PLACES
import io.github.solcott.activitytracker.lexicon.app.SearchPathNames
import io.github.solcott.activitytracker.lexicon.app.SearchSiteNames
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.pointE7
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import org.jetbrains.exposed.v1.core.Case
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.intLiteral
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.core.lowerCase
import org.jetbrains.exposed.v1.core.max
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll

/**
 * What an @ suggests ([GetMentionSuggestions], feed/mentions): people by [mentionRule], and places, on an activity or a post the viewer may
 * see, or with neither for a text that is about none. Nothing it answers speaks of a block between others ([audienceWithin]), or of a
 * location kept from the viewer: a place is on the activity, and distances are measured from it, only as its segments and visits are shown
 * to them ([Place.usesVisibleTo]).
 */
@Suppress("TooManyFunctions") // The people, the places and what is said of each, one statement to a function.
class MentionSuggestions(
    private val db: Database,
    private val avatars: AvatarUrls,
    private val segments: SegmentViews,
    private val sites: SiteViews,
) {
    suspend fun suggest(viewer: Did, params: GetMentionSuggestions.Params): GetMentionSuggestions.Output {
        val subject = params.subject
        // Clubs don't take mentions yet, so a thread is no subject here (feed/comments).
        if (subject != null && Subject.of(subject).let { it == null || it == Subject.THREAD }) throw notFound("Nothing to comment on")
        val mentioned = params.mentioned.orEmpty()
        if (mentioned.size > GetMentionSuggestions.MAX_MENTIONED) invalidRequest("At most ${GetMentionSuggestions.MAX_MENTIONED} accounts")
        val q = params.q.orEmpty().trim().take(GetMentionSuggestions.MAX_Q_LENGTH).lowercase()
        return when {
            mentioned.isNotEmpty() -> {
                val people = db.tx { mentionedAlready(subject?.let { requireInteractable(it, viewer) }, viewer, mentioned) }
                GetMentionSuggestions.Output(people = people, places = emptyList())
            }
            // With no conversation and nothing typed there is nothing to go by.
            subject == null && q.isEmpty() -> GetMentionSuggestions.Output(people = emptyList(), places = emptyList())
            else -> found(q, subject, viewer)
        }
    }

    /** Whom and what [q] finds, on [subject] or on nothing (null). */
    private suspend fun found(q: String, subject: AtUri?, viewer: Did): GetMentionSuggestions.Output {
        val (people, covered) =
            db.tx {
                val on = subject?.let { requireInteractable(it, viewer) }
                val partners = subject?.takeIf { on?.author == viewer.value }?.let { partnersOf(it, viewer) }.orEmpty()
                people(on, partners, viewer, q) to (on?.let { covered(it, viewer) } ?: Covered(emptyList(), emptyList()))
            }
        val byName = if (q.length < PLACES_MIN_Q) emptyList() else search(q, viewer, covered.points)
        return GetMentionSuggestions.Output(people = people, places = places(q, viewer, covered, byName))
    }

    // ---------------------------------------------------------------- People

    /**
     * Those to offer on [on], done together with [partners], or anywhere (null), when only what [q] finds is: with no [q], the
     * conversation's who admit [viewer]'s mention; else the accounts it finds by prefix ([ActorPrefixMatch]), those who admit them first,
     * then those who don't. Never the viewer, an account not shown to them ([accountShownTo], which a block either way decides too), or one
     * whose handle can't be verified.
     */
    private fun JdbcTransaction.people(
        on: Interactable?,
        partners: List<String>,
        viewer: Did,
        q: String,
    ): List<GetMentionSuggestions.Person> {
        val conversation =
            on?.let { listOf(it.author) + partners + commenters(it, viewer) }.orEmpty().filter { it != viewer.value }.distinct()
        val shown = accountShownTo(viewer, Actors.did) and (Actors.did neq viewer.value) and (Actors.handle neq Handle.INVALID.value)
        val dids =
            if (q.isEmpty()) {
                val admitted =
                    Actors.select(Actors.did)
                        .where { (Actors.did inList conversation) and shown and mentionableBy(viewer.value) }
                        .mapTo(mutableSetOf()) { it[Actors.did] }
                conversation.filter { it in admitted }.take(MAX_ADMITTED)
            } else {
                matching(q, shown and mentionableBy(viewer.value), viewer, conversation, MAX_ADMITTED) +
                    matching(q, shown and not(mentionableBy(viewer.value)), viewer, conversation, MAX_REFUSED)
            }
        return persons(dids, on, viewer) { did ->
            when (did) {
                on?.author -> ROLE_AUTHOR
                in partners -> ROLE_PARTNER
                in conversation -> ROLE_COMMENTER
                else -> null
            }
        }
    }

    /** [dids] as the list holds them, each with its [role] and what the policies and audiences on [on] say of it. */
    private fun JdbcTransaction.persons(
        dids: List<String>,
        on: Interactable?,
        viewer: Did,
        role: (String) -> String? = { null },
    ): List<GetMentionSuggestions.Person> {
        val profiles = basicProfiles(dids, avatars)
        val rule = mentionRule(writers = listOf(viewer.value), accounts = dids)
        val author = on?.author ?: viewer.value
        val withAuthor = acceptedBetween(listOf(author), dids)
        return dids.mapNotNull { did ->
            GetMentionSuggestions.Person(
                account = profiles[did] ?: return@mapNotNull null,
                role = role(did),
                refusedBy = rule.refusal(viewer.value, did),
                within = audienceWithin(author, did, withAuthor),
            )
        }
    }

    /**
     * Those of [accounts], which a text on [on] (or on nothing) already mentions, that [viewer] is shown, in the order asked, with whose
     * audience includes them. One who isn't shown is left out, whatever the reason, so the answer never tells of a block.
     */
    private fun JdbcTransaction.mentionedAlready(on: Interactable?, viewer: Did, accounts: List<Did>): List<GetMentionSuggestions.Person> {
        val asked = accounts.map { it.value }.distinct()
        val shown =
            Actors.select(Actors.did)
                .where { (Actors.did inList asked) and accountShownTo(viewer, Actors.did) and (Actors.did neq viewer.value) }
                .mapTo(mutableSetOf()) { it[Actors.did] }
        return persons(asked.filter { it in shown }, on, viewer)
    }

    /** Whom [viewer]'s own [activity] shows them it was done together with (feed/group-activities), the latest matched first. */
    private fun JdbcTransaction.partnersOf(activity: AtUri, viewer: Did): List<String> =
        partnersOf(listOf(activity.value), viewer, avatars)[activity.value].orEmpty().map { it.author.did.value }

    /** Whose comments on [on] [viewer] is listed ([commentsListedFor]), the latest to comment first. */
    private fun JdbcTransaction.commenters(on: Interactable, viewer: Did): List<String> {
        val latest = Comments.createdAt.max()
        return admittedComments(on.subject)
            .select(Comments.authorDid, latest)
            .where { (Comments.subjectUri inList on.uris) and (on.subject.uri inList on.uris) and commentsListedFor(viewer, on.subject) }
            .groupBy(Comments.authorDid)
            .orderBy(latest to SortOrder.DESC, Comments.authorDid to SortOrder.ASC)
            .limit(MAX_COMMENTERS)
            .map { it[Comments.authorDid] }
    }

    /**
     * The first [limit] accounts [q] finds among those [admitted]: better matches first, then the [conversation]'s, then those the viewer
     * follows who follow them back, then those they follow, then by handle.
     */
    private fun JdbcTransaction.matching(
        q: String,
        admitted: Op<Boolean>,
        viewer: Did,
        conversation: List<String>,
        limit: Int,
    ): List<String> {
        val match = ActorPrefixMatch(q)
        val follows = Actors.did inSubQuery effectivelyFollowedBy(viewer.value)
        val nearness =
            Case()
                .When(Actors.did inList conversation, intLiteral(NEAR_CONVERSATION))
                .When(follows and (Actors.did inSubQuery effectiveFollowersOf(viewer.value)), intLiteral(NEAR_MUTUAL))
                .When(follows, intLiteral(NEAR_FOLLOWED))
                .Else(intLiteral(NEAR_NOBODY))
        val rows =
            Actors.select(Actors.did)
                .where { match.found and admitted }
                .orderBy(
                    match.rank to SortOrder.ASC,
                    nearness to SortOrder.ASC,
                    Actors.handle to SortOrder.ASC,
                    Actors.did to SortOrder.ASC,
                )
                // Over-read a little: a reserved name or handle label is filtered after the query (identity/reserved-names).
                .limit(limit * 2)
                .map { it[Actors.did] }
        val profiles = basicProfiles(rows, avatars)
        return rows
            .filter { did ->
                profiles[did]?.let { findableBy(q, did, it.handle.value, it.displayName, it.nameReserved, String::lowercase) } == true
            }
            .take(limit)
    }

    /**
     * The narrowest audience of [author]'s that includes [did]: who may read a comment written for it. [relations] are the
     * [acceptedFollow]s between them, so a block, which may be private, changes nothing here and can't be told from the answer.
     */
    private fun audienceWithin(author: String, did: String, relations: Relations): String =
        when {
            did == author -> Visibility.SELF
            relations.mutual(author, did) -> Visibility.MUTUALS
            relations.follows(did, author) -> Visibility.FOLLOWERS
            else -> Visibility.PUBLIC
        }

    // ---------------------------------------------------------------- Places

    /** A place that may be offered: its [name] to match and [points] to measure from. */
    private class Candidate(val uri: String, val name: String, val points: List<GeoPoint>, val view: GetMentionSuggestions.Place? = null)

    /**
     * The places an activity covered as its viewer is shown them, in the order it reached them, [points] along them, and all the [segments]
     * among them or on those trails.
     */
    private class Covered(val places: List<Candidate>, val points: List<GeoPoint>, val segments: Set<String> = emptySet())

    /**
     * The places [on] covered that [viewer] is shown there, whatever their status while they're live: the trails its efforts' segments lie
     * on, those segments on none, and the sites it visited. None on a post, nor when its map is kept from the viewer.
     */
    private fun JdbcTransaction.covered(on: Interactable, viewer: Did): Covered {
        if (on.subject != Subject.ACTIVITY) return Covered(emptyList(), emptyList())
        val ridden =
            visibleEfforts()
                .select(Segments.uri, Segments.currentName, Segments.line)
                .where {
                    (SegmentEfforts.activityUri inList on.uris) and
                        SegmentPlace.usesVisibleTo(viewer) and
                        (Segments.kind neq SegmentKind.LIFT) and
                        (Segments.status inList LIVE_STATUSES)
                }
                .orderBy(SegmentEfforts.startOffsetS to SortOrder.ASC, SegmentEfforts.id to SortOrder.ASC)
                .distinctBy { it[Segments.uri] }
        val pathsOf = servedPathsOf(ridden.map { it[Segments.uri] })
        val paths =
            Paths.selectAll()
                .where { (Paths.uri inList pathsOf.values.flatten().distinct()) and pathServed() }
                .associateBy { it[Paths.uri] }
        val visited =
            visitsWithActivities()
                .join(Sites, JoinType.INNER, SiteVisits.siteUri, Sites.uri)
                .select(Sites.uri, Sites.currentName, Sites.latE7, Sites.lngE7)
                .where {
                    (SiteVisits.activityUri inList on.uris) and
                        visitsVisibleTo(viewer) and
                        knownKinds() and
                        (Sites.status inList LIVE_STATUSES)
                }
                .orderBy(Sites.currentName to SortOrder.ASC, Sites.uri to SortOrder.ASC)
                .toList()
        val lines = ridden.associate { it[Segments.uri] to SegmentGeometry.decodePolyline(it[Segments.line]).orEmpty() }
        val places =
            ridden.flatMap { row ->
                val uri = row[Segments.uri]
                pathsOf[uri]
                    .orEmpty()
                    .mapNotNull { paths[it] }
                    .map { Candidate(it[Paths.uri], it[Paths.name], emptyList()) }
                    .ifEmpty {
                        listOf(Candidate(uri, row[Segments.currentName], emptyList()))
                    }
            } + visited.map { Candidate(it[Sites.uri], it[Sites.currentName], emptyList()) }
        val open = placesOpenTo(viewer, places.mapTo(mutableSetOf()) { AtUri(it.uri) }).mapTo(mutableSetOf()) { it.value }
        // A few points say where the activity was; measuring from every one would cost more than it tells.
        val along = lines.values.flatMap { line -> listOfNotNull(line.firstOrNull(), line.getOrNull(line.size / 2), line.lastOrNull()) }
        val centres = visited.map { pointE7(it[Sites.latE7], it[Sites.lngE7]) }
        val points = (along + centres).let { all -> all.filterIndexed { i, _ -> i % (all.size / MAX_POINTS + 1) == 0 } }
        return Covered(places.filter { it.uri in open }.distinctBy { it.uri }, points, lines.keys)
    }

    /**
     * Trails, segments and sites named like [q] anywhere, as their searches list them to [viewer], nearest [from] first. A trail the search
     * lists only for the name of a segment on it gives that segment: what's picked is named as it was typed.
     */
    private suspend fun search(q: String, viewer: Did, from: List<GeoPoint>): List<Candidate> {
        val near = from.firstOrNull()
        val lat = near?.let { (it.lat * E7).roundToInt() }
        val lng = near?.let { (it.lng * E7).roundToInt() }
        val paths = segments.searchPathNames(viewer, SearchPathNames.Params(q = q, nearLat = lat, nearLng = lng, limit = SEARCHED))
        val named = sites.searchNames(viewer, SearchSiteNames.Params(q = q, nearLat = lat, nearLng = lng, limit = SEARCHED))
        val otherwiseNamed = paths.results.mapNotNull { it.path }.filterNot { q in it.name.lowercase() }.map { it.uri.value }
        val segmentsOn = if (otherwiseNamed.isEmpty()) emptyMap() else db.tx { namedSegmentsOn(otherwiseNamed, q, viewer) }
        val found =
            paths.results.mapNotNull { result ->
                result.path?.let {
                    val points = it.lines.flatMap { line -> SegmentGeometry.decodePolyline(line).orEmpty() }
                    if (it.uri.value in otherwiseNamed)
                        segmentsOn[it.uri.value]?.let { on ->
                            val line = SegmentGeometry.decodePolyline(on[Segments.line]).orEmpty()
                            Candidate(on[Segments.uri], on[Segments.currentName], line)
                        }
                    else Candidate(it.uri.value, it.name, points, GetMentionSuggestions.Place(path = it))
                }
                    // A group is one stretch: offer the member the text names best.
                    ?: result.group
                        ?.minByOrNull { rankOf(it.shownName.lowercase(), q) }
                        ?.let {
                            val points = SegmentGeometry.decodePolyline(it.record.line).orEmpty()
                            Candidate(it.uri.value, it.shownName, points, GetMentionSuggestions.Place(segment = it))
                        }
            } +
                named.sites.map {
                    val centre = pointE7(it.record.lat, it.record.lng)
                    Candidate(it.uri.value, it.name ?: it.record.name, listOf(centre), GetMentionSuggestions.Place(site = it))
                }
        // A search may list a trail a label hides, or a dive site from before sites had kinds: neither would be served as a mention.
        val uris = found.map { AtUri(it.uri) }.filterTo(mutableSetOf()) { it.collection in MENTIONED_PLACES }
        val open = db.tx { placesOpenTo(viewer, uris) }
        return found.filter { AtUri(it.uri) in open }
    }

    /**
     * The places to offer: with no [q] those [covered], in the order the activity reached them; else those it names among them and [found],
     * by how well it does, those on the activity first, then the nearest to it, then by name.
     */
    private suspend fun places(q: String, viewer: Did, covered: Covered, found: List<Candidate>): List<GetMentionSuggestions.Place> {
        val here = covered.places.map { it.uri }.toSet() + covered.segments
        val chosen =
            if (q.isEmpty()) covered.places.take(MAX_PLACES).map { it to null }
            else
                (covered.places.filter { it.isNamed(q) } + found)
                    .distinctBy { it.uri }
                    .map { it to if (it.uri in here) null else it.metersFrom(covered.points) }
                    .sortedWith(
                        compareBy(
                            { (place, _) -> rankOf(place.name.lowercase(), q) },
                            { (place, _) -> place.uri !in here },
                            { (_, away) -> away ?: Long.MAX_VALUE },
                            { (place, _) -> place.name.lowercase() },
                            { (place, _) -> place.uri },
                        ),
                    )
                    .take(MAX_PLACES)
        val views = viewsOf(chosen.map { it.first }.filter { it.view == null }.map { it.uri }, viewer)
        return chosen.mapNotNull { (place, away) ->
            (place.view ?: views[place.uri])?.copy(onSubject = true.takeIf { place.uri in here }, distanceMeters = away)
        }
    }

    /** Whether [q] names this place: a start of its name or of a word in it, and from [PLACES_MIN_Q] characters anywhere in it. */
    private fun Candidate.isNamed(q: String): Boolean =
        name.lowercase().let { lower ->
            if (q.length < PLACES_MIN_Q) rankOf(lower, q) != NAME_ANYWHERE else q in lower
        }

    private fun Candidate.metersFrom(points: List<GeoPoint>): Long? =
        points.minOfOrNull { from -> this.points.minOfOrNull { SegmentGeometry.distanceMeters(from, it) } ?: return null }?.roundToLong()

    /** The views of the paths, segments and sites [uris] name, by URI. */
    private suspend fun viewsOf(uris: List<String>, viewer: Did): Map<String, GetMentionSuggestions.Place> {
        if (uris.isEmpty()) return emptyMap()
        return db.tx {
            val paths = with(segments) { pathViews(viewer, Paths.selectAll().where { (Paths.uri inList uris) and pathServed() }.toList()) }
            val runs =
                with(segments) {
                    views(Segments.selectAll().where { (Segments.uri inList uris) and SegmentPlace.servedTo(viewer) }.toList(), viewer)
                }
            val places = siteViews(Sites.selectAll().where { (Sites.uri inList uris) and SitePlace.servedTo(viewer) }.toList(), avatars)
            paths.associate { it.uri.value to GetMentionSuggestions.Place(path = it) } +
                runs.associate { it.uri.value to GetMentionSuggestions.Place(segment = it) } +
                places.associate { it.uri.value to GetMentionSuggestions.Place(site = it) }
        }
    }

    private val SegmentView.shownName: String
        get() = name ?: record.name

    private companion object {
        const val ROLE_AUTHOR = "author"
        const val ROLE_PARTNER = "partner"
        const val ROLE_COMMENTER = "commenter"

        /** The most of each a list holds (the lexicon's 6 people and 4 places). */
        const val MAX_ADMITTED = 4
        const val MAX_REFUSED = 2
        const val MAX_PLACES = 4

        /** Commenters considered: far more than are offered, and few enough to name in a query. */
        const val MAX_COMMENTERS = 50

        /** One character names too many places to search them all. */
        const val PLACES_MIN_Q = 2

        /** Read from each search, so the merged list still fills with some of them left out. */
        const val SEARCHED = 8

        /** Points of an activity its places' distances are measured from. */
        const val MAX_POINTS = 24
        const val E7 = 1e7

        const val NEAR_CONVERSATION = 0
        const val NEAR_MUTUAL = 1
        const val NEAR_FOLLOWED = 2
        const val NEAR_NOBODY = 3
    }
}

/** By path, the segment on each of [paths] that [q] names best, of those a search lists to [viewer]. */
private fun JdbcTransaction.namedSegmentsOn(paths: List<String>, q: String, viewer: Did): Map<String, ResultRow> =
    Segments.join(PathSegments, JoinType.INNER, Segments.uri, PathSegments.segmentUri)
        .select(PathSegments.pathUri, Segments.uri, Segments.currentName, Segments.line)
        .where {
            (PathSegments.pathUri inList paths) and
                (Segments.currentName.lowerCase() like NameMatch(q).anywhere) and
                SegmentPlace.shownInSearch(viewer) and
                (Segments.kind neq SegmentKind.LIFT)
        }
        .groupBy { it[PathSegments.pathUri] }
        .mapValues { (_, named) -> named.minWith(compareBy({ rankOf(it[Segments.currentName].lowercase(), q) }, { it[Segments.uri] })) }
