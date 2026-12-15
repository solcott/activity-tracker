package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.MapViewport
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipState
import io.github.solcott.activitytracker.lexicon.app.ClubStewardshipView
import io.github.solcott.activitytracker.lexicon.app.ClubTrailKind
import io.github.solcott.activitytracker.lexicon.app.ClubTrailRace
import io.github.solcott.activitytracker.lexicon.app.ClubTrailView
import io.github.solcott.activitytracker.lexicon.app.ClubViewerState
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.OrganizationKind
import io.github.solcott.activitytracker.lexicon.app.OrganizationView
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.TrailNoticeView
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.ContentState
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

// Looking after trails (clubs/trail-stewards): Draper Trail Alliance's Stewardship section in each state, its domain setup, and its
// application.

object ClubStewardSamples {
    const val CLUB = "did:plc:lonepeak"
    private const val DOMAIN = "drapertrails.org"

    private fun stewardship(state: String, trails: Int? = null) =
        ClubStewardshipView(
            state = state,
            trailCount = trails,
            appliedAt = Fixed.NOW - 10.days,
            decidedAt = (Fixed.NOW - 8.days).takeIf { state != ClubStewardshipState.WAITING },
            domainFailingSince = (Fixed.NOW - 2.days).takeIf { state == ClubStewardshipState.LAPSING },
        )

    private fun verified(view: ClubStewardshipView? = null) = StewardshipSection(domain = DOMAIN, handle = DOMAIN, stewardship = view)

    /** The section by state: no domain yet, verified with Apply, waiting, approved, lapsing, lapsed and rejected. */
    val sections: Map<String, StewardshipSection>
        get() =
            mapOf(
                "noDomain" to StewardshipSection(handle = "lonepeak.example.com"),
                "verified" to verified(),
                "waiting" to verified(stewardship(ClubStewardshipState.WAITING)),
                "approved" to
                    verified(stewardship(ClubStewardshipState.APPROVED, trails = 14))
                        .copy(
                            staffOf =
                                OrganizationView(
                                    did = Did("did:plc:slcoparks"),
                                    handle = Handle("slco.gov"),
                                    kind = OrganizationKind.LAND_MANAGER,
                                    displayName = "Salt Lake County Parks",
                                    domain = Handle("slco.gov"),
                                    organizationClass = "government",
                                ),
                        ),
                "lapsing" to verified(stewardship(ClubStewardshipState.LAPSING, trails = 14)),
                "lapsed" to StewardshipSection(handle = DOMAIN, stewardship = stewardship(ClubStewardshipState.LAPSED)),
                "rejected" to verified(stewardship(ClubStewardshipState.REJECTED)),
            )

    /** The domain setup sheet: typed, checked and not pointing yet, checked and ready, and a failed use. */
    val setups: Map<String, DomainSetup>
        get() =
            mapOf(
                "domainTyped" to DomainSetup(CLUB, textFieldStateOf(DOMAIN), typed = DOMAIN),
                "domainNotReady" to DomainSetup(CLUB, textFieldStateOf(DOMAIN), typed = DOMAIN, ready = false),
                "domainReady" to DomainSetup(CLUB, textFieldStateOf(DOMAIN), typed = DOMAIN, ready = true),
                "domainFailed" to
                    DomainSetup(
                        CLUB,
                        textFieldStateOf(DOMAIN),
                        typed = DOMAIN,
                        ready = true,
                        error = UiError(UiError.Kind.UseDomain, DataError.Network),
                    ),
            )
}

/** The application: blank, with results and picks, an area set and every text filled in, and waiting to sign in as the club. */
object StewardshipApplicationSamples {
    private val viewport = MapViewport.ofDegrees(40.47, -111.87, 40.53, -111.79, 40.5, -111.83)

    private val results =
        persistentListOf(
            ApplicationTrail("at://did:plc:importer/app.activitytracker.feed.path/clark", "Clark's Trail", picked = true),
            ApplicationTrail("at://did:plc:importer/app.activitytracker.feed.path/ghost", "Ghost Falls"),
            ApplicationTrail("at://did:plc:importer/app.activitytracker.feed.segment/rush", "Rush (downhill)"),
        )

    private val blank = StewardshipApplicationState(club = ClubStewardSamples.CLUB, clubName = "Draper Trail Alliance")

    private val filled =
        blank.copy(
            search = textFieldStateOf("cla"),
            results = results,
            picked = persistentListOf(results[0]),
            area = fakeClubArea,
            viewport = viewport,
            about = textFieldStateOf("A volunteer trail crew building and maintaining Corner Canyon's trails since 2009."),
            relationship = textFieldStateOf("Volunteer partner of Draper City Parks under a maintenance agreement."),
            contact = textFieldStateOf("crew@drapertrails.org"),
            textsFit = true,
        )

