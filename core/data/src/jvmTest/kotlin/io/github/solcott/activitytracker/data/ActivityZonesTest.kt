package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.FakeAthletePds.Session
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.data.activity.ZonesPlacement
import io.github.solcott.activitytracker.data.profile.saveTraining
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.PowerZoneModel
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails
import io.github.solcott.activitytracker.lexicon.app.TrainingLoad
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.ZoneSnapshot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * Where an activity's zones are stored (`feed/activity-zones`): at the narrowest of its heart rate and power visibilities and the athlete's
 * training's, following moves of those, narrowed before the training is, and repaired once a session. The fake PDS holds Alice's repo and
 * tier spaces.
 */
class ActivityZonesTest {
    private val pds = FakeAthletePds()
    private val did = pds.did
    private val repo = pds.repo
    private val stored = pds.stored

    private val power = ZoneSnapshot(PowerZoneModel.COGGAN_6, lows = listOf(0, 138, 188, 225, 263, 300))
    private val training = TrainingDetails(functionalThresholdPower = 250)

    private fun zonesAt(rkey: String) = pds.placesOf(Nsid.FEED_ACTIVITY_ZONES, rkey)

    /** Alice's training, saved at [visibility] as the profile screen would store it. */
    private fun trainingAt(visibility: String) {
        val details = """{"training":{"functionalThresholdPower":250}}"""
        if (visibility == Visibility.PUBLIC) {
            stored.getOrPut(repo) { mutableMapOf() }["${Nsid.ACTOR_PROFILE}/self"] =
                json("""{"${'$'}type":"${Nsid.ACTOR_PROFILE}","details":$details,"createdAt":"2026-10-01T00:00:00Z"}""")
        } else {
            stored.getOrPut(visibility) { mutableMapOf() }["${Nsid.ACTOR_PRIVATE_DETAILS}/self"] =
                json("""{"${'$'}type":"${Nsid.ACTOR_PRIVATE_DETAILS}","details":$details}""")
        }
    }

    private fun json(text: String) = AtJson.parseToJsonElement(text).jsonObject

    /** A zones record (and its charts at [charts]) already stored for [rkey] at each of [places]. */
    private fun storedZones(rkey: String, vararg places: String, charts: String? = null) {
        val activity = AtUri.of(did, Nsid.FEED_ACTIVITY, rkey)
        for (place in places) {
            stored.getOrPut(place) { mutableMapOf() }["${Nsid.FEED_ACTIVITY_ZONES}/$rkey"] =
                json(
                    """{"${'$'}type":"${Nsid.FEED_ACTIVITY_ZONES}","activity":"$activity","createdAt":"2026-10-01T00:00:00Z",""" +
                        """"powerZones":{"model":"coggan6","lows":[0,138]}}""",
                )
        }
        if (charts != null) {
            stored.getOrPut(charts) { mutableMapOf() }["${Nsid.FEED_ACTIVITY_STREAMS}/$rkey"] =
                json("""{"${'$'}type":"${Nsid.FEED_ACTIVITY_STREAMS}","activity":"$activity","channels":["power"]}""")
        }
    }

    /** A ride with heart rate at [heartRate] and power at [charts], capped at its activity's visibility. */
    private fun draft(charts: String, heartRate: String = charts) =
        ActivityDraft(
            type = ActivityType(Sport.RIDE),
            title = "Ride",
            description = null,
            startedAt = Instant.parse("2026-10-14T07:00:00Z"),
            elapsed = 30.minutes,
            calories = 500,
            streams = ActivityStreamData(time = listOf(0, 1), power = listOf(200, 210)),
            categories = mapOf(DetailCategory.POWER to charts, DetailCategory.HEART_RATE to heartRate),
            powerZones = power,
        )

