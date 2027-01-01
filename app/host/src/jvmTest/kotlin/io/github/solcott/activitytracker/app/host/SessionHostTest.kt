package io.github.solcott.activitytracker.app.host

import io.github.solcott.activitytracker.app.SessionMode
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.explore.ExploreScreen
import io.github.solcott.activitytracker.app.feed.FeedScreen
import io.github.solcott.activitytracker.app.links.AppLink
import io.github.solcott.activitytracker.app.links.AppLinks
import io.github.solcott.activitytracker.app.links.LinkRequests
import io.github.solcott.activitytracker.app.nav.TopLevelDestination
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.record.ImportActivityScreen
import io.github.solcott.activitytracker.app.record.ManualActivityScreen
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.record.RecordingPill
import io.github.solcott.activitytracker.app.segment.SegmentLeaderboardScreen
import io.github.solcott.activitytracker.app.segment.SegmentScreen
import io.github.solcott.activitytracker.app.settings.AccountScreen
import io.github.solcott.activitytracker.app.settings.ActivityDefaultsScreen
import io.github.solcott.activitytracker.app.settings.HelpScreen
import io.github.solcott.activitytracker.app.settings.LeaveScreen
import io.github.solcott.activitytracker.app.settings.LeftElsewhereScreen
import io.github.solcott.activitytracker.app.settings.SettingsScreen
import io.github.solcott.activitytracker.app.settings.ThresholdHistoryScreen
import io.github.solcott.activitytracker.app.settings.TrainingZonesScreen
import io.github.solcott.activitytracker.app.shell.ShellAddKind
import io.github.solcott.activitytracker.data.activity.WeekSummary
import io.github.solcott.activitytracker.data.clubs.SidebarClub
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone

/** A signed-in account's screens run with no UI (dev/presenter-host). */
@OptIn(ExperimentalCoroutinesApi::class)
class SessionHostTest {
    private val fakes = FakePresenters()
    private val steps = OpenSteps()
    private val links = LinkRequests(AppLinks(null))
    private val recorder = FakeRecording()
    private val clubs = FakeClubs()
    private val host =
        SessionHost(
            session = sessionOf("did:plc:alice"),
            factories = fakes.factories,
            subFactories = emptySet(),
            runner = SessionRunner(steps),
            recording = recorder,
            links = links,
            handles = { handle -> "did:plc:alice".takeIf { handle == "alice.test" } },
            clubs = clubs,
        )
    private val feed = host.stack(TopLevelDestination.Feed)
    private val explore = host.stack(TopLevelDestination.Explore)
    private val you = host.stack(TopLevelDestination.You)
    private val activity = TestScreen("activity")
    private val segment = "at://did:plc:carol/app.activitytracker.feed.segment/3kseg"

    private fun TestScope.start() {
        backgroundScope.launch { host.run(HostClock.Immediate) }
        runCurrent()
    }

    private val TabStack.top
        get() = records.value.last()

    private val TabStack.screens
        get() = records.value.map { it.screen }

    @Test
    fun theAthletesUnitsAreTheSessions() {
        assertEquals(UnitSystem.Metric, host.shownUnits.value.units)

        steps.units.value = UnitSystem.Imperial

        assertEquals(UnitSystem.Imperial, host.shownUnits.value.units)
    }

    @Test
    fun theAthletesWeekIsTheSessions() {
        assertNull(host.shownWeek.value.week)

        val week = WeekSummary.build(LocalDate(2026, 12, 9), TimeZone.UTC, emptyList())
        steps.week.value = week

        assertEquals(week, host.shownWeek.value.week)
    }

    @Test
    fun theAthletesAvatarIsTheSessionsAndASavedPhotoReplacesIt() {
        assertNull(host.shownAvatar.value.url)

        steps.ownAvatar.value = "https://pds.test/blob/old"
        assertEquals("https://pds.test/blob/old", host.shownAvatar.value.url)

        // A profile save with a new photo: the session reads the profile again once the save is sent.
        steps.ownAvatar.value = "https://pds.test/blob/new"
        assertEquals("https://pds.test/blob/new", host.shownAvatar.value.url)
    }

