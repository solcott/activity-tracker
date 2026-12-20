package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.activityfile.ActivityFileFormat
import io.github.solcott.activitytracker.activityfile.ImportedFile
import io.github.solcott.activitytracker.activityfile.SourceFile
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.AlreadyBroughtInException
import io.github.solcott.activitytracker.data.activity.DraftSource
import io.github.solcott.activitytracker.data.activity.FormySync
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.Tid
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.formy.Client
import io.github.solcott.activitytracker.lexicon.formy.FormyActivityRecord
import java.security.MessageDigest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * The athlete's Public activities shared with other apps as `space.for-my.activity` records (feed/formy-mirror), kept in step through the
 * outbox, against the fake PDS.
 */
class FormyMirrorTest {
    private val pds = FakeAthletePds()
    private val did = pds.did
    private val repo = pds.repo
    private val start = Instant.parse("2026-12-08T13:12:00Z")
    private val otherApp = "https://other.example/oauth/client-metadata.json"

    private fun draft(title: String = "Ride", choice: VisibilityChoice = VisibilityChoice.PUBLIC, source: DraftSource? = null) =
        ActivityDraft(
                type = ActivityType(Sport.RIDE),
                title = title,
                description = null,
                startedAt = start,
                elapsed = 30.minutes,
                source = source,
            )
            .withVisibility(choice)

    private fun formyOf(rkey: String): JsonObject? = pds.stored[repo]?.get("${Nsid.FORMY_ACTIVITY}/$rkey")

    private fun formy(rkey: String): FormyActivityRecord? =
        formyOf(rkey)?.let { AtJson.decodeFromJsonElement(FormyActivityRecord.serializer(), it) }

    private fun record(uri: AtUri, visibility: String = Visibility.PUBLIC): ActivityRecord {
        val place = if (visibility == Visibility.PUBLIC) repo else visibility
        val stored = requireNotNull(pds.stored[place]?.get("${Nsid.FEED_ACTIVITY}/${uri.rkey}"))
        return AtJson.decodeFromJsonElement(ActivityRecord.serializer(), stored)
    }

