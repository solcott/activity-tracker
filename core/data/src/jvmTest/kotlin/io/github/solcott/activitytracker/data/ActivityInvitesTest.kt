package io.github.solcott.activitytracker.data

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.data.activity.PrivacySettings
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.data.db.UploadItemEntity
import io.github.solcott.activitytracker.data.invites.ActivityInvitesRepository
import io.github.solcott.activitytracker.data.invites.Incoming
import io.github.solcott.activitytracker.data.invites.copyOf
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDive
import io.github.solcott.activitytracker.lexicon.app.ActivityDiveRecorded
import io.github.solcott.activitytracker.lexicon.app.ActivityInviteDeclineRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityInviteRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.GetActivityInvite
import io.github.solcott.activitytracker.lexicon.app.InviteView
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.Length
import io.github.solcott.activitytracker.lexicon.app.PrivacyZone
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RecordedStart
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedDiveFigure
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.rkey
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.dataresult.Outcome
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonPrimitive

/**
 * Activity invites on the client (feed/activity-invites): adding and cancelling, the inbox and its declines, and the copy accepting makes.
 */
class ActivityInvitesTest {
    private val pds = FakeAthletePds()
    private val bob = Did("did:plc:bob")
    private val carol = Did("did:plc:carol")
    private val ride = AtUri.of(pds.did, Nsid.FEED_ACTIVITY, "3l2abcdefgh22")
    private val start = Instant.parse("2026-10-14T07:00:00Z")

    /** Carol's ride, as Bob's invite to it serves it: a route along the equator, with what isn't granted already left out. */
    private val carolsRide = AtUri.of(carol, Nsid.FEED_ACTIVITY, "3l2carolride2")
    private val carolsInvite = AtUri.of(carol, Nsid.FEED_ACTIVITY_INVITE, ActivityInviteRecord.rkey("3l2carolride2", pds.did))
    private val route = (0..30).map { 0.0 to it * 0.001 }

    private fun inviteView(uri: AtUri = carolsInvite) =
        InviteView(
            uri = uri,
            activity = carolsRide,
            inviter = ProfileViewBasic(did = carol, handle = Handle("carol.test")),
            record =
                ActivityRecord(
                    sport = Sport.RIDE,
                    startedAt = start,
                    elapsedTime = 3600,
                    createdAt = start,
                    title = "Morning ride",
                    distance = 3336,
                    elevationGain = 12,
                    maxSpeed = 9000,
                    utcOffset = 0,
                    polyline = TrackMath.encodePolyline(route.map { (lat, lon) -> sample(lat, lon) }),
                ),
            createdAt = start,
        )

    /**
     * The first inbox that loaded and matches [predicate]. The inbox `combine`s the read with this session's answers, which keeps only the
     * latest of each, so its loading state may never show.
     */
    private suspend fun ReceiveTurbine<Outcome<Incoming>>.awaitIncoming(predicate: (Incoming) -> Boolean = { true }): Incoming =
        (awaitUntil { it is Outcome.Data && predicate(it.data) } as Outcome.Data).data

    private fun sample(lat: Double, lon: Double) = LocationSample(lat, lon, null, null, null, start)

    private fun repository(s: FakeAthletePds.Session) =
        ActivityInvitesRepository(s.db, s.clients, s.activities, s.feed, Clock.System, Logger)

    @Test
    fun addingPutsAnInviteInSelfUnderItsKeyAndCancellingDeletesIt() = runTest {
        val s = pds.session()
        val invites = repository(s)
        invites.add(ride, ProfileViewBasic(did = bob, handle = Handle("bob.test")))
        assertEquals(0, s.drain())
        val key = "${Nsid.FEED_ACTIVITY_INVITE}/${ActivityInviteRecord.rkey("3l2abcdefgh22", bob)}"
        val record = pds.stored.getValue(Visibility.SELF).getValue(key)
        assertEquals(bob.value, record.getValue("invitee").jsonPrimitive.content)
        assertEquals(setOf(Visibility.SELF), pds.placesOf(Nsid.FEED_ACTIVITY_INVITE, ActivityInviteRecord.rkey("3l2abcdefgh22", bob)))

        invites.cancel(AtUri.of(pds.did, Nsid.FEED_ACTIVITY_INVITE, ActivityInviteRecord.rkey("3l2abcdefgh22", bob)))
        assertEquals(0, s.drain())
        assertNull(pds.stored[Visibility.SELF]?.get(key))
    }

