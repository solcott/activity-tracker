package io.github.solcott.activitytracker.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withCompositionLocals
import app.cash.turbine.Event
import com.slack.circuit.retained.LocalRetainedStateRegistry
import com.slack.circuit.retained.RetainedStateRegistry
import com.slack.circuit.test.FakeNavigator
import io.github.solcott.activitytracker.app.boards.RankBoardTexts
import io.github.solcott.activitytracker.app.detail.ActivityDetailScreen
import io.github.solcott.activitytracker.app.segment.BoardFilterEvent
import io.github.solcott.activitytracker.app.segment.SegmentBoardTexts
import io.github.solcott.activitytracker.app.segment.SegmentLeaderboardEvent
import io.github.solcott.activitytracker.app.segment.SegmentLeaderboardPresenter
import io.github.solcott.activitytracker.app.segment.SegmentLeaderboardScreen
import io.github.solcott.activitytracker.app.segment.SegmentLeaderboardState
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.data.di.signedInTestSession
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.BoardPeriod
import io.github.solcott.activitytracker.lexicon.app.LeaderboardAgeGroup
import io.github.solcott.activitytracker.lexicon.app.LeaderboardGender
import io.github.solcott.activitytracker.lexicon.app.LeaderboardPeriod
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.uistate.LoadStatus
import io.github.solcott.uistate.hasAnswer
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.runTest

/** The leaderboard screen (segments/segment-leaderboards): filters, paging, the viewer's own place and errors. */
class SegmentLeaderboardPresenterTest {
    private val alice = Did("did:plc:alice")
    private val uri = "at://did:plc:carol/${Nsid.FEED_SEGMENT}/3kshill"
    private val screen = SegmentLeaderboardScreen(uri, "Hill")
    /** The types every answer lists, busiest first. */
    private var listed = """"ride","eBike""""
    private var failing = false
    /** Fail every page after the first, while set. */
    private var failingMore = false
    /** Holds the this-year board's answer until completed, while set. */
    private var yearGate: CompletableDeferred<Unit>? = null
    /** Whether the segment has been on a granted race's course (segments/segment-leaderboards): Bob's lead is a race effort. */
    private var raced = false

    /** Each request's query parameters, in order. */
    private val requests = mutableListOf<Map<String, String>>()

    private fun entry(rank: Int, athlete: String, elapsed: Int) =
        """{"rank":$rank,"athlete":{"did":"did:plc:$athlete","handle":"$athlete.test"},"effort":{""" +
            """"segment":{"uri":"$uri","name":"Hill","sport":"ride","distanceMeters":1000},""" +
            """"activity":"at://did:plc:$athlete/${Nsid.FEED_ACTIVITY}/3ka","startOffset":20,"elapsed":$elapsed,"startedOn":"2026-10-06"}}"""

