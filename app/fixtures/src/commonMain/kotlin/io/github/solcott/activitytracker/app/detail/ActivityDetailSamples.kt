package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.app.ShownRoute
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.activitylist.ActivityCardSamples
import io.github.solcott.activitytracker.app.feed.FeedSamples
import io.github.solcott.activitytracker.app.fixtures.ContentStates
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.SampleKind
import io.github.solcott.activitytracker.app.fixtures.contentSamples
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.app.fixtures.fakeAliceTicks
import io.github.solcott.activitytracker.app.fixtures.fakeComment
import io.github.solcott.activitytracker.app.fixtures.fakeCrag
import io.github.solcott.activitytracker.app.fixtures.fakeEffort
import io.github.solcott.activitytracker.app.fixtures.fakeGroupPartner
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentBasic
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentRecord
import io.github.solcott.activitytracker.app.fixtures.fakeSharedActivity
import io.github.solcott.activitytracker.app.fixtures.fakeSiteReach
import io.github.solcott.activitytracker.app.fixtures.fakeSpot
import io.github.solcott.activitytracker.app.fixtures.fakeSummit
import io.github.solcott.activitytracker.app.fixtures.fakeSummitRecord
import io.github.solcott.activitytracker.app.interactions.CommentThread
import io.github.solcott.activitytracker.app.interactions.CommentsPreview
import io.github.solcott.activitytracker.app.interactions.LikesList
import io.github.solcott.activitytracker.app.login.SignedOutViewer
import io.github.solcott.activitytracker.app.mentions.MentionSamples
import io.github.solcott.activitytracker.app.segment.RouteTexts
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.data.activity.CombineCue
import io.github.solcott.activitytracker.data.activity.DataKind
import io.github.solcott.activitytracker.data.activity.ExportFormat
import io.github.solcott.activitytracker.data.training.ZoneName
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveGas
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveRecorded
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTank
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveTankRecorded
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GoalMet
import io.github.solcott.activitytracker.lexicon.app.LabelView
import io.github.solcott.activitytracker.lexicon.app.MemberView
import io.github.solcott.activitytracker.lexicon.app.PersonalMark
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteReach
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedDiveFigure
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.lexicon.app.TypedTankFigure
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

@Suppress("LargeClass") // One sample per state of the activity page, the busiest in the app, as the screenshot and UI tests need them.
object ActivityDetailSamples {
    val activity: ActivityView = fakeActivity(record = fakeActivityRecord(device = "Garmin Edge 840"))

    /** A page of [activity] as someone else sees it, with one comment, one segment effort and one athlete it was done with. */
    val page: ActivityDetailPage
        get() {
            val comment = fakeComment()
            return ActivityDetailPage(
                activity = activity,
                shareLink = Fixed.shareLink(activity.uri.value),
                comments =
                    CommentsPreview.of(
                        activity.commentCount,
                        listOf(CommentThread(comment.uri, comment, persistentListOf())),
                        sent = emptyList(),
                        viewer = Fixed.BOB,
                    ),
                viewerDid = Fixed.BOB,
                isOwn = false,
                likesList = null,
                eventSink = {},
                page =
                    ActivityPageContent(
                        start =
                            Figure(
                                FigureKey.StartTime,
                                FigureValue.StartTime(activity.record.startedAt.epochSeconds, activity.record.utcOffset, dateOnly = false),
                            ),
                    ),
                route = activity.record.polyline?.let { ShownRoute(it, gaps = null, ends = null) },
                // A PR on one of two segments and a partner, so the activity header tells the ride's story.
                segments =
                    groupEfforts(
                        listOf(
                            fakeEffort(activity = activity.uri, best = true, rank = 2, mark = PersonalMark.PR, gainMs = 12_000),
                            fakeEffort(
                                fakeSegmentBasic(fakeSegment("3ksegment2", record = fakeSegmentRecord(name = "Lower Ridge"))),
                                activity.uri,
                                elapsed = 132,
                                startOffset = 1500,
                            ),
                        ),
                    ),
                partners = persistentListOf(fakeGroupPartner()),
            )
        }

    /**
     * Overlapping efforts from the Corner Canyon trails, grouped: a whole trail over its two stretches, a lone effort, and two parent
     * trails that start together, the shorter nested in the longer and over a section. Between them they carry every mark
     * (segments/personal-marks): PRs with and without the time gained, first times, a 2nd and a 3rd best, a top 3 place and one below it.
     */
    val nestedSegments: ImmutableList<SegmentEffortGroup>
        get() {
            @Suppress("LongParameterList") // What sets one row apart from the next.
            fun effort(rkey: String, name: String, start: Long, elapsed: Long, mark: String, gainMs: Int? = null, rank: Int? = null) =
                fakeEffort(
                    fakeSegmentBasic(fakeSegment(rkey, record = fakeSegmentRecord(name = name))),
                    activity.uri,
                    elapsed = elapsed,
                    rank = rank,
                    best = mark == PersonalMark.PR || mark == PersonalMark.FIRST_TIME,
                    startOffset = start,
                    mark = mark,
                    gainMs = gainMs,
                )
            return groupEfforts(
                listOf(
                    effort("3ksrattler", "Rattler (eastbound)", 300, 908, PersonalMark.PR, gainMs = 12_000, rank = 2),
                    effort(
                        "3ksrattler1",
                        "Rattler: Bonneville Shoreline - Draper → Upper Rattler Connector",
                        300,
                        534,
                        PersonalMark.PR,
                        gainMs = 65_000,
                        rank = 7,
                    ),
                    effort("3ksrattler2", "Rattler: Upper Rattler Connector → Ghost Falls", 834, 374, PersonalMark.SECOND_BEST),
                    effort("3ksghost", "Ghost Falls: Ghost Connector → Corner Canyon Road", 1300, 601, PersonalMark.FIRST_TIME),
                    effort("3ksrushcanyon", "Rush › Exit Stage Left → Canyon Hollow", 2400, 492, PersonalMark.PR),
                    effort("3ksrushshore", "Rush › Exit Stage Left → Bonneville Shoreline", 2400, 574, PersonalMark.FIRST_TIME),
                    effort("3ksesl", "Rush - Exit Stage Left", 2420, 89, PersonalMark.THIRD_BEST),
                ),
            )
        }