    @Test
    fun anAddWhileOfflineIsListedAtOnceAndSentLater() = runTest {
        val s = pds.session()
        val invites = repository(s)
        pds.offline = true
        val added = invites.add(ride, ProfileViewBasic(did = bob, handle = Handle("bob.test")))
        assertEquals(1, s.drain(), "queued until the PDS answers")
        pds.offline = false
        // The AppView hasn't indexed it, and it isn't sent yet, but the owner's list shows it, pending.
        assertEquals(listOf(added), invites.invitees(ride))
        assertEquals(0, s.drain())
        val key = "${Nsid.FEED_ACTIVITY_INVITE}/${ActivityInviteRecord.rkey("3l2abcdefgh22", bob)}"
        assertEquals(bob.value, pds.stored.getValue(Visibility.SELF).getValue(key).getValue("invitee").jsonPrimitive.content)
    }

    @Test
    fun aCancelLeavesTheOwnersListAtOnce() = runTest {
        val s = pds.session()
        val invites = repository(s)
        val added = invites.add(ride, ProfileViewBasic(did = bob, handle = Handle("bob.test")))
        assertEquals(0, s.drain())
        pds.inviteesServed = listOf(added)
        invites.cancel(added.uri)
        assertEquals(emptyList(), invites.invitees(ride), "gone while the AppView still lists it, before it's sent")
        assertEquals(0, s.drain())
    }

    @Test
    fun aSessionThatCantWriteInvitesQueuesNothing() = runTest {
        val scope = "atproto transition:generic space:${Nsid.SPACE_ATHLETE}?collection=${Nsid.FEED_ACTIVITY}"
        val s = pds.session(scope = scope)
        val invites = repository(s)
        assertTrue(runCatching { invites.add(ride, ProfileViewBasic(did = bob, handle = Handle("bob.test"))) }.isFailure)
        assertTrue(runCatching { invites.decline(carolsInvite) }.isFailure)
        assertTrue(s.db.outbox().pending(pds.did.value).isEmpty())
    }

    @Test
    fun aGrantWithoutInvitesCantInvite() = runTest {
        val scope = "atproto transition:generic space:${Nsid.SPACE_ATHLETE}?collection=${Nsid.FEED_ACTIVITY}"
        val invites = repository(pds.session(scope = scope))
        assertFalse(invites.canInvite)
        assertFalse(invites.canDecline)
        assertTrue(repository(pds.session()).canInvite)
    }

    @Test
    fun aDeclineMovesTheInviteToDeclinedPrivately() = runTest {
        val s = pds.session()
        val invites = repository(s)
        pds.invitesServed = listOf(inviteView())
        assertEquals(listOf(carolsInvite), invites.incoming().pending.map { it.uri })

        invites.decline(carolsInvite)
        assertEquals(0, s.drain())
        val incoming = invites.incoming()
        assertEquals(emptyList(), incoming.pending)
        assertEquals(listOf(carolsInvite), incoming.declined.map { it.uri })
        val declines = pds.stored.getValue(Visibility.SELF).filterKeys { it.startsWith(Nsid.FEED_ACTIVITY_INVITE_DECLINE) }
        assertEquals(carolsInvite, AtJson.decodeFromJsonElement(ActivityInviteDeclineRecord.serializer(), declines.values.single()).subject)
        assertTrue(pds.stored[pds.repo].orEmpty().keys.none { it.startsWith(Nsid.FEED_ACTIVITY_INVITE_DECLINE) })
    }

