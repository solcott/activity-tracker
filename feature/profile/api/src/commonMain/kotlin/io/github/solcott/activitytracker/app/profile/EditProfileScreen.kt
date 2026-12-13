package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Immutable
import com.slack.circuit.runtime.CircuitUiState
import com.slack.circuit.runtime.screen.Screen
import com.slack.circuit.serialization.CircuitSerializable
import io.github.solcott.activitytracker.app.ChangeTexts
import io.github.solcott.activitytracker.app.DiscardsChanges
import io.github.solcott.activitytracker.app.SavesChanges
import io.github.solcott.activitytracker.app.SignInAgainNotice
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.sport.SportTypeGroup
import io.github.solcott.activitytracker.app.sport.SportTypeGroups
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.VerificationTexts
import io.github.solcott.activitytracker.app.visibility.VisibilityTexts
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.CalendarDate
import io.github.solcott.activitytracker.data.profile.DetailGroup
import io.github.solcott.activitytracker.data.profile.DetailsVisibility
import io.github.solcott.activitytracker.data.profile.ProfileSports
import io.github.solcott.activitytracker.data.sport.SportUsage
import io.github.solcott.activitytracker.data.units.HeightConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.WeightConversions
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.hasLoaded
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDate
import kotlinx.io.bytestring.ByteString

/** Edit the signed-in athlete's profile, and who may see each detail. */
@CircuitSerializable(SessionScope::class) data object EditProfileScreen : Screen

