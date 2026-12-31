package io.github.solcott.activitytracker.app.profile

import io.github.solcott.activitytracker.app.moderation.Revealed
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.text.TextSource
import io.github.solcott.activitytracker.app.text.resolve
import io.github.solcott.activitytracker.app.visibility.AudienceIcon
import io.github.solcott.activitytracker.data.inbox.InboxCounts
import io.github.solcott.activitytracker.data.moderation.BlurReason
import io.github.solcott.activitytracker.data.profile.DetailsVisibility
import io.github.solcott.activitytracker.data.units.UnitSystem
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.FollowPolicy
import io.github.solcott.activitytracker.lexicon.app.LabelView
import io.github.solcott.activitytracker.lexicon.app.Location
import io.github.solcott.activitytracker.lexicon.app.ProfileDetails
import io.github.solcott.activitytracker.lexicon.app.ProfileView
import io.github.solcott.activitytracker.lexicon.app.ProfileViewerState
import io.github.solcott.activitytracker.lexicon.app.TrainingDetails
import io.github.solcott.activitytracker.lexicon.app.Visibility
import io.github.solcott.dataresult.Origin
import io.github.solcott.uistate.ContentState
import io.github.solcott.uistate.LoadStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf

/** What the profile says and offers, for both UIs (dev/shared-display-text, graph/follow-requests, graph/blocks, graph/mutes). */
class ProfileTextsTest {
    /** Strings as their names with the arguments after them, so a test reads what was chosen and in what order. */
    private val source =
        object : TextSource {
            override fun string(name: String, args: List<String>): String? =
                when (name) {
                    "unit_height_ft_in" -> "${args[0]}′ ${args[1]}″"
                    "unit_height_cm" -> "${args[0]} cm"
                    "profile_inbox_count" -> "Inbox (${args[0]})"
                    else -> (listOf(name) + args).joinToString(" ")
                }

            override fun plural(name: String, quantity: Int, args: List<String>): String =
                (listOf("$name/$quantity") + args).joinToString(" ")

            override fun zone(zoneId: String, epochSeconds: Long, long: Boolean): String = zoneId

            override fun time(epochSeconds: Long, utcOffsetMinutes: Int?): String = "$epochSeconds"
        }

    private fun AppText.read(): String = resolve(source)

    private val bob = ProfileView(did = Did("did:plc:bob"), handle = Handle("bob.test"), displayName = "Bob")
    private val follow = AtUri("at://did:plc:alice/app.activitytracker.graph.follow/1")

    private fun state(profile: ProfileView? = bob, isSelf: Boolean = false, blocking: Boolean = false, onBluesky: Boolean = false) =
        ProfileState(
            content = ContentState(profile),
            isSelf = isSelf,
            blocking = blocking,
            blockedOnBluesky = onBluesky,
        )

    @Test
    fun theTitleIsTheShownNameOnceLoaded() {
        assertEquals("Bob", ProfileTexts.title(bob).read())
        assertEquals("bob.test", ProfileTexts.title(bob.copy(displayName = null)).read())
        assertEquals("profile_title", ProfileTexts.title(null).read())
        assertEquals("Bob", ProfileTexts.name(bob).read())
        assertEquals("handle_format bob.test", ProfileTexts.name(bob.copy(displayName = null)).read())
    }

    @Test
    fun countsReadAMissingCountAsNone() {
        assertEquals("profile_activities_count/12 12", ProfileTexts.activities(12).read())
        assertEquals("profile_followers_count/0 0", ProfileTexts.followers(null).read())
        assertEquals("profile_following_count 1,200", ProfileTexts.following(1_200).read().replace(' ', ','))
        assertEquals("profile_following_count 0", ProfileTexts.following(null).read())
    }

    @Test
    fun theLocationJoinsWhatWasGiven() {
        val details = ProfileDetails(location = Location(locality = "Boulder", region = "CO", country = "US"))
        assertEquals("Boulder, CO, United States", ProfileTexts.location(details, "United States")?.read())
        assertEquals("Boulder", ProfileTexts.location(ProfileDetails(location = Location(locality = "Boulder")), "ignored")?.read())
        assertNull(ProfileTexts.location(ProfileDetails(location = Location()), null))
        assertNull(ProfileTexts.location(ProfileDetails(), null))
    }

