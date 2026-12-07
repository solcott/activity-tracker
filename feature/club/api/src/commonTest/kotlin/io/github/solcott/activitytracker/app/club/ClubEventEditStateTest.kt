package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.textfield.textFieldStateOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.datetime.LocalDate

/** The event form's pace choices, in mm/s as a pace group stores them. */
class ClubEventEditStateTest {
    private fun form(sport: String) =
        ClubEventEditState(
            club = "did:plc:lonepeak",
            title = textFieldStateOf(""),
            about = textFieldStateOf(""),
            sportGroup = sport,
            date = LocalDate(2025, 12, 6),
            startMinute = 390,
            timeZone = "America/Denver",
            meetingName = textFieldStateOf(""),
        )

    @Test
    fun aRideOffersSpeedsEveryTwoKilometresAnHourOrEachMileAnHour() {
        val metric = form(SegmentSportGroup.RIDE).paceOptions(UnitSystem.Metric)
        assertEquals(listOf(4444, 5000, 5555), metric.take(3), "16, 18 and 20 km/h")
        assertEquals(11111, metric.last(), "40 km/h")
        val imperial = form(SegmentSportGroup.RIDE).paceOptions(UnitSystem.Imperial)
        assertEquals(listOf(4470, 4917), imperial.take(2), "10 and 11 mph")
    }

    @Test
    fun onFootOffersPacesEveryFifteenSeconds() {
        val metric = form(SegmentSportGroup.RUN).paceOptions(UnitSystem.Metric)
        assertEquals(listOf(5555, 5128), metric.take(2), "3:00 and 3:15 a kilometre")
        val imperial = form(SegmentSportGroup.RUN).paceOptions(UnitSystem.Imperial)
        assertEquals(listOf(5364, 5109), imperial.take(2), "5:00 and 5:15 a mile")
    }
}
