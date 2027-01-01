package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocals
import app.cash.turbine.ReceiveTurbine
import co.touchlab.kermit.Logger
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.detail.CombinePickerScreen
import io.github.solcott.activitytracker.app.edit.DetailsEvent
import io.github.solcott.activitytracker.app.edit.EditActivityEvent
import io.github.solcott.activitytracker.app.edit.EditActivityPresenter
import io.github.solcott.activitytracker.app.edit.EditActivityScreen
import io.github.solcott.activitytracker.app.edit.EditActivityState
import io.github.solcott.activitytracker.app.edit.EditMedia
import io.github.solcott.activitytracker.app.edit.EditPart
import io.github.solcott.activitytracker.app.edit.PhotoDescriptionsEvent
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.record.ActivityTypeChoices
import io.github.solcott.activitytracker.app.record.ActivityTypeEvent
import io.github.solcott.activitytracker.app.record.CragEvent
import io.github.solcott.activitytracker.app.record.CragSource
import io.github.solcott.activitytracker.app.record.DiveEvent
import io.github.solcott.activitytracker.app.record.DiveFigure
import io.github.solcott.activitytracker.app.record.EntryEvent
import io.github.solcott.activitytracker.app.record.EntryFigure
import io.github.solcott.activitytracker.app.record.EntryTexts
import io.github.solcott.activitytracker.app.record.GearChoices
import io.github.solcott.activitytracker.app.record.GearEvent
import io.github.solcott.activitytracker.app.record.LengthsEvent
import io.github.solcott.activitytracker.app.record.PoolEvent
import io.github.solcott.activitytracker.app.record.PoolKind
import io.github.solcott.activitytracker.app.record.SetsEvent
import io.github.solcott.activitytracker.app.record.TicksEvent
import io.github.solcott.activitytracker.app.record.TicksTexts
import io.github.solcott.activitytracker.app.record.VenueEvent
import io.github.solcott.activitytracker.app.record.VenueNearby
import io.github.solcott.activitytracker.app.site.CreateRouteScreen
import io.github.solcott.activitytracker.app.site.PickedRoute
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.visibility.VisibilityEvent
import io.github.solcott.activitytracker.data.activity.ActivityDefaults
import io.github.solcott.activitytracker.data.activity.ActivityManager
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.BlueskyPostOperation
import io.github.solcott.activitytracker.data.activity.BlueskyPosting
import io.github.solcott.activitytracker.data.activity.ManualEntryRule
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.PhotoReminderSetting
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.TicksChange
import io.github.solcott.activitytracker.data.activity.cid
import io.github.solcott.activitytracker.data.activity.testFormy
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.clubs.ClubPrefsRepository
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.gear.GearRepository
import io.github.solcott.activitytracker.data.invites.ActivityInvitesRepository
import io.github.solcott.activitytracker.data.sites.RouteRepository
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.sites.VenuePicks
import io.github.solcott.activitytracker.data.sport.RecentActivityTypes
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import io.github.solcott.activitytracker.lexicon.app.RouteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.SubSport
import io.github.solcott.activitytracker.lexicon.app.TickResult
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.PlaceLocator
import io.github.solcott.dataresult.DataError
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.errorOrNull
import io.github.solcott.uistate.hasLoaded
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import java.util.concurrent.ConcurrentHashMap
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDate
import kotlinx.io.IOException
import kotlinx.io.bytestring.ByteString
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Suppress("LargeClass") // One test per part of Edit activity, each composing the presenter over the same fake PDS and AppView.
class EditActivityPresenterTest {
    private companion object {
        const val POST = "at://did:plc:alice/app.bsky.feed.post/3kpost"
    }

    private val alice = Did("did:plc:alice")
    private val uri = "at://${alice.value}/${Nsid.FEED_ACTIVITY}/3kdive"

    private var record =
        """{"sport":"dive","startedAt":"2026-09-30T10:00:00Z","elapsedTime":1800,"createdAt":"2026-09-30T10:31:00Z",""" +
            """"title":"Blue Hole","description":"Sharks","dive":{"maxDepth":3000,"site":"Dahab"},""" +
            """"media":[${photo("bafkonex")},${photo("bafktwox")}]}"""

    private fun photo(cid: String) =
        """{"${'$'}type":"app.activitytracker.feed.activity#image","image":{"${'$'}type":"blob","ref":{"${'$'}link":"$cid"},""" +
            """"mimeType":"image/webp","size":10},"aspectRatio":{"width":4,"height":3}}"""

    /** Where the activity is stored, as the AppView serves it. */
    private var visibility = Visibility.PUBLIC

    /** The viewer state the AppView serves the owner: `sharedCore` when another app's copy is at the rkey (feed/formy-adoption). */
    private var viewer = "{}"

    /** What the AppView appends to each photo URL: a non-public activity's are signed for the viewer. */
    private var photoQuery = ""

    private val view
        get() =
            """{"uri":"$uri","cid":"bafyactx","author":{"did":"${alice.value}","handle":"alice.test"},"record":$record,""" +
                """"visibility":"$visibility",""" +
                """"likeCount":0,"commentCount":0,"indexedAt":"2026-09-30T10:31:01Z","viewer":$viewer,""" +
                (combinedInto?.let { """"combinedInto":"$it",""" }.orEmpty()) +
                (viewTicks?.let { """"ticks":$it,""" }.orEmpty()) +
                """"media":[""" +
                listOf("bafkonex", "bafktwox").joinToString(",") {
                    """{"${'$'}type":"app.activitytracker.feed.defs#imageView",""" +
                        """"fullsize":"https://appview/img/media/${alice.value}/$it$photoQuery"}"""
                } +
                "]}"

    /** From before detail categories: one streams record, in the `self` space, holding the depth and temperature charts. */
    private var oldStreams = false
    private val oldData = """{"time":[0,1],"depth":[100,200],"temperature":[200,210]}"""

    /** The sets of the streams the AppView serves, as a JSON array, when set; the streams can't be loaded while [failStreams]. */
    private var servedSets: String? = null
    private var failStreams = false

    /** A pool swim's lengths in the streams the AppView serves, as a JSON array, when set. */
    private var servedLengths: String? = null

    /** The athlete's Sets default, when set (feed/activity-visibility). */
    private var setsDefault: String? = null

    /** The athlete's Heart rate default, when set. */
    private var heartRateDefault: String? = null

    /** Reading whether the activity has a source file fails, while set. */
    private var failSource = false

    /** The combined activity the AppView says this one is part of. */
    private var combinedInto: String? = null

    /** Public streams the AppView serves with these channels, when set. */
    private var servedChannels: List<String>? = null

    /**
     * The places holding the activity record: where [visibility] says, until a save moves it. A move reads every place at once, each on a
     * thread of the mock engine's, so it's seeded once and safe to ask from several: a read that found it half seeded answered that the
     * record was nowhere, and the move then wrote nothing.
     */
    private val held: MutableSet<String> by lazy {
        ConcurrentHashMap.newKeySet<String>().apply { add(if (visibility == Visibility.PUBLIC) "repo" else visibility) }
    }