    /** A ride somewhere new: every segment a first time, one in the top 3 (segments/personal-marks). */
    val firstTimeSegments: ImmutableList<SegmentEffortGroup>
        get() =
            groupEfforts(
                listOf("Lone Hollow", "Juniper Ridge: Old Quarry Road → Upper Juniper Connector", "Old Mill Descent", "Mill Creek Climb")
                    .mapIndexed { i, name ->
                        fakeEffort(
                            fakeSegmentBasic(fakeSegment("3kfirst$i", record = fakeSegmentRecord(name = name))),
                            activity.uri,
                            elapsed = 240L + i * 65,
                            rank = if (i == 1) 3 else null,
                            best = true,
                            startOffset = 300L + i * 900,
                            mark = PersonalMark.FIRST_TIME,
                        )
                    },
            )

    /** A resort day's lifts (segments/segment-lifts): three rides on the quad, one on the gondola, in the order first ridden. */
    val liftRides: ImmutableList<LiftRides>
        get() {
            fun lift(rkey: String, name: String) =
                fakeSegmentBasic(
                    fakeSegment(rkey, record = fakeSegmentRecord(name = name, sport = SegmentSportGroup.ALPINE, kind = SegmentKind.LIFT)),
                )
            val gondola = lift("base-gondola", "Base Gondola")
            val quad = lift("summit-quad", "Summit Quad")
            return liftRidesOf(
                listOf(
                    fakeEffort(gondola, activity.uri, elapsed = 540, startOffset = 0),
                    fakeEffort(quad, activity.uri, elapsed = 412, startOffset = 900),
                    fakeEffort(quad, activity.uri, elapsed = 430, startOffset = 1800),
                    fakeEffort(quad, activity.uri, elapsed = 405, startOffset = 2700),
                ),
            )
        }

    /** A resort day's runs (segments/segment-lifts): two descents of an alpine run, the faster one the PR. */
    val skiRuns: ImmutableList<SegmentEffortGroup>
        get() {
            val run = fakeSegmentBasic(fakeSegment("lynx", record = fakeSegmentRecord(name = "Lynx", sport = SegmentSportGroup.ALPINE)))
            return groupEfforts(
                listOf(
                    fakeEffort(run, activity.uri, elapsed = 212, startOffset = 600, best = true, mark = PersonalMark.PR, gainMs = 4_000),
                    fakeEffort(run, activity.uri, elapsed = 230, startOffset = 1500),
                ),
            )
        }

    /** Another app's activity shared through for-my.space (feed/formy-activities): the app it came from in place of likes and comments. */
    val sharedPage: ActivityDetailPage
        get() {
            val shared = fakeSharedActivity()
            return ActivityDetailPage(
                activity = shared,
                comments = CommentsPreview.of(0, emptyList(), sent = emptyList(), viewer = Fixed.BOB),
                viewerDid = Fixed.BOB,
                isOwn = false,
                likesList = null,
                eventSink = {},
                page =
                    ActivityPageContent(
                        start =
                            Figure(
                                FigureKey.StartTime,
                                FigureValue.StartTime(shared.record.startedAt.epochSeconds, shared.record.utcOffset, dateOnly = false),
                            ),
                    ),
                route = shared.record.polyline?.let { ShownRoute(it, gaps = null, ends = null) },
                cardsSettled = true,
            )
        }

    /**
     * The athlete's own activity shared by another app (feed/formy-adoption): theirs, so no Report, but another app's record, so no owner
     * tools (`manage` stays null) and nothing on the page can edit or delete it.
     */
    val ownSharedPage: ActivityDetailPage
        get() = sharedPage.copy(viewerDid = sharedPage.activity.author.did, isOwn = true)

    val all: Map<String, ActivityDetailState>
        get() =
            contentSamples<ActivityDetailPage?, ActivityDetailState>(null, page) { ActivityDetailState(it, eventSink = {}) } +
                ("signedOut" to ActivityDetailState(ContentStates.loaded(signedOutPage), eventSink = {}))

    /**
     * The page shared with someone who isn't signed in (feed/signed-out-pages): the ride, its counts and its comment, with nothing of a
     * session (no segments, Together with or reporting) and the card asking them to sign in.
     */
    val signedOutPage: ActivityDetailPage
        get() =
            page.copy(
                viewerDid = SignedOutViewer.NO_ONE,
                comments = page.comments.copy(eventSink = {}),
                segments = persistentListOf(),
                partners = persistentListOf(),
                // Its loads have ended with no charts or segments, so a wide window centres the one column.
                cardsSettled = true,
                signedOut = SignedOutViewer(activity.author.shownName),
            )

    /** Seconds the sample ride's streams run for. */
    private const val RIDE_SECONDS = 3_600

    /** How many minutes each of a sample line's two waves takes per radian, and how far over its swing its maximum is. */
    private const val SLOW_WAVE = 6.0
    private const val FAST_WAVE = 2.0
    private const val PEAK = 1.3
    private const val RIPPLE = 3