    private val now = Instant.parse("2026-04-12T12:00:00Z")
    private val everything =
        bob.copy(
            details =
                ProfileDetails(
                    location = Location(locality = "Boulder"),
                    birthDate = "1990-04-12",
                    gender = "female",
                    height = 1803,
                    weight = 61_500,
                    training = TrainingDetails(functionalThresholdPower = 250, maxHeartRate = 188, restingHeartRate = 48),
                ),
            createdAt = Instant.parse("2025-03-31T23:30:00Z"),
        )

    private fun List<ProfileFact>.read() = map {
        "${it.label.read()}=${it.value.read()}" + it.audience?.let { a -> " [${a.read()}]" }.orEmpty()
    }

    @Test
    fun theAboutRowsAreWhatTheViewerReceivedInOrder() {
        assertEquals(
            listOf(
                "profile_fact_location=Boulder",
                "profile_fact_age=36",
                "profile_fact_gender=gender_female",
                "profile_fact_height=180 cm",
                "profile_fact_weight=unit_weight_kg 61.5",
                "profile_fact_training=profile_fact_lines profile_fact_lines profile_training_ftp 250 profile_training_max_hr 188" +
                    " profile_training_resting_hr 48",
                "profile_fact_member_since=month_year month_short_3 2025",
            ),
            ProfileTexts.aboutRows(everything, null, now, UnitSystem.Metric, null).read(),
        )
        // Nothing received, nothing shown: a future birthdate has no age, and training with no defaults set has no row.
        val sparse =
            bob.copy(details = ProfileDetails(birthDate = "2030-01-01", training = TrainingDetails(heartRateZoneModel = "frielRunning")))
        assertEquals(emptyList(), ProfileTexts.aboutRows(sparse, null, now, UnitSystem.Metric, null))
        assertEquals(emptyList(), ProfileTexts.aboutRows(bob, null, now, UnitSystem.Metric, null))
        assertEquals("5′ 11″", ProfileTexts.height(1803, UnitSystem.Imperial).read())
    }

    @Test
    fun theOwnerIsOfferedAddDetailsWhileTheAboutCardWouldShowOnlyWhenTheyJoined() {
        assertTrue(state(bob, isSelf = true).offersAddDetails)
        // Training with no default threshold shows no row, so it still offers Add details.
        val overridesOnly = bob.copy(details = ProfileDetails(training = TrainingDetails(heartRateZoneModel = "frielRunning")))
        assertTrue(state(overridesOnly, isSelf = true).offersAddDetails)
        val withFtp = bob.copy(details = ProfileDetails(training = TrainingDetails(functionalThresholdPower = 250)))
        assertFalse(state(withFtp, isSelf = true).offersAddDetails)
        assertFalse(state(bob.copy(details = ProfileDetails(gender = "female")), isSelf = true).offersAddDetails)
        assertFalse(state(bob, isSelf = false).offersAddDetails)
        assertFalse(state(null, isSelf = true).offersAddDetails)
    }

