package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.FakeAthletePds.Session
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.DataKind
import io.github.solcott.activitytracker.data.activity.LinkCard
import io.github.solcott.activitytracker.data.activity.OwnActivity
import io.github.solcott.activitytracker.data.activity.PendingWritesException
import io.github.solcott.activitytracker.data.activity.SourceChoice
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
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
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.PowerZoneModel
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.StreamChannel
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.ZoneSnapshot
import io.github.solcott.activitytracker.lexicon.app.sourcesOf
import io.ktor.http.HttpStatusCode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject

/** Combining, splitting and deleting in the data layer (`feed/combined-activities`), against the fake PDS. */
class ActivityCombineTest {
    private val pds = FakeAthletePds()
    private val did = pds.did
    private val repo = pds.repo
    private val stored = pds.stored

    private val ride = ActivityType(Sport.RIDE)
    private val zones = ZoneSnapshot(PowerZoneModel.COGGAN_6, lows = listOf(0, 138, 188, 225, 263, 300))

    private fun draft(
        title: String,
        start: String = "2026-10-14T09:00:00Z",
        minutes: Int = 60,
        streams: ActivityStreamData? = null,
        choice: VisibilityChoice = VisibilityChoice.PUBLIC,
    ) =
        ActivityDraft(
                type = ride,
                title = title,
                description = null,
                startedAt = Instant.parse(start),
                elapsed = minutes.minutes,
                streams = streams,
            )
            .withVisibility(choice)

    private fun samples(every: Int = 1, minutes: Int = 60, block: (ActivityStreamData) -> ActivityStreamData) =
        block(ActivityStreamData(time = (0..minutes * 60 step every).toList()))

    private fun place(visibility: String) = if (visibility == Visibility.PUBLIC) repo else visibility

    private fun record(uri: AtUri, visibility: String = Visibility.PUBLIC): JsonObject? =
        stored[place(visibility)]?.get("${Nsid.FEED_ACTIVITY}/${uri.rkey}")

