@file:Suppress("TooManyFunctions") // The event queries, the calendar feeds, and the views and rules they share.

package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.db.Activities
import io.github.solcott.activitytracker.appview.db.ClubCalendarTokens
import io.github.solcott.activitytracker.appview.db.ClubEventActivities
import io.github.solcott.activitytracker.appview.db.ClubEventRaces
import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.ClubMembers
import io.github.solcott.activitytracker.appview.db.ClubRsvps
import io.github.solcott.activitytracker.appview.db.Clubs
import io.github.solcott.activitytracker.appview.db.CourseGrants
import io.github.solcott.activitytracker.appview.db.GroupPrefs
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.SegmentBoardEfforts
import io.github.solcott.activitytracker.appview.db.Segments
import io.github.solcott.activitytracker.appview.db.answersEvent
import io.github.solcott.activitytracker.appview.db.eqIfGiven
import io.github.solcott.activitytracker.appview.db.groupingIn
import io.github.solcott.activitytracker.appview.db.inChunks
import io.github.solcott.activitytracker.appview.db.leftGroup
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.PACE_GROUPS
import io.github.solcott.activitytracker.appview.index.UTC
import io.github.solcott.activitytracker.appview.segments.CourseGrantState
import io.github.solcott.activitytracker.appview.segments.actingClubsOf
import io.github.solcott.activitytracker.appview.segments.grantEndOf
import io.github.solcott.activitytracker.appview.segments.linkable
import io.github.solcott.activitytracker.appview.segments.notCancelled
import io.github.solcott.activitytracker.appview.sha256Hex
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityClubEvent
import io.github.solcott.activitytracker.lexicon.app.ClubEventAttendee
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventMeetingPoint
import io.github.solcott.activitytracker.lexicon.app.ClubEventRoute
import io.github.solcott.activitytracker.lexicon.app.ClubEventRouteKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubEventViewerState
import io.github.solcott.activitytracker.lexicon.app.ClubEventsWhen
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.CourseGrantView
import io.github.solcott.activitytracker.lexicon.app.GetCalendarFeed
import io.github.solcott.activitytracker.lexicon.app.GetEvent
import io.github.solcott.activitytracker.lexicon.app.GetEventActivities
import io.github.solcott.activitytracker.lexicon.app.GetEvents
import io.github.solcott.activitytracker.lexicon.app.GetRaceBoard
import io.github.solcott.activitytracker.lexicon.app.GetRaces
import io.github.solcott.activitytracker.lexicon.app.GetUpcomingEvents
import io.github.solcott.activitytracker.lexicon.app.PaceGroupView
import io.github.solcott.activitytracker.lexicon.app.Paging
import io.github.solcott.activitytracker.lexicon.app.RaceViewerState
import io.github.solcott.activitytracker.lexicon.app.UpcomingClubEvent
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.lexicon.community.of
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.github.solcott.activitytracker.location.TrackMath
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant
import org.jetbrains.exposed.v1.core.JoinType
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.alias
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.count
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.exists
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.core.greaterEq
import org.jetbrains.exposed.v1.core.inList
import org.jetbrains.exposed.v1.core.inSubQuery
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.core.isNull
import org.jetbrains.exposed.v1.core.less
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.neq
import org.jetbrains.exposed.v1.core.not
import org.jetbrains.exposed.v1.core.or
import org.jetbrains.exposed.v1.core.stringParam
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.Query
import org.jetbrains.exposed.v1.jdbc.select
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.upsert

/**
 * Club events (clubs/club-events): a club's events to its confirmed members and, for a Public club, to any signed-in viewer
 * ([eventAudience]); attendees, answers and who went to members only, less those in a block with the viewer; and the calendar feeds.
 *
 * Going is decided when read: a club's Going answers from confirmed members, in the order each first answered Going, fill the cap and the
 * rest wait. Counts leave out attendees in a block with the viewer, but the order is the same for everyone.
 */