    private val http =
        HttpClient(
            MockEngine { request ->
                val json = headersOf("Content-Type", "application/json")
                when (request.url.encodedPath) {
                    "/xrpc/com.atproto.server.getServiceAuth" -> respond("""{"token":"service-jwt"}""", headers = json)
                    "/xrpc/${Nsid.FEED_GET_SEGMENT}" ->
                        respond(
                            """{"segment":{"uri":"$uri","cid":"bafyhill","creator":{"did":"did:plc:carol","handle":"carol.test"},""" +
                                """"record":{"name":"Hill","sport":"ride","line":"_p~iF","source":"athlete","license":"CC0-1.0",""" +
                                """"createdAt":"2026-10-01T00:00:00Z"},"name":"Big Hill","distanceMeters":1000}}""",
                            headers = json,
                        )
                    "/xrpc/${Nsid.FEED_GET_SEGMENT_LEADERBOARD}" -> {
                        val params = request.url.parameters.entries().associate { it.key to it.value.single() }
                        requests += params
                        val board = params["board"] ?: "ride"
                        val meta = """"board":"$board","boards":[$listed]""" + if (raced) ""","raced":true""" else ""
                        when {
                            raced && params["raceEfforts"] == "hidden" ->
                                respond("""{"entries":[${entry(1, "carol", 210)},${entry(2, "bob", 230)}],$meta}""", headers = json)
                            raced ->
                                respond(
                                    """{"entries":[${entry(1, "bob", 200).dropLast(1)},"race":true},${entry(2, "carol", 210)}],$meta}""",
                                    headers = json,
                                )
                            failing -> respond("""{"error":"InternalError"}""", HttpStatusCode.InternalServerError, json)
                            params["period"] == LeaderboardPeriod.THIS_YEAR -> {
                                yearGate?.await()
                                respond("""{"entries":[${entry(1, "erin", 190)}],$meta}""", headers = json)
                            }
                            params["scope"] == LeaderboardScope.FOLLOWING -> respond("""{"entries":[],$meta}""", headers = json)
                            board == "eBike" ->
                                respond(
                                    """{"entries":[${entry(1, "frank", 150)}],"viewer":${entry(5, "alice", 300)},$meta}""",
                                    headers = json,
                                )
                            failingMore && params["cursor"] != null ->
                                respond("""{"error":"InternalError"}""", HttpStatusCode.InternalServerError, json)
                            params["cursor"] == null ->
                                respond(
                                    """{"entries":[${entry(1, "bob", 200)},${entry(2, "carol", 210)}],""" +
                                        """"viewer":${entry(40, "alice", 400)},"cursor":"210::did:plc:carol",$meta}""",
                                    headers = json,
                                )
                            else ->
                                respond(
                                    """{"entries":[${entry(3, "dan", 220)}],"viewer":${entry(40, "alice", 400)},$meta}""",
                                    headers = json,
                                )
                        }
                    }
                    else -> respond("", HttpStatusCode.NotFound)
                }
            },
        ) {
            expectSuccess = false
        }

    private suspend fun segments(): SegmentRepository = SegmentRepository(signedInTestSession(http, did = alice).clients)

    private val SegmentLeaderboardState.answered
        get() = entries.hasAnswer && entries.refresh is LoadStatus.Idle && entries.append is LoadStatus.Idle

