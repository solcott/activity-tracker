package io.github.solcott.activitytracker.app.record

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.activitylist.EffortPicture
import io.github.solcott.activitytracker.app.detail.ActivityCharts
import io.github.solcott.activitytracker.app.detail.ActivityPageContent
import io.github.solcott.activitytracker.app.detail.AvgMaxTable
import io.github.solcott.activitytracker.app.detail.DetailSection
import io.github.solcott.activitytracker.app.detail.Figure
import io.github.solcott.activitytracker.app.detail.HeroRow
import io.github.solcott.activitytracker.app.detail.ITEM_GAP
import io.github.solcott.activitytracker.app.detail.MetricCard
import io.github.solcott.activitytracker.app.detail.MetricCardUi
import io.github.solcott.activitytracker.app.detail.StartLine
import io.github.solcott.activitytracker.app.detail.StatsList
import io.github.solcott.activitytracker.app.detail.TrainingLoadCard
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ActivityForm
import io.github.solcott.activitytracker.app.ui.ActivityFormSport
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.CategoryLock
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MOSAIC_TILE_SHAPE
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.chart.EffortPictureHead
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.lexicon.app.DetailCategory
import kotlinx.collections.immutable.ImmutableList

/**
 * A single file before saving (ui/card-pages, Importing a file): a From card naming the file, its device and start, then the notices that
 * change what's saved (its time zone, a duplicate, the activity a recording is added to, the trim offered), all above the shared form.
 */
@Composable
internal fun PreviewContent(state: ImportActivityState, preview: ImportPreview) {
    Column(verticalArrangement = Arrangement.spacedBy(ITEM_GAP)) {
        FromCard(preview, state.shared, state.page?.start)
        preview.clock?.let { clock ->
            TimeZoneNotice(clock, { state.eventSink(ImportActivityEvent.TimeZoneChanged(it)) }, enabled = !state.saving)
        }
        PreviewDuplicate(state, preview)
        state.addingTo?.let {
            AddingTo(it, tooFar = state.tooFarFromTarget)
            CompareStrip(DuplicateCompareTexts.compareWith(it), { state.eventSink(ImportActivityEvent.OpenCompare(0)) })
        }
        state.trim?.let { TrimOfferRow(it, onClick = { state.eventSink(ImportActivityEvent.Trim) }, enabled = !state.saving) }
    }
}