@Suppress("LongParameterList") // The tables, the club and activity views it reuses, and what the calendar feeds sign and link with.
class ClubEventViews(
    private val db: Database,
    private val clubs: ClubViews,
    private val views: Views,
    private val avatars: AvatarUrls,
    private val feeds: CalendarFeedTokens,
    private val publicUrl: String,
    private val clock: Clock = Clock.System,
) {
    /** [GetEvents]: upcoming by start (each series once), one series' upcoming dates, or the last 90 days' past ones, newest first. */
    suspend fun events(viewer: Did, params: GetEvents.Params): GetEvents.Output = db.tx {
        val (row, audience) = requireEventReader(params.club.value, viewer)
        val club = row[Clubs.did]
        val now = clock.now().toEpochMilliseconds()
        val past = params.whenListed == ClubEventsWhen.PAST
        if (params.whenListed != null && !past && params.whenListed != ClubEventsWhen.UPCOMING) invalidRequest("Unknown when")
        val pageSize = Paging.clamp(params.limit)
        val base = (ClubEvents.clubDid eq club) and ClubEvents.cid.isNotNull() and eventNotTakenDown()
        val filter =
            when {
                past -> base and (ClubEvents.endsAt lessEq now) and (ClubEvents.startsAt greaterEq now - PAST_WINDOW.inWholeMilliseconds)
                params.series != null -> base and (ClubEvents.endsAt greater now) and (ClubEvents.seriesId eq params.series)
                else -> base and (ClubEvents.endsAt greater now) and seriesShownOnce(now)
            }
        val keyset =
            if (past) keysetBefore(ClubEvents.startsAt, ClubEvents.rkey, params.cursor)
            else keysetAfter(ClubEvents.startsAt, ClubEvents.rkey, params.cursor)
        val order = if (past) SortOrder.DESC else SortOrder.ASC
        val rows =
            ClubEvents.selectAll()
                .where { filter and keyset }
                .orderBy(ClubEvents.startsAt to order, ClubEvents.rkey to order)
                .limit(pageSize)
                .toList()
        val more = if (!past && params.series == null) moreDatesOf(club, rows, now) else emptyMap()
        val events = eventViews(rows, viewer, audience, confirmedRolesOf(club, viewer)).map { it.copy(moreDates = more[it.rkey]) }
        GetEvents.Output(events, cursor = nextCursor(rows, pageSize) { cursorOf(it[ClubEvents.startsAt], it[ClubEvents.rkey]) })
    }

    /** [GetEvent]: one event, with its attendees for a member; `NotFound` to anyone it isn't shown to and for one that's gone. */
    suspend fun event(viewer: Did, params: GetEvent.Params): GetEvent.Output = db.tx {
        val (row, audience, event) = eventShownTo(params.uri, viewer)
        val club = row[Clubs.did]
        val view = eventViews(listOf(event), viewer, audience, confirmedRolesOf(club, viewer)).single()
        val attendees =
            if (audience == EventAudience.MEMBERS) attendeesOf(club, event[ClubEvents.rkey], event[ClubEvents.cap], viewer) else null
        GetEvent.Output(view, club = with(clubs) { basic(row, viewer) }, clubCover = clubs.coverOf(row), attendees = attendees)
    }

    /** [GetEventActivities]: who went, for members: the linked activities the viewer may see ([eventLinksShownTo]). */
    suspend fun eventActivities(viewer: Did, params: GetEventActivities.Params): GetEventActivities.Output =
        views.eventActivities(viewer, params) {
            val (_, audience, event) = eventShownTo(params.uri, viewer)
            if (audience != EventAudience.MEMBERS) notAllowed("Who went is for members")
            Activities.uri inSubQuery eventLinksShownTo(viewer, event[ClubEvents.uri])
        }

    /**
     * [GetRaceBoard] (segments/race-boards): the racers who chose to be shown, each by their fastest finish [viewer] may see, filtered by
     * board type, the following scope and brackets, fastest first with competition ranks, and [viewer]'s own choice, finish and place.
     * `NotFound` for an event that isn't a race [viewer] may see, as [GetEvent] refuses.
     */
    suspend fun raceBoard(viewer: Did, params: GetRaceBoard.Params): GetRaceBoard.Output = db.tx {
        val requested = requestedRaceBoard(params.board)
        val following = followingScope(viewer, params.scope)
        val (_, _, event) = eventShownTo(params.event, viewer)
        val race = countedRaces(listOf(event))[event[ClubEvents.uri]] ?: throw notFound("Not a race: ${params.event}")
        val scoped = followedOrOwn(SegmentBoardEfforts.authorDid, viewer, following)
        val all = finishesOf(race, raceBoardRows(viewer) and scoped, athletes = optedIn(race.event))
        val boards =
            all.groupBy { it.board }
                .mapValues { (_, its) -> its.map { it.athlete }.distinct().size }
                .entries
                .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
                .map { it.key }
        val served = requested ?: boards.firstOrNull()
        val listedBoards = if (requested == null || requested in boards) boards else boards + requested
        val bracketed = inBrackets(all.map { it.athlete }.toSet(), params.ageGroup, params.weightClass, params.gender)
        val ordered = fastestPerAthlete(all.filter { it.board == served && it.athlete in bracketed })
        val ranks = ranksOf(ordered)
        val paged = offsetPage(ordered.zip(ranks, ::RankedFinish), params.limit, params.cursor)
        val page = paged.items
        val optIn = ownOptIns(viewer, listOf(race.event))[race.event]
        val own = ownFinish(race, viewer)
        val place = ordered.indexOfFirst { it.athlete == viewer.value }.takeIf { it >= 0 }
        val profiles = basicProfiles(page.map { it.finish.athlete }, avatars)
        GetRaceBoard.Output(
            entries = raceEntries(page, profiles),
            board = served,
            boards = listedBoards,
            cursor = paged.cursor,
            viewer =
                RaceViewerState(
                    shownOnResults = optIn != null,
                    optIn = optIn?.let(::AtUri),
                    finish = own?.toView(),
                    rank = place?.let { ranks[it] },
                    movedFinish = true.takeIf { ownFinishMoved(race, viewer) },
                ),
        )
    }

    /**
     * [GetRaces] (clubs/organization-accounts): a race organizer's races [viewer] may see, from its own club (a club of kind race
     * organizer, or one linked to a race organizer account), upcoming and live by window start, then past ones most recent first. Empty
     * when [viewer] may not see the club's events or the actor isn't a race organizer.
     */
    suspend fun races(viewer: Did, params: GetRaces.Params): GetRaces.Output = db.tx {
        val actor = params.actor.value
        val club = (actingClubsOf(listOf(actor))[actor] ?: actor).takeIf { raceOrganizerClubs(listOf(it)).isNotEmpty() }
        val row = club?.let { shownClubRow(it, viewer) }
        val audience = row?.let { eventAudience(it, viewer) } ?: return@tx GetRaces.Output(emptyList())
        val now = clock.now().toEpochMilliseconds()
        val rows =
            ClubEvents.selectAll()
                .where {
                    (ClubEvents.clubDid eq row[Clubs.did]) and
                        ClubEvents.cid.isNotNull() and
                        eventNotTakenDown() and
                        (ClubEvents.uri inSubQuery ClubEventRaces.select(ClubEventRaces.eventUri))
                }
                .toList()
        val races = countedRaces(rows)
        val (open, past) = rows.filter { it[ClubEvents.uri] in races }.partition { races.getValue(it[ClubEvents.uri]).windowEnd > now }
        val ordered =
            open.sortedBy { races.getValue(it[ClubEvents.uri]).windowStart } +
                past.sortedByDescending { races.getValue(it[ClubEvents.uri]).windowStart }
        val page = offsetPage(ordered, params.limit, params.cursor)
        GetRaces.Output(eventViews(page.items, viewer, audience, confirmedRolesOf(row[Clubs.did], viewer)), cursor = page.cursor)
    }

    /** [GetUpcomingEvents]: the next uncancelled events across the clubs the viewer is a confirmed member of, soonest first. */
    suspend fun upcoming(viewer: Did, params: GetUpcomingEvents.Params): GetUpcomingEvents.Output = db.tx {
        val limit = Paging.clamp(params.limit, max = GetUpcomingEvents.MAX_LIMIT)
        val now = clock.now().toEpochMilliseconds()
        val clubRows =
            confirmedClubsOf(viewer)
                .mapNotNull { shownClubRow(it[ClubMembers.clubDid], viewer) }
                .filter { eventAudience(it, viewer) == EventAudience.MEMBERS }
                .associateBy { it[Clubs.did] }
        if (clubRows.isEmpty()) return@tx GetUpcomingEvents.Output(emptyList())
        val rows =
            ClubEvents.selectAll()
                .where {
                    (ClubEvents.clubDid inList clubRows.keys) and (ClubEvents.endsAt greater now) and eventServed()
                }
                .orderBy(ClubEvents.startsAt to SortOrder.ASC, ClubEvents.rkey to SortOrder.ASC)
                .limit(limit)
                .toList()
        val events = rows.map { event ->
            val row = clubRows.getValue(event[ClubEvents.clubDid])
            val view = eventViews(listOf(event), viewer, EventAudience.MEMBERS, confirmedRolesOf(row[Clubs.did], viewer)).single()
            UpcomingClubEvent(view, club = with(clubs) { basic(row, viewer) })
        }
        GetUpcomingEvents.Output(events)
    }

    /** [GetCalendarFeed] and, with [reset], `resetCalendarFeed`: a member's private feed URL for a club. */
    suspend fun calendarFeed(caller: Did, input: GetCalendarFeed.Input, reset: Boolean): GetCalendarFeed.Output = db.tx {
        val club = requireEventReader(input.club.value, caller, membersOnly = true).club[Clubs.did]
        val row = (ClubCalendarTokens.clubDid eq club) and (ClubCalendarTokens.memberDid eq caller.value)
        val stored = ClubCalendarTokens.select(ClubCalendarTokens.createdAt).where { row }.singleOrNull()?.get(ClubCalendarTokens.createdAt)
        val createdAt =
            if (stored != null && !reset) {
                stored
            } else {
                // A reset always moves on, so the old token can't come back.
                maxOf(clock.now().toEpochMilliseconds(), (stored ?: Long.MIN_VALUE) + 1).also { at ->
                    ClubCalendarTokens.upsert {
                        it[clubDid] = club
                        it[memberDid] = caller.value
                        it[tokenHash] = CalendarFeedTokens.hash(feeds.token(club, caller.value, at))
                        it[ClubCalendarTokens.createdAt] = at
                    }
                }
            }
        GetCalendarFeed.Output("$publicUrl/club/$club/events.ics?t=${feeds.token(club, caller.value, createdAt)}")
    }

    /**
     * The calendar feed of [club] ([CalendarFeed]): its events from 30 days back to 8 weeks ahead, or null (a 404) when it isn't served:
     * without [token], unless the club is Public; with one, unless it's the current token of a confirmed member. Either way the club must
     * be fully read and not taken down.
     */
    suspend fun ics(club: String, token: String?): String? = db.tx {
        if (!club.startsWith("did:")) return@tx null
        val row = shownClubRow(club, viewer = null) ?: return@tx null
        if (row[Clubs.access] != ClubAccessFull) return@tx null
        val admitted =
            if (token == null) {
                isPublicClub(row)
            } else {
                val member =
                    ClubCalendarTokens.select(ClubCalendarTokens.memberDid)
                        .where { (ClubCalendarTokens.clubDid eq club) and (ClubCalendarTokens.tokenHash eq CalendarFeedTokens.hash(token)) }
                        .singleOrNull()
                        ?.get(ClubCalendarTokens.memberDid)
                member != null && isConfirmedMember(club, Did(member)) && shownClubRow(club, Did(member)) != null
            }
        if (!admitted) return@tx null
        val now = clock.now().toEpochMilliseconds()
        val rows =
            ClubEvents.selectAll()
                .where {
                    (ClubEvents.clubDid eq club) and
                        ClubEvents.cid.isNotNull() and
                        eventNotTakenDown() and
                        (ClubEvents.endsAt greaterEq now - FEED_BACK.inWholeMilliseconds) and
                        (ClubEvents.startsAt lessEq now + FEED_AHEAD.inWholeMilliseconds)
                }
                .orderBy(ClubEvents.startsAt to SortOrder.ASC, ClubEvents.rkey to SortOrder.ASC)
                .limit(MAX_FEED_EVENTS)
                .toList()
        CalendarFeed.write(
            calendarName = clubNamesShown(listOf(clubIdentityOf(row))).getValue(row[Clubs.did]),
            events = rows.map { feedEventOf(it) },
            stamp = clock.now(),
        )
    }

    private fun feedEventOf(row: ResultRow) =
        CalendarFeed.Event(
            uid = row[ClubEvents.uri],
            name = row[ClubEvents.name].orEmpty(),
            description = row[ClubEvents.description],
            start = Instant.fromEpochMilliseconds(checkNotNull(row[ClubEvents.startsAt])),
            end = Instant.fromEpochMilliseconds(checkNotNull(row[ClubEvents.endsAt])),
            timeZone = row[ClubEvents.timeZone] ?: UTC,
            place = row[ClubEvents.meetingName],
            lat = row[ClubEvents.meetingLat],
            lng = row[ClubEvents.meetingLng],
            cancelled = CalendarEventStatus.of(row[ClubEvents.status]) == CalendarEventStatus.CANCELLED,
            updatedAt = Instant.fromEpochMilliseconds(row[ClubEvents.indexedAt]),
        )

    /** The event [uri] names and its club as [viewer] may see them; `NotFound` otherwise, so a refusal can't be told from a deletion. */
    private fun JdbcTransaction.eventShownTo(uri: AtUri, viewer: Did): Triple<ResultRow, EventAudience, ResultRow> =
        findEvent(uri, viewer) ?: throw notFound("No such event: $uri")

    @Suppress("ReturnCount") // The event, or the first reason it isn't shown.
    private fun JdbcTransaction.findEvent(uri: AtUri, viewer: Did): Triple<ResultRow, EventAudience, ResultRow>? {
        val rkey = uri.rkey?.takeIf { uri.collection == Nsid.CALENDAR_EVENT } ?: return null
        val club = shownClubRow(uri.authority, viewer) ?: return null
        val audience = eventAudience(club, viewer) ?: return null
        return ClubEvents.selectAll()
            .where {
                (ClubEvents.clubDid eq club[Clubs.did]) and (ClubEvents.rkey eq rkey) and ClubEvents.cid.isNotNull() and eventNotTakenDown()
            }
            .singleOrNull()
            ?.let { Triple(club, audience, it) }
    }

    /**
     * Shows a weekly series once among upcoming events: at its next uncancelled date, or, when every upcoming date is cancelled, at the
     * first. One-off events always show.
     */
    private fun seriesShownOnce(now: Long): Op<Boolean> {
        val other = ClubEvents.alias("other")
        fun sameSeries(also: Op<Boolean>) =
            exists(
                other.select(other[ClubEvents.rkey]).where {
                    (other[ClubEvents.clubDid] eq ClubEvents.clubDid) and
                        (other[ClubEvents.seriesId] eq ClubEvents.seriesId) and
                        other[ClubEvents.cid].isNotNull() and
                        (other[ClubEvents.endsAt] greater now) and
                        also
                },
            )
        val otherOn = other[ClubEvents.status].isNull() or (other[ClubEvents.status] neq CalendarEventStatus.CANCELLED)
        val earlier =
            (other[ClubEvents.startsAt] less ClubEvents.startsAt) or
                ((other[ClubEvents.startsAt] eq ClubEvents.startsAt) and (other[ClubEvents.rkey] less ClubEvents.rkey))
        return ClubEvents.seriesId.isNull() or
            (notCancelled() and not(sameSeries(otherOn and earlier))) or
            (not(notCancelled()) and not(sameSeries(otherOn)) and not(sameSeries(earlier)))
    }

    /** For each series shown in [rows], how many of its other dates are upcoming. */
    private fun JdbcTransaction.moreDatesOf(club: String, rows: List<ResultRow>, now: Long): Map<String, Int> {
        val series = rows.mapNotNull { it[ClubEvents.seriesId] }.distinct()
        if (series.isEmpty()) return emptyMap()
        val count = ClubEvents.rkey.count()
        val counts =
            ClubEvents.select(ClubEvents.seriesId, count)
                .where {
                    (ClubEvents.clubDid eq club) and
                        (ClubEvents.seriesId inList series) and
                        ClubEvents.cid.isNotNull() and
                        eventNotTakenDown() and
                        (ClubEvents.endsAt greater now)
                }
                .groupBy(ClubEvents.seriesId)
                .associate { it[ClubEvents.seriesId] to it[count].toInt() }
        return rows
            .filter { it[ClubEvents.seriesId] != null }
            .associate { it[ClubEvents.rkey] to ((counts[it[ClubEvents.seriesId]] ?: 1) - 1) }
    }

    /** Views of event [rows] (all of one club) for [viewer], admitted as [audience], who holds [roles] there. */
    @Suppress("LongMethod") // One view's fields, each read for the page and judged for the viewer.
    private fun JdbcTransaction.eventViews(
        rows: List<ResultRow>,
        viewer: Did,
        audience: EventAudience,
        roles: List<String>,
    ): List<ClubEventView> {
        if (rows.isEmpty()) return emptyList()
        val club = rows.first()[ClubEvents.clubDid]
        val answers = answersOf(club, rows.map { it[ClubEvents.rkey] })
        val shown = shownGoing(club, answers, rows.associate { it[ClubEvents.rkey] to it[ClubEvents.cap] }, viewer)
        val routes = routesOf(rows.mapNotNull { it[ClubEvents.routeUri] }, viewer)
        val labels = clubEventLabels(rows.map { it[ClubEvents.uri] })
        val member = audience == EventAudience.MEMBERS
        val races = countedRaces(rows)
        val now = clock.now().toEpochMilliseconds()
        val managing = roles.any { it in ClubRole.MANAGERS }
        val canRace = managing && raceOrganizerClubs(listOf(club)).isNotEmpty()
        // The course grant's state goes to the club's owners, admins and moderators alone (segments/trail-updates).
        val grants = if (managing) courseGrantViewsOf(races.keys) else emptyMap()
        return rows.map { row ->
            val rkey = row[ClubEvents.rkey]
            val cap = row[ClubEvents.cap]
            val all = answers[rkey].orEmpty()
            val waiting = goingAndWaiting(all, cap).waiting
            val shownGoing = shown[rkey].orEmpty()
            val status = CalendarEventStatus.of(row[ClubEvents.status])
            val groups = row[ClubEvents.paceGroups]?.let { AtJson.decodeFromString(PACE_GROUPS, it) }.orEmpty()
            val own = all.firstOrNull { it.author == viewer.value }
            val point =
                row[ClubEvents.meetingLat]?.let { lat ->
                    row[ClubEvents.meetingLng]?.let { lng -> ClubEventMeetingPoint(lat, lng = lng, name = row[ClubEvents.meetingName]) }
                }
            ClubEventView(
                uri = AtUri(row[ClubEvents.uri]),
                cid = Cid(checkNotNull(row[ClubEvents.cid])),
                club = Did(club),
                name = row[ClubEvents.name].orEmpty(),
                startsAt = Instant.fromEpochMilliseconds(checkNotNull(row[ClubEvents.startsAt])),
                endsAt = Instant.fromEpochMilliseconds(checkNotNull(row[ClubEvents.endsAt])),
                status = status,
                kind = ClubEventKind.of(row[ClubEvents.kind]),
                timeZone = row[ClubEvents.timeZone] ?: UTC,
                paceGroups =
                    groups.map { g ->
                        PaceGroupView(g.id, name = g.name, goingCount = shownGoing.count { it.paceGroup == g.id }, pace = g.pace)
                    },
                goingCount = shownGoing.size,
                canRsvp = member && status != CalendarEventStatus.CANCELLED,
                canEdit = managing,
                indexedAt = Instant.fromEpochMilliseconds(row[ClubEvents.indexedAt]),
                race =
                    races[row[ClubEvents.uri]]?.let {
                        raceViewOf(it, row[ClubEvents.status], viewer, now).copy(courseGrant = grants[row[ClubEvents.uri]])
                    },
                canRace = canRace.takeIf { it },
                description = row[ClubEvents.description],
                meetingPoint = point,
                place = row[ClubEvents.meetingPlace],
                sportGroup = row[ClubEvents.sportGroup],
                route = row[ClubEvents.routeUri]?.let { routes[it] },
                cap = cap,
                seriesId = row[ClubEvents.seriesId],
                labels = labels[row[ClubEvents.uri]],
                viewer =
                    if (member) {
                        ClubEventViewerState(
                            rsvp = own?.status,
                            paceGroup = own?.paceGroup,
                            waitlistPlace = waiting.indexOfFirst { it.author == viewer.value }.takeIf { it >= 0 }?.plus(1),
                        )
                    } else {
                        null
                    },
            )
        }
    }

    /** Going and Maybe, less those in a block with [viewer]: Going within the cap first, then Maybe, then the waitlist in order. */
    private fun JdbcTransaction.attendeesOf(club: String, rkey: String, cap: Int?, viewer: Did): List<ClubEventAttendee> {
        val answers = answersOf(club, listOf(rkey))[rkey].orEmpty()
        // An account the club took down is listed to no one but itself (clubs/club-moderation); like a block, its place still counts.
        val blocking = clubHiddenFrom(viewer, club, answers.map { it.author })
        val (going, waiting) = goingAndWaiting(answers, cap)
        val maybe = answers.filter { it.status == CalendarRsvpStatus.INTERESTED }
        val shown =
            (going.map { it to false } + maybe.map { it to false } + waiting.map { it to true }).filter { it.first.author !in blocking }
        val profiles = basicProfiles(shown.map { it.first.author }, avatars)
        return shown.mapNotNull { (answer, waitlisted) ->
            profiles[answer.author]?.let {
                ClubEventAttendee(it, rsvp = answer.status, waitlisted = waitlisted, paceGroup = answer.paceGroup)
            }
        }
    }

    /**
     * Each of [uris] as a route: a segment or a path, with its name and its line at precision 5 (a path's pieces joined) when it's indexed,
     * for the event page's map. Both are public records; one not served to [viewer] (taken down, or its account isn't served) keeps only
     * its URI and kind, as one not indexed does.
     */
    private fun JdbcTransaction.routesOf(uris: List<String>, viewer: Did): Map<String, ClubEventRoute> {
        if (uris.isEmpty()) return emptyMap()
        val segments =
            Segments.select(Segments.uri, Segments.currentName, Segments.line)
                .where { (Segments.uri inList uris) and SegmentPlace.servedTo(viewer) }
                .associate { it[Segments.uri] to (it[Segments.currentName] to routeLine(listOf(it[Segments.line]))) }
        val paths =
            Paths.select(Paths.uri, Paths.name, Paths.lines)
                .where { (Paths.uri inList uris) and pathServed() }
                .associate { it[Paths.uri] to (it[Paths.name] to routeLine(it[Paths.lines].split('\n'))) }
        return uris
            .distinct()
            .mapNotNull { uri ->
                when (AtUri.parseOrNull(uri)?.collection) {
                    Nsid.FEED_SEGMENT ->
                        ClubEventRoute(
                            AtUri(uri),
                            kind = ClubEventRouteKind.SEGMENT,
                            name = segments[uri]?.first,
                            line = segments[uri]?.second,
                        )
                    Nsid.FEED_PATH ->
                        ClubEventRoute(AtUri(uri), kind = ClubEventRouteKind.PATH, name = paths[uri]?.first, line = paths[uri]?.second)
                    else -> null
                }?.let { uri to it }
            }
            .toMap()
    }

    /** Precision-6 [pieces] as one precision-5 line, or null when none decodes to two points. */
    private fun routeLine(pieces: List<String>): String? =
        pieces.flatMap { SegmentGeometry.decodePolyline(it).orEmpty() }.takeIf { it.size >= 2 }?.let(TrackMath::encodePoints)

    companion object {
        private val PAST_WINDOW = 90.days
        private val FEED_BACK = 30.days
        private val FEED_AHEAD = (8 * 7).days
        private const val MAX_FEED_EVENTS = 500
        private val ClubAccessFull = io.github.solcott.activitytracker.lexicon.app.ClubAccess.FULL
    }
}

