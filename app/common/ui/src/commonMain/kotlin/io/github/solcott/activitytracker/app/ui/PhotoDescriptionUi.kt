package io.github.solcott.activitytracker.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.edit.PhotoDescriptionTexts
import io.github.solcott.activitytracker.app.edit.PhotoDescriptions
import io.github.solcott.activitytracker.app.edit.PhotoDescriptionsEvent
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.action_done
import org.jetbrains.compose.resources.stringResource

/**
 * The ALT chip in a photo tile's lower-leading corner (feed/photo-descriptions): "+ ALT" until the [index]th photo is [described], "ALT ✓"
 * after, ink on the same white scrim as the remove button so it reads on any photo. Its touch area is 48dp; [onClick] opens the sheet.
 */
@Composable
fun PhotoAltChip(described: Boolean, index: Int, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val label = PhotoDescriptionTexts.chipLabel(described, index).string()
    val text = PhotoDescriptionTexts.chip(described).string().let { if (described) "$it ✓" else it }
    Box(
        modifier
            .sizeIn(minWidth = CHIP_TARGET, minHeight = CHIP_TARGET)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .semantics { contentDescription = label }
            .testTag(TestTags.photoAltChip(index)),
        contentAlignment = Alignment.BottomStart,
    ) {
        Text(
            text,
            color = Color.Black,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier =
                Modifier.padding(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = CHIP_SCRIM_ALPHA))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
        )
    }
}

/**
 * The description sheet over a form while [descriptions] has a photo open (feed/photo-descriptions): Cancel, "Describe photo" and Done; the
 * photo, drawn by [image] up to 240dp tall; and the description field, focused, with its count, red over the limit and Done held back.
 */
@Composable
fun PhotoDescriptionSheet(
    descriptions: PhotoDescriptions,
    modifier: Modifier = Modifier,
    image: @Composable BoxScope.(index: Int) -> Unit,
) {
    val index = descriptions.editing ?: return
    val send = descriptions.eventSink
    AppBottomSheet(onDismiss = { send(PhotoDescriptionsEvent.Cancel) }, sheetState = rememberAppSheetState()) {
        Column(modifier.padding(bottom = 24.dp).testTag(TestTags.PHOTO_DESCRIPTION_SHEET)) {
            AppSheetHeader(
                title = PhotoDescriptionTexts.sheetTitle.string(),
                cancelLabel = stringResource(Res.string.action_cancel),
                onCancel = { send(PhotoDescriptionsEvent.Cancel) },
                confirmLabel = stringResource(Res.string.action_done),
                onConfirm = { send(PhotoDescriptionsEvent.Done) },
                confirmEnabled = descriptions.canSave,
            )
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    Modifier.fillMaxWidth()
                        .heightIn(max = SHEET_PHOTO_MAX)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center,
                ) {
                    image(index)
                }
                val focus = remember { FocusRequester() }
                LaunchedEffect(index) {
                    val _ = runCatching { focus.requestFocus() }
                }
                AppTextField(
                    descriptions.field,
                    label = PhotoDescriptionTexts.fieldLabel.string(),
                    placeholder = PhotoDescriptionTexts.fieldHint.string(),
                    isError = !descriptions.canSave,
                    supportingText = PhotoDescriptionTexts.count(descriptions).string(),
                    lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3, maxHeightInLines = 8),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus),
                )
            }
        }
    }
}

/**
 * The reminder that photos about to be posted have no description (feed/photo-descriptions), while [descriptions] says to remind: its
 * count, Describe (the first photo with none) and Don't remind me. An ink note, not an error: posting without one is allowed.
 */
@Composable
fun PhotoReminderNote(descriptions: PhotoDescriptions, modifier: Modifier = Modifier) {
    if (!descriptions.remind) return
    val send = descriptions.eventSink
    AppCard(modifier.fillMaxWidth().testTag(TestTags.PHOTO_REMINDER)) {
        Column(Modifier.padding(start = 16.dp, top = 12.dp, end = 8.dp, bottom = 4.dp)) {
            Text(PhotoDescriptionTexts.reminder(descriptions).string(), style = MaterialTheme.typography.bodyMedium)
            Row(Modifier.align(Alignment.End), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                AppTextButton(onClick = { send(PhotoDescriptionsEvent.DismissReminder) }) {
                    Text(PhotoDescriptionTexts.dontRemind.string())
                }
                descriptions.describeFirst?.let { open ->
                    AppTextButton(onClick = { send(open) }) { Text(PhotoDescriptionTexts.describe.string()) }
                }
            }
        }
    }
}

/**
 * A form's [bar] with the photo reminder directly above it while [descriptions] says to remind (feed/photo-descriptions): the reminder
 * comes last before saving, where it is read. Null [descriptions] draws the bar alone.
 */
@Composable
fun WithPhotoReminder(
    descriptions: PhotoDescriptions?,
    modifier: Modifier = Modifier,
    inPane: Boolean = false,
    bar: @Composable () -> Unit,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (descriptions?.remind == true) {
            PhotoReminderNote(descriptions, if (inPane) Modifier else Modifier.padding(horizontal = 16.dp))
        }
        bar()
    }
}

private val CHIP_TARGET = 48.dp
private val SHEET_PHOTO_MAX = 240.dp
private const val CHIP_SCRIM_ALPHA = 0.85f
