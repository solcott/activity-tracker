package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.ActivityStreams
import io.github.solcott.activitytracker.data.activity.EffortPictureUpgrade
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.data.activity.trim.TrimFixtures
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.WorkoutSet
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/** The one-time upgrade of activities saved before effort pictures (openspec no-map-activity-pictures, 7.1), against the fake PDS. */
class EffortPictureUpgradeTest {
    private val pds = FakeAthletePds()
    private val summaries =
        setOf("setPreview", "setCount", "setVolume", "lengthTimes", "lengthRests", "lengthCount", "heartRateProfile", "powerProfile")

    private fun upgrade(s: FakeAthletePds.Session) =
        EffortPictureUpgrade(
            s.db,
            s.clients,
            ActivityPlaces(s.clients, Clock.System, Logger),
            OutboxWriter(s.db, s.clients, Clock.System),
            s.blueskyPosts,
            Logger,
        )

    private fun workout(reps: Int = 10): ActivityDraft {
        val draft = TrimFixtures.draft(withRoute = false)
        val streams: ActivityStreamData = requireNotNull(draft.streams)
        return draft.copy(
            streams = streams.copy(sets = List(3) { WorkoutSet(start = it * 60, elapsed = 30, reps = reps, weight = 50_000) }),
        )
    }

    /** Publishes [draft] and takes the summaries off again, as a version before them left it. */
    private suspend fun FakeAthletePds.Session.publishedBefore(draft: ActivityDraft): AtUri {
        val uri = activities.publish(draft)
        outbox.drain()
        for (records in pds.stored.values) {
            for (key in listOf("${Nsid.FEED_ACTIVITY}/${uri.rkey}", "${Nsid.FEED_ACTIVITY_DETAILS}/${uri.rkey}")) {
                records[key]?.let { records[key] = JsonObject(it - summaries) }
            }
        }
        pds.writes.clear()
        return uri
    }

    private fun fields(place: String, collection: String, uri: AtUri): Set<String> =
        pds.stored[place]?.get("$collection/${uri.rkey}")?.keys.orEmpty()

    @Test
    fun anOldActivityGetsWhatASaveWritesAndASecondRunNothing() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(workout())
        s.outbox.drain()
        val key = "${Nsid.FEED_ACTIVITY}/${uri.rkey}"
        val saved = pds.stored.getValue(pds.repo).getValue(key)
        assertTrue("setPreview" in saved && "heartRateProfile" in saved)
        pds.stored.getValue(pds.repo)[key] = JsonObject(saved - summaries)

        assertEquals(1, upgrade(s).run())
        assertTrue(s.db.outbox().pending(s.clients.did.value).all { it.bulk }, "sent after the athlete's own writes")
        s.outbox.drain()
        assertEquals(saved, pds.stored.getValue(pds.repo).getValue(key))

