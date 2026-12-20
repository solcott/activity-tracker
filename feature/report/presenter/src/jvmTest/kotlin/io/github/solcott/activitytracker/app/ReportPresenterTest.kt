package io.github.solcott.activitytracker.app

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.slack.circuit.subcircuit.test.SubCircuitReceiveTurbine
import com.slack.circuit.subcircuit.test.test
import io.github.solcott.activitytracker.app.report.ClubReportPlace
import io.github.solcott.activitytracker.app.report.ReportDestination
import io.github.solcott.activitytracker.app.report.ReportEvent
import io.github.solcott.activitytracker.app.report.ReportOuterEvent
import io.github.solcott.activitytracker.app.report.ReportPresenter
import io.github.solcott.activitytracker.app.report.ReportScreen
import io.github.solcott.activitytracker.app.report.ReportState
import io.github.solcott.activitytracker.data.clubs.testClubModerationRepository
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.moderation.ReportReason
import io.github.solcott.activitytracker.data.moderation.ReportRepository
import io.github.solcott.activitytracker.data.moderation.ReportTarget
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.atgrp.ALL
import io.github.solcott.activitytracker.lexicon.atgrp.ModReasonType
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The report sheet (`moderation/reports`): reason, note, send once, thanks, the block offer, and a failure that keeps the input. */
class ReportPresenterTest {
    private val bob = Did("did:plc:bob")
    private val comment = ReportTarget.Comment(AtUri.of(bob, Nsid.FEED_COMMENT, "3c"), Cid("bafycomx"), bob)

    private val sent = mutableListOf<String>()

    /** Reports sent to the club's host (clubs/club-moderation), as the `org.atgrp.mod.submitReport` body, and the host each went to. */
    private val clubSent = mutableListOf<Pair<String, String>>()
    private val lonePeak = Did("did:plc:lonepeak")
    private val clubSubject = "at:space/${lonePeak.value}/${Nsid.SPACE_CLUB_DISCUSSION}/self/${bob.value}/${Nsid.FEED_COMMENT}/3c"
    private var gate = CompletableDeferred(Unit)
    private var fail = false

    private val http =
        HttpClient(
            MockEngine { request ->
                when {
                    // The club's DID document names its host, which says who it is and takes reports with service auth.
                    request.url.host == "plc.test" ->
                        return@MockEngine respond(
                            """{"id":"${lonePeak.value}","service":[{"id":"#atproto_pds","type":"AtprotoPersonalDataServer",""" +
                                """"serviceEndpoint":"http://host.test"}]}""",
                            headers = json,
                        )
                    request.url.encodedPath == "/xrpc/com.atproto.server.getServiceAuth" ->
                        return@MockEngine respond("""{"token":"service-jwt"}""", headers = json)
                    request.url.host == "host.test" && request.url.encodedPath.endsWith("describeServer") ->
                        return@MockEngine respond("""{"did":"did:web:host.test","availableUserDomains":[]}""", headers = json)
                    request.url.encodedPath == "/xrpc/${Nsid.ATGRP_MOD_SUBMIT_REPORT}" -> {
                        clubSent += request.url.host to (request.body as OutgoingContent.ByteArrayContent).bytes().decodeToString()
                        gate.await()
                        return@MockEngine respond("""{"eventId":"7","createdAt":"2026-12-02T10:00:00Z"}""", headers = json)
                    }
                }
                if (request.url.encodedPath != "/xrpc/com.atproto.moderation.createReport") {
                    return@MockEngine respond("", HttpStatusCode.NotFound)
                }
                sent += (request.body as TextContent).text
                gate.await()
                if (fail) {
                    respond("""{"error":"UpstreamFailure"}""", HttpStatusCode.BadGateway, json)
                } else {
                    respond(
                        """{"id":1,"reasonType":"x","reportedBy":"did:plc:alice","createdAt":"2026-10-20T10:00:00Z",
                          "subject":{"${'$'}type":"com.atproto.admin.defs#repoRef","did":"$bob"}}""",
                        headers = json,
                    )
                }
            },
        ) {
            expectSuccess = false
        }

    private suspend fun presenter(offerBlock: Boolean = true, club: ClubReportPlace? = null): ReportPresenter {
        val session = signedInTestSession(http, labelerDid = Did("did:plc:labeler"))
        return ReportPresenter(
            ReportScreen(comment, "Bob", offerBlock, club),
            ReportRepository(session.clients),
            testClubModerationRepository(session, http),
        )
    }

    private val inClub
        get() = ClubReportPlace(lonePeak, "Lone Peak Riders", clubSubject, "bafycomx")

    private suspend fun SubCircuitReceiveTurbine<ReportOuterEvent, ReportState>.send(state: ReportState, event: ReportEvent): ReportState {
        state.eventSink(event)
        return awaitItem()
    }

