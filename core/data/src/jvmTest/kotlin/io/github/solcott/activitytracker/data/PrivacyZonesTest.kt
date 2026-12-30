package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityEdit
import io.github.solcott.activitytracker.data.activity.PrivacySettings
import io.github.solcott.activitytracker.data.activity.PublishTrim
import io.github.solcott.activitytracker.data.activity.RouteTrim
import io.github.solcott.activitytracker.data.activity.SegmentedPolyline
import io.github.solcott.activitytracker.data.activity.StaleRoute
import io.github.solcott.activitytracker.data.activity.TooManyZonesException
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.data.activity.ZonesRead
import io.github.solcott.activitytracker.data.activity.ZonesUnreadableException
import io.github.solcott.activitytracker.data.activity.zonesOutcome
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityDetailsRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.PrivacyZone
import io.github.solcott.activitytracker.lexicon.app.PrivacyZonesRecord
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.RouteTrimRecord
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.location.Gpx
import io.github.solcott.activitytracker.location.LocationSample
import io.github.solcott.activitytracker.location.TrackMath
import io.github.solcott.dataresult.DataError
import io.github.solcott.dataresult.Origin
import io.github.solcott.dataresult.Outcome
import io.github.solcott.dataresult.dataOrNull
import io.ktor.http.HttpStatusCode
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject

/**
 * Privacy zones (`profile/privacy-zones`): stored in `self`, trimmed into every polyline as it's written, at every visibility, and trimmed
 * again from each activity's track when they change. The fake PDS holds Alice's repo and tier spaces.
 */
class PrivacyZonesTest {
    private val pds = FakeAthletePds()
    private val start = Instant.parse("2026-10-14T07:00:00Z")

    /** About 3.3 km east along the equator from (0, 0), a point every 11 m. */
    private val route =
        (0..300).map { LocationSample(0.0, it * 0.0001, null, speed = null, accuracy = 5.0, time = start + (it * 4).seconds) }

    /** A 200 m zone around the route's start, stored as is (no offset), as another device would have saved it. */
    private val home = PrivacyZone(latitudeE7 = 0, longitudeE7 = 0, radiusMeters = 200, label = "Home")

    private fun draft(choice: VisibilityChoice = VisibilityChoice.PUBLIC, points: List<LocationSample> = route) =
        ActivityDraft(
                type = ActivityType(Sport.RUN),
                title = "Run",
                description = null,
                startedAt = start,
                elapsed = 20.minutes,
                distanceMeters = 3336.0,
                route = points,
                gpx = Gpx.write("Run", Sport.RUN, points).encodeToByteArray(),
            )
            .withVisibility(choice)

    private fun stored(rkey: String, at: String = pds.repo): ActivityRecord =
        AtJson.decodeFromJsonElement(ActivityRecord.serializer(), pds.stored.getValue(at).getValue("${Nsid.FEED_ACTIVITY}/$rkey"))

    /** Meters from (0, 0) to the polyline's first point. */
    private fun startOf(polyline: String?): Double {
        val (lat, lon) = TrackMath.decodePolyline(assertNotNull(polyline)).first()
        return TrackMath.distanceMeters(0.0, 0.0, lat, lon)
    }

    private fun details(rkey: String, at: String): ActivityDetailsRecord? =
        pds.stored[at]?.get("${Nsid.FEED_ACTIVITY_DETAILS}/$rkey")?.let {
            AtJson.decodeFromJsonElement(ActivityDetailsRecord.serializer(), it)
        }

    /** Public, with the map at Only me. */
    private val hiddenMap = VisibilityChoice.PUBLIC.withCategory(DetailCategory.MAP, Visibility.SELF)

    private fun zonesRecord(): PrivacyZonesRecord? =
        pds.stored[Visibility.SELF]?.get("${Nsid.ACTOR_PRIVACY_ZONES}/self")?.let {
            AtJson.decodeFromJsonElement(PrivacyZonesRecord.serializer(), it)
        }

    private fun marker(): String? =
        pds.stored[Visibility.SELF]?.get("${Nsid.ACTOR_ROUTE_TRIM}/self")?.let {
            AtJson.decodeFromJsonElement(RouteTrimRecord.serializer(), it).revision
        }