    /**
     * [count] points of a line from [base] swinging by [swing], one a minute, the same every run, with none inside each of [breaks] and the
     * first after each marked [ChartSample.gapBefore].
     */
    private fun samples(base: Double, swing: Double, breaks: List<ChartBreak>, count: Int = 61): ImmutableList<ChartSample> =
        (0 until count)
            .map { i ->
                ChartSample(
                    i * RIDE_SECONDS / (count - 1),
                    base + swing * kotlin.math.sin(i / SLOW_WAVE) + swing / RIPPLE * kotlin.math.cos(i / FAST_WAVE),
                )
            }
            .filterNot { sample -> breaks.any { sample.seconds > it.from && sample.seconds < it.to } }
            .map { sample -> sample.copy(gapBefore = breaks.any { sample.seconds == it.to }) }
            .toImmutableList()

    /** The sample ride's pause, from 15:00 to 19:00, which breaks each of its lines. */
    private val ridePause = ChartBreak(900, 1_140, ChartBreakKind.Paused)

    /** The sample ride's heart rate strap dropping out, from 45:00 to 48:00. */
    private val heartRateDropout = ChartBreak(2_700, 2_880, ChartBreakKind.NoSignal)

    @Suppress("LongParameterList") // A sample line's shape, its figures and where it breaks.
    private fun line(
        kind: StreamKind,
        base: Double,
        swing: Double,
        average: Double? = base,
        max: Double? = base + swing * PEAK,
        breaks: List<ChartBreak> = emptyList(),
    ) = LineSeries(kind, samples(base, swing, breaks), average = average, max = max, breaks = breaks.toImmutableList())

    private fun zones(vararg seconds: Int, step: Int, from: Int): ImmutableList<ZoneTime> =
        seconds
            .mapIndexed { i, s ->
                ZoneTime("${i + 1}", ZoneName.entries[i], from + i * step, (from + (i + 1) * step).takeIf { i < seconds.lastIndex }, s)
            }
            .toImmutableList()

    internal val heartRate = line(StreamKind.HeartRate, 142.0, 18.0, max = 176.0, breaks = listOf(ridePause, heartRateDropout))
    private val power = line(StreamKind.Power, 205.0, 60.0, max = 512.0, breaks = listOf(ridePause))
    internal val elevation = line(StreamKind.Elevation, 1_620.0, 80.0, average = null, max = 1_745.0, breaks = listOf(ridePause))
    private val grade = line(StreamKind.Grade, 1.5, 4.0, average = null, max = 9.4, breaks = listOf(ridePause))
    internal val speed = line(StreamKind.Speed, 8_800.0, 2_200.0, max = 15_400.0, breaks = listOf(ridePause))

    private val laps: ImmutableList<LapRow> =
        persistentListOf(
            LapRow(1, 1_200, 1_180, 10.6, 32.4, 136, 192, 88, 120.0),
            LapRow(2, 1_200, 1_195, 11.0, 33.1, 145, 214, 90, 160.0),
            LapRow(3, 1_200, 1_190, 10.8, 32.7, 147, 209, 87, 130.0),
        )

    val rideCharts =
        ActivityCharts(
            visibility = Visibility.PUBLIC,
            durationSeconds = RIDE_SECONDS,
            lines = persistentListOf(heartRate, power, speed, elevation, grade),
            heartRateZones = zones(300, 1_500, 1_200, 480, 120, step = 20, from = 100),
            powerZones = zones(600, 1_200, 1_080, 540, 180, step = 50, from = 100),
            normalizedPower = 221,
            powerCurve = persistentListOf(),
            gears = persistentListOf(),
            laps = laps,
        )

    internal fun figure(key: FigureKey, value: FigureValue, mark: String? = null) = Figure(key, value, mark = mark)

