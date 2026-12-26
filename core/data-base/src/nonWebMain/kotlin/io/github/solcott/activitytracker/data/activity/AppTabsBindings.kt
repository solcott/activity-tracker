package io.github.solcott.activitytracker.data.activity

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

@ContributesTo(AppScope::class)
@BindingContainer
object AppTabsBindings {
    /** One process holds the database: a phone's background job runs in the app's own. */
    @Provides fun tabs(): AppTabs = OneTab
}
