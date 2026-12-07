package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.api.AvatarUrls
import io.github.solcott.activitytracker.appview.api.ClubImageUrls
import io.github.solcott.activitytracker.appview.api.ClubViews
import io.github.solcott.activitytracker.appview.api.MediaUrls
import io.github.solcott.activitytracker.appview.api.SegmentViews
import io.github.solcott.activitytracker.appview.api.TrailStewardViews
import io.github.solcott.activitytracker.appview.api.XrpcError
import io.github.solcott.activitytracker.appview.db.ClubEvents
import io.github.solcott.activitytracker.appview.db.ClubRsvps
import io.github.solcott.activitytracker.appview.db.ClubTrailUpdates
import io.github.solcott.activitytracker.appview.db.PathSegments
import io.github.solcott.activitytracker.appview.db.Paths
import io.github.solcott.activitytracker.appview.db.Stewardships
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.appview.index.setConfirmation
import io.github.solcott.activitytracker.appview.index.storeClubHandle
import io.github.solcott.activitytracker.appview.index.updateClubAccess
import io.github.solcott.activitytracker.appview.index.upsertClubRecord
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.StewardBox
import io.github.solcott.activitytracker.appview.segments.StewardshipDecision
import io.github.solcott.activitytracker.appview.segments.StewardshipDecisions
import io.github.solcott.activitytracker.appview.segments.isLiveTrailUpdatePhoto
import io.github.solcott.activitytracker.appview.segments.recordStewardDomain
import io.github.solcott.activitytracker.appview.segments.stewardedSubjects
import io.github.solcott.activitytracker.appview.segments.stewardshipStanding
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubEventKind
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.ClubTrailKind
import io.github.solcott.activitytracker.lexicon.app.GetClub
import io.github.solcott.activitytracker.lexicon.app.GetClubTrails
import io.github.solcott.activitytracker.lexicon.app.GetSegment
import io.github.solcott.activitytracker.lexicon.app.GetTrailReports
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import io.github.solcott.activitytracker.lexicon.community.CalendarEventStatus
import io.github.solcott.activitytracker.lexicon.community.CalendarRsvpStatus
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonObject
import org.jetbrains.exposed.v1.jdbc.insert
import org.jetbrains.exposed.v1.jdbc.selectAll

/** Trail stewards (clubs/trail-stewards, segments/trail-updates): stewardships, their updates on trails, Our trails and the decisions. */
class TrailStewardsTest : TrailReportTestBase() {
    private val draper = "did:plc:draper"
    private val operator = "did:plc:operator"
    private val domains = ClubDomains(setOf(".clubs.test"))
    private val stewards = TrailStewardViews(db, ClubImageUrls("https://appview.test"), domains, clock)
    private val decisions = StewardshipDecisions(db, domains, clock)
    private val views =
        SegmentViews(
            db,
            AvatarUrls("https://appview.test"),
            clock,
            segmentImporter = Did(importer),
            media = MediaUrls("https://appview.test"),
            stewards = stewards,
        )
    private val other = segmentUri("3kz", importer)

    @BeforeTest
    fun setUp() {
        activeSegment()
        activeSegment("3kz")
        organization(draper, "Draper Trail Alliance", handle = "drapertrails.org", members = mapOf(alice to listOf(ClubRole.ADMIN)))
    }

    private fun now() = clock.now.toEpochMilliseconds()

    private fun json(text: String) = AtJson.parseToJsonElement(text).jsonObject

    private fun clubSpace(club: String, type: String) = SpaceUri.of(Did(club), type, "self")

