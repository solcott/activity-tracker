package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.MapCameraRequest
import io.github.solcott.activitytracker.app.PublishesNew
import io.github.solcott.activitytracker.app.SegmentsMap
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.mentions.MentionPickerState
import io.github.solcott.activitytracker.app.mentions.MentionTexts
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.ChoiceOption
import io.github.solcott.activitytracker.app.text.VerificationTexts
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubKind
import io.github.solcott.activitytracker.lexicon.app.ClubVisibility
import io.github.solcott.activitytracker.lexicon.app.PlaceView
import io.github.solcott.activitytracker.lexicon.app.SegmentSportGroup
import io.github.solcott.activitytracker.lexicon.app.of
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.graphemeCount
import io.github.solcott.activitytracker.location.e7ToDegrees
import io.github.solcott.activitytracker.textfield.TextFieldState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.io.bytestring.ByteString

/** Create club (clubs/club-hosting, clubs/club-page): a new club on the app's group host, its creator its owner. */
@CircuitSerializable(SessionScope::class) data object CreateClubScreen : Screen

/**
 * Edit profile (clubs/club-page "Managing a club"): [club]'s (its DID) name, description, sports, home and photos, on Create club's strips
 * with no handle or Access strip; the access choices stay in Manage club.
 */
@CircuitSerializable(SessionScope::class) data class EditClubProfileScreen(val club: String) : Screen

/** How the Home strip finds the club's place (design D10): by name through the AppView, or a pin on the map with a typed name. */
enum class HomeMode {
    Search,
    Pin,
}