    private fun view(uri: AtUri, record: ActivityRecord) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record = record,
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
            visibility = Visibility.PUBLIC,
        )

    private fun view(uri: AtUri, visibility: String = Visibility.PUBLIC, combinedInto: AtUri? = null) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record = record(uri, visibility),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
            visibility = visibility,
            combinedInto = combinedInto,
        )

    /** Another app's for-my record at [rkey], which this app must never change. */
    private fun putOtherAppsRecord(rkey: String) {
        val record =
            FormyActivityRecord(
                sport = "cycling",
                startedAt = start,
                createdAt = start,
                title = "From elsewhere",
                createdWith = Client(otherApp),
            )
        pds.stored.getOrPut(repo) { mutableMapOf() }["${Nsid.FORMY_ACTIVITY}/$rkey"] =
            AtJson.encodeToJsonElement(FormyActivityRecord.serializer(), record).jsonObject
    }

    /** Another app's record of the ride [draft] makes, synced there before this app saw it. */
    private fun putOtherAppsWorkout(rkey: String) {
        val record =
            FormyActivityRecord(
                sport = "ride",
                startedAt = start,
                createdAt = start,
                elapsedTime = 1800,
                title = "From elsewhere",
                createdWith = Client(otherApp),
            )
        pds.stored.getOrPut(repo) { mutableMapOf() }["${Nsid.FORMY_ACTIVITY}/$rkey"] =
            AtJson.encodeToJsonElement(FormyActivityRecord.serializer(), record).jsonObject
    }

    private suspend fun FakeAthletePds.Session.share() {
        sharePrefs.save(true)
        outbox.drain()
    }

    @Test
    fun withSharingOffNothingIsShared() = runTest {
        val s = pds.session()

        val uri = s.activities.publish(draft())

        assertNull(formyOf(uri.rkey!!))
    }

    @Test
    fun aSessionThatKnowsSharingIsOffQueuesNothingForOtherApps() = runTest {
        val s = pds.session()
        assertEquals(false, s.sharePrefs.load())
        pds.offline = true

        s.activities.publish(draft())

        assertTrue(s.db.outbox().pending(did.value).none { it.operation == FormySync.KIND })
    }

    @Test
    fun aPublicActivityIsSharedOnceSharingIsOn() = runTest {
        val s = pds.session()
        s.share()

        val uri = s.activities.publish(draft("Lunch ride"))

        val shared = assertNotNull(formy(uri.rkey!!), "same rkey as the activity")
        assertEquals("Lunch ride", shared.title)
        assertEquals(start, shared.startedAt)
    }

    @Test
    fun aFollowersActivityIsNotShared() = runTest {
        val s = pds.session()
        s.share()

        val uri = s.activities.publish(draft(choice = VisibilityChoice(Visibility.FOLLOWERS)))

        assertNull(formyOf(uri.rkey!!))
    }

    @Test
    fun aTitleEditedOfflineReachesTheSharedRecordOnceSent() = runTest {
        val s = pds.session()
        s.share()
        pds.offline = true
        val uri = s.activities.publish(draft("Ride"))

        // Made from the queued record, so the activity needn't be read from the PDS.
        val queued =
            AtJson.decodeFromString(
                ActivityRecord.serializer(),
                requireNotNull(s.db.outbox().pending(did.value).last { it.collection == Nsid.FEED_ACTIVITY }.recordJson),
            )
        s.manager.edit(view(uri, queued), ActivityEdit(title = "Hill repeats", description = "", diveSite = null, media = emptyList()))
        assertNull(formyOf(uri.rkey!!), "nothing sent yet")
        pds.offline = false
        s.outbox.drain()

        assertEquals("Hill repeats", formy(uri.rkey!!)?.title)
    }

    @Test
    fun narrowingWithdrawsTheSharedRecordBeforeAnyNarrowerCopyIsWritten() = runTest {
        val s = pds.session()
        s.share()
        val uri = s.activities.publish(draft())
        val before = pds.writes.size

        s.manager.setVisibility(view(uri), VisibilityChoice(Visibility.FOLLOWERS))
        s.outbox.drain()

        assertNull(formyOf(uri.rkey!!))
        val writes = pds.writes.drop(before)
        val withdrawn = writes.indexOf("delete $repo ${Nsid.FORMY_ACTIVITY}/${uri.rkey}")
        val narrowed = writes.indexOfFirst { it.startsWith("put ${Visibility.FOLLOWERS} ") }
        assertTrue(withdrawn in 0..<narrowed, "withdrawn first: $writes")
    }

    @Test
    fun wideningToPublicSharesIt() = runTest {
        val s = pds.session()
        s.share()
        val uri = s.activities.publish(draft(choice = VisibilityChoice(Visibility.FOLLOWERS)))

        s.manager.setVisibility(view(uri, Visibility.FOLLOWERS), VisibilityChoice.PUBLIC)
        s.outbox.drain()

        assertNotNull(formy(uri.rkey!!))
    }

    @Test
    fun aWorkoutKeyedBelowTheTidRangeIsFoundPastOlderRecords() = runTest {
        val s = pds.session()
        s.share()
        // Listed newest first, as the PDS lists: a page and a half of another app's older records under TIDs, then its copy of this ride
        // under a key of its own that sorts below every TID.
        val older = start - 30.days
        repeat(150) { i ->
            val rkey = Tid.of((older.epochSeconds - i * 60L) * 1_000_000L, 0)
            val record = FormyActivityRecord(sport = "run", startedAt = older, createdAt = start, createdWith = Client(otherApp))
            pds.stored.getOrPut(repo) { mutableMapOf() }["${Nsid.FORMY_ACTIVITY}/$rkey"] =
                AtJson.encodeToJsonElement(FormyActivityRecord.serializer(), record).jsonObject
        }
        putOtherAppsWorkout("1elsewhere")

        val uri = s.activities.publish(draft())

        assertEquals("1elsewhere", uri.rkey)
    }

    @Test
    fun aRaceAlreadySyncedToAnotherAppTakesItsRkey() = runTest {
        val s = pds.session()
        s.share()
        putOtherAppsWorkout(OTHER_RKEY)

        val uri = s.activities.publish(draft())
        s.outbox.drain()

        assertEquals(OTHER_RKEY, uri.rkey)
        assertNotNull(pds.stored[repo]?.get("${Nsid.FEED_ACTIVITY}/$OTHER_RKEY"))
        assertEquals(otherApp, formy(OTHER_RKEY)?.createdWith?.clientId)
    }

    @Test
    fun bringingInIsRefusedOnceAnotherDeviceBroughtItIn() = runTest {
        putOtherAppsWorkout(OTHER_RKEY)
        val other = pds.session()
        other.activities.requireFreeRkey(OTHER_RKEY)

        // Another device brings it in first, as Followers.
        other.activities.publish(draft(choice = VisibilityChoice(Visibility.FOLLOWERS)).copy(rkey = OTHER_RKEY))
        other.outbox.drain()

        val s = pds.session()
        val refused = assertFailsWith<AlreadyBroughtInException> { s.activities.requireFreeRkey(OTHER_RKEY) }
        assertEquals(OTHER_RKEY, refused.rkey)
        s.activities.requireFreeRkey("3kstillfree")
    }

    @Test
    fun aBroughtInRunIsListedOnceAndTheOtherAppsRecordIsLeftAsItIs() = runTest {
        putOtherAppsWorkout(OTHER_RKEY)
        val s = pds.session()
        s.share()
        val shared = AtUri("at://${did.value}/${Nsid.FORMY_ACTIVITY}/$OTHER_RKEY")
        val before = pds.writes.size

        val uri = s.activities.bringIn(shared, draft().copy(rkey = OTHER_RKEY))
        s.outbox.drain()
        val sharedView = view(uri).copy(uri = shared)
        // The AppView has indexed ours but still serves the shared view: the list holds the run once.
        pds.authorActivities = listOf(view(uri), sharedView)
        s.feed.refreshAuthor(did.value)

        assertEquals(listOf(uri), s.feed.authorActivities(did.value).first().map { it.uri })
        assertEquals(
            emptyList(),
            pds.writes.drop(before).filter { Nsid.FORMY_ACTIVITY in it },
            "nothing written to or deleted from space.for-my.activity",
        )
        assertEquals("From elsewhere", formy(OTHER_RKEY)?.title)
        assertEquals(otherApp, formy(OTHER_RKEY)?.createdWith?.clientId)
    }

    @Test
    fun bringingInIsRefusedWhenTheRkeyCantBeRead() = runTest {
        putOtherAppsWorkout(OTHER_RKEY)
        val s = pds.session()
        pds.offline = true

        assertFails { s.activities.requireFreeRkey(OTHER_RKEY) }
    }

    @Test
    fun aLookupThatFailsGivesAFreshRkey() = runTest {
        val s = pds.session()
        s.share()
        putOtherAppsWorkout(OTHER_RKEY)
        pds.offline = true

        val uri = s.activities.publish(draft())

        assertNotEquals(OTHER_RKEY, uri.rkey)
    }

    @Test
    fun aWorkoutTwoOtherRecordsCouldBeGetsAFreshRkey() = runTest {
        val s = pds.session()
        s.share()
        putOtherAppsWorkout(OTHER_RKEY)
        putOtherAppsWorkout("3mfoaaaaaaa2b")

        val uri = s.activities.publish(draft())

        assertNotEquals(OTHER_RKEY, uri.rkey)
        assertNotEquals("3mfoaaaaaaa2b", uri.rkey)
    }

    @Test
    fun anotherAppsRecordIsNeverEditedOrWithdrawn() = runTest {
        val s = pds.session()
        s.share()
        val uri = s.activities.publish(draft())
        putOtherAppsRecord(uri.rkey!!)

        s.manager.edit(view(uri), ActivityEdit(title = "Renamed", description = "", diveSite = null, media = emptyList()))
        s.manager.setVisibility(view(uri), VisibilityChoice(Visibility.FOLLOWERS))
        s.outbox.drain()

        assertEquals("From elsewhere", formy(uri.rkey!!)?.title)
        assertEquals(otherApp, formy(uri.rkey!!)?.createdWith?.clientId)
    }

    @Test
    fun deletingAnActivityDeletesTheRecordAtItsRkeyWhoeverWroteIt() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        putOtherAppsRecord(uri.rkey!!)

        s.manager.delete(view(uri), withRecordings = false)

        assertNull(formyOf(uri.rkey!!))
    }

    @Test
    fun combinedMembersAreWithdrawnAndSplittingGivesThemBack() = runTest {
        val s = pds.session()
        s.share()
        val a = s.activities.publish(draft("Watch"))
        val b = s.activities.publish(draft("Bike computer"))

        val combined = s.manager.combine(view(a), view(b))
        s.outbox.drain()

        assertNull(formyOf(a.rkey!!), "a member isn't shared on its own")
        assertNull(formyOf(b.rkey!!))
        assertNotNull(formyOf(combined.rkey!!), "the combined activity stands for them")

        s.manager.split(view(combined))
        s.outbox.drain()

        assertNull(formyOf(combined.rkey!!))
        assertNotNull(formyOf(a.rkey!!))
        assertNotNull(formyOf(b.rkey!!))
    }

    @Test
    fun turningSharingOnBackfillsWhatAnEarlierAttemptLeft() = runTest {
        val s = pds.session()
        val rkeys = (0..<300).map { "3k${it.toString().padStart(11, 'a')}" }
        val repoRecords = pds.stored.getOrPut(repo) { mutableMapOf() }
        for (rkey in rkeys) {
            val record = ActivityRecord(sport = Sport.RIDE, startedAt = start, elapsedTime = 1800, createdAt = start, title = rkey)
            repoRecords["${Nsid.FEED_ACTIVITY}/$rkey"] = AtJson.encodeToJsonElement(ActivityRecord.serializer(), record).jsonObject
        }
        // An attempt stopped halfway: half written, one of them stale, and one rkey another app's.
        val ours = FormyActivityRecord(sport = "cycling", startedAt = start, createdAt = start, title = "stale")
        for (rkey in rkeys.take(150)) {
            repoRecords["${Nsid.FORMY_ACTIVITY}/$rkey"] = AtJson.encodeToJsonElement(FormyActivityRecord.serializer(), ours).jsonObject
        }
        putOtherAppsRecord(rkeys.last())
        val before = pds.writes.size

        s.share()

        assertTrue(rkeys.dropLast(1).all { formy(it)?.title == it }, "each takes its activity's title")
        assertEquals("From elsewhere", formy(rkeys.last())?.title)
        assertEquals(299, pds.writes.drop(before).count { Nsid.FORMY_ACTIVITY in it }, "every one of ours, and no other")
    }

    @Test
    fun turningSharingOffWithdrawsOursOnly() = runTest {
        val s = pds.session()
        s.share()
        val mine = s.activities.publish(draft())
        val theirs = s.activities.publish(draft())
        putOtherAppsRecord(theirs.rkey!!)

        s.sharePrefs.save(false)
        s.outbox.drain()

        assertNull(formyOf(mine.rkey!!))
        assertEquals("From elsewhere", formy(theirs.rkey!!)?.title)
    }

    @Test
    fun anImportsSourceKeepsTheFilesHashAndSharesIt() = runTest {
        val s = pds.session()
        s.share()
        val bytes = byteArrayOf(14, 16, 0, 0, 0, 0, 0, 0) + ".FIT".encodeToByteArray() + ByteArray(64) { it.toByte() }
        val file =
            requireNotNull(
                SourceFile.prepare(bytes, "ride.fit", ImportedFile(ActivityFileFormat.FIT, gzipped = false, activities = emptyList())),
            )
        val expected = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

        val uri = s.activities.publish(draft(source = DraftSource(file)))

        val source = pds.stored.getValue(Visibility.SELF).getValue("${Nsid.FEED_ACTIVITY_SOURCE}/${uri.rkey}")
        assertEquals(expected, source.getValue("sha256").jsonPrimitive.content)
        val shared = assertNotNull(formy(uri.rkey!!))
        assertEquals(expected, shared.sources?.single()?.originalFileSha256)
        assertFalse(formyOf(uri.rkey!!).toString().contains("ride.fit"), "never the file's name")
    }

    @Test
    fun theSettingIsOffWhenMissingAndSavedToSelf() = runTest {
        val s = pds.session()
        assertEquals(false, s.sharePrefs.load())

        s.share()

        val stored = pds.stored.getValue(Visibility.SELF).getValue("${Nsid.ACTOR_SHARE_PREFS}/self")
        assertEquals("true", stored.getValue("formy").jsonPrimitive.content)
        assertEquals(true, s.sharePrefs.current.value)
    }

    /** feed/formy-adoption: following other apps' deletes is on when never set, and turning it off keeps sharing as it was. */
    @Test
    fun followingDeletesIsOnWhenMissingAndSavedBesideSharing() = runTest {
        val s = pds.session()
        assertEquals(true, s.sharePrefs.loadFollowDeletes())
        s.share()

        s.sharePrefs.saveFollowDeletes(false)
        s.outbox.drain()

        val stored = pds.stored.getValue(Visibility.SELF).getValue("${Nsid.ACTOR_SHARE_PREFS}/self")
        assertEquals("false", stored.getValue("followDeletes").jsonPrimitive.content)
        assertEquals("true", stored.getValue("formy").jsonPrimitive.content, "sharing kept")
        assertEquals(false, s.sharePrefs.followDeletes.value)
        assertEquals(false, pds.session().sharePrefs.loadFollowDeletes(), "a new session reads it off")
    }

    @Test
    fun aGrantFromBeforeTheSettingCantTurnItOn() = runTest {
        val s = pds.session(scope = "atproto transition:generic")

        assertFalse(s.sharePrefs.canUse)
        assertTrue(runCatching { s.sharePrefs.save(true) }.isFailure)
        assertTrue(s.db.outbox().pending(did.value).isEmpty())
    }

    private companion object {
        const val OTHER_RKEY = "3mfoaaaaaaa2a"
    }
}