    @Test
    fun addOpensItsChoiceOnTheChosenTabsStack() = runTest {
        start()
        host.select(TopLevelDestination.Clubs)
        runCurrent()

        host.add(ShellAddKind.Manual)
        runCurrent()

        val clubs = host.stack(TopLevelDestination.Clubs)
        assertEquals(ManualActivityScreen, clubs.records.value.last().screen)
        assertEquals(2, clubs.records.value.size)
        assertEquals(listOf<Any>(FeedScreen), feed.screens)

        host.select(TopLevelDestination.Feed)
        host.add(ShellAddKind.Import)
        runCurrent()
        assertEquals(listOf(FeedScreen, ImportActivityScreen()), feed.screens)
    }

    @Test
    fun aShownScreenPublishesStatesAndTakesEvents() = runTest {
        start()
        assertEquals(SessionMode.Open, host.mode.value)
        assertEquals(0, feed.top.test.bumps)

        feed.top.test.eventSink(TestEvent.Bump)
        runCurrent()

        assertEquals(1, feed.top.test.bumps)
    }

    @Test
    fun textSetFromOutsideReachesThePresenter() = runTest {
        start()

        feed.top.test.field.setTextAndPlaceCursorAtEnd("alice.test")
        runCurrent()

        assertEquals("alice.test", feed.top.test.text)
    }

    @Test
    fun aPresenterNavigatesItsOwnTabsStack() = runTest {
        start()

        feed.top.test.eventSink(TestEvent.GoTo(activity))
        runCurrent()

        assertEquals(listOf(FeedScreen, activity), feed.screens)
        assertEquals(listOf<Any>(ExploreScreen), explore.screens)
        assertEquals(activity, feed.top.test.screen)

        feed.top.test.eventSink(TestEvent.Pop)
        runCurrent()
        assertEquals(listOf<Any>(FeedScreen), feed.screens)
    }

    @Test
    fun resettingToAnotherTabsRootShowsThatTab() = runTest {
        start()
        host.select(TopLevelDestination.Explore)
        runCurrent()
        explore.top.test.eventSink(TestEvent.GoTo(activity))
        host.select(TopLevelDestination.Feed)
        runCurrent()

        // Another tab's root: that tab shows, with its stack kept, and the feed's stays as it was.
        feed.top.test.eventSink(TestEvent.ResetRoot(ExploreScreen))
        runCurrent()

        assertEquals(TopLevelDestination.Explore, host.selected.value)
        assertEquals(listOf(ExploreScreen, activity), explore.screens)
        assertEquals(listOf<Any>(FeedScreen), feed.screens)
    }

    @Test
    fun onlyTheTopScreenOfTheChosenTabRuns() = runTest {
        start()
        assertEquals(listOf<Any>(FeedScreen), fakes.running)

        feed.goTo(activity)
        runCurrent()

        assertEquals(listOf<Any>(activity), fakes.running)
        assertNotNull(feed.records.value.first().state.value, "a covered screen's last state stays readable")
    }

    @Test
    fun aCoveredScreenKeepsWhatItRetainedAndSaved() = runTest {
        start()
        val before = feed.top.test

        feed.goTo(activity)
        runCurrent()
        feed.pop()
        runCurrent()

        assertEquals(listOf<Any>(FeedScreen), fakes.running)
        assertEquals(before.retained, feed.top.test.retained)
        assertEquals(before.saved, feed.top.test.saved)
    }

    @Test
    fun aScreenOpenedAgainStartsWithNothingKept() = runTest {
        start()
        feed.goTo(activity)
        runCurrent()
        val first = feed.top.test

        feed.pop()
        runCurrent()
        feed.goTo(activity)
        runCurrent()

        assertNotEquals(first.retained, feed.top.test.retained)
        assertNotEquals(first.saved, feed.top.test.saved)
    }

