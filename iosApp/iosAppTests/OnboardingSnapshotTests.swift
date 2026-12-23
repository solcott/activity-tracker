import SwiftUI
import Testing

@testable import ActivityTracker

/// Onboarding and the Bluesky suggestions' See all page in each of their sample states, against their references (profile/onboarding,
/// graph/bluesky-suggestions, dev/ios-snapshot-tests). The samples hold no picture URLs, so photos are their initials.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct OnboardingSnapshotTests {
    nonisolated private static let samples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
    ]
    nonisolated private static let variants = ["welcome", "reading", "welcomeAlone", "bioTooLong", "publicOnly", "continuing", "following"]

    @Test(arguments: samples + variants)
    func onboarding(sample: String) throws {
        let state = try #require(Samples.onboarding[sample] ?? Samples.onboardingVariants[sample])
        assertAppSnapshot(of: NavigationStack { OnboardingView(state: state) }, named: sample)
    }

    @Test(arguments: samples)
    func blueskySuggestions(sample: String) throws {
        let state = try #require(Samples.blueskySuggestions[sample])
        assertAppSnapshot(
            of: NavigationStack { BlueskySuggestionsView(state: state) }.environment(\.clock, Samples.clock), named: sample)
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.onboarding.keys) == Set(Self.samples))
        #expect(Set(Samples.onboardingVariants.keys) == Set(Self.variants))
        #expect(Set(Samples.blueskySuggestions.keys) == Set(Self.samples))
    }
}
