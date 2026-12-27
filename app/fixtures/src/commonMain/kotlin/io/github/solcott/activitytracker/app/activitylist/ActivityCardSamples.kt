package io.github.solcott.activitytracker.app.activitylist

import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeActivityRecord
import io.github.solcott.activitytracker.app.fixtures.fakeGroupPartner
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.fakeSharedActivity
import io.github.solcott.activitytracker.app.fixtures.fakeTickSummary
import io.github.solcott.activitytracker.app.mentions.MentionSamples
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityMediaView
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ActivityViewerState
import io.github.solcott.activitytracker.lexicon.app.AspectRatio
import io.github.solcott.activitytracker.lexicon.app.CardPreview
import io.github.solcott.activitytracker.lexicon.app.CardSet
import io.github.solcott.activitytracker.lexicon.app.ClimbResult
import io.github.solcott.activitytracker.lexicon.app.DetailsView
import io.github.solcott.activitytracker.lexicon.app.GoalMet
import io.github.solcott.activitytracker.lexicon.app.Highlight
import io.github.solcott.activitytracker.lexicon.app.HighlightKind
import io.github.solcott.activitytracker.lexicon.app.LabelView
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteVenue
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SkiRun
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import io.github.solcott.activitytracker.lexicon.app.VenueFacility
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.TrackMath
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.time.Instant

/**
 * One activity card in each case it draws differently (`ActivityCardContent`), for the viewer [viewer] (Alice): her follower Bob's
 * activities and her own. Not a screen's states: the native card's previews, snapshots and text tests read them, and a page listing
 * activities builds its own samples from them.
 */
object ActivityCardSamples {
    private const val LONG_SEGMENT = "Emigration Canyon from the zoo to Little Mountain summit"

    /** Who views every card: Alice, whose own activities carry no Like. */
    val viewer: String = Fixed.ALICE.value

    private val bob = fakeProfileBasic(Fixed.BOB)
    private val dan = fakeProfileBasic(Did("did:plc:dan"), displayName = "Dan")
    private val labeler = Did("did:plc:labeler")

    private fun photo(n: Int, width: Int = 4, height: Int = 3) =
        ActivityMediaView.Image("https://cdn.example/photo$n.webp", alt = "Photo $n", aspectRatio = AspectRatio(width, height = height))

    private fun label(value: String) = LabelView(labeler, value = value)

    /** A ride whose recording stopped once part way, so its line breaks between its fourth and fifth points. */
    private val brokenRoute: String =
        TrackMath.encodePolyline(
            listOf(
                    40.015 to -105.270,
                    40.020 to -105.262,
                    40.027 to -105.258,
                    40.031 to -105.249,
                    40.036 to -105.236,
                    40.041 to -105.229,
                    40.044 to -105.218,
                )
                .map { (lat, lng) -> LocationSample(lat, lng, altitude = null, speed = null, accuracy = null, time = Fixed.STARTED_AT) },
        )

    /** Bob's titled public ride with a route, 3 likes and a comment. */
    val ride: ActivityView = fakeActivity(rkey = "3kcardride", author = bob, record = fakeActivityRecord(device = "Garmin Edge 840"))

    /** The same ride, liked by the viewer. */
    val liked: ActivityView =
        ride.copy(viewer = ActivityViewerState(like = AtUri("at://did:plc:alice/app.activitytracker.feed.like/3klike")))

    /** Bob's untitled run with no route served: the title is its type. */
    val untitled: ActivityView =
        fakeActivity(
            rkey = "3kcarduntitled",
            author = bob,
            record = fakeActivityRecord(sport = Sport.RUN, title = null, distance = 8_200, movingTime = 2_460, polyline = null),
            likeCount = 0,
            commentCount = 0,
        )

    /** Bob's ride done with Carol, Alice and Dan (feed/group-activities). */
    val group: ActivityView =
        ride.copy(
            uri = Fixed.uri(Fixed.BOB, Nsid.FEED_ACTIVITY, "3kcardgroup"),
            group =
                listOf(
                    fakeGroupPartner(),
                    fakeGroupPartner(fakeProfileBasic(Fixed.ALICE), rkey = "3kpartner2"),
                    fakeGroupPartner(dan, rkey = "3kpartner3"),
                ),
        )