    @Test
    fun aScreenClosedWhileCoveredIsForgottenToo() = runTest {
        start()
        feed.goTo(activity)
        runCurrent()
        val first = feed.top.test
        feed.goTo(TestScreen("edit"))
        runCurrent()

        // Back two screens in one gesture, then the same activity again.
        feed.popTo(1)
        runCurrent()
        feed.goTo(activity)
        runCurrent()

        assertNotEquals(first.retained, feed.top.test.retained)
    }

    @Test
    fun aScreenTheUiReportsVisibleRunsWhileCovered() = runTest {
        start()
        feed.goTo(activity)
        runCurrent()
        val root = feed.records.value.first()

        // Part-way through a back swipe, the feed shows beneath the activity.
        root.setVisible(true)
        runCurrent()
        assertEquals(setOf<Any>(FeedScreen, activity), fakes.running.toSet())

        root.setVisible(false)
        runCurrent()
        assertEquals(listOf<Any>(activity), fakes.running)
    }

    // "The page shown before a row is chosen is not on the stack".

    @Test
    fun thePageBesideSettingsRunsOnlyWhileTheUiShowsIt() = runTest {
        start()
        feed.setSize(1_032.0, TALL)
        feed.goTo(SettingsScreen)
        runCurrent()
        val beside = assertNotNull(feed.top.paneDefault)

        assertEquals(listOf<Any>(SettingsScreen), fakes.running, "nothing draws it yet")
        assertNull(beside.state.value)

        beside.setVisible(true)
        runCurrent()
        assertEquals(setOf<Any>(SettingsScreen, ActivityDefaultsScreen), fakes.running.toSet())
        assertEquals(ActivityDefaultsScreen, beside.test.screen)
        assertEquals(listOf(FeedScreen, SettingsScreen), feed.screens, "it is not on the stack")

        beside.setVisible(false)
        runCurrent()
        assertEquals(listOf<Any>(SettingsScreen), fakes.running)
    }

    @Test
    fun thePageBesideSettingsKeepsItsStateWhileSettingsIsOnTheStack() = runTest {
        start()
        feed.setSize(1_032.0, TALL)
        feed.goTo(SettingsScreen)
        val beside = assertNotNull(feed.top.paneDefault)
        beside.setVisible(true)
        runCurrent()
        val first = beside.test

        // A row opens its page in place of it, and going back to the list shows it again.
        beside.setVisible(false)
        feed.goTo(AccountScreen)
        runCurrent()
        feed.pop()
        beside.setVisible(true)
        runCurrent()

        assertEquals(first.retained, beside.test.retained)
        assertEquals(first.saved, beside.test.saved)
    }

    @Test
    fun settingsOpenedAgainGetsANewPageBesideIt() = runTest {
        start()
        feed.goTo(SettingsScreen)
        val first = assertNotNull(feed.top.paneDefault)
        first.setVisible(true)
        runCurrent()
        val retained = first.test.retained

        feed.pop()
        runCurrent()
        assertEquals(listOf<Any>(FeedScreen), fakes.running, "it left with Settings, though the UI never said it was hidden")
        feed.goTo(SettingsScreen)
        val second = assertNotNull(feed.top.paneDefault)
        second.setVisible(true)
        runCurrent()

        assertNotEquals(first.key, second.key)
        assertNotEquals(retained, second.test.retained)
    }

    @Test
    fun choosingATabRunsItsTopScreenAndStopsTheOthers() = runTest {
        start()
        feed.goTo(activity)
        runCurrent()

        host.select(TopLevelDestination.Explore)
        runCurrent()
        assertEquals(TopLevelDestination.Explore, host.selected.value)
        assertEquals(listOf<Any>(ExploreScreen), fakes.running)

        host.select(TopLevelDestination.Feed)
        runCurrent()
        assertEquals(listOf<Any>(activity), fakes.running, "the tab kept its place")
        assertEquals(listOf(FeedScreen, activity), feed.screens)
    }

    @Test
    fun whatSwiftFollowsMatchesTheModeAndTheChosenTab() = runTest {
        start()
        assertEquals(SessionMode.Open, host.shownMode.value.mode)
        assertEquals(TopLevelDestination.Feed, host.shownTab.value.destination)

        host.select(TopLevelDestination.You)
        steps.left.value = true
        runCurrent()

        assertEquals(SessionMode.LeftElsewhere, host.shownMode.value.mode)
        assertEquals(host.selected.value, host.shownTab.value.destination)
    }