/**
 * The links of [event] (an event URI, or every event when null) whose activities [viewer] may see in its who went: the link still holds
 * (the event and answer by [linkable], the athlete's grouping on and the activity not left out of its group), [viewer] is a confirmed
 * member of the club, which isn't taken down, and may see the activity at its partner tier ([visibleTo], which also leaves out a block).
 */
internal fun eventLinksShownTo(viewer: Did, event: String?): Query =
    linksWithAnswers().select(ClubEventActivities.activityUri).where {
        linkShownTo(viewer) and eqIfGiven(ClubEventActivities.eventUri, event)
    }

/** Each event link joined to its event and its athlete's answer to it, which [linkShownTo] checks. */
private fun linksWithAnswers() =
    ClubEventActivities.join(ClubEvents, JoinType.INNER, ClubEventActivities.eventUri, ClubEvents.uri).join(ClubRsvps, JoinType.INNER) {
        answersEvent() and (ClubRsvps.authorDid eq ClubEventActivities.athleteDid)
    }

private fun linkShownTo(viewer: Did): Op<Boolean> =
    linkable() and
        exists(GroupPrefs.select(GroupPrefs.did).where { groupingIn(ClubEventActivities.athleteDid) }) and
        not(leftGroup(ClubEventActivities.activityUri)) and
        confirmedMemberOf(ClubEvents.clubDid, stringParam(viewer.value)) and
        clubNotTakenDown(ClubEvents.clubDid) and
        eventNotTakenDown() and
        clubAccountServed(viewer, ClubEvents.clubDid, ClubEventActivities.athleteDid) and
        visibleTo(viewer, visibility = ClubEventActivities.visibility, author = ClubEventActivities.athleteDid, record = null, cid = null)

