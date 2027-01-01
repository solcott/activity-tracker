package io.github.solcott.activitytracker.app

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.data.activity.ActivityExporter
import io.github.solcott.activitytracker.data.activity.ActivityManager
import io.github.solcott.activitytracker.data.activity.ActivityMoves
import io.github.solcott.activitytracker.data.activity.ActivityPlaces
import io.github.solcott.activitytracker.data.activity.ActivityRepository
import io.github.solcott.activitytracker.data.activity.ActivityZonesStore
import io.github.solcott.activitytracker.data.activity.BlueskyPostOperation
import io.github.solcott.activitytracker.data.activity.CombineSuggestions
import io.github.solcott.activitytracker.data.activity.CommentDeletes
import io.github.solcott.activitytracker.data.activity.OutboxOperations
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.activity.PdsActivityDevicesStore
import io.github.solcott.activitytracker.data.activity.PdsActivitySourceStore
import io.github.solcott.activitytracker.data.activity.PdsActivityStreamsStore
import io.github.solcott.activitytracker.data.activity.PdsActivityTrackStore
import io.github.solcott.activitytracker.data.activity.PrivacyZones
import io.github.solcott.activitytracker.data.activity.RouteTrimmer
import io.github.solcott.activitytracker.data.activity.testFormy
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.auth.KnownAccounts
import io.github.solcott.activitytracker.data.auth.testAccountCleanups
import io.github.solcott.activitytracker.data.clubs.RaceOptInRepository
import io.github.solcott.activitytracker.data.clubs.testClubSessions
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.export.testDataExports
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feed.QuotePosts
import io.github.solcott.activitytracker.data.feed.fakeGetComments
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.importsave.testImportSaves
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.profile.BlockRepository
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.profile.ProfileSaves
import io.github.solcott.activitytracker.data.profile.ProfileTrainingVisibility
import io.github.solcott.activitytracker.data.segments.OwnGroups
import io.github.solcott.activitytracker.data.segments.SegmentNames
import io.github.solcott.activitytracker.data.segments.SegmentPublisher
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.sites.SitePublisher
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.data.sport.RecentActivityTypes
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.CommentView
import io.github.solcott.activitytracker.lexicon.app.GetComments
import io.github.solcott.activitytracker.location.ActivityRecorder
import io.github.solcott.activitytracker.location.FakeLocationTracker
import io.github.solcott.activitytracker.location.Gpx
import io.github.solcott.activitytracker.location.LocationSample
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.headersOf
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import kotlin.time.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.io.IOException
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * One served activity, for presenter tests of any screen that shows it: a mock AppView and PDS serving the activity, its likes, comments,
 * streams, full track and original file, and [repos] building the data layer over them. Detail's tests extend it with the page's presenter
 * (`ActivityDetailTestBase`); the route map's and the gallery's use it as is.
 */
open class ActivityTestBase {
    protected val alice = Did("did:plc:alice")
    /** The served activity's URI; a test of another kind of activity (another app's shared one) overrides it with a getter. */
    protected open val activityUri: String = "at://did:plc:bob/${Nsid.FEED_ACTIVITY}/3kbob1"
    protected val bob = """{"did":"did:plc:bob","handle":"bob.test","displayName":"Bob"}"""
    protected val carol = """{"did":"did:plc:carol","handle":"carol.test"}"""
    protected val staleAlice = """{"did":"did:plc:alice","handle":"alice.test"}"""
    protected var likesFromAppView = listOf(carol)

    /** Who reposted the post the AppView serves (feed/reposts), as `profileViewBasic` JSON. */
    protected var repostsFromAppView = listOf(carol)

    protected var streams: String? = null
    protected var visibility = "public"

    /** The full track in Alice's `self` space for the activity's rkey; null for none. */
    protected var track: List<LocationSample>? = null

    /** The activity's original file in Alice's `self` space, as (name as picked, bytes as picked); null for none. Stored gzipped. */
    protected var original: Pair<String, ByteArray>? = null

    /** `space.getBlob` requests for the original so far. */
    protected var originalReads = 0

    /** Holds `space.getBlob` requests for the original until completed, while set. */
    protected var originalGate: CompletableDeferred<Unit>? = null

    /** Alice's `actor.privacyZones` record as last saved, as JSON; null for none. */
    protected var privacyZones: String? = null

    /** The activity's athlete, as JSON: Bob's unless a test makes it Alice's own. */
    protected var author = bob