    /** What the owner's ride page shows: its hero, training load, a card per metric with charts, zones and laps, and its stats. */
    internal val ridePage: ActivityPageContent =
        ActivityPageContent(
            start = page.page.start,
            hero =
                persistentListOf(
                    figure(FigureKey.Distance, FigureValue.Distance(32_400.0)),
                    figure(FigureKey.MovingTime, FigureValue.Duration(3_600)),
                    figure(FigureKey.ElevationGain, FigureValue.Elevation(410.0)),
                    figure(FigureKey.AvgSpeed, FigureValue.Speed(9_000)),
                    figure(FigureKey.AvgPower, FigureValue.Quantity(205, FigureUnit.Watts), mark = Visibility.FOLLOWERS),
                    figure(FigureKey.Calories, FigureValue.Quantity(812, FigureUnit.Kilocalories)),
                ),
            trainingLoad =
                persistentListOf(
                    figure(FigureKey.Ftp, FigureValue.Quantity(250, FigureUnit.Watts)),
                    figure(FigureKey.IntensityFactor, FigureValue.Decimal(0.88, 2)),
                    figure(FigureKey.TrainingStressScore, FigureValue.Decimal(77.0, 0)),
                ),
            cards =
                persistentListOf(
                    MetricCard(
                        DetailSection.Power,
                        headline =
                            persistentListOf(
                                figure(FigureKey.Avg, FigureValue.Quantity(205, FigureUnit.Watts)),
                                figure(FigureKey.Max, FigureValue.Quantity(512, FigureUnit.Watts)),
                                figure(FigureKey.NormalizedPower, FigureValue.Quantity(221, FigureUnit.Watts)),
                            ),
                        rows = persistentListOf(figure(FigureKey.Work, FigureValue.Quantity(738, FigureUnit.Kilojoules))),
                        series = persistentListOf(power),
                        zones = rideCharts.powerZones,
                        mark = Visibility.FOLLOWERS,
                    ),
                    MetricCard(
                        DetailSection.HeartRate,
                        headline =
                            persistentListOf(
                                figure(FigureKey.Avg, FigureValue.Quantity(142, FigureUnit.Bpm)),
                                figure(FigureKey.Max, FigureValue.Quantity(176, FigureUnit.Bpm)),
                            ),
                        series = persistentListOf(heartRate),
                        zones = rideCharts.heartRateZones,
                    ),
                    MetricCard(
                        DetailSection.Speed,
                        headline =
                            persistentListOf(
                                figure(FigureKey.Avg, FigureValue.Speed(9_000)),
                                figure(FigureKey.Max, FigureValue.Speed(15_400)),
                            ),
                        series = persistentListOf(speed),
                    ),
                    MetricCard(
                        DetailSection.Elevation,
                        headline =
                            persistentListOf(
                                figure(FigureKey.ElevationGain, FigureValue.Elevation(410.0)),
                                figure(FigureKey.Highest, FigureValue.Elevation(1_745.0)),
                            ),
                        rows = persistentListOf(figure(FigureKey.MaxGrade, FigureValue.Stream(StreamKind.Grade, 9.4))),
                        series = persistentListOf(elevation, grade),
                    ),
                    MetricCard(DetailSection.Laps, headline = persistentListOf()),
                ),
            stats =
                persistentListOf(
                    StatsGroup(
                        StatsGroupKind.Timing,
                        persistentListOf(
                            figure(FigureKey.MovingTime, FigureValue.Duration(3_600)),
                            figure(FigureKey.ElapsedTime, FigureValue.Duration(3_900)),
                        ),
                    ),
                    StatsGroup(
                        StatsGroupKind.DistanceSpeed,
                        persistentListOf(
                            figure(FigureKey.Distance, FigureValue.Distance(32_400.0)),
                            figure(FigureKey.AvgSpeed, FigureValue.Speed(9_000)),
                        ),
                    ),
                    StatsGroup(
                        StatsGroupKind.Device,
                        persistentListOf(
                            figure(FigureKey.Device, FigureValue.Text("Edge 840")),
                            figure(
                                FigureKey.GearItem,
                                FigureValue.GearItem("Road bike", "bike", "road", uri = "at://did:plc:alice/gear/1"),
                            ),
                        ),
                    ),
                ),
            avgMax =
                persistentListOf(
                    AvgMaxRow(AvgMaxMetric.HeartRate, FigureValue.Quantity(142, FigureUnit.Bpm), FigureValue.Quantity(176, FigureUnit.Bpm)),
                    AvgMaxRow(AvgMaxMetric.Power, FigureValue.Quantity(205, FigureUnit.Watts), FigureValue.Quantity(512, FigureUnit.Watts)),
                    AvgMaxRow(AvgMaxMetric.Speed, FigureValue.Speed(9_000), FigureValue.Speed(15_400)),
                ),
            charts = rideCharts,
        )

    /** The ride's heart rate card. */
    val rideHeartRate: MetricCard
        get() = ridePage.cards.first { it.section == DetailSection.HeartRate }

    /** The ride's laps card. */
    val rideLaps: MetricCard
        get() = ridePage.cards.last()

    /** The ride's elevation card: elevation, then grade titled under it. */
    val rideElevation: MetricCard
        get() = ridePage.cards[ridePage.cards.lastIndex - 1]

    /** The run's pace card. */
    val runPace: MetricCard
        get() = runPage.cards.first()

    /** A run's pace card: average and best pace, and the pace line with the faster at the top. */
    private val runPage: ActivityPageContent =
        ActivityPageContent(
            start = page.page.start,
            hero =
                persistentListOf(
                    figure(FigureKey.Distance, FigureValue.Distance(10_200.0)),
                    figure(FigureKey.MovingTime, FigureValue.Duration(3_000)),
                    figure(FigureKey.AvgPace, FigureValue.Pace(3_400, swim = false)),
                    figure(FigureKey.AvgHeartRate, FigureValue.Quantity(151, FigureUnit.Bpm)),
                ),
            cards =
                persistentListOf(
                    MetricCard(
                        DetailSection.Speed,
                        headline =
                            persistentListOf(
                                figure(FigureKey.Avg, FigureValue.Pace(3_400, swim = false)),
                                figure(FigureKey.Best, FigureValue.Pace(4_600, swim = false)),
                            ),
                        series = persistentListOf(line(StreamKind.Speed, 3_400.0, 500.0, max = 4_600.0)),
                        pace = PaceKind.Distance,
                    ),
                ),
            charts =
                rideCharts.copy(lines = persistentListOf(line(StreamKind.Speed, 3_400.0, 500.0, max = 4_600.0)), laps = persistentListOf()),
        )

