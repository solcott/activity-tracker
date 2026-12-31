package io.github.solcott.activitytracker.app.gear

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ContentShown
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppAddRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.AppDatePickerDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripRows
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.DateBounds
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.flushEnd
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.pickedDate
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.toPickerMillis
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.gear_collections
import io.github.solcott.activitytracker.composeApp.resources.gear_component_replace
import io.github.solcott.activitytracker.composeApp.resources.gear_component_unmount
import io.github.solcott.activitytracker.composeApp.resources.gear_components_mount
import io.github.solcott.activitytracker.composeApp.resources.gear_components_previous
import io.github.solcott.activitytracker.composeApp.resources.gear_ledger_on_it
import io.github.solcott.activitytracker.composeApp.resources.gear_ledger_yours_only
import io.github.solcott.activitytracker.composeApp.resources.gear_ledger_yours_only_footer
import io.github.solcott.activitytracker.composeApp.resources.gear_linked_sensors
import io.github.solcott.activitytracker.composeApp.resources.gear_mount_new
import io.github.solcott.activitytracker.composeApp.resources.gear_mount_none
import io.github.solcott.activitytracker.composeApp.resources.gear_mounted_on
import io.github.solcott.activitytracker.composeApp.resources.gear_unlink
import io.github.solcott.activitytracker.lexicon.app.GearComponent
import io.github.solcott.activitytracker.lexicon.app.GearView
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

// The gear page's On it now, Mounted on and Yours only groups, and the owner's mount picker and unmount date (gear/gear-components).

/**
 * On it now: what's mounted on the item, each with its kind, main total and since date, opening its page; the owner gets each one's ⋯ menu
 * (Replace, Unmount) and Mount a component at the group's end, then Previous, a strip opening to what was mounted before. Mounted on, a
 * component's own page: what it was mounted on, oldest first.
 */
@Composable
internal fun ComponentGroups(state: GearState, page: GearPage) {
    if (state.showsComponents) {
        var previousOpen by rememberSaveable { mutableStateOf(false) }
        GearSection(stringResource(Res.string.gear_ledger_on_it)) {
            page.components.forEach { component ->
                ComponentEntry(
                    component,
                    send = state.eventSink,
                    actions =
                        if (state.managesComponents) ({ ComponentMenu(component, enabled = state.mountEnabled, send = state.eventSink) })
                        else null,
                )
                AppStripDivider()
            }
            if (state.managesComponents) {
                AppAddRow(
                    stringResource(Res.string.gear_components_mount),
                    onClick = { state.eventSink(GearEvent.Mount) },
                    enabled = state.mountEnabled,
                )
            }
            if (page.previous.isNotEmpty()) {
                if (state.managesComponents) AppStripDivider()
                AppSummaryStrip(
                    stringResource(Res.string.gear_components_previous),
                    GearPageTexts.previousSummary(page.previous).string(),
                    isOpen = previousOpen,
                    onToggle = { previousOpen = !previousOpen },
                ) {
                    page.previous.forEach { component ->
                        AppStripDivider()
                        ComponentEntry(component, send = state.eventSink)
                    }
                }
            }
        }
    }
    if (page.mounts.isNotEmpty()) {
        GearSection(stringResource(Res.string.gear_mounted_on)) {
            AppStripRows(page.mounts) { _, mount ->
                ComponentRow(
                    mount.parent,
                    line = GearPageTexts.kindLine(mount.parent).string(),
                    dates = GearPageTexts.mountDates(mount, LocalTimeZone.current).string(),
                    onClick = { state.eventSink(GearEvent.OpenGear(mount.parent.uri.value)) },
                )
            }
        }
    }
}

/**
 * Yours only (owner only, since links and collections are private): Collections, a strip naming the item's collections that opens to the
 * athlete's collections as checked rows, saving at once; and the linked devices and profiles, a strip opening to rows with Unlink.
 */
@Composable
internal fun YoursOnlyGroup(state: GearState) {
    val links = GearPageTexts.linksSummary(state.linkedSensors, state.linkedProfiles)
    if (!state.showsCollections && links == null) return
    var collectionsOpen by rememberSaveable { mutableStateOf(false) }
    var linksOpen by rememberSaveable { mutableStateOf(false) }
    GearSection(
        stringResource(Res.string.gear_ledger_yours_only),
        footer = stringResource(Res.string.gear_ledger_yours_only_footer),
    ) {
        if (state.showsCollections) {
            AppSummaryStrip(
                stringResource(Res.string.gear_collections),
                GearPageTexts.collectionsSummary(state.collections).string(),
                isOpen = collectionsOpen,
                onToggle = { collectionsOpen = !collectionsOpen },
            ) {
                state.collections.forEach { collection ->
                    AppStripDivider()
                    CollectionCheckRow(collection) { state.eventSink(GearEvent.ToggleCollection(collection.rkey)) }
                }
            }
        }
        if (links != null) {
            if (state.showsCollections) AppStripDivider()
            AppSummaryStrip(
                stringResource(Res.string.gear_linked_sensors),
                links.string(),
                isOpen = linksOpen,
                onToggle = { linksOpen = !linksOpen },
            ) {
                val unlink = stringResource(Res.string.gear_unlink)
                state.linkedSensors.forEach { sensor ->
                    AppStripDivider()
                    LinkedSensorRow(
                        sensor,
                        unlink,
                        LinkedSensorTexts.unlink(sensor).string(),
                        { state.eventSink(GearEvent.UnlinkSensor(sensor.id)) },
                    )
                }
                state.linkedProfiles.forEach { name ->
                    AppStripDivider()
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        AppTextButton(onClick = { state.eventSink(GearEvent.UnlinkProfile(name)) }, Modifier.flushEnd()) { Text(unlink) }
                    }
                }
            }
        }
    }
}