    /** Bob's ride with its route and two photos, one upright, and two lines of description. */
    val photos: ActivityView =
        fakeActivity(
                rkey = "3kcardphotos",
                author = bob,
                record =
                    fakeActivityRecord(
                        description =
                            "Up the canyon and back with a long stop at the top for coffee. Windy on the way down, " +
                                "so the last ten miles took longer than they should have.",
                    ),
            )
            .copy(media = listOf(photo(1), photo(2, width = 3, height = 4)))

    /** Bob's ride, whose description mentions a person and a trail, coloured on the card (feed/mentions). */
    val mentions: ActivityView = mentioning("3kcardmentions", "Up Wiggly Woods with @winnie.test, dry all the way.")

    /** The same, with the mention where the card cuts the description: plain there. */
    val mentionCut: ActivityView =
        mentioning(
            "3kcardcut",
            "Up the canyon and back with a long stop at the top for coffee. Windy on the way down, all of it with @winnie.test, " +
                "who had to be home by noon and wasn't.",
        )

    private fun mentioning(rkey: String, description: String): ActivityView {
        val text = MentionSamples.text(description, MentionSamples.winnie)
        return fakeActivity(rkey = rkey, author = bob, record = fakeActivityRecord(description = text.text))
            .copy(descriptionFacets = text.facets())
    }

    /**
     * Bob's ride done with Carol, its route and three photos (feed/feed-cards): the card opens with the route as the large tile, two photos
     * stacked beside it and "+1" on the second.
     */
    val mosaic: ActivityView =
        fakeActivity(rkey = "3kcardmosaic", author = bob, likeCount = 5, commentCount = 2)
            .copy(media = listOf(photo(4), photo(5), photo(6, width = 3, height = 4)), group = listOf(fakeGroupPartner()))

    /**
     * Bob's ride, seen by Alice as his follower: its Followers badge, and its likes and comments counted as any (feed/activity-visibility).
     */
    val followers: ActivityView = fakeActivity(rkey = "3kcardfollowers", author = bob, visibility = Visibility.FOLLOWERS)

    /** Bob's outdoor run with its route and ten laps: the route heads the card and its splits show under the figures (feed/feed-cards). */
    val routeSplits: ActivityView =
        fakeActivity(
            rkey = "3kcardroutesplits",
            author = bob,
            record =
                fakeActivityRecord(sport = Sport.RUN, title = "Tempo run", distance = 10_000, movingTime = 2_900)
                    .copy(lapSpeeds = listOf(3_356L, 3_390, 3_425, 3_448, 3_460, 3_436, 3_484, 3_472, 3_509, 3_546)),
        )

    /** Bob's ride with photos under a Graphic media label: blurred until revealed. */
    val blurred: ActivityView =
        photos.copy(uri = Fixed.uri(Fixed.BOB, Nsid.FEED_ACTIVITY, "3kcardblurred"), labels = listOf(label("graphic-media")))

    /** Alice's own Followers ride whose heart rate is Only me: a badge and a lock, and no Like. */
    val own: ActivityView =
        fakeActivity(rkey = "3kcardown", visibility = Visibility.FOLLOWERS, likeCount = 2, commentCount = 0)
            .copy(
                details =
                    listOf(
                        DetailsView(
                            Visibility.SELF,
                            record =
                                ActivityDetailsRecord(
                                    activity = Fixed.uri(Fixed.ALICE, Nsid.FEED_ACTIVITY, "3kcardown"),
                                    createdAt = Fixed.CREATED_AT,
                                    avgHeartRate = 142,
                                    maxHeartRate = 171,
                                ),
                        ),
                    ),
            )

    /** Bob's ride labelled Spam: shown with the warning. */
    val warned: ActivityView = ride.copy(uri = Fixed.uri(Fixed.BOB, Nsid.FEED_ACTIVITY, "3kcardwarned"), labels = listOf(label("spam")))

    /** Alice's own ride, taken down: the notice, and placeholders for its photos. */
    val takenDown: ActivityView = fakeActivity(rkey = "3kcardtakendown").copy(media = listOf(photo(3)), labels = listOf(label("!takedown")))

    /** Bob's dive at Blue Hole: its depth, dive time and water temperature. */
    val dive: ActivityView =
        fakeActivity(
            rkey = "3kcarddive",
            author = bob,
            record =
                fakeActivityRecord(sport = Sport.DIVE, title = "Morning dive", elapsedTime = 2_700, distance = null, polyline = null)
                    .copy(dive = ActivityDive(maxDepth = 1_820, minTemperature = 265, site = "Blue Hole")),
        )

