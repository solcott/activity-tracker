package io.github.solcott.activitytracker.app.segment

import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.PagedStates
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.pagedSamples
import io.github.solcott.activitytracker.app.mentions.MentionSamples
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.site.SiteReportTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.AspectRatio
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.GrantRole
import io.github.solcott.activitytracker.lexicon.app.OfficialStatus
import io.github.solcott.activitytracker.lexicon.app.OfficialTrailState
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.SegmentViewerState
import io.github.solcott.activitytracker.lexicon.app.SiteCondition
import io.github.solcott.activitytracker.lexicon.app.StewardStatus
import io.github.solcott.activitytracker.lexicon.app.TrailClubView
import io.github.solcott.activitytracker.lexicon.app.TrailCondition
import io.github.solcott.activitytracker.lexicon.app.TrailConditionTag
import io.github.solcott.activitytracker.lexicon.app.TrailConditions
import io.github.solcott.activitytracker.lexicon.app.TrailNoticeView
import io.github.solcott.activitytracker.lexicon.app.TrailPhotoView
import io.github.solcott.activitytracker.lexicon.app.TrailReportView
import io.github.solcott.activitytracker.lexicon.app.TrailStewardship
import io.github.solcott.activitytracker.lexicon.app.TrailStewardshipRace
import io.github.solcott.activitytracker.lexicon.app.TrailWorkdayView
import io.github.solcott.activitytracker.lexicon.app.onTrail
import io.github.solcott.activitytracker.lexicon.app.surface
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.TimeZone

/**
 * Trail reports' sample states (segments/trail-reports): the Segment page's Conditions card in each of its states, the report sheet, adding
 * photos, the reports list, the photo viewer and the Trail page's card, on the samples' clock ([Fixed.NOW]) in UTC.
 */
object TrailReportSamples {
    private val zone = TimeZone.UTC
    private val maya = fakeProfileBasic(Fixed.BOB).copy(displayName = "Maya Chen")
    private val sam = fakeProfileBasic(Fixed.CAROL).copy(displayName = "Sam Ortiz")
    private val segmentUri: AtUri = SegmentSamples.segment.uri

    private fun photoUrl(n: Int) = "https://appview.test/img/media/${maya.did.value}/bafkphoto$n"

    private val photoAspect = AspectRatio(4, height = 3)

    private fun image(n: Int, alt: String) = ActivityMediaView.Image(photoUrl(n), alt = alt, aspectRatio = photoAspect)

    private val mayas =
        TrailReportView(
            uri = Fixed.uri(maya.did, Nsid.FEED_TRAIL_REPORT, "3kreport1"),
            cid = Fixed.cid("3kreport1"),
            segment = segmentUri,
            author = maya,
            conditions = listOf(TrailCondition.MUDDY, TrailCondition.DOWNED_TREE),
            note = "Big tree down just past the second bridge, easy to walk round. Lower half is soup.",
            images = listOf(image(1, "A large fallen tree across a narrow dirt singletrack"), image(2, "A muddy berm")),
            indexedAt = Fixed.NOW - 2.days,
            current = true,
        )

    private val sams =
        TrailReportView(
            uri = Fixed.uri(sam.did, Nsid.FEED_TRAIL_REPORT, "3kreport2"),
            cid = Fixed.cid("3kreport2"),
            segment = segmentUri,
            author = sam,
            conditions = listOf(TrailCondition.WET),
            note = "Roots slick after the rain, otherwise rolling fine.",
            images = emptyList(),
            indexedAt = Fixed.NOW - 9.days,
            current = true,
        )

    private val older =
        TrailReportView(
            uri = Fixed.uri(Fixed.ALICE, Nsid.FEED_TRAIL_REPORT, "3kreport3"),
            cid = Fixed.cid("3kreport3"),
            segment = segmentUri,
            author = fakeProfileBasic(Fixed.ALICE),
            conditions = listOf(TrailCondition.DRY),
            note = "Perfect hero dirt this morning.",
            images = emptyList(),
            indexedAt = Fixed.NOW - 21.days,
            current = false,
        )