    /** A ride's power card with its curve, its pedal smoothness pair, its gears and its e-bike assist steps. */
    private val moreChartsPage: ActivityPageContent
        get() {
            val right = line(StreamKind.PedalSmoothness, 22.0, 3.0)
            val smoothness = line(StreamKind.PedalSmoothness, 19.0, 3.0).copy(right = right)
            val assist =
                LineSeries(
                    StreamKind.EbikeAssistMode,
                    samples(2.0, 1.0, emptyList()).map { it.copy(value = kotlin.math.round(it.value)) }.toImmutableList(),
                    average = null,
                    max = 3.0,
                )
            val curve =
                listOf(1 to 820, 5 to 760, 15 to 610, 30 to 520, 60 to 430, 300 to 310, 600 to 280, 1200 to 262, 3600 to 221)
                    .map { (s, w) -> CurvePoint(s, w) }
                    .toImmutableList()
            val gears =
                listOf(0 to 6, 300 to 4, 900 to 3, 1500 to 5, 2400 to 2, 3000 to 4).map { (s, r) -> GearPoint(s, 2, r) }.toImmutableList()
            return ActivityPageContent(
                start = page.page.start,
                cards =
                    persistentListOf(
                        MetricCard(DetailSection.Power, persistentListOf(), series = persistentListOf(power), powerCurve = curve),
                        MetricCard(DetailSection.CyclingDynamics, persistentListOf(), series = persistentListOf(smoothness)),
                        MetricCard(DetailSection.Gears, persistentListOf(), gears = gears),
                        MetricCard(DetailSection.EBike, persistentListOf(), series = persistentListOf(assist)),
                    ),
                charts = rideCharts.copy(lines = persistentListOf(power, smoothness, assist, elevation), powerCurve = curve, gears = gears),
            )
        }

    private val completedDive: ActivityDive
        get() {
            val air = ActivityDiveGas(21, helium = 0)
            val ean32 = ActivityDiveGas(32, helium = 0)
            return ActivityDive(
                maxDepth = 3_020,
                avgDepth = 1_450,
                diveNumber = 212,
                visibility = 2_500,
                gases = listOf(ean32, air),
                startCns = 0,
                endCns = 12,
                tanks =
                    listOf(
                        ActivityDiveTank(
                            volume = 11_100,
                            startPressure = 200_000,
                            endPressure = 60_000,
                            gas = ean32,
                            typedFigures = listOf(TypedTankFigure.GAS),
                            recorded = ActivityDiveTankRecorded(gas = air),
                        ),
                        ActivityDiveTank(volume = 5_700, gas = air, typedFigures = listOf(TypedTankFigure.TANK)),
                    ),
                typedFigures = listOf(TypedDiveFigure.DIVE_NUMBER, TypedDiveFigure.VISIBILITY, TypedDiveFigure.GASES),
                recorded = ActivityDiveRecorded(diveNumber = 14, gases = listOf(air)),
            )
        }

    /** A dive's depth, with a switch to EAN50, a warning and the deco ceiling, and its two tanks. */
    internal val divePage: ActivityPageContent
        get() {
            val depth =
                LineSeries(
                    StreamKind.Depth,
                    (0..60)
                        .map { i ->
                            ChartSample(i * 60, 30.0 * kotlin.math.sin(i / 60.0 * kotlin.math.PI) + 2.0 * kotlin.math.sin(i / 3.0))
                        }
                        .map { it.copy(value = it.value.coerceAtLeast(0.0)) }
                        .toImmutableList(),
                    average = 18.0,
                    max = 31.0,
                )
            val ceiling =
                (20..40).map { i -> ChartSample(i * 60, 6.0 * kotlin.math.sin((i - 20) / 20.0 * kotlin.math.PI)) }.toImmutableList()
            val tanks = persistentListOf(line(StreamKind.TankPressure, 140.0, 40.0), line(StreamKind.TankPressure, 170.0, 25.0))
            val charts =
                rideCharts.copy(
                    lines = persistentListOf(depth),
                    gasSwitches = persistentListOf(GasSwitchPoint(1_500, 50, 0)),
                    alerts = persistentListOf(DiveAlertPoint(2_400, "rbt")),
                    ceiling = ceiling,
                    tankPressures = tanks,
                    heartRateZones = null,
                    powerZones = null,
                    laps = persistentListOf(),
                )
            return ActivityPageContent(
                start = page.page.start,
                cards =
                    persistentListOf(
                        MetricCard(DetailSection.Depth, persistentListOf(), series = persistentListOf(depth)),
                        MetricCard(DetailSection.TankPressure, persistentListOf(), series = tanks),
                    ),
                charts = charts,
            )
        }

    /** A multisport day's legs, a pool swim's lengths and a workout's sets, each card with its table. */
    private val structuresPage: ActivityPageContent
        get() {
            val charts =
                rideCharts.copy(
                    lines = persistentListOf(),
                    heartRateZones = null,
                    powerZones = null,
                    laps = persistentListOf(),
                    legs =
                        persistentListOf(
                            LegRow(Sport.SWIM, "open_water", transition = false, seconds = 1_620, distanceMeters = 1_500),
                            LegRow("transition", null, transition = true, seconds = 140, distanceMeters = null),
                            LegRow(Sport.RIDE, "road", transition = false, seconds = 4_200, distanceMeters = 40_000),
                            LegRow(Sport.RUN, null, transition = false, seconds = 2_580, distanceMeters = 10_000),
                        ),
                    lengths =
                        persistentListOf(
                            LengthRow(1, "freestyle", 32, 16, rest = false),
                            LengthRow(2, "freestyle", 33, 17, rest = false),
                            LengthRow(null, null, 30, null, rest = true),
                            LengthRow(3, "breaststroke", 44, 12, rest = false),
                        ),
                    sets =
                        persistentListOf(
                            SetRow(
                                1,
                                rest = false,
                                category = "squat",
                                exercise = "barbell_back_squat",
                                reps = 8,
                                weightGrams = 80_000,
                                seconds = 45,
                            ),
                            SetRow(null, rest = true, category = null, exercise = null, reps = null, weightGrams = null, seconds = 90),
                            SetRow(
                                2,
                                rest = false,
                                category = "row",
                                exercise = "single_arm_cable_row",
                                reps = 12,
                                weightGrams = 20_000,
                                seconds = 40,
                            ),
                        ),
                )
            return ActivityPageContent(
                start = page.page.start,
                cards =
                    persistentListOf(
                        MetricCard(DetailSection.Legs, persistentListOf()),
                        MetricCard(DetailSection.Lengths, persistentListOf()),
                        MetricCard(DetailSection.Sets, persistentListOf()),
                    ),
                charts = charts,
            )
        }