        pds.writes.clear()
        assertEquals(0, upgrade(s).run())
        assertTrue(pds.writes.isEmpty())
    }

    @Test
    fun aHeartRateAtOnlyMeStaysThere() = runTest {
        val s = pds.session()
        val uri =
            s.publishedBefore(
                workout().withVisibility(VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.HEART_RATE to Visibility.SELF))),
            )

        assertEquals(1, upgrade(s).run())
        s.outbox.drain()

        assertTrue("heartRateProfile" in fields(Visibility.SELF, Nsid.FEED_ACTIVITY_DETAILS, uri))
        val public = fields(pds.repo, Nsid.FEED_ACTIVITY, uri)
        assertTrue("setPreview" in public)
        assertFalse("heartRateProfile" in public || "avgHeartRate" in public, "the repo is public")
        assertEquals(emptySet(), fields(Visibility.FOLLOWERS, Nsid.FEED_ACTIVITY_DETAILS, uri))
    }

    @Test
    fun aRunCutShortGoesOnWithWhatIsLeftNewestFirst() = runTest {
        val s = pds.session()
        val old = s.publishedBefore(workout().let { it.copy(startedAt = it.startedAt - 9.days) })
        val new = s.publishedBefore(workout())

        assertEquals(2, upgrade(s).run())
        val queued = s.db.outbox().pending(s.clients.did.value)
        assertEquals(listOf(new.rkey, old.rkey), queued.map { it.rkey }.distinct())
        // The app is closed with the older one unsent: the next session leaves the queued ones alone and queues neither twice.
        assertEquals(0, upgrade(s).run())
        s.outbox.drain()
        assertTrue("setPreview" in fields(pds.repo, Nsid.FEED_ACTIVITY, old))
        assertTrue("setPreview" in fields(pds.repo, Nsid.FEED_ACTIVITY, new))
    }

    @Test
    fun oneUnreadableActivityLeavesTheRestUpgraded() = runTest {
        val s = pds.session()
        val broken = s.publishedBefore(workout().let { it.copy(startedAt = it.startedAt - 1.days) })
        val fine = s.publishedBefore(workout(reps = 8))
        val streams = pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY_STREAMS}/${broken.rkey}")
        val cid = streams["data"].toString().substringAfter($$""""$link":"""").substringBefore('"')
        val shared = pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY_STREAMS}/${fine.rkey}")["data"].toString()
        assertFalse(cid in shared, "each has data of its own")
        pds.blobs.remove(cid)

        assertEquals(1, upgrade(s).run())
        s.outbox.drain()
        assertTrue("setPreview" in fields(pds.repo, Nsid.FEED_ACTIVITY, fine))
        assertFalse("setPreview" in fields(pds.repo, Nsid.FEED_ACTIVITY, broken))
    }

    @Test
    fun aQueuedWriteIsNeverUndone() = runTest {
        val s = pds.session()
        val uri = s.publishedBefore(workout())
        val current = pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY}/${uri.rkey}")
        OutboxWriter(s.db, s.clients, Clock.System)
            .put(Nsid.FEED_ACTIVITY, uri.rkey!!, JsonObject.serializer(), JsonObject(current + ("title" to JsonPrimitive("Renamed"))))

        assertEquals(0, upgrade(s).run(), "it waits for the edit to be sent")
        s.outbox.drain()
        assertEquals(1, upgrade(s).run())
        s.outbox.drain()

        val after = pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY}/${uri.rkey}")
        assertEquals(JsonPrimitive("Renamed"), after["title"])
        assertTrue("setPreview" in after)
    }

    @Test
    fun anOldActivityWhoseChartsAreNarrowerKeepsWhatItsFollowersSee() = runTest {
        val s = pds.session()
        val draft = workout()
        val uri = s.publishedBefore(draft.copy(streams = null))
        val onlyMe = DetailCategory.all.associateWith { Visibility.SELF }
        s.streams.put(uri, ActivityStreams(requireNotNull(draft.streams), Visibility.PUBLIC, onlyMe, core = Visibility.SELF))
        s.outbox.drain()
        val before = pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY}/${uri.rkey}")
        assertTrue("avgHeartRate" in before)

        upgrade(s).run()
        s.outbox.drain()
        assertEquals(before, pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY}/${uri.rkey}"))
        // Its power has no figure anyone sees, so that summary goes beside the power itself.
        val added = fields(Visibility.SELF, Nsid.FEED_ACTIVITY_DETAILS, uri) intersect summaries
        assertEquals(setOf("powerProfile"), added)
    }

    @Test
    fun anActivityWithNothingToAddIsLeftAlone() = runTest {
        val s = pds.session()
        s.publishedBefore(TrimFixtures.draft(withRoute = false).copy(streams = null))
        assertEquals(0, upgrade(s).run())
        assertTrue(s.db.outbox().pending(s.clients.did.value).isEmpty())
    }

    private fun run(): ActivityDraft = TrimFixtures.draft(withRoute = false).copy(type = ActivityType(Sport.RUN))

    /** Publishes [draft] and takes only its best efforts off again, its picture summaries left on. */
    private suspend fun FakeAthletePds.Session.publishedWithoutEfforts(draft: ActivityDraft): AtUri {
        val uri = activities.publish(draft)
        outbox.drain()
        assertTrue(pds.stored.values.any { records -> records.any { "bestEfforts" in it.value } })
        for (records in pds.stored.values) {
            records.keys
                .filter { it.endsWith("/${uri.rkey}") }
                .forEach { key ->
                    records[key] = JsonObject(records.getValue(key) - "bestEfforts")
                }
        }
        return uri
    }

    @Test
    fun aRunWithItsPicturesButNoBestEffortsGetsThem() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(run())
        s.outbox.drain()
        val key = "${Nsid.FEED_ACTIVITY}/${uri.rkey}"
        val saved = pds.stored.getValue(pds.repo).getValue(key)
        assertTrue("bestEfforts" in saved && "heartRateProfile" in saved)
        pds.stored.getValue(pds.repo)[key] = JsonObject(saved - "bestEfforts")

        assertEquals(1, upgrade(s).run())
        s.outbox.drain()
        assertEquals(saved, pds.stored.getValue(pds.repo).getValue(key))
        assertEquals(0, upgrade(s).run())
    }

    @Test
    fun aRunWhosePaceIsOnlyMeKeepsItsBestEffortsThere() = runTest {
        val s = pds.session()
        val hidden = VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.SPEED to Visibility.SELF))
        val uri = s.publishedWithoutEfforts(run().withVisibility(hidden))

        assertEquals(1, upgrade(s).run())
        s.outbox.drain()
        assertTrue("bestEfforts" in fields(Visibility.SELF, Nsid.FEED_ACTIVITY_DETAILS, uri))
        assertFalse("bestEfforts" in fields(pds.repo, Nsid.FEED_ACTIVITY, uri), "the repo is public")
        assertEquals(0, upgrade(s).run())
    }

    @Test
    fun aRideOrATooShortRunGetsNoBestEfforts() = runTest {
        val s = pds.session()
        val ride = s.publishedWithoutEfforts(TrimFixtures.draft(withRoute = false))
        val short = s.publishedWithoutEfforts(run().copy(distanceMeters = 300.0))
        assertEquals(0, upgrade(s).run())
        for (uri in listOf(ride, short)) assertFalse("bestEfforts" in fields(pds.repo, Nsid.FEED_ACTIVITY, uri))
    }

    @Test
    fun runsLeftUnsentGetTheirBestEffortsOnce() = runTest {
        val s = pds.session()
        val runs = List(2) { day -> s.publishedWithoutEfforts(run().let { it.copy(startedAt = it.startedAt - day.days) }) }

        assertEquals(2, upgrade(s).run())
        assertEquals(0, upgrade(s).run(), "both still queued")
        s.outbox.drain()
        for (uri in runs) assertTrue("bestEfforts" in fields(pds.repo, Nsid.FEED_ACTIVITY, uri))
        assertEquals(0, upgrade(s).run())
    }
}
