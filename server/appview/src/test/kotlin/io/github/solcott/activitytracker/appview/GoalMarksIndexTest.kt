package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.db.ActivityBestEfforts
import io.github.solcott.activitytracker.appview.db.Actors
import io.github.solcott.activitytracker.appview.db.AthleteFtp
import io.github.solcott.activitytracker.appview.db.Goals
import io.github.solcott.activitytracker.appview.db.tx
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.runBlocking
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.selectAll

/** What mark goals count, indexed (goals/goal-marks): best efforts by origin, FTP entries by tier, and marks held to their subject. */
class GoalMarksIndexTest : GearTestBase() {
    private val run = "3krun"

    private fun bestEfforts(json: String) = """"bestEfforts":$json,"""

    private fun aRun(tier: String, efforts: String? = null) =
        put(
            Nsid.FEED_ACTIVITY,
            tier,
            run,
            """{"sport":"run","startedAt":"2026-12-07T07:00:00Z","elapsedTime":1800,"distance":6000,""" +
                efforts?.let(::bestEfforts).orEmpty() +
                """"createdAt":"2026-12-07T08:00:00Z"}""",
        )

    private fun runDetails(tier: String, efforts: String) =
        put(
            Nsid.FEED_ACTIVITY_DETAILS,
            tier,
            run,
            """{"activity":"${activityUri(run)}",${bestEfforts(efforts)}"createdAt":"2026-12-07T08:00:00Z"}""",
        )

    /** Each stored best effort: (visibility, distance) to seconds. */
    private fun efforts(): Map<Pair<String, Int>, Int> = runBlocking {
        db.tx {
            ActivityBestEfforts.selectAll().associate {
                (it[ActivityBestEfforts.visibility] to it[ActivityBestEfforts.distance]) to it[ActivityBestEfforts.seconds]
            }
        }
    }

    /** Each stored FTP entry: (visibility, watts). */
    private fun ftp(): List<Pair<String, Int>> = runBlocking {
        db.tx {
            AthleteFtp.selectAll().orderBy(AthleteFtp.setAt).map { it[AthleteFtp.visibility] to it[AthleteFtp.watts] }
        }
    }

    private val history =
        """"history":[""" +
            """{"threshold":"functionalThresholdPower","value":240,"setAt":"2026-09-01T00:00:00Z"},""" +
            """{"threshold":"functionalThresholdPower","value":230,"sport":"run","setAt":"2026-09-15T00:00:00Z"},""" +
            """{"threshold":"maxHeartRate","value":190,"setAt":"2026-09-20T00:00:00Z"},""" +
            """{"threshold":"functionalThresholdPower","value":255,"sport":"ride","setAt":"2026-10-01T00:00:00Z"}""" +
            "]"

    private val training =
        """"training":{"functionalThresholdPower":262,"maxHeartRate":190,""" +
            """"setAt":{"functionalThresholdPower":"2026-11-01T00:00:00Z"},$history}"""

    @Test
    fun aRunsBestEffortsAreKeptWithItsRecord() {
        aRun(Visibility.PUBLIC, """[{"distance":1000,"seconds":250},{"distance":5000,"seconds":1400}]""")
        assertEquals(mapOf((Visibility.PUBLIC to 1000) to 250, (Visibility.PUBLIC to 5000) to 1400), efforts())
        remove(Nsid.FEED_ACTIVITY, Visibility.PUBLIC, run)
        assertTrue(efforts().isEmpty())
    }

    @Test
    fun anOnlyMePaceKeepsThemAtSelfOnly() {
        aRun(Visibility.PUBLIC)
        runDetails(Visibility.SELF, """[{"distance":1000,"seconds":250}]""")
        assertEquals(mapOf((Visibility.SELF to 1000) to 250), efforts())
        remove(Nsid.FEED_ACTIVITY_DETAILS, Visibility.SELF, run)
        assertTrue(efforts().isEmpty())
    }

