package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.browse.BrowseMark
import io.github.solcott.activitytracker.app.divesite.DiveSiteBrowseSamples
import io.github.solcott.activitytracker.app.divesite.DiveSiteBrowseTexts
import io.github.solcott.activitytracker.app.segment.SegmentBrowseSamples
import io.github.solcott.activitytracker.app.segment.SegmentBrowseTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.BrowseSelectionCard
import io.github.solcott.activitytracker.app.ui.PlaceRow
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.lazyCardRow
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.app.currentName

/**
 * The shared place row (DESIGN.md, Place row): browse's rows with their swatch and distance as value over unit, the selected one marked,
 * and a dive site with its ring.
 */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun PlaceRows() {
    val units = UnitSystem.Metric
    ComponentPreview {
        Column {
            val runs = SegmentBrowseSamples.runs.take(3)
            runs.forEachIndexed { index, run ->
                PlaceRow(
                    SegmentBrowseTexts.name(run.row),
                    SegmentBrowseTexts.line(run, units),
                    Modifier.lazyCardRow(first = index == 0, last = false)
                        .highlight(selected = index == 1, placement = HighlightPlacement.Fill)
                        .highlightInset(placement = HighlightPlacement.Fill),
                    mark = BrowseMark.Line(run.row.rating),
                    value = SegmentBrowseTexts.awayParts(run.metersAway, units),
                )
            }
            val site = DiveSiteBrowseSamples.sites.first()
            PlaceRow(
                AppText.written(site.site.currentName),
                DiveSiteBrowseTexts.line(site.site, units),
                Modifier.lazyCardRow(first = false, last = true)
                    .highlight(selected = false, placement = HighlightPlacement.Fill)
                    .highlightInset(placement = HighlightPlacement.Fill),
                mark = BrowseMark.Site,
                value = DiveSiteBrowseTexts.awayParts(site.metersAway, units),
            )
        }
    }
}

/** The card a map browse selection pins (DESIGN.md, Map browse): a trail's, with Length, Segments and Away, and Open trail. */
@PreviewTest
@PreviewComponentVariants
@Composable
private fun BrowseSelectionCards() {
    ComponentPreview { BrowseSelectionCard(SegmentBrowseSamples.selectedTrail.selection(UnitSystem.Metric), onClear = {}, onOpen = {}) }
}
