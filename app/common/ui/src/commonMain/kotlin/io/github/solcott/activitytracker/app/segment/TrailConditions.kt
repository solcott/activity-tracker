package io.github.solcott.activitytracker.app.segment

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.media.PhotoLabels
import io.github.solcott.activitytracker.app.mentions.mentionString
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.BlurCover
import io.github.solcott.activitytracker.app.ui.BlurredMedia
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppButtonRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.handCursor
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.steward_change_status
import io.github.solcott.activitytracker.composeApp.resources.trail_add_photos
import io.github.solcott.activitytracker.composeApp.resources.trail_conditions_title
import io.github.solcott.activitytracker.composeApp.resources.trail_report_conditions
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

// What a segment is like now (segments/trail-reports): the Segment page's Conditions card and the pieces the Trail page, the reports list
// and the sheets share with it: condition chips and photo thumbnails.

/**
 * The Conditions card: its title (opening every report) with the count once read; the lead tag large, Closed in the error colour with its
 * icon, and its riders line; the other tags as chips; the newest note; or, with nothing current, that there's nothing and the last report.
 * Then the photo strip with "+13" over its last one and See all, the question for a recent rider, and Report conditions and Add photos.
 */
@Suppress("CyclomaticComplexMethod") // Each part of the card shows only when the card has it.
@Composable
fun ConditionsCard(
    card: ConditionsCard,
    send: (ReportEvent) -> Unit,
    modifier: Modifier = Modifier,
    onOpenWorkday: (String) -> Unit = {},
) {
    AppCard(modifier.fillMaxWidth().testTag(CONDITIONS_CARD_TAG)) {
        // The title row is the card's header, so it fills the card on hover (DESIGN.md "Card rows"); the rest pads itself.
        Column {
            val header = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            Row(
                if (card.opensReports)
                    header
                        .highlight(placement = HighlightPlacement.Fill)
                        .clickable(role = Role.Button) { send(ReportEvent.OpenReports) }
                        .highlightInset(placement = HighlightPlacement.Fill)
                else header.padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(Res.string.trail_conditions_title), Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
                card.count?.let {
                    Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (card.opensReports) PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant, size = 20.dp)
            }
            Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // A trail organization's word leads (segments/trail-updates); the land manager's band stays unless the steward's lines
                // carry it.
                card.steward?.let { StewardCardBlock(it, onOpenWorkday) }
                card.official?.let { OfficialBand(it) }
                // Under a steward's word the riders' lead steps down to a title, so the band stays the card's headline (DESIGN.md "The One
                // Authority Rule").
                card.lead
                    ?.takeIf { card.leadLine != null }
                    ?.let { lead ->
                        Lead(lead, card.closed, card.leadLine, quiet = card.quietLead)
                    }
                // A water spot's cells, one per group, and whose word they are (sites/water-spots).
                if (card.hasCells) {
                    ConditionCells(card.cells)
                    card.leadLine?.let {
                        Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                card.empty?.let { empty ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(empty.string(), style = MaterialTheme.typography.titleSmall)
                        card.emptyDetail?.let {
                            Text(
                                it.string(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                if (card.tags.isNotEmpty() && card.empty == null) {
                    FlexBox(
                        config = {
                            wrap(FlexWrap.Wrap)
                            gap(8.dp)
                        },
                    ) {
                        card.tags.forEach { ConditionChip(it) }
                    }
                }
                card.note?.let { note ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(mentionString(note.text), style = MaterialTheme.typography.bodyMedium)
                        Text(
                            note.byline.string(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (card.photos.isNotEmpty()) {
                    // See all sits close under the strip it opens.
                    Column {
                        PhotoStrip(card.photos, card.morePhotos, onOpen = { send(ReportEvent.OpenPhoto(it)) })
                        card.seeAll?.let { seeAll -> AppTextButton(onClick = { send(ReportEvent.OpenPhoto(0)) }) { Text(seeAll.string()) } }
                    }
                }
                card.ask?.let { Text(it.string(), style = MaterialTheme.typography.bodyLarge) }
                if (card.offersReport || card.offersStatus) {
                    // Side by side while every label fits its share, else stacked: a label never wraps.
                    AppButtonRow {
                        if (card.offersReport) {
                            AppButton(onClick = { send(ReportEvent.Open) }) {
                                Text(stringResource(Res.string.trail_report_conditions), maxLines = 1)
                            }
                        }
                        if (card.offersStatus) {
                            AppSecondaryButton(onClick = { send(ReportEvent.OpenStatus) }) {
                                Text(stringResource(Res.string.steward_change_status), maxLines = 1)
                            }
                        }
                        if (card.offersReport && card.offersAddPhotos) {
                            AppSecondaryButton(onClick = { send(ReportEvent.OpenAddPhotos) }) {
                                Text(stringResource(Res.string.trail_add_photos), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * A water spot's Conditions cells (sites/water-spots): a row of equal cells parted by hairlines, each its group's label over the lead
 * answer (a dash when nobody gave one) and how many named it, read as one element ("Size, Waist–chest, from 3").
 */
@Composable
fun ConditionCells(cells: ImmutableList<ConditionCell>, modifier: Modifier = Modifier) {
    val units = LocalUnitSystem.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val line = MaterialTheme.colorScheme.outlineVariant
    Column(modifier.fillMaxWidth().testTag(CONDITION_CELLS_TAG)) {
        HorizontalDivider(color = line)
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).padding(top = 8.dp)) {
            cells.forEachIndexed { index, cell ->
                if (index > 0) VerticalDivider(Modifier.fillMaxHeight(), color = line)
                val spoken = cell.spoken(units).string()
                Column(
                    Modifier.weight(1f).padding(start = if (index > 0) 8.dp else 0.dp, end = 4.dp).clearAndSetSemantics {
                        contentDescription = spoken
                    },
                ) {
                    Text(cell.label.string(), style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1)
                    Text(
                        // Break a range ("Waist–chest") only after its dash, never inside a word.
                        cell.shown(units).string().replace("–", "–\u200B"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                    )
                    cell.countText?.let { Text(it.string(), style = MaterialTheme.typography.labelSmall, color = muted) }
                }
            }
        }
    }
}

/** Where tests find a water spot's cells. */
const val CONDITION_CELLS_TAG = "conditionCells"

/**
 * What the land manager says (segments/official-trail-status), as a band of its own above the riders' word: closed in the error container
 * behind the closed icon, open one tonal step up behind the check. One element to a screen reader.
 */
@Composable
fun OfficialBand(band: OfficialStatusBand, modifier: Modifier = Modifier) {
    StatusBand(band.title, band.detail, band.closed, detailTinted = true, modifier = modifier.testTag(OFFICIAL_BAND_TAG))
}

/**
 * A status band (an official status or a steward's line): [title] over [detail], closed in the error container behind the closed icon, open
 * one tonal step up behind the check; [detailTinted] draws the detail in the band's error colour while closed. One element to a screen
 * reader.
 */
@Composable
fun StatusBand(title: AppText, detail: AppText?, closed: Boolean, detailTinted: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {},
        shape = BAND_SHAPE,
        color = if (closed) colors.errorContainer else colors.surfaceContainerHigh,
        contentColor = if (closed) colors.onErrorContainer else colors.onSurface,
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PlatformIcon(
                if (closed) AppIcon.Closed else AppIcon.Check,
                null,
                tint = if (closed) colors.onErrorContainer else colors.onSurfaceVariant,
                size = 20.dp,
            )
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title.string(), style = MaterialTheme.typography.titleSmall)
                detail?.let {
                    Text(
                        it.string(),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (closed && detailTinted) colors.onErrorContainer else colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The lead tag in large type, Closed in the error colour behind its icon, over its riders line. */
@Composable
private fun Lead(lead: AppText, closed: Boolean, line: AppText?, quiet: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val color = if (closed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            if (closed) PlatformIcon(AppIcon.Closed, null, tint = color, size = if (quiet) 20.dp else 24.dp)
            val style = if (quiet) MaterialTheme.typography.titleMedium else MaterialTheme.typography.headlineSmall
            Text(lead.string(), style = style, color = color)
        }
        line?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/**
 * A condition as a chip: neutral and tonal, since trail-sign colours are for ratings alone; [closed] takes the error container with the
 * closed icon, so it reads without colour too.
 */
@Composable
fun ConditionChip(text: AppText, modifier: Modifier = Modifier, closed: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier,
        shape = CHIP_SHAPE,
        color = if (closed) colors.errorContainer else colors.surfaceContainerHigh,
        contentColor = if (closed) colors.onErrorContainer else colors.onSurfaceVariant,
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (closed) PlatformIcon(AppIcon.Closed, null, size = 14.dp)
            Text(text.string(), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/**
 * Up to four photos in a row of squares, [more] ("+13") over the last; a tap opens the one tapped ([onOpen] with its index), or first
 * reveals one blurred behind its label.
 */
@Composable
fun PhotoStrip(
    photos: ImmutableList<PhotoThumb>,
    more: AppText?,
    onOpen: ((Int) -> Unit)?,
    modifier: Modifier = Modifier,
    count: Int = TrailReportTexts.STRIP,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        photos.take(count).forEachIndexed { index, photo ->
            val last = index == count - 1
            PhotoThumbTile(
                photo,
                onOpen = onOpen?.let { open -> { open(index) } },
                Modifier.weight(1f).aspectRatio(1f),
                cover = more?.takeIf { last },
            )
        }
        // Keeps a short strip's tiles the size a full one's are.
        repeat(count - photos.size.coerceAtMost(count)) { Box(Modifier.weight(1f)) }
    }
}

/**
 * A photo thumbnail that opens on a tap (none without [onOpen]): blurred behind its label's reason until tapped once, with [cover] ("+13")
 * drawn over it.
 */
@Composable
fun PhotoThumbTile(photo: PhotoThumb, onOpen: (() -> Unit)?, modifier: Modifier = Modifier, cover: AppText? = null) {
    var revealed by remember(photo.url) { mutableStateOf(false) }
    BlurredMedia(
        photo.blur,
        revealed,
        onReveal = { revealed = true },
        modifier.clip(THUMB_SHAPE).background(MaterialTheme.colorScheme.surfaceVariant),
        cover = BlurCover.Thumbnail,
    ) {
        AsyncImage(
            photo.url,
            contentDescription = PhotoLabels.of(photo.alt).string(),
            modifier =
                Modifier.fillMaxSize()
                    .then(if (onOpen != null) Modifier.clickable(role = Role.Image, onClick = onOpen).handCursor() else Modifier),
            contentScale = ContentScale.Crop,
        )
        if (cover != null && (photo.blur == null || revealed)) {
            Box(
                Modifier.fillMaxSize()
                    .background(Color.Black.copy(alpha = COVER_ALPHA))
                    .then(if (onOpen != null) Modifier.clickable(role = Role.Button, onClick = onOpen) else Modifier),
                Alignment.Center,
            ) {
                Text(cover.string(), style = MaterialTheme.typography.titleMedium, color = Color.White)
            }
        }
    }
}

/** Where a test finds an official status band. */
const val OFFICIAL_BAND_TAG = "official-band"

private val BAND_SHAPE = RoundedCornerShape(8.dp)

/** Where a test finds the Conditions card. */
const val CONDITIONS_CARD_TAG = "conditions-card"

val THUMB_SHAPE = RoundedCornerShape(8.dp)
private val CHIP_SHAPE = RoundedCornerShape(8.dp)
private const val COVER_ALPHA = 0.45f
