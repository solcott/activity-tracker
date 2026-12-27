package io.github.solcott.activitytracker.app.detail

import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.fakeActivity
import io.github.solcott.activitytracker.app.fixtures.fakeEffort
import io.github.solcott.activitytracker.app.fixtures.fakeGroupPartner
import io.github.solcott.activitytracker.app.fixtures.fakeProfileBasic
import io.github.solcott.activitytracker.app.fixtures.fakeSegment
import io.github.solcott.activitytracker.app.fixtures.fakeSegmentBasic
import io.github.solcott.activitytracker.app.shownName
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.text.StartText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.lexicon.app.PersonalMark
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.activityType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone

/** The activity page's logbook panel (feed/activity-page-layout), which both UIs draw as Kotlin chose it. */
class ActivityLogbookTest {
    private val now = Instant.parse("2026-06-01T12:00:00Z")
    private val zone = TimeZone.UTC
    private val page = ActivityDetailSamples.page

    private fun segment(rkey: String) = fakeSegmentBasic(fakeSegment(rkey))

    @Test
    fun aRideNamesItsSportStartTitleAuthorAndDevice() {
        val logbook = LogbookTexts.of(page, now, zone)
        val record = page.activity.record
        val start = page.page.start?.value as FigureValue.StartTime
        assertEquals(AppText.dotted(LabelText.activityType(record.activityType), StartText.of(start, now, zone)), logbook.kicker)
        assertEquals(ActivityPageTexts.heading(page.activity), logbook.title)
        assertEquals(AppText.written(page.activity.author.shownName), logbook.author)
        assertEquals(page.activity.author.did, logbook.authorDid)
        assertEquals(AppText.named("detail_device_after_type", AppText.written("Garmin Edge 840")), logbook.device)
        assertEquals(Visibility.PUBLIC, logbook.visibility)
        assertNull(logbook.startMark)
    }

    @Test
    fun aRideWithPrsAndAPartnerTellsItsStory() {
        val uri = page.activity.uri
        val ride =
            page.copy(
                segments =
                    groupEfforts(
                        listOf(
                            fakeEffort(segment("a"), uri, startOffset = 0, mark = PersonalMark.PR),
                            fakeEffort(segment("b"), uri, startOffset = 1000, mark = PersonalMark.PR),
                            fakeEffort(segment("c"), uri, startOffset = 2000),
                            fakeEffort(segment("d"), uri, startOffset = 3000),
                            // A second effort on a segment counts the segment once.
                            fakeEffort(segment("d"), uri, startOffset = 4000),
                        ),
                    ),
                partners = persistentListOf(fakeGroupPartner(fakeProfileBasic(Fixed.BOB, displayName = "Bob"))),
            )
        val story = LogbookTexts.story(ride)
        assertEquals(listOf(LogbookStoryKind.Prs, LogbookStoryKind.Segments, LogbookStoryKind.With), story.map { it.kind })
        assertEquals(
            listOf(
                AppText.count("logbook_segment_prs", 2),
                AppText.count("logbook_segments", 4),
                AppText.named("card_with_one", AppText.written("Bob")),
            ),
            story.map { it.text },
        )
        assertEquals(listOf(PageJump.SEGMENTS, PageJump.SEGMENTS, PageJump.GROUP), story.map { it.jump })
    }

    private fun placesOf(ranks: List<Int?>): List<LogbookStory> =
        LogbookTexts.story(
            page.copy(
                segments =
                    groupEfforts(
                        ranks.mapIndexed { i, rank -> fakeEffort(segment("s$i"), page.activity.uri, startOffset = i * 1000L, rank = rank) },
                    ),
                partners = persistentListOf(),
            ),
        )

    @Test
    fun topThreePlacesComeBetweenPrsAndSegments() {
        val name = segment("s0").name
        val one = placesOf(listOf(2, 4, null))
        assertEquals(listOf(LogbookStoryKind.Places, LogbookStoryKind.Segments), one.map { it.kind })
        assertEquals(AppText.named("logbook_place", AppText.named("segment_rank_ordinals_1"), AppText.written(name)), one.first().text)
        assertEquals(PageJump.SEGMENTS, one.first().jump)
        assertEquals(AppText.count("logbook_places", 2), placesOf(listOf(1, 3, 9)).first().text)
        assertEquals(listOf(LogbookStoryKind.Segments), placesOf(listOf(4, null)).map { it.kind })
    }