    /** Bob's strength workout with no distance: its time alone. */
    val strength: ActivityView =
        fakeActivity(
            rkey = "3kcardstrength",
            author = bob,
            record = fakeActivityRecord(sport = Sport.STRENGTH, title = "Leg day", distance = null, elevationGain = null, polyline = null),
            likeCount = 1,
            commentCount = 0,
        )

    /** Bob's run whose start time the viewer wasn't served: the record holds its local midnight, so only its day shows. */
    val dateOnly: ActivityView =
        fakeActivity(
            rkey = "3kcarddateonly",
            author = bob,
            // Local midnight at the samples' offset (UTC-6) on Fixed.STARTED_AT's day.
            record = fakeActivityRecord(sport = Sport.RUN, title = "Easy run", startedAt = Instant.parse("2026-05-31T06:00:00Z")),
        )

    /** Bob's ride whose line breaks once: two pieces, a dashed connector and four markers. */
    val broken: ActivityView =
        fakeActivity(
            rkey = "3kcardbroken",
            author = bob,
            record = fakeActivityRecord(polyline = brokenRoute).copy(polylineGaps = listOf(4)),
        )

    /** Bob's ride with a title long enough to wrap. */
    val longTitle: ActivityView =
        fakeActivity(
            rkey = "3kcardlong",
            author = bob,
            record = fakeActivityRecord(title = "Long gravel loop over Sunshine Canyon, Lee Hill and back through Lefthand"),
        )

    /** Bob's treadmill run with ten laps and no route: its card shows the splits (feed/feed-cards). */
    val splits: ActivityView =
        fakeActivity(
            rkey = "3kcardsplits",
            author = bob,
            record =
                fakeActivityRecord(sport = Sport.RUN, title = "Lunch run", distance = 10_000, movingTime = 2_900, polyline = null)
                    .copy(
                        subSport = SubSport.TREADMILL,
                        lapSpeeds = listOf(3_356L, 3_390, 3_425, 3_448, 3_460, 3_436, 3_484, 3_472, 3_509, 3_546),
                    ),
        )

    /** Bob's dive with its depth line: its card shows the depth (feed/feed-cards). */
    val depth: ActivityView =
        fakeActivity(
            rkey = "3kcarddepth",
            author = bob,
            record =
                fakeActivityRecord(sport = Sport.DIVE, title = "Blue Hole", elapsedTime = 2_460, distance = null, polyline = null)
                    .copy(
                        dive = ActivityDive(maxDepth = 3_240, minTemperature = 240, site = "Blue Hole"),
                        depthProfile =
                            listOf(0L, 400, 900, 1_500, 2_100, 2_700, 3_100, 3_240, 3_150, 2_980, 2_800, 2_600, 2_400, 2_200, 1_900) +
                                listOf(1_600L, 1_300, 1_000, 700, 500, 500, 500, 300, 0),
                    ),
        )

    /** Bob's resort day (feed/feed-cards): its map, and its runs under it, three listed and how many more. */
    val runs: ActivityView =
        fakeActivity(
            rkey = "3kcardruns",
            author = bob,
            record =
                fakeActivityRecord(sport = Sport.SKI, title = "Powder morning", elapsedTime = 18_720, distance = 41_000)
                    .copy(
                        skiRuns =
                            listOf(
                                SkiRun(102, descent = 412),
                                SkiRun(130, descent = 520),
                                SkiRun(185, descent = 640),
                                SkiRun(118, descent = 380),
                                SkiRun(96, descent = 350),
                                SkiRun(140, descent = 455),
                            ),
                        cardPreview = CardPreview.RUNS,
                    ),
        )

    /** Another app's activity shared through for-my.space (feed/formy-activities): its app named, given by day, with no action row. */
    val shared: ActivityView = fakeSharedActivity(rkey = "3kcardshared", author = bob, dateOnly = true)

    /** Bob's day at Left Flank whose ticks the viewer may see, three sends, the hardest 5.11c (climbing/route-ticks, feed/feed-cards). */
    val climb: ActivityView =
        fakeActivity(
                rkey = "3kcardclimb",
                author = bob,
                record = fakeActivityRecord(sport = Sport.CLIMB, title = "Red River weekend", distance = null, polyline = null),
            )
            .copy(tickSummary = fakeTickSummary())