    /** An organization club with [handle] and [members] (DID to roles), all confirmed, readable in full by the AppView. */
    private fun organization(
        did: String,
        name: String,
        handle: String,
        members: Map<String, List<String>> = emptyMap(),
        kind: String = "organization",
    ) = runBlocking {
        db.tx {
            val club = Did(did)
            val meta = clubSpace(did, Nsid.ATGRP_META)
            val membersSpace = clubSpace(did, Nsid.ATGRP_MEMBERS)
            upsertClubRecord(meta, Nsid.ATGRP_ABOUT, "self", json("""{"${'$'}type":"org.atgrp.about","displayName":"$name"}"""), now())
            upsertClubRecord(
                meta,
                POLICY,
                "self",
                json("""{"${'$'}type":"$POLICY","policy":{"${'$'}type":"org.atgrp.policy","grants":[],"publicRead":true}}"""),
                now(),
            )
            upsertClubRecord(
                clubSpace(did, Nsid.SPACE_CLUB),
                Nsid.CLUB_PROFILE,
                "self",
                json(
                    """{"${'$'}type":"${Nsid.CLUB_PROFILE}","sports":["ride"],"kind":"$kind","createdAt":"2026-10-14T07:00:00Z"}""",
                ),
                now(),
            )
            storeClubHandle(club, handle, now() + 1.days.inWholeMilliseconds)
            members.forEach { (member, roles) ->
                upsertClubRecord(
                    membersSpace,
                    Nsid.ATGRP_MEMBERSHIP,
                    member,
                    json(
                        """{"${'$'}type":"org.atgrp.membership","roles":[${roles.joinToString { "\"$it\"" }}],""" +
                            """"createdAt":"2026-10-14T07:00:00Z"}""",
                    ),
                    now(),
                )
                setConfirmation(club, Did(member), "3m1", present = true, now = now())
            }
            updateClubAccess(club, membersSpace, synced = true, now = now())
        }
    }

    /** [club]'s application for [subjects], or for [area]. */
    private fun apply(club: String = draper, subjects: List<String> = listOf(seg), area: StewardBox? = null) = runBlocking {
        val areaJson = area?.let { ""","area":{"minLat":${it.minLat},"minLng":${it.minLng},"maxLat":${it.maxLat},"maxLng":${it.maxLng}}""" }
        db.tx {
            upsertClubRecord(
                clubSpace(club, Nsid.SPACE_CLUB),
                Nsid.CLUB_STEWARDSHIP_APPLICATION,
                "self",
                json(
                    """{"${'$'}type":"${Nsid.CLUB_STEWARDSHIP_APPLICATION}","subjects":[${subjects.joinToString { "\"$it\"" }}]""" +
                        """${areaJson.orEmpty()},"about":"We build trails","relationship":"Draper City partner",""" +
                        """"contact":"info@drapertrails.org",""" +
                        """"createdAt":"2026-11-01T00:00:00Z"}""",
                ),
                now(),
            )
        }
    }

    private fun approve(club: String = draper, subjects: List<String>? = null, area: StewardBox? = null) = runBlocking {
        assertEquals(StewardshipDecision.Done, decisions.approve(club, subjects, area, operator))
    }