    /** The athlete's own [uri] as the AppView would serve it, from what's stored. */
    private fun view(uri: AtUri, visibility: String = Visibility.PUBLIC, combinedInto: AtUri? = null) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = did, handle = Handle("alice.test")),
            record = AtJson.decodeFromJsonElement(ActivityRecord.serializer(), requireNotNull(record(uri, visibility))),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
            visibility = visibility,
            combinedInto = combinedInto,
        )

    /** The athlete's own [uri] as an import compares against it: sent, unless [cid] is null. */
    private fun own(uri: AtUri, visibility: String = Visibility.PUBLIC, cid: Cid? = Cid("bafyrecx"), combinedInto: AtUri? = null) =
        OwnActivity(uri, cid, view(uri, visibility).record, visibility, combinedInto)

    private fun edgeDraft(start: String = "2026-10-14T08:58:00Z", minutes: Int = 63) =
        draft(
            "Morning Ride",
            start = start,
            minutes = minutes,
            streams = samples(minutes = minutes) { it.copy(heartRate = it.time.map { 140 }, power = it.time.map { 210 }) },
        )

    private suspend fun Session.two(intoChoice: VisibilityChoice = VisibilityChoice.PUBLIC): Pair<AtUri, AtUri> {
        val watch =
            activities.publish(draft("Lunch loop", streams = samples(2) { it.copy(heartRate = it.time.map { 120 }) }, choice = intoChoice))
        val edge =
            activities.publish(
                draft("Morning Ride", streams = samples { it.copy(heartRate = it.time.map { 140 }, power = it.time.map { 210 }) }),
            )
        return watch to edge
    }

    private fun streamsOf(uri: AtUri, visibility: String = Visibility.PUBLIC): ActivityStreamData? {
        val record = stored[place(visibility)]?.get("${Nsid.FEED_ACTIVITY_STREAMS}/${uri.rkey}") ?: return null
        val cid = record["data"].toString().substringAfter($$""""$link":"""").substringBefore('"')
        return AtJson.decodeFromString(ActivityStreamData.serializer(), pds.blobs.getValue(cid).decodeToString())
    }

    @Test
    fun combiningWritesANewActivityAndLeavesTheMembersAsTheyWere() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val before = listOf(watch, edge).associateWith { record(it) to streamsOf(it) }

        val combined = s.manager.combine(view(watch), view(edge))

        val made = view(combined).record
        assertEquals(listOf(watch, edge).toSet(), made.combined?.members?.toSet())
        assertEquals("Lunch loop", made.title, "it starts from the activity combined into")
        val streams = streamsOf(combined)!!
        assertTrue(streams.power!!.all { it == 210 })
        assertTrue(streams.heartRate!!.filterNotNull().all { it == 140 }, "the bike computer has more heart rate")
        assertEquals(140, made.avgHeartRate)
        for ((uri, kept) in before) assertEquals(kept, record(uri) to streamsOf(uri), "member $uri is untouched")
    }

    @Test
    fun aMemberKeptOffClubFeedsKeepsTheCombinedOneOff() = runTest {
        val s = pds.session()
        val watch = s.activities.publish(draft("Lunch loop", streams = samples(2) { it.copy(heartRate = it.time.map { 120 }) }))
        val edge =
            s.activities.publish(
                draft("Morning Ride", streams = samples { it.copy(heartRate = it.time.map { 140 }) }).copy(clubsHidden = true),
            )

        val combined = s.manager.combine(view(watch), view(edge))

        assertEquals(true, view(combined).record.clubsHidden, "combining never shows what the athlete kept off club feeds")
    }

    @Test
    fun aCombinedActivityKeptOffClubFeedsStaysOffWhenRebuilt() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val combined = s.manager.combine(view(watch), view(edge))
        s.manager.edit(
            view(combined),
            ActivityEdit(title = "Lunch loop", description = "", diveSite = null, media = emptyList(), clubsHidden = true),
        )
        val phone = s.activities.publish(draft("Phone", start = "2026-10-14T09:05:00Z", minutes = 50))

        assertEquals(combined, s.manager.combine(view(combined), view(phone)))
        assertEquals(true, view(combined).record.clubsHidden, "a rebuild keeps the combined activity's own choice")
    }

    /** feed/bluesky-cross-post: a rebuild keeps the combined activity's own post, and a new one takes none from its members. */
    @Test
    fun aRebuiltCombinedActivityKeepsItsBlueskyPost() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val card = LinkCard("https://activitytracker.test/x", "Lunch loop", "", image = null)
        s.blueskyPosts.queue(watch.rkey!!, "The watch's", card, language = null)
        s.outbox.drain()
        val combined = s.manager.combine(view(watch), view(edge))
        assertNull(view(combined).record.blueskyPost, "a member's post isn't the combined activity's")

        val post = s.blueskyPosts.queue(combined.rkey!!, "Lunch loop", card, language = null)
        s.outbox.drain()
        val phone = s.activities.publish(draft("Phone", start = "2026-10-14T09:05:00Z", minutes = 50))
        assertEquals(combined, s.manager.combine(view(combined), view(phone)))

        assertEquals(3, view(combined).record.combined?.members?.size)
        assertEquals(post, view(combined).record.blueskyPost?.uri)
    }

    @Test
    fun aThirdActivityJoinsTheCombinedOne() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val combined = s.manager.combine(view(watch), view(edge))
        val phone = s.activities.publish(draft("Phone", start = "2026-10-14T09:05:00Z", minutes = 50))

        assertEquals(combined, s.manager.combine(view(combined), view(phone)))
        assertEquals(setOf(watch, edge, phone), view(combined).record.combined?.members?.toSet())
        assertEquals("Lunch loop", view(combined).record.title)
    }

    @Test
    fun combiningRefusesWhatCantBeAMember() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val combined = s.manager.combine(view(watch), view(edge))
        val other = s.activities.publish(draft("Other"))

        assertFailsWith<IllegalArgumentException>("a combined activity") { s.manager.combine(view(other), view(combined)) }
        assertFailsWith<IllegalArgumentException>("another's member") {
            s.manager.combine(view(other), view(watch, combinedInto = combined))
        }
        val many = (1..9).map { s.activities.publish(draft("Ride $it")) }
        var into = view(combined)
        many.dropLast(1).forEach { into = view(s.manager.combine(into, view(it))) }
        assertEquals(10, into.record.combined?.members?.size)
        assertFailsWith<IllegalArgumentException>("an eleventh") { s.manager.combine(into, view(many.last())) }
    }

    @Test
    fun aPublicActivityCombinedIntoAFollowersOneBecomesFollowers() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two(VisibilityChoice(Visibility.FOLLOWERS))
        val combined = s.manager.combine(view(watch, Visibility.FOLLOWERS), view(edge))

        assertEquals(setOf(Visibility.FOLLOWERS), pds.placesOf(Nsid.FEED_ACTIVITY, edge.rkey!!))
        assertEquals(setOf(Visibility.FOLLOWERS), pds.placesOf(Nsid.FEED_ACTIVITY, combined.rkey!!))
    }

    @Test
    fun theCombinedActivityKeepsEachMembersNarrowestCategory() = runTest {
        val s = pds.session()
        val watch =
            s.activities.publish(
                draft(
                    "Watch",
                    streams = samples { it.copy(heartRate = it.time.map { 120 }) },
                    choice = VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.HEART_RATE to Visibility.SELF)),
                ),
            )
        val edge = s.activities.publish(draft("Edge", streams = samples(2) { it.copy(heartRate = it.time.map { 140 }) }))
        val combined = s.manager.combine(view(edge), view(watch))

        assertNull(streamsOf(combined)?.heartRate, "heart rate isn't in the public streams")
        assertTrue(streamsOf(combined, Visibility.SELF)?.heartRate != null, "it's in self, as the watch had it")
    }

    @Test
    fun splittingDeletesTheCombinedActivityOnly() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val combined = s.manager.combine(view(watch), view(edge))
        val members = listOf(watch, edge).associateWith { record(it) to streamsOf(it) }

        s.manager.split(view(combined))

        assertNull(record(combined))
        assertNull(streamsOf(combined))
        assertEquals(emptySet(), pds.placesOf(Nsid.FEED_ACTIVITY_TRACK, combined.rkey!!))
        for ((uri, kept) in members) assertEquals(kept, record(uri) to streamsOf(uri))
    }

    @Test
    fun choosingASourceRebuildsFromItAndLeavesTheMembersAsTheyWere() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val combined = s.manager.combine(view(watch), view(edge))
        s.manager.edit(view(combined), ActivityEdit(title = "Saturday loop", description = "", diveSite = null, media = emptyList()))
        val members = listOf(watch, edge).associateWith { record(it) to streamsOf(it) }
        assertEquals(140, view(combined).record.avgHeartRate, "by default the bike computer, with more samples")

        val kinds = s.manager.setSources(view(combined), DataKind.HeartRate, SourceChoice.Member(watch)).kinds

        assertEquals(watch, kinds.single { it.kind == DataKind.HeartRate }.chosen)
        val made = view(combined).record
        assertEquals(120, made.avgHeartRate)
        assertEquals(120, made.maxHeartRate)
        assertTrue(streamsOf(combined)!!.heartRate!!.filterNotNull().all { it == 120 })
        assertEquals("Saturday loop", made.title, "the title is kept")
        assertEquals(setOf(watch, edge), made.combined?.members?.toSet())
        for ((uri, kept) in members) assertEquals(kept, record(uri) to streamsOf(uri), "member $uri is untouched")
    }

    @Test
    fun excludingPowerDropsItAndIncludingItAgainBringsItBack() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val combined = s.manager.combine(view(watch), view(edge))
        val members = listOf(watch, edge).associateWith { record(it) to streamsOf(it) }

        val kinds = s.manager.setSources(view(combined), DataKind.Power, SourceChoice.Exclude).kinds

        assertTrue(kinds.single { it.kind == DataKind.Power }.excluded)
        assertNull(streamsOf(combined)?.power)
        assertNull(view(combined).record.avgPower)
        assertEquals(emptyList(), view(combined).record.combined?.sourcesOf(StreamChannel.POWER))
        assertEquals(kinds, s.manager.sources(view(combined)).kinds, "the page reads back what was saved")
        for ((uri, kept) in members) assertEquals(kept, record(uri) to streamsOf(uri), "member $uri is untouched")

        s.manager.setSources(view(combined), DataKind.Power, SourceChoice.Default)
        assertTrue(streamsOf(combined)!!.power!!.all { it == 210 }, "power comes back from the bike computer")
        assertEquals(210, view(combined).record.avgPower)
    }

    @Test
    fun removingAMemberRebuildsOrSplits() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val phone = s.activities.publish(draft("Phone", minutes = 59))
        val combined = s.manager.combine(view(watch), view(edge))
        s.manager.combine(view(combined), view(phone))

        s.manager.removeMember(view(combined), edge)
        assertEquals(setOf(watch, phone), view(combined).record.combined?.members?.toSet())
        assertNull(streamsOf(combined)?.power, "rebuilt without the bike computer's power")

        s.manager.removeMember(view(combined), phone)
        assertNull(record(combined), "one member left: split")
        assertTrue(record(watch) != null && record(phone) != null && record(edge) != null)
    }

    @Test
    fun deletingWithMembersDeletesThemAllAndWithoutLeavesThem() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val combined = s.manager.combine(view(watch), view(edge))
        s.manager.delete(view(combined), withRecordings = false)
        assertNull(record(combined))
        assertTrue(record(watch) != null && record(edge) != null)

        val again = s.manager.combine(view(watch), view(edge))
        s.manager.delete(view(again), withRecordings = true)
        assertNull(record(again))
        assertNull(record(watch))
        assertNull(record(edge))
        assertNull(streamsOf(edge))
    }

    @Test
    fun deletingOneOfTwoMembersSplitsTheCombinedActivity() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val combined = s.manager.combine(view(watch), view(edge))
        pds.served = GetActivity.Output(view(combined))

        s.manager.delete(view(edge, combinedInto = combined), withRecordings = false)

        assertNull(record(edge))
        assertNull(record(combined))
        assertTrue(record(watch) != null)
    }

    @Test
    fun narrowingACombinedActivityMovesItsMembersAndAnEditKeepsTheMembership() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val combined = s.manager.combine(view(watch), view(edge))

        s.manager.setVisibility(view(combined), VisibilityChoice(Visibility.FOLLOWERS))
        s.outbox.drain()
        for (uri in listOf(combined, watch, edge)) assertEquals(setOf(Visibility.FOLLOWERS), pds.placesOf(Nsid.FEED_ACTIVITY, uri.rkey!!))

        s.manager.edit(
            view(combined, Visibility.FOLLOWERS),
            ActivityEdit(title = "Big day", description = "", diveSite = null, media = emptyList()),
        )
        val edited = view(combined, Visibility.FOLLOWERS).record
        assertEquals("Big day", edited.title)
        assertEquals(setOf(watch, edge), edited.combined?.members?.toSet())
        assertTrue(edited.combined?.sourcesOf(StreamChannel.POWER) == listOf(edge))
    }

    @Test
    fun anImportedEdgeRideCombinesWithTheStoredWatchRide() = runTest {
        val s = pds.session()
        val watch =
            s.activities.publish(
                draft(
                    "Lunch loop",
                    streams = samples(2) { it.copy(heartRate = it.time.map { 120 }) },
                    choice = VisibilityChoice(Visibility.FOLLOWERS),
                ),
            )

        val combined = s.manager.combine(own(watch, Visibility.FOLLOWERS), edgeDraft())

        val made = view(combined, Visibility.FOLLOWERS).record
        val edge = made.combined!!.members.single { it != watch }
        assertEquals("Lunch loop", made.title, "it starts from the logged ride")
        assertEquals(Instant.parse("2026-10-14T08:58:00Z"), made.startedAt, "the Edge started first")
        assertEquals(listOf(edge), made.combined?.sourcesOf(StreamChannel.POWER), "power comes from the Edge")
        assertEquals(setOf(Visibility.FOLLOWERS), pds.placesOf(Nsid.FEED_ACTIVITY, edge.rkey!!), "the import takes the ride's visibility")
        assertEquals("Morning Ride", view(edge, Visibility.FOLLOWERS).record.title, "the import is an activity of its own")
        assertTrue(streamsOf(combined, Visibility.FOLLOWERS)!!.power!!.any { it == 210 })
    }

    @Test
    fun aThirdImportJoinsTheCombinedRide() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val combined = s.manager.combine(view(watch), view(edge))
        pds.served = GetActivity.Output(view(combined))

        // The import matched the watch ride, a member: it joins the combined ride.
        assertEquals(
            combined,
            s.manager.combine(own(watch, combinedInto = combined), draft("Phone", start = "2026-10-14T09:05:00Z", minutes = 50)),
        )

        val members = view(combined).record.combined!!.members
        assertEquals(3, members.size)
        assertTrue(watch in members && edge in members)
        assertEquals("Lunch loop", view(combined).record.title)
    }

    @Test
    fun twoLogbookDivesCombine() = runTest {
        val s = pds.session()
        val combined =
            s.manager.combine(
                listOf(
                    draft("Blue Hole", streams = samples(10) { it.copy(depth = it.time.map { 1800 }) }),
                    draft(
                        "Backup",
                        start = "2026-10-14T09:01:00Z",
                        minutes = 58,
                        streams = samples(5, 58) { it.copy(depth = it.time.map { 1810 }) },
                    ),
                ),
            )

        val made = view(combined).record
        assertEquals(2, made.combined?.members?.size)
        assertEquals("Blue Hole", made.title, "it starts from the first copy")
        for (member in made.combined!!.members) assertTrue(record(member) != null, "each copy is saved as its own activity")
    }

    /** Two devices' recordings of a ride on day [day], as a batch save combines them. */
    private fun pair(day: Int) =
        listOf("Watch", "Edge").map { device ->
            draft(
                    device,
                    start = "2026-09-${day.toString().padStart(2, '0')}T09:00:00Z",
                    streams = samples(60) { it.copy(power = it.time.map { 210 }) },
                )
                .copy(powerZones = zones, importBatch = "3kbatchaaaaaa", rkey = "3k${device.lowercase()}$day")
        }

    /** How often the settings a publish reads were read: the privacy zones and the training's visibility. */
    private fun settingsReads() =
        listOf(Nsid.ACTOR_PRIVACY_ZONES, Nsid.ACTOR_PROFILE).map { collection -> pds.requests.count { " $collection/" in it } }

    private suspend fun Session.combinePairs(days: IntRange) = days.map { manager.combine(pair(it), rkey = "3kcombined$it", drain = false) }

    @Test
    fun aBatchOfPairsReadsEachSettingOnceAndSendsNothing() = runTest {
        val s = pds.session()
        s.activities.publish(draft("First"))
        val before = settingsReads()
        s.activities.withSettingsReadOnce { s.combinePairs(1..1) }
        val once = settingsReads().zip(before) { now, then -> now - then }
        val after = settingsReads()
        val writes = pds.writes.toList()

        s.activities.withSettingsReadOnce { s.combinePairs(2..21) }

        val twenty = settingsReads().zip(after) { now, then -> now - then }
        assertEquals(once, twenty, "twenty pairs read what one does")
        assertEquals(listOf(1, 1), once, "the privacy zones and the training")
        assertEquals(writes, pds.writes, "nothing was sent")
    }

    @Test
    fun pairsCombinedWithTheConnectionDownAreSentOnceItsBack() = runTest {
        val s = pds.session()
        val combined =
            s.activities.withSettingsReadOnce {
                s.combinePairs(1..1) +
                    run {
                        pds.pdsUnreachable = true
                        s.combinePairs(2..5)
                    }
            }
        assertTrue(s.outbox.drain() > 0)
        pds.pdsUnreachable = false

        assertEquals(0, s.outbox.drain())

        for ((index, uri) in combined.withIndex()) {
            val made = view(uri).record
            assertEquals(setOf("3kwatch${index + 1}", "3kedge${index + 1}"), made.combined!!.members.map { it.rkey }.toSet())
            for (member in made.combined!!.members) assertTrue(record(member) != null)
            assertTrue(streamsOf(uri) != null)
        }
    }

    @Test
    fun aPairQueuedAgainAfterAStopKeepsWhatWasSent() = runTest {
        val s = pds.session()
        val combined = s.combinePairs(1..1).single()
        assertEquals(0, s.outbox.drain())
        s.manager.edit(view(combined), ActivityEdit(title = "Saturday loop", description = "", diveSite = null, media = emptyList()))

        // The run stopped before marking the pair saved, so the next saves it again.
        assertEquals(combined, s.combinePairs(1..1).single())
        assertEquals(0, s.outbox.drain())

        assertEquals("Saturday loop", view(combined).record.title)
        assertEquals(3, stored[repo].orEmpty().keys.count { it.startsWith("${Nsid.FEED_ACTIVITY}/") }, "nothing was saved twice")
    }

    @Test
    fun combiningIntoALoggedActivitySendsItsOwnQueuedWritesFirstAndNoOthers() = runTest {
        val s = pds.session()
        val watch = s.activities.publish(draft("Lunch loop"))
        val other = s.activities.publish(draft("Commute", start = "2026-10-12T09:00:00Z"))
        val logged = own(watch)
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        pds.failPutsStatus = HttpStatusCode.InternalServerError
        for ((uri, title) in listOf(watch to "Harbour loop", other to "Way home")) {
            s.manager.edit(view(uri), ActivityEdit(title = title, description = "", diveSite = null, media = emptyList()))
        }
        pds.failPutsOf = null
        pds.writes.clear()

        val combined = s.manager.combine(logged, listOf(edgeDraft().copy(importBatch = "3kbatchaaaaaa", rkey = "3kedge")), drain = false)

        assertTrue(pds.writes.isNotEmpty() && pds.writes.all { it.endsWith("/${watch.rkey}") }, "only its own: ${pds.writes}")
        assertEquals(0, s.outbox.drain())
        assertEquals("Harbour loop", view(combined).record.title, "it starts from the ride as last edited")
    }

    @Test
    fun combiningIntoALoggedActivityWithNothingQueuedSendsNothing() = runTest {
        val s = pds.session()
        val watch = s.activities.publish(draft("Lunch loop"))
        pds.writes.clear()

        val combined =
            s.manager.combine(own(watch), listOf(edgeDraft().copy(importBatch = "3kbatchaaaaaa", rkey = "3kedge")), drain = false)

        assertEquals(emptyList(), pds.writes)
        assertEquals(0, s.outbox.drain())
        assertEquals(setOf(watch.rkey, "3kedge"), view(combined).record.combined!!.members.map { it.rkey }.toSet())
    }

    @Test
    fun combiningWaitsWhileTheLoggedActivitysOwnChangesCantBeSent() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val combined = s.manager.combine(view(watch), view(edge))
        val logged = own(combined)
        val phone = draft("Phone", start = "2026-10-14T09:05:00Z", minutes = 50).copy(importBatch = "3kbatchaaaaaa", rkey = "3kphone")
        s.manager.combine(logged, listOf(phone), drain = false)
        // The first recording's write can't go yet.
        pds.pdsUnreachable = true
        val queued = s.db.outbox().pending(did.value).map { it.id }

        for (drain in listOf(false, true)) {
            assertFailsWith<PendingWritesException> {
                s.manager.combine(logged, listOf(edgeDraft().copy(importBatch = "3kbatchbbbbbb", rkey = "3kbike")), drain = drain)
            }
        }
        assertEquals(queued, s.db.outbox().pending(did.value).map { it.id }, "nothing more is queued")

        pds.pdsUnreachable = false
        s.manager.combine(logged, listOf(edgeDraft().copy(importBatch = "3kbatchbbbbbb", rkey = "3kbike")), drain = false)
        assertEquals(0, s.outbox.drain())
        val members = view(combined).record.combined!!.members.map { it.rkey }
        assertEquals(listOf(watch.rkey, edge.rkey, "3kphone", "3kbike").toSet(), members.toSet(), "the first recording is kept")
        assertEquals(4, members.size)
    }

    /** The AppView hasn't said yet that the ride is part of a combined activity, queued or just sent. */
    @Test
    fun aSecondRecordingJoinsTheCombinedActivityTheFirstStarted() = runTest {
        val s = pds.session()
        val watch = s.activities.publish(draft("Lunch loop"))
        val logged = own(watch)
        val phone = draft("Phone", start = "2026-10-14T09:05:00Z", minutes = 50).copy(importBatch = "3kbatchaaaaaa", rkey = "3kphone")
        val bike = edgeDraft().copy(importBatch = "3kbatchbbbbbb", rkey = "3kbike")
        val first = s.manager.combine(logged, listOf(phone), rkey = "3kfirst", drain = false)

        pds.pdsUnreachable = true
        assertFailsWith<PendingWritesException> { s.manager.combine(logged, listOf(bike), rkey = "3ksecond", drain = false) }
        pds.pdsUnreachable = false

        assertEquals(first, s.manager.combine(logged, listOf(bike), rkey = "3ksecond", drain = false))
        assertEquals(0, s.outbox.drain())
        assertEquals(setOf(watch.rkey, "3kphone", "3kbike"), view(first).record.combined!!.members.map { it.rkey }.toSet())
    }

    @Test
    fun aCombineRunAgainListsItsRecordingOnce() = runTest {
        val s = pds.session()
        val (watch, edge) = s.two()
        val combined = s.manager.combine(view(watch), view(edge))
        val logged = own(combined)
        val phone = draft("Phone", start = "2026-10-14T09:05:00Z", minutes = 50).copy(importBatch = "3kbatchaaaaaa", rkey = "3kphone")

        repeat(2) {
            s.manager.combine(logged, listOf(phone), drain = false)
            assertEquals(0, s.outbox.drain())
        }

        val members = view(combined).record.combined!!.members.map { it.rkey }
        assertEquals(3, members.size)
        assertEquals(setOf(watch.rkey, edge.rkey, "3kphone"), members.toSet())
    }

    @Test
    fun anUnsentLoggedActivityIsRefused() = runTest {
        val s = pds.session()
        val watch = s.activities.publish(draft("Lunch loop"))

        assertFailsWith<IllegalArgumentException> { s.manager.combine(own(watch, cid = null), edgeDraft()) }
        assertEquals(1, stored[repo].orEmpty().keys.count { it.startsWith("${Nsid.FEED_ACTIVITY}/") }, "the import wasn't saved")
    }
}
