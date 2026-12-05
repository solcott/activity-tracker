package io.github.solcott.activitytracker.app.record

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.app.text.StatText
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toInstant

class DuplicateCompareTextsTest {
    private val ride = ActivityType(Sport.RIDE)
    private val metric = UnitSystem.Metric

    private fun startAt(local: String, offsetMinutes: Int = 0) =
        ImportStart(
            LocalDateTime.parse(local.replace(' ', 'T')).toInstant(UtcOffset(seconds = offsetMinutes * 60)).epochSeconds,
            offsetMinutes,
        )

    @Suppress("LongParameterList") // Each test sets one or two.
    private fun side(
        where: CompareWhere,
        device: String?,
        start: String = "2024-09-08 07:02",
        elapsed: Long = 3_600,
        meters: Double? = 42_300.0,
        moving: Long? = 3_500,
        climb: Double? = 400.0,
        heartRate: Int? = null,
        polyline: String? = "_p~iF~ps|U_ulLnnqC",
        channels: List<String> = listOf(CompareChannel.HEART_RATE),
        offset: Int = 0,
    ) =
        CompareSide(
            where = where,
            device = device,
            polyline = polyline,
            start = startAt(start, offset),
            elapsedSeconds = elapsed,
            distanceMeters = meters,
            movingSeconds = moving,
            climbMeters = climb,
            avgHeartRate = heartRate,
            channels = channels.toImmutableList(),
        )

    @Suppress("LongParameterList") // Each test sets one or two.
    private fun dup(
        existing: Boolean = true,
        inBatch: Int? = null,
        hours: Int = 0,
        action: DuplicateAction = DuplicateAction.Ignore,
        exact: Boolean = false,
        uploading: Boolean = false,
    ) =
        DuplicateInfo(
            existing = if (existing) ExistingActivityPreview("Morning Ride", startAt("2024-09-08 07:02"), "Apple Watch") else null,
            inBatchIndex = inBatch,
            hoursApart = hours,
            action = action,
            actions = persistentListOf(DuplicateAction.Ignore, DuplicateAction.ImportAnyway, DuplicateAction.Combine),
            stillUploading = uploading,
            exactCopy = exact,
        )

    private fun compare(
        file: CompareSide? = side(CompareWhere.File, "Edge 840"),
        other: CompareSide? = side(CompareWhere.Log, "Apple Watch"),
        duplicate: DuplicateInfo? = dup(),
        overlap: Int? = null,
        error: Boolean = false,
    ) =
        DuplicateCompare(
            index = 0,
            type = ride,
            file = file,
            other = other,
            otherWhere = other?.where ?: CompareWhere.Log,
            otherTitle = "Morning Ride",
            duplicate = duplicate,
            overlapPercent = overlap,
            error =
                if (error) io.github.solcott.activitytracker.app.UiError(io.github.solcott.activitytracker.app.UiError.Kind.LoadActivity)
                else null,
        )

    @Test
    fun reasonSaysWhyThenWhenTheFileStarted() {
        val start = ImportActivityTexts.start(startAt("2024-09-08 07:02"))
        assertEquals(AppText.dotted(AppText.named("import_reason_other_device"), start), DuplicateCompareTexts.reason(compare()))
        assertEquals(
            AppText.dotted(AppText.named("compare_reason_exact_log"), start),
            DuplicateCompareTexts.reason(compare(duplicate = dup(exact = true))),
        )
        assertEquals(
            AppText.dotted(AppText.named("compare_reason_exact_batch"), start),
            DuplicateCompareTexts.reason(compare(duplicate = dup(existing = false, inBatch = 2, exact = true))),
        )
        assertEquals(
            AppText.dotted(AppText.named("import_reason_twice_in_batch"), start),
            DuplicateCompareTexts.reason(compare(duplicate = dup(existing = false, inBatch = 2))),
        )
        assertEquals(
            AppText.dotted(AppText.count("compare_reason_hours_apart", 2), start),
            DuplicateCompareTexts.reason(compare(duplicate = dup(hours = -2))),
        )
        assertEquals(
            AppText.dotted(AppText.named("compare_reason_adding", AppText.written("Morning Ride")), start),
            DuplicateCompareTexts.reason(compare(duplicate = null)),
        )
    }

