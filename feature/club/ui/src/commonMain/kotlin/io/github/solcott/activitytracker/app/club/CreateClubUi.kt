package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.NonRestartableComposable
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
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.MenuField
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.SegmentsMap
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSegmentedControl
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.compressAvatar
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.atproto.runSuspendCatching
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_save
import io.github.solcott.activitytracker.composeApp.resources.club_edit_profile
import io.github.solcott.activitytracker.composeApp.resources.create_club_access
import io.github.solcott.activitytracker.composeApp.resources.create_club_avatar
import io.github.solcott.activitytracker.composeApp.resources.create_club_cover
import io.github.solcott.activitytracker.composeApp.resources.create_club_create
import io.github.solcott.activitytracker.composeApp.resources.create_club_description
import io.github.solcott.activitytracker.composeApp.resources.create_club_find
import io.github.solcott.activitytracker.composeApp.resources.create_club_handle
import io.github.solcott.activitytracker.composeApp.resources.create_club_handle_help
import io.github.solcott.activitytracker.composeApp.resources.create_club_handle_invalid
import io.github.solcott.activitytracker.composeApp.resources.create_club_handle_taken
import io.github.solcott.activitytracker.composeApp.resources.create_club_home
import io.github.solcott.activitytracker.composeApp.resources.create_club_home_clear
import io.github.solcott.activitytracker.composeApp.resources.create_club_home_pin
import io.github.solcott.activitytracker.composeApp.resources.create_club_home_pin_name
import io.github.solcott.activitytracker.composeApp.resources.create_club_home_search
import io.github.solcott.activitytracker.composeApp.resources.create_club_home_search_hint
import io.github.solcott.activitytracker.composeApp.resources.create_club_home_search_unavailable
import io.github.solcott.activitytracker.composeApp.resources.create_club_home_use_pin
import io.github.solcott.activitytracker.composeApp.resources.create_club_host_unavailable
import io.github.solcott.activitytracker.composeApp.resources.create_club_join
import io.github.solcott.activitytracker.composeApp.resources.create_club_members
import io.github.solcott.activitytracker.composeApp.resources.create_club_name
import io.github.solcott.activitytracker.composeApp.resources.create_club_photo_pick
import io.github.solcott.activitytracker.composeApp.resources.create_club_photo_remove
import io.github.solcott.activitytracker.composeApp.resources.create_club_photos
import io.github.solcott.activitytracker.composeApp.resources.create_club_sports
import io.github.solcott.activitytracker.composeApp.resources.create_club_title
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.vinceglb.filekit.dialogs.FileKitType
import io.github.vinceglb.filekit.dialogs.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.readBytes
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import kotlinx.io.bytestring.ByteString
import org.jetbrains.compose.resources.stringResource

/**
 * Create club (clubs/club-page, design D9): one card of summary strips (Name, Sports, Home, Description, Access), each opening in place,
 * one at a time, and Create club, the page's one primary button, under them. A strip whose field is wrong opens itself.
 */
@CircuitInject(CreateClubScreen::class, SessionScope::class)
@Composable
@NonRestartableComposable
fun CreateClubUi(state: CreateClubState, modifier: Modifier = Modifier) = ClubForm(state, modifier)

/** Edit profile (clubs/club-page "Managing a club"): Create club's strips with no handle or Access strip, and Save. */
@CircuitInject(EditClubProfileScreen::class, SessionScope::class)
@Composable
@NonRestartableComposable
fun EditClubProfileUi(state: CreateClubState, modifier: Modifier = Modifier) = ClubForm(state, modifier)

