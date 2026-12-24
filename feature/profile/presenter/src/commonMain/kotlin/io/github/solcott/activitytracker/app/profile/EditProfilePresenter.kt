package io.github.solcott.activitytracker.app.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.edit.rememberDiscardGuard
import io.github.solcott.activitytracker.app.formContent
import io.github.solcott.activitytracker.app.launchAction
import io.github.solcott.activitytracker.app.mentions.MentionText
import io.github.solcott.activitytracker.app.mentions.OwnTextMentions
import io.github.solcott.activitytracker.app.rememberFormSeed
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberReservedName
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.app.uiErrorOf
import io.github.solcott.activitytracker.data.auth.AuthRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.profile.AvatarEdit
import io.github.solcott.activitytracker.data.profile.DetailGroup
import io.github.solcott.activitytracker.data.profile.DetailsVisibility
import io.github.solcott.activitytracker.data.profile.OwnProfile
import io.github.solcott.activitytracker.data.profile.ProfileEdit
import io.github.solcott.activitytracker.data.profile.ProfileRepository
import io.github.solcott.activitytracker.data.profile.ProfileSports
import io.github.solcott.activitytracker.data.sport.RecentActivityTypes
import io.github.solcott.activitytracker.data.sport.SportUsage
import io.github.solcott.activitytracker.data.units.HeightConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.UnitsRepository
import io.github.solcott.activitytracker.data.units.WeightConversions
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.Location
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.activitytracker.textfield.setTextAndPlaceCursorAtEnd
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.toImmutableList

@CircuitInject(EditProfileScreen::class, SessionScope::class)
@Composable
@Suppress("CyclomaticComplexMethod") // One branch per form event; each hands off to the form, a flight or the navigator.
fun EditProfilePresenter(
    navigator: Navigator,
    profiles: ProfileRepository,
    unitsRepository: UnitsRepository,
    auth: AuthRepository,
    recentTypes: RecentActivityTypes,
    mentions: OwnTextMentions,
): EditProfileState {
    val form = rememberForm(unitsRepository.units.value)
    val bio = mentions.composer(form.description)
    val reload = rememberReload()
    val loaded = produceRetainedContentState<OwnProfile?>(null, reload.key) { profiles.ownProfileOutcome() }
    var picked by remember { mutableStateOf<AvatarImage.Picked?>(null) }
    var avatarRemoved by remember { mutableStateOf(false) }
    // Why a save failed; never a loading failure, which is [loaded]'s.
    var error by remember { mutableStateOf<UiError?>(null) }
    // Null until loaded; saved, like the form, so a configuration change keeps the athlete's choice.
    var approveFollowers by rememberSaveable { mutableStateOf<Boolean?>(null) }
    // Null until loaded; saved, like the form, so a configuration change or the process being recreated keeps the athlete's picks.
    var sports by rememberSaveable { mutableStateOf<List<String>?>(null) }
    val sportUsage by recentTypes.usage.collectAsState(SportUsage.None)
    val saveWaiting by profiles.saveWaiting.collectAsState(false)
    val flights = rememberSingleFlight()
    val saving = flights.isRunning(EditProfileEvent.Save)
    val discard = rememberDiscardGuard(navigator)

    // As the form was filled from: which details were public, for the warning when one is hidden.
    val own =
        rememberFormSeed(loaded, formIsSaveable = true) { profile ->
            form.fill(profile)
            bio.fill(profile.bio)
            approveFollowers = approveFollowers ?: (profile.followPolicy == FollowPolicy.APPROVE)
            sports = sports ?: profile.sports
        }

    val reservedName = rememberReservedName(form.displayName, enabled = own != null) { profiles.reservedName(it) }
    val details = form.details()
    val visibility = form.visibility()
    val nowHidden = own?.let { nowHidden(it, details, visibility) }.orEmpty().toImmutableList()
    val changes =
        own?.let {
                val entered =
                    EditProfileChanges.Entered(
                        displayName = form.displayName.text.toString(),
                        description = MentionText(form.description.text.toString(), bio.draft.links),
                        photoChanged = picked != null || (avatarRemoved && it.avatarUrl != null),
                        sports = sports.orEmpty().toImmutableList(),
                        details = details,
                        visibility = visibility,
                        approveFollowers = approveFollowers == true,
                    )
                val saved =
                    EditProfileChanges.Entered(
                        displayName = it.displayName.orEmpty(),
                        description = MentionText.of(it.bio),
                        photoChanged = false,
                        sports = it.sports.toImmutableList(),
                        details = EditProfileChanges.asEntered(it.details, form.units),
                        visibility = it.visibility,
                        approveFollowers = it.followPolicy == FollowPolicy.APPROVE,
                    )
                EditProfileChanges.of(saved, entered)
            }
            .orEmpty()

    return EditProfileState(
        displayName = form.displayName,
        description = form.description,
        avatar = picked ?: own?.avatarUrl?.takeUnless { avatarRemoved }?.let(AvatarImage::Saved),
        locality = form.locality,
        region = form.region,
        country = form.country.value,
        birthDate = form.birthDate.value,
        gender = form.gender,
        weight = form.weight,
        height = form.height,
        heightInches = form.heightInches,
        units = form.units,
        visibility = visibility,
        approveFollowers = approveFollowers == true,
        sports = sports.orEmpty().toImmutableList(),
        sportUsage = sportUsage,
        nowHidden = nowHidden,
        content = loaded.formContent(seeded = own != null),
        needsSignIn = own?.needsSignIn == true,
        saving = saving,
        saveWaiting = saveWaiting,
        error = error,
        changes = changes.toImmutableList(),
        confirmDiscard = discard.confirming,
        reservedName = reservedName,
        handle = profiles.handle,
        mentions = mentions.state(bio),
    ) { event ->
        when (event) {
            EditProfileEvent.Back -> discard.back(changes.isNotEmpty(), saving = saving)

            EditProfileEvent.Discard -> discard.discard()

            EditProfileEvent.KeepEditing -> discard.keepEditing()

            is EditProfileEvent.AvatarPicked -> {
                picked = AvatarImage.Picked(event.jpeg)
                avatarRemoved = false
            }

            EditProfileEvent.RemoveAvatar -> {
                picked = null
                avatarRemoved = true
            }

            EditProfileEvent.Save -> {
                if (own != null && !saving) {
                    error = null
                    val written = bio.savedOver(own.bio)
                    val edit =
                        ProfileEdit(
                            form.displayName.text.toString(),
                            written.text,
                            form.details(),
                            form.visibility(),
                            avatarEdit(picked, avatarRemoved),
                            followPolicy = followPolicy(approveFollowers == true),
                            sports = sports,
                            base = own,
                            descriptionFacets = written.facets,
                        )
                    flights.launchAction(EditProfileEvent.Save, ::saveError, { error = it }) {
                        profiles.save(edit)
                        navigator.pop()
                    }
                }
            }

            EditProfileEvent.Retry -> {
                reload.retry()
            }

            EditProfileEvent.SignInAgain -> {
                flights.launch(EditProfileEvent.SignInAgain) { auth.signInAgain() }
            }

            is EditProfileEvent.ApproveFollowersChanged -> {
                approveFollowers = event.approve
            }

            is EditProfileEvent.ToggleSport -> {
                val current = sports.orEmpty()
                sports = if (event.sport in current) current - event.sport else (current + event.sport).take(ProfileSports.MAX)
            }

            is EditProfileEvent.SetSports -> {
                sports = event.sports.distinct().take(ProfileSports.MAX)
            }

            else -> {
                form.update(event)
            }
        }
    }
}