    @Test
    fun choosingTheTabOnScreenReturnsItToItsFirstScreen() = runTest {
        start()
        feed.goTo(activity)
        feed.goTo(TestScreen("edit"))
        runCurrent()

        host.select(TopLevelDestination.Feed)
        runCurrent()

        assertEquals(listOf<Any>(FeedScreen), feed.screens)
        assertEquals(listOf<Any>(FeedScreen), fakes.running)
    }

    @Test
    fun shortcutsShowATabWhereItWasLeft() = runTest {
        start()
        explore.goTo(AccountScreen)

        host.run(ShellShortcut.Explore)
        host.run(ShellShortcut.Explore)

        assertEquals(TopLevelDestination.Explore, host.selected.value)
        assertEquals(listOf(ExploreScreen, AccountScreen), explore.screens)
    }

    @Test
    fun helpAndSettingsOpenOnYouOverAPageLeftOpen() = runTest {
        start()
        you.goTo(SettingsScreen)
        you.goTo(ActivityDefaultsScreen)
        val open = you.screens

        host.run(ShellShortcut.Settings)
        assertEquals(TopLevelDestination.You, host.selected.value)
        assertEquals(open, you.screens, "a page with unsaved changes isn't closed")

        host.run(ShellShortcut.Help)
        assertEquals(open + HelpScreen, you.screens)
    }

    @Test
    fun shortcutsDoNothingOverAFullScreenFlow() = runTest {
        start()
        host.run(ShellShortcut.NewActivity)
        assertFalse(host.takesShortcuts)
        val open = feed.screens

        host.run(ShellShortcut.ImportFile)
        host.run(ShellShortcut.Clubs)

        assertEquals(TopLevelDestination.Feed, host.selected.value)
        assertEquals(open, feed.screens)
    }

    @Test
    fun aRecordRequestOpensRecordOnTheTabOnScreenAndIsMarkedHandled() = runTest {
        start()
        host.select(TopLevelDestination.Explore)
        runCurrent()

        links.openRecord()
        runCurrent()

        assertEquals(listOf(ExploreScreen, RecordScreen), explore.screens)
        assertEquals(listOf<Any>(FeedScreen), feed.screens)
        assertNull(links.pending.value, "a new session doesn't replay it")
    }

    @Test
    fun aRecordRequestMadeBeforeTheSessionOpensWaitsForIt() = runTest {
        links.openRecord()
        start()

        assertEquals(listOf(FeedScreen, RecordScreen), feed.screens)
    }

    @Test
    fun anAccountRequestOpensSettingsThenAccount() = runTest {
        start()

        links.openAccount()
        runCurrent()

        assertEquals(listOf(FeedScreen, SettingsScreen, AccountScreen), feed.screens)
    }

    @Test
    fun anAccountRequestGoesBackToASettingsAlreadyOpen() = runTest {
        start()
        feed.goTo(SettingsScreen)
        feed.goTo(ActivityDefaultsScreen)

        links.openAccount()
        runCurrent()

        assertEquals(listOf(FeedScreen, SettingsScreen, AccountScreen), feed.screens)
    }

    @Test
    fun aLinkToAnOwnSettingsPageOpensOnYouWithItsParents() = runTest {
        start()
        host.select(TopLevelDestination.Explore)
        runCurrent()

        assertTrue(links.request("activitytracker://settings/training-zones/history"))
        runCurrent()

        assertEquals(TopLevelDestination.You, host.selected.value)
        assertEquals(
            listOf(ProfileScreen("did:plc:alice"), SettingsScreen, TrainingZonesScreen, ThresholdHistoryScreen),
            you.screens,
        )
        assertEquals(listOf<Any>(ExploreScreen), explore.screens, "the tab shown before is as it was")
        assertNull(links.pending.value)
    }

