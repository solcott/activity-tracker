package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.mentions.MentionHost
import io.github.solcott.activitytracker.app.mentions.MentionTextField
import io.github.solcott.activitytracker.app.ui.ChoiceOptions
import io.github.solcott.activitytracker.app.ui.EditFormCardGap
import io.github.solcott.activitytracker.app.ui.ErrorRetryRow
import io.github.solcott.activitytracker.app.ui.PublishBar
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.SegmentsMap
import io.github.solcott.activitytracker.app.ui.TestTags
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppChoiceRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppFilterChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppProgressIndicator
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppSummaryStrip
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.PageRhythm
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.errorText
import io.github.solcott.activitytracker.app.ui.rememberAvatarPicker
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.create_club_about
import io.github.solcott.activitytracker.composeApp.resources.create_club_access
import io.github.solcott.activitytracker.composeApp.resources.create_club_avatar
import io.github.solcott.activitytracker.composeApp.resources.create_club_cover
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
import io.github.solcott.activitytracker.composeApp.resources.create_club_kind
import io.github.solcott.activitytracker.composeApp.resources.create_club_name
import io.github.solcott.activitytracker.composeApp.resources.create_club_photo_remove
import io.github.solcott.activitytracker.composeApp.resources.create_club_sports
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.persistentListOf
import kotlinx.io.bytestring.ByteString
import org.jetbrains.compose.resources.stringResource

/**
 * Create club (clubs/club-page, redesign-club-management D5): built like Edit profile, the cover and avatar picker at the top, then a card
 * of summary strips (Name, Sports, Kind, Home, About), each opening in place, one at a time, then the Access strips, and the Save and
 * publish bar's one filled Create club, unavailable with why on its line. A strip whose field is wrong opens itself; a failed create keeps
 * everything and says why in a banner over the bar.
 */
@CircuitInject(CreateClubScreen::class, SessionScope::class)
@Composable
@NonRestartableComposable
fun CreateClubUi(state: CreateClubState, modifier: Modifier = Modifier) = ClubForm(state, modifier)

/** Edit profile (clubs/club-page "Managing a club"): Create club's form with no handle or Access, and Save in the bar. */
@CircuitInject(EditClubProfileScreen::class, SessionScope::class)
@Composable
@NonRestartableComposable
fun EditClubProfileUi(state: CreateClubState, modifier: Modifier = Modifier) = ClubForm(state, modifier)

/** Both forms, opening on the strip [opened]: Name, or About ([CLUB_FORM_ABOUT]) where a test or a screenshot is of the description. */
@Composable
fun ClubForm(state: CreateClubState, modifier: Modifier = Modifier, opened: String = NAME) {
    var open by rememberSaveable { mutableStateOf<String?>(opened) }
    // A wrong handle opens its strip, so Create never waits on something hidden.
    val handleWrong = state.handleWrong
    @Suppress("UnnecessaryLaunchedEffect") // Opens it once when it turns wrong; a SideEffect would keep it from closing.
    LaunchedEffect(handleWrong) { if (handleWrong) open = NAME }
    val toggle = { strip: String -> open = if (open == strip) null else strip }
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    MentionHost(state.mentions, modifier) {
        AppScaffold(
            modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
            topBar = {
                AppTopBar(
                    title = CreateClubTexts.title(state.editing).string(),
                    onBack = { state.eventSink(CreateClubEvent.Back) },
                    scrollBehavior = scrollBehavior,
                )
            },
            bottomBar = { SubmitBar(state) },
        ) { padding ->
            ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(EditFormCardGap)) {
                if (state.needsClubSignIn) {
                    ClubSignInNote(
                        state.signingIn,
                        { state.eventSink(CreateClubEvent.SignInAsClub) },
                        contentPadding = PaddingValues(0.dp),
                    )
                }
                // Edit profile's fields wait for the profile: an empty form would read as a club with nothing in it.
                if (state.loaded) {
                    ClubFields(state, handleWrong, open, toggle)
                } else {
                    state.loadError?.let { ErrorRetryRow(it, { state.eventSink(CreateClubEvent.Retry) }) }
                    if (state.loadingProfile) {
                        Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            AppProgressIndicator(Modifier.testTag(TestTags.LOADING))
                        }
                    }
                }
            }
        }
    }
}

/** The form's fields: the photos, the summary strips and, for a new club, Access. */
@Composable
private fun ColumnScope.ClubFields(state: CreateClubState, handleWrong: Boolean, open: String?, toggle: (String) -> Unit) {
    ClubPhotos(state)
    AppGroup(top = 0.dp, inset = 0.dp) {
        AppSummaryStrip(
            stringResource(Res.string.create_club_name),
            state.name.text.toString(),
            open == NAME,
            { toggle(NAME) },
        ) {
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
            stringResource(Res.string.create_club_kind),
            CreateClubTexts.kind(state.kind).string(),
            open == KIND,
            { toggle(KIND) },
        ) {
            ChoiceOptions(
                CreateClubTexts.kindOptions,
                state.kind,
                onSelect = { state.eventSink(CreateClubEvent.KindChanged(it)) },
            )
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
            stringResource(Res.string.create_club_about),
            CreateClubTexts.about(state).string(),
            open == CLUB_FORM_ABOUT,
            { toggle(CLUB_FORM_ABOUT) },
        ) {
            MentionTextField(
                state.about,
                state.mentions,
                label = stringResource(Res.string.create_club_about),
                supportingText = state.namesNote?.string(),
                lineLimits = TextFieldLineLimits.MultiLine(minHeightInLines = 3),
            )
        }
    }
    // Edit profile leaves the access choices to Manage club.
    if (!state.editing) {
        AppGroup(
            title = stringResource(Res.string.create_club_access),
            top = PageRhythm.SectionGap - EditFormCardGap,
            inset = 0.dp,
        ) {
            ClubAccessStrips(
                stringResource(Res.string.create_club_find),
                state.visibility,
                ClubSettingsTexts.visibilityOptions,
                state.joinPolicy,
                state.membersShown.takeIf { state.offersMembersShown },
                open,
                toggle,
                onVisibilityChange = { state.eventSink(CreateClubEvent.VisibilityChanged(it)) },
                onJoinPolicyChange = { state.eventSink(CreateClubEvent.JoinPolicyChanged(it)) },
                onMembersShownChange = { state.eventSink(CreateClubEvent.MembersShownChanged(it)) },
            )
        }
    }
}