/** One of the athlete's collections as a checked row of an open strip, the whole row toggling it. */
@Composable
internal fun CollectionCheckRow(collection: GearCollectionChoice, enabled: Boolean = true, onToggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .highlight(placement = HighlightPlacement.Row)
            .toggleable(collection.member, enabled = enabled, role = Role.Checkbox) { onToggle() }
            .highlightInset(placement = HighlightPlacement.Row),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(collection.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        AppCheckbox(collection.member, onCheckedChange = null, enabled = enabled)
    }
}

/** The owner's mount picker and unmount date, while either is open. */
@Composable
internal fun MountDialogs(state: GearState) {
    state.picker?.let { MountSheet(it, state.eventSink) }
    if (state.unmounting != null) UnmountDatePicker(state)
}

/** A component, mounted now or before, as its row: its main total and its dates, opening its page. */
@Composable
private fun ComponentEntry(component: GearComponent, send: (GearEvent) -> Unit, actions: (@Composable () -> Unit)? = null) {
    ComponentRow(
        component.gear,
        line = GearPageTexts.componentLine(component, LocalUnitSystem.current).string(),
        dates = GearPageTexts.componentDates(component, LocalTimeZone.current).string(),
        onClick = { send(GearEvent.OpenGear(component.gear.uri.value)) },
        actions = actions,
    )
}

@Composable
private fun ComponentRow(
    gear: GearView,
    line: String,
    dates: String,
    onClick: () -> Unit,
    actions: (@Composable () -> Unit)? = null,
) {
    Row(
        Modifier.fillMaxWidth()
            .highlight(placement = HighlightPlacement.Row)
            .clickable(role = Role.Button, onClick = onClick)
            .highlightInset(placement = HighlightPlacement.Row),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(gear.name, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
            Text(
                line,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(dates, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        actions?.invoke()
    }
}

/** Unmount and Replace for a component mounted now. */
@Composable
private fun ComponentMenu(component: GearComponent, enabled: Boolean, send: (GearEvent) -> Unit) {
    val uri = component.gear.uri.value
    val unmount = stringResource(Res.string.gear_component_unmount)
    val replace = stringResource(Res.string.gear_component_replace)
    val items =
        persistentListOf(AppMenuItem(replace) { send(GearEvent.Replace(uri)) }, AppMenuItem(unmount) { send(GearEvent.Unmount(uri)) })
    AppMoreMenu(GearPageTexts.componentActions(component).string(), items, enabled = enabled)
}

/** The owner's items that can be mounted here, to tap one; New item adds one first. */
@Composable
private fun MountSheet(picker: GearMountPicker, send: (GearEvent) -> Unit) {
    val dismiss = { send(GearEvent.DismissMount) }
    AppBottomSheet(onDismiss = dismiss, sheetState = rememberAppSheetState()) {
        AppSheetHeader(
            title = GearPageTexts.pickerTitle(picker).string(),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = dismiss,
            confirmLabel = stringResource(Res.string.gear_mount_new),
            onConfirm = { send(GearEvent.MountNew) },
        )
        // None to mount is said only once the athlete's items are read.
        when (val shown = ContentShown.of(picker.items, UiError.Kind.LoadGear)) {
            ContentShown.Progress -> {
                Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    AppProgressIndicator(Modifier.testTag(TestTags.LOADING))
                }
                return@AppBottomSheet
            }
            is ContentShown.Failure -> {
                ErrorRetryRow(shown.error, { send(GearEvent.RetryMount) }, Modifier.padding(16.dp).testTag(TestTags.LOAD_ERROR))
                return@AppBottomSheet
            }
            is ContentShown.Content -> Unit
        }
        if (picker.candidates.isEmpty()) {
            Text(
                stringResource(Res.string.gear_mount_none),
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            return@AppBottomSheet
        }
        LazyColumn(Modifier.fillMaxWidth()) {
            items(picker.candidates, key = { it.rkey }, contentType = { "gear" }) { candidate ->
                Column(
                    Modifier.fillMaxWidth()
                        .highlight(placement = HighlightPlacement.Gutter)
                        .clickable(role = Role.Button) { send(GearEvent.ChooseMount(candidate.rkey)) }
                        .highlightInset(),
                ) {
                    Text(candidate.name, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        GearPageTexts.candidateLine(candidate).string(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** The date to unmount the component on: from the day after it was mounted, today by default ([GearState.unmountFirstDay]). */
@Composable
private fun UnmountDatePicker(state: GearState) {
    val zone = LocalTimeZone.current
    val clock = LocalClock.current
    val firstDay = remember(state.unmounting, zone) { state.unmountFirstDay(zone) } ?: return
    val initialDay = remember(state.unmounting, zone) { state.unmountInitialDay(clock.now(), zone) } ?: firstDay
    val firstMillis = firstDay.toPickerMillis()
    val bounds = remember(firstMillis) { DateBounds(minDateMillis = firstMillis) }
    AppDatePickerDialog(
        initialSelectedDateMillis = initialDay.toPickerMillis(),
        selectableDates = bounds,
        onConfirm = { millis ->
            if (millis == null) state.eventSink(GearEvent.DismissUnmount) else state.eventSink(GearEvent.ConfirmUnmount(pickedDate(millis)))
        },
        onDismiss = { state.eventSink(GearEvent.DismissUnmount) },
    )
}