    /**
     * Bob's laps at Northwest Aquatics, whose visit the viewer may see: the venue's name with its pool swatch under the title
     * (sites/venues).
     */
    val poolSwim: ActivityView =
        fakeActivity(
                rkey = "3kcardswim",
                author = bob,
                record =
                    fakeActivityRecord(sport = Sport.SWIM, title = "Morning laps", distance = 2_500, elevationGain = null, polyline = null)
                        .copy(subSport = SubSport.POOL),
            )
            .copy(
                site =
                    SiteViewBasic(
                        AtUri("at://did:plc:importer/${Nsid.FEED_SITE}/3kvenuenw"),
                        kind = SiteKind.VENUE,
                        name = "Northwest Aquatics",
                        status = "active",
                        venue = SiteVenue(facilities = listOf(VenueFacility.POOL)),
                    ),
            )

    /**
     * Bob's 10 km run, a PR over 5 km and 1 mile and on two segments, that met his weekly goal (feed/activity-highlights): the 5 km leads
     * its highlight line, over the goal and the splits.
     */
    val distancePr: ActivityView =
        routeSplits.copy(
            uri = Fixed.uri(Fixed.BOB, Nsid.FEED_ACTIVITY, "3kcarddistancepr"),
            highlights =
                listOf(
                    Highlight(HighlightKind.DISTANCE_PR, distance = 5_000, seconds = 1_300),
                    Highlight(HighlightKind.DISTANCE_PR, distance = 1_609, seconds = 402),
                    Highlight(HighlightKind.SEGMENT_PR, count = 2),
                ),
            goalsMet = listOf(GoalMet(kind = "volume", measure = "distance", every = "week")),
        )

    /** Bob's ride with one segment PR, on a segment whose name wraps at large text. */
    val segmentPr: ActivityView = highlighted("3kcardsegmentpr", ride, Highlight(HighlightKind.SEGMENT_PR, count = 1, name = LONG_SEGMENT))

    /** Bob's hike, his first time on Mount Olympus and over a pass: no badge. */
    val firstSummit: ActivityView =
        highlighted(
            "3kcardfirstsummit",
            fakeActivity(author = bob, record = fakeActivityRecord(sport = Sport.HIKE, title = "Up before the storms")),
            Highlight(HighlightKind.FIRST_VISIT, name = "Mount Olympus", siteKind = SiteKind.SUMMIT),
            Highlight(HighlightKind.FIRST_VISIT, name = "Guardsman Pass", siteKind = SiteKind.PASS),
        )

    private fun highlighted(rkey: String, activity: ActivityView, vararg highlights: Highlight): ActivityView =
        activity.copy(uri = Fixed.uri(Fixed.BOB, Nsid.FEED_ACTIVITY, rkey), highlights = highlights.toList())

    private fun session(rkey: String, sport: String, title: String, build: (ActivityRecord) -> ActivityRecord): ActivityView =
        fakeActivity(
            rkey = rkey,
            author = bob,
            record =
                build(
                    fakeActivityRecord(
                        sport = sport,
                        title = title,
                        elapsedTime = 3_600,
                        movingTime = null,
                        distance = null,
                        elevationGain = null,
                        polyline = null,
                    ),
                ),
        )

    private fun sets(exercise: String, kg: List<Int?>, reps: Int? = 10) = kg.map {
        CardSet(category = exercise, reps = reps, weight = it?.let { w -> w * GRAMS_PER_KG })
    }

    private fun ActivityRecord.withSets(sets: List<CardSet>): ActivityRecord =
        copy(
            setPreview = sets,
            setCount = sets.size,
            setVolume = sets.sumOf { (it.weight ?: 0).toLong() * (it.reps ?: 0) }.takeIf { it > 0 },
        )

    /** Bob's leg day (feed/effort-pictures): its eight sets of three exercises head the card. */
    val sets: ActivityView =
        session("3kcardsets", Sport.STRENGTH, "Leg day") {
            it.copy(elapsedTime = 3_134, avgHeartRate = 118, calories = 386)
                .withSets(sets("squat", listOf(80, 90, 90)) + sets("row", listOf(50, 50, 50)) + sets("shoulder_press", listOf(40, 40)))
        }

