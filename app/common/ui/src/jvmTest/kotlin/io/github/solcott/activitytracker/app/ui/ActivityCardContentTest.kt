package io.github.solcott.activitytracker.app.ui

import io.github.solcott.activitytracker.app.activitylist.ActivityCardContent
import io.github.solcott.activitytracker.app.activitylist.ActivityCardHead
import io.github.solcott.activitytracker.app.activitylist.ActivityCardSamples
import io.github.solcott.activitytracker.app.activitylist.CardCount
import io.github.solcott.activitytracker.app.fixtures.Fixed
import io.github.solcott.activitytracker.app.fixtures.fakeSharedActivity
import io.github.solcott.activitytracker.app.media.MediaMosaic
import io.github.solcott.activitytracker.app.moderation.NoticeText
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.CardStatsText
import io.github.solcott.activitytracker.app.text.DateText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.moderation.BlurReason
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.CardPreview
import io.github.solcott.activitytracker.lexicon.app.GoalMet
import io.github.solcott.activitytracker.lexicon.app.TickSummary
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime

/** What an activity card shows, chosen once for both UIs (dev/shared-display-text), over the card samples. */
class ActivityCardContentTest {
    private fun card(activity: ActivityView) = ActivityCardContent.of(activity, ActivityCardSamples.viewer)

    private fun named(name: String, vararg args: AppText) = AppText.named(name, *args)

    @Test
    fun aSharedActivityNamesItsAppAndOffersNoLikesOrComments() {
        val card = card(fakeSharedActivity())
        assertTrue(card.shared)
        assertFalse(card.offersLike)
        assertFalse(card.offersComments)
        assertEquals(named("shared_from_app", AppText.written("Treeline")), card.sharedFrom())
        assertEquals("https://treeline.example/activities/3kshared1", card.sharedLink)
    }

    @Test
    fun aSharedActivityTheAppCouldNotNameIsFromAnotherApp() {
        val card = card(fakeSharedActivity(app = null))
        assertEquals(named("shared_from_another_app"), card.sharedFrom())
        assertNull(card.sharedLink)
    }

    @Test
    fun aDayOnlySharedActivityShowsItsDateAlone() {
        val shared = fakeSharedActivity(dateOnly = true)
        val start = card(shared).start(Fixed.NOW, TimeZone.of("America/Denver"))
        assertEquals(DateText.of(shared.record.startedAt.toLocalDateTime(TimeZone.UTC).date), start)
    }

    @Test
    fun oneMetGoalIsNamedAndMoreAreCounted() {
        val weekly = GoalMet(kind = "volume", measure = "distance", every = "week")
        assertNull(card(ActivityCardSamples.ride).goalsMet())
        assertEquals(AppText.named("goal_met_week_distance"), card(ActivityCardSamples.ride.copy(goalsMet = listOf(weekly))).goalsMet())
        val two = ActivityCardSamples.ride.copy(goalsMet = listOf(weekly, GoalMet(kind = "sessions", every = "month")))
        assertEquals(AppText.count("goal_met_count", 2), card(two).goalsMet())
    }

    @Test
    fun oursIsNotShared() {
        val card = card(ActivityCardSamples.ride)
        assertFalse(card.shared)
        assertTrue(card.offersComments)
        assertNull(card.sharedFrom())
    }

    @Test
    fun aFollowersRide() {
        val card = card(ActivityCardSamples.ride)
        assertFalse(card.isOwn)
        assertTrue(card.offersLike)
        assertFalse(card.liked)
        assertEquals(AppText.written("Bob"), card.author())
        assertNull(card.badge())
        assertEquals(AppText.written("Morning Ride"), card.title())
        assertEquals(named("sport_ride"), (card.typeDescription() as AppText.Named).copy(fallback = null))
        assertEquals(
            listOf("stat_distance", "stat_time", "stat_speed"),
            card.stats(UnitSystem.Metric).map { (it.label as AppText.Named).name },
        )
        assertTrue(card.hasRoute)
        assertEquals(
            CardCount(AppText.written("3"), AppText.Plural("like_count", 3, persistentListOf(AppText.written("3")))),
            card.likes(),
        )
        assertEquals(
            CardCount(AppText.written("1"), AppText.Plural("comments_count", 1, persistentListOf(AppText.written("1")))),
            card.comments(),
        )
        assertEquals(ActivityCardHead.Mosaic, card.head)
        assertFalse(card.previewBelow)
        assertFalse(card.noticesFirst)
        assertTrue(card.notices().isEmpty())
        assertTrue(card.locks().isEmpty())
    }