    @Test
    fun aLinkMadeBeforeTheSessionOpensWaitsForIt() = runTest {
        steps.leavingHere.value = null
        assertTrue(links.request("/segment/did:plc:carol/3kseg"))
        start()
        assertEquals(listOf<Any>(FeedScreen), feed.screens, "nothing opens while the mode is unknown")

        steps.leavingHere.value = false
        runCurrent()

        assertEquals(listOf(FeedScreen, SegmentScreen(segment)), feed.screens)
    }

    @Test
    fun aLinkKeepsWhatTheStackAlreadyHoldsOfItsChain() = runTest {
        start()
        feed.goTo(SegmentScreen(segment))

        links.request("/segment/did:plc:carol/3kseg/leaderboard")
        runCurrent()

        assertEquals(listOf(FeedScreen, SegmentScreen(segment), SegmentLeaderboardScreen(segment)), feed.screens)
        assertEquals(TopLevelDestination.Feed, host.selected.value)
    }

    @Test
    fun aLinkToTheOwnProfileReturnsYouToItsFirstScreen() = runTest {
        start()
        host.select(TopLevelDestination.You)
        you.goTo(SettingsScreen)

        links.request("/profile/alice.test")
        runCurrent()

        assertEquals(listOf<Any>(ProfileScreen("did:plc:alice")), you.screens)
    }

    @Test
    fun anUnknownLinkLeavesTheAppAsItWas() = runTest {
        start()
        feed.goTo(activity)

        links.open(AppLink.of("nowhere"))
        runCurrent()

        assertEquals(listOf(FeedScreen, activity), feed.screens)
        assertNull(links.pending.value)
    }

    @Test
    fun theRecordingShowsAsThePillThroughPauseAndStop() = runTest {
        start()
        assertNull(host.shownRecording.value.recording)

        recorder.pill.value = RecordingPill(elapsedSeconds = 1_471, distanceMeters = 5_150.0, sport = "run", paused = false)
        runCurrent()
        assertEquals(1_471, host.shownRecording.value.recording?.elapsedSeconds)

        host.pauseRecording()
        runCurrent()
        assertEquals(true, host.shownRecording.value.recording?.paused)
        host.resumeRecording()
        runCurrent()
        assertEquals(false, host.shownRecording.value.recording?.paused)
        assertEquals(listOf("pause", "resume"), recorder.asked)

        recorder.pill.value = null
        runCurrent()
        assertNull(host.shownRecording.value.recording)
    }

    @Test
    fun thePillOpensRecordWhereItAlreadyIsElseOnTheChosenTab() = runTest {
        start()
        host.select(TopLevelDestination.Clubs)
        host.openRecording()
        runCurrent()
        assertEquals(RecordScreen, host.stack(TopLevelDestination.Clubs).top.screen)

        host.stack(TopLevelDestination.Clubs).goTo(activity)
        host.select(TopLevelDestination.Feed)
        host.openRecording()
        runCurrent()
        assertEquals(TopLevelDestination.Clubs, host.selected.value)
        assertEquals(RecordScreen, host.stack(TopLevelDestination.Clubs).top.screen, "shown, not pushed twice")
        assertEquals(listOf<Any>(FeedScreen), feed.screens)
    }

    @Test
    fun aSidebarClubOpensOnClubsAndShowsThatTab() = runTest {
        start()
        val clubsStack = host.stack(TopLevelDestination.Clubs)
        val root = clubsStack.screens.single()
        host.openClub("did:plc:divers")
        runCurrent()
        assertEquals(TopLevelDestination.Clubs, host.selected.value)
        assertEquals(listOf(root, ClubScreen("did:plc:divers")), clubsStack.screens)

        host.select(TopLevelDestination.Feed)
        host.openClub("did:plc:divers")
        assertEquals(listOf(root, ClubScreen("did:plc:divers")), clubsStack.screens, "not pushed twice")
    }

