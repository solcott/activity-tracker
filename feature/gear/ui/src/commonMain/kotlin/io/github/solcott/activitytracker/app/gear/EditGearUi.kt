@file:Suppress("TooManyFunctions") // The form's four cards, their strips, the save bar and the dialogs, each a function of its own.

package io.github.solcott.activitytracker.app.gear

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.maxLengthReject
import androidx.compose.foundation.text.input.then
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.PickedPhoto
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.ActivityTypeIcon
import io.github.solcott.activitytracker.app.ui.AudienceMark
import io.github.solcott.activitytracker.app.ui.ChoiceOptions
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.PastDateField
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.AppDestructiveButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.SidePaneWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.WithWindowWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.compressPhoto
import io.github.solcott.activitytracker.app.ui.pickedDate
import io.github.solcott.activitytracker.app.ui.rememberExpandedSports
import io.github.solcott.activitytracker.app.ui.rememberOpenCategories
import io.github.solcott.activitytracker.app.ui.sportTypeList
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.toPickerMillis
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.edit_discard
import io.github.solcott.activitytracker.composeApp.resources.edit_discard_message
import io.github.solcott.activitytracker.composeApp.resources.edit_discard_title
import io.github.solcott.activitytracker.composeApp.resources.gear_acquired
import io.github.solcott.activitytracker.composeApp.resources.gear_acquired_choose
import io.github.solcott.activitytracker.composeApp.resources.gear_acquired_clear
import io.github.solcott.activitytracker.composeApp.resources.gear_brand
import io.github.solcott.activitytracker.composeApp.resources.gear_change_maker
import io.github.solcott.activitytracker.composeApp.resources.gear_change_name
import io.github.solcott.activitytracker.composeApp.resources.gear_change_starting
import io.github.solcott.activitytracker.composeApp.resources.gear_collections
import io.github.solcott.activitytracker.composeApp.resources.gear_collections_private
import io.github.solcott.activitytracker.composeApp.resources.gear_default_for
import io.github.solcott.activitytracker.composeApp.resources.gear_default_for_hint
import io.github.solcott.activitytracker.composeApp.resources.gear_delete
import io.github.solcott.activitytracker.composeApp.resources.gear_delete_message
import io.github.solcott.activitytracker.composeApp.resources.gear_delete_title
import io.github.solcott.activitytracker.composeApp.resources.gear_edit_item
import io.github.solcott.activitytracker.composeApp.resources.gear_kind
import io.github.solcott.activitytracker.composeApp.resources.gear_model
import io.github.solcott.activitytracker.composeApp.resources.gear_name
import io.github.solcott.activitytracker.composeApp.resources.gear_name_required
import io.github.solcott.activitytracker.composeApp.resources.gear_notes
import io.github.solcott.activitytracker.composeApp.resources.gear_photo
import io.github.solcott.activitytracker.composeApp.resources.gear_photo_remove
import io.github.solcott.activitytracker.composeApp.resources.gear_retire
import io.github.solcott.activitytracker.composeApp.resources.gear_sports
import io.github.solcott.activitytracker.composeApp.resources.gear_sports_choose
import io.github.solcott.activitytracker.composeApp.resources.gear_sports_done
import io.github.solcott.activitytracker.composeApp.resources.gear_starting_help
import io.github.solcott.activitytracker.composeApp.resources.gear_starting_time
import io.github.solcott.activitytracker.composeApp.resources.gear_type
import io.github.solcott.activitytracker.composeApp.resources.gear_unretire
import io.github.solcott.activitytracker.composeApp.resources.gear_visibility_help
import io.github.solcott.activitytracker.composeApp.resources.gear_weight
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.readBytes
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.io.bytestring.ByteString
import org.jetbrains.compose.resources.stringResource

/**
 * The gear form (gear-redesign, DESIGN.md "Save bar"): About it, Its usage, Who sees it and, for a saved item, Its life, each a headed card
 * of strips folded to one line, with Save in [AppSaveBar] naming what changed: at the bottom, or at the top of the side pane from Expanded.
 * Back asks before dropping changes.
 */
