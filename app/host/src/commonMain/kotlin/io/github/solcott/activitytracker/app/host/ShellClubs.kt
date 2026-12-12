package io.github.solcott.activitytracker.app.host

import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import io.github.solcott.activitytracker.data.clubs.SidebarClub
import io.github.solcott.activitytracker.data.clubs.SidebarClubs
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * The athlete's clubs for a sidebar's Your clubs (ui/ios-native-shell): an interface so the host's rules are tested without the AppView.
 */
interface ShellClubs {
    /** The clubs with their unread counts; empty until [run] first reads them. */
    val clubs: StateFlow<List<SidebarClub>>

    /** Reads the clubs and counts, and keeps the counts current, until cancelled. */
    suspend fun run()

    /** No clubs, ever. */
    object None : ShellClubs {
        override val clubs: StateFlow<List<SidebarClub>> = MutableStateFlow(emptyList())

        override suspend fun run() = Unit
    }
}

/** [ShellClubs] over the session's [SidebarClubs]. */
@ContributesBinding(SessionScope::class)
@Inject
class SidebarShellClubs(private val sidebar: SidebarClubs) : ShellClubs {
    override val clubs: StateFlow<List<SidebarClub>>
        get() = sidebar.clubs

    override suspend fun run() = sidebar.run()
}