    @Test
    fun loadsTheAllTimeBoardWithTheViewersPlaceThenMore() = runTest {
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            val first = awaitUntil { it.answered }
            assertEquals(listOf(1, 2), first.entries.items.map { it.rank })
            assertEquals(40, assertNotNull(first.viewerEntry).rank, "own place pinned")
            assertEquals("ride", first.filters.board, "the AppView's default")
            assertEquals(listOf("ride", "eBike"), first.filters.boards)
            assertTrue(first.entries.canLoadMore)
            assertEquals(mapOf("segment" to uri, "period" to "allTime", "scope" to "everyone"), requests.single())

            first.eventSink(SegmentLeaderboardEvent.LoadMore)
            val more = awaitUntil { it.entries.items.size == 3 && it.answered }
            assertEquals(3, more.entries.items.last().rank)
            assertFalse(more.entries.canLoadMore)
            assertEquals("210::did:plc:carol", requests.last()["cursor"])
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun opensWithTheGivenNameAndLoadsItWhenOpenedByLink() = runTest {
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            assertEquals("Hill", awaitItem().name, "the name the segment page passed, at once")
            cancelAndIgnoreRemainingEvents()
        }
        val linked = SegmentLeaderboardScreen(uri)
        presenterTestOf({ SegmentLeaderboardPresenter(linked, FakeNavigator(linked), segments) }) {
            assertEquals("Big Hill", awaitUntil { it.name.isNotEmpty() }.name, "its current name")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun itOffersTheBoardPeriodsAndIgnoresOnesKeptForOlderClients() = runTest {
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            val first = awaitUntil { it.answered }
            assertEquals(BoardPeriod.all, first.filters.periodChoice.options.map { it.value })
            // `year` is still accepted from older clients (LeaderboardPeriod), but this client neither offers nor sends it.
            first.filters.eventSink(BoardFilterEvent.PeriodChanged(LeaderboardPeriod.YEAR))
            first.filters.eventSink(BoardFilterEvent.PeriodChanged(LeaderboardPeriod.THIS_MONTH))
            awaitUntil { requests.size == 2 && it.filters.period == LeaderboardPeriod.THIS_MONTH && it.answered }
            assertEquals(listOf("allTime", "thisMonth"), requests.map { it["period"] })
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFilterChangeReloadsFromTheFirstPage() = runTest {
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            val first = awaitUntil { it.answered }
            // Each change waits for its own request, so the next one can't cancel it before it's sent.
            first.filters.eventSink(BoardFilterEvent.PeriodChanged(LeaderboardPeriod.THIS_MONTH))
            awaitUntil { requests.size == 2 && it.filters.period == LeaderboardPeriod.THIS_MONTH && it.answered }
                .filters
                .eventSink(BoardFilterEvent.ScopeChanged(LeaderboardScope.FOLLOWING))
            awaitUntil { requests.size == 3 && it.filters.scope == LeaderboardScope.FOLLOWING && it.answered }
                .filters
                .eventSink(BoardFilterEvent.BoardChanged("eBike"))
            awaitUntil { requests.size == 4 && it.filters.board == "eBike" && it.answered }

            assertEquals(
                listOf(
                    mapOf("segment" to uri, "period" to "allTime", "scope" to "everyone"),
                    mapOf("segment" to uri, "period" to "thisMonth", "scope" to "everyone"),
                    mapOf("segment" to uri, "period" to "thisMonth", "scope" to "following"),
                    mapOf("segment" to uri, "period" to "thisMonth", "scope" to "following", "board" to "eBike"),
                ),
                requests,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun bracketFiltersCombineAndReloadFromTheFirstPage() = runTest {
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            val first = awaitUntil { it.answered }
            assertNull(first.filters.ageGroup, "every age by default")
            first.filters.eventSink(BoardFilterEvent.AgeGroupChanged(LeaderboardAgeGroup.FROM_45))
            awaitUntil { requests.size == 2 && it.filters.ageGroup == LeaderboardAgeGroup.FROM_45 && it.answered }
                .filters
                .eventSink(BoardFilterEvent.GenderChanged(LeaderboardGender.FEMALE))
            val both = awaitUntil { requests.size == 3 && it.filters.gender == LeaderboardGender.FEMALE && it.answered }
            // An unknown class is ignored, so it changes nothing; clearing the age group reloads.
            both.filters.eventSink(BoardFilterEvent.WeightClassChanged("60-70"))
            both.filters.eventSink(BoardFilterEvent.AgeGroupChanged(null))
            val cleared = awaitUntil { requests.size == 4 && it.filters.ageGroup == null && it.answered }
            assertNull(cleared.filters.weightClass)

            assertEquals(
                listOf(
                    mapOf("segment" to uri, "period" to "allTime", "scope" to "everyone"),
                    mapOf("segment" to uri, "period" to "allTime", "scope" to "everyone", "ageGroup" to "45-54"),
                    mapOf("segment" to uri, "period" to "allTime", "scope" to "everyone", "ageGroup" to "45-54", "gender" to "female"),
                    mapOf("segment" to uri, "period" to "allTime", "scope" to "everyone", "gender" to "female"),
                ),
                requests,
            )
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aNewPeriodClearsTheBoardAndTheViewersPlaceUntilItAnswers() = runTest {
        val gate = CompletableDeferred<Unit>()
        yearGate = gate
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            val allTime = awaitUntil { it.answered }
            assertNotNull(allTime.viewerEntry)
            allTime.filters.eventSink(BoardFilterEvent.PeriodChanged(LeaderboardPeriod.THIS_YEAR))
            // The first state under this year already has none of the all-time board.
            val loading = awaitUntil { it.filters.period == LeaderboardPeriod.THIS_YEAR }
            assertEquals(emptyList(), loading.entries.items, "no all-time entries under this year")
            assertNull(loading.viewerEntry, "nor the all-time place")
            assertEquals(LoadStatus.Loading, loading.entries.refresh)

            gate.complete(Unit)
            val year = awaitUntil { it.answered }
            assertEquals(listOf("erin.test"), year.entries.items.map { it.athlete.handle.value })
            assertNull(year.viewerEntry, "not on this year's board")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anotherTypeHasTheViewersPlaceOnIt() = runTest {
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            awaitUntil { it.answered }.filters.eventSink(BoardFilterEvent.BoardChanged("eBike"))
            val eBike = awaitUntil { it.filters.board == "eBike" && it.answered }
            assertEquals(listOf("frank.test"), eBike.entries.items.map { it.athlete.handle.value })
            assertEquals(5, eBike.viewerEntry?.rank)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun nobodyOnABoardIsAnAnswer() = runTest {
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            awaitUntil { it.answered }.filters.eventSink(BoardFilterEvent.ScopeChanged(LeaderboardScope.FOLLOWING))
            val empty = awaitUntil { it.filters.scope == LeaderboardScope.FOLLOWING && it.answered }
            assertEquals(emptyList(), empty.entries.items)
            assertNull(empty.viewerEntry)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun itOpensOnTheCarriedType() = runTest {
        val segments = segments()
        val carried = SegmentLeaderboardScreen(uri, "Hill", board = "eBike")
        presenterTestOf({ SegmentLeaderboardPresenter(carried, FakeNavigator(carried), segments) }) {
            val state = awaitUntil { it.answered }
            assertEquals("eBike", state.filters.board)
            assertEquals(listOf("frank.test"), state.entries.items.map { it.athlete.handle.value })
            assertEquals(mapOf("segment" to uri, "period" to "allTime", "scope" to "everyone", "board" to "eBike"), requests.single())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun theTypeShownOrAnUnlistedOneChangesNothing() = runTest {
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            val state = awaitUntil { it.answered }
            // The default board was served as ride: asking for it by name would load it twice.
            state.filters.eventSink(BoardFilterEvent.BoardChanged("ride"))
            state.filters.eventSink(BoardFilterEvent.BoardChanged("kayak"))
            testScheduler.runCurrent()
            // The load answers on a real thread, so a last recomposition from it can land after runCurrent, as an item with a new
            // eventSink and nothing else changed. Only a different board shown, or a second load, is the change this rules out.
            cancelAndConsumeRemainingEvents().filterIsInstance<Event.Item<SegmentLeaderboardState>>().forEach { later ->
                assertEquals(state.filters.board, later.value.filters.board)
                assertEquals(state.entries, later.value.entries)
            }
            assertEquals(1, requests.size)
        }
    }

    @Test
    fun oneListedTypeIsAllThereIs() = runTest {
        listed = """"run""""
        val segments = segments()
        val run = SegmentLeaderboardScreen(uri, "Hill", board = "run")
        presenterTestOf({ SegmentLeaderboardPresenter(run, FakeNavigator(run), segments) }) {
            val state = awaitUntil { it.answered }
            assertEquals("run", state.filters.board)
            assertEquals(listOf("run"), state.filters.boards)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedLoadSaysWhyAndRetries() = runTest {
        failing = true
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            val failed = awaitUntil { it.entries.refresh is LoadStatus.Failed }
            assertIs<LoadStatus.Failed>(failed.entries.refresh)
            assertNull(failed.viewerEntry)
            failing = false
            failed.eventSink(SegmentLeaderboardEvent.Retry)
            assertEquals(2, awaitUntil { it.answered }.entries.items.size)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aFailedLaterPageKeepsTheFirst() = runTest {
        failingMore = true
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            awaitUntil { it.answered }.eventSink(SegmentLeaderboardEvent.LoadMore)
            val failed = awaitUntil { it.entries.append is LoadStatus.Failed }
            assertEquals(listOf(1, 2), failed.entries.items.map { it.rank })
            failingMore = false
            failed.eventSink(SegmentLeaderboardEvent.Retry)
            assertEquals(listOf(1, 2, 3), awaitUntil { it.entries.items.size == 3 }.entries.items.map { it.rank })
            assertEquals(3, requests.size, "only the failed page again")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun comingBackShowsTheChosenBoardsPagesAtOnce() = runTest {
        val segments = segments()
        val retained = RetainedStateRegistry()
        var saveable by mutableStateOf(SaveableStateRegistry(null) { true })
        var shown by mutableStateOf(true)
        presenterTestOf({
            withCompositionLocals(LocalRetainedStateRegistry provides retained, LocalSaveableStateRegistry provides saveable) {
                // A stand-in for the activity it opened while it's on the back stack.
                if (shown) SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) else SegmentLeaderboardState(name = "")
            }
        }) {
            awaitUntil { it.answered }.filters.eventSink(BoardFilterEvent.PeriodChanged(LeaderboardPeriod.THIS_MONTH))
            awaitUntil { it.filters.period == LeaderboardPeriod.THIS_MONTH && it.answered }.eventSink(SegmentLeaderboardEvent.LoadMore)
            awaitUntil { it.entries.items.size == 3 && it.answered }
            val sent = requests.size
            // What the back stack does to a record it leaves.
            retained.saveAll()
            val saved = saveable.performSave()
            shown = false
            awaitUntil { it.name.isEmpty() }
            saveable = SaveableStateRegistry(saved) { true }
            shown = true
            val back = awaitUntil { it.name == "Hill" }
            assertEquals(LeaderboardPeriod.THIS_MONTH, back.filters.period)
            assertEquals(listOf(1, 2, 3), back.entries.items.map { it.rank }, "no loading state in between")
            testScheduler.runCurrent()
            expectNoEvents()
            assertEquals(sent, requests.size, "no page loaded again")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anEntryOpensItsActivity() = runTest {
        val segments = segments()
        val navigator = FakeNavigator(screen)
        presenterTestOf({ SegmentLeaderboardPresenter(screen, navigator, segments) }) {
            val state = awaitUntil { it.answered }
            state.eventSink(SegmentLeaderboardEvent.OpenActivity(state.entries.items.first().effort.activity))
            assertEquals(ActivityDetailScreen("at://did:plc:bob/${Nsid.FEED_ACTIVITY}/3ka"), navigator.awaitNextScreen())
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun aRacedSegmentOffersTheRaceEffortsChipLastAndMarksItsRaceEfforts() = runTest {
        raced = true
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            val shown = awaitUntil { it.answered }
            val chip = assertNotNull(shown.filters.raceEffortsChoice, "a raced segment offers the chip")
            assertEquals(AppText.named("leaderboard_race_efforts_shown"), chip.label)
            assertFalse(chip.narrows)
            assertEquals(listOf(AppText.named("race_badge"), null), shown.entries.items.map(SegmentBoardTexts::raceMark))
            assertNull(requests.single()["raceEfforts"], "shown is the default, left out")
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun hidingRaceEffortsAsksForTheBoardWithoutThemAndKeepsTheChipMarked() = runTest {
        raced = true
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            val shown = awaitUntil { it.answered }
            shown.filters.eventSink(shown.filters.raceEffortsEvent(RankBoardTexts.RACE_EFFORTS_HIDDEN))
            val hidden = awaitUntil {
                it.answered && it.filters.raceEffortsHidden && it.entries.items.firstOrNull()?.athlete?.handle?.value == "carol.test"
            }
            assertEquals("hidden", requests.last()["raceEfforts"])
            val chip = assertNotNull(hidden.filters.raceEffortsChoice, "the chip stays while hidden")
            assertTrue(chip.narrows, "marked while hidden")
            assertEquals(AppText.named("leaderboard_race_efforts_hidden"), chip.label)
            assertEquals(listOf(1, 2), hidden.entries.items.map { it.rank }, "ranks counted without race efforts")
            cancelAndIgnoreRemainingEvents()
        }
        // Opened again: race efforts are shown.
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            val again = awaitUntil { it.answered }
            assertFalse(again.filters.raceEffortsHidden)
            assertNull(requests.last()["raceEfforts"])
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun anOrdinarySegmentOffersNoRaceEffortsChip() = runTest {
        val segments = segments()
        presenterTestOf({ SegmentLeaderboardPresenter(screen, FakeNavigator(screen), segments) }) {
            val first = awaitUntil { it.answered }
            assertNull(first.filters.raceEffortsChoice)
            cancelAndIgnoreRemainingEvents()
        }
    }
}
