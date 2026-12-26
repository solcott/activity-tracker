import SwiftUI
import Testing

@testable import ActivityTracker

/// The native profile in each of its sample states, against their references (graph/follow-requests, graph/blocks, graph/mutes,
/// dev/ios-snapshot-tests), on the samples' clock. The samples hold no picture URLs that load, so avatars are their initials.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ProfileSnapshotTests {
    nonisolated private static let samples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "self", "ownEmpty", "posts", "noPosts", "postsFailed",
        "signedOut",
    ]
    nonisolated private static let variants = [
        "following", "requested", "followPending", "muted", "blocked", "blockedOnBluesky", "ownApproving", "ownShared", "details",
        "followsYou",
        "ownDetails", "labeled", "warned", "hidden", "actionFailed", "goals", "ownGoals", "organization",
        "organizationNoUpdates", "organizationWaiting", "organizationLabeled", "verified", "organizationVerified", "verificationPaused",
        "nameReserved",
        "leagueMembers", "organizationVouched", "organizationVouchPaused", "brand", "climbing", "raceOrganizer",
        "raceOrganizerEmpty", "mentions",
    ]

    @Test(arguments: samples + variants)
    func profile(sample: String) throws {
        let state = try #require(Samples.profile[sample] ?? Samples.profileVariants[sample])
        assertAppSnapshot(of: NavigationStack { ProfilePage(state: state) }.environment(\.clock, Samples.clock), named: sample)
    }

    /// The You tab's first page, in the sky with the photo on its edge (ui/phone-sky): the athlete's own, one with nothing yet, and loading.
    @Test(arguments: ["ownDetails", "ownEmpty", "loading"])
    func you(sample: String) throws {
        let state = try #require(Samples.profile[sample] ?? Samples.profileVariants[sample])
        assertAppSnapshot(
            of: NavigationStack { ProfilePage(state: state) }.environment(\.tabRoot, true).environment(\.clock, Samples.clock),
            named: sample)
    }

    /// Beside a side pane the photo stays with the name.
    @Test func youOnAnIPad() throws {
        let state = try #require(Samples.profileVariants["ownDetails"])
        assertAppSnapshot(
            of: NavigationStack { ProfilePage(state: state) }.environment(\.tabRoot, true).environment(\.clock, Samples.clock),
            size: CGSize(width: 1_032, height: 800), named: "wide", pad: true)
    }

    /// Each identity chip's sheet on its own (identity/outside-verifications, identity/reserved-names), since a sheet doesn't render in a
    /// snapshot of the page that opens it.
    @Test(arguments: ["verified", "vouched", "paused", "reservedName", "reservedHandle"])
    func identitySheet(sample: String) throws {
        let marks = try #require(Samples.identitySheets[sample])
        let kind: IdentityMarkSheet.Kind =
            switch sample {
            case "verified", "vouched": .verified
            case "paused": .paused
            default: .reserved
            }
        let name =
            switch sample {
            case "reservedHandle": "specialized.bsky.social"
            case "vouched": "Park City Composite"
            default: "Maya Lindqvist"
            }
        // A vouch's Open shows only where the page can open its writer.
        let onOpen: ((String, Bool) -> Void)? = sample == "vouched" ? { _, _ in } : nil
        assertAppSnapshot(
            of: IdentityMarkSheet(sheet: kind, marks: marks, name: name, club: sample == "reservedName", onOpen: onOpen), named: sample)
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.profile.keys) == Set(Self.samples))
        #expect(Set(Samples.profileVariants.keys) == Set(Self.variants))
        #expect(Set(Samples.identitySheets.keys) == ["verified", "vouched", "paused", "reservedName", "reservedHandle"])
    }
}
