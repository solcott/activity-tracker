package io.github.solcott.activitytracker.data.segments

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.app.SegmentViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic

/** What a shared proposal names, as the post shows it until the AppView lists it: a segment or a site. */
@Immutable data class SharedPlace(val segment: SegmentViewBasic? = null, val site: SiteViewBasic? = null)