@CircuitInject(EditGearScreen::class, SessionScope::class)
@Composable
fun EditGearUi(state: EditGearState, modifier: Modifier = Modifier) {
    WithWindowWidth(modifier) { width ->
        val wide = width == WindowWidth.Expanded
        val scrollBehavior = rememberAppTopBarScrollBehavior()
        AppScaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                AppTopBar(
                    title = state.title.string(),
                    onBack = { state.eventSink(EditGearEvent.Back) },
                    scrollBehavior = scrollBehavior,
                )
            },
            bottomBar = { if (!wide && state.showsSave) SaveBar(state, inPane = false) },
        ) { padding ->
            ContentStateLayout(state.content, UiError.Kind.LoadGear, { state.eventSink(EditGearEvent.Retry) }, contentPadding = padding) {
                if (wide) {
                    Row(Modifier.fillMaxSize()) {
                        ReadableScrollColumn(padding, Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(CARD_GAP)) {
                            Cards(state)
                        }
                        Column(
                            Modifier.width(SidePaneWidth)
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(padding)
                                .padding(16.dp),
                        ) {
                            SaveBar(state, inPane = true)
                        }
                    }
                } else {
                    ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(CARD_GAP)) { Cards(state) }
                }
            }
        }
    }
    Dialogs(state)
}

@Composable
private fun SaveBar(state: EditGearState, inPane: Boolean) {
    AppSaveBar(
        title = state.changesTitle.string(),
        line = state.changesLine.string(),
        saveLabel = LabelText.save(state.saving).string(),
        onSave = { state.eventSink(EditGearEvent.Save) },
        enabled = state.canSave,
        inPane = inPane,
    )
}

/** The four cards, then why a save failed. One strip is open at a time; Name and notes opens by itself on a new item or a refused save. */
@Composable
private fun ColumnScope.Cards(state: EditGearState) {
    var open by rememberSaveable { mutableStateOf(if (state.opensName) NAME_STRIP else null) }
    SideEffect(state.nameMissing) { if (state.nameMissing) open = NAME_STRIP }
    val toggle = { strip: String -> open = if (open == strip) null else strip }
    AboutCard(state, open, toggle)
    UsageCard(state, open, toggle)
    AudienceCard(state, open, toggle)
    if (state.showsManagement) LifeCard(state)
    state.error?.let { ErrorText(it) }
}