    private fun labels(activity: ActivityView) = card(activity).stats(UnitSystem.Metric).map { (it.label as AppText.Named).name }

    @Test
    fun aClimbsHardestSendTakesDistancesPlaceWithItsRoutes() {
        val stats = card(ActivityCardSamples.climb).stats(UnitSystem.Metric)
        assertEquals(listOf("card_figure_hardest", "card_figure_routes", "stat_time"), stats.map { (it.label as AppText.Named).name })
        assertEquals(AppText.written("5.11c"), stats[0].value)
        assertEquals(AppText.whole(3), stats[1].value)
    }

    @Test
    fun aClimbWhoseTicksAreHiddenShowsTheSportsFigures() {
        val hidden = ActivityCardSamples.climb.copy(tickSummary = null)
        assertEquals(CardStatsText.of(card(hidden).record, UnitSystem.Metric), card(hidden).stats(UnitSystem.Metric))
    }

    @Test
    fun ticksWithNoSendShowTheSportsFigures() {
        val noSend = ActivityCardSamples.climb.copy(tickSummary = TickSummary(count = 2, sends = 0, firstSends = 0))
        assertEquals(listOf("stat_time"), labels(noSend))
    }

    @Test
    fun aFullRowLeavesRoutesOut() {
        // A sport with distance, time and a rate: Hardest takes distance's place and there's no room for Routes.
        val ride = ActivityCardSamples.ride.copy(tickSummary = ActivityCardSamples.climb.tickSummary)
        assertEquals(listOf("card_figure_hardest", "stat_time", "stat_speed"), labels(ride))
    }

    @Test
    fun aCountOfZeroShowsNoNumber() {
        // DESIGN.md "Action row": an action with nothing yet is its icon alone.
        assertNull(CardCount.of(0, "like_count"))
        assertEquals(CardCount(AppText.written("3"), AppText.count("like_count", 3)), CardCount.of(3, "like_count"))
    }

    @Test
    fun aRideWithPhotosOpensWithItsMosaic() {
        val card = card(ActivityCardSamples.mosaic)
        assertEquals(ActivityCardHead.Mosaic, card.head)
        assertEquals(MediaMosaic(map = true, photos = 2, more = 1), card.mosaic)
        assertFalse(card.previewBelow)
        assertEquals(AppText.written("5"), card.likes()?.value)
        assertEquals(AppText.written("2"), card.comments()?.value)
    }

    @Test
    fun aDiveWithNoRouteOpensWithItsDepthChart() {
        val card = card(ActivityCardSamples.depth)
        assertNull(card.mosaic)
        assertEquals(ActivityCardHead.Chart, card.head)
        assertEquals(CardPreview.DEPTH, card.preview)
        assertFalse(card.previewBelow, "the chart moved up to head the card")
        assertFalse(card.separatesPreview)
        val picture = assertNotNull(card.picture(UnitSystem.Metric))
        assertNotNull(picture.chart)
        assertEquals("card_preview_depth", (picture.title as AppText.Named).name)
    }

    @Test
    fun aRunWithARouteAndSplitsShowsTheSplitsUnderItsFigures() {
        val card = card(ActivityCardSamples.routeSplits)
        assertEquals(ActivityCardHead.Mosaic, card.head)
        assertEquals(CardPreview.SPLITS, card.preview)
        assertTrue(card.previewBelow)
        assertTrue(card.separatesPreview)
    }

    @Test
    fun aStrengthSessionOpensWithItsAuthorLine() {
        val card = card(ActivityCardSamples.strength)
        assertEquals(ActivityCardHead.None, card.head)
        assertFalse(card.previewBelow)
        assertTrue(card(ActivityCardSamples.timeOnly).figureStandsAlone(UnitSystem.Metric))
    }