/** The saved bio with every mention in it (feed/mentions). */
private val OwnProfile.bio: FacetedText?
    get() = description?.let { FacetedText(it, descriptionFacets) }

/** The edit form's fields, saved across configuration changes. Weight and height are text in [units], as typed. */
@Suppress("LongParameterList") // One field per form input.
private class Form(
    val displayName: TextFieldState,
    val description: TextFieldState,
    val locality: TextFieldState,
    val region: TextFieldState,
    val country: MutableState<String>,
    val birthDate: MutableState<String>,
    val gender: TextFieldState,
    val weight: TextFieldState,
    /** cm, or feet for imperial. */
    val height: TextFieldState,
    /** Inches past [height]'s feet, for imperial. */
    val heightInches: TextFieldState,
    val visibilities: Map<DetailGroup, MutableState<String>>,
    val units: UnitSystem,
) {
    fun fill(profile: OwnProfile) {
        val loaded = profile.details
        displayName.setTextAndPlaceCursorAtEnd(profile.displayName.orEmpty())
        locality.setTextAndPlaceCursorAtEnd(loaded.location?.locality.orEmpty())
        region.setTextAndPlaceCursorAtEnd(loaded.location?.region.orEmpty())
        country.value = loaded.location?.country.orEmpty()
        birthDate.value = loaded.birthDate.orEmpty()
        gender.setTextAndPlaceCursorAtEnd(loaded.gender.orEmpty())
        weight.setTextAndPlaceCursorAtEnd(loaded.weight?.let { WeightConversions.toInputText(it, units) }.orEmpty())
        fillHeight(loaded.height)
        visibilities.forEach { (group, state) -> state.value = group.visibility(profile.visibility) ?: Visibility.SELF }
    }

    private fun fillHeight(mm: Long?) {
        when (units) {
            UnitSystem.Metric -> height.setTextAndPlaceCursorAtEnd(mm?.let(HeightConversions::toCentimetersText).orEmpty())
            UnitSystem.Imperial -> {
                val feetInches = mm?.let(HeightConversions::toFeetInches)
                height.setTextAndPlaceCursorAtEnd(feetInches?.feet?.toString().orEmpty())
                heightInches.setTextAndPlaceCursorAtEnd(feetInches?.inches?.toString().orEmpty())
            }
        }
    }

    private fun heightMm(): Long? =
        when (units) {
            UnitSystem.Metric -> HeightConversions.fromCentimetersText(height.text.toString())
            UnitSystem.Imperial -> HeightConversions.fromFeetInchesText(height.text.toString(), heightInches.text.toString())
        }

    /** Applies a picked value. Typed fields edit their [TextFieldState]s; saving, leaving and the avatar are the presenter's. */
    fun update(event: EditProfileEvent) {
        when (event) {
            is EditProfileEvent.CountryChanged -> country.value = event.value
            is EditProfileEvent.BirthDateChanged -> birthDate.value = event.value
            is EditProfileEvent.GenderChanged -> gender.setTextAndPlaceCursorAtEnd(event.value)
            is EditProfileEvent.VisibilityChanged -> visibilities.getValue(event.group).value = event.visibility
            EditProfileEvent.Save,
            EditProfileEvent.SignInAgain,
            EditProfileEvent.Retry,
            is EditProfileEvent.ApproveFollowersChanged,
            is EditProfileEvent.ToggleSport,
            is EditProfileEvent.SetSports,
            EditProfileEvent.Back,
            EditProfileEvent.Discard,
            EditProfileEvent.KeepEditing,
            EditProfileEvent.RemoveAvatar,
            is EditProfileEvent.AvatarPicked -> Unit
        }
    }

    fun details(): ProfileDetails =
        ProfileDetails(
            location =
                Location(
                        locality = locality.text.trim().ifEmpty { null }?.toString(),
                        region = region.text.trim().ifEmpty { null }?.toString(),
                        country = country.value.ifEmpty { null },
                    )
                    .takeUnless { it == Location() },
            birthDate = birthDate.value.ifEmpty { null },
            gender = gender.text.trim().ifEmpty { null }?.toString(),
            weight = WeightConversions.fromInputText(weight.text.toString(), units),
            height = heightMm(),
        )

    fun visibility(): DetailsVisibility =
        DetailGroup.profile.fold(DetailsVisibility()) { acc, group -> group.withVisibility(acc, visibilities.getValue(group).value) }
}

