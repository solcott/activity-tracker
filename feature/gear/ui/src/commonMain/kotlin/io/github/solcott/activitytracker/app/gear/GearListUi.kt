package io.github.solcott.activitytracker.app.gear

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppIconButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.gear_add
import io.github.solcott.activitytracker.composeApp.resources.gear_collection_new
import io.github.solcott.activitytracker.composeApp.resources.gear_collections
import io.github.solcott.activitytracker.composeApp.resources.gear_collections_help
import io.github.solcott.activitytracker.composeApp.resources.gear_empty
import io.github.solcott.activitytracker.composeApp.resources.gear_ignored_sensors
import io.github.solcott.activitytracker.composeApp.resources.gear_more
import io.github.solcott.activitytracker.composeApp.resources.gear_retired
import io.github.solcott.activitytracker.composeApp.resources.gear_title
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/**
 * The athlete's gear (gear/gear-items): Collections, a heading and card per type of item rows ([GearItemRow]) in picker order, then a More
 * card with the retired items folded into a strip and Ignored devices. Each row opens the item; Add in the bar opens a new one.
 */
@CircuitInject(GearListScreen::class, SessionScope::class)
@Composable
fun GearListUi(state: GearListState, modifier: Modifier = Modifier) {
    ListScreen(
        title = stringResource(Res.string.gear_title),
        onBack = { state.eventSink(GearListEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadGear,
        onRetry = { state.eventSink(GearListEvent.Retry) },
        modifier = modifier,
        actions = { AppIconButton(AppIcon.Add, stringResource(Res.string.gear_add), { state.eventSink(GearListEvent.Add) }) },
    ) { lists ->
        // Over the loaded list: a spinner while it reloads, or why the last reload failed with Retry.
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadGear, onRetry = { state.eventSink(GearListEvent.Retry) }) }
        if (lists.isEmpty) {
            item(key = "empty") {
                Column(
                    Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(stringResource(Res.string.gear_empty))
                    AppSecondaryButton(onClick = { state.eventSink(GearListEvent.Add) }) { Text(stringResource(Res.string.gear_add)) }
                }
            }
        } else {
            if (lists.showsCollections) item(key = "collections") { CollectionsCard(lists, state.eventSink) }
            lists.active.forEach { group -> item(key = "type/${group.type}") { TypeCard(group, state.eventSink) } }
            item(key = "more") { MoreCard(lists, state.eventSink) }
        }
    }
}

/** A heading over a card, 12dp under what's above it (DESIGN.md "Card pages"). */
@Composable
internal fun HeadedCard(title: String, modifier: Modifier = Modifier, footer: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(modifier.fillMaxWidth().padding(top = 12.dp)) {
        AppSectionHeader(title)
        AppStripCard(content = content)
        footer?.let { AppSectionFooter(it) }
    }
}

/** The athlete's collections, each with its item count, ending with New collection as an action. */
@Composable
private fun CollectionsCard(lists: GearLists, eventSink: (GearListEvent) -> Unit) {
    HeadedCard(
        stringResource(Res.string.gear_collections),
        footer = stringResource(Res.string.gear_collections_help).takeIf { lists.explainsCollections },
    ) {
        lists.collections.forEach { row ->
            AppListRow(
                row.name,
                summary = GearListTexts.collectionCount(row).string(),
                onClick = { eventSink(GearListEvent.OpenCollection(row.rkey)) },
                placement = HighlightPlacement.Fill,
                trailing = { RowChevron() },
            )
            AppStripDivider()
        }
        ActionRow(stringResource(Res.string.gear_collection_new), onClick = { eventSink(GearListEvent.AddCollection) })
    }
}

/** A card's last row that adds something: a plus and its label in violet, as an action (DESIGN.md "Buttons"). */
@Composable
internal fun ActionRow(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val color = MaterialTheme.colorScheme.primary
    Row(
        modifier
            .fillMaxWidth()
            .highlight(placement = HighlightPlacement.Fill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .highlightInset(placement = HighlightPlacement.Fill),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlatformIcon(AppIcon.Add, null, tint = color)
        Text(label, style = MaterialTheme.typography.bodyLarge, color = color)
    }
}

/** One type's heading and its items. */
@Composable
private fun TypeCard(group: GearGroup, eventSink: (GearListEvent) -> Unit) {
    HeadedCard(GearListTexts.section(group.type).string()) {
        AppStripRows(group.items) { _, row ->
            GearRowItem(row, onOpen = { eventSink(GearListEvent.Open(row.rkey)) })
        }
    }
}

/** Retired, a strip naming the retired items that opens to their rows, and Ignored devices with its count. */
@Composable
private fun MoreCard(lists: GearLists, eventSink: (GearListEvent) -> Unit) {
    var retiredOpen by rememberSaveable { mutableStateOf(false) }
    HeadedCard(stringResource(Res.string.gear_more)) {
        GearListTexts.retiredSummary(lists.retired)?.let { summary ->
            AppSummaryStrip(
                title = stringResource(Res.string.gear_retired),
                summary = summary.string(),
                isOpen = retiredOpen,
                onToggle = { retiredOpen = !retiredOpen },
                rowModifier = Modifier.testTag(GearListTags.RETIRED),
            ) {
                lists.retired.forEach { row -> GearRowItem(row, onOpen = { eventSink(GearListEvent.Open(row.rkey)) }) }
            }
            AppStripDivider()
        }
        AppListRow(
            stringResource(Res.string.gear_ignored_sensors),
            onClick = { eventSink(GearListEvent.OpenIgnoredSensors) },
            placement = HighlightPlacement.Fill,
            trailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    GearListTexts.ignoredCount(lists.ignoredSensors)?.let {
                        Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    RowChevron()
                }
            },
        )
    }
}

/** The ink-muted chevron of a row that opens a page. */
@Composable
internal fun RowChevron() {
    PlatformIcon(AppIcon.Chevron, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
}

/** Test tags for the gear list's strips. */
object GearListTags {
    const val RETIRED = "gear-list-retired"
}