    @Test
    fun aStrengthSessionWithSetsOpensWithThem() {
        val card = card(ActivityCardSamples.sets)
        assertEquals(ActivityCardHead.Chart, card.head)
        assertNotNull(card.picture(UnitSystem.Metric)?.sets)
        assertFalse(card.previewBelow)
        assertEquals(listOf("stat_time", "stat_heart_rate", "stat_calories"), labels(ActivityCardSamples.sets))
        assertFalse(card.figureStandsAlone(UnitSystem.Metric))
    }

    @Test
    fun photosTakeTheLargeTileBesideThePictureWhichShowsOnce() {
        val card = card(ActivityCardSamples.setsPhotos)
        assertEquals(ActivityCardHead.Mosaic, card.head)
        assertEquals(MediaMosaic(map = false, photos = 2, more = 2, effort = true), card.mosaic)
        assertFalse(card.previewBelow)
    }

    @Test
    fun aHiddenHeartRateLeavesNoPictureAndNoGap() {
        val card = card(ActivityCardSamples.hiddenHeartRate)
        assertEquals(ActivityCardHead.None, card.head)
        assertNull(card.picture(UnitSystem.Metric))
        assertEquals(listOf("stat_time", "stat_calories"), labels(ActivityCardSamples.hiddenHeartRate))
    }

    @Test
    fun aRunWithAMapAndHeartRateShowsOnlyItsMap() {
        val run = ActivityCardSamples.ride.let { it.copy(record = it.record.copy(heartRateProfile = List(60) { 120 })) }
        assertFalse(card(run).previewBelow)
        assertNull(card(run).picture(UnitSystem.Metric))
    }

    @Test
    fun aResortDaysRunsShowUnderItsMap() {
        val card = card(ActivityCardSamples.runs)
        assertEquals(ActivityCardHead.Mosaic, card.head)
        assertTrue(card.previewBelow, "runs are a list, never the head")
    }

    @Test
    fun aWarningShowsAboveThePicture() {
        val card = card(ActivityCardSamples.warned)
        assertEquals(ActivityCardHead.Mosaic, card.head)
        assertTrue(card.noticesFirst)
    }

    @Test
    fun aBlurredActivityKeepsItsMosaicHead() {
        val card = card(ActivityCardSamples.blurred)
        assertEquals(ActivityCardHead.Mosaic, card.head)
        assertFalse(card.noticesFirst)
    }

    @Test
    fun aTakenDownActivityKeepsItsNoticeAfterTheAuthor() {
        val card = card(ActivityCardSamples.takenDown)
        assertEquals(ActivityCardHead.Mosaic, card.head)
        assertFalse(card.noticesFirst, "only a warning goes above the picture")
    }

    @Test
    fun aFollowersActivityShowsItsBadgeAndCounts() {
        // Its likes and comments count whatever its visibility (feed/activity-visibility, feed/comments).
        val card = card(ActivityCardSamples.followers)
        assertEquals(named("activity_visibility_badge_followers"), card.badge())
        assertTrue(card.offersLike)
        assertEquals(AppText.written("3"), card.likes()?.value)
        assertEquals(AppText.written("1"), card.comments()?.value)
        assertEquals(named("card_open_comments"), card.openComments())
        assertTrue("card_open_comments" in Res.allStringResources)
    }

    @Test fun likedShowsGiven() = assertTrue(card(ActivityCardSamples.liked).liked)

    @Test
    fun anUntitledRunIsTitledByItsTypeAndItsIconIsntDescribed() {
        val card = card(ActivityCardSamples.untitled)
        assertEquals("sport_run", (card.title() as AppText.Named).name)
        assertNull(card.typeDescription())
        assertFalse(card.hasRoute)
        assertNull(card.routeShape(300.0, 160.0, 12.0))
    }

    @Test
    fun withThreeOthers() =
        assertEquals(
            AppText.Plural("card_with_others", 2, persistentListOf(AppText.written("Carol"), AppText.written("2"))),
            card(ActivityCardSamples.group).together(),
        )