    private fun photo(n: Int, report: TrailReportView = mayas, position: Int = n) =
        TrailPhotoView(
            image = image(n, "Photo $n"),
            report = report.uri,
            cid = report.cid,
            position = position,
            segment = segmentUri,
            author = report.author,
            conditions = report.conditions,
            indexedAt = report.indexedAt,
        )

    /** Wiggly Woods this week: Muddy from three riders, a downed tree, Maya's note, and 16 photos. */
    val muddy: TrailConditions =
        TrailConditions(
            lead = TrailCondition.MUDDY,
            leadRiders = 3,
            riders = 3,
            latestAt = Fixed.NOW - 2.days,
            tags = listOf(TrailConditionTag(TrailCondition.DOWNED_TREE, riders = 2), TrailConditionTag(TrailCondition.WET, riders = 1)),
            latestNote = mayas,
            photoCount = 16,
            photos = (1..4).map { photo(it, position = 1) },
        )

    @Suppress("LongParameterList") // Each sample sets only who says what on the trail.
    private fun withConditions(
        conditions: TrailConditions?,
        viewer: SegmentViewerState? = null,
        official: OfficialStatus? = null,
        stewardship: TrailStewardship? = null,
        workday: TrailWorkdayView? = null,
        landManager: TrailStewardship? = null,
        raceOrganizer: TrailStewardship? = null,
    ): SegmentState {
        val base = SegmentSamples.loaded
        val view: SegmentView =
            checkNotNull(base.segment)
                .copy(
                    conditions = conditions,
                    viewer = viewer,
                    officialStatus = official,
                    stewardship = stewardship,
                    nextWorkday = workday,
                    landManager = landManager,
                    raceOrganizer = raceOrganizer,
                )
        return base.copy(
            content = ContentStates.loaded(view),
            reports = ReportFields(card = TrailReportTexts.card(view, Fixed.NOW, zone, canWrite = true)),
            raceOrganizer = raceOrganizer?.let { TrailStewardTexts.raceOrganizerLine(it, Fixed.NOW, zone) },
        )
    }

    private val rider = SegmentViewerState(canReportConditions = true, lastEffortAt = Fixed.NOW - 3.days)

    /** The Conditions card with Muddy leading, to a recent rider who may report. */
    val conditions: SegmentState
        get() = withConditions(muddy, rider)

    /** The card leading with Closed, in the error colour. */
    val closed: SegmentState
        get() =
            withConditions(
                TrailConditions(
                    lead = TrailCondition.CLOSED,
                    leadRiders = 1,
                    riders = 2,
                    latestAt = Fixed.NOW - 1.days,
                    tags = listOf(TrailConditionTag(TrailCondition.MUDDY, riders = 1)),
                    latestNote =
                        mayas.copy(
                            conditions = listOf(TrailCondition.CLOSED),
                            note = "Gate locked at the bottom, sign says logging until Dec 1.",
                        ),
                    photoCount = 0,
                ),
            )

    /** Nothing in the last 14 days, to a viewer who rode it 3 days ago: the card asks how it was. */
    val ask: SegmentState
        get() =
            withConditions(
                TrailConditions(
                    riders = 0,
                    tags = emptyList(),
                    lastReportAt = Fixed.NOW - 35.days,
                    lastReportTags = listOf(TrailCondition.DRY),
                    photoCount = 0,
                ),
                rider,
            )

    /** Draper City closed it at 8:15 this morning, last read at 11:45 (segments/official-trail-status). */
    val draperClosed: OfficialStatus =
        OfficialStatus(
            OfficialTrailState.CLOSED,
            since = Fixed.NOW - 3.hours - 45.minutes,
            checkedAt = Fixed.NOW - 15.minutes,
            source = "Draper City",
        )

    /** Officially closed this morning while two riders said Dry yesterday: the city's band leads, the riders' Dry follows. */
    val officialClosed: SegmentState
        get() =
            withConditions(
                TrailConditions(
                    lead = TrailCondition.DRY,
                    leadRiders = 2,
                    riders = 2,
                    latestAt = Fixed.NOW - 1.days,
                    tags = emptyList(),
                    photoCount = 0,
                ),
                official = draperClosed,
            )

