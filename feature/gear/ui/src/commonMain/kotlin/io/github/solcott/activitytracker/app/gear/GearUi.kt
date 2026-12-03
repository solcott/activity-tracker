package io.github.solcott.activitytracker.app.gear

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.AudienceMark
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.activityItems
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppCardColors
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.gear_ledger_by_sport
import io.github.solcott.activitytracker.composeApp.resources.gear_not_found
import io.github.solcott.activitytracker.composeApp.resources.gear_page_activities
import io.github.solcott.activitytracker.composeApp.resources.gear_page_by_year
import io.github.solcott.activitytracker.composeApp.resources.gear_page_edit
import io.github.solcott.activitytracker.composeApp.resources.gear_page_no_activities
import io.github.solcott.activitytracker.composeApp.resources.gear_retired
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * A gear item's page (gear/gear-usage, gear/gear-redesign): who it is, the ledger card led by its main total, its years as bars and its
 * sports as rows, what is on it now (or what it is mounted on), the owner's collections and links under Yours only, then the activities
 * counted, newest first. From Expanded the identity, By sport, On it now and Yours only stand in the 400dp side pane beside the ledger, the
 * years and the activities, once the item has usage or anything mounted (DESIGN.md "Wide windows").
 */
@CircuitInject(GearScreen::class, SessionScope::class)
@Composable
fun GearUi(state: GearState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(GearEvent.Retry) }
    // The year whose share the hero's note names (DESIGN.md "Year bars"): UI state, never saved; -1 while none is.
    var selectedYear by rememberSaveable(state.page?.gear?.uri?.value) { mutableIntStateOf(NO_YEAR) }
    WithWindowWidth(modifier) { width ->
        val paned = width == WindowWidth.Expanded && state.page?.let(::hasPaneContent) == true
        ListScreen(
            title = state.title,
            onBack = { state.eventSink(GearEvent.Back) },
            content = state.content,
            errorKind = UiError.Kind.LoadGearItem,
            onRetry = retry,
            canLoadMore = !state.notFound && state.activities.canLoadMore,
            onLoadMore = { state.eventSink(GearEvent.LoadMore) },
            verticalPadding = 12.dp,
            actions = {
                if (state.showsEdit) {
                    AppTextButton(onClick = { state.eventSink(GearEvent.Edit) }) { Text(stringResource(Res.string.gear_page_edit)) }
                }
            },
            notFound = if (state.notFound) stringResource(Res.string.gear_not_found) else null,
            sidePane = if (paned) ({ page -> PaneContent(state, page) }) else null,
        ) { page ->
            pageItems(state, page, paned, selectedYear, { selectedYear = if (selectedYear == it) NO_YEAR else it }, retry)
        }
    }
    if (!state.notFound) MountDialogs(state)
}

private const val NO_YEAR = -1

/** Whether the item has anything for a side pane beside its ledger: usage, or something mounted on it or it on something. */
private fun hasPaneContent(page: GearPage): Boolean =
    page.usage.totals.activities > 0 || page.usage.starting != null || page.components.isNotEmpty() || page.mounts.isNotEmpty()

