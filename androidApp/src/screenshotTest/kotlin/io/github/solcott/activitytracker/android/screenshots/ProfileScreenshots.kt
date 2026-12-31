package io.github.solcott.activitytracker.android.screenshots

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.profile.ProfileSamples
import io.github.solcott.activitytracker.app.profile.ProfileState
import io.github.solcott.activitytracker.app.profile.ProfileUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ProfileLoaded() {
    ScreenPreview { ProfileUi(ProfileSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun ProfileStates(@PreviewParameter(ProfileStates::class) state: ProfileState) {
    ScreenPreview { ProfileUi(state) }
}

class ProfileStates : OtherSamples<ProfileState>(ProfileSamples.all)

/** The header's details: everything a viewer may see, a mutual who follows back, and the athlete's own profile with its marks. */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun ProfileDetails(@PreviewParameter(ProfileDetailVariants::class) state: ProfileState) {
    ScreenPreview { ProfileUi(state) }
}

class ProfileDetailVariants :
    OtherSamples<ProfileState>(
        ProfileSamples.variants.filterKeys { it in setOf("details", "followsYou", "ownDetails", "ownApproving", "goals", "ownGoals") },
    )

/** The You tab's root (ui/phone-sky): the athlete's photo on the sky's edge, and beside the name in the paned layout. */
@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun ProfileYouTab() {
    ScreenPreview(isNavRoot = true) { ProfileUi(ProfileSamples.variants.getValue("ownDetails")) }
}

/** The athlete's own list holding workouts other apps shared (feed/formy-adoption): the Bring in all banner, a tall phone to reach it. */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_600, device = SCREENSHOT_DEVICE)
@Composable
private fun ProfileOwnShared() {
    ScreenPreview { ProfileUi(ProfileSamples.variants.getValue("ownShared")) }
}

/**
 * An organization account (clubs/organization-accounts): a linked land manager with its latest updates, and its own page while its club
 * doesn't name it back, a counted brand with its Posts under the header and no tab row, and a race organizer opening on Races, with its
 * races and with none; a tall phone to reach the updates.
 */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_600, device = SCREENSHOT_DEVICE)
@Composable
private fun ProfileOrganizations(@PreviewParameter(ProfileOrganizationVariants::class) state: ProfileState) {
    ScreenPreview { ProfileUi(state) }
}

class ProfileOrganizationVariants :
    OtherSamples<ProfileState>(
        ProfileSamples.variants.filterKeys {
            it in setOf("organization", "organizationNoUpdates", "organizationWaiting", "brand", "raceOrganizer", "raceOrganizerEmpty")
        },
    )

/**
 * Outside verifications and reserved names (identity/outside-verifications, identity/reserved-names): the "Verified by Bluesky" chip on an
 * athlete and beside an organization's domain, the athlete's own paused chip, and a withheld name shown as the handle with Name reserved.
 */
@PreviewTest
@PreviewPhoneSize
@Composable
private fun ProfileIdentityMarks(@PreviewParameter(ProfileIdentityVariants::class) state: ProfileState) {
    ScreenPreview { ProfileUi(state) }
}

class ProfileIdentityVariants :
    OtherSamples<ProfileState>(
        ProfileSamples.variants.filterKeys {
            it in
                setOf(
                    "verified",
                    "organizationVerified",
                    "verificationPaused",
                    "nameReserved",
                    "organizationVouched",
                    "organizationVouchPaused",
                    "leagueMembers",
                )
        },
    )

/** The portrait that heads a profile (profile/profile-page): with a photo, a long name with no photo, every badge and a blurred photo. */
@PreviewTest
@Preview(name = "phone", widthDp = 400, heightDp = 800, device = SCREENSHOT_DEVICE)
@Composable
private fun ProfilePortraits(@PreviewParameter(ProfilePortraitVariants::class) state: ProfileState) {
    ScreenPreview { ProfileUi(state) }
}

class ProfilePortraitVariants :
    OtherSamples<ProfileState>(ProfileSamples.variants.filterKeys { it in setOf("photo", "longName", "allBadges", "labeled") })

/** A portrait with a photo at the widths where it changes form: the dusk band, a side pane and a phone on its side. */
@PreviewTest
@Preview(name = "610x900", widthDp = 610, heightDp = 900, device = SCREENSHOT_DEVICE)
@Preview(name = "840x900", widthDp = 840, heightDp = 900, device = SCREENSHOT_DEVICE)
@Preview(name = "1200x800", widthDp = 1200, heightDp = 800, device = SCREENSHOT_DEVICE)
@Preview(name = "800x360", widthDp = 800, heightDp = 360, device = SCREENSHOT_DEVICE)
@Preview(name = "phoneDark", widthDp = 400, heightDp = 800, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun ProfilePortraitForms() {
    ScreenPreview { ProfileUi(ProfileSamples.variants.getValue("photo")) }
}

/**
 * A follower's view of the Climbing card after the Goals card (climbing/route-ticks): hardest route and boulder, the mini-pyramid, 47
 * sends.
 */
@PreviewTest
@Preview(name = "tallPhone", widthDp = 400, heightDp = 1_400, device = SCREENSHOT_DEVICE)
@Preview(name = "tallPhoneDark", widthDp = 400, heightDp = 1_400, uiMode = UI_MODE_NIGHT_YES, device = SCREENSHOT_DEVICE)
@Composable
private fun ProfileClimbing() {
    ScreenPreview { ProfileUi(ProfileSamples.variants.getValue("climbing")) }
}
