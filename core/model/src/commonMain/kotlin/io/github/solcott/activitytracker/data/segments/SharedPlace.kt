package io.github.solcott.activitytracker.data.segments

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.app.DiveSiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.SegmentViewBasic

/** What a shared proposal names, as the post shows it until the AppView lists it: a segment or a dive site. */
@Immutable data class SharedPlace(val segment: SegmentViewBasic? = null, val diveSite: DiveSiteViewBasic? = null)