@Immutable
data class EditProfileState(
    val displayName: TextFieldState,
    val description: TextFieldState,
    /** The picture to show: a newly picked one, the saved one, or none. */
    val avatar: AvatarImage?,
    /** City or town. */
    val locality: TextFieldState,
    /** State, province or similar. */
    val region: TextFieldState,
    /** ISO 3166-1 alpha-2 code, or empty. */
    val country: String,
    /** `YYYY-MM-DD`, or empty. */
    val birthDate: String,
    /** A `Gender` value, the athlete's own description, or empty. A known value is picked with [EditProfileEvent.GenderChanged]. */
    val gender: TextFieldState,
    /** As typed, in kg or lb per [units]. */
    val weight: TextFieldState,
    /** As typed: cm, or whole feet for imperial (with [heightInches]). */
    val height: TextFieldState,
    /** As typed, the inches past [height]'s feet; only used for imperial. */
    val heightInches: TextFieldState,
    val units: UnitSystem,
    /** Who may see each detail; set for every group. */
    val visibility: DetailsVisibility,
    /**
     * Follows count only once the athlete approves them. Turning it on keeps everyone who follows them now; while it's off, Followers means
     * anyone who follows them.
     */
    val approveFollowers: Boolean = false,
    /** Details that were public when the screen opened and are now set to be hidden. Anyone may already have copied them. */
    val nowHidden: ImmutableList<DetailGroup>,
    /** The sports to list on the profile, as `Sport` tokens in the order picked; always public. */
    val sports: ImmutableList<String> = persistentListOf(),
    /** How often the athlete tracks each type, so the sports sheet lists theirs first. */
    val sportUsage: SportUsage = SportUsage.None,
    /** The profile the form is filled from: loading or failed until it is, then loaded. */
    val content: ContentState<Unit>,
    /** A session signed in before its grant covered the athlete's spaces: hidden details can't be saved until they sign in again. */
    val needsSignIn: Boolean = false,
    override val saving: Boolean,
    /** A save is queued and not sent yet (data/outbox): the form shows what it saved, and says it's waiting to upload. */
    val saveWaiting: Boolean = false,
    /** Why a save failed. */
    val error: UiError?,
    /** What's unsaved, by name ([EditProfileChanges]): Photo, Display name, Bio, Sports, each detail, Approve followers. */
    val changes: ImmutableList<AppText> = persistentListOf(),
    /** Asking whether to drop [changes] before leaving. */
    override val confirmDiscard: Boolean = false,
    /**
     * The reservation the typed display name falls under for someone else (identity/reserved-names), as written, or null: checked once
     * typing pauses, and only ever a warning, never holding Save back.
     */
    val reservedName: String? = null,
    /** The athlete's handle, which a withheld name shows in its place. */
    val handle: String = "",
    val eventSink: (EditProfileEvent) -> Unit,
) : CircuitUiState, SavesChanges, DiscardsChanges {
    override fun back() = eventSink(EditProfileEvent.Back)

    override fun discard() = eventSink(EditProfileEvent.Discard)

    override fun keepEditing() = eventSink(EditProfileEvent.KeepEditing)

    /**
     * [description] under a name Swift export carries: it leaves out a member named `description`, which every Swift object already has
     * (dev/ios-swift-interop).
     */
    val bio: TextFieldState
        get() = description

    /** The display name field's warning while [reservedName] is someone else's: it will show as [handle]. Null for none. */
    val nameWarning: AppText?
        get() = reservedName?.let { VerificationTexts.fieldWarning(it, club = false, handle = handle) }

    /** False until the form is filled from the current profile, so a save can't blank fields the athlete never saw. */
    val loaded: Boolean
        get() = content.hasLoaded

    val valid: Boolean
        get() =
            displayNameValid &&
                descriptionValid &&
                listOf(locality, region, gender).all { detailValid(it.text.toString()) } &&
                weightValid &&
                heightValid

    /**
     * Whether Save can be used: the form is filled, something changed, every field holds what the lexicon allows, and it isn't saving
     * already.
     */
    override val canSave: Boolean
        get() = ChangeTexts.canSave(loaded, changes.isNotEmpty(), valid, saving)

    /** "2 changes", or "No changes". */
    override val changesTitle: AppText
        get() = ChangeTexts.title(changes.size)

    /** The changes by name, at most three and then "and N more" ([ChangeTexts.line]). */
    override val changesLine: AppText
        get() = ChangeTexts.line(changes)

    val displayNameValid: Boolean
        get() = displayName.text.length <= DISPLAY_NAME_MAX_LENGTH

    val descriptionValid: Boolean
        get() = description.text.length <= DESCRIPTION_MAX_LENGTH

    /** "5/64" under the display name. */
    val displayNameCounter: AppText
        get() = EditProfileTexts.counter(displayName.text.toString(), DISPLAY_NAME_MAX_LENGTH)

    /** "31/256" under the bio. */
    val descriptionCounter: AppText
        get() = EditProfileTexts.counter(description.text.toString(), DESCRIPTION_MAX_LENGTH)

    /** Whether [weight] is blank or a weight the lexicon allows, in [units]. */
    val weightValid: Boolean
        get() = WeightConversions.isValidInputText(weight.text.toString(), units)

    val weightLabel: AppText
        get() = EditProfileTexts.weightLabel(units)

    /** The height's label: in cm, or the feet of feet and inches. */
    val heightLabel: AppText
        get() = EditProfileTexts.heightLabel(units)

    /** Whether the height is entered as feet and inches, two fields. */
    val heightInFeetAndInches: Boolean
        get() = units == UnitSystem.Imperial

    /** The four visibilities a detail group can have. */
    val visibilityOptions: ImmutableList<String>
        get() = Visibility.all.toImmutableList()

    /** The birthdate as a calendar day, for a date control; null when none is set. */
    val birthDay: LocalDate?
        get() = CalendarDate.toLocalDate(birthDate)

    /** The notice at the top of the form: why the last save failed, or that the session must sign in again; null for neither. */
    val signInAgainNotice: SignInAgainNotice?
        get() = SignInAgainNotice.of(error, needsSignIn)

    /** The chosen sports' names joined, or "None listed", as the sports field shows them. */
    val sportsLabel: AppText
        get() = EditProfileTexts.sports(sports)

    /** What the sports sheet lists: each category's sports, the athlete's most tracked first ([SportTypeGroups.gearSports]). */
    val sportGroups: ImmutableList<SportTypeGroup>
        get() = SportTypeGroups.gearSports(sportUsage)

    /** Whether as many sports are listed as the profile may list ([ProfileSports.MAX]): the sheet then says so, and ignores more. */
    val sportsFull: Boolean
        get() = sports.size >= ProfileSports.MAX

    /** Whether [sport] is listed, as the sports sheet ticks it. */
    fun isSportChosen(sport: String): Boolean = sport in sports

    /** Whether [height] (and, for imperial, [heightInches]) is blank or a height the lexicon allows. */
    val heightValid: Boolean
        get() =
            when (units) {
                UnitSystem.Metric -> HeightConversions.isValidCentimetersText(height.text.toString())
                UnitSystem.Imperial -> HeightConversions.isValidFeetInchesText(height.text.toString(), heightInches.text.toString())
            }

    /**
     * Whether every field of [group] holds what the lexicon allows; a folded group that doesn't opens itself, so Save never waits on a
     * hidden field.
     */
    fun groupValid(group: DetailGroup): Boolean =
        when (group) {
            DetailGroup.Location -> detailValid(locality.text.toString()) && detailValid(region.text.toString())
            DetailGroup.Gender -> detailValid(gender.text.toString())
            DetailGroup.Body -> heightValid && weightValid
            DetailGroup.BirthDate,
            DetailGroup.Training -> true
        }

    /** Whether the display name's counter shows ([EditProfileTexts.counterShown]). */
    val displayNameCounterShown: Boolean
        get() = EditProfileTexts.counterShown(displayName.text.toString(), DISPLAY_NAME_MAX_LENGTH)

    /** Whether the bio's counter shows ([EditProfileTexts.counterShown]). */
    val descriptionCounterShown: Boolean
        get() = EditProfileTexts.counterShown(description.text.toString(), DESCRIPTION_MAX_LENGTH)

    /** Whether a locality, region or self-described gender of [text] fits its limit. */
    fun detailValid(text: String): Boolean = text.length <= DETAIL_MAX_LENGTH

    /** Who may see [group]'s fields; a group with none chosen, which the presenter never leaves, reads as Only me. */
    fun visibilityOf(group: DetailGroup): String = group.visibility(visibility) ?: Visibility.SELF

    /** What choosing Followers for [group] means when anyone can follow the athlete; null otherwise. */
    fun followersNote(group: DetailGroup): AppText? = VisibilityTexts.followersNote(visibilityOf(group), approveFollowers)

    /**
     * Whether [group] was public when the form opened and is now set to be hidden ([nowHidden]), asked per group since Swift can't read the
     * list.
     */
    fun isNowHidden(group: DetailGroup): Boolean = group in nowHidden

    companion object {
        /**
         * The lexicon's `maxGraphemes`. Counting UTF-16 chars instead is stricter (an emoji can be two chars) but needs no grapheme
         * segmentation, and keeps well within the byte `maxLength`.
         */
        const val DISPLAY_NAME_MAX_LENGTH = 64
        const val DESCRIPTION_MAX_LENGTH = 256

        /** Locality, region and a self-described gender. */
        const val DETAIL_MAX_LENGTH = 64
    }
}