    /** Officially open, with no reports, to a viewer who may not report: the band and that nothing's been reported. */
    val officialOpen: SegmentState
        get() =
            withConditions(
                null,
                official =
                    OfficialStatus(OfficialTrailState.OPEN, since = null, checkedAt = Fixed.NOW - 15.minutes, source = "Draper City"),
            )

    /** [conditions] with the report sheet open: Muddy and Downed tree chosen, a note and one photo. */
    val sheet: SegmentState
        get() {
            val state = conditions
            val view = checkNotNull(state.segment)
            val chosen = setOf(TrailCondition.MUDDY, TrailCondition.DOWNED_TREE)
            val note = "Big tree down just past the second bridge, easy to walk round."
            return state.copy(
                reports =
                    state.reports.copy(
                        sheet =
                            ReportSheet(
                                subtitle = TrailReportTexts.subtitle(view, Fixed.NOW, zone),
                                surface = TrailReportTexts.toggles(TrailCondition.surface, chosen),
                                onTrail = TrailReportTexts.toggles(TrailCondition.onTrail, chosen),
                                note = textFieldStateOf(note),
                                noteCount = TrailReportTexts.noteCount(TrailReportTexts.noteLength(note)),
                                photos = persistentListOf(ReportPhotoChoice("p1", photoUrl(1), "A fallen tree")),
                            ),
                    ),
            )
        }

    /** [sheet] with a name being typed in the note and the list open over the sheet's foot (feed/mentions). */
    val sheetMentions: SegmentState
        get() {
            val typing = "Big tree down just past the second bridge, says @wi"
            val picker = MentionSamples.picker(MentionText(typing), MentionSamples.found)
            return sheet.let {
                it.copy(reports = it.reports.copy(sheet = it.reports.sheet?.copy(note = textFieldStateOf(typing), mentions = picker)))
            }
        }

    /** Maya's report, whose note mentions a person and a trail (feed/mentions). */
    private val mentioning: TrailReportView
        get() =
            MentionSamples.text(
                    "Big tree down where Wiggly Woods meets the fire road, @winnie.test has a saw. Lower half is soup.",
                    MentionSamples.winnie,
                )
                .let { mayas.copy(note = it.text, noteFacets = it.facets()) }

    /** [reports] with that report open, its mentions links, landed on from the Inbox. */
    val reportsMentions: TrailReportsState
        get() = reports.copy(reports = PagedStates.end(listOf(row(mentioning)) + rows.drop(1), Unit))

    /** [conditions] with the note of that report on the card, its mentions coloured. */
    val conditionsMentions: SegmentState
        get() = conditions.let {
            it.copy(reports = it.reports.copy(card = it.reports.card?.copy(note = it.reports.card?.note?.copy(text = noted(mentioning)))))
        }

    private fun noted(report: TrailReportView) = MentionText.of(report.note.orEmpty(), report.noteFacets)

    /** [sheet] with the add-photos screen over it: two rides, one Followers only, two photos ticked. */
    val addPhotos: SegmentState
        get() {
            val state = sheet
            fun ride(title: String, visibility: AppText, vararg picks: SamplePick) =
                RidePhotos(
                    AppText.written(title),
                    visibility,
                    picks
                        .map { (key, ticked) -> RidePhoto(key, photoUrl(key.last().digitToInt()), "Photo $key", ticked, enabled = true) }
                        .toImmutableList(),
                )
            return state.copy(
                reports =
                    state.reports.copy(
                        addPhotos =
                            AddPhotos(
                                rides =
                                    persistentListOf(
                                        ride(
                                            "Evening loop",
                                            AppText.named("activity_visibility_badge_followers"),
                                            SamplePick("r1", ticked = true),
                                            SamplePick("r2", ticked = true),
                                            SamplePick("r3", ticked = false),
                                        ),
                                        ride("Saturday shred", AppText.named("visibility_public"), SamplePick("r4", ticked = false)),
                                    ),
                                picked = 3,
                            ),
                    ),
            )
        }