@Composable
private fun ClubForm(state: CreateClubState, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf<String?>(NAME) }
    // A wrong handle opens its strip, so Create never waits on something hidden.
    val handleWrong = state.handleWrong
    @Suppress("UnnecessaryLaunchedEffect") // Opens it once when it turns wrong; a SideEffect would keep it from closing.
    LaunchedEffect(handleWrong) { if (handleWrong) open = NAME }
    val toggle = { strip: String -> open = if (open == strip) null else strip }
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = stringResource(if (state.editing) Res.string.club_edit_profile else Res.string.create_club_title),
                onBack = { state.eventSink(CreateClubEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { padding ->
        ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (state.hostUnavailable)
                Text(stringResource(Res.string.create_club_host_unavailable), color = MaterialTheme.colorScheme.error)
            state.error?.let { ErrorText(it) }
            AppStripCard {
                AppSummaryStrip(stringResource(Res.string.create_club_name), state.name.text.toString(), open == NAME, { toggle(NAME) }) {
                    NameFields(state, handleWrong)
                }
                AppStripDivider()
                AppSummaryStrip(
                    stringResource(Res.string.create_club_sports),
                    CreateClubTexts.sports(state).string(),
                    open == SPORTS,
                    { toggle(SPORTS) },
                ) {
                    FlexBox(
                        config = {
                            wrap(FlexWrap.Wrap)
                            gap(8.dp)
                        },
                    ) {
                        state.sportOptions.forEach { sport ->
                            AppFilterChip(
                                selected = state.isChosen(sport),
                                onClick = { state.eventSink(CreateClubEvent.ToggleSport(sport)) },
                                label = { Text(ClubSearchTexts.sport(sport).string()) },
                            )
                        }
                    }
                }
                AppStripDivider()
                AppSummaryStrip(
                    stringResource(Res.string.create_club_home),
                    CreateClubTexts.home(state).string(),
                    open == HOME,
                    { toggle(HOME) },
                ) {
                    HomeFields(state)
                }
                AppStripDivider()
                AppSummaryStrip(
                    stringResource(Res.string.create_club_description),
                    state.about.text.toString(),
                    open == DESCRIPTION,
                    { toggle(DESCRIPTION) },
                ) {
                    AppTextField(state.about, Modifier.fillMaxWidth(), lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3))
                }
                AppStripDivider()
                AppSummaryStrip(
                    stringResource(Res.string.create_club_photos),
                    CreateClubTexts.photos(state).string(),
                    open == PHOTOS,
                    { toggle(PHOTOS) },
                ) {
                    PhotoFields(state)
                }
                // Edit profile leaves the access choices to Manage club.
                if (!state.editing) {
                    AppStripDivider()
                    AppSummaryStrip(
                        stringResource(Res.string.create_club_access),
                        CreateClubTexts.access(state).string(),
                        open == ACCESS,
                        { toggle(ACCESS) },
                    ) {
                        AccessFields(state)
                    }
                }
            }
            AppButton(
                onClick = { state.eventSink(CreateClubEvent.Create) },
                modifier = Modifier.fillMaxWidth(),
                enabled = state.canSubmit,
            ) {
                Text(stringResource(if (state.editing) Res.string.action_save else Res.string.create_club_create))
            }
        }
    }
}

@Composable
private fun ColumnScope.NameFields(state: CreateClubState, handleWrong: Boolean) {
    AppTextField(
        state.name,
        Modifier.fillMaxWidth(),
        label = stringResource(Res.string.create_club_name),
        lineLimits = TextFieldLineLimits.SingleLine,
    )
    // A club's handle is its account's, which Edit profile doesn't change.
    if (state.editing) return
    AppTextField(
        state.handle,
        Modifier.fillMaxWidth(),
        label = stringResource(Res.string.create_club_handle),
        isError = handleWrong,
        supportingText =
            state.fullHandle.let { full ->
                when {
                    state.handleTaken && full != null -> stringResource(Res.string.create_club_handle_taken, full)
                    handleWrong -> stringResource(Res.string.create_club_handle_invalid)
                    else -> full?.let { stringResource(Res.string.create_club_handle_help, it) }
                }
            },
        lineLimits = TextFieldLineLimits.SingleLine,
    )
}