    @Test
    fun onlyTheAthletesOwnProfileMarksEachDetailsAudience() {
        val visibility =
            DetailsVisibility(
                location = Visibility.PUBLIC,
                birthDate = Visibility.SELF,
                gender = Visibility.FOLLOWERS,
                weight = Visibility.MUTUALS,
                training = null,
            )
        val own = ProfileState(content = ContentState(everything), isSelf = true, ownVisibility = visibility)
        assertEquals(
            listOf(
                "profile_fact_location=Boulder [visibility_public]",
                "profile_fact_age=36 [activity_visibility_badge_self]",
                "profile_fact_gender=gender_female [activity_visibility_badge_followers]",
                "profile_fact_height=180 cm [activity_visibility_badge_mutuals]",
                "profile_fact_weight=unit_weight_kg 61.5 [activity_visibility_badge_mutuals]",
                // A detail with no visibility recorded reads as Only me, as edit profile shows it.
                "profile_fact_training=profile_fact_lines profile_fact_lines profile_training_ftp 250 profile_training_max_hr 188" +
                    " profile_training_resting_hr 48 [activity_visibility_badge_self]",
                // When they joined is the public record's.
                "profile_fact_member_since=month_year month_short_3 2025 [visibility_public]",
            ),
            own.aboutRows(now, UnitSystem.Metric, null).read(),
        )
        assertEquals(
            "activity_visibility_badge_description activity_visibility_badge_self",
            own.aboutRows(now, UnitSystem.Metric, null)[1].audienceDescription?.read(),
        )
        // Each tier has its own icon: a globe for Public, the lock for Only me.
        assertEquals(
            listOf(true, false, false, false, false, false, true),
            own.aboutRows(now, UnitSystem.Metric, null).map { it.audienceIcon == AudienceIcon.Public },
        )
        // Someone else's profile never carries marks, even if a visibility were somehow set.
        val other = own.copy(isSelf = false)
        assertTrue(other.aboutRows(now, UnitSystem.Metric, null).all { it.audience == null && it.audienceDescription == null })
    }

    @Test
    fun theHeaderSaysWhoFollowsAndWhoApproves() {
        val followsBack = bob.copy(viewer = ProfileViewerState(followedBy = follow), followPolicy = FollowPolicy.APPROVE)
        assertTrue(state(followsBack).followsYou)
        assertFalse(state(followsBack, isSelf = true).followsYou)
        assertFalse(state(bob).followsYou)
        assertTrue(state(followsBack).approvesFollowers)
        assertFalse(state(bob.copy(followPolicy = FollowPolicy.OPEN)).approvesFollowers)
    }

    @Test
    fun theCountsLeadWithTheirFiguresAndOpenTheirLists() {
        val counted = bob.copy(activitiesCount = 1, followersCount = 1_200, followsCount = null)
        assertEquals(
            listOf("1 profile_count_activities/1", "1,200 profile_count_followers/1200", "0 profile_count_following"),
            ProfileTexts.counts(counted).map { "${it.figure.read().replace(' ', ',')} ${it.label.read()}" },
        )
        assertEquals(listOf(null, ProfileEvent.OpenFollowers, ProfileEvent.OpenFollowing), ProfileTexts.counts(counted).map { it.event })
    }

    @Test
    fun theSportsKeepTheAthletesOrder() {
        val sporty = bob.copy(sports = listOf("ride", "run"))
        assertEquals(listOf("sport_ride", "sport_run"), state(sporty).sports.map { it.label.read() })
        assertEquals(listOf(ActivityType("ride"), ActivityType("run")), state(sporty).sports.map { it.type })
        assertEquals(emptyList(), state(bob).sports)
    }

    @Test
    fun theFollowButtonFollowsTheViewersFollow() {
        assertEquals(FollowLabel.Follow, state().followLabel)
        assertTrue(state().followPrimary)
        val following = state(bob.copy(viewer = ProfileViewerState(following = follow)))
        assertEquals(FollowLabel.Following, following.followLabel)
        assertFalse(following.followPrimary)
        val requested = state(bob.copy(viewer = ProfileViewerState(following = follow, followRequested = true)))
        assertEquals(FollowLabel.Requested, requested.followLabel)
        assertFalse(requested.followPrimary)
        assertEquals("profile_requested", ProfileTexts.follow(FollowLabel.Requested).read())
    }

    @Test
    fun oneRowOfActionsShows() {
        assertEquals(ProfileActions.Own, state(isSelf = true).actions)
        assertEquals(ProfileActions.BlockedOnBluesky, state(blocking = true, onBluesky = true).actions)
        assertEquals(ProfileActions.Unblock, state(blocking = true).actions)
        assertEquals(ProfileActions.Follow, state().actions)
        assertFalse(state(blocking = true, onBluesky = true).offersBlock)
        assertTrue(state(blocking = true).offersBlock)
        assertFalse(state(blocking = true).showsActivities)
    }