    /** Alice's `actor.groupPrefs` in her `self` space, as JSON; null for none. */
    protected var groupPrefs: String? = null

    /** The activity's `feed.segmentTrack` in Alice's `self` space, as JSON; null for none. A put replaces it. */
    protected var segmentTrack: String? = null

    /** The activity's sport token. */
    protected var sport = "run"

    /** More of the activity's record, as JSON members each followed by a comma (`"poolLength":2500,`). */
    protected var recordExtra = ""

    /** More of the activity's view, as JSON members each followed by a comma (`"labels":[…],`). */
    protected var viewExtra = ""

    /** The view's `viewer`, as JSON: what the viewer alone is served, such as the races their own activity finished. */
    protected var viewer = "{}"

    /** The post `getPost` serves (feed/post-page), as JSON; NotFound while null. */
    protected var postFromAppView: String? = null

    /** The quotes `getQuotes` lists (feed/quote-posts), as JSON post views, two to a page; NotFound while null. */
    protected var quotesFromAppView: List<String>? = null

    /** The comments the AppView lists, as JSON objects, oldest first. */
    protected var commentsFromAppView = emptyList<String>()

    /** `getComments` page requests, by cursor (null for the first page). */
    protected val pageRequests = mutableListOf<String?>()

    /** `getComments` requests for a thread's replies, as (root rkey, cursor). */
    protected val replyRequests = mutableListOf<Pair<String?, String?>>()

    /** What `getMentionSuggestions` answers instead of [mentionsFromAppView], while set. */
    protected var fakeMentions: FakeMentions? = null

    /** What `getMentionSuggestions` answers, as JSON; InternalServerError while null. */
    protected var mentionsFromAppView: String? = null

    /** What was typed after the @ in each `getMentionSuggestions` request, with its subject; null for nothing. */
    protected val mentionRequests = mutableListOf<Pair<String?, String?>>()

    /** `getComments` answers InternalServerError while set. */
    protected var failComments = false

    /** `getComments` for a thread's replies answers InternalServerError while set. */
    protected var failReplies = false

    /** Holds `getComments` requests for a thread's replies until completed, while set. */
    protected var repliesGate: CompletableDeferred<Unit>? = null

    /** Every request answers InternalServerError while set. */
    protected var offline = false

    /** Every request fails to connect while set, as with no network. */
    protected var unreachable = false

    /**
     * `getActivity` answers NotFound this many more times, as before the AppView has indexed the activity; meanwhile its streams aren't
     * served and its comments fail too.
     */
    protected var notIndexedFor = 0

    /** `getActivity` requests so far. */
    protected var activityRequests = 0

    /** Holds `getActivity` requests until completed, while set, so a test can watch a reload run. */
    protected var activityGate: CompletableDeferred<Unit>? = null

    /** `getLikes` answers InternalServerError while set. */
    protected var failLikes = false

    /** The `units` token on Alice's `actor.profile` record in her repo; null for no record. */
    protected var profileUnits: String? = null

    /** The `getActivitySegments` efforts the AppView answers with, as JSON; null to fail. */
    protected var segmentsFromAppView: String? = "[]"

    /** The AppView's `checkSegment` answer; null fails it. */
    protected var checkSegment: String? = """{"duplicates":[],"remaining":10}"""

    /** How many `checkSegment` calls were made; each waits on [checkGate] when set. */
    protected var checkRequests = 0
    protected var checkGate: CompletableDeferred<Unit>? = null

    /** The AppView's `checkDiveSite` answer; null fails it. */
    protected var checkDiveSite: String? = """{"duplicates":[],"remaining":10}"""

    /** How many `checkDiveSite` calls were made; each waits on [checkDiveSiteGate] when set. */
    protected var checkDiveSiteRequests = 0
    protected var checkDiveSiteGate: CompletableDeferred<Unit>? = null

    /** Reading Alice's privacy zones fails. */
    protected var failZones = false

    /** Fail reading the full track as a lost connection would, while set. */
    protected var trackUnreachable = false

    /** `getActivityStreams` requests so far. */
    protected var streamsRequests = 0

    /** Holds `getActivityStreams` requests until completed, while set. */
    protected var streamsGate: CompletableDeferred<Unit>? = null

    /**
     * `getActivityStreams` requests [streamsGate] held, counted apart from [streamsRequests]: the page reloads its charts on its own
     * schedule (an activity indexed late), so only reads made while an action is held say how many that action made.
     */
    protected val heldStreamsRequests = MutableStateFlow(0)