    /** [sheet] asking before it shares a Followers ride's photo publicly. */
    val confirmShare: SegmentState
        get() = sheet.let { it.copy(reports = it.reports.copy(confirmingShare = true)) }

    /** Draper Trail Alliance, which looks after Corner Canyon's trails, with its verified domain (segments/trail-updates). */
    val alliance: TrailClubView =
        TrailClubView(
            did = Did("did:plc:dta"),
            handle = Handle("drapertrails.org"),
            displayName = "Draper Trail Alliance",
            domain = Handle("drapertrails.org"),
        )

    /** The alliance closed it two days ago until the bridge is rebuilt, with a notice and the mud it found. */
    val stewardClosedStatus: TrailStewardship =
        TrailStewardship(
            club = alliance,
            status =
                StewardStatus(
                    OfficialTrailState.CLOSED,
                    setAt = Fixed.NOW - 2.days,
                    update = AtUri("at://did:plc:dta/app.activitytracker.club.trailUpdate/3kbridge"),
                    reopensAt = Fixed.NOW + 12.days,
                ),
            notice =
                TrailNoticeView(
                    update = AtUri("at://did:plc:dta/app.activitytracker.club.trailUpdate/3kbridge"),
                    text = "Bridge rebuild at the creek crossing. Use Ghost Falls to get around it.",
                    postedAt = Fixed.NOW - 2.days,
                    expiresAt = Fixed.NOW + 12.days,
                ),
            tags = listOf(TrailCondition.MUDDY),
            tagsAt = Fixed.NOW - 2.days,
        )

    /** The alliance says it's open, as of yesterday. */
    val stewardOpenStatus: TrailStewardship =
        TrailStewardship(
            club = alliance,
            status =
                StewardStatus(
                    OfficialTrailState.OPEN,
                    setAt = Fixed.NOW - 1.days,
                    update = AtUri("at://did:plc:dta/app.activitytracker.club.trailUpdate/3kopen"),
                ),
        )

    /** Draper City, the land manager, says the trail is open (segments/trail-updates). */
    val draperOpenWord: TrailStewardship =
        TrailStewardship(
            club =
                TrailClubView(
                    Did("did:plc:draper"),
                    handle = Handle("draper.utah.gov"),
                    displayName = "Draper City",
                    domain = Handle("draper.utah.gov"),
                ),
            role = GrantRole.LAND_MANAGER,
            status =
                StewardStatus(
                    OfficialTrailState.OPEN,
                    setAt = Fixed.NOW - 1.days,
                    update = AtUri("at://did:plc:draper/app.activitytracker.club.trailUpdate/3kcityopen"),
                ),
        )

    /** Wasatch Trail Series closed it for Corner Canyon Classic, from an hour ago until 2:00 PM: a race organizer's closure. */
    val raceClosedStatus: TrailStewardship =
        TrailStewardship(
            club =
                TrailClubView(
                    Did("did:plc:wts"),
                    handle = Handle("wasatchtrails.org"),
                    displayName = "Wasatch Trail Series",
                    domain = Handle("wasatchtrails.org"),
                ),
            role = GrantRole.RACE_ORGANIZER,
            race = TrailStewardshipRace(windowEnd = Fixed.NOW + 3.hours),
            status =
                StewardStatus(
                    OfficialTrailState.CLOSED,
                    setAt = Fixed.NOW - 1.days,
                    update = AtUri("at://did:plc:wts/app.activitytracker.club.trailUpdate/3krace"),
                    reopensAt = Fixed.NOW + 3.hours,
                    startsAt = Fixed.NOW - 1.hours,
                    endsAt = Fixed.NOW + 3.hours,
                ),
        )

    /** The alliance's closure for Saturday morning, posted ahead of it with a notice. */
    val stewardScheduledStatus: TrailStewardship =
        stewardClosedStatus.copy(
            status =
                StewardStatus(
                    OfficialTrailState.CLOSED,
                    setAt = Fixed.NOW - 1.days,
                    update = AtUri("at://did:plc:dta/app.activitytracker.club.trailUpdate/3ksat"),
                    reopensAt = Fixed.NOW + 3.days + 7.hours,
                    startsAt = Fixed.NOW + 3.days,
                    endsAt = Fixed.NOW + 3.days + 7.hours,
                ),
        )