    private fun view(uri: AtUri) =
        ActivityView(
            uri = uri,
            cid = Cid("bafyrecx"),
            author = ProfileViewBasic(did = pds.did, handle = Handle("alice.test")),
            record = ActivityRecord(sport = Sport.RUN, startedAt = start, elapsedTime = 1200, createdAt = Clock.System.now()),
            likeCount = 0,
            commentCount = 0,
            indexedAt = Clock.System.now(),
        )

    // Storing and reading zones

    @Test
    fun noRecordMeansNoZonesAndAnUntrimmedRoute() = runTest {
        val s = pds.session()
        assertEquals(RouteTrim.Known(PrivacySettings.NONE, null), s.privacy.forPublish().trim)

        val uri = s.activities.publish(draft())
        assertTrue(startOf(stored(uri.rkey!!).polyline) < 1)
    }

    @Test
    fun zonesAreSavedInTheSelfSpaceOnly() = runTest {
        pds.session().privacy.save(PrivacySettings(listOf(home), hideEndsMeters = 400))

        assertEquals(setOf(Visibility.SELF), pds.placesOf(Nsid.ACTOR_PRIVACY_ZONES, "self"))
        assertEquals(listOf(home), zonesRecord()?.zones)
        assertEquals(400, zonesRecord()?.hideEndsMeters)
        assertTrue(pds.stored[pds.repo].orEmpty().keys.none { it.startsWith(Nsid.ACTOR_PRIVACY_ZONES) })
    }

    @Test
    fun savingKeepsFieldsAnotherVersionWrote() = runTest {
        // data/outbox: a field this version doesn't know, on the record and on a zone, survives a save from the settings.
        val stored = AtJson.encodeToJsonElement(PrivacyZonesRecord.serializer(), PrivacyZonesRecord(revision = "3l", zones = listOf(home)))
        val zone = buildJsonObject {
            home.let { AtJson.encodeToJsonElement(PrivacyZone.serializer(), it) }.jsonObject.forEach { (k, v) -> put(k, v) }
            put("shape", JsonPrimitive("circle"))
        }
        pds.stored.getOrPut(Visibility.SELF) { mutableMapOf() }["${Nsid.ACTOR_PRIVACY_ZONES}/self"] =
            JsonObject(stored.jsonObject + ("future" to JsonPrimitive("kept")) + ("zones" to JsonArray(listOf(zone))))

        val s = pds.session()
        s.privacy.add(latitude = 1.0, longitude = 0.0, radiusMeters = 200, label = "Work")

        val saved = assertNotNull(pds.stored[Visibility.SELF]?.get("${Nsid.ACTOR_PRIVACY_ZONES}/self"))
        assertEquals(JsonPrimitive("kept"), saved["future"])
        assertEquals(JsonPrimitive("circle"), saved["zones"]!!.jsonArray[0].jsonObject["shape"])
        assertEquals(2, saved["zones"]!!.jsonArray.size)
    }

    @Test
    fun anotherDeviceTrimsByTheSavedZones() = runTest {
        pds.session().privacy.save(PrivacySettings(listOf(home)))

        val uri = pds.session().activities.publish(draft())
        assertTrue(startOf(stored(uri.rkey!!).polyline) >= 199)
    }

    @Test
    fun aRecordThatDoesntDecodeIsUnknown() = runTest {
        pds.stored.getOrPut(Visibility.SELF) { mutableMapOf() }["${Nsid.ACTOR_PRIVACY_ZONES}/self"] = buildJsonObject {
            put("zones", JsonPrimitive("home"))
        }

        assertIs<RouteTrim.Unknown>(pds.session().privacy.forPublish().trim)
    }

    @Test
    fun aFailedReadFallsBackToTheLastRead() = runTest {
        val s = pds.session()
        s.privacy.save(PrivacySettings(listOf(home)))
        pds.offline = true

        val trim = s.privacy.forPublish().trim
        assertEquals(listOf(home), assertIs<RouteTrim.Known>(trim).settings.zones)
    }

