package io.github.solcott.activitytracker.app.goals

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Every string a club goal's page chooses to name the people on its board exists, for every club sport and for every club sport at once
 * (dev/shared-display-text): `SharedTextNamesTest` can't see a feature's contracts.
 */
class ClubGoalTextNamesTest {
    private val sports: List<String?> = ClubStatSport.all + null

    @Test
    fun everyNameTheBoardChoosesHasItsString() {
        val texts = sports.flatMap { listOf(ClubGoalTexts.counted(it), ClubGoalTexts.topPeople(it), ClubGoalTexts.allPeople(it)) }
        val missing = texts.map(::name).distinct().filterNot { it in Res.allStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    @Test
    fun theBoardNamesItsPeopleByTheGoalsSport() {
        val expected =
            mapOf(
                ClubStatSport.RIDE to "riders",
                ClubStatSport.E_BIKE to "riders",
                ClubStatSport.RUN to "runners",
                ClubStatSport.SWIM to "swimmers",
                ClubStatSport.HIKE to "hikers",
                ClubStatSport.PADDLE to "paddlers",
                ClubStatSport.NORDIC to "skiers",
                ClubStatSport.ALPINE to "skiers",
                ClubStatSport.OTHER to "athletes",
                null to "members",
                "unknownSport" to "members",
            )
        expected.forEach { (sport, people) ->
            assertEquals("club_goal_counted_$people", name(ClubGoalTexts.counted(sport)), "$sport")
            assertEquals("club_goal_top_$people", name(ClubGoalTexts.topPeople(sport)), "$sport")
            assertEquals("club_goal_all_$people", name(ClubGoalTexts.allPeople(sport)), "$sport")
        }
    }

    private fun name(text: AppText): String = (text as AppText.Named).name
}