    @Test
    fun blurredPhotos() {
        val card = card(ActivityCardSamples.blurred)
        assertEquals(BlurReason.GraphicMedia, card.blur)
        assertEquals(named("label_graphic_media"), card.blurLabel())
        assertNull(card.avatarBlur)
        assertEquals(2, card.media.size)
        // Someone else's blurred activity shows no note: the blur says it.
        assertTrue(card.notices().isEmpty())
    }

    @Test
    fun ownWithALock() {
        val card = card(ActivityCardSamples.own)
        assertTrue(card.isOwn)
        assertFalse(card.offersLike)
        assertEquals(named("activity_visibility_badge_followers"), card.badge())
        val lock = card.locks().single()
        assertEquals(
            AppText.dotted(named("detail_category_heartRate"), named("activity_visibility_badge_self")),
            lock.text.withoutFallbacks(),
        )
    }

    @Test fun warned() = assertEquals(listOf(NoticeText(named("label_spam"), isError = false)), card(ActivityCardSamples.warned).notices())

    @Test
    fun takenDown() {
        val card = card(ActivityCardSamples.takenDown)
        assertTrue(card.takenDown)
        assertEquals(listOf(NoticeText(named("label_taken_down"), isError = true)), card.notices())
    }

    @Test
    fun aDive() {
        val card = card(ActivityCardSamples.dive)
        assertEquals("Blue Hole", card.diveSite())
        assertEquals(
            listOf("stat_max_depth", "stat_dive_time", "stat_water_temp"),
            card.stats(UnitSystem.Metric).map { (it.label as AppText.Named).name },
        )
        assertEquals(AppText.written("45:00"), card.stats(UnitSystem.Metric)[1].value)
    }

    @Test
    fun aStrengthWorkoutShowsOnlyItsTime() =
        assertEquals(
            listOf("stat_time"),
            card(ActivityCardSamples.strength).stats(UnitSystem.Metric).map { (it.label as AppText.Named).name },
        )

    @Test
    fun aDateOnlyStartIsItsDay() {
        val start = card(ActivityCardSamples.dateOnly).start(Fixed.NOW, TimeZone.UTC)
        assertEquals(named("start_yesterday"), start)
    }

    @Test
    fun aStartReadsOnTheActivitysClock() {
        val start = card(ActivityCardSamples.ride).start(Fixed.NOW, TimeZone.UTC) as AppText.Named
        assertEquals("page_start_value", start.name)
        assertEquals(AppText.Time(Fixed.STARTED_AT.epochSeconds, -360), start.args[1])
    }

    @Test
    fun theAuthorLineSaysTheStartAndNotTheDevice() {
        val ride = card(ActivityCardSamples.ride)
        val start = ride.start(Fixed.NOW, TimeZone.UTC)
        assertEquals(named("card_after_author", start), ride.authorDetail(Fixed.NOW, TimeZone.UTC), "the device is the page's")
        assertEquals(
            named("card_after_author", AppText.Time(Fixed.STARTED_AT.epochSeconds, -360)),
            ride.authorDetailUnderItsDay(Fixed.NOW, TimeZone.UTC),
            "the feed's heading says the day",
        )
        val mosaic = card(ActivityCardSamples.mosaic)
        val together = assertNotNull(mosaic.together())
        assertEquals(
            named("card_after_author", AppText.dotted(mosaic.start(Fixed.NOW, TimeZone.UTC), together)),
            mosaic.authorDetail(Fixed.NOW, TimeZone.UTC),
        )
        assertTrue("card_after_author" in Res.allStringResources)
    }

    @Test
    fun aBrokenRouteHasTwoPiecesInsideItsTile() {
        val shape = assertNotNull(card(ActivityCardSamples.broken).routeShape(300.0, 160.0, 12.0))
        assertEquals(2, shape.pieces.size)
        assertEquals(1, shape.breaks.size)
        val all = shape.pieces.flatMap { it.points } + assertNotNull(shape.start) + assertNotNull(shape.end)
        assertTrue(all.all { it.x in 11.9..288.1 && it.y in 11.9..148.1 }, "Outside the tile: $all")
    }

    private fun AppText.withoutFallbacks(): AppText =
        when (this) {
            is AppText.Named -> AppText.Named(name, args.map { it.withoutFallbacks() }.let { persistentListOf(*it.toTypedArray()) })
            else -> this
        }
}