/**
 * The Save and publish bar (DESIGN.md "Save bar"): what it does over why it can't yet or what it makes, and Create club (Save in Edit
 * profile), with progress while it runs; a failed create or a host that didn't answer says so in a banner over it.
 */
@Composable
private fun SubmitBar(state: CreateClubState) {
    Column {
        val error = state.error
        if (error != null || state.hostUnavailable) {
            AppBanner(AppBannerTone.Error, Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text(error?.let { errorText(it) } ?: stringResource(Res.string.create_club_host_unavailable))
            }
        }
        if (state.loaded) PublishBar(state, onPublish = { state.eventSink(CreateClubEvent.Create) })
    }
}

@Composable
private fun ColumnScope.NameFields(state: CreateClubState, handleWrong: Boolean) {
    AppTextField(
        state.name,
        Modifier.fillMaxWidth(),
        label = stringResource(Res.string.create_club_name),
        // A reserved name only warns (identity/reserved-names): Create and Save stay enabled.
        warning = state.nameWarning?.string(),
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
    if (!state.placeSearch.unavailable) {
        val modes = persistentListOf(stringResource(Res.string.create_club_home_search), stringResource(Res.string.create_club_home_pin))
        AppChoiceRow(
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
            SearchField(state.placeSearch.query, stringResource(Res.string.create_club_home_search_hint), Modifier.fillMaxWidth())
            PlaceSearchResults(state.placeSearch, chosen = state.home, marksChosen = true)
        }
        HomeMode.Pin -> PinPicker(state)
    }
    if (state.home != null) {
        AppTextButton(onClick = { state.eventSink(CreateClubEvent.ClearHome) }, Modifier.flushStart()) {
            Text(stringResource(Res.string.create_club_home_clear))
        }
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

private const val NAME = "name"
private const val SPORTS = "sports"
private const val KIND = "kind"
private const val HOME = "home"
const val CLUB_FORM_ABOUT = "about"

private val PIN_MAP_HEIGHT = 240.dp

/**
 * The cover and avatar picker at the top, as Edit profile's photo (design D5): the cover filling the form's width, then a row for it and a
 * row for the avatar beside its preview in the club's rounded square, each with Add or Change and, once there is one, Remove.
 */
@Composable
private fun ClubPhotos(state: CreateClubState) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(
            Modifier.fillMaxWidth()
                .height(COVER_HEIGHT)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            PhotoImage(state.cover, state.shownSavedCover)
        }
        PhotoRow(
            stringResource(Res.string.create_club_cover),
            has = state.hasCover,
            pixels = CreateClubLimits.coverPixels,
            onPick = { state.eventSink(CreateClubEvent.CoverPicked(it)) },
            onRemove = { state.eventSink(CreateClubEvent.RemoveCover) },
        )
        AppStripDivider()
        PhotoRow(
            stringResource(Res.string.create_club_avatar),
            has = state.hasAvatar,
            pixels = CreateClubLimits.avatarPixels,
            onPick = { state.eventSink(CreateClubEvent.AvatarPicked(it)) },
            onRemove = { state.eventSink(CreateClubEvent.RemoveAvatar) },
        ) {
            Box(Modifier.size(AVATAR_SIZE).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh)) {
                PhotoImage(state.avatar, state.shownSavedAvatar)
            }
        }
    }
}

/** A picked photo's bytes, else the saved one's URL, cropped to fill; nothing for neither. */
@Composable
private fun PhotoImage(picked: ByteString?, saved: String?) {
    val model: Any? = picked?.let { remember(it) { it.toByteArray() } } ?: saved
    if (model != null) AsyncImage(model, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

/**
 * One photo's row: [leading] (the avatar's preview), its name, Remove once it has one, and Add or Change, which picks and makes it small.
 */
@Composable
@Suppress("LongParameterList") // A photo's label, whether it has one, its size, picking or removing it, and its preview.
private fun PhotoRow(
    label: String,
    has: Boolean,
    pixels: Int,
    onPick: (ByteString) -> Unit,
    onRemove: () -> Unit,
    leading: (@Composable () -> Unit)? = null,
) {
    val pick = rememberAvatarPicker(pixels, CreateClubLimits.quality, onPick)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        leading?.invoke()
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        if (has) {
            AppTextButton(onClick = onRemove) { Text(stringResource(Res.string.create_club_photo_remove)) }
        }
        AppSecondaryButton(onClick = pick) { Text(CreateClubTexts.photoAction(has).string()) }
    }
}

private val COVER_HEIGHT = 140.dp
private val AVATAR_SIZE = 56.dp
