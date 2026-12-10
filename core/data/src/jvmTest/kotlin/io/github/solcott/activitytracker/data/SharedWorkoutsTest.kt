package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.formy.Client
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/** The athlete's shared workouts from other apps that Bring in all offers (feed/formy-adoption), against the fake PDS. */
class SharedWorkoutsTest {
    private val pds = FakeAthletePds()
    private val repo = pds.repo
    private val start = Instant.parse("2026-12-08T13:12:00Z")

    private fun putFormy(rkey: String, clientId: String?) {
        val record =
            FormyActivityRecord(
                sport = "ride",
                startedAt = start,
                createdAt = start,
                elapsedTime = 1800,
                title = "From $clientId",
                createdWith = clientId?.let(::Client),
            )
        pds.stored.getOrPut(repo) { mutableMapOf() }["${Nsid.FORMY_ACTIVITY}/$rkey"] =
            AtJson.encodeToJsonElement(FormyActivityRecord.serializer(), record).jsonObject
    }

    /** One of the athlete's activities at [rkey] in [place] (the repo, or a tier's space). */
    private fun putActivity(rkey: String, place: String = repo) {
        pds.stored.getOrPut(place) { mutableMapOf() }["${Nsid.FEED_ACTIVITY}/$rkey"] = JsonObject(emptyMap())
    }

    @Test
    fun onlyOtherAppsWorkoutsWithNoActivityAtTheirRkeyAreOffered() = runTest {
        val s = pds.session()
        putFormy("3kours", s.clients.formyClientId) // ours, whichever id this session names
        putFormy("3kpublic", OTHER_APP)
        putActivity("3kpublic")
        putFormy("3kfollowers", OTHER_APP)
        putActivity("3kfollowers", Visibility.FOLLOWERS)
        putFormy("3kmatched", OTHER_APP)
        putActivity("3kelsewhere") // the same workout logged here at its own rkey: still not brought in
        putFormy("3knew", OTHER_APP)

        assertEquals(listOf("3kmatched", "3knew"), s.activities.sharedNotBroughtIn().map { it.rkey })
        assertTrue(s.activities.hasSharedToBringIn())
    }

    @Test
    fun nothingIsOfferedOnceEveryWorkoutIsBroughtIn() = runTest {
        val s = pds.session()
        putFormy("3kpublic", OTHER_APP)
        putActivity("3kpublic")

        assertEquals(emptyList(), s.activities.sharedNotBroughtIn())
        assertFalse(s.activities.hasSharedToBringIn())
    }

    @Test
    fun anotherAppsWorkoutPastPagesOfOurOwnIsStillOffered() = runTest {
        val s = pds.session()
        // With sharing on, the newest pages hold only the for-my records this app wrote for its own activities.
        repeat(150) { putFormy("3kours$it", s.clients.formyClientId) }
        putFormy("3kolder", OTHER_APP)

        assertTrue(s.activities.hasSharedToBringIn())
    }

    @Test
    fun aFailedListingIsReportedRatherThanOfferingNothing() = runTest {
        val s = pds.session()
        putFormy("3knew", OTHER_APP)
        pds.pdsUnreachable = true

        assertFails { s.activities.sharedNotBroughtIn() }
        assertFails { s.activities.hasSharedToBringIn() }
    }

    private companion object {
        const val OTHER_APP = "https://other.example/oauth/client-metadata.json"
    }
}
