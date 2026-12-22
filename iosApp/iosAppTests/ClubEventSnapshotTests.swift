import SwiftUI
import Testing

@testable import ActivityTracker

/// A club's Events, an event's page and the event form in each of their sample states, against their references (clubs/club-events,
/// dev/ios-snapshot-tests), on the samples' clock: Events in each loading state and beyond (Past under Upcoming, a member's, off, Turn
/// on, signing in as the club, a series' dates open, a non-member's), the event page's shared samples and variants (full with a waitlist,
/// cancelled, rescheduled, a non-member's, after the event, asking for a pace group, a refused answer, Delete asking, signing in as the
/// club, an event that's gone), and the form filled, empty, searching for a place, asking which dates, signing in as the club, failed and
/// loading. The samples hold no picture URLs and no session, so avatars are initials and maps their stand-ins.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ClubEventSnapshotTests {
    nonisolated private static let eventsSamples = [
        "loading", "failed", "empty", "loaded", "refreshing", "refreshFailed", "loadingMore", "pageFailed", "end",
    ]
    nonisolated private static let eventsVariants = [
        "withPast", "member", "off", "turnOn", "turnOnSignIn", "seriesDates", "race", "nonMember",
    ]
    nonisolated private static let eventSamples = ["loading", "failed", "loaded", "refreshing", "refreshFailed"]
    nonisolated private static let eventVariants = [
        "full", "cancelled", "rescheduled", "nonMember", "otherAppPlace", "placeOnly", "past", "chooseGroup", "refused", "confirmDelete",
        "clubSignIn", "notFound",
    ]
    nonisolated private static let editSamples = ["loaded", "empty", "searching", "editingScope", "clubSignIn", "saveFailed", "loading"]
    /// Tall enough for the event's page and the whole form.
    private static let tall = CGSize(width: 393, height: 1_600)

    @Test(arguments: eventsSamples + eventsVariants)
    func events(sample: String) throws {
        let state = try #require(Samples.clubEvents[sample] ?? Samples.clubEventsVariants[sample])
        assertAppSnapshot(
            of: NavigationStack { ClubPage(state: state) }.environment(\.clock, Samples.clock), size: Self.tall, named: sample)
    }

    @Test(arguments: eventSamples + eventVariants)
    func event(sample: String) throws {
        let state = try #require(Samples.clubEvent[sample] ?? Samples.clubEventVariants[sample])
        assertAppSnapshot(
            of: NavigationStack { ClubEventPageView(state: state) }.environment(\.clock, Samples.clock), size: Self.tall, named: sample)
    }

    @Test(arguments: editSamples)
    func edit(sample: String) throws {
        let state = try #require(Samples.clubEventEdit[sample])
        assertAppSnapshot(
            of: NavigationStack { ClubEventEditView(state: state) }.environment(\.clock, Samples.clock), size: Self.tall, named: sample)
    }

    @Test func everySampleHasASnapshot() {
        #expect(Set(Samples.clubEvents.keys) == Set(Self.eventsSamples))
        #expect(Set(Samples.clubEventsVariants.keys) == Set(Self.eventsVariants))
        #expect(Set(Samples.clubEvent.keys) == Set(Self.eventSamples))
        #expect(Set(Samples.clubEventVariants.keys) == Set(Self.eventVariants))
        #expect(Set(Samples.clubEventEdit.keys) == Set(Self.editSamples))
    }
}
