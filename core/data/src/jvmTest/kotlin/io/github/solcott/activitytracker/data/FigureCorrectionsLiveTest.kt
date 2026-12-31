package io.github.solcott.activitytracker.data

import co.touchlab.kermit.Logger
import io.github.solcott.activitytracker.atproto.AtprotoConfig
import io.github.solcott.activitytracker.atproto.OAuthClientConfig
import io.github.solcott.activitytracker.atproto.identity.IdentityResolver
import io.github.solcott.activitytracker.atproto.oauth.OAuthClient
import io.github.solcott.activitytracker.atproto.oauth.OAuthSessionManager
import io.github.solcott.activitytracker.atproto.xrpc.createHttpClient
import io.github.solcott.activitytracker.data.activity.ActivityChanges
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.activity.ActivityMatcher
import io.github.solcott.activitytracker.data.activity.FigureEdit
import io.github.solcott.activitytracker.data.activity.FiguresChange
import io.github.solcott.activitytracker.data.activity.MatchSpan
import io.github.solcott.activitytracker.data.activity.OutboxPacing
import io.github.solcott.activitytracker.data.activity.OwnActivity
import io.github.solcott.activitytracker.data.activity.RecordingCharts
import io.github.solcott.activitytracker.data.activity.VisibilityChoice
import io.github.solcott.activitytracker.data.activity.trim.KeptSpan
import io.github.solcott.activitytracker.data.auth.AccountMarks
import io.github.solcott.activitytracker.data.auth.InMemorySecretCipher
import io.github.solcott.activitytracker.data.auth.RoomOAuthStore
import io.github.solcott.activitytracker.data.clubs.ClubDiscussionsLiveTest
import io.github.solcott.activitytracker.data.db.inMemoryDatabase
import io.github.solcott.activitytracker.data.di.SessionClients
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.ActivityStreamData
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.ActivityView
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import io.github.solcott.activitytracker.lexicon.app.GetActivity
import io.github.solcott.activitytracker.lexicon.app.GetActivityStreams
import io.github.solcott.activitytracker.lexicon.app.Lap
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.TypedFigure
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.app.effectiveRecord
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Typed figures against the local stack (feed/figure-corrections, tasks 8.2 and 8.3), each step read back from the AppView as the athlete
 * and as a stranger: a treadmill run corrected with calories at Only me, trimmed, matched against its file again and restored; then a run
 * combined with a second recording and corrected. Skipped unless `CORRECTIONS_LIVE` names the athlete and `CORRECTIONS_LIVE_STRANGER` who
 * looks on, with `TEST_ACCOUNT_PASSWORD` from `docker/.env.example`:
 * ```
 * CORRECTIONS_LIVE=alice CORRECTIONS_LIVE_STRANGER=bob TEST_ACCOUNT_PASSWORD=… \
 *   ./gradlew :core-data:jvmTest --tests "*.FigureCorrectionsLiveTest"
 * ```
 */
class FigureCorrectionsLiveTest {
    private val time = (0..2400 step 10).toList()

    /** 8 km on a treadmill in 40:00, in four laps. */
    private val charts =
        ActivityStreamData(
            time = time,
            distance = time.map { it * 1000 / 3 },
            speed = time.map { 3333 },
            laps = (0..3).map { Lap(start = it * 600, elapsed = 600, distance = 2000, avgSpeed = 3333) },
        )

    private fun run(daysAgo: Int, streams: ActivityStreamData = charts, title: String = "Treadmill") =
        ActivityDraft(
            type = ActivityType(Sport.RUN),
            title = title,
            description = null,
            startedAt = Clock.System.now() - (daysAgo * 1440 + 90).minutes,
            elapsed = 40.minutes,
            distanceMeters = 8_000.0,
            movingSeconds = 2400,
            streams = streams,
        )

    private val caloriesOnlyMe = VisibilityChoice(Visibility.PUBLIC, mapOf(DetailCategory.CALORIES to Visibility.SELF))