/** Search by name or a pin on the map (design D10); the pin alone when the AppView has no geocoder. */
@Composable
private fun ColumnScope.HomeFields(state: CreateClubState) {
    if (!state.placeSearchUnavailable) {
        val modes = persistentListOf(stringResource(Res.string.create_club_home_search), stringResource(Res.string.create_club_home_pin))
        AppSegmentedControl(
            modes,
            selected = state.homeMode.ordinal,
            onSelect = { state.eventSink(CreateClubEvent.HomeModeChanged(HomeMode.entries[it])) },
        )
    } else {
        Text(
            stringResource(Res.string.create_club_home_search_unavailable),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    when (state.homeMode) {
        HomeMode.Search -> {
            SearchField(state.placeQuery, stringResource(Res.string.create_club_home_search_hint), Modifier.fillMaxWidth())
            state.places.forEachIndexed { index, place ->
                AppListRow(
                    place.name,
                    onClick = { state.eventSink(CreateClubEvent.PlaceChosen(index)) },
                    selected = place == state.home,
                    placement = HighlightPlacement.Bleed,
                )
            }
            state.placeAttribution
                ?.takeIf { state.places.isNotEmpty() }
                ?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        HomeMode.Pin -> PinPicker(state)
    }
    if (state.home != null) {
        AppTextButton(onClick = { state.eventSink(CreateClubEvent.ClearHome) }) { Text(stringResource(Res.string.create_club_home_clear)) }
    }
}

/** A map with a fixed centre mark the athlete pans under, and the spot's name typed by hand. */
@Composable
private fun ColumnScope.PinPicker(state: CreateClubState) {
    // Asked once, so a new home chosen while the pin shows doesn't move the map under it.
    val camera = remember { state.pinCamera }
    Box(Modifier.fillMaxWidth().height(PIN_MAP_HEIGHT).clip(RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
        SegmentsMap(
            segments = persistentListOf(),
            selected = null,
            camera = camera,
            onViewport = { state.eventSink(CreateClubEvent.PinMoved(it.centerLat, it.centerLng)) },
            onSelect = {},
            modifier = Modifier.matchParentSize(),
        )
        Box(Modifier.size(20.dp).border(3.dp, MaterialTheme.colorScheme.primary, CircleShape))
    }
    AppTextField(
        state.pinName,
        Modifier.fillMaxWidth(),
        label = stringResource(Res.string.create_club_home_pin_name),
        lineLimits = TextFieldLineLimits.SingleLine,
    )
    AppSecondaryButton(onClick = { state.eventSink(CreateClubEvent.UsePin) }, enabled = state.canUsePin) {
        Text(stringResource(Res.string.create_club_home_use_pin))
    }
}

@Composable
private fun ColumnScope.AccessFields(state: CreateClubState) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MenuField(
            shown = CreateClubTexts.visibility(state.visibility).string(),
            label = stringResource(Res.string.create_club_find),
            items =
                CreateClubTexts.visibilities
                    .map { value ->
                        AppMenuItem(CreateClubTexts.visibility(value).string(), checked = value == state.visibility) {
                            state.eventSink(CreateClubEvent.VisibilityChanged(value))
                        }
                    }
                    .toImmutableList(),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            CreateClubTexts.visibilityHelp(state.visibility).string(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    MenuField(
        shown = CreateClubTexts.joinPolicy(state.joinPolicy).string(),
        label = stringResource(Res.string.create_club_join),
        items =
            CreateClubTexts.joinPolicies
                .map { value ->
                    AppMenuItem(CreateClubTexts.joinPolicy(value).string(), checked = value == state.joinPolicy) {
                        state.eventSink(CreateClubEvent.JoinPolicyChanged(value))
                    }
                }
                .toImmutableList(),
        modifier = Modifier.fillMaxWidth(),
    )
    MenuField(
        shown = CreateClubTexts.members(state.membersPublic).string(),
        label = stringResource(Res.string.create_club_members),
        items =
            listOf(false, true)
                .map { public ->
                    AppMenuItem(CreateClubTexts.members(public).string(), checked = public == state.membersPublic) {
                        state.eventSink(CreateClubEvent.MembersPublicChanged(public))
                    }
                }
                .toImmutableList(),
        modifier = Modifier.fillMaxWidth(),
    )
}

private const val NAME = "name"
private const val SPORTS = "sports"
private const val HOME = "home"
private const val DESCRIPTION = "description"
private const val ACCESS = "access"
private const val PHOTOS = "photos"

private val PIN_MAP_HEIGHT = 240.dp

/** The avatar and the cover, each picked from the device, made small here, and shown before the club is created. */
@Composable
private fun PhotoFields(state: CreateClubState) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        PhotoField(
            stringResource(Res.string.create_club_avatar),
            state.avatar,
            state.keptAvatar,
            CreateClubLimits.avatarPixels,
            onPick = { state.eventSink(CreateClubEvent.AvatarPicked(it)) },
            onRemove = { state.eventSink(CreateClubEvent.RemoveAvatar) },
        )
        PhotoField(
            stringResource(Res.string.create_club_cover),
            state.cover,
            state.keptCover,
            CreateClubLimits.coverPixels,
            onPick = { state.eventSink(CreateClubEvent.CoverPicked(it)) },
            onRemove = { state.eventSink(CreateClubEvent.RemoveCover) },
        )
    }
}

@Composable
@Suppress("LongParameterList") // A photo's label, the picked and the kept one, its size, and picking or removing it.
private fun PhotoField(label: String, photo: ByteString?, kept: Boolean, pixels: Int, onPick: (ByteString) -> Unit, onRemove: () -> Unit) {
    val scope = rememberCoroutineScope()
    val pick =
        rememberFilePickerLauncher(type = FileKitType.Image) { file ->
            file ?: return@rememberFilePickerLauncher
            scope.launch {
                runSuspendCatching { compressAvatar(file.readBytes(), pixels, CreateClubLimits.quality) }
                    .onSuccess { onPick(ByteString(it)) }
            }
        }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(PHOTO_SIZE).clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
            if (photo != null) {
                val bytes = remember(photo) { photo.toByteArray() }
                AsyncImage(bytes, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (photo != null || kept) {
            AppTextButton(onClick = onRemove) { Text(stringResource(Res.string.create_club_photo_remove)) }
        }
        AppSecondaryButton(onClick = { pick.launch() }) { Text(stringResource(Res.string.create_club_photo_pick)) }
    }
}

private val PHOTO_SIZE = 56.dp
