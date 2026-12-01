package io.github.solcott.activitytracker.app.profile

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.AvatarFrame
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.VisibilityPicker
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitch
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.compressAvatar
import io.github.solcott.activitytracker.app.ui.countryName
import io.github.solcott.activitytracker.app.ui.detailGroupLabel
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.app.ui.visibilityScopeLabel
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_sign_in_again
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_approve_followers
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_approve_followers_help
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_description
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_details_heading
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_display_name
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_locality
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_photo_change
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_photo_remove
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_region
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_title
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.DetailGroup
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.readBytes
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import kotlinx.io.bytestring.ByteString
import org.jetbrains.compose.resources.stringResource

/**
 * Edit profile, laid out like the profile it edits: the photo beside the name over the name, bio and sports in one card, then each detail
 * group folded to a line saying what it holds and who may see it, opening in place to edit both (one at a time, and any whose fields don't
 * hold a valid value), then Approve followers. Save is in the bar; a failed save or the need to sign in again shows at the top.
 */
@CircuitInject(EditProfileScreen::class, SessionScope::class)
@Composable
fun EditProfileUi(state: EditProfileState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(Res.string.edit_profile_title),
                onBack = { state.eventSink(EditProfileEvent.Back) },
                scrollBehavior = scrollBehavior,
                actions = {
                    if (state.loaded) {
                        AppTextButton(onClick = { state.eventSink(EditProfileEvent.Save) }, enabled = state.canSave) {
                            Text(LabelText.save(state.saving).string())
                        }
                    }
                },
            )
        },
    ) { padding ->
        ContentStateLayout(state.content, UiError.Kind.LoadProfile, { state.eventSink(EditProfileEvent.Retry) }, contentPadding = padding) {
            ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                state.signInAgainNotice?.let { notice ->
                    ErrorText(notice.error)
                    if (notice.offersSignInAgain) {
                        AppSecondaryButton(onClick = { state.eventSink(EditProfileEvent.SignInAgain) }) {
                            Text(stringResource(Res.string.action_sign_in_again))
                        }
                    }
                }
                IdentityCard(state)
                DetailsCard(state)
                AppCard { ApproveFollowers(state, Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) }
            }
        }
    }
}

/** The photo beside the name as it will show, then the name, bio and sports: everything everyone sees, in one card. */
@Composable
private fun IdentityCard(state: EditProfileState, modifier: Modifier = Modifier) {
    AppCard(modifier) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                EditableAvatar(state)
                val name = state.displayName.text.toString().trim()
                Text(
                    name.ifEmpty { stringResource(Res.string.edit_profile_display_name) },
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (name.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            LimitedTextField(
                state.displayName,
                label = stringResource(Res.string.edit_profile_display_name),
                counter = state.displayNameCounter.takeIf { state.displayNameCounterShown || !state.displayNameValid },
                isError = !state.displayNameValid,
                enabled = state.loaded,
                singleLine = true,
            )
            LimitedTextField(
                state.description,
                label = stringResource(Res.string.edit_profile_description),
                counter = state.descriptionCounter.takeIf { state.descriptionCounterShown || !state.descriptionValid },
                isError = !state.descriptionValid,
                enabled = state.loaded,
                singleLine = false,
            )
            SportsField(state, Modifier.padding(top = 4.dp))
        }
    }
}

/**
 * The profile photo at the profile's size, with a pencil badge; a tap opens Change photo (picked, then downscaled and compressed here) and,
 * when there is one, Remove photo.
 */
