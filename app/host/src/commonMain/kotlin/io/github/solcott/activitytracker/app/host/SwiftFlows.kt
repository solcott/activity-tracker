package io.github.solcott.activitytracker.app.host

import io.github.solcott.activitytracker.app.SessionMode
import io.github.solcott.activitytracker.app.nav.TopLevelDestination
import io.github.solcott.activitytracker.app.record.RecordingPill
import io.github.solcott.activitytracker.data.activity.WeekSummary
import io.github.solcott.activitytracker.data.clubs.SidebarClub
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import io.github.solcott.activitytracker.data.units.UnitSystem
import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.StateFlow

// What the host's flows hand a Swift UI. Swift export (Kotlin 2.5.0-Beta2, and still on 2.5.0) turns a flow's element into a Swift value
// with a cast, which works for an object and for a number or a string but converts neither a Kotlin enum into its Swift enum nor a list
// into an array: the cast fails and stops the app. A property of an object is converted properly, so each such flow has a twin here whose
// elements are objects holding the value. Kotlin code reads the plain flows; Swift follows these.

/**
 * A stack at one moment, for `TabStack.shown`: its [records], and how a UI that reported itself wide enough lays out Settings on top of it
 * ([split]; null one screen at a time).
 */
class ShownRecords(val records: List<HostRecord>, val split: SettingsSplit? = null) {
    /**
     * The records a UI puts in its navigation stack: all of them, or with a [split] only those up to Settings, whose own screen then draws
     * the page beside its list.
     */
    val pushed: List<HostRecord> = split?.let { records.take(records.indexOf(it.settings) + 1) } ?: records
}

/** The session's mode at one moment, for `SessionHost.shownMode`. */
class ShownMode(val mode: SessionMode)

/** The chosen tab at one moment, for `SessionHost.shownTab`. */
class ShownTab(val destination: TopLevelDestination)

/** The athlete's unit system at one moment, for `SessionHost.shownUnits`. */
class ShownUnits(val units: UnitSystem)

/** The athlete's week at one moment, for `SessionHost.shownWeek`: null until it's first built. Its days are lists, so it's wrapped too. */
class ShownWeek(val week: WeekSummary?)

/**
 * This flow with each value passed through [transform], still a [StateFlow]: it has a current value, which is what a UI draws before it
 * starts following. It holds nothing of its own, so it can never differ from its source.
 */
internal fun <T, R> StateFlow<T>.mapState(transform: (T) -> R): StateFlow<R> = mapState({ this }, transform)

/**
 * [mapState] over a flow asked for only when the result is first read or followed: for a value derived from a flow its owner hasn't made
 * yet, as a stack's first record is made before the stack's own flows.
 */
@OptIn(ExperimentalForInheritanceCoroutinesApi::class)
internal fun <T, R> mapState(source: () -> StateFlow<T>, transform: (T) -> R): StateFlow<R> =
    object : StateFlow<R> {
        override val value: R
            get() = transform(source().value)

        override val replayCache: List<R>
            get() = listOf(value)

        override suspend fun collect(collector: FlowCollector<R>): Nothing = source().collect { collector.emit(transform(it)) }
    }

/** The athlete's profile photo at one moment, for `SessionHost.shownAvatar`: its URL, or null with none (or until it's read). */
class ShownAvatar(val url: String?)

/** What the athlete's Inbox holds at one moment, for `SessionHost.shownInbox`, which You is marked with. */
class ShownInbox(val counts: InboxCounts)

/** The recording in progress at one moment, for `SessionHost.shownRecording`: null while nothing records. */
class ShownRecording(val recording: RecordingPill?)

/** The sidebar's clubs at one moment, for `SessionHost.shownClubs`: a list, so it's wrapped too. */
class ShownClubs(val clubs: List<SidebarClub>)
