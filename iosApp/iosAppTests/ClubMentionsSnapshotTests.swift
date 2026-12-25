import SwiftUI
import Testing

@testable import ActivityTracker

/// Mentions in a club against their references (feed/mentions, clubs/club-discussions, clubs/club-page; dev/ios-snapshot-tests): the list
/// over the New thread sheet with someone outside the club, the links on a thread's page and on About, the colour alone in the list of
/// threads, the list over a reply, and the line under a description that names someone.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ClubMentionsSnapshotTests {
    private var samples: ClubPackage.ClubMentionSamples { Samples.clubMentions }

    @Test func newThread() {
        assertAppSnapshot(of: ClubThreadSheet(draft: samples.composing).environment(\.clock, Samples.clock), named: "mentionList")
    }

    @Test func threadPage() {
        assertAppSnapshot(of: onClock(ClubThreadPageView(state: samples.page)), named: "links")
    }

    @Test func replying() {
        assertAppSnapshot(of: onClock(ClubThreadPageView(state: samples.replying)), named: "mentionList")
    }

    @Test func threads() {
        assertAppSnapshot(of: onClock(ClubPage(state: samples.threads)), named: "colour")
    }

    @Test func about() {
        assertAppSnapshot(of: onClock(ClubPage(state: samples.about)), named: "links")
    }

    @Test func createClub() {
        assertAppSnapshot(
            of: onClock(CreateClubView(state: samples.describing)), size: CGSize(width: 393, height: 1_900), named: "names")
    }

    @Test func editClub() {
        assertAppSnapshot(of: onClock(CreateClubView(state: samples.editing)), named: "mentionList")
    }

    private func onClock(_ page: some View) -> some View { NavigationStack { page }.environment(\.clock, Samples.clock) }
}