/**
 * The club event each of [activities] is linked to, for `activityView.clubEvent`, where [viewer] would see the link in its who went
 * ([eventLinksShownTo]); the latest event when one is linked to more than one.
 */
internal fun JdbcTransaction.clubEventsOf(activities: Collection<String>, viewer: Did): Map<String, ActivityClubEvent> {
    if (activities.isEmpty()) return emptyMap()
    return linksWithAnswers()
        .join(Clubs, JoinType.INNER, ClubEvents.clubDid, Clubs.did)
        .select(
            ClubEventActivities.activityUri,
            ClubEvents.uri,
            ClubEvents.name,
            ClubEvents.clubDid,
            ClubEvents.startsAt,
            Clubs.displayName,
            Clubs.handle,
        )
        .where { (ClubEventActivities.activityUri inList activities) and linkShownTo(viewer) }
        .orderBy(ClubEvents.startsAt to SortOrder.DESC)
        .filter { shownClubRow(it[ClubEvents.clubDid], viewer) != null }
        .distinctBy { it[ClubEventActivities.activityUri] }
        .let { rows ->
            val names =
                clubNamesShown(rows.map { IdentityOf(it[ClubEvents.clubDid], it[Clubs.handle], it[Clubs.displayName], club = true) })
            rows.associate {
                it[ClubEventActivities.activityUri] to
                    ActivityClubEvent(
                        AtUri(it[ClubEvents.uri]),
                        name = it[ClubEvents.name].orEmpty(),
                        club = Did(it[ClubEvents.clubDid]),
                        clubName = names.getValue(it[ClubEvents.clubDid]),
                    )
            }
        }
}