@Composable
private fun EditableAvatar(state: EditProfileState, modifier: Modifier = Modifier) {
    val scope = rememberCoroutineScope()
    val pick =
        rememberFilePickerLauncher(type = FileKitType.Image) { file ->
            file ?: return@rememberFilePickerLauncher
            scope.launch {
                runSuspendCatching { compressAvatar(file.readBytes(), EditProfileLimits.avatarPixels, EditProfileLimits.avatarQuality) }
                    .onSuccess { state.eventSink(EditProfileEvent.AvatarPicked(ByteString(it))) }
            }
        }
    var menu by remember { mutableStateOf(false) }
    val editLabel = EditProfileTexts.photoEdit.string()
    val change = stringResource(Res.string.edit_profile_photo_change)
    val remove = stringResource(Res.string.edit_profile_photo_remove)
    Box(modifier) {
        Box(
            Modifier.clip(CircleShape)
                .clickable(enabled = state.loaded, onClickLabel = editLabel, role = Role.Button) {
                    if (state.avatar == null) pick.launch() else menu = true
                }
                .semantics { contentDescription = if (state.avatar == null) change else editLabel },
        ) {
            val name = state.displayName.text.toString()
            when (val avatar = state.avatar) {
                is AvatarImage.Saved -> Avatar(avatar.url, name, AVATAR_SIZE)
                is AvatarImage.Picked ->
                    AvatarFrame(name, AVATAR_SIZE) {
                        val bytes = remember(avatar) { avatar.jpeg.toByteArray() }
                        AsyncImage(bytes, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                null -> Avatar(null, name, AVATAR_SIZE)
            }
        }
        // The badge: the brand's fill ringed in the card's colour, so it reads as sitting on the photo's edge.
        Box(
            Modifier.align(Alignment.BottomEnd)
                .size(BADGE_SIZE)
                .border(2.dp, MaterialTheme.colorScheme.surfaceContainerLow, CircleShape)
                .padding(2.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center,
        ) {
            PlatformIcon(AppIcon.ManualEntry, null, size = 14.dp, tint = MaterialTheme.colorScheme.onPrimary)
        }
        AppMenu(
            expanded = menu,
            onDismiss = { menu = false },
            items =
                persistentListOf(
                    AppMenuItem(change) { pick.launch() },
                    AppMenuItem(remove, destructive = true) { state.eventSink(EditProfileEvent.RemoveAvatar) },
                ),
        )
    }
}

private val AVATAR_SIZE = 80.dp
private val BADGE_SIZE = 28.dp

/** The detail groups under their heading, each folded to a strip, split by hairlines in one card. */
@Composable
private fun DetailsCard(state: EditProfileState, modifier: Modifier = Modifier) {
    // A group's name, kept across a rotation; the one open strip, or none.
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(Modifier.padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(stringResource(Res.string.edit_profile_details_heading), style = MaterialTheme.typography.titleSmall)
            Text(
                EditProfileTexts.detailsHelp.string(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppCard {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                DetailGroup.profile.forEachIndexed { index, group ->
                    if (index > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(MaterialTheme.colorScheme.outlineVariant))
                    DetailStrip(
                        group,
                        state,
                        // An invalid group stays open so its error shows, since Save waits on it.
                        isOpen = open == group.name || !state.groupValid(group),
                        onToggle = { open = if (open == group.name) null else group.name },
                    ) {
                        when (group) {
                            DetailGroup.Location -> {
                                DetailTextField(state, state.locality, stringResource(Res.string.edit_profile_locality))
                                DetailTextField(state, state.region, stringResource(Res.string.edit_profile_region))
                                CountryField(
                                    state.country,
                                    { state.eventSink(EditProfileEvent.CountryChanged(it)) },
                                    enabled = state.loaded,
                                )
                            }
                            DetailGroup.BirthDate ->
                                BirthDateField(
                                    state.birthDate,
                                    EditProfileTexts.birthDate(state)?.string().orEmpty(),
                                    { state.eventSink(EditProfileEvent.BirthDateChanged(it)) },
                                    enabled = state.loaded,
                                )
                            DetailGroup.Gender ->
                                GenderField(state, { state.eventSink(EditProfileEvent.GenderChanged(it)) }, enabled = state.loaded)
                            DetailGroup.Body -> {
                                HeightFields(state)
                                AppTextField(
                                    state.weight,
                                    modifier = Modifier.fillMaxWidth(),
                                    enabled = state.loaded,
                                    label = state.weightLabel.string(),
                                    isError = !state.weightValid,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    lineLimits = TextFieldLineLimits.SingleLine,
                                )
                            }
                            DetailGroup.Training -> Unit
                        }
                    }
                }
            }
        }
    }
}

/**
 * One detail group as a strip: its name over what it holds, who may see it (as the profile's About card marks it, nothing for Public) and a
 * chevron. Open, its fields follow, then who may see all of them. The warning that it was public until now shows either way.
 */
@Composable
private fun DetailStrip(
    group: DetailGroup,
    state: EditProfileState,
    isOpen: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    fields: @Composable ColumnScope.() -> Unit,
) {
    val country = state.country.takeIf { it.isNotEmpty() }?.let { countryName(it) }
    val audience = EditProfileTexts.audience(state, group)?.string()
    val audienceDescription = EditProfileTexts.audienceDescription(state, group)?.string()
    Column(modifier.animateContentSize()) {
        Row(
            Modifier.fillMaxWidth()
                .highlight(placement = HighlightPlacement.Bleed)
                .clickable(role = Role.Button, onClick = onToggle)
                .highlightInset(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(detailGroupLabel(group), style = MaterialTheme.typography.bodyLarge)
                Text(
                    EditProfileTexts.summary(state, group, country).string(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (audience != null) {
                Row(
                    Modifier.semantics { audienceDescription?.let { contentDescription = it } },
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    PlatformIcon(AppIcon.Lock, null, size = 12.dp, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(audience, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            PlatformIcon(if (isOpen) AppIcon.ChevronUp else AppIcon.ChevronDown, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.isNowHidden(group)) {
            Text(
                EditProfileTexts.nowHidden(group).string(),
                Modifier.padding(bottom = 12.dp),
                color = MaterialTheme.colorScheme.tertiary,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        if (isOpen) {
            Column(Modifier.padding(bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                fields()
                VisibilityPicker(
                    state.visibilityOf(group),
                    { state.eventSink(EditProfileEvent.VisibilityChanged(group, it)) },
                    state.approveFollowers,
                    Modifier.fillMaxWidth().padding(top = 4.dp),
                    enabled = state.loaded,
                    // Named for every field it covers, so it doesn't read as belonging to the last field above it.
                    label = visibilityScopeLabel(group),
                )
            }
        }
    }
}

/** The Approve followers switch, with what turning it on means. */
@Composable
private fun ApproveFollowers(state: EditProfileState, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.fillMaxWidth()
                .highlight(placement = HighlightPlacement.Bleed)
                .toggleable(state.approveFollowers, enabled = state.loaded && !state.saving, role = Role.Switch) {
                    state.eventSink(EditProfileEvent.ApproveFollowersChanged(it))
                }
                .highlightInset(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(stringResource(Res.string.edit_profile_approve_followers), Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            AppSwitch(state.approveFollowers, onCheckedChange = null, enabled = state.loaded && !state.saving)
        }
        Text(
            stringResource(Res.string.edit_profile_approve_followers_help),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** A locality, region or self-described gender, with its counter against the detail limit. */
@Composable
internal fun DetailTextField(
    state: EditProfileState,
    field: TextFieldState,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = state.loaded,
) {
    val text = field.text.toString()
    val valid = state.detailValid(text)
    LimitedTextField(
        field,
        label = label,
        counter =
            EditProfileTexts.counter(text, EditProfileLimits.detail).takeIf {
                !valid || EditProfileTexts.counterShown(text, EditProfileLimits.detail)
            },
        isError = !valid,
        enabled = enabled,
        singleLine = true,
        modifier = modifier,
    )
}

/**
 * A text field with its length [counter] under it (null while the limit is far), which turns to an error when the text is too long
 * ([isError]).
 */
@Composable
private fun LimitedTextField(
    state: TextFieldState,
    label: String,
    counter: AppText?,
    isError: Boolean,
    enabled: Boolean,
    singleLine: Boolean,
    modifier: Modifier = Modifier,
) {
    AppTextField(
        state,
        modifier = modifier.fillMaxWidth(),
        enabled = enabled,
        label = label,
        supportingText = counter?.string(),
        isError = isError,
        lineLimits = if (singleLine) TextFieldLineLimits.SingleLine else TextFieldLineLimits.MultiLine(minHeightInLines = 3),
    )
}
