package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.activityfile.ImportedActivity
import io.github.solcott.activitytracker.data.activity.ActivityMatch
import io.github.solcott.activitytracker.data.activity.ActivityMatcher
import io.github.solcott.activitytracker.data.activity.DuplicateOf
import io.github.solcott.activitytracker.data.activity.MatchSpan
import io.github.solcott.activitytracker.data.activity.OwnActivity
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.CombinedActivity
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TimeSource
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

class ActivityMatcherTest {
    private val did = Did("did:plc:alice")

    /** A dive log's dive by default: its clock has no zone ([ImportedActivity.localStart]). */
    private fun imported(
        start: String,
        length: Duration = 45.minutes,
        sport: String = Sport.DIVE,
        zoneless: Boolean = sport == Sport.DIVE,
    ) =
        ImportedActivity(
            type = ActivityType(sport, if (sport == Sport.DIVE) SubSport.SINGLE_GAS else null),
            startedAt = Instant.parse(start),
            elapsed = length,
            movingSeconds = null,
            distanceMeters = null,
            elevationGainMeters = null,
            maxSpeedMps = null,
            avgHeartRate = null,
            maxHeartRate = null,
            avgTemperatureCelsius = null,
            device = null,
            samples = emptyList(),
            localStart = if (zoneless) Instant.parse(start).toLocalDateTime(TimeZone.UTC) else null,
        )

    private fun logged(rkey: String, start: String, length: Duration = 45.minutes, sport: String = Sport.DIVE) =
        OwnActivity(
            AtUri.of(did, Nsid.FEED_ACTIVITY, rkey),
            Cid("bafy$rkey"),
            ActivityRecord(
                sport,
                startedAt = Instant.parse(start),
                elapsedTime = length.inWholeSeconds,
                createdAt = Instant.parse("2026-10-01T00:00:00Z"),
            ),
        )

    @Test
    fun aDiveOverlappingOneInTheLogIsADuplicate() {
        val garmin = logged("3kg", "2024-05-12T16:00:00Z", 46.minutes)
        // The Shearwater's clock is two minutes ahead of the Garmin's.
        val matches = ActivityMatcher.match(listOf(imported("2024-05-12T16:02:00Z")), listOf(garmin))
        assertEquals(listOf(ActivityMatch(DuplicateOf.Existing(garmin))), matches)
    }

    @Test
    fun lessThanHalfAnOverlapIsAnotherDive() {
        val morning = logged("3km", "2024-05-12T10:00:00Z", 60.minutes)
        assertEquals(listOf(null), ActivityMatcher.match(listOf(imported("2024-05-12T10:35:00Z", 60.minutes)), listOf(morning)))
        assertEquals(
            listOf(ActivityMatch(DuplicateOf.Existing(morning))),
            ActivityMatcher.match(listOf(imported("2024-05-12T10:25:00Z", 60.minutes)), listOf(morning)),
        )
    }

    @Test
    fun theSameLengthWholeHoursOffIsAZoneMixUp() {
        val logged = logged("3kz", "2024-05-12T16:00:00Z", 50.minutes)
        assertEquals(
            listOf(ActivityMatch(DuplicateOf.Existing(logged), hoursApart = -6)),
            ActivityMatcher.match(listOf(imported("2024-05-12T10:01:00Z", 52.minutes)), listOf(logged)),
        )
        assertEquals(
            listOf(null),
            ActivityMatcher.match(listOf(imported("2024-05-12T10:01:00Z", 30.minutes)), listOf(logged)),
            "another length",
        )
        assertEquals(
            listOf(null),
            ActivityMatcher.match(listOf(imported("2024-05-12T10:20:00Z", 50.minutes)), listOf(logged)),
            "not whole hours",
        )
    }

    @Test
    fun aDiveTwiceInTheFileMatchesTheFirst() {
        val dives = listOf(imported("2024-05-12T10:00:00Z"), imported("2024-05-12T14:00:00Z"), imported("2024-05-12T10:01:00Z"))
        assertEquals(listOf(null, null, ActivityMatch(DuplicateOf.InBatch(0))), ActivityMatcher.match(dives, emptyList()))
    }

    @Test
    fun theLogWinsOverTheFile() {
        val logged = logged("3kl", "2024-05-12T10:00:00Z")
        val dives = listOf(imported("2024-05-12T10:00:00Z"), imported("2024-05-12T10:01:00Z"))
        // The first starts and lasts exactly as the logged dive does, with no distance or device to tell them apart: a copy of it.
        assertEquals(
            listOf(ActivityMatch(DuplicateOf.Existing(logged), exactCopy = true), ActivityMatch(DuplicateOf.Existing(logged))),
            ActivityMatcher.match(dives, listOf(logged)),
        )
    }

    @Test
    fun anEdgeRideOverlappingTheWatchRideIsADuplicate() {
        val watch = logged("3kw", "2024-05-12T09:00:00Z", 120.minutes, sport = Sport.RIDE)
        val edge = imported("2024-05-12T08:58:00Z", 123.minutes, sport = Sport.RIDE)
        assertEquals(listOf(ActivityMatch(DuplicateOf.Existing(watch))), ActivityMatcher.match(listOf(edge), listOf(watch)))
    }