    /** The same with one photo: its sets are bars in the tile beside it. */
    val setsPhoto: ActivityView = sets.copy(uri = Fixed.uri(Fixed.BOB, Nsid.FEED_ACTIVITY, "3kcardsetsphoto"), media = listOf(photo(1)))

    /** The same with four: the second stands above its sets with "+2". */
    val setsPhotos: ActivityView =
        sets.copy(
            uri = Fixed.uri(Fixed.BOB, Nsid.FEED_ACTIVITY, "3kcardsetsphotos"),
            media = listOf(photo(1), photo(2), photo(3), photo(4)),
        )

    /** Six exercises with long names, one of its sets with no weight: four rows, and two more. */
    val manySets: ActivityView =
        session("3kcardmanysets", Sport.STRENGTH, "Full body") {
            it.withSets(
                sets("romanian_deadlift", listOf(60, 80, 90, 90, 90)) +
                    sets("dumbbell_bulgarian_split_squat", listOf(24, 24, 24)) +
                    sets("bench_press", listOf(60, 65, 65)) +
                    sets("plank", listOf(null), reps = null) +
                    sets("curl", listOf(12, 12)) +
                    sets("lat_pulldown", listOf(50, 50)),
            )
        }

    /** Sets with no weight: blocks as long as their reps. */
    val bodyweight: ActivityView =
        session("3kcardbodyweight", Sport.STRENGTH, "Park workout") {
            it.withSets(
                sets("push_up", listOf(null, null), reps = 20) +
                    sets("push_up", listOf(null), reps = 12) +
                    sets("pull_up", listOf(null, null), reps = 8),
            )
        }

    /** Three rounds of the same two exercises: a row each. */
    val circuit: ActivityView =
        session("3kcardcircuit", Sport.HIIT, "Three rounds") {
            it.withSets(List(3) { sets("squat", listOf(40)) + sets("row", listOf(30)) }.flatten())
        }

    /** Bob's forty lengths, resting after every eighth. */
    val lengths: ActivityView = session("3kcardlengths", Sport.SWIM, "Morning laps") { it.swum(count = 40, every = 8) }

    /** A hundred lengths without a rest. */
    val manyLengths: ActivityView = session("3kcardmanylengths", Sport.SWIM, "Straight swim") { it.swum(count = 100, every = 100) }

    private fun ActivityRecord.swum(count: Int, every: Int): ActivityRecord {
        val times = List(count) { 31 + (3 * sin(it * 1.7)).roundToInt() + it / 14 - (if (it % 8 == 7) 3 else 0) }
        val seconds = times.sum().toLong()
        return copy(
            subSport = SubSport.POOL,
            distance = count * 25L,
            movingTime = seconds,
            elapsedTime = seconds + 300,
            avgSpeed = count * 25_000L / seconds,
            poolLength = 2_500,
            lengthTimes = times,
            lengthRests = (every - 1 until count - 1 step every).toList(),
            lengthCount = count,
        )
    }

    private fun climbs(vararg grades: String): List<ClimbResult> = grades.map {
        ClimbResult(it.removeSuffix("?"), gradeSystem = "yds", sent = !it.endsWith("?"))
    }

    private fun gym(rkey: String, title: String, climbs: List<ClimbResult>): ActivityView =
        session(rkey, Sport.CLIMB, title) { it.copy(elapsedTime = 5_520) }
            .copy(
                tickSummary =
                    TickSummary(
                        climbs.size,
                        sends = climbs.count { it.sent },
                        firstSends = 1,
                        hardestGrade = "5.11c",
                        hardestSystem = "yds",
                        climbs = climbs,
                    ),
            )

    /** Bob's evening of seven routes, one an attempt, each with its grade. */
    val routes: ActivityView =
        gym("3kcardroutes", "Tuesday at the gym", climbs("5.9", "5.10a", "5.10c", "5.11a", "5.12a?", "5.11c", "5.10b"))

    /**
     * The same day with his new hardest send: its picture heads the card and the line sits under the figures (feed/activity-highlights).
     */
    val hardestSend: ActivityView = highlighted("3kcardhardest", routes, Highlight(HighlightKind.HARDEST_SEND, boulder = false))