    /** Holds `getComments` pages (not lookups) until completed, while set. */
    protected var commentsGate: CompletableDeferred<Unit>? = null

    /** A comment's view as JSON; with [root], a reply in that comment's thread, to [parent]. */
    @Suppress("LongParameterList") // The view's fields.
    protected fun comment(
        author: String,
        did: String,
        rkey: String,
        hidden: Boolean = false,
        audience: String? = null,
        root: String? = null,
        parent: String? = root,
    ) =
        """{"uri":"at://$did/${Nsid.FEED_COMMENT}/$rkey","cid":"bafy$rkey","author":$author,"text":"Nice",""" +
            (if (hidden) """"hidden":true,""" else "") +
            audience?.let { """"audience":"$it",""" }.orEmpty() +
            root?.let { """"root":${strongRef(it)},"parent":${strongRef(requireNotNull(parent))},""" }.orEmpty() +
            """"createdAt":"2026-09-30T11:00:00Z"}"""

    /** The URI of [did]'s comment [rkey]. */
    protected fun commentUri(did: String, rkey: String) = "at://$did/${Nsid.FEED_COMMENT}/$rkey"

    private fun strongRef(uri: String) = """{"uri":"$uri","cid":"bafy${uri.substringAfterLast('/')}"}"""

    protected val activity
        get() =
            """{"uri":"$activityUri","cid":"bafy3kbob1","author":$author,"visibility":"$visibility",""" +
                """"record":{"sport":"$sport",$recordExtra"startedAt":"2026-09-30T10:00:00Z",""" +
                """"elapsedTime":1800,"createdAt":"2026-09-30T10:31:00Z"},""" +
                """"likeCount":${likesFromAppView.size},"commentCount":${commentsFromAppView.count { "\"hidden\"" !in it }},"indexedAt":"2026-09-30T10:31:01Z",$viewExtra"viewer":$viewer}"""

    protected val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                if (unreachable) throw IOException("Connection refused")
                if (offline) return@MockEngine respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                sharedTestRoute(request.url.encodedPath)?.let {
                    return@MockEngine it
                }
                when (request.url.encodedPath) {
                    "/xrpc/${Nsid.FEED_GET_ACTIVITY}" -> {
                        activityRequests++
                        activityGate?.await()
                        if (notIndexedFor > 0) {
                            notIndexedFor--
                            respond("""{"error":"NotFound","message":"Activity not found"}""", HttpStatusCode.BadRequest, json)
                        } else {
                            respond("""{"activity":$activity,"comments":[]}""", headers = json)
                        }
                    }

                    "/xrpc/${Nsid.FEED_GET_POST}" -> {
                        val post = postFromAppView
                        if (post == null) respond("""{"error":"NotFound","message":"Post not found"}""", HttpStatusCode.BadRequest, json)
                        else respond("""{"post":$post}""", headers = json)
                    }

                    "/xrpc/${Nsid.FEED_GET_QUOTES}" -> {
                        val quotes = quotesFromAppView
                        if (quotes == null) respond("""{"error":"NotFound","message":"Post not found"}""", HttpStatusCode.BadRequest, json)
                        else {
                            val from = request.url.parameters["cursor"]?.toInt() ?: 0
                            val page = quotes.drop(from).take(QUOTES_PAGE)
                            val next = (from + QUOTES_PAGE).takeIf { it < quotes.size }?.let { ""","cursor":"$it"""" }.orEmpty()
                            respond("""{"posts":[${page.joinToString(",")}]$next}""", headers = json)
                        }
                    }

                    "/xrpc/${Nsid.FEED_GET_COMMENTS}" -> {
                        if (notIndexedFor > 0) return@MockEngine respond("""{"error":"NotFound"}""", HttpStatusCode.BadRequest, json)
                        val params = request.url.parameters
                        val uris = params.getAll("uris")
                        val root = params["root"]
                        when {
                            root != null -> {
                                replyRequests += root.substringAfterLast('/') to params["cursor"]
                                repliesGate?.await()
                            }
                            uris == null -> {
                                pageRequests += params["cursor"]
                                commentsGate?.await()
                            }
                        }
                        if (failComments || (root != null && failReplies))
                            return@MockEngine respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        val all = commentsFromAppView.map { AtJson.decodeFromString(CommentView.serializer(), it) }
                        val page = fakeGetComments(AtUri(activityUri), all, uris, root, params["cursor"], params["limit"]?.toInt())
                        respond(AtJson.encodeToString(GetComments.Output.serializer(), page), headers = json)
                    }

                    "/xrpc/${Nsid.FEED_GET_MENTION_SUGGESTIONS}" -> {
                        mentionRequests += request.url.parameters["subject"] to request.url.parameters["q"]
                        (fakeMentions?.answer(request) ?: mentionsFromAppView)?.let { respond(it, headers = json) }
                            ?: respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    }

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY_STREAMS}" -> {
                        streamsRequests++
                        if (notIndexedFor > 0) return@MockEngine respond("""{"error":"NotFound"}""", HttpStatusCode.NotFound, json)
                        streamsGate?.let { gate ->
                            if (!gate.isCompleted) heldStreamsRequests.update { it + 1 }
                            gate.await()
                        }
                        streams?.let { respond(it, headers = json) }
                            ?: respond("""{"error":"NotFound","message":"none"}""", HttpStatusCode.NotFound, json)
                    }