    @Test
    fun theOwnInboxEntryCountsRequestsAndInvites() {
        val own = state(isSelf = true)
        // An open policy with nothing waiting: no Inbox.
        assertEquals(
            listOf(ProfileEvent.EditProfile, ProfileEvent.OpenStarredSegments),
            ProfileTexts.ownEntries(own).map { it.event },
        )
        // Requests, invites and what's new together; more than were counted.
        val busy = own.copy(inbox = InboxCounts(activityInvites = 1, followRequests = 1, new = 1))
        assertEquals(listOf("profile_edit", "starred_segments_title", "Inbox (3)"), ProfileTexts.ownEntries(busy).map { it.label.read() })
        assertEquals(ProfileEvent.OpenInbox, ProfileTexts.ownEntries(busy).last().event)
        assertEquals(
            "Inbox (inbox_more_than 500)",
            ProfileTexts.ownEntries(own.copy(inbox = InboxCounts(followRequests = 500, moreFollowRequests = true))).last().label.read(),
        )
        // Invites alone, with an open policy.
        assertEquals("Inbox (2)", ProfileTexts.ownEntries(own.copy(inbox = InboxCounts(activityInvites = 2))).last().label.read())
        assertEquals(
            "Inbox (inbox_more_than 100)",
            ProfileTexts.ownEntries(own.copy(inbox = InboxCounts(new = 100, moreNew = true))).last().label.read(),
        )
        // Everything seen and nothing waiting: Inbox with no number, since it still lists something.
        assertEquals("profile_inbox", ProfileTexts.ownEntries(own.copy(inbox = InboxCounts(anyListed = true))).last().label.read())
        // Approving followers with nothing waiting: the same.
        val approving = own.copy(content = ContentState(own.profile?.copy(followPolicy = FollowPolicy.APPROVE)))
        assertEquals("profile_inbox", ProfileTexts.ownEntries(approving).last().label.read())
        assertEquals(emptyList(), ProfileTexts.ownEntries(state()))
    }

    @Test
    fun theMenuSaysWhatATapDoes() {
        assertEquals("action_mute", ProfileTexts.mute(false).read())
        assertEquals("action_unmute", ProfileTexts.mute(true).read())
        assertEquals("action_block", ProfileTexts.block(false).read())
        assertEquals("action_unblock", ProfileTexts.block(true).read())
        assertEquals("block_confirm_title Bob", ProfileTexts.blockConfirmTitle(AppText.written("Bob")).read())
    }

    @Test
    fun aHiddenAthletesActivitiesWaitUntilRevealed() {
        val hidden = state(bob.copy(labels = listOf(LabelView(Did("did:plc:labeler"), value = "!hide"))))
        assertTrue(hidden.activitiesHidden)
        assertFalse(hidden.copy(revealed = Revealed(persistentSetOf(hidden.hiddenKey))).activitiesHidden)
        assertFalse(hidden.copy(isSelf = true).activitiesHidden)
        assertFalse(state().activitiesHidden)
    }

    @Test
    fun aLabelledAvatarIsBlurredUntilRevealed() {
        val labelled = state(bob.copy(labels = listOf(LabelView(Did("did:plc:labeler"), value = BlurReason.entries.first().value))))
        assertEquals(BlurReason.entries.first(), labelled.avatarBlur)
        assertNull(labelled.copy(revealed = Revealed(persistentSetOf("did:plc:bob"))).avatarBlur)
        assertNull(state().avatarBlur)
    }

    @Test
    fun theActivitiesAreEmptyOnlyOnceLoaded() {
        assertFalse(ProfileState(activities = ContentState(persistentListOf())).activitiesEmpty)
        assertTrue(ProfileState(activities = ContentState(persistentListOf(), Origin.Network, LoadStatus.Idle)).activitiesEmpty)
        assertEquals("Hi", state(bob.copy(description = "Hi")).bio?.text)
        assertNull(ProfileState().bio)
    }

    @Test
    fun theHandleLineIsLeftOutWhenTheHandleIsTheName() {
        assertEquals("handle_format bob.test", ProfileTexts.handleLine(bob)?.read())
        assertNull(ProfileTexts.handleLine(bob.copy(displayName = null)))
        assertNull(ProfileTexts.handleLine(bob.copy(handle = Handle.INVALID)))
    }
}
