package io.github.solcott.activitytracker.app.club

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityRace
import kotlin.test.Test
import kotlin.test.assertEquals

class RaceChoiceTextsTest {
    private val race =
        ActivityRace(
            AtUri("at://did:plc:lonepeak/community.lexicon.calendar.event/3krace"),
            name = "Corner Canyon Classic",
            elapsedSeconds = 7_110,
            shownOnResults = false,
        )

    /** From the activity (segments/race-boards): "Corner Canyon Classic · Finished in 1:58:30". */
    @Test
    fun theRaceCardNamesTheRaceAndTheTime() {
        val finished = AppText.named("race_finished_in", AppText.written("1:58:30"))
        assertEquals(finished, RaceChoiceTexts.finished(7_110))
        assertEquals(AppText.dotted(AppText.written("Corner Canyon Classic"), finished), RaceChoiceTexts.line(race))
        assertEquals(AppText.named("race_show_me"), RaceChoiceTexts.showMe)
        assertEquals(AppText.named("race_badge"), RaceChoiceTexts.heading)
    }
}