    @Test
    fun aSessionWithoutTheSpaceScopeDoesntKnowTheZones() = runTest {
        pds.session().privacy.save(PrivacySettings(listOf(home)))

        val old = pds.session(scope = "atproto transition:generic")
        val trim = old.privacy.forPublish()
        assertIs<RouteTrim.Unknown>(trim.trim, "zones saved by another session may exist, and this one can't read them")
        assertIs<ZonesRead.Unreadable>(old.privacy.refresh())

        // No track: writing one needs the self space this session can't use.
        val uri = old.activities.publish(draft().copy(gpx = null))
        old.activities.sync()
        assertNull(stored(uri.rkey!!).polyline, "never an untrimmed route")
    }

    @Test
    fun aPdsWithoutSpacesHasNoZones() = runTest {
        pds.spacesSupported = false
        val s = pds.session()
        s.clients.resolveSpacesSupport()

        assertEquals(RouteTrim.Known(PrivacySettings.NONE, null), s.privacy.forPublish().trim)
        val uri = s.activities.publish(draft().copy(gpx = null))
        s.activities.sync()
        assertTrue(startOf(stored(uri.rkey!!).polyline) < 1, "nothing to hide: zones can't be stored on this PDS")
    }

    @Test
    fun aSaveOfflineFailsAndKeepsTheEarlierZones() = runTest {
        val s = pds.session()
        s.privacy.save(PrivacySettings(listOf(home)))
        pds.offline = true

        assertFails { s.privacy.save(PrivacySettings.NONE) }
        pds.offline = false
        assertEquals(listOf(home), assertIs<ZonesRead.Known>(s.privacy.refresh()).trim.settings.zones)
        val uri = s.activities.publish(draft())
        assertTrue(startOf(stored(uri.rkey!!).polyline) >= 199)
    }

    @Test
    fun aRadiusOutOfRangeIsClamped() = runTest {
        pds.stored.getOrPut(Visibility.SELF) { mutableMapOf() }["${Nsid.ACTOR_PRIVACY_ZONES}/self"] =
            AtJson.encodeToJsonElement(
                PrivacyZonesRecord.serializer(),
                PrivacyZonesRecord(revision = "3l2aaaaaaaa22", zones = listOf(home.copy(radiusMeters = 5))),
            ) as JsonObject

        val zones = assertIs<RouteTrim.Known>(pds.session().privacy.forPublish().trim).settings.zones
        assertEquals(200, zones.single().radiusMeters)
    }

    @Test
    fun anAddedZoneIsOffsetAndThePointChosenIsNeverStored() = runTest {
        val s = pds.session()
        s.privacy.random = Random(7)
        s.privacy.add(latitude = 51.5, longitude = -0.12, radiusMeters = 400, label = "Home")

        val zone = zonesRecord()!!.zones!!.single()
        val distance = TrackMath.distanceMeters(51.5, -0.12, zone.latitudeE7 / 1e7, zone.longitudeE7 / 1e7)
        assertTrue(distance <= 200.0, "was $distance")
        assertTrue(distance > 0.0)
        assertFalse("515000000" in pds.stored.toString(), "the point chosen is in no record")
    }

    @Test
    fun anEleventhZoneIsRefused() = runTest {
        val s = pds.session()
        s.privacy.save(PrivacySettings(List(10) { home.copy(latitudeE7 = it * 1_000_000) }))

        assertFailsWith<TooManyZonesException> { s.privacy.add(10.0, 10.0, 400) }
        assertEquals(10, zonesRecord()!!.zones!!.size)
    }

    // Reading for the zones screen

    @Test
    fun zonesThatCantBeReadSayWhy() = runTest {
        val s = pds.session()
        // The fake PDS answers every request with a server error while offline.
        pds.offline = true

        val reason = assertIs<ZonesRead.Unreadable>(s.privacy.refresh()).reason
        assertEquals("InternalServerError", assertIs<DataError.Api>(reason).code)
        assertEquals(listOf(Outcome.Loading, Outcome.Error(reason, Origin.Network)), s.privacy.zonesOutcome().toList())
        assertFailsWith<ZonesUnreadableException> { s.privacy.add(10.0, 10.0, 400) }
    }