/** An answer to a club event: [rkey] the event's, [author] who answered. */
internal data class EventAnswer(val rkey: String, val author: String, val status: String, val paceGroup: String?, val firstGoingAt: Long?)

/** Whether this [ClubEvents] row's event is cancelled. */
internal fun ResultRow.eventCancelled(): Boolean = CalendarEventStatus.of(this[ClubEvents.status]) == CalendarEventStatus.CANCELLED

/** The outer query's [ClubEvents] row is served: indexed, not cancelled and not taken down. */
internal fun eventServed(): Op<Boolean> = ClubEvents.cid.isNotNull() and notCancelled() and eventNotTakenDown()

/** One club's answers to its events [rkeys], from confirmed members only, each event's in waitlist order. */
internal fun answersOf(club: String, rkeys: Collection<String>): Map<String, List<EventAnswer>> =
    rkeys
        .distinct()
        .inChunks { chunk ->
            ClubRsvps.selectAll()
                .where {
                    (ClubRsvps.clubDid eq club) and
                        (ClubRsvps.eventRkey inList chunk) and
                        ClubRsvps.status.isNotNull() and
                        confirmedMemberOf(stringParam(club), ClubRsvps.authorDid)
                }
                .map {
                    EventAnswer(
                        it[ClubRsvps.eventRkey],
                        it[ClubRsvps.authorDid],
                        checkNotNull(it[ClubRsvps.status]),
                        it[ClubRsvps.paceGroup],
                        it[ClubRsvps.firstGoingAt],
                    )
                }
        }
        .groupBy { it.rkey }
        .mapValues { (_, answers) -> answers.sortedWith(compareBy({ it.firstGoingAt ?: Long.MAX_VALUE }, { it.author })) }

