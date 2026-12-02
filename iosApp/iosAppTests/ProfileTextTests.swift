import Foundation
import Testing

@testable import ActivityTracker

/// What the profile says and offers, read from Swift over its samples (graph/follow-requests, graph/blocks, graph/mutes,
/// dev/shared-display-text, dev/ios-swift-interop).
@MainActor
struct ProfileTextTests {
    private func read(_ text: (any AppText)?) -> String? { text.map { AppStrings.string($0) } }

    @Test func bobSeesAlice() throws {
        let state = try #require(Samples.profile["loaded"])
        let profile = try #require(state.profile)
        #expect(read(ProfileTexts.shared.title(profile: profile)) == "Alice")
        #expect(read(LabelText.shared.handle(handle: profile.handle.value)) == "@alice.test")
        #expect(state.bio == "Trail runner and weekend rider.")
        #expect(read(ProfileTexts.shared.activities(count: profile.activitiesCount)) == "42 activities")
        #expect(read(ProfileTexts.shared.followers(count: profile.followersCount)) == "12 followers")
        #expect(read(ProfileTexts.shared.following(count: profile.followsCount)) == "8 following")
        #expect(state.actions == .Follow)
        #expect(state.followLabel == .Follow && state.followPrimary)
        #expect(read(ProfileTexts.shared.follow(label: state.followLabel)) == "Follow")
        #expect(!state.activityList.elements(as: ActivityView.self).isEmpty)
        #expect(state.showsActivities && !state.activitiesHidden && !state.activitiesEmpty)
    }

    @Test func beforeItLoadsTheTitleIsProfile() throws {
        let state = try #require(Samples.profile["loading"])
        #expect(state.profile == nil)
        #expect(read(ProfileTexts.shared.title(profile: state.profile)) == "Profile")
        #expect(state.activityList.elements(as: ActivityView.self).isEmpty)
    }

    @Test func noActivities() throws {
        let state = try #require(Samples.profile["empty"])
        #expect(state.activitiesEmpty)
        #expect(read(ProfileTexts.shared.activitiesEmpty) == "No activities yet.")
    }

    @Test func followingAndRequested() throws {
        let following = try #require(Samples.profileVariants["following"])
        #expect(read(ProfileTexts.shared.follow(label: following.followLabel)) == "Following")
        #expect(!following.followPrimary)
        let requested = try #require(Samples.profileVariants["requested"])
        #expect(read(ProfileTexts.shared.follow(label: requested.followLabel)) == "Requested")
        #expect(try #require(Samples.profileVariants["followPending"]).followPending)
    }

    @Test func theMenuAndTheBlock() throws {
        let muted = try #require(Samples.profileVariants["muted"])
        #expect(read(ProfileTexts.shared.mute(muting: muted.muting)) == "Unmute")
        let blocked = try #require(Samples.profileVariants["blocked"])
        #expect(blocked.actions == .Unblock && blocked.offersBlock && !blocked.showsActivities)
        #expect(read(ProfileTexts.shared.block(blocking: blocked.blocking)) == "Unblock")
        let bluesky = try #require(Samples.profileVariants["blockedOnBluesky"])
        #expect(bluesky.actions == .BlockedOnBluesky && !bluesky.offersBlock)
        #expect(read(ProfileTexts.shared.blockedOnBluesky) == "Blocked on Bluesky. Unblock them there.")
        let alice = try #require(Samples.profile["loaded"]?.profile)
        #expect(read(ProfileTexts.shared.blockConfirmTitle(name: ProfileTexts.shared.name(profile: alice))) == "Block Alice?")
    }

    @Test func theOwnProfilesEntries() throws {
        let state = try #require(Samples.profileVariants["ownApproving"])
        #expect(state.actions == .Own)
        #expect(
            ProfileTexts.shared.ownEntries(state: state).map { read($0.label) } == [
                "Edit profile", "Starred segments", "Inbox (502+)",
            ])
        #expect(ProfileTexts.shared.ownEntries(state: state).last?.event is ProfileEvent.OpenInbox)
    }

    @Test func theAboutRowsInBothUnits() throws {
        let state = try #require(Samples.profileVariants["details"])
        let metric = state.aboutRows(now: Samples.clock.now, units: .Metric, countryName: "United States")
        #expect(metric.map { read($0.value) }.first == "Boulder, CO, United States")
        #expect(metric.contains { read($0.value) == "168 cm" })
        #expect(metric.contains { read($0.value) == "61.5 kg" })
        #expect(metric.allSatisfy { $0.audience == nil })
        let imperial = state.aboutRows(now: Samples.clock.now, units: .Imperial, countryName: nil)
        #expect(imperial.contains { read($0.value) == "5′ 6″" })
    }

    @Test func onlyTheOwnProfileMarksWhoSeesADetail() throws {
        let own = try #require(Samples.profileVariants["ownDetails"])
        let rows = own.aboutRows(now: Samples.clock.now, units: .Metric, countryName: nil)
        // Public is marked too, beside a globe rather than a lock.
        #expect(read(rows.first?.audience) == "Public")
        #expect(rows.first?.audiencePublic == true)
        #expect(rows.contains { read($0.audience) == "Mutuals" })
        let other = try #require(Samples.profileVariants["followsYou"])
        #expect(other.followsYou)
        #expect(other.approvesFollowers)
    }

    @Test func labelsBlurTheAvatarAndHideTheActivities() throws {
        let labeled = try #require(Samples.profileVariants["labeled"])
        #expect(labeled.avatarBlur != nil)
        // A media label blurs the picture and says nothing more to others, as on the shared page.
        #expect(labeled.notices().isEmpty)
        let warned = try #require(Samples.profileVariants["warned"])
        #expect(warned.notices().count == 1)
        let hidden = try #require(Samples.profileVariants["hidden"])
        #expect(hidden.activitiesHidden)
    }
}