    @Test
    fun theSidebarsClubsAreReadOnlyWhileAUiAsks() = runTest {
        start()
        assertEquals(0, clubs.reads)
        assertEquals(emptyList(), host.shownClubs.value.clubs)

        host.wantsSidebarClubs(true)
        runCurrent()
        assertEquals(1, clubs.reads)
        assertEquals(listOf(2), host.shownClubs.value.clubs.map { it.unread })

        host.reloadSidebarClubs()
        runCurrent()
        assertEquals(2, clubs.reads, "read afresh")

        host.wantsSidebarClubs(false)
        host.reloadSidebarClubs()
        runCurrent()
        assertEquals(2, clubs.reads)
    }

    @Test
    fun anUnfinishedRecordingOpensRecordOverTheFeed() = runTest {
        recorder.recovered = true
        start()

        assertEquals(listOf(FeedScreen, RecordScreen), feed.screens)
        assertEquals(false, feed.top.showsTabs)
    }

    @Test
    fun nothingRunsUntilTheModeIsKnown() = runTest {
        steps.leavingHere.value = null
        start()

        assertEquals(SessionMode.Unknown, host.mode.value)
        assertTrue(fakes.running.isEmpty())
        assertNull(feed.top.state.value)
    }

    @Test
    fun aLeaveHereRunsOnlyTheLeave() = runTest {
        steps.leavingHere.value = true
        start()

        assertEquals(SessionMode.Leaving, host.mode.value)
        assertEquals(listOf<Any>(LeaveScreen(resume = true)), fakes.running)
        assertTrue(host.leaving.isRoot)
    }

    @Test
    fun leavingElsewhereShowsTheChoiceAndComingBackStartsFromTheFeed() = runTest {
        start()
        host.select(TopLevelDestination.Explore)
        explore.goTo(activity)
        runCurrent()

        steps.left.value = true
        runCurrent()
        assertEquals(SessionMode.LeftElsewhere, host.mode.value)
        assertEquals(listOf<Any>(LeftElsewhereScreen), fakes.running)

        steps.left.value = false
        runCurrent()
        assertEquals(TopLevelDestination.Feed, host.selected.value)
        assertEquals(listOf<Any>(ExploreScreen), explore.screens)
        assertEquals(listOf<Any>(FeedScreen), fakes.running)
    }
}

/** A recorder the tests drive: what it recovers, the recording it shows, and the pauses and resumes asked of it. */
internal class FakeRecording : RecordingControl {
    var recovered = false
    val pill = MutableStateFlow<RecordingPill?>(null)
    val asked = mutableListOf<String>()

    override suspend fun recover(did: Did): Boolean = recovered

    override fun live(did: Did): Flow<RecordingPill?> = pill

    override fun pause() {
        asked += "pause"
        pill.value = pill.value?.copy(paused = true)
    }

    override fun resume() {
        asked += "resume"
        pill.value = pill.value?.copy(paused = false)
    }
}

/** Clubs the tests list, counting each read the host starts. */
internal class FakeClubs : ShellClubs {
    override val clubs = MutableStateFlow<List<SidebarClub>>(emptyList())
    var reads = 0

    override suspend fun run() {
        reads++
        clubs.value = listOf(SidebarClub("did:plc:divers", "Salt Lake Divers", null, 2))
        awaitCancellation()
    }
}

/** Steps for a session with no leave anywhere, so the app opens at once; tests flip the two flags. */
internal class OpenSteps : SessionSteps {
    val leavingHere = MutableStateFlow<Boolean?>(false)
    override val left = MutableStateFlow(false)

    override val leaving: Flow<Boolean>
        get() = leavingHere.filterNotNull()

    override suspend fun resolveSpacesSupport() = Unit

    override val units = MutableStateFlow(UnitSystem.Metric)

    override suspend fun refreshUnits() = Unit

    override val week = MutableStateFlow<WeekSummary?>(null)

    override suspend fun runWeek() = Unit

    override val ownAvatar = MutableStateFlow<String?>(null)

    override suspend fun runAvatar() = Unit

    override val inbox = MutableStateFlow(InboxCounts())

    override suspend fun runInbox(foreground: Flow<Boolean>) = Unit

    override suspend fun runCommentDeletes(foreground: Flow<Boolean>) = Unit

    override suspend fun checkStillHere() = Unit

    override suspend fun runWork() {
        awaitCancellation()
    }
}