/** Where the activity comes from: the file, the device that recorded it and when it started. */
@Composable
private fun FromCard(preview: ImportPreview, shared: SharedImport?, start: Figure?) {
    AppCard(Modifier.fillMaxWidth().testTag(ImportTags.FROM)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(ImportActivityTexts.fromTitle.string(), style = MaterialTheme.typography.bodyLarge)
            Text(
                ImportActivityTexts.fromLine(preview, shared).string(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StartLine(start)
        }
    }
}

/**
 * The shared activity form for the file read: its map (the kept stretch over the cut while a trim is chosen) over its figures, Photos, and
 * the sport, title and description, gear and who sees it strips; a recording added to an activity takes that activity's visibility.
 */
@Composable
internal fun ImportForm(state: ImportActivityState, preview: ImportPreview) {
    val details = state.details ?: return
    val kept = state.trimKept
    ActivityForm(
        title = state.title,
        titlePlaceholder = state.defaultTitle?.let(ImportActivityTexts::defaultTitle),
        details = details,
        sport =
            ActivityFormSport(LabelText.activityType(state.type.selected), type = state.type.selected) {
                ActivityTypePicker(state.type, enabled = !state.saving)
            },
        map =
            preview.polyline?.let { line -> { ActivityMap(line, gaps = preview.polylineGaps, highlight = kept, cut = kept != null) } }
                ?: importPicture(state.page)?.let { picture -> { ImportPicture(picture) } },
        figureFields = state.page?.hero?.takeIf { it.isNotEmpty() }?.let { hero -> { HeroRow(hero) } },
        gear = state.gear,
        visibility = state.visibility.takeIf { !state.addsRecording },
        enabled = !state.saving,
    )
}

/** The effort picture the activity will open with once saved, when it has no route (feed/effort-pictures); null with none. */
@Composable
private fun importPicture(page: ActivityPageContent?): EffortPicture? {
    val units = LocalUnitSystem.current
    return remember(page?.pictured, units) { page?.picture(units) }
}

@Composable
private fun ImportPicture(picture: EffortPicture) {
    EffortPictureHead(picture, IMPORT_CHART_HEIGHT, shape = MOSAIC_TILE_SHAPE)
}

private val IMPORT_CHART_HEIGHT = 120.dp

/** What the activity's page will show beyond the form once saved: the map's lock, the training load, its cards and stats. */
@Composable
internal fun PreviewRest(page: ActivityPageContent?, medium: Boolean) {
    page ?: return
    Column(verticalArrangement = Arrangement.spacedBy(ITEM_GAP)) {
        page.mapMark?.let { CategoryLock(DetailCategory.MAP, it) }
        if (medium) AvgMaxTable(page.avgMax)
        TrainingLoadCard(page.trainingLoad)
        page.charts?.let { charts -> PreviewCards(page.cards, charts, columns = if (medium) 2 else 1) }
        StatsList(page.stats, columns = if (medium) 2 else 1)
    }
}

/** The test tags of the import screen's parts. */
object ImportTags {
    const val FROM = "import_from"
}

/** What the activity's page will show once saved ([page], a spinner until it's built): its start, hero, map, cards and stats. */
@Composable
internal fun PreviewPage(preview: ImportPreview, page: ActivityPageContent?, medium: Boolean, kept: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(ITEM_GAP)) {
        if (page == null) {
            AppProgressIndicator()
            return@Column
        }
        StartLine(page.start)
        HeroRow(page.hero)
        // A trim chosen before saving shows as the trim screen shows it: the cut dashed, the kept part over it (feed/activity-trim).
        val line = preview.polyline
        if (line != null) ActivityMap(line, gaps = preview.polylineGaps, highlight = kept, cut = kept != null)
        else importPicture(page)?.let { ImportPicture(it) }
        PreviewRest(page, medium)
    }
}

/** The metric cards, [columns] to a row; laps and the other tables take a row of their own. */
@Composable
private fun PreviewCards(cards: ImmutableList<MetricCard>, charts: ActivityCharts, columns: Int) {
    val rows = mutableListOf<List<MetricCard>>()
    for (card in cards) {
        val last = rows.lastOrNull()
        if (last != null && fitsBeside(last, card, columns)) rows[rows.lastIndex] = last + card else rows += listOf(card)
    }
    rows.forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(ITEM_GAP)) {
            row.forEach {
                val modifier = if (it.section in TABLE_SECTIONS) Modifier.fillMaxWidth() else Modifier.weight(1f)
                MetricCardUi(it, charts, modifier)
            }
            if (row.none { it.section in TABLE_SECTIONS }) repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
        }
    }
}

/** Whether [card] can join [row]: neither is a table, which takes a row of its own, and the row has room. */
private fun fitsBeside(row: List<MetricCard>, card: MetricCard, columns: Int): Boolean =
    row.size < columns && card.section !in TABLE_SECTIONS && row.none { it.section in TABLE_SECTIONS }

private val TABLE_SECTIONS = setOf(DetailSection.Laps, DetailSection.Legs, DetailSection.Lengths, DetailSection.Sets)

/** The activity a recording is added to, and why it can't be when the file starts too far from it. */
@Composable
private fun AddingTo(target: ExistingActivityPreview, tooFar: Boolean, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(ImportActivityTexts.addingTo(target).string(), style = MaterialTheme.typography.bodyMedium)
        if (tooFar) {
            Text(
                ImportActivityTexts.tooFar.string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