                    "/xrpc/${Nsid.FEED_CHECK_SEGMENT}" -> {
                        checkRequests++
                        checkGate?.await()
                        checkSegment?.let { respond(it, headers = json) }
                            ?: respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    }

                    "/xrpc/${Nsid.FEED_CHECK_SITE}" -> {
                        checkDiveSiteRequests++
                        checkDiveSiteGate?.await()
                        checkDiveSite?.let { respond(it, headers = json) }
                            ?: respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    }

                    "/xrpc/${Nsid.FEED_GET_ACTIVITY_SEGMENTS}" -> {
                        segmentsFromAppView?.let { respond("""{"efforts":$it}""", headers = json) }
                            ?: respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                    }

                    "/xrpc/${Nsid.FEED_GET_REPOSTS}" ->
                        respond(
                            """{"uri":"${request.url.parameters["uri"]}","reposts":[${repostsFromAppView.joinToString(",")}]}""",
                            headers = json,
                        )

                    "/xrpc/${Nsid.FEED_GET_LIKES}" -> {
                        if (failLikes)
                            return@MockEngine respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                        respond("""{"uri":"$activityUri","likes":[${likesFromAppView.joinToString(",")}]}""", headers = json)
                    }

                    "/xrpc/com.atproto.repo.getRecord" -> {
                        val units = profileUnits
                        if (request.url.parameters["collection"] == Nsid.ACTOR_PROFILE && units != null) {
                            val uri = "at://${alice.value}/${Nsid.ACTOR_PROFILE}/self"
                            val value = """{"${'$'}type":"${Nsid.ACTOR_PROFILE}","units":"$units","createdAt":"2026-09-01T00:00:00Z"}"""
                            respond("""{"uri":"$uri","cid":"bafyprofile","value":$value}""", headers = json)
                        } else {
                            respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                        }
                    }

                    "/xrpc/com.atproto.space.getRecord" -> {
                        val notFound = respond("""{"error":"RecordNotFound"}""", HttpStatusCode.BadRequest, json)
                        when (request.url.parameters["collection"]) {
                            Nsid.FEED_ACTIVITY_TRACK ->
                                if (trackUnreachable) throw IOException("Connection refused")
                                else if (track == null) notFound
                                else {
                                    val blob =
                                        $$"""{"$type":"blob","ref":{"$link":"bafytrack"},"mimeType":"application/gpx+xml","size":10}"""
                                    val value = """{"activity":"$activityUri","createdAt":"2026-09-30T10:31:00Z","track":$blob}"""
                                    respond("""{"uri":"at://did:plc:alice/x/y","cid":"bafyrec","value":$value}""", headers = json)
                                }
                            Nsid.FEED_ACTIVITY_SOURCE ->
                                original?.let { (name, bytes) ->
                                    val blob = $$"""{"$type":"blob","ref":{"$link":"bafysource"},"mimeType":"application/gzip","size":10}"""
                                    val value =
                                        """{"activity":"$activityUri","format":"fit","fileName":"$name","size":${bytes.size},""" +
                                            """"compressed":true,"createdAt":"2026-09-30T10:31:00Z","file":$blob}"""
                                    respond("""{"uri":"at://did:plc:alice/x/y","cid":"bafyrec","value":$value}""", headers = json)
                                } ?: notFound
                            Nsid.ACTOR_GROUP_PREFS ->
                                groupPrefs?.let {
                                    respond("""{"uri":"at://did:plc:alice/x/self","cid":"bafyrec","value":$it}""", headers = json)
                                } ?: notFound
                            Nsid.FEED_SEGMENT_TRACK ->
                                segmentTrack?.let {
                                    respond("""{"uri":"at://did:plc:alice/x/y","cid":"bafyrec","value":$it}""", headers = json)
                                } ?: notFound
                            Nsid.ACTOR_PRIVACY_ZONES ->
                                if (failZones) respond("""{"error":"InternalServerError"}""", HttpStatusCode.InternalServerError, json)
                                else
                                    privacyZones?.let {
                                        respond("""{"uri":"at://did:plc:alice/x/self","cid":"bafyrec","value":$it}""", headers = json)
                                    } ?: notFound
                            else -> notFound
                        }
                    }