@Immutable
data class CreateClubState(
    val name: TextFieldState,
    /** The handle's own part, before [domain]; it follows the name until the athlete edits it. */
    val handle: TextFieldState,
    /** The host's handle suffix (`.clubs.example.com`); null while it's asked, or when no host answers, when the club can't be made. */
    val domain: String?,
    /** Whether the host was asked and didn't answer. */
    val hostUnavailable: Boolean = false,
    /** The host says another account has [fullHandle], as it answered while typing or when creating. */
    val handleTaken: Boolean = false,
    /** Chosen sport groups, in the app's order. */
    val sports: ImmutableList<String> = persistentListOf(),
    /** What the club says about itself; `about`, since Swift export drops a member named `description`. */
    val about: TextFieldState,
    /** The club's picture, a JPEG already made small ([CreateClubLimits.avatarPixels]); null for none. */
    val avatar: ByteString? = null,
    /** The header's cover photo, a JPEG already made small ([CreateClubLimits.coverPixels]); null for none. */
    val cover: ByteString? = null,
    /** The club's home, chosen from search or pinned; null for none, which is allowed. */
    val home: PlaceView? = null,
    val homeMode: HomeMode = HomeMode.Search,
    /** The place search, by name; with no geocoder on the AppView ([PlaceSearchFields.unavailable]) only the pin is offered. */
    val placeSearch: PlaceSearchFields = PlaceSearchFields(),
    /** Where the pin is: the map's centre, 1e-7 degrees; null until the map reports it. */
    val pinLat: Int? = null,
    val pinLng: Int? = null,
    /** The pinned place's name, typed. */
    val pinName: TextFieldState,
    /** A [ClubKind] value: a club, or a trail organization (clubs/trail-stewards), which may apply to look after trails. */
    val kind: String = ClubKind.CLUB,
    /** A [ClubVisibility] value: the new club's, Public by default, or the saved one's, which Edit profile doesn't change. */
    val visibility: String = ClubVisibility.PUBLIC,
    /** Whether [visibility] is the club's: in Edit profile, only once the club has been read. */
    val visibilityKnown: Boolean = true,
    /** A [JoinPolicy] value; Approve requests by default. */
    val joinPolicy: String = JoinPolicy.APPROVAL,
    /** "Show members to anyone", off by default; created only while [offersMembersShown]. */
    val membersShown: Boolean = false,
    val creating: Boolean = false,
    /** Why the last create failed; everything entered stays. */
    val error: UiError? = null,
    /** Edit profile ([EditClubProfileScreen]): no handle or Access strip, and Save in Create's place. */
    val editing: Boolean = false,
    /** Whether Edit profile has read the club's profile; its fields wait until it has. */
    val loaded: Boolean = true,
    /** Why Edit profile couldn't read the club's profile, said with Retry. */
    val loadError: UiError? = null,
    /** The club's avatar and cover as saved, kept until removed or replaced, in Edit profile. */
    val keptAvatar: Boolean = false,
    val keptCover: Boolean = false,
    /** Where the kept avatar and cover show from, as the AppView serves them; null while unknown, when the picker shows a placeholder. */
    val savedAvatar: String? = null,
    val savedCover: String? = null,
    /**
     * The reservation the typed name falls under for an organization that doesn't own this club (identity/reserved-names), as written, or
     * null: checked once typing pauses, and only ever a warning, never holding Create or Save back.
     */
    val reservedName: String? = null,
    /** Edit profile: this device has no session as the club that may upload its photos, so the form offers Sign in as the club. */
    val needsClubSignIn: Boolean = false,
    /** Signing in as the club, in the browser. */
    val signingIn: Boolean = false,
    /** The description's mentions (feed/mentions). */
    val mentions: MentionPickerState = MentionPickerState(),
    val eventSink: (CreateClubEvent) -> Unit = {},
) : CircuitUiState, PublishesNew {
    /** Edit profile is still reading the profile, with nothing to say in its place: progress stands where the fields go. */
    val loadingProfile: Boolean
        get() = !loaded && loadError == null && !needsClubSignIn

    /** The bar's first line: what pressing it does ([CreateClubTexts.barTitle]). */
    override val publishTitle: AppText
        get() = CreateClubTexts.barTitle(editing)

    /** The bar's second line: why it can't yet, or what it makes ([CreateClubTexts.barLine]). */
    override val publishLine: AppText
        get() = CreateClubTexts.barLine(this)

    /** Create club, or Save in Edit profile. */
    override val publishLabel: AppText
        get() = CreateClubTexts.submit(editing)

    /** Creating or saving. */
    override val publishing: Boolean
        get() = creating

    /** The bar's action can be pressed ([canSubmit]). */
    override val canPublish: Boolean
        get() = canSubmit

    /** The name field's warning while [reservedName] is someone else's: the club will show as its handle. Null for none. */
    val nameWarning: AppText?
        get() = reservedName?.let { VerificationTexts.fieldWarning(it, club = true) }

    /**
     * Under the description, that anyone can read the names in it: while it mentions a person and the club is known not to be Private. It
     * goes by the text and the visibility alone, so it's the same whoever is mentioned and tells nothing of them.
     */
    val namesNote: AppText?
        get() =
            MentionTexts.anyoneReadsNames.takeIf {
                visibilityKnown && visibility != ClubVisibility.PRIVATE && mentions.draft.links.any { link -> !link.isPlace }
            }

    /** Every sport group a club may ride, in the app's order. */
    val sportOptions: ImmutableList<String>
        get() = SegmentSportGroup.all.toImmutableList()

    fun isChosen(sport: String): Boolean = sport in sports

    /** Within the lexicon's limits, which count graphemes (an emoji is one) and UTF-16 units. */
    val nameValid: Boolean
        get() =
            name.text.isNotBlank() &&
                graphemeCount(name.text.toString()) <= AboutRecord.MAX_DISPLAY_NAME_GRAPHEMES &&
                name.text.length <= AboutRecord.MAX_DISPLAY_NAME_LENGTH

    /** Lowercase letters, digits and inner hyphens, 3 to 30 of them, as the host's handles take. */
    val handleValid: Boolean
        get() = CreateClubLimits.isHandle(handle.text)

    /** The handle has text and it isn't one the host takes, or another club has it: its strip opens and says why. */
    val handleWrong: Boolean
        get() = handle.text.isNotEmpty() && (!handleValid || handleTaken)

    /** Create is offered once there is a name, a sport and a valid handle no one has on a host that answered, and isn't already running. */
    val canCreate: Boolean
        get() = nameValid && handleValid && !handleTaken && sports.isNotEmpty() && domain != null && !creating

    /** Edit profile saves once it has loaded, with a name and a sport, and isn't already saving. */
    val canSave: Boolean
        get() = loaded && nameValid && sports.isNotEmpty() && !creating

    /** The form's one primary button is enabled: Create club, or Save in Edit profile. */
    val canSubmit: Boolean
        get() = if (editing) canSave else canCreate

    /** Show members to anyone is offered for a Public or Unlisted club being created; a Private club never shows its members. */
    val offersMembersShown: Boolean
        get() = !editing && visibility != ClubVisibility.PRIVATE

    /** Whether the club has an avatar: one picked, or the saved one kept. */
    val hasAvatar: Boolean
        get() = avatar != null || keptAvatar

    /** Whether the club has a cover: one picked, or the saved one kept. */
    val hasCover: Boolean
        get() = cover != null || keptCover

    /** Where the saved avatar shows from while it is kept and nothing new is picked; null otherwise, when [avatar] or nothing shows. */
    val shownSavedAvatar: String?
        get() = savedAvatar.takeIf { keptAvatar && avatar == null }

    /** Where the saved cover shows from while it is kept and nothing new is picked; null otherwise, when [cover] or nothing shows. */
    val shownSavedCover: String?
        get() = savedCover.takeIf { keptCover && cover == null }

    /** The pin can become the home once the map has placed it and the place is named. */
    val canUsePin: Boolean
        get() = pinLat != null && pinLng != null && pinName.text.isNotBlank()

    /** Where the pin's map opens: the home already chosen, else the middle of the US, the region place search covers. */
    val pinCamera: MapCameraRequest
        get() =
            home?.let { MapCameraRequest(PIN_CAMERA, it.lat.e7ToDegrees(), it.lng.e7ToDegrees(), zoom = PLACE_ZOOM) }
                ?: MapCameraRequest(PIN_CAMERA, US_LAT, US_LNG, zoom = US_ZOOM)

    /** The pin's map draws no lines. */
    val pinMap: SegmentsMap
        get() = SegmentsMap.of(emptyList(), selected = null)

    /** Under the handle: that it's taken, that the host won't take it, or what it will read as; null with nothing to say. */
    val handleLine: AppText?
        get() {
            val full = fullHandle
            return when {
                handleTaken && full != null -> AppText.named("create_club_handle_taken", AppText.written(full))
                handleWrong -> AppText.named("create_club_handle_invalid")
                else -> full?.let { AppText.named("create_club_handle_help", AppText.written(it)) }
            }
        }

    /** `lonepeak.clubs.example.com`, as the club's handle will read; null without a host. */
    val fullHandle: String?
        get() = domain?.let { "${handle.text}$it" }

    private companion object {
        const val PIN_CAMERA = 1
        const val US_LAT = 39.5
        const val US_LNG = -98.35
        const val US_ZOOM = 3.0
        const val PLACE_ZOOM = 11.0
    }
}