/** The Going answers to an event: [going] has a place, and [waiting] waits for one. */
internal data class EventPlaces(val going: List<EventAnswer>, val waiting: List<EventAnswer>)

/** Who of [answers] is Going within [cap] and who waits, in order. */
internal fun goingAndWaiting(answers: List<EventAnswer>, cap: Int?): EventPlaces {
    val going = answers.filter { it.status == CalendarRsvpStatus.GOING }
    return if (cap == null) EventPlaces(going, emptyList()) else EventPlaces(going.take(cap), going.drop(cap))
}

/**
 * Who [viewer] is shown Going to each of [club]'s events (rkey to its cap, [caps]), from its [answers] ([answersOf]): those Going within
 * the cap, less those in a block with the viewer and accounts the club took down (clubs/club-moderation), the viewer always shown. What an
 * event's Going count and its pace groups' counts are, wherever they show.
 */
internal fun JdbcTransaction.shownGoing(
    club: String,
    answers: Map<String, List<EventAnswer>>,
    caps: Map<String, Int?>,
    viewer: Did?,
): Map<String, List<EventAnswer>> {
    val going = caps.mapValues { (rkey, cap) -> goingAndWaiting(answers[rkey].orEmpty(), cap).going }
    val authors = going.values.flatten().map { it.author }
    val hidden = clubHiddenFrom(viewer, club, authors)
    return going.mapValues { (_, inCap) -> inCap.filter { it.author !in hidden || it.author == viewer?.value } }
}