    /** The view of Alice's activity [uri] at [visibility], as her feed would have it. */
    private fun view(uri: AtUri, visibility: String = Visibility.PUBLIC) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record =
                ActivityRecord(
                    Sport.RIDE,
                    startedAt = Instant.parse("2026-10-14T07:00:00Z"),
                    elapsedTime = 1800,
                    createdAt = Clock.System.now(),
                ),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
            visibility = visibility,
        )

    private fun profiles(s: Session) = s.profiles()

    @Test
    fun targetIsTheNarrowerOfChartsAndTraining() {
        assertEquals(Visibility.PUBLIC, ZonesPlacement.target(Visibility.PUBLIC, Visibility.PUBLIC))
        assertEquals(Visibility.MUTUALS, ZonesPlacement.target(Visibility.PUBLIC, Visibility.MUTUALS))
        assertEquals(Visibility.FOLLOWERS, ZonesPlacement.target(Visibility.FOLLOWERS, Visibility.PUBLIC))
        assertEquals(Visibility.SELF, ZonesPlacement.target(Visibility.PUBLIC, Visibility.SELF))
        // Without training details, never wider than where they are, or Only me.
        assertEquals(Visibility.MUTUALS, ZonesPlacement.target(Visibility.PUBLIC, null, current = Visibility.MUTUALS))
        assertEquals(Visibility.SELF, ZonesPlacement.target(Visibility.PUBLIC, null))
    }

    @Test
    fun publicChartsWithMutualsTrainingPutZonesInTheMutualsSpace() = runTest {
        trainingAt(Visibility.MUTUALS)
        val s = pds.session()
        val uri = s.activities.publish(draft(Visibility.PUBLIC))

        assertEquals(setOf(Visibility.MUTUALS), zonesAt(uri.rkey!!))
        val streams = stored.getValue(repo).getValue("${Nsid.FEED_ACTIVITY_STREAMS}/${uri.rkey}")
        assertFalse("powerZones" in streams, "zones are a record of their own")
    }

    @Test
    fun followersChartsWithPublicTrainingPutZonesInTheFollowersSpace() = runTest {
        trainingAt(Visibility.PUBLIC)
        val uri = pds.session().activities.publish(draft(Visibility.FOLLOWERS).copy(visibility = Visibility.FOLLOWERS))
        assertEquals(setOf(Visibility.FOLLOWERS), zonesAt(uri.rkey!!))
    }

    @Test
    fun everythingPublicPutsZonesInTheRepo() = runTest {
        trainingAt(Visibility.PUBLIC)
        val uri = pds.session().activities.publish(draft(Visibility.PUBLIC))
        assertEquals(setOf(repo), zonesAt(uri.rkey!!))
    }

    @Test
    fun publishingReadsTheTrainingAsSavedNow() = runTest {
        trainingAt(Visibility.MUTUALS)
        val s = pds.session()
        val first = s.activities.publish(draft(Visibility.PUBLIC))
        // Another device narrows the training while this session is signed in.
        stored.getValue(Visibility.MUTUALS).remove("${Nsid.ACTOR_PRIVATE_DETAILS}/self")
        trainingAt(Visibility.SELF)
        val second = s.activities.publish(draft(Visibility.PUBLIC))

        assertEquals(setOf(Visibility.MUTUALS), zonesAt(first.rkey!!))
        assertEquals(setOf(Visibility.SELF), zonesAt(second.rkey!!))
    }

    @Test
    fun followersPowerWithPublicHeartRateAndTrainingPutsZonesInTheFollowersSpace() = runTest {
        trainingAt(Visibility.PUBLIC)
        val uri = pds.session().activities.publish(draft(Visibility.FOLLOWERS, heartRate = Visibility.PUBLIC))
        assertEquals(setOf(Visibility.FOLLOWERS), zonesAt(uri.rkey!!))
    }

    @Test
    fun narrowingHeartRateMovesZonesWithIt() = runTest {
        trainingAt(Visibility.PUBLIC)
        val s = pds.session()
        val uri = s.activities.publish(draft(Visibility.PUBLIC))
        assertEquals(setOf(repo), zonesAt(uri.rkey!!))
        s.manager.setVisibility(view(uri), VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.HEART_RATE to Visibility.SELF)))
        s.outbox.drain()
        assertEquals(setOf(Visibility.SELF), zonesAt(uri.rkey!!))
    }

    @Test
    fun wideningHeartRateAndPowerWidensZonesOnlyUpToTheTraining() = runTest {
        trainingAt(Visibility.FOLLOWERS)
        val s = pds.session()
        val uri = s.activities.publish(draft(Visibility.SELF))
        assertEquals(setOf(Visibility.SELF), zonesAt(uri.rkey!!))
        s.manager.setVisibility(view(uri), VisibilityChoice(Visibility.PUBLIC))
        s.outbox.drain()
        assertEquals(setOf(Visibility.FOLLOWERS), zonesAt(uri.rkey!!))
    }

    @Test
    fun otherCategoriesDontMoveZones() = runTest {
        trainingAt(Visibility.PUBLIC)
        val s = pds.session()
        val uri = s.activities.publish(draft(Visibility.PUBLIC))
        pds.writes.clear()
        s.manager.setVisibility(view(uri), VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.CALORIES to Visibility.SELF)))
        s.outbox.drain()
        assertEquals(setOf(repo), zonesAt(uri.rkey!!))
        assertTrue(pds.writes.none { Nsid.FEED_ACTIVITY_ZONES in it }, pds.writes.toString())
        assertTrue(pds.writes.any { it == "put self ${Nsid.FEED_ACTIVITY_DETAILS}/${uri.rkey}" }, pds.writes.toString())
    }

    @Test
    fun narrowingTrainingMovesZonesBeforeTheTraining() = runTest {
        trainingAt(Visibility.FOLLOWERS)
        storedZones("3ka", repo)
        storedZones("3kb", Visibility.FOLLOWERS)
        storedZones("3kc", Visibility.SELF)
        val s = pds.session()

        profiles(s).saveTraining(training, Visibility.SELF)
        assertEquals(0, s.outbox.drain())

        assertEquals(setOf(Visibility.SELF), zonesAt("3ka"))
        assertEquals(setOf(Visibility.SELF), zonesAt("3kb"))
        assertEquals(setOf(Visibility.SELF), zonesAt("3kc"))
        val lastZonesWrite = pds.writes.indexOfLast { Nsid.FEED_ACTIVITY_ZONES in it }
        val trainingWrite = pds.writes.indexOfFirst { it == "put ${Visibility.SELF} ${Nsid.ACTOR_PRIVATE_DETAILS}/self" }
        assertTrue(lastZonesWrite in 0..<trainingWrite, "zones move before the training: ${pds.writes}")
    }

    private val load = TrainingLoad(ftp = 250, intensityFactor = 84, trainingStressScore = 450)

    @Test
    fun aPublicRidesTrainingLoadGoesWithItsZonesToOnlyMeTraining() = runTest {
        trainingAt(Visibility.SELF)
        val uri = pds.session().activities.publish(draft(Visibility.PUBLIC).copy(trainingLoad = load))
        val rkey = uri.rkey!!

        assertEquals(setOf(Visibility.SELF), zonesAt(rkey))
        val zones = stored.getValue(Visibility.SELF).getValue("${Nsid.FEED_ACTIVITY_ZONES}/$rkey")
        assertEquals(load, AtJson.decodeFromJsonElement(TrainingLoad.serializer(), zones.getValue("trainingLoad")))
        assertTrue("powerZones" in zones, "with the zones")
        val record = stored.getValue(repo).getValue("${Nsid.FEED_ACTIVITY}/$rkey").toString()
        assertFalse("trainingLoad" in record || "ftp" in record || "trainingStressScore" in record, record)
    }

    @Test
    fun trainingLoadWithoutZonesStillGetsAZonesRecord() = runTest {
        trainingAt(Visibility.FOLLOWERS)
        val uri = pds.session().activities.publish(draft(Visibility.PUBLIC).copy(powerZones = null, trainingLoad = load))

        assertEquals(setOf(Visibility.FOLLOWERS), zonesAt(uri.rkey!!), "the narrower of charts and training")
        val zones = stored.getValue(Visibility.FOLLOWERS).getValue("${Nsid.FEED_ACTIVITY_ZONES}/${uri.rkey}")
        assertFalse("powerZones" in zones || "heartRateZones" in zones)
        assertTrue("trainingLoad" in zones)
        assertEquals(emptySet(), zonesAt(pds.session().activities.publish(draft(Visibility.PUBLIC).copy(powerZones = null)).rkey!!))
    }

    @Test
    fun narrowingTrainingMovesTrainingLoadWithItsZones() = runTest {
        trainingAt(Visibility.PUBLIC)
        val s = pds.session()
        val rkey = s.activities.publish(draft(Visibility.PUBLIC).copy(powerZones = null, trainingLoad = load)).rkey!!
        assertEquals(setOf(repo), zonesAt(rkey))

        profiles(s).saveTraining(training, Visibility.SELF)
        assertEquals(0, s.outbox.drain())

        assertEquals(setOf(Visibility.SELF), zonesAt(rkey))
        val zones = stored.getValue(Visibility.SELF).getValue("${Nsid.FEED_ACTIVITY_ZONES}/$rkey")
        assertEquals(load, AtJson.decodeFromJsonElement(TrainingLoad.serializer(), zones.getValue("trainingLoad")))
    }

    @Test
    fun anInterruptedNarrowingKeepsTheTrainingAndALaterRunFinishesIt() = runTest {
        trainingAt(Visibility.FOLLOWERS)
        storedZones("3ka", repo)
        storedZones("3kb", Visibility.FOLLOWERS)
        val s = pds.session()

        pds.failSpacePuts = true
        profiles(s).saveTraining(training, Visibility.SELF)
        assertEquals(1, s.outbox.drain(), "the save waits while zones can't move")
        assertTrue("${Nsid.ACTOR_PRIVATE_DETAILS}/self" in stored.getValue(Visibility.FOLLOWERS), "training keeps its visibility")
        assertFalse(stored[Visibility.SELF].orEmpty().containsKey("${Nsid.ACTOR_PRIVATE_DETAILS}/self"))
        assertEquals(setOf(repo), zonesAt("3ka"))

        // The next run moves what's still too wide, then saves the training, without saving again.
        pds.failSpacePuts = false
        assertEquals(0, s.outbox.drain())
        assertEquals(setOf(Visibility.SELF), zonesAt("3ka"))
        assertEquals(setOf(Visibility.SELF), zonesAt("3kb"))
        assertTrue("${Nsid.ACTOR_PRIVATE_DETAILS}/self" in stored.getValue(Visibility.SELF))
    }

    @Test
    fun aStuckWriteElsewhereDoesntBlockNarrowingTraining() = runTest {
        trainingAt(Visibility.FOLLOWERS)
        storedZones("3kride", repo)
        val s = pds.session()
        // A write the PDS keeps refusing, queued ahead of the zones moves.
        pds.failPutsOf = Nsid.FEED_LIKE
        OutboxWriter(s.db, s.clients, Clock.System)
            .put(Nsid.FEED_LIKE, "3klike", JsonObject.serializer(), TestRecords.minimal(Nsid.FEED_LIKE))

        profiles(s).saveTraining(training, Visibility.SELF)
        assertEquals(1, s.outbox.drain(), "only the stuck write is left")

        assertEquals(setOf(Visibility.SELF), zonesAt("3kride"))
        assertTrue("${Nsid.ACTOR_PRIVATE_DETAILS}/self" in stored.getValue(Visibility.SELF))
        assertEquals(1, s.activities.sync(), "the stuck write is still waiting")
    }

    @Test
    fun anUnsentZonesWriteQueuedFirstStopsTheSave() = runTest {
        trainingAt(Visibility.FOLLOWERS)
        storedZones("3kride", repo)
        val s = pds.session()
        // Zones the PDS refuses, queued before the save: they could still land at the old tier.
        pds.failPutsOf = Nsid.FEED_ACTIVITY_ZONES
        OutboxWriter(s.db, s.clients, Clock.System)
            .put(Nsid.FEED_ACTIVITY_ZONES, "3kother", JsonObject.serializer(), TestRecords.minimal(Nsid.FEED_ACTIVITY_ZONES))

        profiles(s).saveTraining(training, Visibility.SELF)

        assertEquals(2, s.outbox.drain())
        assertTrue("${Nsid.ACTOR_PRIVATE_DETAILS}/self" in stored.getValue(Visibility.FOLLOWERS), "training keeps its visibility")
        assertEquals(setOf(repo), zonesAt("3kride"), "nothing moved")
        assertTrue(s.rejected.changes.first().any { it.kind == RejectedChange.Kind.Profile })
    }

    @Test
    fun zonesPublishedWhileANarrowingIsQueuedGoNoWiderThanIt() = runTest {
        trainingAt(Visibility.PUBLIC)
        val s = pds.session()
        pds.pdsUnreachable = true
        profiles(s).saveTraining(training, Visibility.SELF)
        pds.pdsUnreachable = false
        // Training on the PDS is still Public, but the queued save makes it Only me.
        val uri = s.activities.publish(draft(Visibility.PUBLIC))
        assertEquals(setOf(Visibility.SELF), zonesAt(uri.rkey!!))
    }

    @Test
    fun settingTrainingAgainAfterClearingItNarrowsOldZones() = runTest {
        storedZones("3kride", repo)
        val s = pds.session()
        profiles(s).saveTraining(training, Visibility.SELF)
        assertEquals(0, s.outbox.drain())
        assertEquals(setOf(Visibility.SELF), zonesAt("3kride"))
    }

    @Test
    fun aMoveTheSessionCantFollowWithZonesFailsBeforeMovingCharts() = runTest {
        trainingAt(Visibility.PUBLIC)
        // Granted the space, but not the zones collection in it.
        val scope =
            "atproto transition:generic space:${Nsid.SPACE_ATHLETE}?collection=${Nsid.FEED_ACTIVITY_STREAMS}" +
                "&collection=${Nsid.FEED_ACTIVITY_DETAILS}&collection=${Nsid.FEED_ACTIVITY}"
        val s = pds.session(scope = scope)
        val uri = s.activities.publish(draft(Visibility.PUBLIC))
        assertFailsWith<XrpcException> {
            s.manager.setVisibility(view(uri), VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.POWER to Visibility.SELF)))
        }
        assertEquals(setOf(repo), pds.placesOf(Nsid.FEED_ACTIVITY_STREAMS, uri.rkey!!), "the charts didn't move past their zones")
    }

    @Test
    fun aBatchReadsTheTrainingOnce() = runTest {
        trainingAt(Visibility.MUTUALS)
        val s = pds.session()
        val before = pds.requests.count { it.endsWith(" ${Nsid.ACTOR_PROFILE}/self") }
        val uris = s.activities.publishAll(List(3) { draft(Visibility.PUBLIC) })
        assertEquals(1, pds.requests.count { it.endsWith(" ${Nsid.ACTOR_PROFILE}/self") } - before)
        uris.forEach { assertEquals(setOf(Visibility.MUTUALS), zonesAt(it.rkey!!)) }
    }

    @Test
    fun aBatchReadsTheTrainingOnceAcrossItsChunks() = runTest {
        trainingAt(Visibility.MUTUALS)
        val s = pds.session()
        val before = pds.requests.count { it.endsWith(" ${Nsid.ACTOR_PROFILE}/self") }
        // Drafts built as the batch goes, as a batch import's chunks are.
        val drafts = flow { repeat(6) { emit(draft(Visibility.PUBLIC)) } }
        val uris = s.activities.publishBatch(drafts)
        assertEquals(6, uris.size)
        assertEquals(1, pds.requests.count { it.endsWith(" ${Nsid.ACTOR_PROFILE}/self") } - before)
        uris.forEach { assertEquals(setOf(Visibility.MUTUALS), zonesAt(it.rkey!!)) }
    }

    @Test
    fun wideningOrClearingTrainingLeavesZonesInPlace() = runTest {
        trainingAt(Visibility.SELF)
        storedZones("3kride", Visibility.SELF)
        val s = pds.session()

        profiles(s).saveTraining(training, Visibility.PUBLIC)
        assertEquals(0, s.outbox.drain())
        assertEquals(setOf(Visibility.SELF), zonesAt("3kride"))
        profiles(s).saveTraining(null, Visibility.PUBLIC)
        assertEquals(0, s.outbox.drain())
        assertEquals(setOf(Visibility.SELF), zonesAt("3kride"))
    }

    @Test
    fun sessionStartMovesZonesLeftWideByAnotherDevice() = runTest {
        trainingAt(Visibility.SELF)
        storedZones("3kride", Visibility.FOLLOWERS, charts = repo)
        pds.session().activities.repairZones()
        assertEquals(setOf(Visibility.SELF), zonesAt("3kride"))
    }

    @Test
    fun sessionStartDeletesALeftoverCopy() = runTest {
        trainingAt(Visibility.PUBLIC)
        storedZones("3kride", Visibility.MUTUALS, Visibility.SELF, charts = repo)
        pds.session().activities.repairZones()
        assertEquals(setOf(Visibility.SELF), zonesAt("3kride"))
    }

    @Test
    fun sessionStartNeverWidensZones() = runTest {
        trainingAt(Visibility.PUBLIC)
        storedZones("3kride", Visibility.SELF, charts = repo)
        val s = pds.session()
        s.activities.repairZones()
        s.activities.repairZones()
        assertEquals(setOf(Visibility.SELF), zonesAt("3kride"))
        assertTrue(pds.writes.none { Nsid.FEED_ACTIVITY_ZONES in it })
    }

    @Test
    fun sessionStartPlacesAnOldActivitysZonesByItsStreams() = runTest {
        trainingAt(Visibility.PUBLIC)
        // From before categories: one streams record, in followers, and zones in the repo.
        storedZones("3kride", repo, charts = Visibility.FOLLOWERS)
        pds.session().activities.repairZones()
        assertEquals(setOf(Visibility.FOLLOWERS), zonesAt("3kride"))
    }

    @Test
    fun sessionStartPlacesZonesByDetailsToo() = runTest {
        trainingAt(Visibility.PUBLIC)
        storedZones("3kride", repo)
        val activity = AtUri.of(did, Nsid.FEED_ACTIVITY, "3kride")
        stored.getOrPut(Visibility.MUTUALS) { mutableMapOf() }["${Nsid.FEED_ACTIVITY_DETAILS}/3kride"] =
            json(
                """{"${'$'}type":"${Nsid.FEED_ACTIVITY_DETAILS}","activity":"$activity","avgHeartRate":140,""" +
                    """"createdAt":"2026-10-01T00:00:00Z"}""",
            )
        pds.session().activities.repairZones()
        assertEquals(setOf(Visibility.MUTUALS), zonesAt("3kride"))
    }

    @Test
    fun aSessionWithoutTheSpaceScopeSkipsTheSweep() = runTest {
        storedZones("3kride", Visibility.FOLLOWERS, charts = repo)
        pds.session(scope = "atproto transition:generic").activities.repairZones()
        assertEquals(setOf(Visibility.FOLLOWERS), zonesAt("3kride"))
    }
}