    /** A ride combined from a bike computer and a phone, as its owner sees it: the members, each card's sources and the data sources. */
    private val combined: ActivityDetailPage
        get() {
            val edge =
                MemberView(
                    Fixed.uri(Fixed.ALICE, Nsid.FEED_ACTIVITY, "3kedge"),
                    startedAt = activity.record.startedAt,
                    elapsedTime = 2_400,
                    sport = Sport.RIDE,
                    device = "Edge 840",
                )
            val phone =
                MemberView(
                    Fixed.uri(Fixed.ALICE, Nsid.FEED_ACTIVITY, "3kphone"),
                    startedAt = activity.record.startedAt + kotlin.time.Duration.parse("40m"),
                    elapsedTime = 1_200,
                    sport = Sport.RIDE,
                )
            val ridden = activity.copy(members = listOf(edge, phone))
            return page.copy(
                activity = ridden,
                viewerDid = Fixed.ALICE,
                isOwn = true,
                manage = ownManage.copy(members = 2, canCombine = false),
                page = ridePage.copy(cards = persistentListOf(rideHeartRate)),
                chartSources = persistentListOf(ChartSource(DetailSection.HeartRate, persistentListOf(edge, phone))),
                dataSources =
                    DataSources(
                        kinds =
                            persistentListOf(
                                DataSourceRow(DataKind.Map, included = true, chosen = edge, offered = persistentListOf()),
                                DataSourceRow(DataKind.HeartRate, included = true, chosen = edge, offered = persistentListOf(edge, phone)),
                                DataSourceRow(DataKind.Power, included = false, chosen = null, offered = persistentListOf()),
                            ),
                    ),
                partners = persistentListOf(),
            )
        }

    /** The combined ride's page, for its edit sheet. */
    val combinedPage: ActivityDetailPage
        get() = combined

    internal val ownManage = ActivityManage(otherRecordings = 1, canUngroup = true, canCombine = true, busy = false, error = null)