    @Test
    fun aCorrectedRunIsServedAsEachViewerMaySeeIt() = live { athlete, stranger ->
        val draft = run(daysAgo = 1)
        val uri = athlete.session.activities.publish(draft.withVisibility(VisibilityChoice.PUBLIC))
        athlete.session.outbox.drain()
        val recorded = athlete.served(uri) { it.record.distance == 8_000L }

        val change = FiguresChange(distance = FigureEdit(8_400), calories = FigureEdit(480))
        athlete.change(recorded, change, caloriesOnlyMe)
        val own = athlete.served(uri) { it.record.distance == 8_400L && it.effectiveRecord().calories == 480 }
        assertEquals(setOf(TypedFigure.DISTANCE, TypedFigure.CALORIES), own.effectiveRecord().typedFigures?.toSet())
        assertEquals(8_000L, own.record.recordedDistance)

        val seen = stranger.served(uri) { it.record.distance == 8_400L }
        assertEquals(listOf(TypedFigure.DISTANCE), seen.effectiveRecord().typedFigures, "the distance's mark, and no other")
        assertEquals(8_000L, seen.record.recordedDistance)
        assertNull(seen.effectiveRecord().calories)
        val answer = AtJson.encodeToString(ActivityView.serializer(), seen)
        assertTrue("calories" !in answer, "nothing about calories: $answer")
        for (viewer in listOf(athlete, stranger)) viewer.addsUp(uri, 8_400)

        // The same file again is still a copy of it.
        val file =
            MatchSpan(startedAt = draft.startedAt, elapsed = draft.elapsed, zoneless = false, sport = Sport.RUN, distanceMeters = 8_000.0)
        val match = ActivityMatcher.matchSpans(listOf(file), listOf(OwnActivity(uri, own.cid, own.effectiveRecord()))).single()
        assertEquals(true, match?.exactCopy, "$match")

        val source = athlete.session.manager.loadForTrim(own)
        athlete.session.manager.trim(source, KeptSpan(0, 1800))
        athlete.session.outbox.drain()
        val trimmed = athlete.served(uri) { it.record.elapsedTime == 1800L }
        assertEquals(6_300L to 6_000L, trimmed.record.distance to trimmed.record.recordedDistance)
        assertTrue(TypedFigure.DISTANCE in trimmed.record.typedFigures.orEmpty())
        stranger.served(uri) { it.record.elapsedTime == 1800L }
        stranger.addsUp(uri, 6_300)

        athlete.change(trimmed, FiguresChange(distance = FigureEdit(6_000)), caloriesOnlyMe)
        val restored = stranger.served(uri) { it.record.distance == 6_000L }
        assertNull(restored.record.recordedDistance)
        assertNull(restored.record.typedFigures)
        stranger.addsUp(uri, 6_000)
        athlete.delete(athlete.served(uri) { it.record.distance == 6_000L })
    }

    @Test
    fun correctingAMemberChangesItsCombinedActivity() = live { athlete, stranger ->
        val s = athlete.session
        val belt = s.activities.publish(run(daysAgo = 3).withVisibility(VisibilityChoice.PUBLIC))
        val heart = ActivityStreamData(time = time, heartRate = time.map { 150 })
        val watch =
            s.activities.publish(run(daysAgo = 3, heart, "Watch").copy(distanceMeters = null).withVisibility(VisibilityChoice.PUBLIC))
        s.outbox.drain()
        val both = s.manager.combine(athlete.served(belt) { true }, athlete.served(watch) { true })
        s.outbox.drain()
        athlete.served(both) { it.record.distance == 8_000L }

        val member = athlete.served(belt) { it.combinedInto == both }
        // The watch recorded a heart rate, so the one typed into the other recording gives way to it.
        athlete.change(member, FiguresChange(distance = FigureEdit(8_400), avgHeartRate = FigureEdit(120)), VisibilityChoice.PUBLIC)
        val corrected = athlete.served(belt) { it.record.distance == 8_400L }
        assertEquals(120, corrected.effectiveRecord().avgHeartRate)
        val combined = stranger.served(both) { it.record.distance == 8_400L }
        assertEquals(150, combined.effectiveRecord().avgHeartRate, "a recorded figure wins over an added one")
        assertNotEquals(true, combined.effectiveRecord().typedFigures?.contains(TypedFigure.AVG_HEART_RATE))
        stranger.addsUp(both, 8_400)
        athlete.delete(athlete.served(both) { it.record.distance == 8_400L })
    }