@Composable
private fun rememberForm(units: UnitSystem): Form {
    val savedUnits by rememberSaveable { mutableStateOf(units) }
    return Form(
        displayName = rememberTextFieldState(),
        description = rememberTextFieldState(),
        locality = rememberTextFieldState(),
        region = rememberTextFieldState(),
        country = rememberSaveable { mutableStateOf("") },
        birthDate = rememberSaveable { mutableStateOf("") },
        gender = rememberTextFieldState(),
        weight = rememberTextFieldState(),
        height = rememberTextFieldState(),
        heightInches = rememberTextFieldState(),
        visibilities = DetailGroup.profile.associateWith { group -> rememberSaveable(group.name) { mutableStateOf(Visibility.SELF) } },
        units = savedUnits,
    )
}

/** Details that were public as [loaded] and are still set, but no longer public: anyone may already have copied them. */
private fun nowHidden(loaded: OwnProfile, details: ProfileDetails, visibility: DetailsVisibility): List<DetailGroup> =
    DetailGroup.profile.filter { group ->
        group.visibility(loaded.visibility) == Visibility.PUBLIC &&
            group.isSet(loaded.details) &&
            group.isSet(details) &&
            group.visibility(visibility) != Visibility.PUBLIC
    }

private fun followPolicy(approve: Boolean): String = if (approve) FollowPolicy.APPROVE else FollowPolicy.OPEN

/** A session without access to the athlete's spaces can't save non-public details until they sign in again. */
private fun saveError(cause: Throwable): UiError = uiErrorOf(UiError.Kind.SaveProfile, cause)

private fun avatarEdit(picked: AvatarImage.Picked?, removed: Boolean): AvatarEdit =
    when {
        picked != null -> AvatarEdit.Replace(picked.jpeg.toByteArray(), AVATAR_MIME_TYPE)
        removed -> AvatarEdit.Remove
        else -> AvatarEdit.Keep
    }

/** The edit screen sends avatars already compressed to JPEG. */
private const val AVATAR_MIME_TYPE = "image/jpeg"