    @Test
    fun aRecordThatDoesntDecodeIsUnreadable() = runTest {
        pds.stored.getOrPut(Visibility.SELF) { mutableMapOf() }["${Nsid.ACTOR_PRIVACY_ZONES}/self"] = buildJsonObject {
            put("zones", JsonPrimitive("not a list"))
        }

        assertEquals(ZonesRead.Unreadable(DataError.Serialization), pds.session().privacy.refresh())
    }

    @Test
    fun aFailedReadAfterOneThisSessionAnswersTheEarlierZones() = runTest {
        val s = pds.session()
        s.privacy.save(PrivacySettings(listOf(home)))
        pds.offline = true

        assertEquals(listOf(home), assertIs<ZonesRead.Known>(s.privacy.refresh()).trim.settings.zones)
    }

    // Trimming on write

    @Test
    fun publicAndOnlyMeActivitiesAreTrimmed() = runTest {
        val s = pds.session()
        s.privacy.save(PrivacySettings(listOf(home)))

        val public = s.activities.publish(draft())
        val onlyMe = s.activities.publish(draft(VisibilityChoice(Visibility.SELF)))

        assertTrue(startOf(stored(public.rkey!!).polyline) >= 199)
        assertTrue(startOf(stored(onlyMe.rkey!!, Visibility.SELF).polyline) >= 199)
    }

    @Test
    fun trimmingLeavesTotalsAndTheFullTrack() = runTest {
        val s = pds.session()
        s.privacy.save(PrivacySettings(listOf(home), hideEndsMeters = 400))

        val uri = s.activities.publish(draft())
        val record = stored(uri.rkey!!)
        assertEquals(3336L, record.distance)
        val track = s.tracks.read(uri)?.path()
        assertEquals(route.size, track?.size, "the track in self keeps every point")
        assertEquals(0.0, track!!.first().longitude, 1e-9)
    }

    @Test
    fun theOwnRouteSaysWhenItCantBeReadRatherThanNone() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        val other = AtUri.of(pds.did, Nsid.FEED_ACTIVITY, "3knotrack")

