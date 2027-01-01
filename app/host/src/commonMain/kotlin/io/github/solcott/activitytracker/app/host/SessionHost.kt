package io.github.solcott.activitytracker.app.host

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import com.slack.circuit.runtime.Navigator
import com.slack.circuit.runtime.presenter.Presenter
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.subcircuit.SubPresenterFactory
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import io.github.solcott.activitytracker.app.SessionMode
import io.github.solcott.activitytracker.app.club.ClubScreen
import io.github.solcott.activitytracker.app.links.AppLinks
import io.github.solcott.activitytracker.app.links.HandleResolution
import io.github.solcott.activitytracker.app.links.LinkOpener
import io.github.solcott.activitytracker.app.links.LinkRequests
import io.github.solcott.activitytracker.app.links.OpenedLink
import io.github.solcott.activitytracker.app.links.StackEdit
import io.github.solcott.activitytracker.app.nav.ShellAccessory
import io.github.solcott.activitytracker.app.nav.TopLevelDestination
import io.github.solcott.activitytracker.app.nav.screen
import io.github.solcott.activitytracker.app.record.RecordScreen
import io.github.solcott.activitytracker.app.search.AthleteSearchScreen
import io.github.solcott.activitytracker.app.settings.HelpScreen
import io.github.solcott.activitytracker.app.settings.LeaveScreen
import io.github.solcott.activitytracker.app.settings.LeftElsewhereScreen
import io.github.solcott.activitytracker.app.settings.SettingsScreen
import io.github.solcott.activitytracker.app.shell.ShellAddKind
import io.github.solcott.activitytracker.atproto.oauth.OAuthSession
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * One signed-in account's screens, run with no UI (dev/presenter-host): a stack per tab that presenters navigate, the single screen a leave
 * shows in place of them, and the session's mode. A native UI shows what this holds and reports what the athlete did: chose a tab, went
 * back.
 *
 * Nothing runs until [run] is called. Main thread only.
 */
