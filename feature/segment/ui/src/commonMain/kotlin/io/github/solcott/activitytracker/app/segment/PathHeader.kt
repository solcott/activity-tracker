package io.github.solcott.activitytracker.app.segment

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.login.SignInReason
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.StripMotion
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.app.ui.mapSheetLead
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.AtUri
import kotlinx.collections.immutable.toImmutableList

/** The list's first words: who looks after the path, its conditions, its official photo and description, and the call to sign in. */
@Composable
internal fun PathHeader(state: PathState) {
    val units = LocalUnitSystem.current
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 8.dp, end = 16.dp)) {
        // Who looks after it (segments/trail-updates), under the sign.
        val lines = listOfNotNull(state.landManager, state.raceOrganizer, state.steward)
        lines.forEach { line ->
            StewardLineRow(line, onOpen = { state.eventSink(PathEvent.OpenClub(it)) }, Modifier.padding(bottom = 8.dp))
        }
        // What its segments are like now (segments/trail-reports), at the head of the list.
        // A section's flow leads it, after any official status (segments/path-page).
        if (state.showsConditions) {
            PathConditions(
                state.conditions,
                state.eventSink,
                Modifier.mapSheetLead().padding(top = if (lines.isEmpty()) 0.dp else PageRhythm.SectionGap - STEWARD_LINE_SLACK),
                flow = state.flow(LocalClock.current.now(), units),
            )
        }
        // The land manager's photo and description (segments/path-media); its numbers are on the sign.
        OfficialPhoto(state, Modifier.padding(top = PageRhythm.GroupGap))
        OfficialDescription(state, Modifier.padding(top = 12.dp, bottom = 4.dp))
        // Shared with someone who isn't signed in: the page's one call to sign in, in the header so the rows keep their indexes.
        state.signedOut?.let { viewer ->
            SignedOutPlaceCard(
                viewer,
                SignInReason.Open,
                onAsk = { reason, create -> state.eventSink(PathEvent.AskSignIn(reason, create)) },
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
    }
}

/** What the last line of who looks after it keeps under its text: its touch height's rest and the space between lines. */
private val STEWARD_LINE_SLACK = 20.dp

/** Trail details, [first] when nothing comes between it and the sign, over the filters and the sections' one toggle. */
@Composable
internal fun DetailsAndFilters(state: PathState, first: Boolean) {
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) {
        if (state.offersDetails) {
            DetailsFold(state, top = if (first) 0.dp else PageRhythm.GroupGap)
        }
        PathFilterBar(state, Modifier.padding(vertical = 8.dp))
        if (state.offersAllSections) {
            AppTextButton(
                onClick = { state.eventSink(state.allSectionsEvent) },
                Modifier.flushStart().testTag(TestTags.PATH_ALL_SECTIONS),
            ) {
                Text(PathTexts.allSections(state.allSectionsExpanded).string())
            }
        }
    }
}

/**
 * The Trail details folded to the shared summary strip (segments/trail-attributes): its title over up to three values, opening the details,
 * each group under its heading, beneath it.
 */
@Composable
private fun DetailsFold(state: PathState, top: Dp) {
    val expanded = state.detailsExpanded
    AppGroup(top = top, inset = 0.dp) {
        AppSummaryStrip(
            state.trailTitle.string(),
            state.detailsSummary()?.string().orEmpty(),
            expanded,
            onToggle = { state.eventSink(PathEvent.ToggleDetails) },
            onClickLabel = TrailTexts.toggleLabel(expanded).string(),
            rowModifier = Modifier.testTag(TestTags.PATH_DETAILS_TOGGLE),
        )
    }
    AnimatedVisibility(visible = expanded, enter = StripMotion.enter, exit = StripMotion.exit) {
        TrailDetailGroups(
            state.trailGroups().toImmutableList(),
            Modifier.padding(top = 12.dp),
            titled = false,
            onOpenSegment = { state.eventSink(PathEvent.Open(AtUri(it))) },
        )
    }
}

/** Whether the list's header row holds nothing: no steward, conditions, official media or sign-in card. */
internal val PathState.headerIsEmpty: Boolean
    get() = !showsConditions && listOfNotNull(landManager, raceOrganizer, steward, photo, signedOut).isEmpty() && paragraphs.isEmpty()
