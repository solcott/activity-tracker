import SwiftUI
import Testing

@testable import ActivityTracker

/// Sign-in in each of its sample states, against its references (dev/ios-snapshot-tests): the promises or the one notice, and the
/// pinned field, failure and Sign in under them; then the expired notice at an accessibility size, and the promises with the keyboard up,
/// drawn as the screen's height the keyboard leaves; and the accounts the field suggests in the card's place, in each of their states.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct LoginSnapshotTests {
    nonisolated private static let samples = [
        "loaded", "starting", "failed", "expired", "expiredRecording", "signInAgain", "left", "waiting", "expiredFailed", "signUpFailed",
        "permissionsFailed",
        "shared",
        "suggestionsDevice", "suggestionsTyped", "suggestionsExplaining", "suggestionsBluesky", "suggestionsLoading",
        "suggestionsUnavailable", "suggestionsNone", "handleMissing",
    ]

    @Test(arguments: samples)
    func signIn(sample: String) throws {
        let state = try #require(Samples.login[sample])
        assertAppSnapshot(of: LoginView(state: state), named: sample)
    }

    @Test func atAccessibilitySize() throws {
        let state = try #require(Samples.login["expiredFailed"])
        assertAppSnapshot(of: LoginView(state: state).environment(\.dynamicTypeSize, .accessibility2), named: "accessibility")
    }

    @Test(arguments: ["loaded", "suggestionsBluesky"])
    func largeText(sample: String) throws {
        let state = try #require(Samples.login[sample])
        assertAppSnapshot(
            of: LoginView(state: state).environment(\.dynamicTypeSize, .accessibility2), size: CGSize(width: 393, height: 1_300),
            named: "\(sample)Large")
    }

    @Test func onAnIPad() throws {
        let state = try #require(Samples.login["loaded"])
        assertAppSnapshot(of: LoginView(state: state), size: CGSize(width: 820, height: 1_180), named: "iPad", pad: true)
    }

    /// An iPhone 17's height less its keyboard's: the bottom part stays whole above it and the card scrolls.
    @Test func keyboardUp() throws {
        let state = try #require(Samples.login["loaded"])
        assertAppSnapshot(of: LoginView(state: state), size: CGSize(width: 393, height: 520), named: "keyboardUp")
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.login.keys) == Set(Self.samples))
    }
}
