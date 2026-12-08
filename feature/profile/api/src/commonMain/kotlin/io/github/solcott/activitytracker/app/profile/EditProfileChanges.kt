package io.github.solcott.activitytracker.app.profile

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.LabelText
import io.github.solcott.activitytracker.data.profile.DetailGroup
import io.github.solcott.activitytracker.data.profile.DetailsVisibility
import io.github.solcott.activitytracker.data.profile.OwnProfile
import io.github.solcott.activitytracker.data.units.HeightConversions
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.data.units.WeightConversions
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.Location
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlinx.collections.immutable.ImmutableList

/**
 * What Edit profile changed, by the names its save bar lists (DESIGN.md "Save bar"), in the form's order: Photo, Display name, Bio, Sports,
 * each detail whose value or audience changed (its strip's title: "Location", "Birthdate"…), and Approve followers.
 */
object EditProfileChanges {
    /** What the form holds now, to compare with the profile it was filled from. */
    data class Entered(
        val displayName: String,
        val description: String,
        val photoChanged: Boolean,
        val sports: ImmutableList<String>,
        val details: ProfileDetails,
        val visibility: DetailsVisibility,
        val approveFollowers: Boolean,
    )

    fun of(saved: OwnProfile, entered: Entered, units: UnitSystem): List<AppText> {
        val before = asEntered(saved.details, units)
        return buildList {
            if (entered.photoChanged) add(AppText.named("edit_profile_change_photo"))
            if (entered.displayName != saved.displayName.orEmpty()) add(AppText.named("edit_profile_display_name"))
            if (entered.description != saved.description.orEmpty()) add(AppText.named("edit_profile_description"))
            if (entered.sports != saved.sports) add(AppText.named("edit_profile_sports"))
            DetailGroup.profile
                .filter { group ->
                    group.copy(before, ProfileDetails()) != group.copy(entered.details, ProfileDetails()) ||
                        (group.visibility(saved.visibility) ?: Visibility.SELF) != (group.visibility(entered.visibility) ?: Visibility.SELF)
                }
                .forEach { add(LabelText.detailGroup(it)) }
            if (entered.approveFollowers != (saved.followPolicy == FollowPolicy.APPROVE))
                add(AppText.named("edit_profile_approve_followers"))
        }
    }

    /**
     * [details] as filling the form and reading it back gives them: weight and height through the text the fields show in [units], which
     * can round, and blank text left out. Compared with this, opening the form is never a change.
     */
    fun asEntered(details: ProfileDetails, units: UnitSystem): ProfileDetails =
        details.copy(
            location =
                details.location
                    ?.let {
                        Location(
                            locality = it.locality?.trim()?.ifEmpty { null },
                            region = it.region?.trim()?.ifEmpty { null },
                            country = it.country?.ifEmpty { null },
                        )
                    }
                    ?.takeUnless { it == Location() },
            birthDate = details.birthDate?.ifEmpty { null },
            gender = details.gender?.trim()?.ifEmpty { null },
            weight = details.weight?.let { WeightConversions.fromInputText(WeightConversions.toInputText(it, units), units) },
            height = details.height?.let { height(it, units) },
        )

    private fun height(mm: Long, units: UnitSystem): Long? =
        when (units) {
            UnitSystem.Metric -> HeightConversions.fromCentimetersText(HeightConversions.toCentimetersText(mm))
            UnitSystem.Imperial ->
                HeightConversions.toFeetInches(mm).let { HeightConversions.fromFeetInchesText(it.feet.toString(), it.inches.toString()) }
        }
}