sealed interface CreateClubEvent {
    data object Back : CreateClubEvent

    data class ToggleSport(val sport: String) : CreateClubEvent

    data class HomeModeChanged(val mode: HomeMode) : CreateClubEvent

    /** The map's centre moved to [lat], [lng] (1e-7 degrees). */
    data class PinMoved(val lat: Int, val lng: Int) : CreateClubEvent

    /** Makes the pin, with its typed name, the home. */
    data object UsePin : CreateClubEvent

    data object ClearHome : CreateClubEvent

    data class KindChanged(val kind: String) : CreateClubEvent

    data class VisibilityChanged(val visibility: String) : CreateClubEvent

    data class JoinPolicyChanged(val joinPolicy: String) : CreateClubEvent

    data class MembersShownChanged(val shown: Boolean) : CreateClubEvent

    /** [jpeg] is already downscaled and compressed ([CreateClubLimits]). */
    data class AvatarPicked(val jpeg: ByteString) : CreateClubEvent

    data object RemoveAvatar : CreateClubEvent

    /** [jpeg] is already downscaled and compressed ([CreateClubLimits]). */
    data class CoverPicked(val jpeg: ByteString) : CreateClubEvent

    data object RemoveCover : CreateClubEvent

    data object Create : CreateClubEvent

    data object DismissError : CreateClubEvent

    /** Reads the club's profile again, after [CreateClubState.loadError]. */
    data object Retry : CreateClubEvent

    /** Signs in as the club again, while [CreateClubState.needsClubSignIn]. */
    data object SignInAsClub : CreateClubEvent
}

/**
 * How picked club photos are made small, the same on every platform, under the lexicon's 2 MB for each, and which handles the host takes.
 */
object CreateClubLimits {
    /** An avatar shows small: a 512 px JPEG. */
    val avatarPixels: Int
        get() = 512

    /** A cover fills the header's width: a 1600 px JPEG. */
    val coverPixels: Int
        get() = 1600

    val quality: Int
        get() = 80

    /** A handle's own part the host takes: lowercase letters, digits and inner hyphens, 3 to 30 of them. */
    fun isHandle(text: CharSequence): Boolean = CLUB_HANDLE.matches(text)
}

// Outside CreateClubLimits: a Regex property makes the object unstable to the Compose stability check.
private val CLUB_HANDLE = Regex("^[a-z0-9][a-z0-9-]{1,28}[a-z0-9]$")

/** What Create club's strips say (dev/shared-display-text). */
@Suppress("TooManyFunctions") // One text per strip and choice.
object CreateClubTexts {
    /** The page's title: Edit profile for a club's own profile, else Create club. */
    fun title(editing: Boolean): AppText = AppText.named(if (editing) "club_edit_profile" else "create_club_title")