    @Test
    fun harassmentSendsOnceForADoubleTapThenThanksAndOffersBlock() = runTest {
        gate = CompletableDeferred()
        presenter().test {
            var state = awaitItem()
            assertFalse(state.canSend, "no reason yet")
            state = send(state, ReportEvent.PickReason(ReportReason.HARASSMENT))
            assertTrue(state.canSend)
            state.eventSink(ReportEvent.Send)
            state.eventSink(ReportEvent.Send)
            state = awaitItem()
            assertTrue(state.sending)
            gate.complete(Unit)
            while (!state.sent) state = awaitItem()
            assertEquals(1, sent.size)
            assertTrue(sent.single().contains("com.atproto.moderation.defs#reasonRude"))
            assertTrue(state.offerBlock)
            state.eventSink(ReportEvent.Block)
            assertEquals(ReportOuterEvent.Block(bob), outerEvents.awaitEvent())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun otherWithoutANoteCantBeSent() = runTest {
        presenter().test {
            var state = send(awaitItem(), ReportEvent.PickReason(ReportReason.OTHER))
            assertFalse(state.canSend)
            state.eventSink(ReportEvent.Send)
            // The note is the state's own TextFieldState, read live: no new state for typing.
            state.note.setTextAndPlaceCursorAtEnd("Stolen route")
            assertTrue(sent.isEmpty())
            assertTrue(state.canSend)
            // Typing publishes a new state, which a native sheet's Send follows.
            assertTrue(awaitItem().noteWritten)
            state.eventSink(ReportEvent.Send)
            while (!state.sent) state = awaitItem()
            assertTrue(sent.single().contains("Stolen route"))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailureKeepsTheReasonAndNote() = runTest {
        fail = true
        presenter().test {
            var state = send(awaitItem(), ReportEvent.PickReason(ReportReason.SPAM))
            state.note.setTextAndPlaceCursorAtEnd("ads")
            state.eventSink(ReportEvent.Send)
            while (state.error == null) state = awaitItem()
            assertEquals(UiError.Kind.SendReport, state.error?.kind)
            assertFalse(state.sent)
            assertEquals(ReportReason.SPAM, state.reason)
            assertEquals("ads", state.note.text.toString())
            outerEvents.assertNoEvents()
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun noBlockOfferWhenAlreadyBlocking() = runTest {
        presenter(offerBlock = false).test {
            var state = send(awaitItem(), ReportEvent.PickReason(ReportReason.SPAM))
            state.eventSink(ReportEvent.Send)
            while (!state.sent) state = awaitItem()
            assertFalse(state.offerBlock)
            state.eventSink(ReportEvent.Block)
            state.eventSink(ReportEvent.Close)
            assertEquals(ReportOuterEvent.Closed, outerEvents.awaitEvent())
            assertNull(state.error)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun insideAClubTheReportGoesToItsModeratorsWithTheChosenReason() = runTest {
        presenter(club = inClub).test {
            var state = awaitItem()
            assertEquals(ReportDestination.Club, state.destination)
            assertEquals("Lone Peak Riders", state.clubName)
            while (state.clubReasons != ModReasonType.ALL) state = awaitItem()
            assertFalse(state.canSend, "no reason yet")
            state = send(state, ReportEvent.PickClubReason(ModReasonType.RUDE))
            assertTrue(state.canSend)
            state.note.setTextAndPlaceCursorAtEnd("Told someone to ride slower")
            state.eventSink(ReportEvent.Send)
            while (!state.sent) state = awaitItem()
            val (host, body) = clubSent.single()
            assertEquals("host.test", host, "the club's own host")
            val input = AtJson.parseToJsonElement(body).jsonObject
            assertEquals(lonePeak.value, input.getValue("group").jsonPrimitive.content)
            assertEquals(clubSubject, input.getValue("subject").jsonPrimitive.content)
            assertEquals(ModReasonType.RUDE, input.getValue("reasonType").jsonPrimitive.content)
            assertEquals("bafycomx", input.getValue("cid").jsonPrimitive.content)
            assertEquals("Told someone to ride slower", input.getValue("reason").jsonPrimitive.content)
            assertTrue(sent.isEmpty(), "nothing to the app's moderators")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun choosingTheAppInsideAClubSendsTheAppReportAsBefore() = runTest {
        presenter(club = inClub).test {
            var state = send(awaitItem(), ReportEvent.PickDestination(ReportDestination.App))
            while (state.destination != ReportDestination.App) state = awaitItem()
            state = send(state, ReportEvent.PickReason(ReportReason.SPAM))
            state.eventSink(ReportEvent.Send)
            while (!state.sent) state = awaitItem()
            assertTrue(sent.single().contains("com.atproto.moderation.defs#reasonSpam"))
            assertTrue(clubSent.isEmpty(), "nothing to the club")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aClubReportOfOtherWaitsForANoteAndOutsideAClubThereIsNoChoice() = runTest {
        presenter(club = inClub).test {
            var state = send(awaitItem(), ReportEvent.PickClubReason(ModReasonType.OTHER))
            while (state.clubReason != ModReasonType.OTHER) state = awaitItem()
            assertTrue(state.noteRequired)
            assertFalse(state.canSend)
            state.eventSink(ReportEvent.Send)
            testScheduler.runCurrent()
            assertTrue(clubSent.isEmpty())
            cancelAndIgnoreRemainingEvents()
        }
        presenter().test {
            val state = awaitItem()
            assertNull(state.destination)
            state.eventSink(ReportEvent.PickDestination(ReportDestination.Club))
            state.eventSink(ReportEvent.PickClubReason(ModReasonType.SPAM))
            testScheduler.runCurrent()
            assertNull(expectMostRecentItemOrNull()?.destination)
            cancelAndIgnoreRemainingEvents()
        }
    }

    private fun SubCircuitReceiveTurbine<ReportOuterEvent, ReportState>.expectMostRecentItemOrNull(): ReportState? = runCatching {
        expectMostRecentItem()
    }
        .getOrNull()

    private companion object {
        val json = headersOf("Content-Type", "application/json")
    }
}
