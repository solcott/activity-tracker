package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.path_photos_title
import io.github.solcott.activitytracker.composeApp.resources.trail_conditions_title
import io.github.solcott.activitytracker.lexicon.AtUri
import org.jetbrains.compose.resources.stringResource

/**
 * The Trail page's Conditions card (segments/trail-reports): how many of its segments have reports, each of them (closed ones first) with
 * its lead tags and riders, opening that segment, then the trail's newest photos with the total. A whitewater section's [flow] follows its
 * official status and leads the rest (segments/path-page); a section with nothing else still has the card, for its flow.
 */
@Composable
internal fun PathConditions(
    card: PathConditionsCard?,
    send: (PathEvent) -> Unit,
    modifier: Modifier = Modifier,
    flow: RiverFlowBlock? = null,
) {
    AppGroup(
        modifier.testTag(PATH_CONDITIONS_TAG),
        stringResource(Res.string.trail_conditions_title),
        help = card?.summary?.string(),
        top = 0.dp,
        inset = 0.dp,
    ) {
        ConditionsCardBody(card ?: NO_CONDITIONS, send, flow)
    }
}

/** A section's card with nothing but its flow. */
private val NO_CONDITIONS = PathConditionsCard(summary = null)

@Composable
private fun ConditionsCardBody(card: PathConditionsCard, send: (PathEvent) -> Unit, flow: RiverFlowBlock?) {
    Column {
        ConditionsLead(card, send, flow)
        card.segments.forEachIndexed { index, row ->
            if (index > 0) AppStripDivider()
            Row(
                Modifier.fillMaxWidth()
                    .highlight(placement = HighlightPlacement.Row)
                    .clickable { send(PathEvent.Open(AtUri(row.uri))) }
                    .highlightInset(placement = HighlightPlacement.Row),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(Modifier.weight(1f)) {
                    Text(row.name, style = MaterialTheme.typography.bodyLarge)
                    row.officialClosed?.let { OfficialClosedLine(it) }
                    row.stewardClosed?.let { OfficialClosedLine(it) }
                    row.riders?.let {
                        Text(
                            it.string(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                row.lead?.let { ConditionChip(it, closed = row.ridersClosed) }
            }
        }
        if (card.photos.isNotEmpty()) {
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(Res.string.path_photos_title), style = MaterialTheme.typography.labelLarge)
                Column {
                    PhotoStrip(
                        card.photos,
                        card.morePhotos,
                        onOpen = { send(PathEvent.OpenPhoto(it)) },
                        count = PathConditionsTexts.STRIP,
                    )
                    card.seeAll?.let {
                        AppTextButton(onClick = { send(PathEvent.OpenPhoto(0)) }, Modifier.flushStart()) { Text(it.string()) }
                    }
                }
            }
        }
    }
}

/** What leads the card: the steward's word, the official status, then a section's flow (segments/path-page). */
@Composable
private fun ConditionsLead(card: PathConditionsCard, send: (PathEvent) -> Unit, flow: RiverFlowBlock?) = Column {
    card.steward?.let { steward ->
        StewardCardBlock(
            steward,
            onOpenWorkday = { send(PathEvent.OpenWorkday(it)) },
            Modifier.padding(bottom = 12.dp),
        )
    }
    card.official?.let { OfficialBand(it, Modifier.padding(bottom = 12.dp)) }
    // A section's flow, after any official status and before its reports (segments/path-page).
    flow?.let { RiverFlowBlock(it, Modifier.padding(bottom = 12.dp)) }
}

/** "Closed by Draper City" under a row's name, in the error colour behind the closed icon, so it reads without colour too. */
@Composable
private fun OfficialClosedLine(text: AppText) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        PlatformIcon(AppIcon.Closed, null, tint = MaterialTheme.colorScheme.error, size = 14.dp)
        Text(text.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

/** Where a test finds the Trail page's Conditions card. */
internal const val PATH_CONDITIONS_TAG = "path-conditions"