        assertEquals(route.size, s.activities.ownRouteOutcome(uri).last().dataOrNull()?.size)
        assertEquals(Outcome.Data(null, Origin.Network), s.activities.ownRouteOutcome(other).last(), "no track is an answer")
        pds.offline = true
        assertIs<Outcome.Error>(s.activities.ownRouteOutcome(uri).last(), "not taken for no track")
        assertNull(s.tracks.read(uri), "the read that never throws still answers null")
    }

    @Test
    fun aFullyHiddenRouteHasNoPolyline() = runTest {
        val s = pds.session()
        s.privacy.save(PrivacySettings(hideEndsMeters = 1600))

        // 2.8 km: shorter than the 3.2 km hidden from its two ends.
        val uri = s.activities.publish(draft(points = route.take(251)))
        assertNull(stored(uri.rkey!!).polyline)
    }

    @Test
    fun publishedBeforeTheZonesAreReadItHasNoPolylineUntilTheyAre() = runTest {
        pds.session().privacy.save(PrivacySettings(listOf(home)))
        val s = pds.session()
        pds.offline = true

        val uri = s.activities.publish(draft())
        pds.offline = false
        s.activities.sync()

        val polyline = stored(uri.rkey!!).polyline
        assertTrue(startOf(polyline) >= 199)
        assertTrue(pds.writes.count { it == "put ${pds.repo} ${Nsid.FEED_ACTIVITY}/${uri.rkey}" } >= 1)
    }

    @Test
    fun anEditAfterAQueuedReTrimKeepsTheTrimmedPolyline() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        s.privacy.save(PrivacySettings(listOf(home)))
        // A server error, so the re-trim stays queued rather than rejected.
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        pds.failPutsStatus = HttpStatusCode.InternalServerError
        s.activities.repairRoutes()
        pds.failPutsOf = null

        s.manager.edit(view(uri), ActivityEdit(title = "Renamed", description = "", diveSite = null, media = emptyList()))
        val record = stored(uri.rkey!!)
        assertEquals("Renamed", record.title)
        assertTrue(startOf(record.polyline) >= 199)
    }

    // Batches and concurrent publishes

    @Test
    fun aPublishOutsideABatchReadsTheZonesForItself() = runTest {
        val s = pds.session()
        val entered = CompletableDeferred<Unit>()
        val done = CompletableDeferred<Unit>()
        val batch = async {
            s.privacy.withReadOnce {
                entered.complete(Unit)
                done.await()
            }
        }
        entered.await()

        pds.session().privacy.save(PrivacySettings(listOf(home)))
        val outside = s.privacy.forPublish()
        done.complete(Unit)
        batch.await()

        assertEquals(listOf(home), assertIs<RouteTrim.Known>(outside.trim).settings.zones, "not the batch's read from before the save")
    }

    @Test
    fun anUnreadPublishOutsideABatchIsStaleWhateverTheBatchRead() = runTest {
        val s = pds.session()
        val entered = CompletableDeferred<Unit>()
        val done = CompletableDeferred<Unit>()
        val batch = async {
            s.privacy.withReadOnce {
                entered.complete(Unit)
                done.await()
            }
        }
        entered.await()

        pds.offline = true
        s.activities.publish(draft())
        done.complete(Unit)
        batch.await()

        assertTrue(s.privacy.hasStale(), "trimmed by the last read, not a fresh one: trimmed again once the zones are read")
    }

    @Test
    fun aZoneSavedMidBatchTrimsItsLaterPublishes() = runTest {
        val s = pds.session()
        val uri =
            s.privacy.withReadOnce {
                s.privacy.save(PrivacySettings(listOf(home)))
                s.activities.publish(draft())
            }

        assertTrue(startOf(stored(uri.rkey!!).polyline) >= 199)
    }

    @Test
    fun aSaveDuringAPublishMakesItStale() = runTest {
        val s = pds.session()
        val segments = segmentsOf(s.clients)
        segments.prefs.save(true)
        val trim = s.privacy.forPublish()
        assertTrue(trim.fresh)

        s.privacy.save(PrivacySettings(listOf(home)))
        val uri = AtUri.of(pds.did, Nsid.FEED_ACTIVITY, "3l2aaaaaaab22")
        val published = s.privacy.published(uri, Visibility.PUBLIC, Visibility.PUBLIC, route, trim)
        segments.tracks.put(uri, route, published)

        assertFalse(published.fresh)
        assertTrue(segments.tracks.takeStale(), "its segment track is swept to the saved zones")
        val latest = assertIs<ZonesRead.Known>(s.privacy.refresh()).trim
        assertEquals(
            listOf(StaleRoute(uri, Visibility.PUBLIC, Visibility.PUBLIC, trim.trim)),
            s.privacy.takeStale(latest),
            "kept without its route's points",
        )
    }

    @Test
    fun aBatchPublishedWhileTheZonesCantBeReadIsReTrimmedOnceTheyAre() = runTest {
        pds.session().privacy.save(PrivacySettings(listOf(home)))
        val s = pds.session()
        pds.offline = true

        val uris = s.privacy.withReadOnce { (0 until 3).map { s.activities.publish(draft()) } }
        assertTrue(s.privacy.hasStale())
        pds.offline = false
        // Re-trimmed before the outbox is sent, so each route comes from its still-queued track.
        s.activities.sync()

        for (uri in uris) assertTrue(startOf(stored(uri.rkey!!).polyline) >= 199, "$uri is trimmed by the zones read now")
        assertFalse(s.privacy.hasStale())
    }

    @Test
    fun aStaleRouteWhoseTrackWasSentIsReadBackFromThePds() = runTest {
        pds.session().privacy.save(PrivacySettings(listOf(home)))
        val s = pds.session()
        pds.offline = true
        val uri = s.activities.publish(draft())
        pds.offline = false
        s.outbox.drain()
        assertNull(stored(uri.rkey!!).polyline, "sent without a polyline: the zones weren't read")

        s.routes.trimStale()

        assertTrue(startOf(stored(uri.rkey!!).polyline) >= 199)
        assertFalse(s.privacy.hasStale())
    }

    @Test
    @Suppress("InjectDispatcher") // Real threads on purpose: the race needs them.
    fun staleRoutesPublishedWhileTakenAreEachTakenOnce() = runTest {
        val s = pds.session()
        val latest = RouteTrim.Known(PrivacySettings(listOf(home)), "3l2aaaaaaaa22")
        val unread = PublishTrim(RouteTrim.Unknown, fresh = false)
        val taken = mutableListOf<String>()

        withContext(Dispatchers.Default) {
            val publishers =
                (0 until 500).map { i ->
                    launch {
                        s.privacy.published(
                            AtUri.of(pds.did, Nsid.FEED_ACTIVITY, "r$i"),
                            Visibility.PUBLIC,
                            Visibility.PUBLIC,
                            route,
                            unread,
                        )
                    }
                }
            while (publishers.any { it.isActive }) {
                taken += s.privacy.takeStale(latest).map { it.uri.rkey!! }
                yield()
            }
            publishers.joinAll()
        }
        taken += s.privacy.takeStale(latest).map { it.uri.rkey!! }

        assertEquals((0 until 500).map { "r$it" }.sorted(), taken.sorted())
    }

    // Trimming again when zones change

    @Test
    fun addingAZoneReTrimsEveryVisibility() = runTest {
        val s = pds.session()
        val public = s.activities.publish(draft())
        val onlyMe = s.activities.publish(draft(VisibilityChoice(Visibility.SELF)))
        val before = stored(public.rkey!!)

        val revision = s.privacy.save(PrivacySettings(listOf(home))).let { zonesRecord()!!.revision }
        pds.session().activities.repairRoutes()

        val after = stored(public.rkey!!)
        assertTrue(startOf(after.polyline) >= 199)
        assertTrue(startOf(stored(onlyMe.rkey!!, Visibility.SELF).polyline) >= 199)
        assertEquals(before.copy(polyline = after.polyline), after, "only the polyline changes")
        assertEquals(revision, marker())
    }

    @Test
    fun removingAZoneRestoresTheRoute() = runTest {
        val s = pds.session()
        s.privacy.save(PrivacySettings(listOf(home)))
        val uri = s.activities.publish(draft())

        s.privacy.save(PrivacySettings.NONE)
        s.activities.repairRoutes()

        assertEquals(ActivityDraft.polylineOf(route)?.polyline, stored(uri.rkey!!).polyline)
    }

    @Test
    fun aSingleRouteBreaksWhereItLostItsPositionAfterTrimming() = runTest {
        // The run loses its position for 550 m and resumes 6 minutes later.
        val gapped = route.take(150) + route.drop(200).map { it.copy(time = it.time + 6.minutes) }
        val s = pds.session()
        s.privacy.save(PrivacySettings(listOf(home)))
        val uri = s.activities.publish(draft(points = gapped))
        assertEquals(1, stored(uri.rkey!!).polylineGaps?.size, "trimmed at home, then broken at the gap")

        s.privacy.save(PrivacySettings.NONE)
        s.activities.repairRoutes()
        assertEquals(ActivityDraft.polylineOf(gapped)?.gaps, stored(uri.rkey!!).polylineGaps)
        assertEquals(1, stored(uri.rkey!!).polylineGaps?.size)
    }

    @Test
    fun aReTrimKeepsAHiddenMapInItsTier() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft(hiddenMap))
        assertNull(stored(uri.rkey!!).polyline)

        s.privacy.save(PrivacySettings(listOf(home)))
        s.activities.repairRoutes()

        assertNull(stored(uri.rkey!!).polyline, "the public record never gets the hidden map")
        assertNull(stored(uri.rkey!!).polylineGaps)
        assertTrue(startOf(details(uri.rkey!!, Visibility.SELF)?.polyline) >= 199, "the Only-me details record is trimmed again")
    }

    @Test
    fun aStaleReTrimKeepsAHiddenMapInItsTier() = runTest {
        pds.session().privacy.save(PrivacySettings(listOf(home)))
        val s = pds.session()
        pds.offline = true
        val uri = s.activities.publish(draft(hiddenMap))
        pds.offline = false

        s.activities.sync()

        assertNull(stored(uri.rkey!!).polyline, "the public record never gets the hidden map")
        assertTrue(startOf(details(uri.rkey!!, Visibility.SELF)?.polyline) >= 199)
    }

    @Test
    fun aReTrimTakesAHiddenMapOffThePublicRecord() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft(hiddenMap))
        // As an earlier sweep left it: the map on the public record too.
        val leaked = stored(uri.rkey!!).copy(polyline = details(uri.rkey!!, Visibility.SELF)?.polyline)
        pds.stored.getValue(pds.repo)["${Nsid.FEED_ACTIVITY}/${uri.rkey}"] =
            AtJson.encodeToJsonElement(ActivityRecord.serializer(), leaked) as JsonObject

        s.privacy.save(PrivacySettings(listOf(home)))
        s.activities.repairRoutes()

        assertNull(stored(uri.rkey!!).polyline)
        assertTrue(startOf(details(uri.rkey!!, Visibility.SELF)?.polyline) >= 199)
    }

    @Test
    fun aManualEntryIsNotRewritten() = runTest {
        val s = pds.session()
        val manual = s.activities.publish(draft(points = emptyList()).copy(gpx = null))
        val writesBefore = pds.writes.count { it.endsWith("${Nsid.FEED_ACTIVITY}/${manual.rkey}") }

        s.privacy.save(PrivacySettings(listOf(home)))
        s.activities.repairRoutes()

        assertEquals(writesBefore, pds.writes.count { it.endsWith("${Nsid.FEED_ACTIVITY}/${manual.rkey}") })
        assertNotNull(marker())
    }

    @Test
    fun anInterruptedReTrimFinishesInALaterSession() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft())
        s.privacy.save(PrivacySettings(listOf(home)))

        // Refused for good (data/outbox): the rewrite is kept as rejected, and a rejected rewrite isn't a sent one.
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        s.activities.repairRoutes()
        assertNull(marker(), "not marked done while a rewrite is unsent")
        assertNotNull(s.db.outbox().pending(pds.did.value).single { it.collection == Nsid.FEED_ACTIVITY }.rejectedAt)
        pds.failPutsOf = null

        val later = pds.session()
        later.activities.repairRoutes()
        assertTrue(startOf(stored(uri.rkey!!).polyline) >= 199)
        assertEquals(zonesRecord()!!.revision, marker())
    }

    @Test
    fun aFinishedReTrimIsntRunAgain() = runTest {
        val s = pds.session()
        s.activities.publish(draft())
        s.privacy.save(PrivacySettings(listOf(home)))
        s.activities.repairRoutes()
        val writes = pds.writes.size

        pds.session().activities.repairRoutes()
        assertEquals(writes, pds.writes.size)
    }

    // Rebuilding when the polyline detail changes (feed/route-line-detail)

    /** [route] wiggling 3 m either side of the equator: a 5 m polyline is two points, a 2 m one keeps the wiggles. */
    private val wiggly = route.mapIndexed { i, p -> p.copy(latitude = if (i % 2 == 0) 0.000027 else -0.000027) }

    private fun markerRecord(): RouteTrimRecord? =
        pds.stored[Visibility.SELF]?.get("${Nsid.ACTOR_ROUTE_TRIM}/self")?.let {
            AtJson.decodeFromJsonElement(RouteTrimRecord.serializer(), it)
        }

    /** Makes [rkey]'s public polyline the 5 m one an older app wrote, and the marker [marker], as an older app left them. */
    private fun asBuiltByAnOlderApp(rkey: String, points: List<LocationSample>, marker: RouteTrimRecord?) {
        val coarse = TrackMath.encodePolyline(TrackMath.simplify(points, 5.0))
        pds.stored.getValue(pds.repo)["${Nsid.FEED_ACTIVITY}/$rkey"] =
            AtJson.encodeToJsonElement(ActivityRecord.serializer(), stored(rkey).copy(polyline = coarse)) as JsonObject
        val self = pds.stored.getValue(Visibility.SELF)
        if (marker == null) self.remove("${Nsid.ACTOR_ROUTE_TRIM}/self")
        else self["${Nsid.ACTOR_ROUTE_TRIM}/self"] = AtJson.encodeToJsonElement(RouteTrimRecord.serializer(), marker) as JsonObject
    }

    @Test
    fun anOlderDetailIsRebuiltOnceAtTheSameZones() = runTest {
        val s = pds.session()
        s.privacy.save(PrivacySettings(listOf(home)))
        val uri = s.activities.publish(draft(points = wiggly))
        s.activities.repairRoutes()
        val trimmed = stored(uri.rkey!!).polyline
        val revision = zonesRecord()!!.revision
        asBuiltByAnOlderApp(
            uri.rkey!!,
            TrackMath.simplify(wiggly, 5.0),
            RouteTrimRecord(revision = revision, updatedAt = Clock.System.now()),
        )
        val segmentTrackWrites = pds.writes.count { Nsid.FEED_SEGMENT_TRACK in it }

        pds.session().activities.repairRoutes()

        assertEquals(trimmed, stored(uri.rkey!!).polyline, "rebuilt from the track, trimmed by the same zones")
        assertTrue(startOf(stored(uri.rkey!!).polyline) >= 199)
        assertEquals(
            RouteTrimRecord(revision = revision, updatedAt = markerRecord()!!.updatedAt, lineVersion = SegmentedPolyline.LINE_VERSION),
            markerRecord(),
        )
        assertEquals(segmentTrackWrites, pds.writes.count { Nsid.FEED_SEGMENT_TRACK in it }, "segment tracks are left alone")

        val writes = pds.writes.size
        pds.session().activities.repairRoutes()
        assertEquals(writes, pds.writes.size, "done once")
    }

    @Test
    fun anAthleteWhoNeverSavedZonesIsRebuiltToo() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft(points = wiggly))
        val fine = stored(uri.rkey!!).polyline
        asBuiltByAnOlderApp(uri.rkey!!, wiggly, marker = null)

        pds.session().activities.repairRoutes()

        assertEquals(fine, stored(uri.rkey!!).polyline)
        assertEquals(ActivityDraft.polylineOf(wiggly)?.polyline, fine)
        val marker = assertNotNull(markerRecord())
        assertNull(marker.revision, "no zones were ever saved")
        assertEquals(SegmentedPolyline.LINE_VERSION, marker.lineVersion)
    }

    @Test
    fun anOlderAppsReTrimMakesTheNextSessionRebuild() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft(points = wiggly))
        s.privacy.save(PrivacySettings(listOf(home)))
        s.activities.repairRoutes()
        val trimmed = stored(uri.rkey!!).polyline
        // The other device finished a re-trim and wrote its marker without the detail.
        asBuiltByAnOlderApp(
            uri.rkey!!,
            TrackMath.simplify(wiggly, 5.0),
            RouteTrimRecord(revision = zonesRecord()!!.revision, updatedAt = Clock.System.now()),
        )

        pds.session().activities.repairRoutes()

        assertEquals(trimmed, stored(uri.rkey!!).polyline)
    }

    @Test
    fun anInterruptedRebuildLeavesTheOlderMarker() = runTest {
        val s = pds.session()
        val uri = s.activities.publish(draft(points = wiggly))
        val old = RouteTrimRecord(updatedAt = Instant.parse("2026-10-01T00:00:00Z"))
        asBuiltByAnOlderApp(uri.rkey!!, wiggly, old)

        val later = pds.session()
        pds.failPutsOf = Nsid.FEED_ACTIVITY
        later.activities.repairRoutes()
        assertEquals(old, markerRecord(), "not marked done while a rewrite is unsent")
        pds.failPutsOf = null

        pds.session().activities.repairRoutes()
        assertEquals(ActivityDraft.polylineOf(wiggly)?.polyline, stored(uri.rkey!!).polyline)
        assertEquals(SegmentedPolyline.LINE_VERSION, markerRecord()?.lineVersion)
    }

    private suspend fun assertFails(block: suspend () -> Unit) {
        val failed = runCatching { block() }.isFailure
        assertTrue(failed, "expected a failure")
    }
}