    @Test
    fun theCopyHoldsOnlyWhatTheInviteGrantsAndNamesTheOriginal() = runTest {
        val s = pds.session()
        val invite =
            GetActivityInvite.Output(
                inviteView(),
                data =
                    ActivityStreamData(
                        time = listOf(0, 60),
                        distance = listOf(0, 300),
                        speed = listOf(5000, 5100),
                        laps = listOf(Lap(start = 0, elapsed = 60)),
                    ),
            )
        val uri = repository(s).accept(invite, VisibilityChoice(Visibility.PUBLIC), "Ride with Carol")
        s.drain()

        val record =
            AtJson.decodeFromJsonElement(
                ActivityRecord.serializer(),
                pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY}/${uri.rkey}"),
            )
        assertEquals(carolsRide, record.copyOf)
        assertEquals("Ride with Carol", record.title)
        assertEquals(3336L, record.distance)
        assertEquals(start, record.startedAt)
        assertNotNull(record.polyline)
        assertNull(record.avgHeartRate)
        assertNull(record.description)
        assertNull(record.media)
        assertNull(record.gear)
        val self = pds.stored[Visibility.SELF].orEmpty().keys
        assertTrue(self.none { it.startsWith(Nsid.FEED_ACTIVITY_TRACK) || it.startsWith(Nsid.FEED_SEGMENT_TRACK) }, "no track: $self")
    }

    /** feed/figure-corrections, Invite: the copy has the distance as corrected, as if its own, and says nothing of who typed it. */
    @Test
    fun theCopyOfACorrectedActivityCarriesNoMark() = runTest {
        val s = pds.session()
        val view = inviteView()
        val corrected = view.copy(record = view.record.copy(recordedDistance = 3000, typedFigures = listOf(TypedFigure.DISTANCE)))
        val uri = repository(s).accept(GetActivityInvite.Output(corrected), VisibilityChoice(Visibility.PUBLIC), null)
        s.drain()

        val stored = pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY}/${uri.rkey}")
        val record = AtJson.decodeFromJsonElement(ActivityRecord.serializer(), stored)
        assertEquals(3336L, record.distance)
        assertNull(record.recordedDistance)
        assertNull(record.typedFigures)
    }

    /** feed/length-editor: nor does the copy hold the lengths, or what the watch recorded. */
    @Test
    fun theCopyOfACorrectedSwimSaysNothingOfItsLengths() = runTest {
        val s = pds.session()
        val view = inviteView()
        val swum = view.record.copy(recordedDistance = 3000, recordedPoolLength = 2_286, typedFigures = listOf(TypedFigure.LENGTHS))
        val lengths = listOf(Length(start = 0, elapsed = 30))
        val data = ActivityStreamData(time = listOf(0, 30), distance = listOf(0, 2_500), lengths = lengths, recordedLengths = lengths)
        val copy = copyOf(GetActivityInvite.Output(view.copy(record = swum), data = data), null)
        assertNull(copy.streams?.lengths)
        assertNull(copy.streams?.recordedLengths)
        val uri = repository(s).accept(GetActivityInvite.Output(view.copy(record = swum)), VisibilityChoice(Visibility.PUBLIC), null)
        s.drain()
        val stored = pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY}/${uri.rkey}")
        val record = AtJson.decodeFromJsonElement(ActivityRecord.serializer(), stored)
        assertEquals(listOf<Any?>(null, null, null), record.run { listOf(recordedDistance, recordedPoolLength, typedFigures) })
    }

    /** feed/dive-editor: nor that a dive's figures were typed, or what its computer had. */
    @Test
    fun theCopyOfACompletedDiveCarriesNoMark() = runTest {
        val s = pds.session()
        val view = inviteView()
        val dive =
            ActivityDive(
                diveNumber = 212,
                typedFigures = listOf(TypedDiveFigure.DIVE_NUMBER),
                recorded = ActivityDiveRecorded(diveNumber = 14),
            )
        val dived = view.copy(record = view.record.copy(sport = Sport.DIVE, dive = dive))
        val uri = repository(s).accept(GetActivityInvite.Output(dived), VisibilityChoice(Visibility.PUBLIC), null)
        s.drain()
        val stored = pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY}/${uri.rkey}")
        val copy = AtJson.decodeFromJsonElement(ActivityRecord.serializer(), stored)
        assertEquals(Sport.DIVE, copy.sport)
        assertNull(copy.dive, "a copy holds none of the dive's figures")
    }

    @Test
    fun theCopysRouteIsTrimmedByTheInviteesOwnZones() = runTest {
        val s = pds.session()
        s.privacy.save(PrivacySettings(listOf(PrivacyZone(latitudeE7 = 0, longitudeE7 = 0, radiusMeters = 1000, label = "Home"))))
        val uri = repository(s).accept(GetActivityInvite.Output(inviteView()), VisibilityChoice(Visibility.PUBLIC), null)
        s.drain()

        val record =
            AtJson.decodeFromJsonElement(
                ActivityRecord.serializer(),
                pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY}/${uri.rkey}"),
            )
        val first = TrackMath.decodePolyline(assertNotNull(record.polyline)).first()
        // The stored center moves up to half the radius, so at least 500 m of the start is cut.
        assertTrue(first.lng > 0.004, "the start near home is cut: $first")
    }

    @Test
    fun acceptingFromDeclinedForgetsTheDecline() = runTest {
        val s = pds.session()
        val invites = repository(s)
        pds.invitesServed = listOf(inviteView())
        invites.decline(carolsInvite)
        invites.accept(GetActivityInvite.Output(inviteView()), VisibilityChoice(Visibility.PUBLIC), null)
        assertEquals(0, s.drain())
        assertTrue(pds.stored.getValue(Visibility.SELF).keys.none { it.startsWith(Nsid.FEED_ACTIVITY_INVITE_DECLINE) })
    }

    @Test
    fun acceptingAnInviteDeclinedEarlierDeletesTheStoredDecline() = runTest {
        val s = pds.session()
        val invites = repository(s)
        pds.invitesServed = listOf(inviteView())
        invites.decline(carolsInvite)
        assertEquals(0, s.drain())
        assertTrue(pds.stored.getValue(Visibility.SELF).keys.any { it.startsWith(Nsid.FEED_ACTIVITY_INVITE_DECLINE) })
        repository(s).accept(GetActivityInvite.Output(inviteView()), VisibilityChoice(Visibility.PUBLIC), null)
        assertEquals(0, s.drain())
        assertTrue(pds.stored.getValue(Visibility.SELF).keys.none { it.startsWith(Nsid.FEED_ACTIVITY_INVITE_DECLINE) })
    }

    @Test
    fun aDeclineStillQueuedShowsAsDeclinedAfterARestart() = runTest {
        val s = pds.session()
        pds.invitesServed = listOf(inviteView())
        pds.offline = true
        repository(s).decline(carolsInvite)
        pds.offline = false
        // A new repository, as after the app restarts: the queued decline still moves the invite.
        assertEquals(listOf(carolsInvite), repository(s).incoming().declined.map { it.uri })
    }

    @Test
    fun theInboxDropsAnAcceptedInviteBeforeTheAppViewIndexesTheCopy() = runTest {
        val s = pds.session()
        val invites = repository(s)
        pds.invitesServed = listOf(inviteView())
        invites.incomingOutcome().test(FLOW_TEST_TIMEOUT) {
            assertEquals(listOf(carolsInvite), awaitIncoming().pending.map { it.uri })

            invites.accept(GetActivityInvite.Output(inviteView()), VisibilityChoice(Visibility.PUBLIC), null)
            // The AppView still lists it, but the open inbox and every later read leave it out.
            val incoming = awaitIncoming { it.pending.isEmpty() }
            assertEquals(emptyList(), incoming.pending + incoming.declined)
        }
        assertEquals(emptyList(), invites.incoming().pending)
    }

    @Test
    fun theOpenInboxMovesAnInviteDeclinedOnAnotherScreen() = runTest {
        val s = pds.session()
        val invites = repository(s)
        pds.invitesServed = listOf(inviteView())
        invites.incomingOutcome().test(FLOW_TEST_TIMEOUT) {
            assertEquals(listOf(carolsInvite), awaitIncoming().pending.map { it.uri })

            invites.decline(carolsInvite)
            val incoming = awaitIncoming { it.declined.isNotEmpty() }
            assertEquals(emptyList(), incoming.pending)
            assertEquals(listOf(carolsInvite), incoming.declined.map { it.uri })
        }
    }

    @Test
    fun leavingTheGroupOnACopyClearsCopyOfThroughTheOutbox() = runTest {
        val s = pds.session()
        val uri = repository(s).accept(GetActivityInvite.Output(inviteView()), VisibilityChoice(Visibility.PUBLIC), "Ride")
        s.drain()
        val view =
            ActivityView(
                uri = uri,
                cid = Cid("bafyrecx"),
                author = ProfileViewBasic(did = pds.did, handle = Handle("alice.test")),
                record = ActivityRecord(sport = Sport.RIDE, startedAt = start, elapsedTime = 3600, createdAt = start, copyOf = carolsRide),
                likeCount = 0,
                commentCount = 0,
                indexedAt = start,
            )
        s.manager.leaveCopyGroup(view)
        val record =
            AtJson.decodeFromJsonElement(
                ActivityRecord.serializer(),
                pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY}/${uri.rkey}"),
            )
        assertNull(record.copyOf)
        assertEquals("Ride", record.title, "the rest of the record stays")
        val items = s.db.uploads().items(pds.did.value).first().filter { it.rkey == uri.rkey }
        assertEquals(UploadItemEntity.KIND_EDIT, items.last().kind, "listed in the upload queue like any edit")
    }

    private suspend fun FakeAthletePds.Session.drain() = outbox.drain()

    /** feed/time-correction, Invite: the copy starts at the corrected time and says nothing of its having been moved. */
    @Test
    fun theCopyOfAMovedActivityStartsAtItsCorrectedTimeAlone() = runTest {
        val s = pds.session()
        val view = inviteView()
        val moved = view.copy(record = view.record.copy(recordedStart = RecordedStart(at = Instant.parse("2000-01-01T00:10:00Z"))))
        val uri = repository(s).accept(GetActivityInvite.Output(moved), VisibilityChoice(Visibility.PUBLIC), null)
        s.drain()
        val stored = pds.stored.getValue(pds.repo).getValue("${Nsid.FEED_ACTIVITY}/${uri.rkey}")
        val record = AtJson.decodeFromJsonElement(ActivityRecord.serializer(), stored)
        assertEquals(view.record.startedAt, record.startedAt)
        assertNull(record.recordedStart)
    }
}