    /** The alliance's next work day on the trail: a Saturday morning, 9 going. */
    val workday: TrailWorkdayView =
        TrailWorkdayView(
            event = AtUri("at://did:plc:dta/community.lexicon.calendar.event/3kwork"),
            club = alliance,
            name = "Bridge approach",
            // 8:00 AM in Denver.
            startsAt = Fixed.NOW + 5.days + 2.hours,
            timeZone = "America/Denver",
            goingCount = 9,
        )

    /** Closed by its steward, with the notice, its tags and the work day leading the card over the riders' Muddy. */
    val stewardClosed: SegmentState
        get() = withConditions(muddy, rider, stewardship = stewardClosedStatus, workday = workday)

    /** Draper City closed it while the alliance says it's open: both lines, the stricter (the city's) first. */
    val stewardDisagrees: SegmentState
        get() = withConditions(null, official = draperClosed, stewardship = stewardOpenStatus)

    /** During the race: the city says it's open, the race organizer has closed it, the alliance says it's open. */
    val raceOrganizer: SegmentState
        get() = withConditions(null, landManager = draperOpenWord, raceOrganizer = raceClosedStatus, stewardship = stewardOpenStatus)

    /** The alliance's Saturday closure, ahead of its start. */
    val scheduledClosure: SegmentState
        get() = withConditions(null, stewardship = stewardScheduledStatus)

    val all: Map<String, SegmentState>
        get() =
            mapOf(
                RACE_ORGANIZER to raceOrganizer,
                SCHEDULED_CLOSURE to scheduledClosure,
                CONDITIONS to conditions,
                STEWARD_CLOSED to stewardClosed,
                STEWARD_DISAGREES to stewardDisagrees,
                CLOSED to closed,
                OFFICIAL_CLOSED to officialClosed,
                OFFICIAL_OPEN to officialOpen,
                ASK to ask,
                SHEET to sheet,
                SHEET_MENTIONS to sheetMentions,
                CONDITIONS_MENTIONS to conditionsMentions,
                ADD_PHOTOS to addPhotos,
                CONFIRM_SHARE to confirmShare,
            )

    const val CONDITIONS = "conditions"
    const val STEWARD_CLOSED = "stewardClosed"
    const val STEWARD_DISAGREES = "stewardDisagrees"
    const val RACE_ORGANIZER = "raceOrganizer"
    const val SCHEDULED_CLOSURE = "scheduledClosure"
    const val CLOSED = "conditionsClosed"
    const val OFFICIAL_CLOSED = "conditionsOfficialClosed"
    const val OFFICIAL_OPEN = "conditionsOfficialOpen"
    const val ASK = "conditionsAsk"
    const val SHEET = "reportSheet"
    const val SHEET_MENTIONS = "reportSheetMentions"
    const val CONDITIONS_MENTIONS = "conditionsMentions"
    const val ADD_PHOTOS = "reportAddPhotos"
    const val CONFIRM_SHARE = "reportConfirmShare"

    private fun row(report: TrailReportView, own: Boolean = false) =
        TrailReportRow(
            uri = report.uri.value,
            cid = report.cid.value,
            author = report.author.shownName,
            authorDid = report.author.did.value,
            avatar = null,
            age = TrailReportTexts.age(report.indexedAt, Fixed.NOW, zone),
            tags = report.conditions.map(TrailReportTexts::tag).toImmutableList(),
            note = report.note?.let { MentionText.of(it, report.noteFacets) },
            photos = report.images.map { PhotoThumb(it.fullsize, it.alt) }.toImmutableList(),
            current = report.current,
            own = own,
            club = report.club?.displayName,
            clubDid = report.club?.did?.value,
        )

    private val rows: List<TrailReportRow>
        get() = listOf(row(mayas), row(sams), row(older, own = true))