/** A profile picture for the edit screen to show. */
@Immutable
sealed interface AvatarImage {
    /** The saved picture, by URL. */
    data class Saved(val url: String) : AvatarImage

    /** A picture picked on this screen and not yet saved. */
    data class Picked(val jpeg: ByteString) : AvatarImage
}

sealed interface EditProfileEvent {
    /** [jpeg] is already downscaled and compressed to fit the lexicon's 1 MB limit. */
    data class AvatarPicked(val jpeg: ByteString) : EditProfileEvent

    data object RemoveAvatar : EditProfileEvent

    /** An ISO 3166-1 alpha-2 code, or empty for none. */
    data class CountryChanged(val value: String) : EditProfileEvent

    /** `YYYY-MM-DD`, or empty for none. */
    data class BirthDateChanged(val value: String) : EditProfileEvent {
        /** [date] as its `YYYY-MM-DD`, or none; for a UI whose date control gives a calendar day. */
        constructor(date: LocalDate?) : this(CalendarDate.fromLocalDate(date))
    }

    /** Picked from the menu: a `Gender` value, or empty for none. A self-description is typed into [EditProfileState.gender]. */
    data class GenderChanged(val value: String) : EditProfileEvent

    /** [visibility] is a `Visibility` value. */
    data class VisibilityChanged(val group: DetailGroup, val visibility: String) : EditProfileEvent

    data class ApproveFollowersChanged(val approve: Boolean) : EditProfileEvent

    /** Lists [sport] (a `Sport` token) on the profile, or takes it off; more than [ProfileSports.MAX] are ignored. */
    data class ToggleSport(val sport: String) : EditProfileEvent

    /** Puts the listed sports back to [sports] (`Sport` tokens), as the sports sheet's Cancel does with the list it opened on. */
    data class SetSports(val sports: ImmutableList<String>) : EditProfileEvent {
        /** For Swift, whose export gives no initialiser to a class that takes an immutable collection (dev/ios-swift-interop). */
        constructor(sports: List<String>) : this(sports.toImmutableList())
    }

    data object Save : EditProfileEvent

    /** Loads the profile again after a failed first load. */
    data object Retry : EditProfileEvent

    /** Signs out, so the athlete can sign in again with access to their spaces ([UiError.Kind.SignInAgain]). */
    data object SignInAgain : EditProfileEvent

    /** Leaves, or asks first ([EditProfileState.confirmDiscard]) when there are unsaved changes. */
    data object Back : EditProfileEvent

    data object Discard : EditProfileEvent

    data object KeepEditing : EditProfileEvent
}