/** About it: Type (and kind), Name and notes, Brand, model and weight, and Photo. */
@Composable
private fun AboutCard(state: EditGearState, open: String?, toggle: (String) -> Unit) {
    val enabled = state.enabled
    val send = state.eventSink
    Column {
        AppSectionHeader(EditGearTexts.aboutTitle.string())
        AppStripCard {
            AppSummaryStrip(
                stringResource(Res.string.gear_type),
                state.typeSummary.string(),
                isOpen = open == TYPE_STRIP,
                onToggle = { toggle(TYPE_STRIP) },
                trailing = {
                    ActivityTypeIcon(
                        ActivityType(GearTexts.iconSport(state.type)),
                        Modifier.size(24.dp).testTag(EditGearTags.TYPE_ICON),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            ) {
                ChoiceOptions(
                    state.types.map { ChoiceOption(it, GearTexts.type(it)) }.toImmutableList(),
                    state.type,
                    onSelect = { send(EditGearEvent.TypeChanged(it)) },
                    enabled = enabled,
                )
                if (state.showsKind) {
                    StripLabel(stringResource(Res.string.gear_kind))
                    ChoiceOptions(
                        state.kindOptions.map { ChoiceOption(it.kind.orEmpty(), it.label) }.toImmutableList(),
                        state.kind.orEmpty(),
                        onSelect = { send(EditGearEvent.KindChanged(it.ifEmpty { null })) },
                        enabled = enabled,
                    )
                }
            }
            AppStripDivider()
            AppSummaryStrip(
                stringResource(Res.string.gear_change_name),
                EditGearTexts.nameSummary(state.name.text.toString(), state.notes.text.toString()).string(),
                isOpen = open == NAME_STRIP,
                onToggle = { toggle(NAME_STRIP) },
                rowModifier = Modifier.testTag(EditGearTags.NAME),
            ) {
                StripFields {
                    AppTextField(
                        state.name,
                        Modifier.fillMaxWidth(),
                        label = stringResource(Res.string.gear_name),
                        enabled = enabled,
                        isError = state.nameMissing,
                        supportingText = if (state.nameMissing) stringResource(Res.string.gear_name_required) else null,
                        lineLimits = TextFieldLineLimits.SingleLine,
                        inputTransformation = InputTransformation.maxLengthReject(EditGearLimits.name),
                    )
                    AppTextField(
                        state.notes,
                        Modifier.fillMaxWidth(),
                        label = stringResource(Res.string.gear_notes),
                        enabled = enabled,
                        inputTransformation = InputTransformation.maxLengthReject(EditGearLimits.notes),
                    )
                }
            }
            AppStripDivider()
            AppSummaryStrip(
                stringResource(Res.string.gear_change_maker),
                EditGearTexts.makerSummary(
                        state.brand.text.toString(),
                        state.model.text.toString(),
                        state.weight.text.toString(),
                        state.units,
                    )
                    .string(),
                isOpen = open == MAKER_STRIP,
                onToggle = { toggle(MAKER_STRIP) },
            ) {
                StripFields {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppTextField(
                            state.brand,
                            Modifier.weight(1f),
                            label = stringResource(Res.string.gear_brand),
                            enabled = enabled,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            inputTransformation = InputTransformation.maxLengthReject(EditGearLimits.brand),
                        )
                        AppTextField(
                            state.model,
                            Modifier.weight(1f),
                            label = stringResource(Res.string.gear_model),
                            enabled = enabled,
                            lineLimits = TextFieldLineLimits.SingleLine,
                            inputTransformation = InputTransformation.maxLengthReject(EditGearLimits.brand),
                        )
                    }
                    AppTextField(
                        state.weight,
                        Modifier.fillMaxWidth(),
                        label = stringResource(Res.string.gear_weight),
                        enabled = enabled,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        lineLimits = TextFieldLineLimits.SingleLine,
                        inputTransformation = DigitsOnly.then(InputTransformation.maxLengthReject(EditGearLimits.weightDigits)),
                    )
                }
            }
            AppStripDivider()
            AppSummaryStrip(
                stringResource(Res.string.gear_photo),
                state.photoSummary.string(),
                isOpen = open == PHOTO_STRIP,
                onToggle = { toggle(PHOTO_STRIP) },
                trailing = { state.photo?.let { PhotoThumb(it, THUMB_SIZE) } },
            ) {
                PhotoRow(state, enabled, send)
            }
        }
    }
}

/** Its usage: Sports and Use by default for, each opening its sheet, and Before tracking. */
@Composable
private fun UsageCard(state: EditGearState, open: String?, toggle: (String) -> Unit) {
    val enabled = state.enabled
    val send = state.eventSink
    Column {
        AppSectionHeader(EditGearTexts.usageTitle.string())
        AppStripCard {
            SportsField(state, enabled, onToggle = { send(EditGearEvent.ToggleSport(it)) })
            AppStripDivider()
            DefaultForField(state, enabled, onToggle = { send(EditGearEvent.ToggleDefault(it)) })
            AppStripDivider()
            AppSummaryStrip(
                stringResource(Res.string.gear_change_starting),
                EditGearTexts.startingSummary(
                        state.startingDistance.text.toString(),
                        state.startingTime.text.toString(),
                        state.acquiredOn,
                        state.units,
                    )
                    .string(),
                isOpen = open == STARTING_STRIP,
                onToggle = { toggle(STARTING_STRIP) },
            ) {
                StripFields {
                    Text(
                        stringResource(Res.string.gear_starting_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    AcquiredField(
                        state.acquiredOn,
                        enabled,
                        onChange = { send(EditGearEvent.AcquiredChanged(it)) },
                        Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AppTextField(
                            state.startingDistance,
                            Modifier.weight(1f),
                            label = state.startingDistanceLabel.string(),
                            enabled = enabled,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            inputTransformation = InputTransformation.maxLengthReject(EditGearLimits.starting),
                        )
                        AppTextField(
                            state.startingTime,
                            Modifier.weight(1f),
                            label = stringResource(Res.string.gear_starting_time),
                            enabled = enabled,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            lineLimits = TextFieldLineLimits.SingleLine,
                            inputTransformation = InputTransformation.maxLengthReject(EditGearLimits.starting),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Who sees it: the item's audience as choices with the Followers note, then its collections as checked rows, which only the athlete sees.
 */
@Composable
private fun AudienceCard(state: EditGearState, open: String?, toggle: (String) -> Unit) {
    val enabled = state.enabled
    val send = state.eventSink
    Column {
        AppSectionHeader(EditGearTexts.audienceTitle.string())
        AppStripCard {
            AppSummaryStrip(
                stringResource(Res.string.gear_edit_item),
                null,
                isOpen = open == AUDIENCE_STRIP,
                onToggle = { toggle(AUDIENCE_STRIP) },
                trailing = {
                    AudienceMark(
                        VisibilityTexts.mark(state.visibility).string(),
                        VisibilityTexts.markDescription(state.visibility).string(),
                        VisibilityTexts.markIcon(state.visibility),
                    )
                },
            ) {
                StripNote(stringResource(Res.string.gear_visibility_help))
                ChoiceOptions(
                    VisibilityTexts.options(state.approvesFollowers).toImmutableList(),
                    state.visibility,
                    onSelect = { send(EditGearEvent.VisibilityChanged(it)) },
                    enabled = enabled,
                )
                state.followersNote?.let { StripNote(it.string()) }
            }
            AppStripDivider()
            AppSummaryStrip(
                stringResource(Res.string.gear_collections),
                state.collectionsSummary.string(),
                isOpen = open == COLLECTIONS_STRIP,
                onToggle = { toggle(COLLECTIONS_STRIP) },
            ) {
                state.collections.forEach { collection ->
                    AppStripDivider()
                    CollectionCheckRow(collection, enabled) { send(EditGearEvent.ToggleCollection(collection.rkey)) }
                }
                StripNote(stringResource(Res.string.gear_collections_private))
            }
        }
    }
}

/** Its life: what it's mounted on, when it was retired, Retire or Put back in use (waiting while anything is unsaved), and Delete. */
@Composable
private fun LifeCard(state: EditGearState) {
    val send = state.eventSink
    Column {
        AppSectionHeader(EditGearTexts.lifeTitle.string())
        AppStripCard {
            state.mountedOnLabel?.let { mounted ->
                AppListRow(
                    mounted.string(),
                    onClick = { send(EditGearEvent.OpenMountedOn) },
                    placement = HighlightPlacement.Fill,
                    trailing = { RowChevron() },
                )
                AppStripDivider()
            }
            Column(Modifier.padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.retiredOnLabel?.let { Text(it.string(), style = MaterialTheme.typography.bodyMedium) }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppSecondaryButton(
                        onClick = { send(if (state.isRetired) EditGearEvent.Unretire else EditGearEvent.Retire) },
                        enabled = state.canRetire,
                    ) {
                        Text(stringResource(if (state.isRetired) Res.string.gear_unretire else Res.string.gear_retire))
                    }
                    AppDestructiveButton(onClick = { send(EditGearEvent.Delete) }, enabled = state.enabled) {
                        Text(stringResource(Res.string.gear_delete))
                    }
                }
                state.retireNote?.let { StripNote(it.string()) }
            }
        }
    }
}

/** Fields inside an open strip, under its row. */
@Composable
private fun StripFields(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
}

/** A small heading inside an open strip (Kind, under the types). */
@Composable
private fun StripLabel(text: String) {
    Text(text, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall)
}

/** A muted line inside an open strip. */
@Composable
private fun StripNote(text: String) {
    Text(
        text,
        Modifier.padding(vertical = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Dropping unsaved changes, and deleting the item (offering Retire instead, while nothing else is unsaved). */
@Composable
private fun Dialogs(state: EditGearState) {
    if (state.confirmDiscard) {
        AppAlertDialog(
            title = stringResource(Res.string.edit_discard_title),
            message = stringResource(Res.string.edit_discard_message),
            actions =
                persistentListOf(
                    AppDialogAction(stringResource(Res.string.edit_discard), destructive = true) { state.eventSink(EditGearEvent.Discard) },
                ),
            cancelLabel = stringResource(Res.string.action_cancel),
            onDismiss = { state.eventSink(EditGearEvent.KeepEditing) },
        )
    }
    if (state.confirmingDelete) {
        val retire = AppDialogAction(stringResource(Res.string.gear_retire)) { state.eventSink(EditGearEvent.Retire) }
        val delete =
            AppDialogAction(stringResource(Res.string.gear_delete), destructive = true) { state.eventSink(EditGearEvent.ConfirmDelete) }
        AppAlertDialog(
            title = stringResource(Res.string.gear_delete_title),
            message = stringResource(Res.string.gear_delete_message),
            actions = if (state.canRetire && !state.isRetired) persistentListOf(retire, delete) else persistentListOf(delete),
            cancelLabel = stringResource(Res.string.action_cancel),
            onDismiss = { state.eventSink(EditGearEvent.DismissDelete) },
        )
    }
}

/** Test tags for Edit gear's strips. */
object EditGearTags {
    const val NAME = "edit-gear-name"
    const val TYPE_ICON = "edit-gear-type-icon"
}

private const val TYPE_STRIP = "type"
private const val NAME_STRIP = "name"
private const val MAKER_STRIP = "maker"
private const val PHOTO_STRIP = "photo"
private const val STARTING_STRIP = "starting"
private const val AUDIENCE_STRIP = "audience"
private const val COLLECTIONS_STRIP = "collections"
private val CARD_GAP = 12.dp
private val THUMB_SIZE = 32.dp

/** The sports the item is for, as a field that opens a sheet of every sport to tick. */
@Composable
private fun SportsField(state: EditGearState, enabled: Boolean, onToggle: (String) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    AppSummaryStrip(
        stringResource(Res.string.gear_sports),
        state.sportsLabel.string(),
        isOpen = false,
        onToggle = { if (enabled) choosing = true },
    )
    if (choosing) {
        val done = stringResource(Res.string.gear_sports_done)
        AppBottomSheet(onDismiss = { choosing = false }, sheetState = rememberAppSheetState()) {
            AppSheetHeader(
                title = stringResource(Res.string.gear_sports_choose),
                cancelLabel = stringResource(Res.string.action_cancel),
                onCancel = { choosing = false },
                confirmLabel = done,
                onConfirm = { choosing = false },
            )
            var expanded by rememberExpandedSports()
            // Folded to a row per category, those holding a tick open.
            var openCategories by rememberOpenCategories(state.sportGroups) { state.isForSport(it.sport) }
            LazyColumn(Modifier.fillMaxSize()) {
                sportTypeList(
                    state.sportGroups,
                    expanded = expanded,
                    onToggleExpanded = { sport -> expanded = if (sport in expanded) expanded - sport else expanded + sport },
                    onClick = { onToggle(it.sport) },
                    openCategories = openCategories,
                    onToggleCategoryOpen = { category ->
                        openCategories = if (category in openCategories) openCategories - category else openCategories + category
                    },
                ) { type ->
                    AppCheckbox(state.isForSport(type.sport), onCheckedChange = null)
                }
            }
        }
    }
}

/**
 * The activity types new activities start with the item for ("Use by default for"), as a field that opens a sheet of every type, sub-sports
 * included, to tick.
 */
@Composable
private fun DefaultForField(state: EditGearState, enabled: Boolean, onToggle: (ActivityType) -> Unit) {
    var choosing by remember { mutableStateOf(false) }
    AppSummaryStrip(
        stringResource(Res.string.gear_default_for),
        state.defaultForLabel.string(),
        isOpen = false,
        onToggle = { if (enabled) choosing = true },
    )
    if (choosing) {
        AppBottomSheet(onDismiss = { choosing = false }, sheetState = rememberAppSheetState()) {
            AppSheetHeader(
                title = stringResource(Res.string.gear_default_for),
                cancelLabel = stringResource(Res.string.action_cancel),
                onCancel = { choosing = false },
                confirmLabel = stringResource(Res.string.gear_sports_done),
                onConfirm = { choosing = false },
            )
            Text(
                stringResource(Res.string.gear_default_for_hint),
                Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            var expanded by rememberExpandedSports()
            // Folded to a row per category, those holding a tick open.
            var openCategories by rememberOpenCategories(state.defaultForGroups, state::isDefaultFor)
            LazyColumn(Modifier.fillMaxSize()) {
                sportTypeList(
                    state.defaultForGroups,
                    expanded = expanded,
                    onToggleExpanded = { sport -> expanded = if (sport in expanded) expanded - sport else expanded + sport },
                    onClick = onToggle,
                    openCategories = openCategories,
                    onToggleCategoryOpen = { category ->
                        openCategories = if (category in openCategories) openCategories - category else openCategories + category
                    },
                ) { type ->
                    AppCheckbox(state.isDefaultFor(type), onCheckedChange = null)
                }
            }
        }
    }
}

/** The date the athlete got the item, picked from a calendar, with a button to clear it. */
@Composable
private fun AcquiredField(date: LocalDate?, enabled: Boolean, onChange: (LocalDate?) -> Unit, modifier: Modifier = Modifier) {
    PastDateField(
        shown = date?.let { EditGearTexts.date(it).string() }.orEmpty(),
        label = stringResource(Res.string.gear_acquired),
        chooseLabel = stringResource(Res.string.gear_acquired_choose),
        clearLabel = stringResource(Res.string.gear_acquired_clear),
        pickedMillis = date?.toPickerMillis(),
        onPick = { onChange(pickedDate(it)) },
        onClear = if (date != null) ({ onChange(null) }) else null,
        modifier = modifier,
        enabled = enabled,
    )
}

/** The item's photo, with buttons to pick one (compressed here, which drops its metadata) or remove it. */
@Composable
private fun PhotoRow(state: EditGearState, enabled: Boolean, send: (EditGearEvent) -> Unit) {
    val photo = state.photo
    val scope = rememberCoroutineScope()
    val pick =
        rememberFilePickerLauncher(type = FileKitType.Image) { file ->
            file ?: return@rememberFilePickerLauncher
            scope.launch {
                runSuspendCatching { compressPhoto(file.readBytes()) }
                    .onSuccess { send(EditGearEvent.PhotoPicked(PickedPhoto(ByteString(it.bytes), it.mimeType, it.width, it.height))) }
            }
        }
    Row(
        Modifier.padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (photo != null) PhotoThumb(photo, PHOTO_SIZE)
        Column {
            AppTextButton(onClick = { pick.launch() }, enabled = enabled) { Text(state.photoAction.string()) }
            if (photo != null) {
                AppTextButton(onClick = { send(EditGearEvent.RemovePhoto) }, enabled = enabled) {
                    Text(stringResource(Res.string.gear_photo_remove))
                }
            }
        }
    }
}

/** The item's photo, saved or just picked, as a [size] thumbnail. */
@Composable
private fun PhotoThumb(photo: GearPhoto, size: Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(8.dp)).background(MaterialTheme.colorScheme.surfaceVariant)) {
        when (photo) {
            is GearPhoto.Saved ->
                AsyncImage(photo.url, stringResource(Res.string.gear_photo), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            is GearPhoto.Picked -> {
                val bytes = remember(photo) { photo.photo.bytes.toByteArray() }
                AsyncImage(bytes, stringResource(Res.string.gear_photo), Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
    }
}

/** Keeps only digits as the athlete types. */
private val DigitsOnly = InputTransformation { if (asCharSequence().any { !it.isDigit() }) revertAllChanges() }

private val PHOTO_SIZE = 72.dp