    /** Every report on Wiggly Woods: two in the last 14 days, the viewer's own older one; the newest, Maya's, open. */
    val reports: TrailReportsState
        get() = TrailReportsState(name = "Wiggly Woods", reports = PagedStates.end(rows, Unit), openReport = mayas.uri.value)

    /** [reports] with Sam's open instead, Maya's closed to its summary. */
    val reportsAnotherOpen: TrailReportsState
        get() = reports.copy(openReport = sams.uri.value)

    /** [reports] with the viewer's own older report open, in the muted Older card. */
    val reportsOlderOpen: TrailReportsState
        get() = reports.copy(openReport = older.uri.value)

    /** The reports list's states for each paged-list kind (ui/content-loading). */
    val reportsAll: Map<String, TrailReportsState>
        get() =
            pagedSamples(rows, Unit) { TrailReportsState(name = "Wiggly Woods", reports = it, openReport = mayas.uri.value) } +
                (SampleKind.LOADED to reports)

    /** Kept apart from [reportsAll], whose keys are the content-loading set. */
    val reportsVariants: Map<String, TrailReportsState>
        get() =
            mapOf(
                "anotherOpen" to reportsAnotherOpen,
                "olderOpen" to reportsOlderOpen,
                "fromClub" to reportsFromClub,
                "mentions" to reportsMentions,
            )

    /** An organization without a stewardship posting through the report sheet (segments/trail-reports): Maya's report as the alliance's. */
    val reportsFromClub: TrailReportsState
        get() =
            reports.copy(
                reports = PagedStates.end(listOf(row(mayas.copy(club = alliance))) + rows.drop(1), Unit),
            )

    /** A water spot's reports (sites/water-spots): its own tags with the water's temperature, and a place mentioned. */
    val reportsSpot: TrailReportsState
        get() {
            val canoes = "Canoes"
            val note = "Better than Canoes today."
            val first =
                row(mayas)
                    .copy(
                        tags =
                            persistentListOf(
                                SiteReportTexts.tag(SiteCondition.WAIST_CHEST),
                                SiteReportTexts.tag(SiteCondition.CLEAN),
                                AppText.named("spot_report_water", StatText.wholeTemperature(WATER, UnitSystem.Metric)),
                            ),
                        note =
                            MentionText(note)
                                .withMention(
                                    note.indexOf(canoes),
                                    note.indexOf(canoes) + canoes.length,
                                    canoes,
                                    Fixed.uri(Did("did:plc:importer"), Nsid.FEED_SITE, "canoes").value,
                                ),
                        photos = persistentListOf(),
                    )
            val older =
                row(mayas)
                    .copy(
                        uri = Fixed.uri(sam.did, Nsid.FEED_SITE_REPORT, "3kspot").value,
                        author = "Sam Ortiz",
                        authorDid = sam.did.value,
                        age = TrailReportTexts.age(Fixed.NOW - 20.days, Fixed.NOW, zone),
                        tags = persistentListOf(SiteReportTexts.tag(SiteCondition.CHOPPY)),
                        note = null,
                        photos = persistentListOf(),
                        current = false,
                    )
            return TrailReportsState(
                name = "Ala Moana Bowls",
                reports = PagedStates.end(listOf(first, older), Unit),
                openReport = first.uri,
            )
        }

    /** Maya's first photo full screen, one of 16. */
    val photos: TrailPhotosState
        get() =
            TrailPhotosState(
                content =
                    ContentStates.loaded(
                        (1..2)
                            .map { n ->
                                TrailPhotoPage(
                                    url = photoUrl(n),
                                    alt = mayas.images[n - 1].alt,
                                    blur = null,
                                    author = "Maya Chen",
                                    age = TrailReportTexts.age(mayas.indexedAt, Fixed.NOW, zone),
                                    tags = TrailReportTexts.tags(mayas.conditions),
                                    report = mayas.uri.value,
                                    position = n,
                                    segment = segmentUri.value,
                                    own = false,
                                )
                            }
                            .toImmutableList(),
                    ),
                total = 16,
            )