    @Test
    fun aRunOverlappingARideByUnderHalfIsAnotherActivity() {
        val ride = logged("3kb", "2024-05-12T11:00:00Z", 80.minutes, sport = Sport.RIDE)
        assertEquals(
            listOf(null),
            ActivityMatcher.match(listOf(imported("2024-05-12T12:00:00Z", 60.minutes, sport = Sport.RUN)), listOf(ride)),
        )
    }

    @Test
    fun sportsDontNeedToAgree() {
        val walk = logged("3kk", "2024-05-12T10:00:00Z", 60.minutes, sport = Sport.WALK)
        assertEquals(
            listOf(ActivityMatch(DuplicateOf.Existing(walk), sameSport = false)),
            ActivityMatcher.match(listOf(imported("2024-05-12T10:05:00Z", 50.minutes, sport = Sport.RUN)), listOf(walk)),
        )
    }

    @Test
    fun aFitRideHoursOffIsAnotherRide() {
        val ride = logged("3kf", "2024-05-12T16:00:00Z", 90.minutes, sport = Sport.RIDE)
        assertEquals(
            listOf(null),
            ActivityMatcher.match(listOf(imported("2024-05-12T14:00:00Z", 90.minutes, sport = Sport.RIDE)), listOf(ride)),
        )
    }

    @Test
    fun aUddfDiveTwoHoursOffMatches() {
        val fit = logged("3ku", "2024-05-12T16:00:00Z", 50.minutes)
        assertEquals(
            listOf(ActivityMatch(DuplicateOf.Existing(fit), hoursApart = 2)),
            ActivityMatcher.match(listOf(imported("2024-05-12T18:01:00Z", 50.minutes)), listOf(fit)),
        )
    }

    @Test
    fun aWatchAndAnEdgeRidePickedTogetherMatch() {
        val watch = imported("2024-05-12T09:00:00Z", 120.minutes, sport = Sport.RIDE)
        val run = imported("2024-05-13T07:00:00Z", 40.minutes, sport = Sport.RUN)
        val edge = imported("2024-05-12T08:58:00Z", 123.minutes, sport = Sport.RIDE)
        assertEquals(
            listOf(null, null, ActivityMatch(DuplicateOf.InBatch(0))),
            ActivityMatcher.match(listOf(watch, run, edge), emptyList()),
        )
    }

    @Test
    fun aLongLoggedActivityStillMatchesAnImportLateInIt() {
        val expedition = logged("3ke", "2024-05-10T06:00:00Z", (3 * 24 * 60).minutes, sport = Sport.HIKE)
        val day = imported("2024-05-12T08:00:00Z", (30 * 60).minutes, sport = Sport.HIKE)
        assertEquals(listOf(ActivityMatch(DuplicateOf.Existing(expedition))), ActivityMatcher.match(listOf(day), listOf(expedition)))
    }

    @Test
    fun matchesThousandsQuickly() {
        val start = Instant.parse("2015-01-01T07:00:00Z")
        val days = 5_000
        val log = List(days) { logged("3k$it", (start + (it * 24 * 60).minutes).toString(), 60.minutes, sport = Sport.RUN) }
        // An export of the same activities, a minute later, plus a second copy of each from another device.
        val spans = List(days * 2) { i -> MatchSpan(start + ((i / 2) * 24 * 60).minutes + 1.minutes, 60.minutes, zoneless = false) }
        val started = TimeSource.Monotonic.markNow()
        val matches = ActivityMatcher.matchSpans(spans, log)
        val took = started.elapsedNow()
        assertEquals(spans.size, matches.count { it?.of is DuplicateOf.Existing })
        assertTrue(took < 2.seconds, "matched in $took")
    }

    /** A ride as a batch item, with the distance and device that tell an exact copy apart. */
    private fun ride(start: String, length: Duration = 120.minutes, meters: Double? = 40_000.0, device: String? = "Forerunner 965") =
        MatchSpan(Instant.parse(start), length, zoneless = false, sport = Sport.RIDE, distanceMeters = meters, device = device)

    private fun loggedRide(rkey: String, start: String, meters: Long? = 40_000, device: String? = "Forerunner 965") =
        OwnActivity(
            AtUri.of(did, Nsid.FEED_ACTIVITY, rkey),
            Cid("bafy$rkey"),
            ActivityRecord(
                Sport.RIDE,
                startedAt = Instant.parse(start),
                elapsedTime = 120.minutes.inWholeSeconds,
                createdAt = Instant.parse("2026-10-01T00:00:00Z"),
                distance = meters,
                device = device,
            ),
        )

    private fun exact(span: MatchSpan, logged: OwnActivity) = ActivityMatcher.matchSpans(listOf(span), listOf(logged)).single()?.exactCopy

