package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import io.github.solcott.activitytracker.app.segment.TagToggle
import io.github.solcott.activitytracker.app.ui.AddPhotosTile
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.RemovablePhotoTile
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCheckbox
import io.github.solcott.activitytracker.app.ui.adaptive.AppDatePickerDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSegmentedControl
import io.github.solcott.activitytracker.app.ui.adaptive.AppSheetHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.DateBounds
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.pickedDate
import io.github.solcott.activitytracker.app.ui.rememberPhotoPicks
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.toPickerMillis
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.composeApp.resources.action_done
import io.github.solcott.activitytracker.composeApp.resources.details_preparing_photos
import io.github.solcott.activitytracker.composeApp.resources.trail_add_photos
import io.github.solcott.activitytracker.composeApp.resources.trail_report_on_trail
import io.github.solcott.activitytracker.composeApp.resources.trail_report_remove_picked
import io.github.solcott.activitytracker.composeApp.resources.trail_report_surface
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.todayIn
import org.jetbrains.compose.resources.stringResource

/**
 * The status sheet (segments/trail-updates), headed Cancel, the trail's name and Post: Open or Closed, Reopens with Closed, the notice, the
 * tags as the trail report sheet groups them, up to four photos and the muted posted-as line. Post to several opens it on its trail picker.
 */
@Composable
internal fun TrailStatusSheetUi(sheet: TrailStatusSheet) {
    val send = sheet.eventSink
    AppBottomSheet(onDismiss = { send(TrailStatusEvent.Close) }, sheetState = rememberAppSheetState()) {
        if (sheet.picking) TrailPicker(sheet) else StatusForm(sheet)
    }
}

/** Post to several's first step: every trail the club looks after, ticked to post to; Done moves on to the form. */
@Composable
private fun TrailPicker(sheet: TrailStatusSheet) {
    val send = sheet.eventSink
    Column(Modifier.padding(bottom = 24.dp)) {
        AppSheetHeader(
            title = ClubStewardTexts.postToSeveral.string(),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = { send(TrailStatusEvent.Close) },
            confirmLabel = stringResource(Res.string.action_done),
            onConfirm = { send(TrailStatusEvent.DonePicking) },
            confirmEnabled = sheet.canFinishPicking,
        )
        Column(Modifier.verticalScroll(rememberScrollState())) {
            sheet.picks.forEach { pick ->
                AppListRow(
                    title = pick.name,
                    onClick = { send(TrailStatusEvent.TogglePick(pick.uri)) },
                    trailing = { AppCheckbox(checked = pick.picked, onCheckedChange = null) },
                )
            }
        }
    }
}

@Composable
private fun StatusForm(sheet: TrailStatusSheet) {
    val send = sheet.eventSink
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    val picks = rememberPhotoPicks(sheet.room.coerceAtLeast(1)) { send(TrailStatusEvent.AddPicked(it)) }
    Column(Modifier.padding(bottom = 24.dp)) {
        AppSheetHeader(
            title = sheet.title.string(),
            cancelLabel = stringResource(Res.string.action_cancel),
            onCancel = { send(TrailStatusEvent.Close) },
            confirmLabel = sheet.post.string(),
            onConfirm = { send(TrailStatusEvent.Post) },
            confirmEnabled = sheet.canPost,
        )
        Column(
            Modifier.padding(horizontal = 24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (sheet.needsClubSignIn) {
                ClubSignInNote(
                    signingIn = sheet.posting,
                    onSignIn = { send(TrailStatusEvent.SignInAsClub) },
                    contentPadding = PaddingValues(0.dp),
                )
            }
            AppSegmentedControl(
                labels = persistentListOf(sheet.openLabel.string(), sheet.closedLabel.string()),
                selected = if (sheet.closed) 1 else 0,
                onSelect = { send(TrailStatusEvent.SetClosed(it == 1)) },
                modifier = Modifier.fillMaxWidth(),
            )
            if (sheet.closed) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(sheet.reopensLabel.string(), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    AppTextButton(onClick = { pickingDate = true }) { Text(sheet.reopensText.string()) }
                }
            }
            AppTextField(
                state = sheet.notice,
                label = sheet.noticeLabel.string(),
                supportingText = sheet.noticeHint.string(),
                isError = !sheet.noticeFits,
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 2),
                modifier = Modifier.fillMaxWidth(),
            )
            TagGroup(stringResource(Res.string.trail_report_surface), sheet.surface) { send(TrailStatusEvent.Toggle(it)) }
            TagGroup(stringResource(Res.string.trail_report_on_trail), sheet.onTrail) { send(TrailStatusEvent.Toggle(it)) }
            FlexBox(
                config = {
                    wrap(FlexWrap.Wrap)
                    gap(8.dp)
                },
            ) {
                sheet.photos.forEach { photo ->
                    RemovablePhotoTile(
                        stringResource(Res.string.trail_report_remove_picked),
                        onRemove = { send(TrailStatusEvent.RemovePhoto(photo.key)) },
                        size = TILE,
                    ) {
                        AsyncImage(photo.url, photo.alt, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                }
                if (sheet.canAddPhotos && !picks.preparing) {
                    AddPhotosTile(stringResource(Res.string.trail_add_photos), onClick = { picks.choose() }, size = TILE)
                }
            }
            if (picks.preparing) Text(stringResource(Res.string.details_preparing_photos), style = MaterialTheme.typography.bodySmall)
            Text(sheet.postedAs.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            sheet.error?.let { ErrorText(it) }
        }
    }
    if (pickingDate) {
        val clock = LocalClock.current
        val zone = LocalTimeZone.current
        val future = remember(clock, zone) { DateBounds(minDateMillis = clock.todayIn(zone).toPickerMillis()) }
        AppDatePickerDialog(
            initialSelectedDateMillis = sheet.reopensOn?.toPickerMillis(),
            selectableDates = future,
            onConfirm = { millis ->
                send(TrailStatusEvent.SetReopens(millis?.let(::pickedDate)))
                pickingDate = false
            },
            onDismiss = { pickingDate = false },
        )
    }
}

@Composable
private fun TagGroup(title: String, tags: ImmutableList<TagToggle>, onToggle: (String) -> Unit) {
    Column {
        AppSectionHeader(title, inset = 0.dp)
        FlexBox(
            config = {
                wrap(FlexWrap.Wrap)
                columnGap(8.dp)
            },
        ) {
            tags.forEach { tag ->
                val warn = MaterialTheme.colorScheme.error
                AppFilterChip(
                    selected = tag.selected,
                    onClick = { onToggle(tag.value) },
                    label = { Text(tag.label.string(), color = if (tag.warns) warn else Color.Unspecified) },
                    leadingIcon = if (tag.warns) ({ PlatformIcon(AppIcon.Closed, null, tint = warn, size = 18.dp) }) else null,
                )
            }
        }
    }
}

private val TILE = 88.dp