    /**
     * States beyond content loading, each on its own: the owner's ride with every card, a run's pace card, the owner missing zones, likes
     * shown, a run that met a goal, a combine suggestion, a hidden activity, a ride with nested segment efforts and lifts, and one with no
     * cards at all.
     */
    val variants: Map<String, ActivityDetailState>
        get() {
            val own = page.copy(viewerDid = Fixed.ALICE, isOwn = true)
            fun state(page: ActivityDetailPage) = ActivityDetailState(ContentStates.loaded(page), eventSink = {})
            return mapOf(
                // A description that mentions a person and a trail, both links (feed/mentions).
                "mentions" to
                    MentionSamples.text("Up Wiggly Woods with @winnie.test, dry all the way.", MentionSamples.winnie).let {
                        val activity = page.activity
                        state(
                            page.copy(
                                activity =
                                    activity.copy(record = activity.record.copy(description = it.text), descriptionFacets = it.facets()),
                            ),
                        )
                    },
                "shared" to state(sharedPage),
                "ownShared" to state(ownSharedPage),
                // The owner's Public ride: Share opens a menu with Post to Bluesky, or the post once it's written
                // (feed/bluesky-cross-post).
                "postToBluesky" to state(own.copy(manage = ownManage, blueskyPost = BlueskyPostRow.Offer)),
                "postedToBluesky" to
                    state(
                        own.copy(
                            manage = ownManage,
                            blueskyPost = BlueskyPostRow.Posted("https://bsky.app/profile/did:plc:alice/post/3kpost"),
                        ),
                    ),
                // Narrowed to Followers after it was posted: the owner's notice that the post is still up.
                "stillPosted" to
                    state(
                        own.copy(
                            activity = own.activity.copy(visibility = Visibility.FOLLOWERS),
                            manage = ownManage.copy(blueskyPost = true, stillPosted = "https://bsky.app/profile/did:plc:alice/post/3kpost"),
                        ),
                    ),
                // The same in a session signed in before the app could post, which can't delete the post either.
                "stillPostedSignIn" to
                    state(
                        own.copy(
                            activity = own.activity.copy(visibility = Visibility.FOLLOWERS),
                            manage =
                                ownManage.copy(
                                    blueskyPost = true,
                                    canDeletePost = false,
                                    stillPosted = "https://bsky.app/profile/did:plc:alice/post/3kpost",
                                ),
                        ),
                    ),
                "ownRide" to
                    state(
                        own.copy(
                            page = ridePage,
                            charts = rideCharts,
                            manage = ownManage,
                            canHideRouteEnds = true,
                            export = ActivityExportState(persistentListOf(ExportFormat.GPX, ExportFormat.TCX, ExportFormat.FIT)),
                            ownGroup = OwnGroupState(left = false),
                            canAddPeople = true,
                            zoneAdded = true,
                            visibilityWaiting = true,
                        ),
                    ),
                // A run with PRs over distances and on a segment (feed/activity-highlights).
                "distancePrs" to
                    state(
                        page.copy(
                            activity = ActivityCardSamples.distancePr,
                            page = runPage,
                            segments = groupEfforts(listOf(fakeEffort(activity = activity.uri, mark = PersonalMark.PR))),
                            partners = persistentListOf(),
                        ),
                    ),
                // A hike to a first summit over a pass it had been over before, and a climb with a new hardest send.
                "firstSummit" to
                    state(
                        page.copy(
                            activity =
                                ActivityCardSamples.firstSummit.copy(
                                    highlights = ActivityCardSamples.firstSummit.highlights?.take(1),
                                    sitesReached =
                                        listOf(
                                            summitsReached[1],
                                            fakeSiteReach(
                                                    fakeSummit(record = fakeSummitRecord(name = "Mount Olympus", elevation = 2_751)),
                                                    reachedAfter = 6_720,
                                                )
                                                .copy(firstVisit = true),
                                        ),
                                ),
                            segments = persistentListOf(),
                            partners = persistentListOf(),
                        ),
                    ),
                "hardestSend" to
                    state(
                        page.copy(
                            activity =
                                ActivityCardSamples.hardestSend.copy(
                                    ticks =
                                        fakeAliceTicks().let { ticks ->
                                            val hardest = RouteTexts.cardOrder(ticks).first { RouteTexts.isSend(it.tick.result) }
                                            ticks.map { if (it == hardest) it.copy(hardestYet = true) else it }
                                        },
                                ),
                            segments = persistentListOf(),
                            partners = persistentListOf(),
                        ),
                    ),
                // A run with one PR that met its athlete's weekly distance goal (goals/goal-met-marks).
                "metGoal" to
                    state(
                        page.copy(
                            activity =
                                fakeActivity("3krun", record = fakeActivityRecord(sport = Sport.RUN, title = "Long run"))
                                    .copy(goalsMet = listOf(GoalMet(kind = "volume", measure = "distance", every = "week"))),
                            page = runPage,
                            segments = groupEfforts(listOf(fakeEffort(activity = activity.uri, best = true, mark = PersonalMark.PR))),
                            partners = persistentListOf(),
                        ),
                    ),
                "run" to
                    state(
                        page.copy(
                            activity = fakeActivity("3krun", record = fakeActivityRecord(sport = Sport.RUN, title = "Tempo run")),
                            page = runPage,
                            partners = persistentListOf(),
                        ),
                    ),
                // A dive whose computer was left on air: its gas and number corrected, a visibility and a pony bottle added
                // (feed/dive-editor).
                "typedDive" to
                    state(
                        page.copy(
                            activity =
                                fakeActivity(
                                    "3kdive",
                                    record =
                                        fakeActivityRecord(sport = Sport.DIVE, title = "Ballroom and back")
                                            .copy(dive = completedDive, distance = null, polyline = null),
                                ),
                            page = divePage,
                            route = null,
                            segments = persistentListOf(),
                            partners = persistentListOf(),
                        ),
                    ),
                // A pool swim with a length split and its pool corrected, which the header says under its figures (feed/length-editor).
                "typedLengths" to
                    state(
                        page.copy(
                            activity =
                                fakeActivity(
                                    "3kswim",
                                    record =
                                        fakeActivityRecord(sport = Sport.SWIM, title = "Morning swim")
                                            .copy(
                                                distance = 1_550,
                                                recordedDistance = 1_372,
                                                poolLength = 2_500,
                                                recordedPoolLength = 2_286,
                                                lengthCount = 62,
                                                typedFigures = listOf(TypedFigure.LENGTHS),
                                                polyline = null,
                                            ),
                                ),
                            route = null,
                            segments = persistentListOf(),
                            partners = persistentListOf(),
                        ),
                    ),
                // A treadmill run whose time and distance were corrected and calories added (feed/time-correction,
                // feed/figure-corrections).
                "typedFigures" to
                    state(
                        page.copy(
                            activity =
                                fakeActivity(
                                    "3krun",
                                    record =
                                        fakeActivityRecord(sport = Sport.RUN, title = "Treadmill")
                                            .copy(
                                                distance = 10_200,
                                                recordedStart = RecordedStart(at = Fixed.NOW - 30.hours),
                                                recordedDistance = 9_800,
                                                calories = 540,
                                                typedFigures = listOf(TypedFigure.DISTANCE, TypedFigure.CALORIES),
                                                polyline = null,
                                            ),
                                ),
                            route = null,
                            page = runPage,
                            segments = persistentListOf(),
                            partners = persistentListOf(),
                        ),
                    ),
                "missingZones" to
                    state(
                        own.copy(
                            page = ridePage.copy(cards = persistentListOf(rideHeartRate.copy(zones = null))),
                            chartsMissingZones = true,
                            manage = ownManage,
                        ),
                    ),
                "likesShown" to
                    state(
                        page.copy(
                            likesList = LikesList.of(persistentListOf(fakeProfileBasic(Fixed.CAROL), fakeProfileBasic(Fixed.BOB))),
                        ),
                    ),
                "combineSuggestion" to
                    state(
                        own.copy(
                            manage = ownManage,
                            combineSuggestion =
                                CombineSuggestionState(
                                    CombineCue.SwitchedDevices,
                                    fakeActivity("3kother", record = fakeActivityRecord(title = "Ride (watch)")),
                                    asPrompt = false,
                                ),
                        ),
                    ),
                "hidden" to state(page.copy(activity = activity.copy(labels = listOf(LabelView(Did("did:plc:labeler"), value = "!hide"))))),
                "segments" to state(page.copy(segments = nestedSegments, lifts = liftRides)),
                "firstTimes" to state(page.copy(segments = firstTimeSegments)),
                // A ridge traverse (sites/summits): a summit, a pass with no elevation known, and a second summit, in the order reached.
                "summits" to state(page.copy(activity = activity.copy(sitesReached = summitsReached), segments = persistentListOf())),
                // A day at Left Flank (sites/crags): the Crag card with its row.
                "crag" to state(page.copy(activity = climb.copy(site = cragVisited), segments = persistentListOf())),
                // The same climb with its Map narrower than the viewer may see: no crag visit, so no Crag card.
                "cragHidden" to state(page.copy(activity = climb, segments = persistentListOf())),
                // A morning at Ala Moana Bowls (sites/water-spots): the Spot card with 1 h 48 min inside trailing.
                "surfSession" to
                    state(page.copy(activity = surf.copy(site = spotVisited, siteInside = 6_480), segments = persistentListOf())),
                // The owner's session at a break no spot covers yet: the Not at a spot yet prompt with Add spot.
                "surfNoSpot" to state(page.copy(activity = surf, segments = persistentListOf(), canCreateSpot = true)),
                "moreCharts" to state(page.copy(page = moreChartsPage, partners = persistentListOf())),
                "dive" to state(page.copy(page = divePage, partners = persistentListOf())),
                "structures" to state(page.copy(page = structuresPage, partners = persistentListOf())),
                "combined" to state(combined),
                // Its streams and segments answered with nothing: a manual or route-only activity, no cards to set beside a pane.
                "noCards" to
                    state(
                        page.copy(
                            page = ridePage.copy(cards = persistentListOf()),
                            segments = persistentListOf(),
                            partners = persistentListOf(),
                            cardsSettled = true,
                        ),
                    ),
            ) + routesVariants + venueVariants
        }