    @Test
    fun theSameUploadIsAnExactCopyAndASecondRecordingIsNot() {
        val logged = loggedRide("3kr", "2024-05-12T09:00:00Z")
        assertEquals(true, exact(ride("2024-05-12T09:00:00Z"), logged))
        assertEquals(true, exact(ride("2024-05-12T09:00:01Z", 120.minutes - 1.seconds), logged))
        assertEquals(false, exact(ride("2024-05-12T09:00:02Z"), logged))
        assertEquals(false, exact(ride("2024-05-12T09:00:00Z", meters = 40_400.0), logged))
        assertEquals(true, exact(ride("2024-05-12T09:00:00Z", meters = 40_150.0), logged))
        assertEquals(false, exact(ride("2024-05-12T09:00:00Z", device = "Edge 840"), logged))
        assertEquals(true, exact(ride("2024-05-12T09:00:00Z", device = null), logged))
        assertEquals(false, exact(ride("2024-05-12T09:00:00Z", meters = null), logged))
    }

    @Test
    fun onlyTheSportDecidesSameSport() {
        val logged = loggedRide("3kr", "2024-05-12T09:00:00Z")
        val walk = ride("2024-05-12T09:30:00Z", 30.minutes).copy(sport = Sport.WALK)
        assertEquals(false, ActivityMatcher.matchSpans(listOf(walk), listOf(logged)).single()?.sameSport)
        // A mountain ride and a road ride are both rides: sub-sports aren't compared.
        assertEquals(true, ActivityMatcher.matchSpans(listOf(ride("2024-05-12T09:00:00Z")), listOf(logged)).single()?.sameSport)
    }

    @Test
    fun aCopyIsMatchedToWhatItCopiesNotTheFirstOverlap() {
        // An Edge ride starting first, then two exports of the watch's ride.
        val spans =
            listOf(
                ride("2024-05-12T08:58:00Z", 123.minutes, 40_300.0, "Edge 840"),
                ride("2024-05-12T09:00:00Z"),
                ride("2024-05-12T09:00:00Z"),
            )
        assertEquals(
            listOf(
                null,
                ActivityMatch(DuplicateOf.InBatch(0)),
                ActivityMatch(DuplicateOf.InBatch(1), exactCopy = true),
            ),
            ActivityMatcher.matchSpans(spans, emptyList()),
        )
    }

    @Test
    fun aZoneShiftedMatchIsNeverACopy() {
        val logged = logged("3kd", "2024-05-12T16:00:00Z")
        val shifted = ActivityMatcher.match(listOf(imported("2024-05-12T18:00:00Z")), listOf(logged)).single()
        assertEquals(2, shifted?.hoursApart)
        assertEquals(false, shifted?.exactCopy)
    }

    @Test
    fun aTypedDistanceDoesntHideACopy() {
        val start = "2026-12-08T13:00:00Z"
        val file = imported(start, sport = Sport.RUN).copy(distanceMeters = 8_200.0)
        fun own(distance: Long?, recorded: Long? = null, typed: Boolean = true) =
            logged("3kr", start, sport = Sport.RUN).let { own ->
                val marks = if (typed) listOf(TypedFigure.DISTANCE) else null
                own.copy(record = own.record.copy(distance = distance, recordedDistance = recorded, typedFigures = marks))
            }
        fun same(file: ImportedActivity, own: OwnActivity) = ActivityMatcher.match(listOf(file), listOf(own)).single()
        // What an untouched copy of the same file is flagged as.
        val copy = same(file, own(8_200, typed = false))?.copy(of = DuplicateOf.InBatch(0))
        assertEquals(copy, same(file, own(8_500, recorded = 8_200))?.copy(of = DuplicateOf.InBatch(0)))
        val without = file.copy(distanceMeters = null)
        val bare = same(without, own(null, typed = false))?.copy(of = DuplicateOf.InBatch(0))
        assertEquals(bare, same(without, own(30_000))?.copy(of = DuplicateOf.InBatch(0)))
        // A combined activity's own total is all it has to compare.
        val both =
            own(8_200).let { it.copy(record = it.record.copy(combined = CombinedActivity(members = emptyList(), sources = emptyList()))) }
        assertEquals(copy, same(file, both)?.copy(of = DuplicateOf.InBatch(0)))
        assertTrue(copy != null && bare != null)
    }

    @Test
    fun aMovedActivityMatchesWhereItWasRecordedOnlyByAnExactCopy() {
        val moved =
            logged("3km", "2026-12-26T07:10:00Z", sport = Sport.RIDE).let {
                it.copy(record = it.record.copy(recordedStart = RecordedStart(at = Instant.parse("2000-01-01T00:10:00Z"))))
            }
        fun match(start: String, length: Duration = 45.minutes) =
            ActivityMatcher.match(listOf(imported(start, length, sport = Sport.RIDE)), listOf(moved)).single()

        assertEquals(true, match("2000-01-01T00:10:00Z")?.exactCopy, "the original file")
        assertEquals(true, match("2026-12-26T07:10:00Z")?.exactCopy, "a file exported since")
        assertEquals(null, match("2000-01-01T00:14:00Z"), "another ride there only overlaps where nothing happened")
        assertEquals(null, match("2000-01-01T00:10:00Z", 20.minutes))
        assertEquals(ActivityMatch(DuplicateOf.Existing(moved)), match("2026-12-26T07:14:00Z"), "another device's recording")
    }
}