/**
 * Members' private calendar feed tokens (clubs/club-events "Members' private calendar feeds"): each is an HMAC of the club, the member and
 * when it was made, under a key derived from [secret], so `getCalendarFeed` can give the same URL again while the AppView stores only the
 * token's SHA-256 and that time. A reset moves the time on, so the old token stops matching.
 */
class CalendarFeedTokens(secret: String) {
    private val key = SecretKeySpec(MessageDigest.getInstance("SHA-256").digest("activitytracker-calendar-feed:$secret".toByteArray()), ALG)

    fun token(club: String, member: String, createdAt: Long): String {
        val mac = Mac.getInstance(ALG)
        mac.init(key)
        val bytes = mac.doFinal("$club\n$member\n$createdAt".toByteArray())
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    companion object {
        private const val ALG = "HmacSHA256"

        private const val SECRET_BYTES = 32

        /** A secret for this process alone, where no signing key is configured: calendar feed URLs then last only until a restart. */
        fun randomSecret(): String = ByteArray(SECRET_BYTES).also { SecureRandom().nextBytes(it) }.toHexString()

        /** What's stored of [token]: its SHA-256, as lower-case hex. */
        fun hash(token: String): String = sha256Hex(token)
    }
}

/**
 * The course grants of [events] as their club's organizers see them (`club.defs#courseGrantView`): the operator's state (waiting again
 * after a change to the course or window, `changed` while an earlier decision stands behind it) and when the grant ends. Never the
 * request's text.
 */
internal fun JdbcTransaction.courseGrantViewsOf(events: Collection<String>): Map<String, CourseGrantView> =
    if (events.isEmpty()) emptyMap()
    else
        CourseGrants.selectAll()
            .where { CourseGrants.eventUri inList events.distinct() }
            .associate {
                val state = it[CourseGrants.state]
                it[CourseGrants.eventUri] to
                    CourseGrantView(
                        state,
                        windowEnd = Instant.fromEpochMilliseconds(grantEndOf(it[CourseGrants.windowEnd])),
                        changed = true.takeIf { _ -> state == CourseGrantState.WAITING && it[CourseGrants.decidedAt] != null },
                    )
            }