    /** A day of sport climbing, with no route the viewer sees. */
    val climb: ActivityView
        get() = fakeActivity("3kclimb", record = fakeActivityRecord(Sport.CLIMB, "Red River weekend", distance = null, polyline = null))

    /** A surf session. */
    val surf: ActivityView
        get() = fakeActivity("3ksurf", record = fakeActivityRecord(Sport.SURF, "Dawn patrol", distance = null))

    /** Ala Moana Bowls as a session's spot visit names it (`activityView.site`, sites/water-spots). */
    val spotVisited: SiteViewBasic
        get() = fakeSpot().let { SiteViewBasic(it.uri, kind = it.kind, name = it.record.name, status = it.status, water = it.record.water) }

    /** Left Flank as a climb's crag visit names it (`activityView.site`, sites/crags). */
    val cragVisited: SiteViewBasic
        get() =
            fakeCrag().let {
                SiteViewBasic(it.uri, kind = it.kind, name = it.record.name, status = it.status, climbing = it.record.climbing)
            }

    /** The summits and passes a ridge traverse reached, in the order it reached them. */
    val summitsReached: List<SiteReach>
        get() =
            listOf(
                fakeSiteReach(fakeSummit("3ksummit1", fakeSummitRecord("Gilbert Peak", elevation = 4_098)), reachedAfter = 3_420),
                fakeSiteReach(
                    fakeSummit("3kpass1", fakeSummitRecord("Anderson Pass", kind = SiteKind.PASS, elevation = null)),
                    reachedAfter = 5_100,
                ),
                fakeSiteReach(fakeSummit(), reachedAfter = 6_720),
            )

    /** The owner's own page. */
    val own: ActivityDetailState
        get() =
            ActivityDetailState(
                ContentStates.loaded(page.copy(viewerDid = Fixed.ALICE, isOwn = true, ownGroup = OwnGroupState(left = false))),
                eventSink = {},
            )
}

object CombinePickerSamples {
    /** Beyond content loading: one candidate being combined, and combining having failed. */
    val variants: Map<String, CombinePickerState>
        get() =
            mapOf(
                "combining" to
                    CombinePickerState(
                        ContentStates.loaded((candidates + candidates2).toImmutableList()),
                        combining = candidates.first().uri,
                        span = span,
                    ),
                "combineFailed" to
                    CombinePickerState(
                        ContentStates.loaded(candidates),
                        error = UiError(UiError.Kind.CombineActivity),
                        span = span,
                    ),
                "lanes" to CombinePickerState(ContentStates.loaded(lanes), span = span),
            )

    /** The ride the picker was opened from. */
    private val own = FeedSamples.activities.first().record

    private val span = ActivitySpan.of(own)

    /** One recording overlapping the ride, from a watch, and a cool-down that starts 20 minutes after it ends. */
    private val lanes: ImmutableList<ActivityView> =
        persistentListOf(
            fakeActivity(
                "3kactivity5",
                fakeProfileBasic(),
                own.copy(title = "Ride (watch)", startedAt = own.startedAt + 4.minutes, device = "Forerunner 965"),
            ),
            fakeActivity(
                "3kactivity6",
                fakeProfileBasic(),
                own.copy(
                    title = "Cool-down",
                    startedAt = own.startedAt + own.elapsedTime.seconds + 20.minutes,
                    elapsedTime = 900,
                    distance = 2_400,
                ),
            ),
        )

    private val candidates2: ImmutableList<ActivityView> =
        persistentListOf(
            fakeActivity(
                "3kactivity4",
                fakeProfileBasic(),
                FeedSamples.activities.first().record.copy(title = null, device = "Pixel 9"),
            ),
        )

    val candidates: ImmutableList<ActivityView> =
        persistentListOf(
            fakeActivity("3kactivity3", fakeProfileBasic(), FeedSamples.activities.first().record.copy(title = "Ride (watch)")),
        )

    val all: Map<String, CombinePickerState>
        get() =
            contentSamples<ImmutableList<ActivityView>, CombinePickerState>(persistentListOf(), candidates) {
                CombinePickerState(it, span = span)
            } + (SampleKind.EMPTY to CombinePickerState(ContentStates.loaded<ImmutableList<ActivityView>>(persistentListOf())))
}
