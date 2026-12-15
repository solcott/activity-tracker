package io.github.solcott.activitytracker.data.sport

import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.SegmentSport
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.of
import kotlin.test.Test
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Every activity type the catalog offers belongs to one club sport, and every type that can match segments to a sport of its own. */
class ClubStatSportCatalogTest {
    private val types =
        SportCatalog.sports.flatMap { info -> listOf<String?>(null).plus(info.subSports.map { it.subSport }).map { info.sport to it } }

    @Test
    fun everyTypeHasAClubSport() {
        types.forEach { (sport, sub) -> assertTrue(ClubStatSport.of(sport, sub) in ClubStatSport.all, "$sport/$sub") }
    }

    /**
     * Snowmobile rides match `snowmobile` segments and motorsports `motor` tracks (segments/segment-records, segments/lap-tracks) but stay
     * in [ClubStatSport.OTHER]: a motorized sport's distance has no place on a club's distance boards, so it counts as moving time and an
     * activity.
     */
    @Test
    fun segmentTypesAreNotOther() {
        types
            .filter { (sport, sub) ->
                // Whitewater matches paddle segments (segments/whitewater-sections) but stays Other in club stats, which that change
                // left as they were: moving it would re-bucket athletes' stored totals.
                SegmentSport.of(sport, sub)?.group.let { it != null && it != SegmentSportGroup.MOTOR } &&
                    sport != Sport.SNOWMOBILE &&
                    sport != Sport.WHITEWATER
            }
            .forEach { (sport, sub) -> assertNotEquals(ClubStatSport.OTHER, ClubStatSport.of(sport, sub), "$sport/$sub") }
    }
}