    /** [club]'s trail update [rkey] on [subjects], posted now. */
    @Suppress("LongParameterList")
    private fun update(
        rkey: String,
        subjects: List<String> = listOf(seg),
        status: String? = null,
        notice: String? = null,
        conditions: List<String> = emptyList(),
        expires: kotlin.time.Duration = 30.days,
        club: String = draper,
        reopens: kotlin.time.Instant? = null,
        photos: List<String> = emptyList(),
    ) = runBlocking {
        val fields =
            listOfNotNull(
                status?.let { """"status":"$it"""" },
                reopens?.let { """"reopensAt":"$it"""" },
                notice?.let { """"notice":"$it"""" },
                """"conditions":[${conditions.joinToString { "\"$it\"" }}]""",
                """"subjects":[${subjects.joinToString { "\"$it\"" }}]""",
                """"images":[${photos.joinToString { photoJson(it) }}]""",
                """"expiresAt":"${clock.now + expires}"""",
                """"createdAt":"${clock.now}"""",
            )
        db.tx {
            upsertClubRecord(
                clubSpace(club, Nsid.SPACE_CLUB_TRAILS),
                Nsid.CLUB_TRAIL_UPDATE,
                rkey,
                json("""{"${'$'}type":"${Nsid.CLUB_TRAIL_UPDATE}",${fields.joinToString(",")}}"""),
                now(),
            )
        }
    }

    private fun photoJson(cid: String) =
        """{"image":{"${'$'}type":"blob","ref":{"${'$'}link":"$cid"},"mimeType":"image/jpeg","size":1000},"alt":"Photo"}"""

    private fun servesPhoto(cid: String, club: String = draper) = runBlocking { db.tx { isLiveTrailUpdatePhoto(club, cid, now()) } }

    private fun segmentView(uri: String = seg, viewer: String? = null) = runBlocking {
        views.segment(viewer?.let(::Did), GetSegment.Params(AtUri(uri))).segment
    }

    @Test
    fun anApprovedStewardsUpdateShowsOnItsTrailsOnly() {
        apply()
        approve()
        update(
            "3ku1",
            subjects = listOf(seg, other),
            status = OfficialTrailState.CLOSED,
            notice = "Bridge out",
            conditions = listOf("muddy"),
        )
        val stewardship = assertNotNull(segmentView().stewardship)
        assertEquals("drapertrails.org", stewardship.club.domain?.value)
        assertEquals("Draper Trail Alliance", stewardship.club.displayName)
        assertEquals(OfficialTrailState.CLOSED, stewardship.status?.state)
        assertEquals("Bridge out", stewardship.notice?.text)
        assertEquals(listOf("muddy"), stewardship.tags)
        assertNull(segmentView(other).stewardship, "outside its stewardship nothing applies")
    }

    @Test
    fun noStewardshipBeforeApprovalOrAfterRejection() {
        apply()
        update("3ku1", status = OfficialTrailState.CLOSED)
        assertNull(segmentView().stewardship, "waiting counts for nothing")
        runBlocking { assertEquals(StewardshipDecision.Done, decisions.reject(draper, operator)) }
        assertNull(segmentView().stewardship)
        assertEquals(ClubStewardshipState.REJECTED, runBlocking { decisions.entry(draper) }?.state)
        later(1.hours)
        apply(subjects = listOf(seg, other))
        assertEquals(ClubStewardshipState.WAITING, runBlocking { decisions.entry(draper) }?.state, "a new application is open again")
    }

    @Test
    fun theNewestNoticeReplacesOlderOnesAndExpires() {
        apply()
        approve()
        update("3ku1", notice = "Old notice", expires = 2.days)
        later(1.hours)
        update("3ku2", notice = "New notice", expires = 1.days)
        assertEquals("New notice", segmentView().stewardship?.notice?.text)
        later(1.days + 1.hours)
        assertEquals("Old notice", segmentView().stewardship?.notice?.text, "once the newer one expired")
        later(1.days)
        assertNull(segmentView().stewardship?.notice)
    }

    @Test
    fun aStatusOutlivesNewerUpdatesWithoutOneAndTagsLeadFor14Days() {
        apply()
        approve()
        update("3ku1", status = OfficialTrailState.CLOSED, conditions = listOf("muddy"))
        later(1.hours)
        update("3ku2", notice = "Volunteers Saturday")
        val stewardship = assertNotNull(segmentView().stewardship)
        assertEquals(OfficialTrailState.CLOSED, stewardship.status?.state)
        assertEquals(listOf("muddy"), stewardship.tags)
        later(15.days)
        assertEquals(emptyList(), segmentView().stewardship?.tags)
        assertEquals(OfficialTrailState.CLOSED, segmentView().stewardship?.status?.state, "the status lasts until it expires")
    }

    @Test
    fun anUpdateCapsAt90Days() {
        apply()
        approve()
        update("3ku1", status = OfficialTrailState.CLOSED, expires = 200.days)
        val expires = runBlocking { db.tx { ClubTrailUpdates.selectAll().single()[ClubTrailUpdates.expiresAt] } }
        assertEquals((clock.now + 90.days).toEpochMilliseconds(), expires)
    }

    @Test
    fun stewardshipLapsesSevenDaysAfterTheDomainFails() {
        apply()
        approve()
        update("3ku1", status = OfficialTrailState.CLOSED, expires = 60.days)
        runBlocking { db.tx { recordStewardDomain(draper, "draper.clubs.test", domains, now()) } }
        assertEquals(ClubStewardshipState.LAPSING, runBlocking { decisions.entry(draper) }?.state)
        assertNotNull(segmentView().stewardship, "still a steward while lapsing")
        later(7.days)
        assertEquals(ClubStewardshipState.LAPSED, runBlocking { decisions.entry(draper) }?.state)
        assertNull(segmentView().stewardship)
        runBlocking { db.tx { recordStewardDomain(draper, "drapertrails.org", domains, now()) } }
        assertNotNull(segmentView().stewardship, "back once it verifies")
        assertNull(runBlocking { db.tx { Stewardships.selectAll().single()[Stewardships.domainFailingSince] } })
    }

    @Test
    fun approvalNeedsAnOrganizationsOwnDomainAndNarrowsToWhatWasAsked() = runBlocking {
        organization("did:plc:hosted", "Hosted", handle = "hosted.clubs.test")
        apply(club = "did:plc:hosted")
        assertEquals("no-domain", (decisions.approve("did:plc:hosted", null, null, operator) as StewardshipDecision.Refused).reason)
        apply(subjects = listOf(seg, other))
        val outside = segmentUri("3kx", importer)
        assertEquals("not-asked", (decisions.approve(draper, listOf(outside), null, operator) as StewardshipDecision.Refused).reason)
        approve(subjects = listOf(seg))
        val entry = assertNotNull(decisions.entry(draper))
        assertEquals(listOf(seg), entry.approvedSubjects)
        assertEquals(operator, entry.decidedBy)
        assertNull(segmentView(other).stewardship, "narrowed away")
    }

    @Test
    fun anAreaCoversTheTrailsWithinIt() = runBlocking {
        val box = StewardBox(Int.MIN_VALUE / 2, Int.MIN_VALUE / 2, Int.MAX_VALUE / 2, Int.MAX_VALUE / 2)
        apply(subjects = emptyList(), area = box)
        approve()
        update("3ku1", subjects = listOf(other), status = OfficialTrailState.OPEN)
        assertEquals(OfficialTrailState.OPEN, segmentView(other).stewardship?.status?.state)
        // Our trails lists the segments within the area too, as its coverage counts them, with no CID for a path.
        val listed = stewards.clubTrails(null, GetClubTrails.Params(Did(draper))).trails
        assertTrue(listed.any { it.uri.toString() == other && it.kind == ClubTrailKind.SEGMENT && it.cid != null })
        assertTrue(listed.filter { it.kind == ClubTrailKind.PATH }.all { it.cid == null })
    }

    @Test
    fun suspensionEndsTheStewardship() = runBlocking {
        apply()
        approve()
        update("3ku1", status = OfficialTrailState.CLOSED)
        assertIs<StewardshipDecision.Done>(decisions.suspend(draper, operator))
        assertNull(segmentView().stewardship)
        assertEquals(ClubStewardshipState.SUSPENDED, decisions.entry(draper)?.state)
    }

    @Test
    fun ourTrailsListsClosedFirstAndRefusesNonStewards() = runBlocking {
        apply(subjects = listOf(seg, other))
        assertEquals(
            GetClubTrails.NOT_STEWARD,
            runCatching { stewards.clubTrails(null, GetClubTrails.Params(Did(draper))) }.exceptionOrNull().let { (it as XrpcError).error },
        )
        approve()
        update("3ku1", subjects = listOf(other), status = OfficialTrailState.CLOSED, notice = "Bridge out")
        val trails = stewards.clubTrails(null, GetClubTrails.Params(Did(draper))).trails
        assertEquals(listOf(other, seg), trails.map { it.uri.value })
        assertEquals(ClubTrailKind.SEGMENT, trails.first().kind)
        assertEquals("Bridge out", trails.first().notice?.text)
        assertNull(trails.last().status)
    }

    @Test
    fun aReportNamingAClubIsItsOnlyWhileItsAuthorPostsForIt() = runBlocking {
        organization(
            "did:plc:mtb",
            "Draper MTB",
            handle = "mtb.clubs.test",
            members = mapOf(alice to listOf(ClubRole.ADMIN), bob to listOf(ClubRole.MEMBER)),
        )
        effort(alice)
        effort(bob)
        commitAs(
            alice,
            Nsid.FEED_TRAIL_REPORT,
            "3kr1",
            reportJson(listOf("muddy"), null, emptyList()).replace(""""createdAt"""", """"club":"did:plc:mtb","createdAt""""),
        )
        commitAs(
            bob,
            Nsid.FEED_TRAIL_REPORT,
            "3kr2",
            reportJson(listOf("dry"), null, emptyList()).replace(""""createdAt"""", """"club":"did:plc:mtb","createdAt""""),
        )
        val reports = views.trailReports(null, GetTrailReports.Params(AtUri(seg))).reports.associateBy { it.uri.value }
        assertEquals("Draper MTB", reports.getValue(reportUri("3kr1")).club?.displayName)
        assertNull(reports.getValue(reportUri("3kr2", bob)).club, "a plain member's report is their own")
    }

    @Test
    fun theNextWorkDayShowsToThoseWhoMaySeeTheClubsEvents() = runBlocking {
        val start = (clock.now + 6.days).toEpochMilliseconds()
        db.tx {
            ClubEvents.insert {
                it[clubDid] = draper
                it[rkey] = "3ke1"
                it[uri] = "at://$draper/${Nsid.CALENDAR_EVENT}/3ke1"
                it[cid] = "bafyevent"
                it[name] = "Bridge approach"
                it[startsAt] = start
                it[endsAt] = start + 3.hours.inWholeMilliseconds
                it[kind] = ClubEventKind.WORKDAY
                it[routeUri] = seg
                it[timeZone] = "America/Denver"
                it[indexedAt] = now()
            }
            ClubRsvps.insert {
                it[clubDid] = draper
                it[eventRkey] = "3ke1"
                it[authorDid] = alice
                it[status] = CalendarRsvpStatus.GOING
                it[firstGoingAt] = now()
                it[indexedAt] = now()
            }
        }
        val workday = assertNotNull(segmentView(viewer = alice).nextWorkday)
        assertEquals("Bridge approach", workday.name)
        assertEquals(1, workday.goingCount)
        assertTrue(segmentView(viewer = null).nextWorkday == null, "a signed-out viewer sees no club's events")
        later(7.days)
        assertNull(segmentView(viewer = alice).nextWorkday, "gone once it starts")
    }

    @Test
    fun aReopeningDateCountsOnlyWithClosed() {
        apply()
        approve()
        update("3ku1", status = OfficialTrailState.OPEN, reopens = clock.now + 3.days)
        assertNull(segmentView().stewardship?.status?.reopensAt, "an open trail has no reopening date")
        later(1.hours)
        update("3ku2", status = OfficialTrailState.CLOSED, reopens = clock.now + 3.days)
        assertEquals(clock.now + 3.days, segmentView().stewardship?.status?.reopensAt)
    }

    @Test
    fun ourTrailsShowsTheClubsOwnWordWhereAnEarlierStewardHoldsTheTrail() = runBlocking {
        apply()
        approve()
        later(1.hours)
        val county = "did:plc:county"
        organization(county, "County Parks", handle = "countyparks.org")
        apply(club = county, subjects = listOf(seg))
        approve(club = county)
        update("3ku1", status = OfficialTrailState.CLOSED, club = county)
        assertNull(segmentView().stewardship?.status, "the trail's page shows the earlier steward, who said nothing")
        assertEquals("Draper Trail Alliance", segmentView().stewardship?.club?.displayName)
        val ours = stewards.clubTrails(null, GetClubTrails.Params(Did(county))).trails.single()
        assertEquals(OfficialTrailState.CLOSED, ours.status?.state, "Our trails shows what the club itself said")
    }

    @Test
    fun approvingWithNoBoxKeepsOnlyTheNamedTrails() = runBlocking {
        val box = StewardBox(Int.MIN_VALUE / 2, Int.MIN_VALUE / 2, Int.MAX_VALUE / 2, Int.MAX_VALUE / 2)
        apply(subjects = listOf(seg), area = box)
        val both = decisions.approve(draper, listOf(seg), box, operator, noArea = true)
        assertEquals("invalid", (both as StewardshipDecision.Refused).reason)
        assertEquals(StewardshipDecision.Done, decisions.approve(draper, listOf(seg), null, operator, noArea = true))
        assertNull(decisions.entry(draper)?.approvedArea)
        assertNotNull(segmentView().stewardship)
        assertNull(segmentView(other).stewardship, "the box asked for wasn't approved")
    }

    @Test
    fun aDecisionOnAnApplicationReplacedSinceIsRefused() = runBlocking {
        apply()
        val seen = assertNotNull(decisions.entry(draper)?.appliedAt)
        later(1.hours)
        apply(subjects = listOf(seg, other))
        for (decision in
            listOf(
                decisions.approve(draper, null, null, operator, seen = seen),
                decisions.reject(draper, operator, seen = seen),
            )) {
            assertEquals("changed", (decision as StewardshipDecision.Refused).reason)
        }
        assertEquals(ClubStewardshipState.WAITING, decisions.entry(draper)?.state, "nothing decided")
        val current = assertNotNull(decisions.entry(draper)?.appliedAt)
        assertEquals(StewardshipDecision.Done, decisions.approve(draper, null, null, operator, seen = current))
    }

    @Test
    fun aReportNamingAClubThatIsNoOrganizationIsTheAuthorsOwn() = runBlocking {
        organization(
            "did:plc:social",
            "Saturday Riders",
            handle = "social.clubs.test",
            members = mapOf(alice to listOf(ClubRole.OWNER)),
            kind = "club",
        )
        effort(alice)
        commitAs(
            alice,
            Nsid.FEED_TRAIL_REPORT,
            "3kr1",
            reportJson(listOf("muddy"), null, emptyList()).replace(""""createdAt"""", """"club":"did:plc:social","createdAt""""),
        )
        assertNull(views.trailReports(null, GetTrailReports.Params(AtUri(seg))).reports.single().club)
    }

    @Test
    fun anUnconfirmedAdminSeesTheStewardshipAsEveryoneDoes() = runBlocking {
        val clubs =
            ClubViews(db, AvatarUrls("https://appview.test"), ClubImageUrls("https://appview.test"), Did("did:web:appview.test"), stewards)
        db.tx {
            // Bob's membership names him admin, but the club never confirmed it.
            upsertClubRecord(
                clubSpace(draper, Nsid.ATGRP_MEMBERS),
                Nsid.ATGRP_MEMBERSHIP,
                bob,
                json("""{"${'$'}type":"org.atgrp.membership","roles":["${ClubRole.ADMIN}"],"createdAt":"2026-10-14T07:00:00Z"}"""),
                now(),
            )
        }
        apply()
        assertEquals(StewardshipDecision.Done, decisions.reject(draper, operator))
        suspend fun seenBy(viewer: String) = clubs.club(Did(viewer), GetClub.Params(draper)).club.stewardship
        assertEquals(ClubStewardshipState.REJECTED, seenBy(alice)?.state, "a confirmed admin sees every state")
        assertNull(seenBy(bob), "an unconfirmed one only an active stewardship")
        approve()
        assertEquals(ClubStewardshipState.APPROVED, seenBy(bob)?.state)
    }

    @Test
    fun anUpdatesPhotosAreServedOnlyWhileItsClubIsAnActiveSteward() {
        val county = "did:plc:county"
        organization(county, "County Parks", handle = "countyparks.org")
        update("3ku1", notice = "Bridge out", photos = listOf(photoCid(1)), club = county)
        assertTrue(!servesPhoto(photoCid(1), club = county), "an organization with no stewardship")
        apply()
        approve()
        update("3ku2", notice = "Bridge out", photos = listOf(photoCid(2)))
        assertTrue(servesPhoto(photoCid(2)))
        runBlocking { assertIs<StewardshipDecision.Done>(decisions.suspend(draper, operator)) }
        assertTrue(!servesPhoto(photoCid(2)), "not once suspended")
        approve()
        assertTrue(servesPhoto(photoCid(2)))
        label(draper, "!takedown")
        assertTrue(!servesPhoto(photoCid(2)), "nor once the club is taken down")
    }

    @Test
    fun ourTrailsCountsOnlyServedTrailsTowardItsLimit() = runBlocking {
        val box = StewardBox(Int.MIN_VALUE / 2, Int.MIN_VALUE / 2, Int.MAX_VALUE / 2, Int.MAX_VALUE / 2)
        apply(subjects = listOf(seg), area = box)
        approve()
        label(seg, "!takedown")
        val active = assertNotNull(db.tx { stewardshipStanding(draper, now()) }?.active)
        assertEquals(
            listOf(other),
            db.tx { stewardedSubjects(active, null, limit = 1) },
            "the taken-down segment doesn't fill the one place",
        )
        assertTrue(stewards.clubTrails(null, GetClubTrails.Params(Did(draper))).trails.none { it.uri.value == seg })
    }

    @Test
    fun aWorkDayOnATrailASegmentLiesOnCountsOnlyServedTrailsAndUncancelledEvents() = runBlocking {
        val path = "at://$importer/${Nsid.FEED_PATH}/3kp"
        val start = (clock.now + 6.days).toEpochMilliseconds()
        db.tx {
            Paths.insert {
                it[uri] = path
                it[cid] = "bafypath"
                it[authorDid] = importer
                it[kind] = "trail"
                it[name] = "Wiggly Woods Trail"
                it[lines] = ""
                it[lengthM] = 1000
                it[minLatE7] = 0
                it[maxLatE7] = 0
                it[minLngE7] = 0
                it[maxLngE7] = 0
                it[dataSource] = "osm"
                it[license] = "ODbL-1.0"
                it[indexedAt] = now()
            }
            PathSegments.insert {
                it[pathUri] = path
                it[segmentUri] = seg
            }
            for ((rkey, status) in listOf("3ke1" to CalendarEventStatus.CANCELLED, "3ke2" to null)) {
                ClubEvents.insert {
                    it[clubDid] = draper
                    it[ClubEvents.rkey] = rkey
                    it[uri] = "at://$draper/${Nsid.CALENDAR_EVENT}/$rkey"
                    it[cid] = "bafyevent"
                    it[name] = "Work day $rkey"
                    it[startsAt] = start + if (status == null) 1 else 0
                    it[endsAt] = start + 3.hours.inWholeMilliseconds
                    it[kind] = ClubEventKind.WORKDAY
                    it[routeUri] = path
                    it[ClubEvents.status] = status
                    it[timeZone] = "America/Denver"
                    it[indexedAt] = now()
                }
            }
        }
        assertEquals("Work day 3ke2", segmentView(viewer = alice).nextWorkday?.name, "the cancelled one is left out")
        label(path, "!takedown")
        assertNull(segmentView(viewer = alice).nextWorkday, "a work day on a trail that isn't served doesn't reach its segments")
    }

    private companion object {
        const val POLICY = "com.atproto.space.policy"
    }
}