    /** The viewer's own photo on a crag's report (sites/crags): no menu, and See report alone. */
    val photosSite: TrailPhotosState
        get() =
            photos.copy(
                content =
                    ContentStates.loaded(
                        photos.pages
                            .map {
                                it.copy(tags = SiteReportTexts.tag(SiteCondition.SEEPING), segment = "", own = true, ofSite = true)
                            }
                            .toImmutableList(),
                    ),
                total = 2,
            )

    /** Kingdom Loop's roll-up: Ridge Run closed, Wiggly Woods muddy, Lower Loop dry, and the trail's photos. */
    val pathRollUp: GetPathConditions.Output
        get() {
            val importer = Did("did:plc:importer")
            // Keyed by its name's first word.
            fun row(name: String, lead: String, ago: kotlin.time.Duration, riders: Int, extra: List<TrailConditionTag> = emptyList()) =
                GetPathConditions.SegmentConditions(
                    Fixed.uri(importer, Nsid.FEED_SEGMENT, name.substringBefore(' ').lowercase()),
                    name = name,
                    conditions =
                        TrailConditions(
                            lead = lead,
                            leadRiders = riders,
                            riders = riders,
                            latestAt = Fixed.NOW - ago,
                            tags = extra,
                            photoCount = 0,
                        ),
                )
            return GetPathConditions.Output(
                segments =
                    listOf(
                        row("Ridge Run", TrailCondition.CLOSED, 1.days, 2),
                        row(
                            "Wiggly Woods",
                            TrailCondition.MUDDY,
                            2.days,
                            3,
                            listOf(TrailConditionTag(TrailCondition.DOWNED_TREE, riders = 2)),
                        ),
                        row("Lower Loop", TrailCondition.DRY, 5.days, 1),
                    ),
                segmentCount = 8,
                photoCount = 41,
                photos = (1..5).map { photo(it, position = 1) },
            )
        }

    /** [pathRollUp] with Lone Peak officially closed by Draper City and unreported, listed first (segments/official-trail-status). */
    val pathRollUpOfficial: GetPathConditions.Output
        get() {
            val rollUp = pathRollUp
            val lonePeak =
                GetPathConditions.SegmentConditions(
                    Fixed.uri(Did("did:plc:importer"), Nsid.FEED_SEGMENT, "lone"),
                    name = "Lone Peak",
                    conditions = TrailConditions(riders = 0, tags = emptyList(), photoCount = 0),
                    officialStatus = draperClosed,
                )
            return rollUp.copy(segments = listOf(lonePeak) + rollUp.segments)
        }

    /** The Trail page's Conditions card for a trail Draper City closed, with [pathRollUpOfficial]'s rows. */
    val pathCardOfficial: PathConditionsCard
        get() = checkNotNull(PathConditionsTexts.card(pathRollUpOfficial, Fixed.NOW, zone, draperClosed))

    /** The Trail page's Conditions card for a trail its steward closed, with its notice and work day, over [pathRollUp]'s rows. */
    val pathCardSteward: PathConditionsCard
        get() = checkNotNull(PathConditionsTexts.card(pathRollUp, Fixed.NOW, zone, stewardship = stewardClosedStatus, workday = workday))

    /** The Trail page's Conditions card for a trail Draper City closed while its steward says open. */
    val pathCardDisagrees: PathConditionsCard
        get() = checkNotNull(PathConditionsTexts.card(pathRollUpOfficial, Fixed.NOW, zone, draperClosed, stewardOpenStatus))

    /** The Trail page's Conditions card for [pathRollUp]. */
    val pathCard: PathConditionsCard
        get() = checkNotNull(PathConditionsTexts.card(pathRollUp, Fixed.NOW, zone))

    /** Only so callers can build an instant near the samples' clock. */
    fun hoursAgo(hours: Int): Instant = Fixed.NOW - hours.hours

    /** A spot's water, in tenths of a degree Celsius. */
    private const val WATER = 160L
}

/** One photo of a sample ride, by [key], and whether it is [ticked]. */
private data class SamplePick(val key: String, val ticked: Boolean)