    private fun live(block: suspend (Viewer, Viewer) -> Unit) {
        val name = System.getenv("CORRECTIONS_LIVE") ?: return
        val stranger = checkNotNull(System.getenv("CORRECTIONS_LIVE_STRANGER")) { "CORRECTIONS_LIVE_STRANGER names who looks on" }
        runBlocking { withTimeout(8.minutes) { block(signIn(name), signIn(stranger)) } }
    }

    private suspend fun signIn(name: String): Viewer {
        val password = checkNotNull(System.getenv("TEST_ACCOUNT_PASSWORD")) { "TEST_ACCOUNT_PASSWORD signs the accounts in" }
        val appViewUrl = System.getenv("CORRECTIONS_LIVE_APPVIEW") ?: "http://localhost:8081"
        val http = createHttpClient()
        val document = AtJson.parseToJsonElement(http.get("$appViewUrl/.well-known/did.json").bodyAsText())
        val appViewDid = document.jsonObject.getValue("id").jsonPrimitive.content
        val config = AtprotoConfig(PLC, PDS, appViewUrl, appViewDid, OAuthClientConfig.appLoopback(REDIRECT))
        val identity = IdentityResolver(http, config)
        val oauth = OAuthClient(http, identity, config.oauth)
        val request = oauth.startAuthorization("$name.test")
        val answer = ClubDiscussionsLiveTest.BrowserSignIn("$name.test", password).authorize(request.authorizeUrl)
        val session = oauth.completeAuthorization(request.pending, answer)
        val db = inMemoryDatabase()
        val store = RoomOAuthStore(db, Clock.System, InMemorySecretCipher(), Logger)
        store.saveSession(session)
        val manager = OAuthSessionManager(oauth, store).apply { restore() }
        val clients = SessionClients(session, http, manager, config, identity, Clock.System, OutboxPacing(), AccountMarks(db))
        return Viewer(clients, FakeAthletePds.athleteSession(db, clients))
    }

    private class Viewer(private val clients: SessionClients, val session: FakeAthletePds.Session) {
        /** [uri] as the AppView serves it to this viewer, once it's caught up with [ready]. */
        suspend fun served(uri: AtUri, ready: (ActivityView) -> Boolean): ActivityView {
            var last: Result<ActivityView>
            do {
                last = runCatching { clients.appView.query(GetActivity.method, GetActivity.Params(uri)).activity }
                last.getOrNull()?.takeIf(ready)?.let {
                    return it
                }
                println("${clients.did}: waiting for $uri, now ${last.map { it.effectiveRecord().run { listOf(distance, calories) } }}")
                delay(2.seconds)
            } while (true)
        }

        suspend fun change(view: ActivityView, figures: FiguresChange, choice: VisibilityChoice) {
            val streams = clients.appView.query(GetActivityStreams.method, GetActivityStreams.Params(view.uri))
            val rebuild = session.manager.readForRebuild(view)
            session.manager.setVisibility(
                view,
                choice,
                ActivityChanges(figures = figures, rebuild = rebuild, recording = RecordingCharts(streams)),
            )
            assertEquals(0, session.outbox.drain())
        }

        suspend fun delete(view: ActivityView) {
            session.manager.delete(view, withRecordings = true)
            session.outbox.drain()
        }

        /** What this viewer is served of [uri]'s charts comes to [meters], within the centimeters rounding leaves, and so do its laps. */
        suspend fun addsUp(uri: AtUri, meters: Long) {
            val data = clients.appView.query(GetActivityStreams.method, GetActivityStreams.Params(uri)).data
            assertEquals(meters * 100.0, data.distance?.last()?.toDouble() ?: 0.0, 100.0)
            data.laps?.let { laps -> assertEquals(meters.toDouble(), laps.sumOf { it.distance ?: 0 }.toDouble(), laps.size / 2.0) }
        }
    }

    private companion object {
        const val PDS = "http://localhost:2583"
        const val PLC = "http://localhost:2582"
        const val REDIRECT = "http://127.0.0.1:8766/callback"
    }
}