    val all: Map<String, StewardshipApplicationState>
        get() =
            mapOf(
                "blank" to blank,
                SampleKind.LOADED to filled,
                "submitting" to filled.copy(submitting = true),
                "needsSignIn" to filled.copy(needsClubSignIn = true),
                "failed" to filled.copy(error = UiError(UiError.Kind.ApplyToSteward, DataError.Network)),
                "landManager" to
                    filled.copy(
                        clubName = "SLCo Parks Trails",
                        landManager = true,
                        jurisdiction = textFieldStateOf("Salt Lake County"),
                        jurisdictionFits = true,
                        about = textFieldStateOf("Salt Lake County Parks & Recreation's trail crew, posting for the county."),
                        relationship = textFieldStateOf("The county manages these trails directly."),
                        contact = textFieldStateOf("trails@slco.gov"),
                        picked = persistentListOf(),
                        area = null,
                    ),
            )
}

/** Our trails (clubs/trail-stewards): Draper Trail Alliance's trails for a member who may post and for a rider, and the status sheet. */
object ClubTrailsSamples {
    private val zone = TimeZone.of("America/Denver")

    private val stewardClub
        get() =
            fakeClubView(
                    fakeClub(name = "Draper Trail Alliance", roles = listOf(ClubRole.STEWARD, ClubRole.MEMBER))
                        .copy(kind = ClubKind.ORGANIZATION, domain = Handle("drapertrails.org")),
                )
                .copy(stewardship = ClubStewardshipView(ClubStewardshipState.APPROVED, trailCount = 4, decidedAt = Fixed.NOW - 30.days))

    @Suppress("LongParameterList") // One knob per way a sample row differs.
    private fun trail(
        rkey: String,
        name: String,
        kind: String = ClubTrailKind.PATH,
        closedUntil: Instant? = null,
        closed: Boolean = false,
        notice: String? = null,
        tags: List<String> = emptyList(),
    ) =
        ClubTrailView(
            uri = AtUri("at://did:plc:importer/${if (kind == ClubTrailKind.PATH) Nsid.FEED_PATH else Nsid.FEED_SEGMENT}/$rkey"),
            kind = kind,
            name = name,
            status =
                StewardStatus(
                    state = if (closed || closedUntil != null) OfficialTrailState.CLOSED else OfficialTrailState.OPEN,
                    setAt = Fixed.NOW - 2.days,
                    update = AtUri("at://${ClubStewardSamples.CLUB}/app.activitytracker.club.trailUpdate/3kup$rkey"),
                    reopensAt = closedUntil,
                ),
            notice =
                notice?.let {
                    TrailNoticeView(
                        AtUri("at://${ClubStewardSamples.CLUB}/app.activitytracker.club.trailUpdate/3kup$rkey"),
                        text = it,
                        postedAt = Fixed.NOW - 2.days,
                        expiresAt = Fixed.NOW + 12.days,
                    )
                },
            tags = tags,
            updatedAt = Fixed.NOW - 2.days,
        )

    /** Our trails as the AppView serves them; an organization's page shows the same club's (clubs/organization-accounts). */
    internal val trails =
        persistentListOf(
            trail("clark", "Clark's Trail", closedUntil = Fixed.NOW + 12.days, notice = "Reroute around the slide. Use Ghost Falls."),
            trail("bridge", "Bridge approach", closed = true),
            trail("ghost", "Ghost Falls", tags = listOf(TrailCondition.MUDDY, TrailCondition.DOWNED_TREE)),
            trail("rush", "Rush (downhill)", kind = ClubTrailKind.SEGMENT),
        )

    private val groups = ClubTrailGroups.of(trails, Fixed.NOW, zone)

    /** Corner Canyon Classic, three days on from 7:00 AM to 2:00 PM, whose course grant is approved (segments/trail-updates). */
    private val raceStart = Fixed.NOW + 3.days
    private val race =
        ClubTrailRace(
            event = AtUri("at://${ClubStewardSamples.CLUB}/community.lexicon.calendar.event/3krace"),
            name = "Corner Canyon Classic",
            windowStart = raceStart,
            windowEnd = raceStart + 7.hours,
            grantEnd = raceStart + 13.hours,
        )

    /** The race's course in Our trails: Clark's scheduled closed for the window, Rush with nothing posted yet. */
    private val raceTrails =
        persistentListOf(
            trail("raceclark", "Clark's", kind = ClubTrailKind.SEGMENT, closed = true).let { t ->
                t.copy(
                    status = t.status?.copy(startsAt = race.windowStart, endsAt = race.windowEnd, reopensAt = race.windowEnd),
                    race = race.copy(position = 1),
                )
            },
            trail("racerush", "Rush", kind = ClubTrailKind.SEGMENT).copy(status = null, updatedAt = null, race = race.copy(position = 2)),
        )

    private val withRace = ClubTrailGroups.of(trails + raceTrails, Fixed.NOW, zone)

    /** The rows an organization's page lists as its latest updates. */
    val latestRows: ImmutableList<ClubTrailRow>
        get() = trails.map { ClubStewardTexts.row(it, Fixed.NOW, zone) }.toImmutableList()