                    "/xrpc/com.atproto.space.getBlob" -> {
                        val source = original
                        if (request.url.parameters["cid"] == "bafysource" && source != null) {
                            originalReads++
                            originalGate?.await()
                            val gzipped = ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(source.second) } }
                            return@MockEngine respond(gzipped.toByteArray(), headers = headersOf("Content-Type", "application/gzip"))
                        }
                        track?.let { respond(Gpx.write("Run", "run", it), headers = headersOf("Content-Type", "application/gpx+xml")) }
                            ?: respond("""{"error":"BlobNotFound"}""", HttpStatusCode.BadRequest, json)
                    }

                    "/xrpc/com.atproto.space.createSpace" -> {
                        respond("""{"space":"at:space/did:plc:alice/${Nsid.SPACE_ATHLETE}/self"}""", headers = json)
                    }

                    "/xrpc/${Nsid.SPACE_NOTIFY_SPACE}" -> {
                        respond("{}", headers = json)
                    }

                    "/xrpc/com.atproto.space.putRecord" -> {
                        val input = AtJson.parseToJsonElement((request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString())
                        val record = input.jsonObject["record"]
                        when (input.jsonObject["collection"]?.jsonPrimitive?.content) {
                            Nsid.ACTOR_PRIVACY_ZONES -> privacyZones = record.toString()
                            Nsid.FEED_SEGMENT_TRACK -> segmentTrack = record.toString()
                            // Refused, as repo writes are, so they stay queued for a test to read: an outbox drain that sent one would
                            // delete it from under the test.
                            Nsid.FEED_COMMENT,
                            Nsid.FEED_LIKE,
                            Nsid.FEED_REPOST,
                            Nsid.FEED_POST,
                            Nsid.GRAPH_BLOCK,
                            Nsid.GRAPH_MUTE ->
                                return@MockEngine respond("""{"error":"Unavailable"}""", HttpStatusCode.ServiceUnavailable, json)
                        }
                        respond("""{"uri":"at://did:plc:alice/x/y","cid":"bafyrec"}""", headers = json)
                    }

                    "/xrpc/${Nsid.ACTOR_GET_PROFILE}" -> {
                        respond("""{"did":"did:plc:alice","handle":"alice.test","displayName":"Alice"}""", headers = json)
                    }

                    else -> {
                        respond("", HttpStatusCode.NotFound)
                    }
                }
            },
        ) {
            expectSuccess = false
        }

    protected val localLikes = LocalLikes()

    /** The labeler reports go to, so Report is offered. */
    protected val labeler = Did("did:plc:labeler")

    @Suppress("LongParameterList") // One per repository a detail test reaches for.
    protected class Repos(
        val db: AppDatabase,
        val feed: FeedRepository,
        val activities: ActivityRepository,
        val profiles: ProfileRepository,
        val manager: ActivityManager,
        val exporter: ActivityExporter,
        val units: UnitsRepository,
        val suggestions: CombineSuggestions,
        val blocks: BlockRepository,
        val reports: ReportRepository,
        val segments: SegmentRepository,
        val publisher: SegmentPublisher,
        val privacy: PrivacyZones,
        val groups: OwnGroups,
        val diveSites: SiteRepository,
        val sitePublisher: SitePublisher,
        val names: SegmentNames,
        val quotes: QuotePosts,
        /** The session the repositories write through, for a test that waits on its outbox's drain lock. */
        val clients: SessionClients,
        /** The athlete's choices to be shown on races' results (segments/race-boards). */
        val races: RaceOptInRepository,
        val auth: AuthRepository,
        /** The athlete's comment deletes, each held until a test ends it ([CommentDeletes.queueHeld]). */
        val commentDeletes: CommentDeletes,
    ) {
        /** The mentions of the texts the athlete writes about their own things. */
        val mentions: OwnTextMentions
            get() = OwnTextMentions(feed, units)
    }

    @Suppress("LongMethod") // Wires every store a test reaches for.
    protected suspend fun repos(scope: String = AppScopes.DEFAULT_SCOPE, units: UnitSystem = UnitSystem.Metric): Repos {
        val (db, sessions, clients) = signedInTestSession(http, did = alice, scope = scope, labelerDid = labeler)
        val feed = FeedRepository(db, clients, localLikes, Logger)
        lateinit var moves: ActivityMoves
        lateinit var profileSaves: ProfileSaves
        val outbox = OutboxProcessor(db, clients, Logger, operations = OutboxOperations.of { listOf(moves, profileSaves) })
        val writer = OutboxWriter(db, clients, Clock.System)
        val zones = ActivityZonesStore(db, writer, clients, Clock.System, Logger, ProfileTrainingVisibility(db, clients, Clock.System))
        val places = ActivityPlaces(clients, Clock.System, Logger)
        val streams = PdsActivityStreamsStore(writer, clients, Clock.System, zones)
        val tracks = PdsActivityTrackStore(db, writer, clients, Clock.System)
        val sources = PdsActivitySourceStore(db, writer, clients, Clock.System)
        moves = ActivityMoves(db, clients, places, zones, sources, tracks, feed.state, Clock.System, testFormy(db, clients))
        val devices = PdsActivityDevicesStore(db, writer, clients, Clock.System)
        val privacy = PrivacyZones(clients, Clock.System, Logger)
        val activities =
            ActivityRepository(
                db,
                clients,
                outbox,
                writer,
                streams,
                tracks,
                sources,
                devices,
                zones,
                places,
                privacy,
                RouteTrimmer(db, clients, writer, outbox, privacy, tracks, feed.state, Clock.System, Logger, testFormy(db, clients)),
                feed.state,
                localLikes,
                RecentActivityTypes(db, clients, feed),
                Clock.System,
                testSegments(db, clients, writer, outbox, privacy, tracks).tracks,
                testSegments(db, clients, writer, outbox, privacy, tracks).sweeper,
                testFormy(db, clients),
            )
        profileSaves = ProfileSaves(db, clients, Clock.System, zones, Logger)
        val profiles = ProfileRepository(clients, Clock.System, Logger, profileSaves)
        val segments = SegmentRepository(clients)
        val diveSites = SiteRepository(clients)
        return Repos(
            db,
            feed,
            activities,
            profiles,
            ActivityManager(
                db,
                clients,
                outbox,
                writer,
                streams,
                tracks,
                sources,
                devices,
                moves,
                places,
                feed.state,
                feed,
                privacy,
                Clock.System,
                activities,
                testSegments(db, clients, writer, outbox, privacy, tracks).tracks,
                testFormy(db, clients),
                BlueskyPostOperation(db, clients, Clock.System),
            ),
            ActivityExporter(db, clients, tracks, sources, feed),
            UnitsRepository(profiles, Logger, units),
            CombineSuggestions(db, clients, feed, tracks, Clock.System),
            BlockRepository(clients, writer, outbox, feed.state, Clock.System),
            ReportRepository(clients),
            segments,
            SegmentPublisher(clients, writer, outbox, segments, Clock.System),
            privacy,
            segmentsOf(clients).let { OwnGroups(it.groups, it.store) },
            diveSites,
            SitePublisher(clients, writer, outbox, diveSites, Clock.System),
            SegmentNames(clients, writer, outbox, Clock.System, feed.localPosts),
            QuotePosts(clients, writer, outbox, Clock.System, feed),
            clients,
            RaceOptInRepository(clients, writer, Clock.System),
            testAuthRepository(sessions, db, http),
            CommentDeletes(db, clients, writer, outbox, feed.state, Clock.System, Logger),
        )
    }
}

/** An [AuthRepository] over a test session's [sessions] and [db], for a presenter that offers signing in again. */
fun testAuthRepository(sessions: OAuthSessionManager, db: AppDatabase, http: HttpClient): AuthRepository =
    AuthRepository(
        sessions,
        db,
        http,
        ActivityRecorder(FakeLocationTracker(), Clock.System),
        KnownAccounts(db),
        testAccountCleanups(db, testImportSaves(db), testDataExports(db), testClubSessions(db)),
        Logger,
    )

/** How many quotes the fake `getQuotes` serves to a page. */
private const val QUOTES_PAGE = 2