@Stable
@SingleIn(SessionScope::class)
@Inject
@Suppress("TooManyFunctions") // What a native shell reports: tabs, back, the leave, and the accessory's and sidebar's actions.
class SessionHost
// Internal for the same reason as AppHost's.
@Suppress("LongParameterList") // What the session graph injects: the presenters, the sub-screens', and what opens links.
internal constructor(
    session: OAuthSession,
    factories: Set<Presenter.Factory>,
    subFactories: Set<SubPresenterFactory>,
    private val runner: SessionRunner,
    private val recording: RecordingControl,
    private val links: LinkRequests,
    handles: HandleResolution,
    private val clubs: ShellClubs,
) {
    val did: Did = session.did

    private val opener = LinkOpener(did.value, handles)

    private val presenters = Presenters(factories, subFactories)
    private val keys = RecordKeys()

    /** What the session shows; see [SessionMode]. The tabs are the app only while it is [SessionMode.Open]. */
    val mode: StateFlow<SessionMode>
        get() = runner.mode

    /** [mode], as a Swift UI follows it (see `SwiftFlows.kt`). */
    val shownMode: StateFlow<ShownMode> = runner.mode.mapState(::ShownMode)

    /** The athlete's unit system, which a native UI formats stats in (dev/shared-display-text). Wrapped for Swift, like [shownMode]. */
    val shownUnits: StateFlow<ShownUnits> = runner.units.mapState(::ShownUnits)

    /**
     * The athlete's week (goals/athlete-week), which the shell's Your week and the tab bar's accessory draw. Wrapped for Swift, like
     * [shownMode]; its week is null until first built.
     */
    val shownWeek: StateFlow<ShownWeek> = runner.week.mapState(::ShownWeek)

    /** The athlete's profile photo (ui/app-shell), which the tab bar draws as You. Wrapped for Swift, like [shownMode]; null with none. */
    val shownAvatar: StateFlow<ShownAvatar> = runner.ownAvatar.mapState(::ShownAvatar)

    /**
     * What waits in the Inbox and what's new there (graph/inbox-updates), which You is marked with. Wrapped for Swift, like [shownMode].
     */
    val shownInbox: StateFlow<ShownInbox> = runner.inbox.mapState(::ShownInbox)

    /**
     * The recording in progress as the shell shows it outside Record (ui/app-shell: iOS's tab bar accessory), its time moving each second
     * while it runs; null while nothing records. Wrapped for Swift, like [shownMode].
     */
    val shownRecording: StateFlow<ShownRecording>
        field = MutableStateFlow(ShownRecording(null))

    /**
     * The athlete's clubs with their unread discussion counts, for a sidebar's Your clubs (ui/ios-native-shell): empty until a UI asks for
     * them with [wantsSidebarClubs]. Wrapped for Swift, like [shownMode].
     */
    val shownClubs: StateFlow<ShownClubs> = clubs.clubs.mapState(::ShownClubs)

    /** Whether a UI shows a sidebar listing the clubs, and each time it asks for them afresh; see [wantsSidebarClubs]. */
    private val sidebarWanted = MutableStateFlow(false)
    private val sidebarReads = MutableStateFlow(0)

    /**
     * When the tab bar's accessory shows and as what ([ShellAccessory]). Here so Swift export carries the rule: a type of this module
     * reaches Swift only through a signature that names it.
     */
    val accessory: ShellAccessory
        get() = ShellAccessory

    /** One stack per tab, in the tabs' order. */
    val tabs: List<TabStack> =
        TopLevelDestination.entries.map { TabStack(it, it.screen(did.value), presenters, keys, switchTab = ::showTabOf) }

    /** The tab on screen. */
    val selected: StateFlow<TopLevelDestination>
        field = MutableStateFlow(TopLevelDestination.Feed)

    /** [selected], as a Swift UI follows it (see `SwiftFlows.kt`). */
    val shownTab: StateFlow<ShownTab> = selected.mapState(::ShownTab)

    /** All that shows while a leave of this account is in progress on this device (auth/leaving): its progress, which resumes. */
    val leaving: HostRecord = single(LeaveScreen(resume = true))

    /** All that shows after the athlete left on another device: the choice to discard this device's work or rejoin. */
    val leftElsewhere: HostRecord = single(LeftElsewhereScreen)

    fun stack(destination: TopLevelDestination): TabStack = tabs[destination.ordinal]

    /** Shows the tab whose first screen is [root], keeping its stack; false for a screen that opens no tab. */
    private fun showTabOf(root: Screen): Boolean {
        val destination = TopLevelDestination.of(root, did.value) ?: return false
        selected.value = destination
        return true
    }

    /** Chooses a tab. Choosing the one already on screen returns it to its first screen. */
    fun select(destination: TopLevelDestination) {
        if (destination == selected.value) stack(destination).popTo(1) else selected.value = destination
    }

    /** Opens one of the shell's Add choices (ui/app-shell) on the chosen tab's stack: Add from Clubs opens over the club's page. */
    fun add(kind: ShellAddKind) {
        current().goTo(kind.screen())
    }

    /**
     * Whether shortcuts do anything now ([run]): not over a full-screen flow (adding an activity, recording), whose own page has its way
     * out and may ask first.
     */
    val takesShortcuts: Boolean
        get() = current().records.value.last().showsTabs

    /** Does what [shortcut] stands for, as desktop's menu bar does; nothing while [takesShortcuts] is false. */
    fun run(shortcut: ShellShortcut) {
        if (!takesShortcuts) return
        when (shortcut) {
            ShellShortcut.NewActivity -> add(ShellAddKind.Manual)
            ShellShortcut.ImportFile -> add(ShellAddKind.Import)
            ShellShortcut.FindAthletes -> if (current().peek() != AthleteSearchScreen) current().goTo(AthleteSearchScreen)
            // Shows the tab where it was left; only a tap on its tab goes back to its first screen.
            ShellShortcut.Feed -> selected.value = TopLevelDestination.Feed
            ShellShortcut.Explore -> selected.value = TopLevelDestination.Explore
            ShellShortcut.Clubs -> selected.value = TopLevelDestination.Clubs
            ShellShortcut.You -> selected.value = TopLevelDestination.You
            ShellShortcut.Settings -> openSettings()
            ShellShortcut.Help -> openSettings(HelpScreen)
        }
    }

    /** Shows You with Settings and [page] on it, over what it already holds: a page with unsaved changes stays under it. */
    private fun openSettings(page: Screen? = null) {
        val you = stack(TopLevelDestination.You)
        if (you.records.value.none { it.screen == SettingsScreen }) you.goTo(SettingsScreen)
        if (page != null && you.peek() != page) you.goTo(page)
        selected.value = TopLevelDestination.You
    }

    /** Pauses the recording in progress, from the shell's recording pill. */
    fun pauseRecording() {
        recording.pause()
    }

    /** Resumes the paused recording, from the shell's recording pill. */
    fun resumeRecording() {
        recording.resume()
    }

    /**
     * Shows Record for the recording in progress, from the shell's recording pill: the tab whose stack already holds Record, up to it, else
     * Record opened as Add's Record choice is, on the chosen tab.
     */
    fun openRecording() {
        val holding = tabs.firstOrNull { stack -> stack.records.value.any { it.screen == RecordScreen } }
        if (holding == null) {
            add(ShellAddKind.Record)
        } else {
            selected.value = holding.destination
            holding.popTo(holding.records.value.indexOfFirst { it.screen == RecordScreen } + 1)
        }
    }

    /**
     * Opens the club [did]'s page on the Clubs tab and shows that tab, from a sidebar's Your clubs (ui/ios-native-shell). The stack keeps
     * what it holds; the club is pushed on top, unless it is already there.
     */
    fun openClub(did: String) {
        val stack = stack(TopLevelDestination.Clubs)
        val club = ClubScreen(did)
        if (stack.records.value.last().screen != club) stack.goTo(club)
        selected.value = TopLevelDestination.Clubs
    }

    /**
     * Says whether the UI lays out a sidebar that lists the athlete's clubs ([shownClubs]): they and their unread counts are read only
     * while it does, since a count costs a request per club.
     */
    fun wantsSidebarClubs(wants: Boolean) {
        sidebarWanted.value = wants
    }

    /** Says whether the app is in front of the athlete, so the Inbox is counted when it comes back and never behind other apps. */
    fun inForeground(shown: Boolean) {
        runner.inForeground(shown)
    }

    /** Reads the sidebar's clubs and counts afresh while they're wanted: the UI calls it when the app returns to the foreground. */
    fun reloadSidebarClubs() {
        sidebarReads.value += 1
    }

    /**
     * Runs the session until cancelled: its mode and background work ([SessionRunner]), its presenters, and, while the app is open, the
     * links it is asked to open (ui/deep-links) and the offer of an unfinished recording.
     */
    suspend fun run(clock: HostClock): Unit = coroutineScope {
        launch { runner.run() }
        launch { compose(clock) { Records() } }
        var open = false
        mode.collectLatest { mode ->
            if (mode == SessionMode.Open) {
                open = true
                whileOpen()
            } else if (open) {
                open = false
                closeTabs()
            }
        }
    }

    /** A screen shown on its own, with no stack to go back through; its presenter's navigator does nothing. */
    private fun single(screen: Screen): HostRecord =
        HostRecord(
            keys.next(),
            screen,
            isRoot = true,
            showsTabs = false,
            presenter = presenters.create(screen, Navigator.NoOp),
            presenters = presenters,
        )

    /** Anything but the open app drops the tabs' screens, as the Compose shell does: coming back starts from the feed. */
    private fun closeTabs() {
        tabs.forEach { it.reset() }
        selected.value = TopLevelDestination.Feed
    }

    private suspend fun whileOpen(): Unit = coroutineScope {
        // An unfinished recording of this account's, from before the app stopped, is offered back first, and one still going since its
        // session expired is shown as it is (record/gps-recording).
        launch { if (recording.recover(did)) current().goTo(RecordScreen) }
        // The recording as the shell's pill shows it; nothing once the app closes.
        launch {
            try {
                recording.live(did).collect { shownRecording.value = ShownRecording(it) }
            } finally {
                shownRecording.value = ShownRecording(null)
            }
        }
        // The sidebar's clubs, only while a UI shows a sidebar; each reload reads them afresh.
        launch { combine(sidebarWanted, sidebarReads) { wanted, _ -> wanted }.collectLatest { if (it) clubs.run() } }
        // A link, or a notification's request (Record, Account), waiting since before the app opened or arriving now. A newer one
        // replaces one still being read.
        launch {
            links.pending.collectLatest { request ->
                if (request == null) return@collectLatest
                opener.open(request)?.let(::open)
                links.handled(request)
            }
        }
    }

    /**
     * Shows [link] (ui/deep-links): chooses its tab without returning it to its first screen, keeps that tab's stack up to what it already
     * holds of the link's chain, and goes to the rest.
     */
    private fun open(link: OpenedLink) {
        val tab = link.tab ?: selected.value
        selected.value = tab
        val stack = stack(tab)
        val edit = StackEdit.of(stack.records.value.map { it.screen }, link.chain)
        stack.popTo(edit.keep)
        edit.push.forEach(stack::goTo)
    }

    private fun current(): TabStack = stack(selected.value)

    /** Which records' presenters run, by the mode: nothing until it is known, a leave's one screen, or the tabs' shown screens. */
    @Composable
    private fun Records() {
        val mode by runner.mode.collectAsState()
        when (mode) {
            SessionMode.Unknown -> Unit
            SessionMode.Leaving -> RunRecord(leaving)
            SessionMode.LeftElsewhere -> RunRecord(leftElsewhere)
            SessionMode.Open -> Tabs()
        }
    }

    /**
     * The open app's records: the top screen of the chosen tab runs, and so does any screen the UI reports visible. The rest are stopped
     * with their state kept. A page shown beside a record without being on the stack ([HostRecord.paneDefault]) is kept with that record
     * and runs only while reported visible.
     */
    @Composable
    private fun Tabs() {
        val chosen by selected.collectAsState()
        val all = mutableListOf<HostRecord>()
        val running = mutableListOf<HostRecord>()
        tabs.forEach { stack ->
            val records by stack.records.collectAsState()
            records.forEachIndexed { index, record ->
                all += record
                val top = stack.destination == chosen && index == records.lastIndex
                val visible = key(record.key) { isReportedVisible(record) }
                if (visible || top) running += record
                record.paneDefault?.let { beside ->
                    all += beside
                    if (key(beside.key) { isReportedVisible(beside) }) running += beside
                }
            }
        }
        RunRecords(all.toImmutableList(), running.toImmutableList())
    }
}

/**
 * A [SessionHost] over [factories] and [subFactories], with no recording to recover and the links of [links] to open (handles resolving
 * only through [handles]), for a test outside this module that runs real presenters through it; the app's comes from its session graph. Not
 * exported to Swift, as [appHostOf] isn't.
 */
@Suppress("LongParameterList") // The constructor's pieces a test chooses; the last two have defaults.
fun sessionHostOf(
    session: OAuthSession,
    factories: Set<Presenter.Factory>,
    subFactories: Set<SubPresenterFactory>,
    steps: SessionSteps,
    links: LinkRequests = LinkRequests(AppLinks(null)),
    handles: HandleResolution = HandleResolution { null },
): SessionHost = SessionHost(session, factories, subFactories, SessionRunner(steps), RecordingControl.None, links, handles, ShellClubs.None)