    @Test
    fun theSegmentsHeadingCountsPrsAndFirstTimes() {
        fun summary(vararg marks: String?) =
            ActivityPageTexts.segmentsSummary(
                groupEfforts(
                    marks.mapIndexed { i, mark -> fakeEffort(segment("s$i"), page.activity.uri, startOffset = i * 1000L, mark = mark) },
                ),
            )
        val pr = PersonalMark.PR
        val first = PersonalMark.FIRST_TIME
        assertEquals(
            AppText.joined(listOf(AppText.count("logbook_prs", 2), AppText.count("segment_first_times", 3))),
            summary(pr, first, first, pr, first, PersonalMark.SECOND_BEST),
        )
        assertEquals(AppText.count("segment_first_times", 1), summary(first, null))
        assertNull(summary(PersonalMark.THIRD_BEST, null))
    }

    @Test
    fun aRunThatMetAGoalSaysSoLastAndScrollsNowhere() {
        val story = LogbookTexts.story(ActivityDetailSamples.variants.getValue("metGoal").content.data!!)
        assertEquals(listOf(LogbookStoryKind.Prs, LogbookStoryKind.Segments, LogbookStoryKind.GoalMet), story.map { it.kind })
        assertEquals(AppText.named("goal_met_week_distance"), story.last().text)
        assertNull(story.last().jump)
    }

    private fun storyOf(sample: String) = LogbookTexts.story(ActivityDetailSamples.variants.getValue(sample).content.data!!)

    /** feed/activity-highlights: its records come before its segments, and a first visit after them. */
    @Test
    fun aRunsDistancePrsLeadAndScrollNowhere() {
        val story = storyOf("distancePrs")
        assertEquals(
            listOf(LogbookStoryKind.DistancePrs, LogbookStoryKind.Prs, LogbookStoryKind.Segments, LogbookStoryKind.GoalMet),
            story.map { it.kind },
        )
        assertNull(story.first().jump)
    }

    @Test
    fun aHardestSendScrollsToTheRoutesAndAFirstVisitToTheSummits() {
        assertEquals(listOf(LogbookStoryKind.HardestSend to PageJump.ROUTES), storyOf("hardestSend").map { it.kind to it.jump })
        val hike = storyOf("firstSummit").single()
        assertEquals(LogbookStoryKind.FirstVisits to PageJump.SITES, hike.kind to hike.jump)
        assertEquals(AppText.named("highlight_first_time_on", AppText.written("Mount Olympus")), hike.text)
    }

    @Test
    fun aSoloRunWithNoEffortsHasNoStory() {
        val solo = page.copy(segments = persistentListOf(), partners = persistentListOf())
        assertTrue(LogbookTexts.story(solo).isEmpty())
        assertTrue(!LogbookTexts.of(solo, now, zone).hasStory)
    }

    @Test
    fun effortsWithoutAPrNameOnlyTheirSegments() {
        val uri = page.activity.uri
        val story =
            LogbookTexts.story(page.copy(segments = groupEfforts(listOf(fakeEffort(segment("a"), uri))), partners = persistentListOf()))
        assertEquals(listOf(LogbookStoryKind.Segments), story.map { it.kind })
    }

    @Test
    fun aFollowersOnlyActivityCarriesItsVisibility() {
        val followers = page.copy(activity = fakeActivity(visibility = Visibility.FOLLOWERS))
        assertEquals(Visibility.FOLLOWERS, LogbookTexts.of(followers, now, zone).visibility)
    }

    @Test
    fun theSectionBarCountsFromOne() {
        assertEquals(AppText.named("section_place", AppText.whole(2), AppText.whole(9)), LogbookTexts.place(1, 9))
    }

    @Test
    fun theStoryAndSectionBarNamesHaveStrings() {
        val strings = Res.allStringResources.keys
        val plurals = Res.allPluralStringResources.keys
        assertTrue("logbook_place" in strings && "section_place" in strings && "section_menu" in strings)
        assertTrue(
            listOf("logbook_prs", "logbook_segment_prs", "logbook_places", "logbook_segments", "segment_first_times").all { it in plurals },
        )
    }
}