    private fun onTrails(roles: List<String>, content: ContentState<ClubTrailGroups> = ContentStates.loaded(groups)) =
        stewardClub.let { club ->
            ClubState(
                ClubStewardSamples.CLUB,
                ContentStates.loaded(club.copy(basic = club.basic.copy(viewer = ClubViewerState(member = true, roles = roles)))),
                ClubSamples.members,
                chosenTab = ClubTab.Trails,
                viewerDid = Fixed.ALICE.value,
                trails = content,
                canPostTrails = roles.any { it in ClubRole.TRAIL_POSTERS },
            )
        }

    private val poster = persistentListOf(ClubRole.STEWARD, ClubRole.MEMBER)

    /** When the sheet's closure says the trail reopens. */
    private val reopens = LocalDate(2026, 6, 13)

    /** A member who may post, with Our trails in each loading state. */
    val all: Map<String, ClubState>
        get() =
            mapOf(
                SampleKind.LOADING to onTrails(poster, ContentStates.loading(ClubTrailGroups())),
                SampleKind.FAILED to onTrails(poster, ContentStates.failed(ClubTrailGroups())),
                SampleKind.LOADED to onTrails(poster),
                SampleKind.REFRESHING to onTrails(poster, ContentStates.refreshing(groups)),
                SampleKind.REFRESH_FAILED to onTrails(poster, ContentStates.refreshFailed(groups)),
            )

    private fun sheet(picking: Boolean = false, closed: Boolean = true) =
        TrailStatusSheet(
            title = if (picking) ClubStewardTexts.severalTitle(2) else AppText.written("Clark's Trail"),
            subjects = persistentListOf(trails[0].uri.value),
            picks = groups.let { it.closed + it.open }.map { TrailPick(it.uri, it.name, it.uri == trails[0].uri.value) }.toImmutableList(),
            picking = picking,
            closed = closed,
            reopensOn = reopens.takeIf { closed },
            notice = textFieldStateOf("Bridge rebuild at the creek crossing. Use Ghost Falls to get around it."),
            surface = TrailStatusSheet.surfaceToggles(setOf(TrailCondition.MUDDY)),
            onTrail = TrailStatusSheet.onTrailToggles(setOf(TrailCondition.CLOSED)),
            offersSchedule = true,
            postedAs =
                ClubStewardTexts.postedAs(
                    "Draper Trail Alliance",
                    (Fixed.NOW + 12.days).toLocalDateTime(zone).date.takeIf { closed },
                    Fixed.NOW.toLocalDateTime(zone).date,
                ),
        )

    /** A rider (no posting role), an empty list, the status sheet closing a trail, opening one, and Post to several's picker. */
    val variants: Map<String, ClubState>
        get() =
            mapOf(
                "rider" to onTrails(listOf(ClubRole.MEMBER)),
                // The header's "Steward of 4 trails" and domain badge, on About.
                "stewardAbout" to onTrails(listOf(ClubRole.MEMBER)).copy(chosenTab = ClubTab.About),
                "empty" to onTrails(poster, ContentStates.loaded(ClubTrailGroups())),
                "sheetClosed" to onTrails(poster).copy(statusSheet = sheet()),
                "sheetOpen" to onTrails(poster).copy(statusSheet = sheet(closed = false)),
                "sheetPicking" to onTrails(poster).copy(statusSheet = sheet(picking = true)),
                "sheetNeedsSignIn" to onTrails(poster).copy(statusSheet = sheet().copy(needsClubSignIn = true)),
                // A race organizer's course in Our trails, its status sheet scheduled for the race, and any steward's Schedule.
                // A race organizer's own: its granted race's course alone, at the head of Our trails.
                "races" to onTrails(poster, ContentStates.loaded(ClubTrailGroups.of(raceTrails, Fixed.NOW, zone))),
                "sheetRace" to
                    onTrails(poster, ContentStates.loaded(withRace))
                        .copy(
                            statusSheet =
                                sheet()
                                    .copy(
                                        title = AppText.written("Corner Canyon Classic"),
                                        subjects = raceTrails.map { it.uri.value }.toImmutableList(),
                                        reopensOn = null,
                                        scheduled = true,
                                        startsOn = race.windowStart.toLocalDateTime(zone).date,
                                        startsMinute = race.windowStart.toLocalDateTime(zone).let { it.hour * 60 + it.minute },
                                        endsOn = race.windowEnd.toLocalDateTime(zone).date,
                                        endsMinute = race.windowEnd.toLocalDateTime(zone).let { it.hour * 60 + it.minute },
                                        scheduleNote = AppText.named("steward_schedule_race"),
                                    ),
                        ),
                "sheetScheduleHeld" to
                    onTrails(poster)
                        .copy(
                            statusSheet =
                                sheet()
                                    .copy(
                                        scheduled = true,
                                        startsOn = reopens,
                                        startsMinute = 14 * 60,
                                        endsOn = reopens,
                                        endsMinute = 7 * 60,
                                        scheduleHeld = AppText.named("steward_schedule_held"),
                                    ),
                        ),
            )
}