    /**
     * The page's one action: Save for a club's own profile, else Create club, or Create in a bar (`inBar`), where the title beside it
     * already names the club.
     */
    fun submit(editing: Boolean, inBar: Boolean = false): AppText =
        AppText.named(
            when {
                editing -> "action_save"
                inBar -> "create_club_create_short"
                else -> "create_club_create"
            },
        )

    /** The Sports strip's summary: the chosen sports joined, or "Pick at least one". */
    fun sports(state: CreateClubState): AppText =
        AppText.joined(state.sports.map { ClubSearchTexts.sport(it) }) ?: AppText.named("create_club_sports_none")

    /** The Home strip's summary: the place's name, or "None". */
    fun home(state: CreateClubState): AppText = state.home?.name?.let(AppText::written) ?: AppText.named("create_club_home_none")

    /** The About strip's summary: what the club says, or "None". */
    fun about(state: CreateClubState): AppText =
        state.about.text.toString().trim().takeIf { it.isNotEmpty() }?.let(AppText::written) ?: AppText.named("create_club_home_none")

    /** The Save and publish bar's title (design D5): what pressing it does. */
    fun barTitle(editing: Boolean): AppText = AppText.named(if (editing) "create_club_bar_save" else "create_club_bar_create")

    /**
     * The bar's line: why it can't yet (no host, no name, no sport, a handle the host won't take) or, once it can, what it makes: the
     * club's handle and how it's found and joined, or, editing, who sees the profile.
     */
    fun barLine(state: CreateClubState): AppText =
        when {
            !state.editing && state.domain == null -> AppText.named("create_club_host_unavailable")
            !state.nameValid -> AppText.named("create_club_bar_needs_name")
            state.sports.isEmpty() -> AppText.named("create_club_bar_needs_sport")
            !state.editing && (!state.handleValid || state.handleTaken) -> AppText.named("create_club_bar_needs_handle")
            state.editing -> AppText.named("create_club_bar_save_line")
            else -> AppText.dotted(AppText.written(state.fullHandle.orEmpty()), visibility(state.visibility), joinPolicy(state.joinPolicy))
        }

    /** Club or Trail organization. */
    fun kind(kind: String): AppText = AppText.named("create_club_kind_${ClubKind.of(kind)}")

    /** What a kind is: a club, or a trail organization that may apply to look after trails. */
    fun kindHelp(kind: String): AppText = AppText.named("create_club_kind_${ClubKind.of(kind)}_help")

    /** The kinds, in order. */
    val kinds: ImmutableList<String> =
        persistentListOf(
            ClubKind.CLUB,
            ClubKind.ORGANIZATION,
            ClubKind.LAND_MANAGER,
            ClubKind.LEAGUE,
            ClubKind.TEAM,
            ClubKind.RACE_ORGANIZER,
        )

    /** Each kind with what it is, keyed by a [ClubKind] value. */
    val kindOptions: ImmutableList<ChoiceOption> = kinds.map { ChoiceOption(it, kind(it), kindHelp(it)) }.toImmutableList()

    /** The cover and avatar picker's actions and names (design D5). */
    fun photoAction(has: Boolean): AppText = AppText.named(if (has) "create_club_photo_change" else "create_club_photo_add")

    /** Public, Unlisted or Private. */
    fun visibility(visibility: String): AppText = AppText.named("create_club_visibility_$visibility")

    /** A visibility's one line of help. */
    fun visibilityHelp(visibility: String): AppText = AppText.named("create_club_visibility_${visibility}_help")

    /** Anyone can join, Approve requests or Invite only. */
    fun joinPolicy(joinPolicy: String): AppText =
        AppText.named(
            when (joinPolicy) {
                JoinPolicy.OPEN -> "club_join_open"
                JoinPolicy.INVITE -> "club_join_invite"
                else -> "club_join_approval"
            },
        )

    /** "Show members to anyone" and what it means, in Create club and Manage club. */
    val membersShown: AppText = AppText.named("club_members_shown")
    val membersShownLine: AppText = AppText.named("club_members_shown_line")

    /** The choices each Access row offers, in order. */
    val visibilities: ImmutableList<String> = persistentListOf(ClubVisibility.PUBLIC, ClubVisibility.UNLISTED, ClubVisibility.PRIVATE)
    val joinPolicies: ImmutableList<String> = persistentListOf(JoinPolicy.OPEN, JoinPolicy.APPROVAL, JoinPolicy.INVITE)
}