    @Test
    fun onlyStandardDistancesAreKept() {
        aRun(Visibility.PUBLIC, """[{"distance":3000,"seconds":800},{"distance":400,"seconds":0},{"distance":1609,"seconds":420}]""")
        assertEquals(mapOf((Visibility.PUBLIC to 1609) to 420), efforts())
    }

    @Test
    fun droppingTheSpaceDropsItsEfforts() {
        aRun(Visibility.PUBLIC)
        runDetails(Visibility.FOLLOWERS, """[{"distance":1000,"seconds":250}]""")
        runBlocking { indexer.dropSpace(space(Visibility.FOLLOWERS)) }
        assertTrue(efforts().isEmpty())
    }

    @Test
    fun ftpKeptForFollowersAndNothingElse() {
        put(Nsid.ACTOR_PRIVATE_DETAILS, Visibility.FOLLOWERS, "self", """{"details":{"weight":72000,$training}}""")
        // The default and cycling history entries, and the current value at its date; never the run's, or another threshold.
        assertEquals(listOf(Visibility.FOLLOWERS to 240, Visibility.FOLLOWERS to 255, Visibility.FOLLOWERS to 262), ftp())
        // Nothing else of the private details reaches the profile's columns.
        val actor = runBlocking { db.tx { Actors.selectAll().where { Actors.did eq alice }.singleOrNull() } }
        assertNull(actor?.get(Actors.weightGrams))
        assertNull(actor?.get(Actors.training))
    }

    @Test
    fun deletingTheDetailsOrDroppingTheSpaceRemovesFtp() {
        put(Nsid.ACTOR_PRIVATE_DETAILS, Visibility.FOLLOWERS, "self", """{"details":{$training}}""")
        put(Nsid.ACTOR_PRIVATE_DETAILS, Visibility.SELF, "self", """{"details":{$training}}""")
        remove(Nsid.ACTOR_PRIVATE_DETAILS, Visibility.FOLLOWERS, "self")
        assertEquals(setOf(Visibility.SELF), ftp().map { it.first }.toSet())
        runBlocking { indexer.dropSpace(SpaceUri.of(Did(alice), Nsid.SPACE_ATHLETE, Visibility.SELF)) }
        assertTrue(ftp().isEmpty())
    }

    @Test
    fun aPublicProfilesTrainingIsKeptAtPublic() {
        commit(alice, Nsid.ACTOR_PROFILE, "self", """{"details":{$training},"createdAt":"2026-01-01T00:00:00Z"}""")
        assertEquals(listOf(240, 255, 262), ftp().filter { it.first == Visibility.PUBLIC }.map { it.second })
        commit(alice, Nsid.ACTOR_PROFILE, "self", null)
        assertTrue(ftp().isEmpty())
    }

    private fun mark(rkey: String, mark: String) =
        put(
            Nsid.GOAL_GOAL,
            Visibility.SELF,
            rkey,
            """{"kind":"mark","mark":$mark,"start":"2026-12-01","end":"2027-03-01",""" +
                """"targets":[{"from":"2026-12-01","value":240}],"createdAt":"2026-12-01T12:00:00Z"}""",
        )

    private fun goals(): Set<String> = runBlocking { db.tx { Goals.selectAll().map { it[Goals.uri].substringAfterLast('/') }.toSet() } }

    @Test
    fun aMarkMustHaveWhatItsSubjectNeeds() {
        val segment = "at://did:plc:importer/${Nsid.FEED_SEGMENT}/3kseg"
        mark("3kok", """{"subject":"segmentTime","segment":{"uri":"$segment","cid":"bafyseg"}}""")
        mark("3knoseg", """{"subject":"segmentTime"}""")
        mark("3k3km", """{"subject":"distanceTime","distance":3000}""")
        mark("3k5km", """{"subject":"distanceTime","distance":5000}""")
        mark("3knew", """{"subject":"vo2max"}""")
        mark("3kbadseg", """{"subject":"segmentTime","segment":{"uri":"at://$alice/${Nsid.FEED_ACTIVITY}/3kx","cid":"bafyx"}}""")
        assertEquals(setOf("3kok", "3k5km", "3knew"), goals())
    }
}
