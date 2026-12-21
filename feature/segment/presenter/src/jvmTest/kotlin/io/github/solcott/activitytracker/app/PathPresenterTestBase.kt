package io.github.solcott.activitytracker.app

import co.touchlab.kermit.Logger
import com.slack.circuit.test.CircuitReceiveTurbine
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.segment.PathPresenter
import io.github.solcott.activitytracker.app.segment.PathScreen
import io.github.solcott.activitytracker.app.segment.PathState
import io.github.solcott.activitytracker.data.activity.OutboxProcessor
import io.github.solcott.activitytracker.data.activity.OutboxWriter
import io.github.solcott.activitytracker.data.amenities.AmenityRepository
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.feed.FeedRepository
import io.github.solcott.activitytracker.data.feedstate.LocalLikes
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.data.segments.TrailReports
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.GetPath
import io.github.solcott.activitytracker.lexicon.app.GetPathConditions
import io.github.solcott.activitytracker.lexicon.app.PathKind
import io.github.solcott.activitytracker.lexicon.app.PathView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentRecord
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.location.GeoPoint
import io.github.solcott.activitytracker.location.SegmentGeometry
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.util.concurrent.atomic.AtomicInteger
import kotlin.time.Clock
import kotlin.time.Instant

/** The Trail page's shared fixtures (segments/path-page): an answering AppView, its segments, and a presenter under test. */
open class PathPresenterTestBase {
    protected val carol = Did("did:plc:carol")
    protected val start = GeoPoint(44.4759, -73.2121)

    protected fun line(meters: Double, back: Boolean = false): String {
        val points = listOf(start, GeoPoint(start.lat + meters / 111_320.0, start.lng))
        return SegmentGeometry.encodePolyline(if (back) points.reversed() else points)
    }

    @Suppress("LongParameterList") // A segment's every field a test sets.
    protected fun segment(rkey: String, name: String, sport: String, meters: Double, back: Boolean = false, group: String? = null) =
        SegmentView(
            AtUri.of(carol, Nsid.FEED_SEGMENT, rkey),
            cid = Cid("bafy$rkey"),
            creator = ProfileViewBasic(did = carol, handle = Handle("carol.test")),
            record =
                SegmentRecord(
                    name,
                    sport = sport,
                    line = line(meters, back),
                    source = "osm",
                    license = "ODbL-1.0",
                    createdAt = Instant.parse("2026-10-01T00:00:00Z"),
                ),
            distanceMeters = meters.toLong(),
            group = group?.let { AtUri.of(carol, Nsid.FEED_SEGMENT, it) },
        )

    protected val wholeRide = segment("3kwr", "Ann's (northbound)", "ride", 5_000.0, group = "3kwr")
    protected val wholeRun = segment("3kwn", "Ann's (southbound)", "run", 5_000.0, back = true, group = "3kwr")
    protected val stretch = segment("3ks", "Ann's: Lot → Ridge", "run", 1_200.0)

    protected val anns =
        PathView(
            AtUri.of(Did("did:plc:importer"), Nsid.FEED_PATH, "anns"),
            cid = Cid("bafyanns"),
            kind = PathKind.TRAIL,
            name = "Ann's",
            lines = listOf(line(5_000.0)),
            lengthMeters = 5_000,
            source = "osm",
            license = "ODbL-1.0",
            sports = listOf("ride", "run"),
            groupCount = 2,
        )

    // Rush: two branches, each with its whole path, a span and its section trail; a span named after the family; a lone section row.
    protected val throughTheTrees = segment("ttt", "Rush › Through the Trees Trail", "ride", 4_000.0)
    protected val tttSpan = segment("tttspan", "Rush › Through the Trees Trail → Canyon Hollow", "ride", 3_000.0)
    protected val tttSection = segment("tttsec", "Rush - Through the Trees Trail", "ride", 1_000.0)
    protected val exitStageLeft = segment("esl", "Rush › Exit Stage Left", "ride", 3_500.0)
    protected val eslSection = segment("eslsec", "Rush - Exit Stage Left", "run", 900.0)
    protected val familySpan = segment("famspan", "Rush → Bonneville Shoreline", "ride", 2_000.0)
    protected val limelight = segment("lime", "Rush - Limelight", "ride", 800.0)
    protected val rushSections =
        listOf(
            GetPath.SectionView("Through the Trees Trail", segments = listOf(tttSection.uri, throughTheTrees.uri, tttSpan.uri)),
            GetPath.SectionView("Exit Stage Left", segments = listOf(exitStageLeft.uri, eslSection.uri)),
            GetPath.SectionView("Limelight", segments = listOf(limelight.uri)),
        )
    protected val rush =
        GetPath.Output(
            anns,
            segments = listOf(throughTheTrees, tttSpan, tttSection, exitStageLeft, eslSection, familySpan, limelight),
            sections = rushSections,
        )

    /** What the AppView answers. */
    protected var output = GetPath.Output(anns, segments = listOf(stretch, wholeRide, wholeRun))
    /** What `getPathConditions` answers (segments/trail-reports); null answers not found, which the page shows without. */
    protected var rollUp: GetPathConditions.Output? = null

    /** What the trail's amenities are (places/amenities). */
    protected val amenities = TestAmenities()

    /** How many times the page asked for the path. */
    protected val pathLoads = AtomicInteger()

    protected val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                when (request.url.encodedPath.removePrefix("/xrpc/")) {
                    "com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    Nsid.FEED_GET_PATH -> {
                        pathLoads.incrementAndGet()
                        respond(
                            AtJson.encodeToString(GetPath.Output.serializer(), output),
                            headers = json,
                        )
                    }
                    Nsid.FEED_GET_PATH_CONDITIONS ->
                        rollUp?.let { respond(AtJson.encodeToString(GetPathConditions.Output.serializer(), it), headers = json) }
                            ?: respond("", HttpStatusCode.NotFound)
                    Nsid.FEED_GET_PLACE_AMENITIES ->
                        amenities.placeBody()?.let { respond(it, headers = json) }
                            ?: respond("""{"error":"MethodNotImplemented"}""", HttpStatusCode.NotImplemented, json)
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    protected suspend fun test(screen: PathScreen, navigator: FakeNavigator, block: suspend CircuitReceiveTurbine<PathState>.() -> Unit) {
        val (db, _, clients) = signedInTestSession(http, did = Did("did:plc:alice"))
        val units = UnitsRepository(testProfiles(clients), Logger, UnitSystem.Metric)
        val feed = FeedRepository(db, clients, LocalLikes(), Logger)
        val reports =
            TrailReports(clients, OutboxWriter(db, clients, Clock.System), OutboxProcessor(db, clients, Logger), Clock.System, feed.state)
        presenterTestOf(
            {
                PathPresenter(
                    screen,
                    navigator,
                    SegmentRepository(clients),
                    units,
                    reports,
                    AmenityRepository(clients),
                    Clock.System,
                    TEST_SHARE_LINKS,
                )
            },
            block = block,
        )
    }
}
