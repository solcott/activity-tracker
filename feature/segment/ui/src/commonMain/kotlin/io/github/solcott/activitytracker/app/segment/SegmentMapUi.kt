package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.amenity.AmenityRow
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.AmenityOpenLines
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.PlaceRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.LocalShowsFooter
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * The segment's line on a map the viewer pans, zooms and recenters, left with back, over a card of its first three figures and then its
 * data credit (segments/segment-map-viewer), so nothing is laid over the line. Its amenities' discs show from street zoom
 * (places/amenities); a tapped one takes the figures' place, the card holding only its row with its open lines and Directions and the
 * credit moving under the card.
 */
@CircuitInject(SegmentMapScreen::class, SessionScope::class)
@Composable
fun SegmentMapUi(state: SegmentMapState, modifier: Modifier = Modifier) {
    // A full-window map: no site footer under it (ui/web-shell).
    CompositionLocalProvider(LocalShowsFooter provides false) {
        val retry = { state.eventSink(SegmentMapEvent.Retry) }
        AppScaffold(
            modifier = modifier,
            topBar = { AppTopBar(state.content.data?.name.orEmpty(), onBack = { state.eventSink(SegmentMapEvent.Back) }) },
        ) { padding ->
            ContentStateLayout(state.content, UiError.Kind.LoadSegment, onRetry = retry, contentPadding = padding) { content ->
                val figures = state.figures(LocalUnitSystem.current)
                val credit = content?.credit
                Column(Modifier.fillMaxSize().padding(padding)) {
                    // The map takes the page above its card, the credit in the card rather than over the line
                    // (segments/segment-map-viewer).
                    Box(Modifier.fillMaxWidth().weight(1f)) {
                        content?.polyline?.let { line ->
                            // A height clamps to the box it is in, so this fills it.
                            val amenities = state.amenities
                            ActivityMap(
                                line,
                                Modifier.fillMaxSize(),
                                height = Dp.Infinity,
                                interactive = true,
                                // The segment's amenities (places/amenities): a disc pins it in the card, a tap elsewhere unpins it.
                                marks = amenities?.marks ?: persistentListOf(),
                                onMark = { id -> amenities?.let { it.eventSink(it.markEvent(id)) } },
                                onMapTap = amenities?.let { { it.eventSink(it.closeEvent) } },
                            )
                        }
                        RefreshStatus(
                            state.content,
                            UiError.Kind.LoadSegment,
                            onRetry = retry,
                            Modifier.align(Alignment.TopCenter).padding(8.dp),
                        )
                    }
                    val pinned = state.pinnedAmenity
                    val creditLines = credit?.let { SegmentCreditTexts.lines(it).toImmutableList() }
                    if (pinned != null) {
                        // The amenity tapped, in place of the figures (places/amenities): the card holds its row, open lines and
                        // Directions alone, and the page's credit goes under it.
                        AppCard(Modifier.padding(16.dp).testTag(TestTags.MAP_FIGURES)) { PinnedAmenity(pinned, Modifier.padding(16.dp)) }
                        creditLines?.let { lines ->
                            Column(Modifier.padding(start = 32.dp, end = 32.dp, bottom = 16.dp)) { CreditLines(lines) }
                        }
                    } else if (figures.isNotEmpty() || creditLines != null) {
                        AppCard(Modifier.padding(16.dp).testTag(TestTags.MAP_FIGURES)) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (figures.isNotEmpty()) {
                                    Row(Modifier.fillMaxWidth()) {
                                        for (figure in figures) {
                                            Column(Modifier.weight(1f)) {
                                                AppStat(figure.value.string(), figure.label.string())
                                                figure.detail?.let {
                                                    Text(
                                                        it.string(),
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                        repeat(MAP_FIGURES - figures.size) { Spacer(Modifier.weight(1f)) }
                                    }
                                }
                                creditLines?.let { CreditLines(it) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** An amenity pinned on the enlarged map: its place row, then its open lines, source and Directions. */
@Composable
private fun PinnedAmenity(row: AmenityRow, modifier: Modifier = Modifier) {
    val spoken = row.spoken.string()
    Column(modifier) {
        PlaceRow(
            row.title,
            row.line,
            Modifier.clearAndSetSemantics { contentDescription = spoken },
            mark = BrowseMark.Amenity(row.glyph),
            value = row.value,
            control = row.end?.let { end -> { Text(end.string(), style = MaterialTheme.typography.titleSmall) } },
        )
        AmenityOpenLines(row, Modifier.padding(top = 4.dp))
    }
}

/** The card's thirds, kept even when a segment lacks a figure. */
private const val MAP_FIGURES = 3
