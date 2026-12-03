package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.data.FakeAthletePds
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ClubOwnPlace
import io.github.solcott.activitytracker.lexicon.app.ClubRankBy
import io.github.solcott.activitytracker.lexicon.app.ClubStatSport
import io.github.solcott.activitytracker.lexicon.app.ClubStatsPeriod
import io.github.solcott.dataresult.Outcome
import io.github.solcott.uistate.Page
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** A club's stats and leaderboard read from the AppView (clubs/club-stats). */
class ClubStatsRepositoryTest {
    private val pds = FakeAthletePds()
    private val club = Did("did:plc:lonepeak")

    private suspend fun repository() = ClubStatsRepository(pds.session().clients)

    @Test
    fun statsCarryTheAppViewsChoiceOfSport() = runTest {
        pds.appViewAnswers[Nsid.CLUB_GET_CLUB_STATS] =
            """{"sport":"run","period":"thisWeek","total":{"distance":42000,"movingTime":12600,"elevationGain":380,"count":5,""" +
                """"members":3},"sports":["run","ride"]}"""

        val stats =
            assertIs<Outcome.Data<ClubStats>>(
                    repository().clubStats(club, null, ClubStatsPeriod.THIS_WEEK).first { it !is Outcome.Loading },
                )
                .data
        assertEquals(ClubStatSport.RUN, stats.sport)
        assertEquals(42_000, stats.total.distance)
        assertEquals(listOf("run", "ride"), stats.sports)
        assertTrue(stats.everCounted, "activity in the period means the club has counted some")
        assertTrue(pds.appViewAsked.single().contains("period=thisWeek"))
    }

    @Test
    fun aBoardPageCarriesTheOwnPlace() = runTest {
        pds.appViewAnswers[Nsid.CLUB_GET_CLUB_LEADERBOARD] =
            """{"entries":[{"rank":1,"actor":{"did":"did:plc:bob","handle":"bob.test"},"distance":20000,"movingTime":6000,""" +
                """"elevationGain":200,"count":2}],"cursor":"1","own":{"listed":false}}"""

        val page =
            assertIs<Outcome.Data<Page<*, *>>>(
                    repository().clubLeaderboardPage(club, ClubStatSport.RUN, ClubStatsPeriod.THIS_WEEK, ClubRankBy.DISTANCE),
                )
                .data
        assertEquals(1, page.items.size)
        assertEquals("1", page.next)
        val own = assertIs<ClubOwnPlace>(page.meta)
        assertEquals(false, own.listed)
        assertNull(own.entry)
        assertTrue(pds.appViewAsked.single().contains("rankBy=distance"))
    }
}