    @Test
    fun headingsAreDevicesUnlessBothShareOne() {
        val c = compare()
        assertEquals(AppText.written("Apple Watch"), DuplicateCompareTexts.otherHeading(c))
        assertEquals(AppText.written("Edge 840"), DuplicateCompareTexts.fileHeading(c))
        val same = compare(other = side(CompareWhere.Log, "Edge 840"))
        assertEquals(AppText.named("import_repeats_log"), DuplicateCompareTexts.otherHeading(same))
        assertEquals(AppText.named("compare_this_file"), DuplicateCompareTexts.fileHeading(same))
        // Before the other side loads, where it is.
        assertEquals(AppText.named("import_repeats_log"), DuplicateCompareTexts.otherHeading(compare(other = null)))
    }

    @Test
    fun sameGroundAnswersByOverlap() {
        assertNull(DuplicateCompareTexts.sameGroundAnswer(compare()))
        assertEquals(AppText.named("compare_different_routes"), DuplicateCompareTexts.sameGroundAnswer(compare(overlap = 9)))
        assertEquals(
            AppText.named("compare_overlap", AppText.named("unit_percent", AppText.whole(10))),
            DuplicateCompareTexts.sameGroundAnswer(compare(overlap = 10)),
        )
        assertEquals(AppText.named("compare_same_route"), DuplicateCompareTexts.sameGroundAnswer(compare(duplicate = dup(exact = true))))
    }

    @Test
    fun withNoRouteTheLanesAnswerByTime() {
        val file = side(CompareWhere.File, "Edge 840", polyline = null, start = "2024-09-08 07:00", elapsed = 3_600)
        val apart = side(CompareWhere.Log, "Apple Watch", polyline = null, start = "2024-09-08 09:00", elapsed = 600)
        val overlapping = side(CompareWhere.Log, "Apple Watch", polyline = null, start = "2024-09-08 07:30", elapsed = 3_600)
        assertEquals(AppText.named("compare_other_time"), DuplicateCompareTexts.sameGroundAnswer(compare(file, apart)))
        assertEquals(AppText.named("compare_no_overlap"), DuplicateCompareTexts.lanesOverlap(compare(file, apart)))
        val c = compare(file, overlapping)
        assertEquals(AppText.named("compare_same_time"), DuplicateCompareTexts.sameGroundAnswer(c))
        assertEquals(
            AppText.named(
                "combine_overlaps",
                AppText.Time(overlapping.start.epochSeconds, 0),
                AppText.Time(file.start.epochSeconds + 3_600, 0),
            ),
            DuplicateCompareTexts.lanesOverlap(c),
        )
        val lanes = assertNotNull(DuplicateCompareTexts.lanes(c))
        assertTrue(lanes.overlaps)
        assertNull(DuplicateCompareTexts.routeMap(c))
    }

    @Test
    fun theMapDrawsTheFileSecondAndTheLegendNamesBoth() {
        val map = assertNotNull(DuplicateCompareTexts.routeMap(compare()))
        assertEquals(1, map.second.size)
        val legend = DuplicateCompareTexts.legend(compare(file = side(CompareWhere.File, "Edge 840", polyline = null)))
        assertEquals(
            listOf(
                CompareLegendEntry(AppText.dotted(AppText.named("import_repeats_log"), AppText.written("Apple Watch")), dashed = false),
                CompareLegendEntry(
                    AppText.dotted(AppText.named("compare_this_file"), AppText.written("Edge 840"), AppText.named("compare_no_route")),
                    dashed = true,
                ),
            ),
            legend,
        )
    }

    @Test
    fun longerAnswersByDistanceThenMovingTime() {
        assertEquals(AppText.named("compare_identical"), DuplicateCompareTexts.longerAnswer(compare(), metric))
        val longer = compare(file = side(CompareWhere.File, "Edge 840", meters = 43_100.0))
        assertEquals(
            AppText.named("compare_longer_by", AppText.written("Edge 840"), StatText.distance(800.0, metric)),
            DuplicateCompareTexts.longerAnswer(longer, metric),
        )
        val noDistance =
            compare(
                side(CompareWhere.File, "Edge 840", meters = null, moving = 3_600),
                side(CompareWhere.Log, "Apple Watch", meters = null),
            )
        assertEquals(
            AppText.named("compare_longer_by", AppText.written("Edge 840"), AppText.written(StatText.duration(100))),
            DuplicateCompareTexts.longerAnswer(noDistance, metric),
        )
        assertNull(DuplicateCompareTexts.longerAnswer(compare(other = null), metric))
    }