    /** Fourteen routes: only the hardest is labelled. */
    val manyRoutes: ActivityView =
        gym(
            "3kcardmanyroutes",
            "Big gym day",
            climbs("5.8", "5.9", "5.10a", "5.9", "5.10b", "5.10d", "5.11a?", "5.10d", "5.11c", "5.11b?", "5.11a", "5.10b", "5.10a", "5.9"),
        )

    /** Bob's yoga, whose strap dropped out for a while: its heart rate, in two pieces. */
    val heartRate: ActivityView =
        session("3kcardheartrate", Sport.YOGA, "Evening yoga") {
            it.copy(
                avgHeartRate = 98,
                maxHeartRate = 124,
                calories = 164,
                heartRateProfile = List(60) { i -> if (i in 34..41) 0 else (92 + 16 * sin(i / 9.0) + 10 * sin(i / 3.1)).roundToInt() },
            )
        }

    /** The same to a viewer his Heart rate leaves out: no picture, and no sign of one. */
    val hiddenHeartRate: ActivityView =
        heartRate.copy(
            uri = Fixed.uri(Fixed.BOB, Nsid.FEED_ACTIVITY, "3kcardhiddenheartrate"),
            record = heartRate.record.copy(avgHeartRate = null, maxHeartRate = null, heartRateProfile = null),
        )

    /** Bob's intervals on the trainer: its power, and its average in place of speed. */
    val indoorRide: ActivityView =
        session("3kcardindoorride", Sport.RIDE, "Threshold intervals") {
            it.copy(
                subSport = SubSport.INDOOR,
                distance = 32_100,
                movingTime = 3_600,
                avgSpeed = 8_917,
                avgPower = 205,
                maxPower = 291,
                powerProfile =
                    List(60) { i ->
                        when {
                            i < 8 -> 120 + i * 6
                            i > 53 -> 125
                            (i - 8) % 11 < 7 -> 262 + i % 3 * 6
                            else -> 142 + i % 2 * 8
                        }
                    },
            )
        }

    /** Bob's resort day to a viewer his Map leaves out: a bar a run heads the card. */
    val runsNoMap: ActivityView =
        runs.copy(
            uri = Fixed.uri(Fixed.BOB, Nsid.FEED_ACTIVITY, "3kcardrunsnomap"),
            record = runs.record.copy(polyline = null, cardPreview = null),
        )

    /** Bob's half hour entered by hand: nothing to picture, so its time stands alone, larger. */
    val timeOnly: ActivityView = session("3kcardtimeonly", Sport.YOGA, "Mobility") { it.copy(elapsedTime = 1_800) }

    /** Every effort picture (feed/effort-pictures), by name. */
    val pictures: Map<String, ActivityView>
        get() =
            mapOf(
                "sets" to sets,
                "setsPhoto" to setsPhoto,
                "setsPhotos" to setsPhotos,
                "manySets" to manySets,
                "bodyweight" to bodyweight,
                "circuit" to circuit,
                "lengths" to lengths,
                "manyLengths" to manyLengths,
                "routes" to routes,
                "manyRoutes" to manyRoutes,
                "heartRate" to heartRate,
                "hiddenHeartRate" to hiddenHeartRate,
                "indoorRide" to indoorRide,
                "runsNoMap" to runsNoMap,
                "timeOnly" to timeOnly,
            )

    private const val GRAMS_PER_KG = 1_000

    /** Every card, by name. */
    val all: Map<String, ActivityView>
        get() =
            mapOf(
                "ride" to ride,
                "liked" to liked,
                "untitled" to untitled,
                "group" to group,
                "photos" to photos,
                "mentions" to mentions,
                "mentionCut" to mentionCut,
                "mosaic" to mosaic,
                "followers" to followers,
                "routeSplits" to routeSplits,
                "blurred" to blurred,
                "own" to own,
                "warned" to warned,
                "takenDown" to takenDown,
                "dive" to dive,
                "strength" to strength,
                "dateOnly" to dateOnly,
                "broken" to broken,
                "longTitle" to longTitle,
                "splits" to splits,
                "depth" to depth,
                "runs" to runs,
                "shared" to shared,
                "climb" to climb,
                "poolSwim" to poolSwim,
                "distancePr" to distancePr,
                "segmentPr" to segmentPr,
                "firstSummit" to firstSummit,
                "hardestSend" to hardestSend,
            ) + pictures
}
