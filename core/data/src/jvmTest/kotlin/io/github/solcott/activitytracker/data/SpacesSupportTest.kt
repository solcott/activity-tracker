package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.atproto.xrpc.XrpcClient
import io.github.solcott.activitytracker.atproto.xrpc.XrpcException
import io.github.solcott.activitytracker.data.activity.ActivityDraft
import io.github.solcott.activitytracker.data.di.SpacesSupport
import io.github.solcott.activitytracker.data.di.SpacesUnsupportedException
import io.github.solcott.activitytracker.data.di.probeSpacesSupport
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.Sport
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.lexicon.atproto.Space
import io.github.solcott.activitytracker.lexicon.atproto.SpaceErrors
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest

/**
 * Spaces are used only where the athlete's PDS serves them (spaces/client-protocol): the session probes once at its start, a PDS without
 * them gets its own refusal, and a probe that can't tell leaves the scope to decide.
 */
class SpacesSupportTest {
    private val pds = FakeAthletePds()

    private fun run(visibility: String) =
        ActivityDraft(
            type = ActivityType(Sport.RUN),
            title = "Run",
            description = null,
            startedAt = Instant.parse("2026-10-14T06:12:00Z"),
            elapsed = 30.minutes,
            visibility = visibility,
        )

    @Test
    fun aSupportedPdsUsesSpaces() = runTest {
        val s = pds.session()
        s.clients.resolveSpacesSupport()

        assertEquals(SpacesSupport.Supported, s.clients.spacesSupport.value)
        assertTrue(s.clients.canUseSpaces)
        s.activities.publish(run(Visibility.FOLLOWERS))
        s.activities.sync()
        assertEquals(
            setOf(Visibility.FOLLOWERS),
            pds.stored.filterValues { r -> r.keys.any { it.startsWith(Nsid.FEED_ACTIVITY + "/") } }.keys,
        )
    }

    @Test
    fun aPdsWithoutSpacesRefusesNonPublicSavesUpFront() = runTest {
        pds.spacesSupported = false
        val s = pds.session()
        s.clients.resolveSpacesSupport()

        assertEquals(SpacesSupport.Unsupported, s.clients.spacesSupport.value)
        assertFalse(s.clients.canUseSpaces, "the scope is granted, but the PDS can't host spaces")
        assertFalse(s.clients.canWriteToSpaces(Nsid.FEED_ACTIVITY))
        assertFailsWith<SpacesUnsupportedException> { s.activities.publish(run(Visibility.FOLLOWERS)) }
        s.activities.sync()
        assertEquals(emptyList(), pds.writes, "nothing written")
        assertEquals(0, s.db.outbox().pending(pds.did.value).size, "nor queued")

        // Public features work as before.
        s.activities.publish(run(Visibility.PUBLIC))
        s.activities.sync()
        assertTrue(pds.writes.any { it.startsWith("put ${pds.repo} ${Nsid.FEED_ACTIVITY}/") }, pds.writes.toString())
    }

    /** What each host answers the probe, as measured against `@atproto/pds` 0.6.0, 0.5.69, and `bsky.social`'s entryway. */
    @Test
    fun theProbeReadsEachAnswer() = runTest {
        fun answer(status: HttpStatusCode, body: String) =
            XrpcClient(HttpClient(MockEngine { respond(body, status, jsonHeaders) }), "https://pds.test")
        val cases =
            listOf(
                answer(
                    HttpStatusCode.BadRequest,
                    """{"error":"InvalidRequest","message":"${Space.GetSpace.INVALID_PARAMS}: Missing required key"}""",
                ) to SpacesSupport.Supported,
                answer(HttpStatusCode.NotImplemented, """{"error":"MethodNotImplemented"}""") to SpacesSupport.Unsupported,
                answer(
                    HttpStatusCode.BadRequest,
                    """{"error":"InvalidRequest","message":"No service configured for com.atproto.space.getSpace"}""",
                ) to SpacesSupport.Unsupported,
                answer(HttpStatusCode.NotFound, """{"error":"NotFound"}""") to SpacesSupport.Unsupported,
                answer(HttpStatusCode.NotFound, "") to SpacesSupport.Unknown,
                answer(HttpStatusCode.Unauthorized, """{"error":"AuthMissing","message":"Authentication Required"}""") to
                    SpacesSupport.Unknown,
                answer(HttpStatusCode.Forbidden, """{"error":"ScopeMissingError"}""") to SpacesSupport.Unknown,
                answer(HttpStatusCode.BadGateway, """{"error":"UpstreamFailure"}""") to SpacesSupport.Unknown,
            )
        for ((client, expected) in cases) assertEquals(expected, client.probeSpacesSupport())
    }

    @Test
    fun aFailedLookupLeavesTheScopeToDecide() = runTest {
        pds.spacesProbeFailing = true
        val failing = pds.session()
        failing.clients.resolveSpacesSupport()
        assertEquals(SpacesSupport.Unknown, failing.clients.spacesSupport.value)
        assertTrue(failing.clients.canUseSpaces)

        pds.spacesProbeFailing = false
        pds.spacesProbeUnreachable = true
        val unreachable = pds.session()
        unreachable.clients.resolveSpacesSupport()
        assertEquals(SpacesSupport.Unknown, unreachable.clients.spacesSupport.value)
        assertTrue(unreachable.clients.canWriteToSpaces(Nsid.FEED_ACTIVITY))
    }

    @Test
    fun aMissingScopeOnASupportedPdsStillAsksToSignInAgain() = runTest {
        val s = pds.session(scope = "atproto transition:generic")
        s.clients.resolveSpacesSupport()

        assertEquals(SpacesSupport.Supported, s.clients.spacesSupport.value)
        val refused = assertFailsWith<XrpcException> { s.activities.publish(run(Visibility.FOLLOWERS)) }
        assertEquals(SpaceErrors.SCOPE_MISSING, refused.error)
        assertEquals(emptyList(), pds.writes)
    }
}

private val jsonHeaders = headersOf("Content-Type", "application/json")
