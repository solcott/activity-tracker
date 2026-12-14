package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.site.SiteLayout
import io.github.solcott.activitytracker.app.site.SiteSamples
import io.github.solcott.activitytracker.app.site.SiteState
import io.github.solcott.activitytracker.app.site.SiteUi
import io.github.solcott.activitytracker.app.ui.MapSheetDetent

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun DiveSiteLoaded() {
    ScreenPreview { SiteUi(SiteSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun DiveSiteStates(@PreviewParameter(DiveSiteStates::class) state: SiteState) {
    ScreenPreview { SiteUi(state) }
}

class DiveSiteStates : OtherSamples<SiteState>(SiteSamples.all)

/** Each strip open, a viewer with no dives, no conditions, and a proposed and a duplicate site with About open (DESIGN.md "Place page"). */
@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun DiveSiteStrips(@PreviewParameter(DiveSiteStripStates::class) state: SiteState) {
    ScreenPreview { SiteUi(state) }
}

class DiveSiteStripStates :
    OtherSamples<SiteState>(
        SiteSamples.variants.filterKeys { it !in setOf("renamed", "votingUnavailable", "duplicate", "cavernAbout") && it !in VENUES },
    )

private val VENUES = setOf("venueGym", "venueRecCentre", "venueNoSessions")

/**
 * A venue's page with the sheet up, light and dark (sites/venues): the steel sign with its roof tile and facility chips, Your sessions
 * here, Sports here, the sport choice and Regulars.
 */
@PreviewTest
@PreviewTallPhoneSize
@PreviewScreenVariants
@Composable
private fun VenuePage(@PreviewParameter(VenueStates::class) state: SiteState) {
    ScreenPreview { SiteLayout(state, sheet = MapSheetDetent.Full) }
}

class VenueStates : OtherSamples<SiteState>(SiteSamples.variants.filterKeys { it in VENUES })

/** A cave's sign at the sheet's lowest height, its overhead band still showing over the map (sites/cave-dive-sites). */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun CaveSiteLowest() {
    ScreenPreview { SiteLayout(SiteSamples.variants.getValue("cave"), sheet = MapSheetDetent.Peek) }
}

/** A cavern's About with the sheet up: the Access line, entry fee, permit and operator (sites/cave-dive-sites). */
@PreviewTest
@PreviewTallPhoneSize
@Composable
private fun CavernAccess() {
    ScreenPreview { SiteLayout(SiteSamples.variants.getValue("cavernAbout"), sheet = MapSheetDetent.Full) }
}

/** Left Flank with the sheet up: its Routes card after Your visits, grade bands, the style chips and All 64 routes (sites/crags). */
@PreviewTest
@PreviewTallPhoneSize
@PreviewScreenVariants
@Composable
private fun CragRoutesCard() {
    ScreenPreview { SiteLayout(SiteSamples.variants.getValue("crag"), sheet = MapSheetDetent.Full) }
}
