package io.github.solcott.activitytracker.data.clubs

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.atproto.space.OwnSpaces
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.atproto.xrpc.createHttpClient
import io.github.solcott.activitytracker.data.AppSpaceScopes
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.ActivityZonesStore
import io.github.solcott.activitytracker.data.activity.OutboxPacing
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.PdsActivityDevicesStore
import io.github.solcott.activitytracker.data.activity.PdsActivitySourceStore
import io.github.solcott.activitytracker.data.activity.PdsActivityStreamsStore
import io.github.solcott.activitytracker.data.activity.PdsActivityTrackStore
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.RouteTrimmer
import io.github.solcott.activitytracker.data.activity.testFormy
import io.github.solcott.activitytracker.data.appLoopback
import io.github.solcott.activitytracker.data.auth.AccountMarks
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.auth.RoomOAuthStore
import io.github.solcott.activitytracker.data.auth.parseRedirectParams
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.profile.ProfileTrainingVisibility
import io.github.solcott.activitytracker.data.segments.GroupChoice
import io.github.solcott.activitytracker.data.segments.GroupPrefsRepository
import io.github.solcott.activitytracker.data.sport.RecentActivityTypes
import io.github.solcott.activitytracker.data.testSegments
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.ClubEventsWhen
import io.github.solcott.activitytracker.lexicon.app.ClubProfileRecord
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.GetEvent
import io.github.solcott.activitytracker.lexicon.app.GetEventActivities
import io.github.solcott.activitytracker.lexicon.app.GetEvents
import io.github.solcott.activitytracker.lexicon.app.NotifyClub
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.atgrp.ASSIGN_ALL
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.AtgrpScopes
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atgrp.RoleRecord
import io.github.solcott.activitytracker.lexicon.atproto.GetServiceAuth
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import io.github.solcott.activitytracker.location.LocationSample
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import io.ktor.http.contentType
import io.ktor.http.setCookie
import kotlin.math.cos
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Club events end to end on the local stack (add-club-events 7.1), through the app's own repositories over real OAuth sessions: the founder
 * creates a Public club (which gets its events space) and a weekly series with pace groups and a cap of 2; three members answer Going and
 * the third waits; one drops out and the third moves up; a non-member sees the Public club's events without attendees and is refused a
 * members-only club's; a member with grouping on uploads a ride from the meeting point, which should appear in Who went; the public and
 * private calendar feeds answer, the private one 404 once its member leaves; and a club made without events turns them on.
 *
 * A second AppView beside the shared one must give the host a notify endpoint that reaches it: run it with `APPVIEW_PUBLIC_URL`
 * `http://host.docker.internal:<port>` and `APPVIEW_DID` the shared one's, or the host sends `confirmRegistration` to the shared AppView,
 * which doesn't know the token, and every club space fails to sync. After each write the test also sends the AppView a `notifyClub`, as the
 * app does after joining, so a missed notice doesn't leave it waiting for the 5-minute pull. Skipped unless `CLUB_EVENTS_LIVE` names five
 * local accounts (founder, two members, outsider, old club's founder) signed in with `TEST_ACCOUNT_PASSWORD`, with the AppView at
 * `CLUB_EVENTS_APPVIEW` (default `http://localhost:8081`):
 * ```
 * CLUB_EVENTS_LIVE=a.test,b.test,c.test,d.test,e.test TEST_ACCOUNT_PASSWORD=… CLUB_EVENTS_APPVIEW=http://localhost:8091 \
 *   ./gradlew :core-data:jvmTest --tests "*.ClubEventsLiveTest"
 * ```
 */
class ClubEventsLiveTest {
    @Test
    @Suppress("LongMethod", "CyclomaticComplexMethod") // One walk through the whole flow, in the order the task tells it.
    fun eventsEndToEnd() {
        val names = System.getenv("CLUB_EVENTS_LIVE")?.split(',')?.map { it.trim() } ?: return
        val password = checkNotNull(System.getenv("TEST_ACCOUNT_PASSWORD")) { "TEST_ACCOUNT_PASSWORD signs the accounts in" }
        val appViewUrl = System.getenv("CLUB_EVENTS_APPVIEW") ?: "http://localhost:8081"
        runBlocking {
            withTimeout(60.minutes) {
                val http = createHttpClient()
                val plain = HttpClient { expectSuccess = false }
                val appViewDid = field(http, "$appViewUrl/.well-known/did.json", "id")
                val config = AtprotoConfig(PLC, PDS, appViewUrl, appViewDid, OAuthClientConfig.appLoopback(REDIRECT), groupHostUrl = HOST)
                val (founder, first, second, outsider, oldFounder) = names.map { Live.signIn(http, config, it, password) }
                val stamp = Clock.System.now().epochSeconds
                val findings = mutableListOf<String>()

                // 1. Create a club: it gets its events space, and the club session may write events.
                println("Granted user scope: ${founder.scope}")
                assertTrue(first.events.canRsvp, "the member's session may answer events")
                val club = founder.clubs.create(draft("ev$stamp.clubs.test", public = true))
                val clubScope = checkNotNull(founder.sessions.scope(club))
                println("Made $club; the club session was granted: $clubScope")
                assertTrue(AppSpaceScopes.canCreate(clubScope, Nsid.SPACE_CLUB_EVENTS), "the club session may create its events space")
                assertTrue(founder.events.hasEvents(club), "the club has an events space")
                assertTrue(founder.events.canOrganise(club), "the founder may organise as the club")
                assertTrue(eventually { founder.upcoming(club) != null }, "the AppView admits the founder to the club's events")
                for (member in listOf(first, second)) {
                    member.clubs.requestJoin(club)
                    founder.clubs.approve(club, member.did)
                    member.clubs.confirm(club)
                }

                // 2. An admin creates a weekly series with pace groups and a cap of 2. Its first date began 10 minutes ago and runs two
                // hours, so it's still upcoming, and a ride started near it can be linked.
                val startsAt = Instant.fromEpochSeconds(Clock.System.now().epochSeconds - 10.minutes.inWholeSeconds)
                val eventUri =
                    founder.events.save(
                        club,
                        ClubEventDraft(
                            name = "Tuesday dawn ride",
                            description = "Two pace groups, back by 8.",
                            kind = ClubEventKind.WORKOUT,
                            sportGroup = SegmentSportGroup.RIDE,
                            startsAt = startsAt,
                            duration = 2.hours,
                            timeZone = ZONE,
                            meetingPoint = MeetingPointDraft(MEET_LAT_E7, MEET_LNG_E7, "Trailhead lot"),
                            paceGroups = listOf(PaceGroupDraft("fast", "Fast", 8_000), PaceGroupDraft("social", "Social")),
                            cap = 2,
                            weekly = true,
                        ),
                    )
                founder.nudge(club)
                val listed = eventuallyNotNull { founder.upcoming(club)?.firstOrNull { it.uri == eventUri } }
                println("Listed ${listed.uri}: series ${listed.seriesId}, cap ${listed.cap}, ${listed.moreDates} more dates")
                val series = assertNotNull(listed.seriesId, "the event is part of a series")
                assertEquals(2, listed.cap)
                assertEquals(listOf("fast", "social"), listed.paceGroups.map { it.id })
                val dates = eventuallyNotNull { founder.seriesDates(club, series)?.takeIf { it.size == ClubEventDraft.SERIES_WEEKS } }
                // The dates are indexed one by one, so the first may have been listed before the rest were.
                val shownOnce = founder.upcoming(club)!!.filter { it.seriesId == series }
                assertEquals(1, shownOnce.size, "the series is listed once among upcoming events")
                assertEquals(ClubEventDraft.SERIES_WEEKS - 1, shownOnce.single().moreDates)
                assertEquals(7.0 * 24, (dates[1].startsAt - dates[0].startsAt).inWholeMinutes / 60.0, "a week apart")

                // 3. Three members answer Going, each counted before the next; the third waits.
                val answering = listOf(founder to "fast", first to "social", second to "fast")
                answering.forEachIndexed { index, (member, group) ->
                    member.events.rsvp(listed, RsvpAnswer.GOING, group)
                    member.nudge(club)
                    val counted = eventuallyNotNull { founder.attendees(eventUri)?.takeIf { it.size == index + 1 } }
                    println("Answered Going: ${member.did}; ${counted.size} attendee(s) served")
                }
                val full = eventuallyNotNull { founder.event(eventUri) }
                val shown = full.attendees?.map { it.actor.handle to it.waitlisted }
                println("Going ${full.event.goingCount}/${full.event.cap}; attendees $shown")
                assertEquals(2, full.event.goingCount)
                assertEquals(listOf(false, false, true), full.attendees!!.sortedBy { it.waitlisted }.map { it.waitlisted })
                assertEquals(second.did, full.attendees!!.single { it.waitlisted }.actor.did, "the third to answer waits")
                val secondsView = eventuallyNotNull { second.event(eventUri) }
                assertEquals(1, secondsView.event.viewer?.waitlistPlace, "the third sees their place on the waitlist")
                assertEquals("fast", secondsView.event.viewer?.paceGroup)

                // 4. One drops out; the third moves up.
                first.events.rsvp(listed, RsvpAnswer.NOT_GOING, null)
                first.nudge(club)
                val movedUp = eventuallyNotNull {
                    founder.event(eventUri)?.takeIf { e -> e.attendees?.firstOrNull { it.actor.did == second.did }?.waitlisted == false }
                }
                println("After a drop-out: ${movedUp.attendees?.map { Triple(it.actor.handle, it.rsvp, it.waitlisted) }}")
                assertEquals(2, movedUp.event.goingCount)
                assertEquals(
                    CalendarRsvpStatus.NOT_GOING,
                    movedUp.attendees?.firstOrNull { it.actor.did == first.did }?.rsvp ?: CalendarRsvpStatus.NOT_GOING,
                )
                assertNull(eventuallyNotNull { second.event(eventUri) }.event.viewer?.waitlistPlace, "the third is going now")

                // 5. A non-member of a Public club sees its events without attendees; a members-only club refuses them.
                val outside = eventuallyNotNull { outsider.upcoming(club)?.firstOrNull { it.uri == eventUri } }
                assertNull(outside.viewer?.rsvp, "no answers for a non-member")
                val outsideEvent = outsider.clients.appView.query(GetEvent.method, GetEvent.Params(eventUri))
                assertNull(outsideEvent.attendees, "no attendees for a non-member")
                val whoWent =
                    assertFailsWith<XrpcException> {
                        outsider.clients.appView.query(GetEventActivities.method, GetEventActivities.Params(eventUri))
                    }
                assertEquals("NotAllowed", whoWent.error)
                val privateClub = founder.clubs.create(draft("evp$stamp.clubs.test", public = false))
                founder.events.save(
                    privateClub,
                    ClubEventDraft(
                        name = "Members' social",
                        description = "",
                        kind = ClubEventKind.SOCIAL,
                        sportGroup = null,
                        startsAt = startsAt + 1.hours,
                        duration = 1.hours,
                        timeZone = ZONE,
                        meetingPoint = MeetingPointDraft(MEET_LAT_E7, MEET_LNG_E7, "Cafe"),
                    ),
                )
                founder.nudge(privateClub)
                eventuallyNotNull { founder.upcoming(privateClub)?.takeIf { it.isNotEmpty() } }
                val refused =
                    assertFailsWith<XrpcException> {
                        outsider.clients.appView.query(GetEvents.method, GetEvents.Params(privateClub))
                    }
                println("A members-only club refuses a non-member its events: ${refused.status} ${refused.error}")

                // 6. A member with grouping on uploads a ride from the meeting point: it should appear in Who went.
                val groups = second.groups
                assertTrue(groups.canUse, "the member's session may use grouping")
                groups.save(GroupChoice.ANYONE)
                val rideStart = startsAt + 2.minutes
                val ride = second.activities.publish(ride(rideStart))
                second.outbox.drain()
                println("Published the ride $ride")
                val linked =
                    eventually(LINK_ATTEMPTS) {
                        second.whoWent(eventUri)?.any { it.uri == ride } == true
                    }
                if (linked) {
                    println("Who went lists $ride")
                    val seenByFounder = eventually { founder.whoWent(eventUri)?.any { it.uri == ride } == true }
                    assertTrue(seenByFounder, "another member sees the public ride in Who went")
                } else {
                    findings += "Who went never listed the ride within ${LINK_ATTEMPTS * 2} s"
                    println("NOT LINKED: Who went never listed $ride within ${LINK_ATTEMPTS * 2} s")
                }

                // 7. The public and private calendar feeds answer; the private one is 404 once its member leaves.
                val publicFeed = plain.get("$appViewUrl/club/$club/events.ics")
                val publicText = publicFeed.bodyAsText()
                assertEquals(200, publicFeed.status.value, "the Public club's feed answers")
                assertTrue(publicText.startsWith("BEGIN:VCALENDAR"), publicText.take(200))
                assertTrue("Tuesday dawn ride" in publicText, "the feed lists the series")
                assertTrue("ATTENDEE" !in publicText, "the feed names no attendee")
                val privateUrl = Url(second.events.calendarFeed(club))
                println("The private feed is served at ${privateUrl.host}${privateUrl.encodedPath}?t=…")
                val local = "$appViewUrl${privateUrl.encodedPathAndQuery}"
                val privateFeed = plain.get(local)
                assertEquals(200, privateFeed.status.value, "the member's private feed answers")
                assertTrue("Tuesday dawn ride" in privateFeed.bodyAsText())
                second.clubs.leave(club)
                second.nudge(club)
                assertTrue(eventually { plain.get(local).status.value == 404 }, "the private feed is 404 once its member leaves")
                assertEquals(200, plain.get("$appViewUrl/club/$club/events.ics").status.value, "the public feed still answers")

                // 8. A club made without an events space (as before them) turns events on.
                val old = oldFounder.oldClub(http, "evold$stamp.clubs.test")
                assertTrue(!oldFounder.events.hasEvents(old), "the old club has no events space")
                assertTrue(oldFounder.clubs.canTurnOnEvents(old))
                oldFounder.clubs.turnOnEvents(old)
                assertTrue(oldFounder.events.hasEvents(old), "turning on made its events space")
                val oldEvent =
                    oldFounder.events.save(
                        old,
                        ClubEventDraft(
                            name = "First club run",
                            description = "",
                            kind = ClubEventKind.WORKOUT,
                            sportGroup = SegmentSportGroup.RUN,
                            startsAt = startsAt + 1.hours,
                            duration = 1.hours,
                            timeZone = ZONE,
                            meetingPoint = MeetingPointDraft(MEET_LAT_E7, MEET_LNG_E7, "Park"),
                        ),
                    )
                oldFounder.nudge(old)
                eventuallyNotNull { oldFounder.upcoming(old)?.firstOrNull { it.uri == oldEvent } }
                println("The old club ($old) lists $oldEvent after turning events on")
                assertTrue(findings.isEmpty(), findings.joinToString("; "))
                println("PASS")
            }
        }
    }

    /** One signed-in account and the app's repositories over it. */
    @Suppress("LongParameterList") // Each repository the steps call.
    internal class Live(
        val did: Did,
        /** The scope the PDS granted at sign-in. */
        val scope: String,
        val clients: SessionClients,
        val sessions: GroupSessions,
        val clubs: ClubRepository,
        val events: ClubEventRepository,
        val activities: ActivityRepository,
        val groups: GroupPrefsRepository,
        val outbox: OutboxProcessor,
        private val oauth: OAuthClient,
    ) {
        /** Has the AppView under test look at [club]'s spaces again now, standing in for the host's notices (see the class doc). */
        suspend fun nudge(club: Did) {
            clients.appView.procedure(NotifyClub.method, NotifyClub.Input(club))
        }

        /** [club]'s upcoming events as this account reads them, or null while the AppView refuses or doesn't know the club. */
        suspend fun upcoming(club: Did): List<ClubEventView>? = runCatching {
            clients.appView.query(GetEvents.method, GetEvents.Params(club, whenListed = ClubEventsWhen.UPCOMING)).events
        }
            .getOrNull()

        suspend fun seriesDates(club: Did, series: String): List<ClubEventView>? = runCatching {
            clients.appView.query(GetEvents.method, GetEvents.Params(club, series = series)).events
        }
            .getOrNull()

        suspend fun event(uri: AtUri): GetEvent.Output? = runCatching { events.event(uri) }.getOrNull()

        suspend fun attendees(uri: AtUri) = event(uri)?.attendees

        suspend fun whoWent(uri: AtUri) = runCatching {
            clients.appView.query(GetEventActivities.method, GetEventActivities.Params(uri)).activities
        }
            .getOrNull()

        /**
         * A club made as clubs were before events: provisioned, roles, the club space and its profile, the AppView admitted and the founder
         * confirmed, but no events space. Its session has today's club scope, as after the admin signs in as the club again.
         */
        suspend fun oldClub(http: HttpClient, handle: String): Did {
            val hostDid = field(http, "$HOST/xrpc/com.atproto.server.describeServer", "did")
            val request = buildJsonObject {
                put("handle", handle)
                put("displayName", "Old Runners")
                put("joinPolicy", JoinPolicy.APPROVAL)
                put("metaPublic", true)
            }
            val auth = suspend {
                clients.pds.query(GetServiceAuth.method, GetServiceAuth.Params(hostDid, lxm = "org.atgrp.internal.provisionGroup")).token
            }
            val club =
                oauth.provisionGroup(HOST, auth, request, AppScopes.CLUB_SCOPE).session.let { session ->
                    sessions.save(session.did, session)
                    session.did
                }
            clubs.setAbout(club, AboutRecord("Old Runners"))
            // The roles create writes (ClubRepository.writeRoles): the events space's policy names each.
            clubs.setRole(
                club,
                ClubRole.OWNER,
                RoleRecord(displayName = "Owner", permissions = OWNER_POWERS, canAssign = listOf(RoleRecord.ASSIGN_ALL)),
            )
            clubs.setMembership(club, did, listOf(ClubRole.OWNER))
            clubs.setRole(
                club,
                ClubRole.MODERATOR,
                RoleRecord(displayName = "Moderator", permissions = listOf(AtgrpScopes.MANAGE_MEMBERS, AtgrpScopes.MODERATE)),
            )
            clubs.setRole(club, ClubRole.APP, RoleRecord(displayName = "Activity Tracker"))
            clubs.setRole(
                club,
                ClubRole.ADMIN,
                RoleRecord(
                    displayName = "Admin",
                    permissions = listOf(AtgrpScopes.MANAGE_BASIC, AtgrpScopes.MANAGE_MEMBERS, AtgrpScopes.MODERATE),
                ),
            )
            sessions.call(club) { OwnSpaces(club, it).createSpace(Nsid.SPACE_CLUB, "self", clubSpacePolicy(true)) }
            val profile = AtJson.encodeToJsonElement(ClubProfileRecord.serializer(), profile(SegmentSportGroup.RUN))
            sessions.call(club) {
                OwnSpaces(club, it).putRecord(SpaceUri.of(club, Nsid.SPACE_CLUB, "self"), Nsid.CLUB_PROFILE, "self", profile)
            }
            clubs.saveAppAccess(club, on = true, joinPolicy = JoinPolicy.APPROVAL)
            clubs.confirm(club)
            check(eventually { runCatching { clubs.club(club.value) }.isSuccess })
            return club
        }

        companion object {
            /** Signs [handle] in through its PDS's authorization pages, as the app's loopback client, and builds its repositories. */
            @Suppress("LongMethod") // Builds every repository the live test reaches for.
            suspend fun signIn(http: HttpClient, config: AtprotoConfig, handle: String, password: String): Live {
                val identity = IdentityResolver(http, config)
                val oauth = OAuthClient(http, identity, config.oauth)
                val request = oauth.startAuthorization(handle)
                val session = oauth.completeAuthorization(request.pending, BrowserSignIn(handle, password).authorize(request.authorizeUrl))
                val db = inMemoryDatabase()
                val store = RoomOAuthStore(db, Clock.System, InMemorySecretCipher(), Logger)
                store.saveSession(session)
                val manager = OAuthSessionManager(oauth, store).apply { restore() }
                val clients = SessionClients(session, http, manager, config, identity, Clock.System, OutboxPacing(), AccountMarks(db))
                val account = checkNotNull(manager.restore())
                val sessions = GroupSessions(account, testClubSessions(db), oauth, http, Clock.System, Logger)
                val outbox = OutboxProcessor(db, clients, Logger)
                val writer = OutboxWriter(db, clients, Clock.System)
                val likes = LocalLikes()
                val feed = FeedRepository(db, clients, likes, Logger)
                val zones =
                    ActivityZonesStore(db, writer, clients, Clock.System, Logger, ProfileTrainingVisibility(db, clients, Clock.System))
                val tracks = PdsActivityTrackStore(db, writer, clients, Clock.System)
                val privacy = PrivacyZones(clients, Clock.System, Logger)
                val segments = testSegments(db, clients, writer, outbox, privacy, tracks)
                val activities =
                    ActivityRepository(
                        db,
                        clients,
                        outbox,
                        writer,
                        PdsActivityStreamsStore(writer, clients, Clock.System, zones),
                        tracks,
                        PdsActivitySourceStore(db, writer, clients, Clock.System),
                        PdsActivityDevicesStore(db, writer, clients, Clock.System),
                        zones,
                        ActivityPlaces(clients, Clock.System, Logger),
                        privacy,
                        RouteTrimmer(
                            db,
                            clients,
                            writer,
                            outbox,
                            privacy,
                            tracks,
                            feed.state,
                            Clock.System,
                            Logger,
                            testFormy(db, clients),
                        ),
                        feed.state,
                        likes,
                        RecentActivityTypes(db, clients, feed),
                        Clock.System,
                        segments.tracks,
                        segments.sweeper,
                        testFormy(db, clients),
                    )
                return Live(
                    session.did,
                    session.scope,
                    clients,
                    sessions,
                    ClubRepository(clients, sessions, oauth, identity, http, db, Clock.System, config),
                    ClubEventRepository(clients, sessions, Clock.System),
                    activities,
                    segments.groups,
                    outbox,
                    oauth,
                )
            }
        }
    }

    /**
     * The PDS's authorization pages as a browser walks them: load the page (its device and CSRF cookies), sign in with the account's
     * password, then consent, which answers the redirect carrying the code.
     */
    private class BrowserSignIn(private val handle: String, private val password: String) {
        private val http = HttpClient {
            followRedirects = false
            expectSuccess = false
        }
        private val cookies = mutableMapOf<String, String>()

        suspend fun authorize(authorizeUrl: String): Map<String, String> {
            val page =
                http.get(authorizeUrl) {
                    header("sec-fetch-mode", "navigate")
                    header("sec-fetch-dest", "document")
                    header("sec-fetch-site", "cross-site")
                }
            keep(page)
            check(page.status.value == 200) { "authorize page: ${page.status} ${page.bodyAsText().take(300)}" }
            val origin =
                Url(authorizeUrl).let { "${it.protocol.name}://${it.host}" + (if (it.specifiedPort > 0) ":${it.specifiedPort}" else "") }
            val signIn =
                api(origin, authorizeUrl, "sign-in") {
                    put("locale", "en")
                    put("identifier", handle)
                    put("password", password)
                    put("remember", true)
                }
            val did = signIn.getValue("account").jsonObject.getValue("did").jsonPrimitive.content
            val consent = api(origin, authorizeUrl, "consent") { put("did", did) }
            val redirect = Url(consent.getValue("url").jsonPrimitive.content)
            return parseRedirectParams(REDIRECT + "?" + redirect.encodedQuery).filterKeys { it in setOf("code", "state", "iss") }
        }

        private suspend fun api(
            origin: String,
            referer: String,
            endpoint: String,
            body: kotlinx.serialization.json.JsonObjectBuilder.() -> Unit,
        ) =
            http
                .post("$origin/@atproto/oauth-provider/~api/$endpoint") {
                    header(HttpHeaders.Origin, origin)
                    header(HttpHeaders.Referrer, referer)
                    header("sec-fetch-mode", "same-origin")
                    header("sec-fetch-site", "same-origin")
                    header("x-csrf-token", cookies["csrf-token"].orEmpty())
                    header(HttpHeaders.Cookie, cookies.entries.joinToString("; ") { "${it.key}=${it.value}" })
                    contentType(ContentType.Application.Json)
                    setBody(buildJsonObject(body).toString())
                }
                .let { response ->
                    keep(response)
                    val text = response.bodyAsText()
                    check(response.status.value == 200) { "$endpoint: ${response.status} ${text.take(300)}" }
                    AtJson.parseToJsonElement(text).jsonObject
                }

        private fun keep(response: HttpResponse) {
            response.setCookie().forEach { cookies[it.name] = it.value }
        }
    }

    internal companion object {
        const val PDS = "http://localhost:2583"
        const val PLC = "http://localhost:2582"
        const val HOST = "http://localhost:2600"
        const val REDIRECT = "http://127.0.0.1:8766/callback"
        const val ZONE = "America/Denver"
        const val MEET_LAT_E7 = 400_150_000
        const val MEET_LNG_E7 = -1_052_705_000

        fun profile(sport: String = SegmentSportGroup.RIDE) =
            ClubProfileRecord(listOf(sport), createdAt = Instant.parse("2026-12-05T10:00:00Z"))

        fun draft(handle: String, public: Boolean) =
            ClubDraft(
                handle = handle,
                about = AboutRecord(if (public) "Dawn Riders" else "Quiet Riders", description = "Club rides"),
                joinPolicy = JoinPolicy.APPROVAL,
                metaPublic = public,
                profile = profile(),
            )

        /**
         * A 6.5-minute ride starting at [start] from the meeting point and heading east at 5 m/s, a point every 10 s, as a recorded ride
         * hands over: its route for the polyline and segment track, and a track file.
         */
        fun ride(start: Instant): ActivityDraft {
            val lat = MEET_LAT_E7 / 1e7
            val lng = MEET_LNG_E7 / 1e7
            val metresPerDegree = 111_320.0 * cos(Math.toRadians(lat))
            val route =
                (0..POINTS).map { i ->
                    LocationSample(lat, lng + i * 50.0 / metresPerDegree, 1_650.0, 5.0, 5.0, start + (i * 10).seconds)
                }
            val gpx = buildString {
                append("""<?xml version="1.0"?><gpx version="1.1" creator="test"><trk><trkseg>""")
                route.forEach {
                    append("""<trkpt lat="${it.latitude}" lon="${it.longitude}"><ele>1650</ele><time>${it.time}</time></trkpt>""")
                }
                append("</trkseg></trk></gpx>")
            }
            val elapsed: Duration = (POINTS * 10).seconds
            return ActivityDraft(
                type = ActivityType(Sport.RIDE),
                title = "Dawn ride",
                description = null,
                startedAt = start,
                elapsed = elapsed,
                movingSeconds = elapsed.inWholeSeconds,
                distanceMeters = POINTS * 50.0,
                route = route,
                gpx = gpx.encodeToByteArray(),
            )
        }

        suspend fun field(http: HttpClient, url: String, name: String): String =
            AtJson.parseToJsonElement(http.get(url).bodyAsText()).jsonObject.getValue(name).jsonPrimitive.content

        suspend fun eventually(attempts: Int = ATTEMPTS, check: suspend () -> Boolean): Boolean {
            repeat(attempts) {
                if (check()) return true
                delay(2_000)
            }
            return false
        }

        suspend fun <T : Any> eventuallyNotNull(read: suspend () -> T?): T {
            repeat(ATTEMPTS) {
                read()?.let { value ->
                    return value
                }
                delay(2_000)
            }
            return assertNotNull(read(), "not served within ${ATTEMPTS * 2} s")
        }

        /** Seven minutes: past the AppView's 5-minute pull of every synced space, should a nudge not reach a member's copy. */
        const val ATTEMPTS = 210
        /** Ten minutes for the matcher's track and event jobs once the segment track is synced. */
        const val LINK_ATTEMPTS = 300
        const val POINTS = 39
    }
}

/** ClubRepository's owner powers, which an old club is given as create gives them. */
private val OWNER_POWERS =
    listOf(
        AtgrpScopes.MANAGE_ADMIN,
        "space:*?collection=com.atproto.label.record",
        "space:*?manage=update",
        "space:*?manage=create&manage=delete",
        "space:*?collection=*",
        "repo:*",
    )
