package io.github.solcott.activitytracker.data.sites

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.app.SiteRegularEntry

/** A Regulars page's meta: the viewer's own entry, null when they aren't on the board. */
@Immutable data class RegularsMeta(val viewer: SiteRegularEntry? = null)