@Suppress("LongParameterList") // The page, whether it has a pane, and the selected year with its toggle and Retry.
private fun LazyListScope.pageItems(
    state: GearState,
    page: GearPage,
    paned: Boolean,
    selectedYear: Int,
    onSelectYear: (Int) -> Unit,
    onRetry: () -> Unit,
) {
    item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadGearItem, onRetry) }
    if (!paned) item(key = "identity") { Identity(page) }
    item(key = "ledger") {
        val ledger = rememberLedger(page)
        LedgerCard(ledger, selectedYear, Modifier.padding(top = if (paned) 0.dp else 16.dp))
    }
    item(key = "years") {
        val ledger = rememberLedger(page)
        if (ledger.showsYears) YearBars(ledger, selectedYear, onSelectYear)
    }
    if (!paned) {
        item(key = "sports") { SportsCard(rememberLedger(page)) }
        item(key = "components") { ComponentCards(state, page) }
        errorItem(state.componentsError, key = "components-error")
        item(key = "yours-only") { YoursOnlyCard(state) }
    }
    item(key = "activities-header") {
        AppSectionHeader(stringResource(Res.string.gear_page_activities), Modifier.padding(top = 24.dp))
    }
    errorItem(state.activitiesError, key = "action-error")
    activityItems(
        state.activities.items.toImmutableList(),
        state.viewerDid,
        authorClickable = state.authorClickable,
        state.revealed,
        gap = ACTIVITY_GAP,
    ) {
        state.eventSink(GearEvent.Activity(it))
    }
    pagedFooter(state.activities, UiError.Kind.LoadGearActivities, onRetry = onRetry) {
        Text(
            stringResource(Res.string.gear_page_no_activities),
            Modifier.padding(vertical = 12.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The side pane of a wide window: the photo at the pane's width, the identity lines, By sport, On it now and Yours only. */
@Composable
private fun PaneContent(state: GearState, page: GearPage) {
    Column {
        Identity(page, wide = true)
        SportsCard(rememberLedger(page))
        ComponentCards(state, page)
        state.componentsError?.let { ErrorText(it, Modifier.padding(vertical = 8.dp)) }
        YoursOnlyCard(state)
    }
}

@Composable
private fun rememberLedger(page: GearPage): GearLedger {
    val units = LocalUnitSystem.current
    return remember(page, units) { GearLedger.of(page, units) }
}

/**
 * Who the item is: its 96dp photo (the pane's width in a wide window), or its type's icon on a tile; the name; maker · kind; the owner's
 * audience mark and Retired as a small badge.
 */
@Composable
private fun Identity(page: GearPage, wide: Boolean = false) {
    val gear = page.gear
    val photo =
        @Composable { photoModifier: Modifier ->
            Box(photoModifier.clip(RoundedCornerShape(12.dp)).background(AppCardColors.tile), contentAlignment = Alignment.Center) {
                val url = gear.photo
                if (url != null) {
                    AsyncImage(url, contentDescription = null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    ActivityTypeIcon(
                        ActivityType(GearTexts.iconSport(gear.type)),
                        Modifier.size(36.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    val lines =
        @Composable { linesModifier: Modifier ->
            Column(linesModifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(gear.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    GearPageTexts.identityLine(gear).string(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Marks(page)
            }
        }
    // The pane leads with the photo at its width; with none, the type's tile stays beside the name, as on a phone, so an empty
    // placeholder doesn't push By sport and On it now down.
    if (wide && gear.photo != null) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            photo(Modifier.fillMaxWidth().aspectRatio(PANE_PHOTO_RATIO))
            lines(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            photo(Modifier.size(96.dp))
            lines(Modifier.weight(1f))
        }
    }
}

/** The owner's audience mark and Retired, when either shows. */
@Composable
private fun Marks(page: GearPage) {
    val visibility = page.visibility.takeIf { page.isOwner }
    if (visibility == null && !page.retired) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        visibility?.let {
            AudienceMark(
                VisibilityTexts.mark(it).string(),
                VisibilityTexts.markDescription(it).string(),
                VisibilityTexts.markIcon(it),
            )
        }
        if (page.retired) MarkBadge(stringResource(Res.string.gear_retired))
    }
}

/**
 * The ledger card, with no heading: the main total at display size over its note (the selected year's share while one is), the three
 * figures in thirds, then the rest as label-and-value rows (DESIGN.md "Stat Block").
 */
@Composable
private fun LedgerCard(ledger: GearLedger, selectedYear: Int, modifier: Modifier = Modifier) {
    AppCard(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            AppStat(
                ledger.hero.string(),
                ledger.yearNoteAt(selectedYear).string(),
                valueStyle = MaterialTheme.typography.displaySmall,
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ledger.figures.forEach { AppStat(it.value.string(), it.label.string(), Modifier.weight(1f)) }
            }
            if (ledger.table.isNotEmpty()) {
                Column {
                    ledger.table.forEach { figure ->
                        AppStripDivider()
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 10.dp).semantics(mergeDescendants = true) {},
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                figure.label.string(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(figure.value.string(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }
}

/**
 * By year (DESIGN.md "Year bars"): a violet bar per year sized against the busiest, the year and its value under it; tapping one names its
 * share under the hero until it is tapped again. Each bar is one control, read as its description.
 */
@Composable
private fun YearBars(ledger: GearLedger, selected: Int, onSelect: (Int) -> Unit) {
    HeadedCard(stringResource(Res.string.gear_page_by_year)) {
        Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ledger.years.forEachIndexed { index, bar ->
                val description = bar.spoken.string()
                val isSelected = index == selected
                Column(
                    Modifier.weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(index) })
                        .semantics(mergeDescendants = true) { contentDescription = description },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(Modifier.fillMaxWidth().height(BAR_HEIGHT), contentAlignment = Alignment.BottomCenter) {
                        Box(
                            Modifier.fillMaxWidth(BAR_WIDTH)
                                .fillMaxHeight(bar.fraction.coerceIn(MIN_BAR, 1f))
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                    val muted = MaterialTheme.colorScheme.onSurfaceVariant
                    Column(
                        Modifier.clip(RoundedCornerShape(6.dp))
                            .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(bar.label.string(), style = MaterialTheme.typography.labelMedium, color = muted, maxLines = 1)
                        Text(bar.value.string(), style = MaterialTheme.typography.labelSmall, color = muted, maxLines = 1)
                    }
                }
            }
        }
    }
}

/** By sport: each activity type with its total over its activity count, trailing; only with two or more types. */
@Composable
private fun SportsCard(ledger: GearLedger) {
    if (!ledger.showsSports) return
    HeadedCard(stringResource(Res.string.gear_ledger_by_sport)) {
        ledger.sports.forEachIndexed { index, row ->
            if (index > 0) AppStripDivider()
            Row(
                Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics(mergeDescendants = true) {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(row.label.string(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Column(horizontalAlignment = Alignment.End) {
                    Text(row.value.string(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(row.count.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** How much of a bar's column the bar takes, and the shortest a year with any usage draws. */
private const val BAR_WIDTH = 0.7f
private const val MIN_BAR = 0.04f
private val BAR_HEIGHT = 112.dp

/** The pane's photo, wider than tall. */
private const val PANE_PHOTO_RATIO = 4f / 3f

/** Between activity cards, as the feed spaces them. */
private val ACTIVITY_GAP = 12.dp
