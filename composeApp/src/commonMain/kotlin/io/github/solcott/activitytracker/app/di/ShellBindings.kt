package io.github.solcott.activitytracker.app.di

import dev.zacsweers.metro.ContributesTo
import io.github.solcott.activitytracker.app.search.SearchHandoff
import io.github.solcott.activitytracker.data.clubs.SidebarClubs
import io.github.solcott.activitytracker.data.di.SessionScope

/**
 * What the Compose shell reads from a session beyond its screens: desktop's toolbar hands a query to Search through [searchHandoff], and
 * its panel lists [sidebarClubs].
 */
@ContributesTo(SessionScope::class)
interface ShellBindings {
    val searchHandoff: SearchHandoff
    val sidebarClubs: SidebarClubs
}

/** This session graph's [ShellBindings], on any session graph a Compose app's graph creates. */
val SessionGraph.shell: ShellBindings
    get() = this as ShellBindings