    @Test
    fun figuresPutTheSignedDifferenceUnderTheFile() {
        val c = compare(file = side(CompareWhere.File, "Edge 840", meters = 43_100.0, climb = 380.0, heartRate = 140))
        val rows = DuplicateCompareTexts.figures(c, metric)
        val distance = rows.first()
        assertEquals(AppText.named("stat_distance"), distance.label)
        assertEquals(StatText.distance(42_300.0, metric), distance.other)
        assertEquals(StatText.distance(43_100.0, metric), distance.file)
        assertEquals(AppText.named("compare_more", StatText.distance(800.0, metric)), distance.difference)
        val climb = rows.single { it.label == AppText.named("compare_climb") }
        assertEquals(AppText.named("compare_less", StatText.elevation(20.0, metric)), climb.difference)
        // Moving time is the same: no difference.
        assertNull(rows.single { it.label == AppText.named("stat_moving_time") }.difference)
        // Only the file has heart rate: a row, with no difference.
        val heart = rows.single { it.label == AppText.named("stat_heart_rate") }
        assertNull(heart.other)
        assertNull(heart.difference)
        assertEquals(
            AppText.named(
                "compare_row_description",
                AppText.named("stat_distance"),
                assertNotNull(
                    AppText.joined(
                        listOf(
                            AppText.named("text_space_pair", AppText.written("Apple Watch"), StatText.distance(42_300.0, metric)),
                            AppText.named("text_space_pair", AppText.written("Edge 840"), StatText.distance(43_100.0, metric)),
                            AppText.named("compare_more", StatText.distance(800.0, metric)),
                        ),
                    ),
                ),
            ),
            distance.spoken,
        )
    }

    @Test
    fun streamsListEveryChannelEitherHas() {
        val file =
            side(CompareWhere.File, "Edge 840", channels = listOf(CompareChannel.HEART_RATE, CompareChannel.POWER, CompareChannel.CADENCE))
        val c = compare(file = file)
        val rows = DuplicateCompareTexts.streams(c)
        assertEquals(
            listOf("compare_channel_heart_rate", "compare_channel_power", "compare_channel_cadence"),
            rows.map { (it.label as AppText.Named).name },
        )
        assertEquals(
            AppText.named(
                "compare_row_description",
                AppText.named("compare_channel_power"),
                AppText.named("compare_only", AppText.written("Edge 840")),
            ),
            rows[1].spoken,
        )
        assertEquals(
            AppText.named("text_space_pair", AppText.written("Edge 840"), AppText.count("compare_adds", 2)),
            DuplicateCompareTexts.addsAnswer(c),
        )
        assertEquals(AppText.named("compare_nothing_new"), DuplicateCompareTexts.addsAnswer(compare()))
        assertEquals(
            "compare_channel_water_temperature",
            (DuplicateCompareTexts.channelLabel(CompareChannel.WATER_TEMPERATURE) as AppText.Named).name,
        )
    }

    @Test
    fun combineLineOnlyWithCombineChosen() {
        assertNull(DuplicateCompareTexts.combineLine(compare()))
        assertEquals(
            AppText.named("compare_combine_keeps", AppText.written("Morning Ride")),
            DuplicateCompareTexts.combineLine(compare(duplicate = dup(action = DuplicateAction.Combine))),
        )
        assertEquals(
            AppText.named("compare_combine_keeps_batch", AppText.written("Morning Ride")),
            DuplicateCompareTexts.combineLine(compare(duplicate = dup(existing = false, inBatch = 0, action = DuplicateAction.Combine))),
        )
    }

    @Test
    fun barLineNamesTheDayAndWhyCombineWaits() {
        val question = AppText.dotted(DateText.monthDay(9, 8), AppText.named("compare_bar_question"))
        assertEquals(question, DuplicateCompareTexts.barLine(compare()))
        // On the file's clock: late on the 7th in UTC is the 8th at +2:00.
        val east = compare(file = side(CompareWhere.File, "Edge 840", start = "2024-09-08 01:00", offset = 120))
        assertEquals(question, DuplicateCompareTexts.barLine(east))
        assertEquals(
            AppText.dotted(question, AppText.named("compare_combine_waits", AppText.written("Morning Ride"))),
            DuplicateCompareTexts.barLine(compare(duplicate = dup(uploading = true))),
        )
        assertNull(DuplicateCompareTexts.barLine(compare(duplicate = null)))
    }

    @Test
    fun aFailedLoadNamesTheOtherSide() {
        assertNull(DuplicateCompareTexts.loadFailed(compare()))
        assertEquals(
            AppText.named("compare_load_failed", AppText.written("Morning Ride")),
            DuplicateCompareTexts.loadFailed(compare(other = null, error = true)),
        )
    }
}
