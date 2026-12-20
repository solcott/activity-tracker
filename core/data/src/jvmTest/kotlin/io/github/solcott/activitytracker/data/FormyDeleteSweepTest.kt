package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.activityfile.ActivityFileFormat
import io.github.solcott.activitytracker.activityfile.ImportedFile
import io.github.solcott.activitytracker.activityfile.SourceFile
import io.github.solcott.activitytracker.data.FakeAthletePds.Session
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.DraftSource
import io.github.solcott.activitytracker.data.activity.FormyDeleteSweep
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetSharedCoreDeletes
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SharedCoreDelete
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.formy.Client
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import io.github.solcott.activitytracker.location.Gpx
import io.github.solcott.activitytracker.location.LocationSample
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject

/**
 * Following other apps' deletes (feed/formy-adoption): an activity whose other app's record the AppView says was deleted goes only once the
 * athlete's PDS confirms the record is gone, against the fake PDS.
 */
class FormyDeleteSweepTest {
    private val pds = FakeAthletePds()
    private val did = pds.did
    private val repo = pds.repo
    private val start = Instant.parse("2026-12-08T13:12:00Z")
    private val route = (0..2).map { LocationSample(listOf(47.6, 47.6001, 47.6002)[it], -122.3, 50.0, null, 5.0, start + it.seconds) }

    private fun Session.sweep() = FormyDeleteSweep(clients, sharePrefs, manager, feed.state, Logger)

    /** A brought-in ride: its record, streams, full track and original file, with Kimbia's record at the same rkey. */
    private suspend fun Session.broughtIn(): AtUri {
        val bytes = byteArrayOf(14, 16, 0, 0, 0, 0, 0, 0) + ".FIT".encodeToByteArray() + ByteArray(64) { it.toByte() }
        val file =
            requireNotNull(
                SourceFile.prepare(bytes, "ride.fit", ImportedFile(ActivityFileFormat.FIT, gzipped = false, activities = emptyList())),
            )
        val uri =
            activities.publish(
                ActivityDraft(
                    type = ActivityType(Sport.RIDE),
                    title = "Ride",
                    description = null,
                    startedAt = start,
                    elapsed = 30.minutes,
                    streams = ActivityStreamData(time = listOf(0, 1, 2), heartRate = listOf(120, 121, 122)),
                    route = route,
                    gpx = Gpx.write("Ride", Sport.RIDE, route).encodeToByteArray(),
                    source = DraftSource(file),
                ),
            )
        outbox.drain()
        val record = FormyActivityRecord(sport = "cycling", startedAt = start, createdAt = start, createdWith = Client(KIMBIA))
        pds.stored.getValue(repo)["${Nsid.FORMY_ACTIVITY}/${uri.rkey}"] =
            AtJson.encodeToJsonElement(FormyActivityRecord.serializer(), record).jsonObject
        pds.servedActivities[uri.value] = view(uri)
        return uri
    }

    private fun view(uri: AtUri) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record =
                AtJson.decodeFromJsonElement(
                    ActivityRecord.serializer(),
                    pds.stored.getValue(repo).getValue("${Nsid.FEED_ACTIVITY}/${uri.rkey}"),
                ),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
        )

    /** The AppView's tombstones: Kimbia's records at [rkeys] were deleted. */
    private fun tombstones(vararg rkeys: String) {
        pds.appViewAnswers[GetSharedCoreDeletes.NSID] =
            AtJson.encodeToString(
                GetSharedCoreDeletes.Output.serializer(),
                GetSharedCoreDeletes.Output(rkeys.map { SharedCoreDelete(it, seenAt = start) }),
            )
    }

    private fun deleteKimbiasRecord(uri: AtUri) {
        pds.stored.getValue(repo).remove("${Nsid.FORMY_ACTIVITY}/${uri.rkey}")
    }

    /** Every record at [uri]'s rkey, in the repo and every space. */
    private fun recordsAt(uri: AtUri): List<String> =
        pds.stored.flatMap { (place, records) -> records.keys.filter { it.endsWith("/${uri.rkey}") }.map { "$place $it" } }

    @Test
    fun aRecordDeletedInKimbiaDeletesOursWithItsStreamsTrackAndSource() = runTest {
        val s = pds.session()
        val uri = s.broughtIn()
        assertTrue(recordsAt(uri).size >= 4, "record, streams, track and source stored: ${recordsAt(uri)}")
        deleteKimbiasRecord(uri)
        tombstones(uri.rkey!!)

        assertEquals(listOf(uri.rkey), s.sweep().run())
        s.outbox.drain()

        assertEquals(emptyList(), recordsAt(uri))
    }

    @Test
    fun anUnreachablePdsKeepsItAndTheNextSessionTriesAgain() = runTest {
        val s = pds.session()
        val uri = s.broughtIn()
        deleteKimbiasRecord(uri)
        tombstones(uri.rkey!!)
        pds.failReadsOf = "${Nsid.FORMY_ACTIVITY}/${uri.rkey}"

        assertEquals(emptyList(), s.sweep().run())
        assertNotNull(pds.stored.getValue(repo)["${Nsid.FEED_ACTIVITY}/${uri.rkey}"])

        pds.failReadsOf = null
        assertEquals(listOf(uri.rkey), pds.session().sweep().run(), "the next session follows it")
    }

    @Test
    fun aRecordStillThereKeepsIt() = runTest {
        val s = pds.session()
        val uri = s.broughtIn()
        tombstones(uri.rkey!!)

        assertEquals(emptyList(), s.sweep().run())
        s.outbox.drain()
        assertNotNull(pds.stored.getValue(repo)["${Nsid.FEED_ACTIVITY}/${uri.rkey}"])
    }

    @Test
    fun withTheSettingOffNothingIsAsked() = runTest {
        val s = pds.session()
        val uri = s.broughtIn()
        s.sharePrefs.saveFollowDeletes(false)
        s.outbox.drain()
        deleteKimbiasRecord(uri)
        tombstones(uri.rkey!!)

        assertEquals(emptyList(), pds.session().sweep().run())
        assertTrue(pds.appViewAsked.none { GetSharedCoreDeletes.NSID in it }, "never asked")
        assertNotNull(pds.stored.getValue(repo)["${Nsid.FEED_ACTIVITY}/${uri.rkey}"])
    }

    @Test
    fun anActivityAlreadyDeletedIsLeftAlone() = runTest {
        val s = pds.session()
        val uri = s.broughtIn()
        deleteKimbiasRecord(uri)
        tombstones(uri.rkey!!)
        pds.servedActivities.remove(uri.value)
        val writes = pds.writes.size

        assertEquals(emptyList(), s.sweep().run())
        s.outbox.drain()
        assertEquals(writes, pds.writes.size, "nothing written")
    }

    private companion object {
        const val KIMBIA = "https://kimbia.example/oauth/client-metadata.json"
    }
}