    private fun MockRequestHandleScope.activityAt(place: String, collection: String?) =
        if (collection == Nsid.FEED_ACTIVITY && place in held) {
            respond("""{"uri":"$uri","cid":"bafyactx","value":$record}""", headers = headersOf("Content-Type", "application/json"))
        } else if (collection == Nsid.BSKY_FEED_POST && !postGone) {
            respond("""{"uri":"$POST","cid":"bafypostx","value":{}}""", headers = headersOf("Content-Type", "application/json"))
        } else {
            respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, headersOf("Content-Type", "application/json"))
        }

    /** The activity's Bluesky post was deleted in Bluesky: the athlete's repo no longer holds it. */
    private var postGone = false

    /** The session's grant. */
    private var scope = AppScopes.DEFAULT_SCOPE

    /** Whether the AppView lists Alice in a club, which offers Show in club feeds (clubs/club-feed). */
    private var inAClub = false

    /** Segment matching is on, and the activity has a segment track in `self`, excluded from leaderboards when [trackExcluded]. */
    private var segmentTrack = false
    private var trackExcluded = false

    private lateinit var db: AppDatabase

    /** The session's outbox: a save is queued, and sent when this drains. */
    private lateinit var outbox: OutboxProcessor

    /** The session's feed, whose local rewrites a trim queued from Edit sets. */
    private lateinit var feed: FeedRepository

    /** Every upload and write the PDS took, in order. */
    private val writes = mutableListOf<String>()
    private val putRecords = mutableListOf<ActivityRecord>()
    private var failUpload = false
    private lateinit var auth: AuthRepository

    /** Refuse uploads as a PDS does a session granted no blob scope (auth/permission-sets). */
    private var uploadScopeMissing = false

    /** The crags `getActivityCrags` serves near the track, as JSON array items (sites/crags). */
    private var activityCrags = emptyList<String>()

    /** The athlete's own crags `getActivityCrags` lists beside the track's, each with her visits. */
    private var yourCrags = emptyList<String>()
    private var failActivityCrags = false

    /** The crags `searchSiteNames` finds. */
    private var foundCrags = emptyList<String>()

    private fun cragView(rkey: String, name: String, distance: Int? = null, chosen: Boolean = false): String {
        val site =
            """{"uri":"at://did:plc:importer/${Nsid.FEED_SITE}/$rkey","cid":"bafycrag","kind":"crag",""" +
                """"creator":{"did":"did:plc:importer","handle":"importer.test"},""" +
                """"record":{"${'$'}type":"${Nsid.FEED_SITE}","kind":"crag","name":"$name",""" +
                """"lat":377800000,"lng":-836800000,"radius":75,"source":"osm","license":"ODbL-1.0",""" +
                """"createdAt":"2026-01-01T00:00:00Z"},"status":"active","indexedAt":"2026-01-01T00:00:00Z"}"""
        return if (distance == null) site else """{"site":$site,"distance":$distance${if (chosen) ""","chosen":true""" else ""}}"""
    }

    /** The athlete's venues and the track-start venue `getActivityVenues` serves (sites/venues). */
    private var yourVenues = emptyList<String>()
    private var trackStartVenue: String? = null

    /** The venues `searchSites` finds in a box, and how many times it was asked. */
    private var venuesInBox = emptyList<String>()
    private val boxQueries = mutableListOf<String>()

    /** The venues `searchSiteNames` finds by name. */
    private var foundVenues = emptyList<String>()

    /** Holds each `searchSiteNames` until completed, so the test sees the search in flight. */
    private var siteSearchGate = CompletableDeferred(Unit)

    private fun venueView(rkey: String, name: String, lat: Int = 476120000, lng: Int = -1223350000): String =
        """{"uri":"at://did:plc:importer/${Nsid.FEED_SITE}/$rkey","cid":"bafyvenue","kind":"venue",""" +
            """"creator":{"did":"did:plc:importer","handle":"importer.test"},""" +
            """"record":{"${'$'}type":"${Nsid.FEED_SITE}","kind":"venue","name":"$name",""" +
            """"lat":$lat,"lng":$lng,"radius":60,"source":"osm","license":"ODbL-1.0",""" +
            """"venue":{"facilities":["pool"]},"createdAt":"2026-01-01T00:00:00Z"},"status":"active","indexedAt":"2026-01-01T00:00:00Z"}"""

    /** The ticks `getActivity` serves with the activity, as a JSON array, when set (climbing/route-ticks). */
    private var viewTicks: String? = null

    /** The routes `getCragRoutes` and `searchRoutes` serve, as JSON array items. */
    private var cragRoutes = emptyList<String>()
    private val foundRoutes = emptyList<String>()

    /** Holds each `searchRoutes` until completed, so the test sees the search in flight. */
    private var searchGate = CompletableDeferred(Unit)

    /** The hand-back from Add a missing route. */
    private val routePicks = FakeRoutePicks()

    /** `getActivity` fails as a dropped connection would, while set. */
    private var activityOffline = false

    /** The PDS's record reads fail as a dropped connection would, while set. */
    private var pdsOffline = false

    private val suggestions = FakeMentions()

    /** `getMentionSuggestions` fails as a dropped connection would, while set. */
    private var suggestionsOffline = false

    /** How many times the AppView was asked for the activity. */
    private var activityReads = 0

    /** Holds each `putRecord` until completed, so the test sees the save in flight. */
    private var gate = CompletableDeferred(Unit)

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                if (pdsOffline && request.url.encodedPath.endsWith(".getRecord")) throw IOException("Connection refused")
                when (request.url.encodedPath) {
                    "/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY}" -> {
                        if (activityOffline) throw IOException("Connection refused")
                        activityReads++
                        respond("""{"activity":$view,"comments":[]}""", headers = json)
                    }

                    "/xrpc/${Nsid.FEED_GET_MENTION_SUGGESTIONS}" ->
                        if (suggestionsOffline) throw IOException("Connection refused")
                        else respond(suggestions.answer(request), headers = json)

                    "/xrpc/com.atproto.repo.getRecord" -> activityAt("repo", request.url.parameters["collection"])

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY_CRAGS}" ->
                        if (failActivityCrags) respond("", HttpStatusCode.InternalServerError)
                        else respond("""{"crags":$activityCrags,"yours":$yourCrags}""", headers = json)

                    "/xrpc/${Nsid.FEED_SEARCH_SITE_NAMES}" -> {
                        siteSearchGate.await()
                        val venues = request.url.parameters.getAll("kinds").orEmpty().contains("venue")
                        respond("""{"sites":${if (venues) foundVenues else foundCrags}}""", headers = json)
                    }

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY_VENUES}" -> {
                        val yours = yourVenues.joinToString(",", "[", "]")
                        val start = trackStartVenue?.let { ""","trackStart":$it""" }.orEmpty()
                        respond("""{"yours":$yours$start}""", headers = json)
                    }

                    "/xrpc/${Nsid.FEED_SEARCH_SITES}" -> {
                        boxQueries += request.url.encodedQuery
                        respond("""{"sites":${venuesInBox.joinToString(",", "[", "]")}}""", headers = json)
                    }

                    "/xrpc/${Nsid.FEED_GET_CRAG_ROUTES}" ->
                        respond("""{"routes":$cragRoutes,"styleCounts":[],"total":${cragRoutes.size}}""", headers = json)

                    "/xrpc/${Nsid.FEED_SEARCH_ROUTES}" -> {
                        searchGate.await()
                        respond("""{"routes":$foundRoutes}""", headers = json)
                    }

                    "/xrpc/com.atproto.repo.uploadBlob" ->
                        if (failUpload) {
                            respond("""{"error":"PayloadTooLarge"}""", HttpStatusCode.PayloadTooLarge, json)
                        } else if (uploadScopeMissing) {
                            respond(
                                """{"error":"ScopeMissingError","message":"Missing required scope \"blob:image/*\""}""",
                                HttpStatusCode.Forbidden,
                                json,
                            )
                        } else {
                            writes += "upload"
                            respond(
                                """{"blob":{"${'$'}type":"blob","ref":{"${'$'}link":"bafknewx"},""" +
                                    """"mimeType":"${request.body.contentType?.withoutParameters() ?: "image/webp"}","size":3}}""",
                                headers = json,
                            )
                        }

                    "/xrpc/com.atproto.space.getRecord" -> {
                        val place = request.url.parameters["space"].orEmpty().substringAfterLast('/')
                        val collection = request.url.parameters["collection"]
                        if (failSource && collection == Nsid.FEED_ACTIVITY_SOURCE) {
                            respond("", HttpStatusCode.InternalServerError)
                        } else if (heartRateDefault != null && place == Visibility.SELF && collection == Nsid.ACTOR_ACTIVITY_DEFAULTS) {
                            val defaults =
                                """{"visibility":"public","details":{"heartRate":"$heartRateDefault"},"updatedAt":"2026-10-01T00:00:00Z"}"""
                            respond("""{"uri":"$uri","cid":"bafydefs","value":$defaults}""", headers = json)
                        } else if (setsDefault != null && place == Visibility.SELF && collection == Nsid.ACTOR_ACTIVITY_DEFAULTS) {
                            val defaults =
                                """{"visibility":"public","details":{"sets":"$setsDefault"},"updatedAt":"2026-10-01T00:00:00Z"}"""
                            respond("""{"uri":"$uri","cid":"bafydefs","value":$defaults}""", headers = json)
                        } else if (segmentTrack && place == Visibility.SELF && collection == Nsid.ACTOR_SEGMENT_PREFS) {
                            respond(
                                """{"uri":"$uri","cid":"bafyprefs","value":{"matching":true,"updatedAt":"2026-10-01T00:00:00Z"}}""",
                                headers = json,
                            )
                        } else if (segmentTrack && place == Visibility.SELF && collection == Nsid.FEED_SEGMENT_TRACK) {
                            val track =
                                """{"activity":"$uri","createdAt":"2026-09-30T10:31:00Z",""" +
                                    (if (trackExcluded) """"excludeFromLeaderboards":true,""" else "") +
                                    """"data":{"${'$'}type":"blob","ref":{"${'$'}link":"bafktrack"},"mimeType":"application/json","size":9}}"""
                            respond("""{"uri":"$uri","cid":"bafytrkx","value":$track}""", headers = json)
                        } else if (
                            oldStreams && place == Visibility.SELF && request.url.parameters["collection"] == Nsid.FEED_ACTIVITY_STREAMS
                        ) {
                            val streams =
                                """{"activity":"$uri","channels":["depth","temperature"],"createdAt":"2026-09-30T10:31:00Z",""" +
                                    """"data":{"${'$'}type":"blob","ref":{"${'$'}link":"bafkstreams"},"mimeType":"application/json","size":9}}"""
                            respond("""{"uri":"$uri","cid":"bafystrx","value":$streams}""", headers = json)
                        } else {
                            activityAt(place, request.url.parameters["collection"])
                        }
                    }

                    "/xrpc/com.atproto.space.getBlob" ->
                        if (oldStreams && request.url.parameters["cid"] == "bafkstreams") respond(oldData, headers = json)
                        else respond("""{"error":"BlobNotFound"}""", HttpStatusCode.BadRequest, json)

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY_STREAMS}" ->
                        if (failStreams) {
                            respond("", HttpStatusCode.InternalServerError)
                        } else if (servedSets != null) {
                            respond(
                                """{"uri":"$uri","visibility":"public","channels":["sets"],"data":{"time":[],"sets":$servedSets}}""",
                                headers = json,
                            )
                        } else if (servedLengths != null) {
                            respond(
                                """{"uri":"$uri","visibility":"public","channels":[],"data":{"time":[],"lengths":$servedLengths}}""",
                                headers = json,
                            )
                        } else if (servedChannels != null) {
                            val channels = servedChannels.orEmpty()
                            val data = channels.joinToString(",", prefix = """{"time":[0,1],""", postfix = "}") { """"$it":[1,2]""" }
                            respond(
                                """{"uri":"$uri","visibility":"public","channels":${channels.map { "\"$it\"" }},"data":$data}""",
                                headers = json,
                            )
                        } else if (oldStreams) {
                            respond(
                                """{"uri":"$uri","visibility":"self","channels":["depth","temperature"],"data":$oldData}""",
                                headers = json,
                            )
                        } else {
                            respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                        }

                    "/.well-known/did.json" ->
                        respond(
                            """{"id":"did:web:appview.test","service":[
                               {"id":"#activitytracker_space","type":"AtprotoSpaceService","serviceEndpoint":"http://appview.test"}]}""",
                            headers = json,
                        )

                    "/xrpc/com.atproto.space.createSpace" -> {
                        val tier = AtJson.parseToJsonElement(body(request)).jsonObject.getValue("skey").jsonPrimitive.content
                        respond("""{"space":"at:space/${alice.value}/${Nsid.SPACE_ATHLETE}/$tier"}""", headers = json)
                    }

                    "/xrpc/${Nsid.SPACE_NOTIFY_SPACE}" -> respond("{}", headers = json)
                    "/xrpc/${Nsid.CLUB_GET_CLUBS}" -> {
                        val club =
                            """{"did":"did:plc:lonepeak","handle":"lonepeak.test","displayName":"Lone Peak Runners","sports":["run"],""" +
                                """"kind":"club","joinPolicy":"open","visibility":"public","memberCount":12,"access":"full"}"""
                        respond("""{"clubs":[${if (inAClub) club else ""}]}""", headers = json)
                    }

                    "/xrpc/com.atproto.space.putRecord",
                    "/xrpc/com.atproto.space.deleteRecord",
                    "/xrpc/com.atproto.repo.deleteRecord" -> {
                        val input = AtJson.parseToJsonElement(body(request)).jsonObject
                        val place = input["space"]?.jsonPrimitive?.content?.substringAfterLast('/') ?: "repo"
                        if (input["collection"]?.jsonPrimitive?.content == Nsid.FEED_ACTIVITY) {
                            if (input["record"] != null) held += place else held -= place
                        }
                        writes += (if (input["record"] != null) "put " else "delete ") + place
                        respond("""{"uri":"$uri","cid":"bafyrecx"}""", headers = json)
                    }

                    "/xrpc/com.atproto.repo.putRecord" -> {
                        gate.await()
                        val body = AtJson.parseToJsonElement((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString())
                        val collection = body.jsonObject["collection"]?.jsonPrimitive?.content
                        if (collection == Nsid.FEED_ACTIVITY) {
                            putRecords += AtJson.decodeFromJsonElement(ActivityRecord.serializer(), body.jsonObject.getValue("record"))
                            held += "repo"
                            writes += "put"
                        } else {
                            writes += "put repo $collection"
                        }
                        respond("""{"uri":"$uri","cid":"bafyrecx"}""", headers = json)
                    }

                    else -> respond("""{"error":"NotFound"}""", HttpStatusCode.NotFound, json)
                }
            },
        ) {
            expectSuccess = false
        }

    private fun body(request: io.ktor.client.request.HttpRequestData) =
        (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()

    private lateinit var bluesky: BlueskyPosting

    private val picked = PickedPhoto(ByteString(1, 2, 3), "image/webp", width = 3, height = 4)

    @Suppress("LongMethod") // Wires every store the screen reaches for.
    private suspend fun presenter(navigator: FakeNavigator): @Composable () -> EditActivityState {
        val (db, sessions, clients) = signedInTestSession(http, did = alice, scope = scope)
        auth = testAuthRepository(sessions, db, http)
        this.db = db
        bluesky = testBlueskyPosting(db, clients)
        val feed = FeedRepository(db, clients, LocalLikes(), Logger)
        this.feed = feed
        val zones = TestZones(db, clients)
        outbox = zones.outbox
        val privacy = PrivacyZones(clients, Clock.System, Logger)
        val places = ActivityPlaces(clients, Clock.System, Logger)
        val activities =
            ActivityRepository(
                db,
                clients,
                zones.outbox,
                zones.writer,
                zones.streams,
                zones.tracks,
                zones.sources,
                zones.devices,
                zones.store,
                places,
                privacy,
                zones.routes(privacy, feed),
                feed.state,
                LocalLikes(),
                RecentActivityTypes(db, clients, feed),
                Clock.System,
                testSegments(db, clients, zones.writer, zones.outbox, privacy, zones.tracks).tracks,
                testSegments(db, clients, zones.writer, zones.outbox, privacy, zones.tracks).sweeper,
                testFormy(db, clients),
            )
        val manager =
            ActivityManager(
                db,
                clients,
                zones.outbox,
                zones.writer,
                zones.streams,
                zones.tracks,
                zones.sources,
                zones.devices,
                zones.moves(places, feed),
                places,
                feed.state,
                feed,
                privacy,
                Clock.System,
                activities,
                testSegments(db, clients, zones.writer, zones.outbox, privacy, zones.tracks).tracks,
                testFormy(db, clients),
                BlueskyPostOperation(db, clients, Clock.System),
            )
        val defaults = ActivityDefaults(db, clients, ClubPrefsRepository(clients, Clock.System, zones.selfRecords), zones.selfRecords)
        val profiles = zones.profiles()
        val segments = testSegments(db, clients, zones.writer, zones.outbox, privacy, zones.tracks)
        val gearCollections = zones.gearCollections
        val gearChoices =
            GearChoices(
                GearRepository(clients, Clock.System, feed, gearCollections, zones.gearSaves(feed), Logger),
                zones.gearDefaults,
                gearCollections,
            )
        val rule = ManualEntryRule(zones.sources, zones.tracks)
        return {
            EditActivityPresenter(
                EditActivityScreen(uri),
                navigator,
                feed,
                manager,
                defaults,
                profiles,
                segments.prefs,
                segments.store,
                gearChoices,
                ActivityTypeChoices(RecentActivityTypes(db, clients, feed)),
                ActivityInvitesRepository(db, clients, activities, feed, Clock.System, Logger),
                SiteRepository(clients),
                RouteRepository(clients, zones.writer, zones.outbox, Clock.System),
                routePicks,
                VenuePicks(clients),
                locator,
                auth,
                PhotoReminderSetting(db),
                bluesky,
                OwnTextMentions(feed, UnitsRepository(profiles, Logger, UnitSystem.Metric)),
                UnitsRepository(profiles, Logger, UnitSystem.Metric),
                rule,
                Clock.System,
            )
        }
    }

    /** Where the Venue strip's Nearby row reads the athlete's location: [fix] once [permission] allows. */
    private var permission: Boolean? = true
    private var fix: GeoPoint? = GeoPoint(47.61234, -122.33456)
    private var fixReads = 0
    /** Holds the fix until completed, for a screen that leaves while it's finding. */
    private var fixGate = CompletableDeferred(Unit)
    private val locator =
        object : PlaceLocator {
            override val hold: Duration = 2.seconds

            override fun permission(): Boolean? = permission

            override suspend fun here(): GeoPoint? {
                fixReads++
                fixGate.await()
                return fix
            }
        }

    /** A stand-in for the screen while it's being recreated. */
    private val hidden =
        EditActivityState(
            content = ContentState(Unit),
            sport = null,
            title = TextFieldState(),
            details = null,
            saving = false,
            error = null,
            confirmDiscard = false,
            eventSink = {},
        )

    private suspend fun ReceiveTurbine<EditActivityState>.awaitLoaded() = awaitUntil { it.details != null }

    @Test
    fun seedsTheFieldsAndSavesWhatChangedKeepingTheRest() = runTest {
        gate = CompletableDeferred()
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitLoaded()
            val details = assertNotNull(loaded.details)
            assertEquals("Blue Hole", loaded.title.text.toString())
            assertEquals("Sharks", details.description.text.toString())
            assertEquals("Dahab", details.diveSite?.text.toString())
            assertEquals(listOf("bafkonex", "bafktwox"), details.media.map { (it as EditMedia.Existing).cid })

            details.eventSink(DetailsEvent.RemoveMedia(0))
            details.eventSink(DetailsEvent.PhotosPicked(persistentListOf(picked)))
            details.description.setTextAndPlaceCursorAtEnd("Sharks and turtles")
            val edited = awaitUntil { it.details?.media?.lastOrNull() is EditMedia.Picked }
            edited.eventSink(EditActivityEvent.Save)
            awaitUntil { it.saving }
            edited.eventSink(EditActivityEvent.Save)

            gate.complete(Unit)
            navigator.awaitPop()
            assertEquals(listOf("upload", "put"), writes, "a second tap while saving does nothing")
            val saved = putRecords.single()
            assertEquals("Sharks and turtles", saved.description)
            assertEquals("Dahab", saved.dive?.site)
            assertEquals(3000, saved.dive?.maxDepth)
            assertEquals(listOf("bafktwox", "bafknewx"), saved.media.orEmpty().map { it.cid })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Has the ride served with the description [text], which mentions each of [mentioned]: its words, and whom or what they name. */
    private fun describedAs(text: String, vararg mentioned: Pair<String, String>) {
        val draft =
            mentioned.fold(MentionText(text)) { at, (words, target) ->
                val start = text.indexOf(words)
                at.withMention(start, start + words.length, words, target)
            }
        val facets = AtJson.encodeToString(ListSerializer(RichTextFacet.serializer()), draft.facets().orEmpty())
        record = record.replace(""""description":"Sharks"""", """"description":"$text","descriptionFacets":$facets""")
    }

    private fun mentionsOf(saved: ActivityRecord) =
        MentionText.of(saved.description.orEmpty(), saved.descriptionFacets).let { text ->
            text.links.map { text.text.substring(it.start, it.end) to it.target }
        }

    /** feed/mentions, "Editing a saved text keeps its mentions". */
    @Test
    fun wordsAddedInFrontKeepAMention() = runTest {
        describedAs("Up Wiggly Woods with @bob.test", "Wiggly Woods" to FakeMentions.WIGGLY_WOODS, "@bob.test" to "did:plc:bob")
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.details?.mentions?.draft?.links?.size == 2 }
            assertFalse(loaded.details!!.mentions.open, "nothing opens over a saved text")
            loaded.details!!.description.edit { replace(0, 0, "Finally! ") }
            awaitUntil { it.details?.mentions?.draft?.text?.startsWith("Finally!") == true }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val saved = putRecords.single()
        assertEquals("Finally! Up Wiggly Woods with @bob.test", saved.description)
        assertEquals(listOf("Wiggly Woods" to FakeMentions.WIGGLY_WOODS, "@bob.test" to "did:plc:bob"), mentionsOf(saved))
        assertEquals(emptyList(), suggestions.asked, "everyone sees a public ride, so nobody is looked up")
    }

    @Test
    fun aChangeOfThePhotosAloneKeepsTheDescriptionsMentions() = runTest {
        describedAs("Up Wiggly Woods with @bob.test", "@bob.test" to "did:plc:bob")
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.details?.mentions?.draft?.links?.size == 1 }
            loaded.details!!.eventSink(DetailsEvent.RemoveMedia(0))
            awaitUntil { it.details?.media?.size == 1 }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf("@bob.test" to "did:plc:bob"), mentionsOf(putRecords.single()))
    }

    @Test
    fun aSavedActivitysListAsksAboutIt() = runTest {
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            typeMention(awaitLoaded().details!!.description, " with @bo", "did:plc:bob") { it.details?.mentions }
            assertEquals(listOf(mapOf("subject" to listOf(uri), "q" to listOf("bo"))), suggestions.asked)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/activity-visibility, "Choosing who sees an activity says who of those mentioned won't". */
    @Test
    fun choosingWhoSeesItSaysWhoOfThoseMentionedWont() = runTest {
        visibility = Visibility.FOLLOWERS
        describedAs(
            "With @dana.test, @lee.test and @carol.test",
            "@dana.test" to "did:plc:dana",
            "@lee.test" to "did:plc:lee",
            "@carol.test" to "did:plc:carol",
        )
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitUntil { it.visibility != null && it.details?.mentions?.draft?.links?.size == 3 }
            assertNull(loaded.visibility?.unseenMentions, "all three follow Alice")
            loaded.visibility!!.eventSink(VisibilityEvent.ActivityChanged(Visibility.MUTUALS))
            val narrowed = awaitUntil { it.visibility?.unseenMentions != null }
            assertEquals(AppText.count("mention_choice_unseen_people", 2), narrowed.visibility?.unseenMentions)
            assertTrue(narrowed.canSave, "and Save still works")

            // Without Lee, it names the one left.
            narrowed.details!!.description.edit {
                val at = toString().indexOf("@lee.test")
                replace(at, at + "@lee.test".length, "")
            }
            val one = awaitUntil { it.visibility?.unseenMentions == AppText.named("mention_choice_unseen_one", handle("dana.test")) }
            one.visibility!!.eventSink(VisibilityEvent.ActivityChanged(Visibility.FOLLOWERS))
            awaitUntil { it.visibility?.unseenMentions == null }
            assertEquals(1, suggestions.asked.size, "they're looked up once")
            assertEquals(listOf(uri), suggestions.asked.single()["subject"])
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun handle(name: String) = AppText.named("handle_format", AppText.written(name))

    /** Returns once the AppView has been asked about people: on the client's own threads, which the test's clock doesn't wait for. */
    @Suppress("InjectDispatcher") // Real time, off the test scheduler, is the point.
    private suspend fun awaitAsked() =
        withContext(Dispatchers.Default) {
            withTimeoutOrNull(10.seconds) { while (suggestions.asked.isEmpty()) delay(10.milliseconds) }
        }

    /** Whatever comes once everything asked for has been answered says nothing about anyone. */
    @Suppress("InjectDispatcher") // Real time, off the test scheduler, is the point.
    @OptIn(ExperimentalCoroutinesApi::class)
    private suspend fun ReceiveTurbine<EditActivityState>.expectNoLine() {
        withContext(Dispatchers.Default) { delay(200.milliseconds) }
        while (!asChannel().isEmpty) {
            val state = awaitItem()
            assertNull(state.visibility?.unseenMentions)
            assertNull(state.details?.mentions?.unseen)
            assertNull(state.error)
        }
    }

    /** Offline, or for someone the AppView leaves out of its answer (a block), there is nothing to say and nothing said of that. */
    @Test
    fun whoCantBeToldOfIsntSpokenOf() = runTest {
        visibility = Visibility.MUTUALS
        describedAs("With @dana.test", "@dana.test" to "did:plc:dana")
        suggestionsOffline = true
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitUntil { it.visibility != null && it.details?.mentions?.draft?.links?.size == 1 }
            assertNull(loaded.visibility?.unseenMentions)
            expectNoLine()
            cancelAndIgnoreRemainingEvents()
        }
        suggestionsOffline = false
        suggestions.people = emptyList()
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            awaitUntil { it.visibility != null && it.details?.mentions?.draft?.links?.size == 1 }
            awaitAsked()
            expectNoLine()
            assertEquals(1, suggestions.asked.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/photo-descriptions: a kept photo's description is written on its same blob, and a new photo's with its upload. */
    @Test
    fun describedPhotosSaveTheirDescriptionsKeepingTheBlob() = runTest {
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val details = assertNotNull(awaitLoaded().details)
            details.eventSink(DetailsEvent.PhotosPicked(persistentListOf(picked)))
            val withNew = awaitUntil { it.details?.media?.size == 3 }
            val first = describe(withNew, 0, "Reef wall")
            describe(first, 2, "Turtle over the sand").eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        val saved = putRecords.single().media.orEmpty().map { it as ActivityMedia.Image }
        assertEquals(listOf("bafkonex", "bafktwox", "bafknewx"), saved.map { it.image.ref.link })
        assertEquals(listOf("Reef wall", null, "Turtle over the sand"), saved.map { it.alt })
    }

    /** Opens the description sheet for the photo at [index] in [state]'s form, types [alt] and stores it with Done; the described state. */
    private suspend fun ReceiveTurbine<EditActivityState>.describe(state: EditActivityState, index: Int, alt: String): EditActivityState {
        state.details!!.descriptions.eventSink(PhotoDescriptionsEvent.Open(index))
        awaitUntil { it.details?.descriptions?.editing == index }.details!!.descriptions.field.setTextAndPlaceCursorAtEnd(alt)
        awaitUntil { it.details?.descriptions?.count == alt.length }.details!!.descriptions.eventSink(PhotoDescriptionsEvent.Done)
        return awaitUntil { it.details?.descriptions?.editing == null && it.details?.descriptions?.isDescribed(index) == true }
    }

    /** feed/formy-adoption: another app's public copy at the rkey is named under Who sees it; none is named when there's no such copy. */
    @Test
    fun anotherAppsPublicCopyIsNamedOnTheVisibilityFields() = runTest {
        viewer = """{"sharedCore":{"name":"Kimbia","public":true}}"""
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertEquals("Kimbia", awaitUntil { it.visibility != null }.visibility?.keptPublicBy)
            cancelAndIgnoreRemainingEvents()
        }
        viewer = """{"sharedCore":{"public":true}}"""
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertEquals("", awaitUntil { it.visibility != null }.visibility?.keptPublicBy, "an app with no name to show")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Our own for-my record at the rkey isn't another app's copy: the AppView serves no `sharedCore`, and nothing is named. */
    @Test
    fun anActivityWhoseSharedCopyIsOursNamesNoApp() = runTest {
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertNull(awaitUntil { it.visibility != null }.visibility?.keptPublicBy)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aTitlePastItsLimitHoldsSaveBack() = runTest {
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitLoaded()
            assertFalse(loaded.canSave, "nothing changed yet")
            loaded.title.setTextAndPlaceCursorAtEnd("x".repeat(101))
            val tooLong = awaitUntil { !it.textsFit }
            assertFalse(tooLong.canSave)
            tooLong.eventSink(EditActivityEvent.Save)
            loaded.title.setTextAndPlaceCursorAtEnd("Blue Hole at dawn")
            assertTrue(awaitUntil { it.textsFit }.canSave)
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(writes.isEmpty(), "Save while too long wrote nothing")
    }

    @Test
    fun aFailedLoadSaysWhyAndRetryFillsTheForm() = runTest {
        activityOffline = true
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val failed = awaitUntil { it.content.errorOrNull != null }
            assertEquals(DataError.Network, failed.content.errorOrNull)
            assertNull(failed.details)
            assertNull(failed.error, "a load failure isn't the save's")

            activityOffline = false
            failed.eventSink(EditActivityEvent.Retry)
            val loaded = awaitLoaded()
            assertTrue(loaded.content.hasLoaded)
            assertEquals("Blue Hole", loaded.title.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun streamsThatCantBeReadStillLoadTheForm() = runTest {
        // With no channels served, getActivityStreams answers NotFound.
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitLoaded()
            assertTrue(loaded.content.hasLoaded)
            assertNull(loaded.error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRecreatedScreenKeepsTheTypedTitleThroughItsReload() = runTest {
        val retained = RetainedStateRegistry()
        var saveable by mutableStateOf(SaveableStateRegistry(null) { true })
        var shown by mutableStateOf(true)
        val present = presenter(FakeNavigator(EditActivityScreen(uri)))
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides retained, LocalSaveableStateRegistry provides saveable) {
                if (shown) present() else hidden
            }
        }) {
            val loaded = awaitLoaded()
            loaded.title.setTextAndPlaceCursorAtEnd("Blue Hole at dawn")
            val reads = activityReads

            // What an Android configuration change does: saved state is restored into a new registry, retained state is kept.
            val saved = saveable.performSave()
            retained.saveAll()
            shown = false
            awaitUntil { it === hidden }
            saveable = SaveableStateRegistry(saved) { true }
            shown = true

            val back = awaitLoaded()
            assertEquals("Blue Hole at dawn", back.title.text.toString())
            assertEquals("Sharks", back.details?.description?.text.toString(), "the details are filled again from the activity as loaded")
            // Coming back restarts the load; its answer leaves the form alone.
            awaitSettled { activityReads > reads }
            assertEquals("Blue Hole at dawn", mostRecentItemOr(back).title.text.toString())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedUploadKeepsTheScreenOpenWithTheError() = runTest {
        failUpload = true
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val details = assertNotNull(awaitLoaded().details)
            details.eventSink(DetailsEvent.PhotosPicked(persistentListOf(picked)))
            awaitUntil { it.details?.media?.size == 3 }.eventSink(EditActivityEvent.Save)
            val failed = awaitUntil { it.error != null && !it.saving }
            assertEquals(UiError.Kind.SaveActivity, failed.error?.kind)
            assertTrue(putRecords.isEmpty())
            navigator.assertPopIsEmpty()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anUploadRefusedForAMissingPermissionShowsTheNoticeAndSignInAgainEndsTheSession() = runTest {
        uploadScopeMissing = true
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val details = assertNotNull(awaitLoaded().details)
            details.eventSink(DetailsEvent.PhotosPicked(persistentListOf(picked)))
            awaitUntil { it.details?.media?.size == 3 }.eventSink(EditActivityEvent.Save)
            val refused = awaitUntil { it.error != null && !it.saving }
            assertEquals(UiError.Kind.PermissionsSignInAgain, refused.error?.kind)
            assertTrue(assertNotNull(refused.signInAgainNotice).offersSignInAgain)
            navigator.assertPopIsEmpty()
            refused.eventSink(EditActivityEvent.SignInAgain)
            auth.session.first { it == null }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun backAsksBeforeDroppingChanges() = runTest {
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitLoaded()
            loaded.title.setTextAndPlaceCursorAtEnd("Renamed")
            awaitUntil { it.changes.isNotEmpty() }.eventSink(EditActivityEvent.Back)
            val asking = awaitUntil { it.confirmDiscard }
            navigator.assertPopIsEmpty()
            asking.eventSink(EditActivityEvent.Discard)
            assertIs<FakeNavigator.PopEvent>(navigator.awaitPop())
            assertNull(putRecords.firstOrNull())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** As the gear forms do: while a save runs there is nothing to discard, so Back leaves without asking. */
    @Test
    fun backWhileSavingLeavesWithoutAsking() = runTest {
        gate = CompletableDeferred()
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitLoaded()
            loaded.title.setTextAndPlaceCursorAtEnd("Renamed")
            awaitUntil { it.changes.isNotEmpty() }.eventSink(EditActivityEvent.Save)
            val saving = awaitUntil { it.saving }
            saving.eventSink(EditActivityEvent.Back)
            assertIs<FakeNavigator.PopEvent>(navigator.awaitPop())
            testScheduler.runCurrent()
            assertFalse(runCatching { expectMostRecentItem() }.getOrNull()?.confirmDiscard ?: false)
            gate.complete(Unit)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun narrowingAPublicActivityWarnsBeforeSaving() = runTest {
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.visibility != null }
            assertEquals(Visibility.PUBLIC, loaded.visibility?.activity)
            loaded.visibility!!.eventSink(VisibilityEvent.ActivityChanged(Visibility.SELF))
            awaitUntil { it.visibility?.activity == Visibility.SELF }.eventSink(EditActivityEvent.Save)
            val warned = awaitUntil { it.confirmNarrowing }
            assertEquals(emptyList(), writes, "nothing saved before the athlete confirms")

            warned.eventSink(EditActivityEvent.CancelNarrowing)
            val back = awaitUntil { !it.confirmNarrowing }
            assertEquals(Visibility.SELF, back.visibility?.activity, "the choice stays")
            back.eventSink(EditActivityEvent.Save)
            awaitUntil { it.confirmNarrowing }.eventSink(EditActivityEvent.ConfirmNarrowing)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        // Only the move, the record otherwise unchanged: into the self space before out of the repo.
        assertEquals(listOf("put self", "delete repo"), writes)
    }

    @Test
    fun narrowingAPostedActivityKeepsItsBlueskyPostByDefault() = runTest {
        record = record.dropLast(1) + ""","blueskyPost":{"uri":"$POST","cid":"bafypostx"}}"""
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.visibility != null }
            loaded.visibility!!.eventSink(VisibilityEvent.ActivityChanged(Visibility.SELF))
            awaitUntil { it.visibility?.activity == Visibility.SELF }.eventSink(EditActivityEvent.Save)
            val asked = awaitUntil { it.confirmNarrowing }
            assertTrue(asked.narrowingPost, "the question offers to delete the post too")
            asked.eventSink(EditActivityEvent.ConfirmNarrowing)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(emptyMap(), bluesky.changes.value, "the post stays on Bluesky")
    }

    @Test
    fun narrowingAPostedActivityCanDeleteItsBlueskyPost() = runTest {
        record = record.dropLast(1) + ""","blueskyPost":{"uri":"$POST","cid":"bafypostx"}}"""
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.visibility != null }
            loaded.visibility!!.eventSink(VisibilityEvent.ActivityChanged(Visibility.SELF))
            awaitUntil { it.visibility?.activity == Visibility.SELF }.eventSink(EditActivityEvent.Save)
            awaitUntil { it.narrowingPost }.eventSink(EditActivityEvent.ConfirmNarrowingDeletingPost)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(mapOf("3kdive" to null), bluesky.changes.value, "the post's delete is queued")
    }

    @Test
    fun narrowingAnActivityWhosePostIsGoneAsksAsBefore() = runTest {
        record = record.dropLast(1) + ""","blueskyPost":{"uri":"$POST","cid":"bafypostx"}}"""
        postGone = true
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitUntil { it.visibility != null }
            loaded.visibility!!.eventSink(VisibilityEvent.ActivityChanged(Visibility.SELF))
            awaitUntil { it.visibility?.activity == Visibility.SELF }.eventSink(EditActivityEvent.Save)
            awaitUntil { it.confirmNarrowing && !it.narrowingPost }
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aSessionWithoutThePostScopeIsntOfferedToDeleteThePost() = runTest {
        record = record.dropLast(1) + ""","blueskyPost":{"uri":"$POST","cid":"bafypostx"}}"""
        scope = AppScopes.DEFAULT_SCOPE.split(' ').filter { it != "transition:generic" && "app.bsky.feed.post" !in it }.joinToString(" ")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitUntil { it.visibility != null }
            loaded.visibility!!.eventSink(VisibilityEvent.ActivityChanged(Visibility.SELF))
            awaitUntil { it.visibility?.activity == Visibility.SELF }.eventSink(EditActivityEvent.Save)
            val asked = awaitUntil { it.confirmNarrowing }
            assertTrue(asked.narrowingPost, "the question still says the post stays")
            assertFalse(asked.offersPostDelete)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun narrowingAnActivityNeverPostedAsksAsBefore() = runTest {
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitUntil { it.visibility != null }
            loaded.visibility!!.eventSink(VisibilityEvent.ActivityChanged(Visibility.SELF))
            awaitUntil { it.visibility?.activity == Visibility.SELF }.eventSink(EditActivityEvent.Save)
            assertFalse(awaitUntil { it.confirmNarrowing }.narrowingPost)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun cadenceWithoutRunningFormIsJustCadence() = runTest {
        servedChannels = listOf("cadence")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitUntil { it.visibility != null }
            assertEquals(Visibility.PUBLIC, loaded.visibility?.tierOf(DetailCategory.CADENCE))
            assertEquals(false, loaded.visibility?.runningForm)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun stanceTimeIsRunningForm() = runTest {
        servedChannels = listOf("cadence", "stanceTime")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertEquals(true, awaitUntil { it.visibility != null }.visibility?.runningForm)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theFirstEditOfAnOldActivityWarnsBeforeWideningItsCoreCharts() = runTest {
        oldStreams = true
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.visibility != null }
            // Each category shows where its data is served now: the dive's channels Only me, the rest Public.
            assertEquals(Visibility.SELF, loaded.visibility?.tierOf(DetailCategory.DIVE))
            assertEquals(Visibility.PUBLIC, loaded.visibility?.tierOf(DetailCategory.START_TIME))
            assertEquals(null, loaded.visibility?.tierOf(DetailCategory.HEART_RATE), "no data, not offered")

            loaded.visibility!!.eventSink(VisibilityEvent.CategoryChanged(DetailCategory.START_TIME, Visibility.SELF))
            awaitUntil { it.visibility?.tierOf(DetailCategory.START_TIME) == Visibility.SELF }.eventSink(EditActivityEvent.Save)
            val warned = awaitUntil { it.confirmCoreCharts != null }
            assertEquals(Visibility.PUBLIC, warned.confirmCoreCharts)
            assertEquals(emptyList(), writes, "nothing saved before the athlete confirms")

            warned.eventSink(EditActivityEvent.CancelCoreCharts)
            awaitUntil { it.confirmCoreCharts == null }.eventSink(EditActivityEvent.Save)
            awaitUntil { it.confirmCoreCharts != null }.eventSink(EditActivityEvent.ConfirmCoreCharts)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        // The temperature chart went with the activity to the repo, the dive's stayed in self, with its exact start.
        assertTrue("put repo ${Nsid.FEED_ACTIVITY_STREAMS}" in writes, writes.toString())
        assertTrue("put self" in writes, writes.toString())
    }

    @Test
    fun offlineAnOldActivitySavesWithoutAskingAndKeepsItsCoreCharts() = runTest {
        oldStreams = true
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.visibility != null }
            pdsOffline = true
            loaded.visibility!!.eventSink(VisibilityEvent.CategoryChanged(DetailCategory.START_TIME, Visibility.SELF))
            awaitUntil { it.visibility?.tierOf(DetailCategory.START_TIME) == Visibility.SELF }.eventSink(EditActivityEvent.Save)
            // The PDS can't say whether the core charts would widen, so it doesn't ask: the save queues and Edit closes.
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(emptyList(), writes, "nothing sent offline")
        pdsOffline = false
        assertEquals(0, outbox.drain())
        // The edit and the start time's move went; the core charts stayed Only me, as the athlete wasn't asked.
        assertFalse("put repo ${Nsid.FEED_ACTIVITY_STREAMS}" in writes, writes.toString())
        assertTrue("put self" in writes, writes.toString())
    }

    @Test
    fun movingBetweenNonPublicTiersNeedsNoWarning() = runTest {
        visibility = Visibility.FOLLOWERS
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            awaitUntil { it.visibility != null }.visibility!!.eventSink(VisibilityEvent.ActivityChanged(Visibility.MUTUALS))
            val mutuals = awaitUntil { it.visibility?.activity == Visibility.MUTUALS }
            assertEquals(
                persistentListOf(Visibility.MUTUALS, Visibility.SELF),
                mutuals.visibility?.categoryOptions,
                "wider categories not offered",
            )
            mutuals.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        assertEquals(listOf("put mutuals", "delete followers"), writes)
    }

    @Test
    fun aNonPublicActivityKeepsItsPhotosWhoseUrlsAreSigned() = runTest {
        visibility = Visibility.FOLLOWERS
        photoQuery = "?viewer=did%3Aplc%3Aalice&exp=1&sig=abc"
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val details = assertNotNull(awaitLoaded().details)
            assertEquals(listOf("bafkonex", "bafktwox"), details.media.map { (it as EditMedia.Existing).cid })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anUnchangedVisibilityMovesNothing() = runTest {
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.visibility != null && it.details != null }
            loaded.title.setTextAndPlaceCursorAtEnd("Blue Hole at dawn")
            awaitUntil { it.canSave }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf("put"), writes)
    }

    /** The segment-track writes still queued, as `excludeFromLeaderboards` values (null when absent). */
    private suspend fun queuedExclusions(): List<String?> =
        db.outbox()
            .pending(alice.value)
            .filter { it.collection == Nsid.FEED_SEGMENT_TRACK }
            .map { AtJson.parseToJsonElement(it.recordJson!!).jsonObject["excludeFromLeaderboards"]?.jsonPrimitive?.content }

    @Test
    fun anActivityWithoutASegmentTrackIsntOfferedTheExclusion() = runTest {
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitLoaded()
            assertNull(loaded.leaderboardExclusion)
            loaded.eventSink(EditActivityEvent.LeaderboardExclusionChanged(true))
            testScheduler.runCurrent()
            assertNull(mostRecentItemOr(loaded).leaderboardExclusion)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theExclusionIsShownAndOnlyAChangeIsWritten() = runTest {
        segmentTrack = true
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.details != null && it.leaderboardExclusion != null }
            assertEquals(false, loaded.leaderboardExclusion)
            loaded.eventSink(EditActivityEvent.LeaderboardExclusionChanged(true))
            awaitUntil { it.leaderboardExclusion == true }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(listOf<String?>("true"), queuedExclusions())
    }

    @Test
    fun anUnchangedExclusionWritesNothing() = runTest {
        segmentTrack = true
        trackExcluded = true
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.details != null && it.leaderboardExclusion != null }
            assertEquals(true, loaded.leaderboardExclusion)
            loaded.title.setTextAndPlaceCursorAtEnd("Blue Hole at dawn")
            awaitUntil { it.canSave }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(emptyList(), queuedExclusions())
    }

    @Test
    fun removingTheOnlyBikeSavesTheRideWithoutGear() = runTest {
        val bike = "at://${alice.value}/${Nsid.GEAR_ITEM}/3bike"
        record =
            """{"sport":"ride","startedAt":"2026-09-30T10:00:00Z","elapsedTime":1800,"createdAt":"2026-09-30T10:31:00Z",""" +
                """"title":"Loop","gear":["$bike"]}"""
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.gear?.selected?.isNotEmpty() == true }
            assertEquals(listOf(bike), loaded.gear?.selected?.map { it.value })
            assertEquals(DetailCategory.GEAR, loaded.visibility?.categories?.last()?.category, "the ride lists gear")
            loaded.gear?.eventSink?.invoke(GearEvent.Toggle(AtUri(bike)))
            awaitUntil { it.gear?.selected?.isEmpty() == true }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        assertNull(putRecords.last().gear)
    }

    private val climb =
        """{"sport":"climb","startedAt":"2026-09-30T10:00:00Z","elapsedTime":10800,"createdAt":"2026-09-30T13:31:00Z",""" +
            """"title":"Red River weekend"}"""
    private val leftFlank = "at://did:plc:importer/${Nsid.FEED_SITE}/leftflank"
    private val driveBy = "at://did:plc:importer/${Nsid.FEED_SITE}/driveby"

    /** sites/crags: the strip lists the track's crags, its time's choice marked, and saving a pick writes it under Map, once. */
    @Test
    fun aClimbsCragStripListsTheTracksCragsAndSavesAPickOnce() = runTest {
        record = climb
        activityCrags = listOf(cragView("leftflank", "Left Flank", 40, chosen = true), cragView("driveby", "Drive-By Crag", 310))
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.crag?.nearby?.size == 2 }
            val crag = assertNotNull(loaded.crag)
            assertEquals(listOf("Left Flank", "Drive-By Crag"), crag.nearby.map { it.name })
            assertEquals(leftFlank, crag.chosen?.uri)
            assertEquals(CragSource.Track, crag.source)
            assertTrue(loaded.changes.isEmpty())

            crag.eventSink(CragEvent.Pick(driveBy))
            val picked = awaitUntil { it.crag?.chosen?.uri == driveBy }
            assertEquals(CragSource.Pick, picked.crag?.source)
            assertEquals(listOf(EditPart.Crag), picked.changes.map { it.part })
            // A crag pick alone only queues a move, so Save may start and end between frames and saving may never show: tap twice at
            // once instead. The first save registers before it runs, so the second tap finds it in flight.
            picked.eventSink(EditActivityEvent.Save)
            picked.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        assertEquals(driveBy, putRecords.single().crag?.site?.value, "the pick in the public record, written once")
    }

    /** None is a pick too: it stands over the track's choice. */
    @Test
    fun choosingNoneSavesAnEmptyPick() = runTest {
        record = climb
        activityCrags = listOf(cragView("leftflank", "Left Flank", 40, chosen = true))
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            awaitUntil { it.crag?.nearby?.isNotEmpty() == true }.crag?.eventSink?.invoke(CragEvent.Pick(null))
            val none = awaitUntil { it.crag?.noneChosen == true }
            assertEquals(CragSource.None, none.crag?.source)
            none.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        val pick = assertNotNull(putRecords.single().crag)
        assertNull(pick.site)
    }

    /** No track: no crags near it, so the strip offers None and the search, which finds a crag by name. */
    @Test
    fun aClimbWithNoTrackSearchesForItsCrag() = runTest {
        record = climb
        foundCrags = listOf(cragView("leftflank", "Left Flank"))
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitUntil { it.crag?.loading == false }
            val crag = assertNotNull(loaded.crag)
            assertTrue(crag.nearby.isEmpty())
            assertFalse(crag.hasTrack)
            assertTrue(crag.noneChosen)
            crag.query.setTextAndPlaceCursorAtEnd("left")
            val found = awaitUntil { it.crag?.results?.isNotEmpty() == true }
            assertEquals(listOf("Left Flank"), found.crag?.results?.map { it.name })
            found.crag?.eventSink?.invoke(CragEvent.Pick(leftFlank))
            assertEquals("Left Flank", awaitUntil { it.crag?.chosen != null }.crag?.chosen?.name)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** sites/crags, No GPS: with no crag near a track, the athlete's own are listed with their visits, and one picked is a change. */
    @Test
    fun aClimbWithNoCragNearATrackListsYourCrags() = runTest {
        record = climb
        yourCrags = listOf("""{"site":${cragView("leftflank", "Left Flank")},"visits":12}""")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val crag = assertNotNull(awaitUntil { it.crag?.loading == false }.crag)
            assertEquals(listOf("Left Flank" to 12), crag.yours.map { it.name to it.visits })
            assertTrue(crag.noneChosen, "listed, never chosen for her")
            crag.eventSink(CragEvent.Pick(leftFlank))
            val picked = awaitUntil { it.crag?.chosen != null }
            assertEquals(CragSource.Pick, picked.crag?.source)
            assertEquals(listOf(EditPart.Crag), picked.changes.map { it.part })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** sites/crags, A track with crags: they're listed, and no Your crags. */
    @Test
    fun aTrackWithCragsListsNoneOfYourCrags() = runTest {
        record = climb
        activityCrags = listOf(cragView("driveby", "Drive-By Crag", 310))
        yourCrags = listOf("""{"site":${cragView("leftflank", "Left Flank")},"visits":12}""")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val crag = assertNotNull(awaitUntil { it.crag?.loading == false }.crag)
            assertEquals(listOf("Drive-By Crag"), crag.nearby.map { it.name })
            assertTrue(crag.yours.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun EditActivityState.offersMap() = visibility?.categories?.any { it.category == DetailCategory.MAP } == true

    private val poolSwim =
        """{"sport":"swim","subSport":"pool","startedAt":"2026-09-30T10:00:00Z","elapsedTime":1800,""" +
            """"createdAt":"2026-09-30T10:31:00Z","title":"Morning laps"}"""
    private val northwest = "at://did:plc:importer/${Nsid.FEED_SITE}/northwest"

    /**
     * sites/venues: a pool swim's strip lists the venue its track starts in first, then the athlete's venues; a pick saves once, under Map,
     * and offers Map from the athlete's default.
     */
    @Test
    fun aPoolSwimsVenueStripListsTrackStartFirstAndSavesAPickOnce() = runTest {
        record = poolSwim
        yourVenues = listOf("""{"site":${venueView("eastside", "Eastside Pool")},"sessions":14}""")
        trackStartVenue = venueView("northwest", "Northwest Aquatics")
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.venue?.loading == false }
            val venue = assertNotNull(loaded.venue)
            assertEquals("Northwest Aquatics", venue.trackStart?.name)
            assertEquals(listOf(14), venue.yours.map { it.sessions })
            assertTrue(venue.noneChosen, "the track's venue is a suggestion only")
            assertTrue(venue.offersAsk)
            assertTrue(loaded.changes.isEmpty())
            assertFalse(loaded.offersMap(), "no map data yet")
            assertEquals(loaded.visibility?.activity, venue.audience, "unlisted, Map follows the activity")

            venue.eventSink(VenueEvent.Pick(northwest))
            // Map joins Who sees it once the pick is composed, a frame after the pick itself.
            val picked = awaitUntil { it.venue?.chosen?.uri == northwest && it.offersMap() }
            assertEquals("Northwest Aquatics", picked.venue?.chosen?.name)
            assertEquals(listOf(EditPart.Venue), picked.changes.map { it.part })
            assertTrue(picked.offersMap(), "a venue is map data")
            assertEquals(picked.visibility?.audienceOf(DetailCategory.MAP), picked.venue?.audience, "the row shows Map's audience")
            // A venue pick alone only queues a move, so Save may start and end between frames and saving may never show: tap twice at
            // once instead. The first save registers before it runs, so the second tap finds it in flight.
            picked.eventSink(EditActivityEvent.Save)
            picked.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        assertEquals(northwest, putRecords.single().venue?.site?.value, "the pick in the public record, written once")
    }

    /** None over a stored pick saves an empty pick; None with nothing stored changes nothing. */
    @Test
    fun choosingNoneOverAPickSavesAnEmptyPick() = runTest {
        record = poolSwim.dropLast(1) + ""","venue":{"site":"$northwest"}}"""
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.venue?.loading == false }
            assertEquals(northwest, loaded.venue?.chosen?.uri)
            loaded.venue?.eventSink?.invoke(VenueEvent.Pick(null))
            val none = awaitUntil { it.venue?.noneChosen == true }
            assertEquals(listOf(EditPart.Venue), none.changes.map { it.part })
            none.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        assertNull(assertNotNull(putRecords.single().venue).site)
    }

    /**
     * Use my location reads one fix, rounds it, lists the venues around it nearest first with their distances, and keeps it out of what's
     * saved: the box names only the rounded point, and neither the outbox nor the record holds it. Closing the strip drops it.
     */
    @Test
    fun useMyLocationListsVenuesNearestFirstAndNeverSavesTheFix() = runTest {
        record = poolSwim
        venuesInBox =
            listOf(
                venueView("eastside", "Eastside Pool", lat = 476500000, lng = -1222000000),
                venueView("northwest", "Northwest Aquatics", lat = 476130000, lng = -1223350000),
            )
        gate = CompletableDeferred()
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.venue?.loading == false }
            loaded.venue?.eventSink?.invoke(VenueEvent.UseLocation)
            val found = awaitUntil { it.venue?.nearby == VenueNearby.Found }
            val near = assertNotNull(found.venue).near
            assertEquals(listOf("Northwest Aquatics", "Eastside Pool"), near.map { it.name })
            assertTrue(near.first().distance!! < near.last().distance!!)
            assertEquals(1, fixReads)
            assertTrue(boxQueries.single().contains("kinds=venue"))
            assertTrue(boxQueries.single().contains("facilities=pool"))
            assertFalse(boxQueries.single().contains("476123"), "the box is built around the rounded fix")

            found.venue?.eventSink?.invoke(VenueEvent.Pick(northwest))
            // Map joins Who sees it once the pick is composed, a frame after the pick itself: Save from that frame's sink.
            val picked = awaitUntil { it.venue?.chosen?.uri == northwest && it.offersMap() }
            picked.eventSink(EditActivityEvent.Save)
            // A venue pick alone only queues a move, so Save may start and end between frames: wait for it to leave, not for saving.
            navigator.awaitPop()
            val rows = db.outbox().pending(alice.value)
            assertTrue(rows.isNotEmpty())
            rows.forEach { row ->
                val stored = "${row.payload} ${row.recordJson}"
                assertFalse(stored.contains("47.61") || stored.contains("4761") || stored.contains("-122.33"), stored)
            }
            gate.complete(Unit)
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        val saved = AtJson.encodeToString(ActivityRecord.serializer(), putRecords.single())
        assertFalse(saved.contains("47.61") || saved.contains("4761"), saved)
    }

    /** Closing the strip drops the fix and what it found; the row offers the ask again. */
    @Test
    fun closingTheStripDropsTheFix() = runTest {
        record = poolSwim
        venuesInBox = listOf(venueView("northwest", "Northwest Aquatics"))
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            awaitUntil { it.venue?.loading == false }.venue?.eventSink?.invoke(VenueEvent.UseLocation)
            awaitUntil { it.venue?.nearby == VenueNearby.Found }.venue?.eventSink?.invoke(VenueEvent.Closed)
            val closed = awaitUntil { it.venue?.nearby == VenueNearby.Offer }
            assertTrue(closed.venue?.near?.isEmpty() == true)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Near you leaves out the venues already listed above it, the track's suggestion and the athlete's own, so none shows twice. */
    @Test
    fun nearYouLeavesOutVenuesListedAbove() = runTest {
        record = poolSwim
        yourVenues = listOf("""{"site":${venueView("eastside", "Eastside Pool")},"sessions":14}""")
        trackStartVenue = venueView("northwest", "Northwest Aquatics")
        venuesInBox =
            listOf(
                venueView("northwest", "Northwest Aquatics", lat = 476130000, lng = -1223350000),
                venueView("ballard", "Ballard Pool", lat = 476700000, lng = -1223800000),
                venueView("eastside", "Eastside Pool", lat = 476500000, lng = -1222000000),
            )
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            awaitUntil { it.venue?.loading == false }.venue?.eventSink?.invoke(VenueEvent.UseLocation)
            val found = assertNotNull(awaitUntil { it.venue?.nearby == VenueNearby.Found }.venue)
            assertEquals(listOf("Ballard Pool"), found.near.map { it.name })
            assertEquals("Northwest Aquatics", found.trackStart?.name)
            assertEquals(listOf("Eastside Pool"), found.yours.map { it.name })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A screen recreated while the fix is still coming offers Use my location again, rather than finding forever. */
    @Test
    fun aScreenRecreatedWhileFindingOffersTheAskAgain() = runTest {
        record = poolSwim
        venuesInBox = listOf(venueView("northwest", "Northwest Aquatics"))
        fixGate = CompletableDeferred()
        val retained = RetainedStateRegistry()
        var saveable by mutableStateOf(SaveableStateRegistry(null) { true })
        var shown by mutableStateOf(true)
        val present = presenter(FakeNavigator(EditActivityScreen(uri)))
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides retained, LocalSaveableStateRegistry provides saveable) {
                if (shown) present() else hidden
            }
        }) {
            awaitUntil { it.venue?.loading == false }.venue?.eventSink?.invoke(VenueEvent.UseLocation)
            awaitUntil { it.venue?.nearby == VenueNearby.Finding }

            val saved = saveable.performSave()
            retained.saveAll()
            shown = false
            awaitUntil { it === hidden }
            saveable = SaveableStateRegistry(saved) { true }
            shown = true

            val back = awaitUntil { it.venue?.nearby == VenueNearby.Offer }
            fixGate.complete(Unit)
            back.venue?.eventSink?.invoke(VenueEvent.UseLocation)
            awaitUntil { it.venue?.nearby == VenueNearby.Found }
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Asking: the platform's permission first; a refusal turns the row off, and tapping again asks nothing. */
    @Test
    fun aRefusalIsNeverAskedAgain() = runTest {
        record = poolSwim
        permission = null
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            awaitUntil { it.venue?.loading == false }.venue?.eventSink?.invoke(VenueEvent.UseLocation)
            val asking = awaitUntil { it.venue?.askPermission == true }
            asking.venue?.eventSink?.invoke(VenueEvent.PermissionResult(granted = false))
            val off = awaitUntil { it.venue?.nearby == VenueNearby.Off }
            assertFalse(off.venue?.askPermission == true)
            off.venue?.eventSink?.invoke(VenueEvent.UseLocation)
            off.venue?.eventSink?.invoke(VenueEvent.Closed)
            testScheduler.runCurrent()
            for (later in cancelAndConsumeRemainingEvents().filterIsInstance<app.cash.turbine.Event.Item<EditActivityState>>()) {
                assertEquals(VenueNearby.Off, later.value.venue?.nearby)
                assertFalse(later.value.venue?.askPermission == true, "no second ask")
            }
            assertEquals(0, fixReads)
        }
    }

    /** A granted ask reads the fix; an empty box says no venues are mapped near. */
    @Test
    fun noVenuesNearby() = runTest {
        record = poolSwim
        permission = null
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            awaitUntil { it.venue?.loading == false }.venue?.eventSink?.invoke(VenueEvent.UseLocation)
            awaitUntil { it.venue?.askPermission == true }.venue?.eventSink?.invoke(VenueEvent.PermissionResult(granted = true))
            val none = awaitUntil { it.venue?.nearby == VenueNearby.NoneNearby }
            assertTrue(none.venue?.near?.isEmpty() == true)
            assertEquals(1, fixReads)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** No fix from the platform reads as location off. */
    @Test
    fun noFixIsLocationOff() = runTest {
        record = poolSwim
        fix = null
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            awaitUntil { it.venue?.loading == false }.venue?.eventSink?.invoke(VenueEvent.UseLocation)
            awaitUntil { it.venue?.nearby == VenueNearby.Off }
            assertTrue(boxQueries.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Where the platform has no location (the web), there is no Nearby row; the search still finds venues by name. */
    @Test
    fun noLocationNoNearbyRowButSearch() = runTest {
        record = poolSwim
        permission = false
        foundVenues = listOf(venueView("eastside", "Eastside Pool"))
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val venue = assertNotNull(awaitUntil { it.venue?.loading == false }.venue)
            assertFalse(venue.offersNearby)
            venue.query.setTextAndPlaceCursorAtEnd("east")
            val found = awaitUntil { it.venue?.results?.isNotEmpty() == true }
            assertEquals(listOf("Eastside Pool"), found.venue?.results?.map { it.name })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** No venue admits a ride or an open-water dive: no strip. */
    @Test
    fun aDiveHasNoVenueStrip() = runTest {
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertNull(awaitLoaded().venue)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Only a climb visits a crag: a dive has no strip. */
    @Test
    fun aDiveHasNoCragStrip() = runTest {
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertNull(awaitLoaded().crag)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNewSportIsSavedWithTheRest() = runTest {
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitLoaded()
            assertTrue(loaded.changes.isEmpty())
            assertFalse(loaded.canSave, "nothing to save yet")
            val ccr = ActivityType(Sport.DIVE, SubSport.CCR)
            assertNotNull(loaded.sport).eventSink(ActivityTypeEvent.Select(ccr))
            val changed = awaitUntil { it.type == ccr }
            assertEquals(listOf(EditPart.Sport), changed.changes.map { it.part })
            changed.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            val saved = putRecords.single()
            assertEquals(Sport.DIVE, saved.sport)
            assertEquals(SubSport.CCR, saved.subSport)
            assertEquals("Blue Hole", saved.title)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun twoChangesAreCountedAndUndoingOneLeavesTheOther() = runTest {
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitLoaded()
            loaded.title.setTextAndPlaceCursorAtEnd("Blue Hole at dawn")
            assertNotNull(loaded.sport).eventSink(ActivityTypeEvent.Select(ActivityType(Sport.DIVE, SubSport.GAUGE)))
            val two = awaitUntil { it.changes.size == 2 }
            assertEquals(listOf(EditPart.Sport, EditPart.Title), two.changes.map { it.part })
            loaded.title.setTextAndPlaceCursorAtEnd("Blue Hole")
            val one = awaitUntil { it.changes.size == 1 }
            assertEquals(listOf(EditPart.Sport), one.changes.map { it.part })
            assertTrue(one.canSave)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theRecordingsRowsWaitWhileAChangeIsUnsaved() = runTest {
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitLoaded()
            val recording = assertNotNull(loaded.recording, "a dive can still be combined")
            assertTrue(recording.offersCombine)
            assertFalse(recording.locked)

            loaded.title.setTextAndPlaceCursorAtEnd("Renamed")
            val locked = awaitUntil { it.recording?.locked == true }
            locked.eventSink(EditActivityEvent.OpenCombine)
            locked.eventSink(EditActivityEvent.OpenTrim)
            testScheduler.runCurrent()
            navigator.expectNoGoToEvents()

            loaded.title.setTextAndPlaceCursorAtEnd("Blue Hole")
            val open = awaitUntil { it.recording?.locked == false }
            open.eventSink(EditActivityEvent.OpenCombine)
            assertEquals(CombinePickerScreen(uri), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun comingBackFromATrimFillsTheFormFromTheTrimmedActivity() = runTest {
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            awaitLoaded()
            val stored = AtJson.decodeFromString(ActivityRecord.serializer(), record)
            feed.rewrites.set(AtUri(uri), stored.copy(title = "Blue Hole trimmed", elapsedTime = 1500))
            // Every state shares the one title field, so wait for the trimmed recording itself, not only the title it shows.
            val trimmed = awaitUntil { it.title.text.toString() == "Blue Hole trimmed" && it.recording?.elapsedSeconds == 1500L }
            assertTrue(trimmed.changes.isEmpty(), "the trim is saved, so nothing is unsaved")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aTrimTheAppViewCaughtUpWithStaysOnTheForm() = runTest {
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            awaitLoaded()
            val trimmedRecord =
                AtJson.decodeFromString(ActivityRecord.serializer(), record).copy(title = "Blue Hole trimmed", elapsedTime = 1500)
            feed.rewrites.set(AtUri(uri), trimmedRecord)
            awaitUntil { it.title.text.toString() == "Blue Hole trimmed" }
            // The AppView now serves the trim (with a distance it worked out), and another read of it stops laying the rewrite over.
            record = AtJson.encodeToString(ActivityRecord.serializer(), trimmedRecord.copy(distance = 4200))
            feed.rewrites.forget(AtUri(uri))
            // Edit loads the activity again rather than going back to the load from before the trim.
            val caughtUp = awaitUntil { it.recording?.distanceMeters == 4200L }
            assertEquals(1500, caughtUp.recording?.elapsedSeconds)
            assertEquals("Blue Hole trimmed", caughtUp.title.text.toString(), "never back to the untrimmed activity")
            assertTrue(caughtUp.changes.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** clubs/club-feed, Kept off: Edit offers Show in club feeds to an athlete in a club and saves it with the rest. */
    @Test
    fun keepingAnActivityOffClubFeedsIsSavedAsAChange() = runTest {
        inAClub = true
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val offered = awaitUntil { it.visibility?.clubsShown == true }
            assertTrue(offered.changes.isEmpty())
            assertNotNull(offered.visibility).eventSink(VisibilityEvent.ClubsShownChanged(false))
            val changed = awaitUntil { it.visibility?.clubsShown == false }
            assertEquals(listOf(EditPart.Visibility), changed.changes.map { it.part })
            changed.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            assertEquals(true, putRecords.single().clubsHidden)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** clubs/club-feed: an activity already kept off shows the switch outside clubs too, so it can be put back. */
    @Test
    fun anActivityKeptOffCanBePutBackOutsideClubs() = runTest {
        record = record.dropLast(1) + ""","clubsHidden":true}"""
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.visibility?.clubsShown == false }
            assertNotNull(loaded.visibility).eventSink(VisibilityEvent.ClubsShownChanged(true))
            awaitUntil { it.visibility?.clubsShown == true }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            assertNull(putRecords.single().clubsHidden, "back on leaves the field out")
            cancelAndIgnoreRemainingEvents()
        }
    }

    // climbing/route-ticks: the Routes strip.

    private fun routeAt(rkey: String) = "at://did:plc:importer/${Nsid.FEED_ROUTE}/$rkey"

    private fun routeView(rkey: String, name: String, grade: String?, system: String? = "yds", style: String = "sport"): String {
        val graded = grade?.let { """"grade":"$it","gradeSystem":"$system",""" }.orEmpty()
        return """{"uri":"${routeAt(rkey)}","cid":"bafy$rkey","creator":{"did":"did:plc:importer","handle":"importer.test"},""" +
            """"record":{"${'$'}type":"${Nsid.FEED_ROUTE}","crag":{"uri":"$leftFlank","cid":"bafycrag"},"name":"$name",""" +
            """"style":"$style",$graded"length":25,"source":"osm","license":"ODbL-1.0","createdAt":"2026-01-01T00:00:00Z"},""" +
            """"crag":{"uri":"$leftFlank","kind":"crag","name":"Left Flank"},"ascents":3,"climbers":2}"""
    }

    private val snyder = routeView("snyder", "Return of Chris Snyder", "5.11c")
    private val bathtub = routeView("bathtub", "Bathtub Mary", "5.10a")

    /** A climb at Left Flank (its track's crag) whose routes are Bathtub Mary and Return of Chris Snyder. */
    private fun climbAtLeftFlank() {
        record = climb
        activityCrags = listOf(cragView("leftflank", "Left Flank", 40, chosen = true))
        cragRoutes = listOf(bathtub, snyder)
    }

    private suspend fun ReceiveTurbine<EditActivityState>.openSheetOn(uri: String): EditActivityState {
        val shown = awaitUntil { it.ticks != null && it.crag?.chosen != null }
        assertNotNull(shown.ticks).eventSink(TicksEvent.OpenAdd)
        val listed = awaitUntil { it.ticks?.add?.cragRoutes?.size == 2 }
        assertNotNull(listed.ticks).eventSink(TicksEvent.PickRoute(uri))
        return awaitUntil { it.ticks?.sheet != null }
    }

    /** Add route lists the crag's routes; the sheet adds a tick, edits it and removes it, and the Save bar names Routes. */
    @Test
    fun aTickIsAddedEditedAndRemoved() = runTest {
        climbAtLeftFlank()
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val open = openSheetOn(routeAt("snyder"))
            assertEquals("Left Flank", open.ticks?.add?.cragName)
            assertEquals(listOf("Bathtub Mary", "Return of Chris Snyder"), open.ticks?.add?.cragRoutes?.map { it.name })
            val sheet = assertNotNull(open.ticks?.sheet)
            assertFalse(sheet.existing)
            assertNull(sheet.result)
            assertFalse(sheet.canConfirm, "a result first")
            assertEquals("5.11c", sheet.felt)
            assertTrue(sheet.offersFelt)
            assertEquals(
                listOf(TickResult.ONSIGHT, TickResult.FLASH, TickResult.REDPOINT, ""),
                sheet.choices.map { it.result },
                "More… last",
            )

            val sink = assertNotNull(open.ticks).eventSink
            sink(TicksEvent.ChooseResult(TickResult.REDPOINT))
            sink(TicksEvent.StepFelt(-1))
            sheet.note.setTextAndPlaceCursorAtEnd("Clipped the chains at last")
            val ready = awaitUntil { it.ticks?.sheet?.felt == "5.11b" && it.ticks?.sheet?.canConfirm == true }
            assertNotNull(ready.ticks).eventSink(TicksEvent.Confirm)
            val added = awaitUntil { it.ticks?.tickCount == 1 && it.ticks?.sheet == null }
            assertNull(added.ticks?.add, "Add route closes with the tick added")
            val tick = assertNotNull(added.ticks).tickAt(0).tick
            assertEquals(TickResult.REDPOINT, tick.result)
            assertEquals("5.11b", tick.feltGrade)
            assertEquals("Clipped the chains at last", tick.note)
            assertEquals(listOf(EditPart.Routes), added.changes.map { it.part })
            // Ticks is offered once the strip lists a tick.
            awaitUntil { state -> state.visibility?.categories.orEmpty().any { it.category == DetailCategory.TICKS } }

            assertNotNull(added.ticks).eventSink(TicksEvent.OpenTick(0))
            val editing = awaitUntil { it.ticks?.sheet?.existing == true }
            assertEquals(TickResult.REDPOINT, editing.ticks?.sheet?.result)
            assertEquals("5.11b", editing.ticks?.sheet?.felt)
            assertEquals("Clipped the chains at last", editing.ticks?.sheet?.note?.text.toString())
            assertNotNull(editing.ticks).eventSink(TicksEvent.ChooseResult(TickResult.FLASH))
            assertNotNull(editing.ticks).eventSink(TicksEvent.Confirm)
            val edited = awaitUntil { it.ticks?.sheet == null && it.ticks?.ticks?.firstOrNull()?.tick?.result == TickResult.FLASH }
            assertEquals(1, edited.ticks?.tickCount)

            assertNotNull(edited.ticks).eventSink(TicksEvent.OpenTick(0))
            assertNotNull(awaitUntil { it.ticks?.sheet?.existing == true }.ticks).eventSink(TicksEvent.Remove)
            val removed = awaitUntil { it.ticks?.tickCount == 0 }
            assertTrue(removed.changes.isEmpty(), "back to none, as saved")
            awaitUntil { state -> state.visibility?.categories.orEmpty().none { it.category == DetailCategory.TICKS } }
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** One tick per route: Add route marks a route already ticked with its result, and picking it opens that tick, not a second one. */
    @Test
    fun pickingATickedRouteOpensItsTick() = runTest {
        climbAtLeftFlank()
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val open = openSheetOn(routeAt("snyder"))
            assertNotNull(open.ticks).eventSink(TicksEvent.ChooseResult(TickResult.REDPOINT))
            assertNotNull(awaitUntil { it.ticks?.sheet?.canConfirm == true }.ticks).eventSink(TicksEvent.Confirm)
            val added = awaitUntil { it.ticks?.tickCount == 1 && it.ticks?.sheet == null }

            assertNotNull(added.ticks).eventSink(TicksEvent.OpenAdd)
            val listed = awaitUntil { it.ticks?.add?.cragRoutes?.size == 2 }
            val add = assertNotNull(listed.ticks?.add)
            assertEquals(TickResult.REDPOINT, add.tickedResult(routeAt("snyder")))
            assertNull(add.tickedResult(routeAt("bathtub")))

            assertNotNull(listed.ticks).eventSink(TicksEvent.PickRoute(routeAt("snyder")))
            val reopened = awaitUntil { it.ticks?.sheet != null }
            val sheet = assertNotNull(reopened.ticks?.sheet)
            assertTrue(sheet.existing, "the route's tick, not a second one")
            assertEquals(TickResult.REDPOINT, sheet.result)
            assertNotNull(reopened.ticks).eventSink(TicksEvent.ChooseResult(TickResult.FLASH))
            assertNotNull(awaitUntil { it.ticks?.sheet?.result == TickResult.FLASH }.ticks).eventSink(TicksEvent.Confirm)
            val kept = awaitUntil { it.ticks?.sheet == null && it.ticks?.tickAt(0)?.tick?.result == TickResult.FLASH }
            assertEquals(1, kept.ticks?.tickCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Save names Routes and writes the ticks with the activity, by their Ticks tier (the activity's here: on the record). */
    @Test
    fun savingWritesTheTicks() = runTest {
        climbAtLeftFlank()
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val open = openSheetOn(routeAt("bathtub"))
            assertNotNull(open.ticks).eventSink(TicksEvent.ChooseResult(TickResult.ONSIGHT))
            awaitUntil { it.ticks?.sheet?.canConfirm == true }.ticks?.eventSink?.invoke(TicksEvent.Confirm)
            val changed = awaitUntil { it.changes.isNotEmpty() }
            assertEquals(listOf(EditPart.Routes), changed.changes.map { it.part })
            changed.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        val saved = assertNotNull(putRecords.last().ticks).single()
        assertEquals(StrongRef(AtUri(routeAt("bathtub")), Cid("bafybathtub")), saved.route)
        assertEquals(TickResult.ONSIGHT, saved.result)
        assertNull(saved.feltGrade, "felt as given says nothing more")
        assertNull(saved.note)
    }

    /** More… opens the rarer route results. */
    @Test
    fun moreOpensTheOtherResults() = runTest {
        climbAtLeftFlank()
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val open = openSheetOn(routeAt("snyder"))
            assertNotNull(open.ticks).eventSink(TicksEvent.ChooseResult(""))
            val more = awaitUntil { it.ticks?.sheet?.moreOpen == true }
            assertEquals(
                listOf(
                    TickResult.ONSIGHT,
                    TickResult.FLASH,
                    TickResult.REDPOINT,
                    TickResult.PINKPOINT,
                    TickResult.REPEAT,
                    TickResult.ATTEMPT,
                    TickResult.TOP_ROPE,
                    TickResult.FOLLOW,
                ),
                more.ticks?.sheet?.choices?.map { it.result },
            )
            assertNull(more.ticks?.sheet?.result, "More… chooses nothing")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A boulder problem offers Flash, Send, Repeat and Attempt, no More…, and Felt like steps a V grade at a time. */
    @Test
    fun aBoulderProblemOffersBoulderResults() = runTest {
        climbAtLeftFlank()
        cragRoutes = listOf(routeView("mercy", "Mercy the Huff", "V4", system = "vScale", style = "boulder"), bathtub)
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val open = openSheetOn(routeAt("mercy"))
            val sheet = assertNotNull(open.ticks?.sheet)
            assertTrue(sheet.boulder)
            assertEquals(
                listOf(TickResult.FLASH, TickResult.REDPOINT, TickResult.REPEAT, TickResult.ATTEMPT),
                sheet.choices.map { it.result },
            )
            assertEquals("V4", sheet.felt)
            assertNotNull(open.ticks).eventSink(TicksEvent.StepFelt(-1))
            awaitUntil { it.ticks?.sheet?.felt == "V3" }.ticks?.eventSink?.invoke(TicksEvent.StepFelt(2))
            awaitUntil { it.ticks?.sheet?.felt == "V5" }
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A route without a grade in a known system has no Felt like stepper. */
    @Test
    fun anUngradedRouteHasNoFeltLike() = runTest {
        climbAtLeftFlank()
        cragRoutes = listOf(routeView("project", "The Project", null), bathtub)
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val sheet = assertNotNull(openSheetOn(routeAt("project")).ticks?.sheet)
            assertFalse(sheet.offersFelt)
            assertNull(sheet.felt)
            assertNull(sheet.feltGiven)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A climb's saved ticks fill the strip, each with its served route, one whose route isn't indexed kept unlisted; Ticks is offered. */
    @Test
    fun savedTicksFillTheStrip() = runTest {
        val tick = """{"route":{"uri":"${routeAt("snyder")}","cid":"bafysnyder"},"result":"redpoint","feltGrade":"5.11b"}"""
        val unlisted = """{"route":{"uri":"at://${alice.value}/${Nsid.FEED_ROUTE}/3knew","cid":"bafynewx"},"result":"flash"}"""
        record = climb.dropLast(1) + ""","ticks":[$tick,$unlisted]}"""
        val routeBasic =
            """{"uri":"${routeAt("snyder")}","crag":{"uri":"$leftFlank","kind":"crag","name":"Left Flank"},""" +
                """"name":"Return of Chris Snyder","style":"sport","grade":"5.11c","gradeSystem":"yds"}"""
        viewTicks = """[{"tick":$tick,"route":$routeBasic,"firstSend":true}]"""
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitUntil { it.ticks?.tickCount == 2 }
            val ticks = assertNotNull(loaded.ticks)
            assertEquals("Return of Chris Snyder", ticks.tickAt(0).route.name)
            assertTrue(ticks.tickAt(0).listed)
            assertFalse(ticks.tickAt(1).listed)
            assertEquals(
                AppText.Plural("ticks_strip_summary", 2, persistentListOf(AppText.whole(2), AppText.written("5.11c"))),
                TicksTexts.summary(ticks),
                "2 routes · hardest 5.11c",
            )
            assertTrue(loaded.changes.isEmpty())
            assertTrue(loaded.visibility?.categories.orEmpty().any { it.category == DetailCategory.TICKS })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Only an outdoor climb takes ticks: an indoor climb and a dive have no Routes strip. */
    @Test
    fun anIndoorClimbHasNoRoutesStrip() = runTest {
        record = climb.dropLast(1) + ""","subSport":"indoor"}"""
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitLoaded()
            assertNull(loaded.ticks)
            assertFalse(loaded.visibility?.categories.orEmpty().any { it.category == DetailCategory.TICKS })
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Add a missing route opens the form at the crag with the typed name; the route it hands back opens the sheet, ticked by its ref. */
    @Test
    fun aMissingRouteIsAddedAndTicked() = runTest {
        climbAtLeftFlank()
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            awaitUntil { it.ticks != null && it.crag?.chosen != null }.ticks?.eventSink?.invoke(TicksEvent.OpenAdd)
            val adding = awaitUntil { it.ticks?.add?.offersMissing == true }
            assertNotNull(adding.ticks?.add).query.setTextAndPlaceCursorAtEnd("Crack Attack")
            awaitUntil { it.ticks?.add?.query?.text?.toString() == "Crack Attack" }.ticks?.eventSink?.invoke(TicksEvent.AddMissing)
            assertEquals(CreateRouteScreen(leftFlank, "Left Flank", "Crack Attack"), navigator.awaitNextScreen())

            val ref = StrongRef(AtUri("at://${alice.value}/${Nsid.FEED_ROUTE}/3kcrack"), TicksChange.PENDING_ROUTE_CID)
            val view =
                RouteViewBasic(
                    uri = ref.uri,
                    crag = SiteViewBasic(AtUri(leftFlank), kind = SiteKind.CRAG, name = "Left Flank"),
                    name = "Crack Attack",
                    style = "trad",
                    grade = "5.9",
                    gradeSystem = "yds",
                )
            routePicks.pick(PickedRoute(leftFlank, ref, view, added = true))
            val sheet = awaitUntil { it.ticks?.sheet?.route?.name == "Crack Attack" }
            assertNull(routePicks.pending, "taken")
            assertNotNull(sheet.ticks).eventSink(TicksEvent.ChooseResult(TickResult.ONSIGHT))
            awaitUntil { it.ticks?.sheet?.canConfirm == true }.ticks?.eventSink?.invoke(TicksEvent.Confirm)
            val added = awaitUntil { it.ticks?.tickCount == 1 }
            assertEquals(ref, added.ticks?.tickAt(0)?.tick?.route)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Back from Add a missing route, the track's crag stays chosen though its re-read fails, so the route handed back is still ticked. */
    @Test
    fun aMissingRouteIsTakenWhenTheCragsReReadFailsOnReturn() = runTest {
        climbAtLeftFlank()
        val retained = RetainedStateRegistry()
        var saveable by mutableStateOf(SaveableStateRegistry(null) { true })
        var shown by mutableStateOf(true)
        val present = presenter(FakeNavigator(EditActivityScreen(uri)))
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides retained, LocalSaveableStateRegistry provides saveable) {
                if (shown) present() else hidden
            }
        }) {
            awaitUntil { it.ticks != null && it.crag?.chosen?.uri == leftFlank }

            val saved = saveable.performSave()
            retained.saveAll()
            shown = false
            awaitUntil { it === hidden }
            failActivityCrags = true
            val ref = StrongRef(AtUri("at://${alice.value}/${Nsid.FEED_ROUTE}/3kcrack"), TicksChange.PENDING_ROUTE_CID)
            val view =
                RouteViewBasic(
                    uri = ref.uri,
                    crag = SiteViewBasic(AtUri(leftFlank), kind = SiteKind.CRAG, name = "Left Flank"),
                    name = "Crack Attack",
                    style = "trad",
                )
            routePicks.pick(PickedRoute(leftFlank, ref, view, added = true))
            saveable = SaveableStateRegistry(saved) { true }
            shown = true

            awaitUntil { it.ticks?.sheet?.route?.name == "Crack Attack" }
            assertNull(routePicks.pending, "taken")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * Shows [present], [fill]s its form, then puts another page over it and comes back, as the back stack does: what's saved is restored,
     * what's retained is kept and the rest starts over. [away] runs under the other page, and [back] once the screen shows again.
     */
    private suspend fun throughAnotherPage(
        present: @Composable () -> EditActivityState,
        fill: suspend ReceiveTurbine<EditActivityState>.() -> Unit,
        away: () -> Unit = {},
        back: suspend ReceiveTurbine<EditActivityState>.() -> Unit,
    ) {
        val retained = RetainedStateRegistry()
        var saveable by mutableStateOf(SaveableStateRegistry(null) { true })
        var shown by mutableStateOf(true)
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides retained, LocalSaveableStateRegistry provides saveable) {
                if (shown) present() else hidden
            }
        }) {
            fill()
            val saved = saveable.performSave()
            retained.saveAll()
            shown = false
            awaitUntil { it === hidden }
            away()
            saveable = SaveableStateRegistry(saved) { true }
            shown = true
            back()
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Types a description, adds a photo and sets the audience to Followers on a loaded climb. */
    private suspend fun ReceiveTurbine<EditActivityState>.changeDescriptionPhotosAndAudience() {
        val loaded = awaitUntil { it.details != null && it.ticks != null && it.crag?.chosen?.uri == leftFlank && it.visibility != null }
        val details = assertNotNull(loaded.details)
        details.description.setTextAndPlaceCursorAtEnd("Windy at the top")
        details.eventSink(DetailsEvent.PhotosPicked(persistentListOf(picked)))
        assertNotNull(loaded.visibility).eventSink(VisibilityEvent.ActivityChanged(Visibility.FOLLOWERS))
        awaitUntil { state -> state.changes.map { it.part }.containsAll(typedParts) }
    }

    private val typedParts = listOf(EditPart.Title, EditPart.Photos, EditPart.Visibility)

    private fun assertStillTyped(state: EditActivityState) {
        assertEquals("Windy at the top", state.details?.description?.text.toString())
        assertEquals(1, state.details?.media?.size)
        assertEquals(Visibility.FOLLOWERS, state.visibility?.activity)
        assertEquals(typedParts, state.changes.map { it.part }, "the save bar still counts them")
    }

    /** record/manual-entry, Nothing typed is lost: backing out of Add a missing route leaves the form as it was. */
    @Test
    fun backingOutOfAnotherPageKeepsEverythingTyped() = runTest {
        climbAtLeftFlank()
        throughAnotherPage(presenter(FakeNavigator(EditActivityScreen(uri))), fill = { changeDescriptionPhotosAndAudience() }) {
            assertStillTyped(awaitUntil { it.details != null })
            // Coming back reads the activity again; its answer leaves the form alone.
            testScheduler.advanceUntilIdle()
            assertStillTyped(expectMostRecentItem())
        }
    }

    /** record/manual-entry, Nothing typed is lost: the route added is there to tick, and everything typed still is. */
    @Test
    fun returningWithAMissingRouteKeepsEverythingTyped() = runTest {
        climbAtLeftFlank()
        val ref = StrongRef(AtUri("at://${alice.value}/${Nsid.FEED_ROUTE}/3kcrack"), TicksChange.PENDING_ROUTE_CID)
        val crag = SiteViewBasic(AtUri(leftFlank), kind = SiteKind.CRAG, name = "Left Flank")
        val view = RouteViewBasic(uri = ref.uri, crag = crag, name = "Crack Attack", style = "trad")
        throughAnotherPage(
            presenter(FakeNavigator(EditActivityScreen(uri))),
            fill = { changeDescriptionPhotosAndAudience() },
            away = { routePicks.pick(PickedRoute(leftFlank, ref, view, added = true)) },
        ) {
            assertStillTyped(awaitUntil { it.ticks?.sheet?.route?.name == "Crack Attack" })
        }
    }

    /** A route search says No results only once it has answered, not while it is on its way. */
    @Test
    fun noResultsWaitsForTheSearchsAnswer() = runTest {
        climbAtLeftFlank()
        searchGate = CompletableDeferred()
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            awaitUntil { it.ticks != null && it.crag?.chosen != null }.ticks?.eventSink?.invoke(TicksEvent.OpenAdd)
            assertNotNull(awaitUntil { it.ticks?.add != null }.ticks?.add).query.setTextAndPlaceCursorAtEnd("Crack")
            awaitUntil { it.ticks?.add?.query?.text?.toString() == "Crack" }
            testScheduler.advanceUntilIdle()
            assertFalse(assertNotNull(expectMostRecentItem().ticks?.add).noResults)
            searchGate.complete(Unit)
            awaitUntil { it.ticks?.add?.noResults == true }
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A venue search says No results only once it has answered, not while it is on its way. */
    @Test
    fun venueNoResultsWaitsForTheSearchsAnswer() = runTest {
        record = poolSwim
        permission = false
        siteSearchGate = CompletableDeferred()
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val venue = assertNotNull(awaitUntil { it.venue?.loading == false }.venue)
            venue.query.setTextAndPlaceCursorAtEnd("east")
            awaitUntil { it.venue?.query?.text?.toString() == "east" }
            testScheduler.advanceUntilIdle()
            assertFalse(assertNotNull(expectMostRecentItem().venue).noResults)
            siteSearchGate.complete(Unit)
            awaitUntil { it.venue?.noResults == true }
            cancelAndIgnoreRemainingEvents()
        }
    }

    private val workout =
        """{"sport":"strength","startedAt":"2026-09-30T10:00:00Z","elapsedTime":3120,"createdAt":"2026-09-30T10:55:00Z","title":"Legs"}"""

    private fun EditActivityState.parts() = changes.map { it.part }

    private fun EditActivityState.setsAudience() = visibility?.categories?.firstOrNull { it.category == DetailCategory.SETS }?.visibility

    /** feed/set-editor, Fix a rep count: the save bar names Sets alone, and saving queues the whole list. */
    @Test
    fun aCorrectedSetIsNamedInTheSaveBarAndQueued() = runTest {
        record = workout
        servedSets = """[{"start":0,"elapsed":40,"category":"squat","reps":10},{"start":130,"elapsed":40,"category":"squat","reps":9}]"""
        val navigator = FakeNavigator(EditActivityScreen(uri))
        gate = CompletableDeferred()
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.sets?.setCount == 2 && it.setsAudience() == Visibility.PUBLIC }
            assertTrue(loaded.changes.isEmpty())
            assertNotNull(loaded.sets).eventSink(SetsEvent.OpenExercise(0))
            val sheet = assertNotNull(awaitUntil { it.sets?.sheet != null }.sets?.sheet)
            sheet.sets[1].reps.setTextAndPlaceCursorAtEnd("10")
            assertNotNull(awaitUntil { it.sets?.sheet?.sets?.get(1)?.reps?.text?.toString() == "10" }.sets).eventSink(SetsEvent.Confirm)
            val edited = awaitUntil { it.changes.isNotEmpty() }
            assertEquals(listOf(EditPart.Sets), edited.parts())
            edited.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(1, db.outbox().pending(alice.value).size, "one queued move, and no rewrite of the record beside it")
        assertEquals(2, feed.localStreams.applyTo(AtUri(uri), null)?.data?.sets?.count { it.reps == 10 }, "shown at once")
        gate.complete(Unit)
    }

    /** feed/set-editor, First set typed: Who sees it offers Sets from the first one, at the athlete's default, and not after the last. */
    @Test
    fun theFirstSetOffersItsAudienceAtTheDefault() = runTest {
        record = workout
        setsDefault = Visibility.FOLLOWERS
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitUntil { it.sets != null && it.visibility?.defaults != null }
            assertEquals(0, loaded.sets?.setCount)
            assertNull(loaded.setsAudience())
            assertNotNull(loaded.sets).eventSink(SetsEvent.AddExercise)
            assertNotNull(awaitUntil { it.sets?.picker != null }.sets).eventSink(SetsEvent.Pick("squat", null))
            val sheet = assertNotNull(awaitUntil { it.sets?.sheet != null }.sets?.sheet)
            sheet.sets.single().reps.setTextAndPlaceCursorAtEnd("5")
            assertNotNull(awaitUntil { it.sets?.sheet?.canConfirm == true }.sets).eventSink(SetsEvent.Confirm)
            val typed = awaitUntil { it.setsAudience() != null }
            assertEquals(Visibility.FOLLOWERS, typed.setsAudience())
            assertTrue(EditPart.Sets in typed.parts())

            assertNotNull(typed.sets).eventSink(SetsEvent.OpenExercise(0))
            assertNotNull(awaitUntil { it.sets?.sheet != null }.sets).eventSink(SetsEvent.RemoveExercise)
            val none = awaitUntil { it.sets?.setCount == 0 && it.setsAudience() == null }
            assertTrue(none.changes.isEmpty(), "back to none, as saved: ${none.changes}")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/set-editor, Every set removed: Sets is no longer offered, and removing them is one change, not two. */
    @Test
    fun removingEveryStoredSetStopsOfferingTheirAudience() = runTest {
        record = workout
        servedSets = """[{"start":0,"elapsed":40,"category":"squat","reps":10},{"start":40,"elapsed":90,"rest":true}]"""
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertNotNull(awaitUntil { it.setsAudience() != null }.sets).eventSink(SetsEvent.OpenExercise(0))
            assertNotNull(awaitUntil { it.sets?.sheet != null }.sets).eventSink(SetsEvent.RemoveExercise)
            val none = awaitUntil { it.sets?.setCount == 0 && it.setsAudience() == null }
            assertEquals(listOf(EditPart.Sets), none.parts())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * feed/set-editor: an answer missing sets the record counts (a part the AppView couldn't fetch) is never edited, or a save loses them.
     */
    @Test
    fun setsServedInPartCantBeEdited() = runTest {
        record = workout.replace("""{"sport"""", """{"setCount":3,"sport"""")
        servedSets = """[{"category":"squat","reps":10},{"category":"squat","reps":9}]"""
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertTrue(assertNotNull(awaitLoaded().sets).unreadable)
            cancelAndIgnoreRemainingEvents()
        }
        servedSets = null
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertTrue(assertNotNull(awaitLoaded().sets).unreadable, "none served, though the record counts three")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/set-editor, Streams fail to load: the strip can't open, and a new title is saved without touching the sets. */
    @Test
    fun setsThatCantBeReadAreLeftAsTheyAre() = runTest {
        record = workout
        failStreams = true
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitLoaded()
            assertTrue(assertNotNull(loaded.sets).unreadable)
            loaded.title.setTextAndPlaceCursorAtEnd("Heavy legs")
            val edited = awaitUntil { it.changes.isNotEmpty() }
            assertEquals(listOf(EditPart.Title), edited.parts())
            edited.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(writes.none { Nsid.FEED_ACTIVITY_STREAMS in it }, "$writes")
    }

    /** feed/set-editor, A sport without sets: a ride has no strip until it holds a set, which keeps it. */
    @Test
    fun theStripFollowsTheSportAndTheSets() = runTest {
        record = workout.replace("strength", "ride")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val ride = awaitLoaded()
            assertNull(ride.sets)
            assertNotNull(ride.sport).eventSink(ActivityTypeEvent.Select(ActivityType(Sport.HIIT)))
            val hiit = awaitUntil { it.sets != null }
            assertNotNull(hiit.sets).eventSink(SetsEvent.AddExercise)
            assertNotNull(awaitUntil { it.sets?.picker != null }.sets).eventSink(SetsEvent.Pick("plank", "plank"))
            assertNotNull(awaitUntil { it.sets?.sheet != null }.sets).eventSink(SetsEvent.TimedChanged(true))
            assertNotNull(awaitUntil { it.sets?.sheet?.timed == true }.sets?.sheet).sets.single().time.setTextAndPlaceCursorAtEnd("0:45")
            assertNotNull(awaitUntil { it.sets?.sheet?.canConfirm == true }.sets).eventSink(SetsEvent.Confirm)
            val typed = awaitUntil { it.sets?.setCount == 1 }
            assertNotNull(typed.sport).eventSink(ActivityTypeEvent.Select(ActivityType(Sport.YOGA)))
            assertEquals(1, awaitUntil { it.type?.sport == Sport.YOGA }.sets?.setCount)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A run typed in by hand: 10 km in 50 minutes. */
    private val run =
        """{"sport":"run","startedAt":"2026-09-30T10:00:20Z","elapsedTime":3000,"movingTime":3000,"distance":10000,"avgSpeed":3333,""" +
            """"createdAt":"2026-09-30T10:55:00Z","title":"Morning run"}"""

    private fun EditActivityState.audienceOf(category: String) = visibility?.categories?.firstOrNull { it.category == category }?.visibility

    /** record/manual-entry, Wrong date and distance: both strips open filled in, and the save bar names When and Figures. */
    @Test
    fun aManualEntrysDateAndFiguresAreSaved() = runTest {
        record = run
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.entry?.distanceMeters == 10_000L }
            val entry = assertNotNull(loaded.entry)
            assertFalse(entry.unreadable)
            assertEquals("50", entry.minutes.text.toString())
            assertTrue(loaded.changes.isEmpty(), "${loaded.changes}")

            entry.eventSink(EntryEvent.DatePicked(LocalDate(2026, 9, 29)))
            entry.distance.text.setTextAndPlaceCursorAtEnd("12")
            val edited = awaitUntil { it.changes.size == 2 && it.preview?.activity?.record?.distance == 12_000L }
            assertEquals(listOf(EditPart.When, EditPart.Figures), edited.parts())
            assertTrue(edited.canSave)
            edited.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        val saved = putRecords.last()
        assertEquals(Instant.parse("2026-09-29T10:00:00Z"), saved.startedAt, "a new day at the same time, on the minute")
        assertEquals(12_000, saved.distance)
        assertEquals(3_000, saved.elapsedTime)
    }

    /** A dive typed in by hand, 48 minutes to 30 m. */
    private val typedDive =
        """{"sport":"dive","startedAt":"2026-09-30T10:00:20Z","elapsedTime":2880,"dive":{"site":"Blue Hole","maxDepth":3000},""" +
            """"createdAt":"2026-09-30T10:55:00Z","title":"Morning dive"}"""

    /** feed/dive-editor, Site and depth: the save bar names Dive site and Dive, and the dive has both; putting one back takes it off. */
    @Test
    fun aTypedDivesSiteAndDepthAreSaved() = runTest {
        record = typedDive
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.entry?.dive?.maxDepthCentimeters == 3_000L }
            val dive = assertNotNull(loaded.entry?.dive)
            assertTrue(loaded.changes.isEmpty(), "${loaded.changes}")
            assertFalse(EntryFigure.Temperature in assertNotNull(loaded.entry).figures)
            dive.maxDepth.text.setTextAndPlaceCursorAtEnd("31")
            assertEquals(listOf(EditPart.Dive), awaitUntil { it.changes.isNotEmpty() }.parts())
            dive.maxDepth.text.setTextAndPlaceCursorAtEnd("30")
            assertFalse(awaitUntil { it.changes.isEmpty() }.canSave)
            dive.maxDepth.text.setTextAndPlaceCursorAtEnd("31")
            assertNotNull(loaded.details?.diveSite).setTextAndPlaceCursorAtEnd("Ginnie Springs")
            val edited = awaitUntil { it.changes.size == 2 }
            assertEquals(listOf(EditPart.DiveSite, EditPart.Dive), edited.parts())
            edited.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        // This PDS always serves the record as it was; that both last over a real one is FigurePlacesTest's.
        assertEquals("Ginnie Springs", putRecords.first().dive?.site)
        assertEquals(3_100L, putRecords.last().dive?.maxDepth)
    }

    /** feed/dive-editor, Sport changed later: a swim that holds a depth keeps the strip, so it can be cleared. */
    @Test
    fun aSwimThatHoldsADepthOffersTheDiveStrip() = runTest {
        record = typedDive.replace(""""sport":"dive"""", """"sport":"swim"""")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val dive = assertNotNull(awaitUntil { it.entry?.dive?.maxDepthCentimeters == 3_000L }.entry?.dive)
            dive.maxDepth.text.clearText()
            assertEquals(listOf(EditPart.Dive), awaitUntil { it.changes.isNotEmpty() }.parts())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A swim typed in by hand: 64 lengths of a 25 yd pool in 32:30. */
    private val typedSwim =
        """{"sport":"swim","subSport":"pool","startedAt":"2026-09-30T10:00:20Z","elapsedTime":1950,"movingTime":1950,"distance":1463,""" +
            """"poolLength":2286,"lengthCount":64,"createdAt":"2026-09-30T10:55:00Z","title":"Laps"}"""

    /** record/manual-entry, Lengths corrected: the save bar names Pool alone, and the distance follows. */
    @Test
    fun aTypedSwimsLengthsAreSavedWithTheirDistance() = runTest {
        record = typedSwim
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.entry?.pool?.count == 64 }
            assertTrue(loaded.changes.isEmpty(), "${loaded.changes}")
            assertNotNull(loaded.entry?.pool).lengths.text.setTextAndPlaceCursorAtEnd("66")
            val edited = awaitUntil { it.changes.isNotEmpty() && it.preview?.activity?.record?.distance == 1_509L }
            assertEquals(listOf(EditPart.Pool), edited.parts())
            edited.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        val saved = putRecords.last()
        assertEquals(listOf(2_286L, 66L, 1_509L), listOf(saved.poolLength?.toLong(), saved.lengthCount?.toLong(), saved.distance))
    }

    /** record/manual-entry: the strip follows the sport, stays on one that holds lengths, and a recorded or unreadable swim has none. */
    @Test
    fun theFormOffersThePoolStripToTypedPoolSwims() = runTest {
        record = run
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val loaded = awaitUntil { it.entry?.distanceMeters == 10_000L }
            assertNull(loaded.entry?.pool)
            assertNotNull(loaded.sport).eventSink(ActivityTypeEvent.Select(ActivityType(Sport.SWIM, SubSport.POOL)))
            val swim = awaitUntil { it.entry?.pool != null }
            assertNotNull(swim.entry?.pool).eventSink(PoolEvent.PoolPicked(PoolKind.Meters50))
            assertEquals(setOf(EditPart.Sport, EditPart.Pool), awaitUntil { EditPart.Pool in it.parts() }.parts().toSet())
            assertNotNull(swim.sport).eventSink(ActivityTypeEvent.Select(ActivityType(Sport.SWIM, SubSport.OPEN_WATER)))
            assertEquals(listOf(EditPart.Sport), awaitUntil { it.entry?.pool == null }.parts())
            cancelAndIgnoreRemainingEvents()
        }
        record = typedSwim.replace(""""swim","subSport":"pool"""", """"waterFitness"""")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertEquals(64, awaitUntil { it.entry?.pool != null }.entry?.pool?.count)
            cancelAndIgnoreRemainingEvents()
        }
        record = typedSwim
        failStreams = true
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertNull(awaitLoaded().entry?.pool)
            cancelAndIgnoreRemainingEvents()
        }
        failStreams = false
        servedChannels = listOf("heartRate")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertNull(awaitLoaded().entry?.pool)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/dive-editor, Recorded dive: a strip of its own, whose changes are named Dive and saved alone; none on a combined one. */
    @Test
    fun aRecordedDivesNumberIsCorrectedAndSaved() = runTest {
        servedChannels = listOf("depth")
        record = typedDive.replace(""""maxDepth"""", """"diveNumber":14,"maxDepth"""")
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.recordedDive != null }
            assertNull(loaded.entry?.dive)
            assertTrue(loaded.changes.isEmpty(), "${loaded.changes}")
            val dive = assertNotNull(loaded.dive)
            dive.diveNumber.text.setTextAndPlaceCursorAtEnd("0")
            val held = awaitUntil { it.dive?.blocked != null }
            assertFalse(held.canSave)
            dive.diveNumber.text.setTextAndPlaceCursorAtEnd("212")
            val edited = awaitUntil { it.canSave }
            assertEquals(listOf(EditPart.Dive), edited.parts())
            dive.eventSink(DiveEvent.RestoreFigure(DiveFigure.DiveNumber))
            awaitUntil { it.changes.isEmpty() }
            dive.diveNumber.text.setTextAndPlaceCursorAtEnd("212")
            awaitUntil { it.canSave }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        // DiveCorrectionPlacesTest has what sending it writes.
        val queued = db.outbox().pending(alice.value).single()
        val change = assertNotNull(AtJson.parseToJsonElement(assertNotNull(queued.payload)).jsonObject["figures"]).jsonObject
        assertEquals(listOf("dive"), change.keys.toList())
        assertEquals(listOf("diveNumber"), assertNotNull(change["dive"]).jsonObject.keys.toList())
    }

    @Test
    fun aCombinedDiveHasNoStripOfItsOwn() = runTest {
        servedChannels = listOf("depth")
        val members = listOf("3kone", "3ktwo").joinToString(",") { """"at://${alice.value}/${Nsid.FEED_ACTIVITY}/$it"""" }
        record = typedDive.replaceFirst("""{"sport"""", """{"combined":{"members":[$members],"sources":[]},"sport"""")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertNull(awaitLoaded().dive)
            cancelAndIgnoreRemainingEvents()
        }
        record = typedDive
        combinedInto = "at://${alice.value}/${Nsid.FEED_ACTIVITY}/3kboth"
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertNotNull(awaitUntil { it.dive != null }.dive?.recording)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** Whether the computer charted a temperature isn't known without the charts, so nothing is offered and the title still saves. */
    @Test
    fun aRecordedDiveWhoseChartsCantBeReadIsLeftAlone() = runTest {
        failStreams = true
        record = typedDive
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertNull(awaitLoaded().recordedDive)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** record/manual-entry, Change put back: the strips read as before and nothing is left to save. */
    @Test
    fun aFigurePutBackIsNoChange() = runTest {
        record = run
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val entry = assertNotNull(awaitUntil { it.entry?.distanceMeters == 10_000L }.entry)
            entry.distance.text.setTextAndPlaceCursorAtEnd("11")
            assertEquals(listOf(EditPart.Figures), awaitUntil { it.changes.isNotEmpty() }.parts())
            entry.distance.text.setTextAndPlaceCursorAtEnd("10")
            assertFalse(awaitUntil { it.changes.isEmpty() }.canSave)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** record/manual-entry, each error: the save bar says what to check in place of the changes. */
    @Test
    fun aFigureThatCantBeSavedHoldsEditBack() = runTest {
        record = run
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val entry = assertNotNull(awaitUntil { it.entry?.distanceMeters == 10_000L }.entry)
            entry.minutes.clearText()
            val none = awaitUntil { it.entry?.needsDuration == true }
            assertFalse(none.canSave)
            assertEquals(EntryTexts.needsDuration, none.changesLine)
            none.eventSink(EditActivityEvent.Save)
            entry.minutes.setTextAndPlaceCursorAtEnd("50")
            entry.avgHeartRate.text.setTextAndPlaceCursorAtEnd("5")
            val wrong = awaitUntil { it.entry?.avgHeartRate?.problem != null }
            assertEquals(EntryTexts.cantSave, wrong.changesTitle)
            assertEquals(wrong.entry?.blocked, wrong.changesLine)
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(writes.isEmpty(), "$writes")
    }

    /** feed/activity-visibility: a first heart rate offers its audience at the default, and not once it's cleared. */
    @Test
    fun aFirstHeartRateOffersItsAudienceAtTheDefault() = runTest {
        record = run
        heartRateDefault = Visibility.SELF
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.entry?.distanceMeters == 10_000L && it.visibility?.defaults != null }
            assertNull(loaded.audienceOf(DetailCategory.HEART_RATE))
            val heartRate = assertNotNull(loaded.entry).avgHeartRate.text
            heartRate.setTextAndPlaceCursorAtEnd("148")
            val typed = awaitUntil { it.audienceOf(DetailCategory.HEART_RATE) != null }
            assertEquals(Visibility.SELF, typed.audienceOf(DetailCategory.HEART_RATE))
            assertTrue(EditPart.Figures in typed.parts(), "${typed.changes}")
            heartRate.clearText()
            val cleared = awaitUntil { it.audienceOf(DetailCategory.HEART_RATE) == null }
            assertTrue(cleared.changes.isEmpty(), "${cleared.changes}")
            heartRate.setTextAndPlaceCursorAtEnd("148")
            awaitUntil { it.audienceOf(DetailCategory.HEART_RATE) == Visibility.SELF && it.canSave }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        assertTrue(putRecords.all { it.avgHeartRate == null }, "never in the public record")
        assertTrue("put self" in writes, "$writes")
    }

    /** feed/figure-corrections, Gaps on a GPS ride: heart rate is offered, not the distance its track gives, and there is no When. */
    @Test
    fun aRecordingOffersOnlyItsGaps() = runTest {
        servedChannels = listOf("power")
        record = run.replace("""{"sport"""", """{"polyline":"_p~iF~ps|U_ulLnnqC","sport"""")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val entry = assertNotNull(awaitUntil { it.entry?.correction != null }.entry)
            assertFalse(entry.unreadable)
            assertFalse(entry.offersTimes)
            assertTrue(EntryFigure.AvgHeartRate in entry.figures, "${entry.figures}")
            assertFalse(EntryFigure.Distance in entry.figures, "${entry.figures}")
            assertFalse(EntryFigure.AvgPower in entry.figures, "it has a power chart: ${entry.figures}")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/figure-corrections: a combined activity's figures come from its members, so it has no strip. */
    @Test
    fun aCombinedActivityHasNoFigureStrips() = runTest {
        val members = listOf("3kone", "3ktwo").joinToString(",") { """"at://${alice.value}/${Nsid.FEED_ACTIVITY}/$it"""" }
        record = run.replace("""{"sport"""", """{"combined":{"members":[$members],"sources":[]},"sport"""")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertNull(awaitLoaded().entry)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/figure-corrections, Wrong treadmill distance: the save bar names Figures, and the record keeps what was recorded. */
    @Test
    fun aTreadmillRunsDistanceIsCorrected() = runTest {
        servedChannels = listOf("heartRate")
        record = run
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.entry?.distanceMeters == 10_000L }
            assertTrue(loaded.changes.isEmpty(), "${loaded.changes}")
            assertNotNull(loaded.entry).distance.text.setTextAndPlaceCursorAtEnd("12")
            val edited = awaitUntil { it.changes.isNotEmpty() && it.preview?.activity?.record?.distance == 12_000L }
            assertEquals(listOf(EditPart.Figures), edited.parts())
            assertEquals(10_000L, edited.entry?.correction?.recordedDistance)
            assertTrue(edited.canSave)
            edited.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        val saved = putRecords.last()
        assertEquals(12_000L to 10_000L, saved.distance to saved.recordedDistance)
        assertEquals(listOf(TypedFigure.DISTANCE), saved.typedFigures)
        assertEquals(3_000, saved.elapsedTime)
        assertEquals(Instant.parse("2026-09-30T10:00:20Z"), saved.startedAt)
    }

    /** feed/figure-corrections: a typed heart rate offers its audience at the default, and is stored there with its mark. */
    @Test
    fun aFigureAddedToARecordingGoesToItsOwnAudience() = runTest {
        servedChannels = listOf("power")
        record = run
        heartRateDefault = Visibility.SELF
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.entry?.distanceMeters == 10_000L && it.visibility?.defaults != null }
            assertNull(loaded.audienceOf(DetailCategory.HEART_RATE))
            assertNotNull(loaded.audienceOf(DetailCategory.POWER), "a category with only a chart keeps its choice")
            assertNotNull(loaded.entry).avgHeartRate.text.setTextAndPlaceCursorAtEnd("148")
            awaitUntil { it.audienceOf(DetailCategory.HEART_RATE) == Visibility.SELF && it.canSave }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        assertTrue(putRecords.all { it.avgHeartRate == null && it.typedFigures.isNullOrEmpty() }, "the public record names nothing")
        assertTrue("put self" in writes, "$writes")
    }

    /** feed/figure-corrections, Couldn't be read: one strip says so, and the rest of the form still saves. */
    @Test
    fun aRecordingThatCantBeReadLeavesItsFiguresAlone() = runTest {
        failStreams = true
        record = run.replace("""{"sport"""", """{"polyline":"_p~iF~ps|U_ulLnnqC","sport"""")
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitLoaded()
            val entry = assertNotNull(loaded.entry)
            assertTrue(entry.unreadable && !entry.offersTimes)
            loaded.title.setTextAndPlaceCursorAtEnd("Lunch run")
            awaitUntil { it.canSave }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        assertEquals("Lunch run" to 10_000L, putRecords.last().let { it.title to it.distance })
    }

    /** record/manual-entry, Couldn't be loaded: the strips say so and the rest of the form still saves, touching no figure. */
    @Test
    fun figuresThatCantBeReadAreLeftAsTheyAre() = runTest {
        record = run
        failSource = true
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitLoaded()
            assertTrue(assertNotNull(loaded.entry).unreadable)
            loaded.title.setTextAndPlaceCursorAtEnd("Lunch run")
            awaitUntil { it.canSave }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        assertEquals("Lunch run" to 10_000L, putRecords.last().let { it.title to it.distance?.toLong() })
        failStreams = true
        failSource = false
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertTrue(assertNotNull(awaitLoaded().entry).unreadable, "its streams might have been a recording")
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** record/manual-entry, Offline member: when its combined activity can't be read, nothing is saved and the form says why. */
    @Test
    fun aMemberWhoseCombinedActivityCantBeReadSavesNothing() = runTest {
        record = run
        combinedInto = "at://${alice.value}/${Nsid.FEED_ACTIVITY}/3kboth"
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val entry = assertNotNull(awaitUntil { it.entry?.distanceMeters == 10_000L }.entry)
            entry.distance.text.setTextAndPlaceCursorAtEnd("12")
            val edited = awaitUntil { it.canSave }
            pdsOffline = true
            edited.eventSink(EditActivityEvent.Save)
            val failed = awaitUntil { it.error != null }
            assertEquals("12", failed.entry?.distance?.text?.text.toString(), "still as typed")
            cancelAndIgnoreRemainingEvents()
        }
        assertTrue(db.outbox().pending(alice.value).isEmpty(), "nothing queued")
        assertTrue(writes.isEmpty(), "$writes")
    }

    /** feed/time-correction: the save bar names When, and the record keeps the recorded start beside the corrected one. */
    @Test
    fun aRecordingsStartIsCorrected() = runTest {
        servedChannels = listOf("heartRate")
        record = run
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.entry?.move != null }
            assertTrue(loaded.changes.isEmpty(), "${loaded.changes}")
            loaded.entry!!.eventSink(EntryEvent.ByAmountChanged(true))
            awaitUntil { it.entry?.move?.byAmount == true }.entry!!.eventSink(EntryEvent.LaterChanged(false))
            loaded.entry!!.move!!.hours.setTextAndPlaceCursorAtEnd("7")
            val edited = awaitUntil { it.changes.isNotEmpty() && it.canSave }
            assertEquals(listOf(EditPart.When), edited.parts())
            edited.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        val saved = putRecords.last()
        assertEquals(Instant.parse("2026-09-30T03:00:20Z"), saved.startedAt)
        assertEquals(Instant.parse("2026-09-30T10:00:20Z"), saved.recordedStart?.at)
        assertEquals(10_000L, saved.distance)
        assertEquals(3_000, saved.elapsedTime)
    }

    /** Its charts couldn't be read, so its figures stay, but its start can still be corrected. */
    @Test
    fun aRecordingWhoseChartsCantBeReadCanStillBeMoved() = runTest {
        failStreams = true
        record = run.replace("""{"sport"""", """{"polyline":"_p~iF~ps|U_ulLnnqC","sport"""")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val entry = assertNotNull(awaitUntil { it.entry?.move != null }.entry)
            assertTrue(entry.unreadable && entry.offersWhen && !entry.whenUnreadable)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** A recorded swim of 10 lengths of 25 m, the 5th with a missed turn. */
    private val recordedSwim =
        """{"sport":"swim","subSport":"pool","startedAt":"2026-09-30T10:00:20Z","elapsedTime":330,"movingTime":330,"distance":250,""" +
            """"poolLength":2500,"lengthCount":10,"lengthTimes":[30,30,30,30,60,30,30,30,30,30],"createdAt":"2026-09-30T10:55:00Z"}"""
    private val swumLengths =
        List(10) { i ->
                val start = i * 30 + if (i > 4) 30 else 0
                """{"start":$start,"elapsed":${if (i == 4) 60 else 30},"stroke":"freestyle","strokes":${if (i == 4) 36 else 18}}"""
            }
            .joinToString(",", "[", "]")

    /** feed/length-editor: the save bar names Lengths alone, the preview follows, and what was recorded is kept beside it. */
    @Test
    fun aMissedTurnIsSplitAndSaved() = runTest {
        servedLengths = swumLengths
        record = recordedSwim
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.lengths != null }
            assertTrue(loaded.changes.isEmpty(), "${loaded.changes}")
            assertNull(loaded.entry?.pool, "a typed swim's strip")
            val lengths = assertNotNull(loaded.lengths)
            lengths.eventSink(lengths.toCheck.single().event)
            val edited = awaitUntil { it.changes.isNotEmpty() && it.preview?.activity?.record?.distance == 275L }
            assertEquals(listOf(EditPart.Lengths), edited.parts())
            assertTrue(edited.canSave)

            // Put back, it isn't a change.
            lengths.eventSink(LengthsEvent.Restore)
            assertNull(awaitUntil { it.changes.isEmpty() }.lengths?.recorded)
            lengths.eventSink(lengths.toCheck.single().event)
            awaitUntil { it.canSave }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        // LengthCorrectionPlacesTest has what sending it writes.
        val queued = db.outbox().pending(alice.value).single()
        val change = assertNotNull(AtJson.parseToJsonElement(assertNotNull(queued.payload)).jsonObject["figures"]).jsonObject
        val lengths = assertNotNull(change["lengths"]).jsonObject
        assertEquals(listOf("lengths"), change.keys.toList())
        assertEquals(listOf(11, 10), listOf("lengths", "recorded").map { lengths.getValue(it).jsonArray.size })
    }

    /** A pool length that can't be saved holds Save back and is named; another sport takes the strip away, and its change with it. */
    @Test
    fun aWrongPoolHoldsARecordedSwimBack() = runTest {
        servedLengths = swumLengths
        record = recordedSwim
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            val lengths = assertNotNull(awaitUntil { it.lengths != null }.lengths)
            lengths.pool.eventSink(PoolEvent.PoolPicked(PoolKind.Other))
            lengths.pool.other.text.setTextAndPlaceCursorAtEnd("3")
            val held = awaitUntil { it.lengths?.blocked != null }
            assertFalse(held.canSave)
            assertEquals(listOf(EditPart.Lengths), held.parts())
            lengths.pool.other.text.setTextAndPlaceCursorAtEnd("33.33")
            assertTrue(awaitUntil { it.lengths?.blocked == null && it.lengths?.pool?.pool != null }.canSave)
            assertNotNull(held.sport).eventSink(ActivityTypeEvent.Select(ActivityType(Sport.RIDE)))
            assertEquals(listOf(EditPart.Sport), awaitUntil { it.lengths == null }.parts())
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/length-editor, Swim without lengths, and one whose lengths aren't on the device: the title can still be saved. */
    @Test
    fun lengthsThatCantBeReadAreLeftAsTheyAre() = runTest {
        record = recordedSwim
        failStreams = true
        val navigator = FakeNavigator(EditActivityScreen(uri))
        presenterTestOf(presenter(navigator)) {
            val loaded = awaitUntil { it.lengths != null }
            assertTrue(assertNotNull(loaded.lengths).unreadable)
            loaded.title.setTextAndPlaceCursorAtEnd("Laps")
            awaitUntil { it.canSave }.eventSink(EditActivityEvent.Save)
            navigator.awaitPop()
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(0, outbox.drain())
        assertEquals(listOf(250L, 10L), putRecords.last().let { listOf(it.distance, it.lengthCount?.toLong()) })

        // Served in part, they'd be saved in part.
        failStreams = false
        servedLengths = """[{"start":0,"elapsed":30},{"start":30,"elapsed":30}]"""
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertTrue(assertNotNull(awaitUntil { it.lengths != null }.lengths).unreadable)
            cancelAndIgnoreRemainingEvents()
        }

        servedLengths = null
        servedChannels = listOf("heartRate")
        record =
            """{"sport":"swim","startedAt":"2026-09-30T10:00:20Z","elapsedTime":330,"distance":250,"createdAt":"2026-09-30T10:55:00Z"}"""
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertNull(awaitUntil { it.entry?.distanceMeters == 250L }.lengths)
            cancelAndIgnoreRemainingEvents()
        }
    }

    /** feed/length-editor: a combined swim's lengths are its recordings', each corrected on its own. */
    @Test
    fun aCombinedSwimHasNoLengthsStrip() = runTest {
        servedLengths = swumLengths
        val members = listOf("3kone", "3ktwo").joinToString(",") { """"at://${alice.value}/${Nsid.FEED_ACTIVITY}/$it"""" }
        record = recordedSwim.replace("""{"sport"""", """{"combined":{"members":[$members],"sources":[]},"sport"""")
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertNull(awaitLoaded().lengths)
            cancelAndIgnoreRemainingEvents()
        }
        record = recordedSwim
        combinedInto = "at://${alice.value}/${Nsid.FEED_ACTIVITY}/3kboth"
        presenterTestOf(presenter(FakeNavigator(EditActivityScreen(uri)))) {
            assertEquals(1, awaitUntil { it.lengths != null }.lengths?.toCheck?.size)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
