package io.github.solcott.activitytracker.app.profile

import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.allPluralStringResources
import io.github.solcott.activitytracker.composeApp.resources.allStringResources
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import io.github.solcott.activitytracker.data.profile.DetailsVisibility
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails
import io.github.solcott.activitytracker.lexicon.app.Visibility
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Instant

/**
 * Every string and plural the profile's texts choose exists (dev/shared-display-text): `SharedTextNamesTest` can't see a feature's
 * contracts.
 */
class ProfileTextNamesTest {
    @Test
    fun everyNameTheProfileTextsChooseHasItsString() {
        val details =
            ProfileDetails(
                birthDate = "1990-04-12",
                gender = "female",
                height = 1803,
                weight = 61_500,
                training =
                    TrainingDetails(functionalThresholdPower = 250, maxHeartRate = 188, thresholdHeartRate = 170, restingHeartRate = 48),
            )
        val profile =
            ProfileView(
                did = Did("did:plc:bob"),
                handle = Handle("bob.test"),
                details = details,
                createdAt = Instant.parse("2025-03-01T00:00:00Z"),
            )
        val marks = DetailsVisibility(Visibility.FOLLOWERS, Visibility.MUTUALS, Visibility.SELF, Visibility.PUBLIC, Visibility.SELF)
        val own = ProfileState(isSelf = true, inbox = InboxCounts(activityInvites = 2, followRequests = 3))
        val texts =
            listOf(
                ProfileTexts.title(null),
                ProfileTexts.title(ProfileView(did = Did("did:plc:bob"), handle = Handle("bob.test"))),
                ProfileTexts.activities(1),
                ProfileTexts.followers(1),
                ProfileTexts.following(1),
                ProfileTexts.mute(false),
                ProfileTexts.mute(true),
                ProfileTexts.block(false),
                ProfileTexts.block(true),
                ProfileTexts.blockConfirmTitle(AppText.written("Bob")),
                ProfileTexts.blockConfirmMessage,
                ProfileTexts.blockedOnBluesky,
                ProfileTexts.activitiesEmpty,
                ProfileTexts.more,
                ProfileTexts.settings,
            ) +
                UnitSystem.entries.flatMap { units ->
                    ProfileTexts.aboutRows(profile, marks, Instant.parse("2026-01-01T00:00:00Z"), units, null).flatMap {
                        listOfNotNull(it.label, it.value, it.audience, it.audienceDescription)
                    }
                } +
                ProfileFactKind.entries.map(ProfileTexts::factLabel) +
                ProfileTexts.counts(profile.copy(activitiesCount = 1, followersCount = 2)).flatMap { listOf(it.figure, it.label) } +
                listOf(ProfileTexts.about, ProfileTexts.aboutOwnNote, ProfileTexts.followsYou, ProfileTexts.approvesFollowers) +
                listOf(ProfileTexts.addSports, ProfileTexts.addDetails) +
                listOf(ProfileTexts.bringInAll(2), ProfileTexts.bringInAllAction) +
                FollowLabel.entries.map(ProfileTexts::follow) +
                // Every tab's name, a race organizer's Races among them, and what Races says with none (clubs/organization-accounts).
                ProfileTab.entries.map { ProfileTexts.tab(it) } +
                listOf(ProfileState().racesEmpty) +
                ProfileTexts.ownEntries(own).map { it.label }
        val missing = texts.flatMap(::names).distinct().filterNot { it in Res.allStringResources || it in Res.allPluralStringResources }
        assertTrue(missing.isEmpty(), "No string for $missing")
    }

    private fun names(text: AppText): List<String> =
        when (text) {
            is AppText.Named -> listOf(text.name) + text.args.flatMap(::names)
            is AppText.Plural -> listOf(text.name) + text.args.flatMap(::names)
            else -> emptyList()
        }
}
