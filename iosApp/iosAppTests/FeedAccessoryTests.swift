import Testing

@testable import ActivityTracker

/// When the feed's pill shows, and so when the feed's bar leaves Add out (ui/app-shell): only on a system with the accessory (iOS 26.1),
/// and there by Kotlin's rule.
struct FeedAccessoryTests {
    @Test func beforeIOS26Point1TheBarKeepsAdd() {
        #expect(!FeedAccessoryAvailability.feedPillShows(supported: false, recording: false))
    }

    @Test func fromIOS26Point1ThePillHoldsAdd() {
        #expect(FeedAccessoryAvailability.feedPillShows(supported: true, recording: false))
    }

    @Test func aRecordingTakesThePillsPlace() {
        #expect(!FeedAccessoryAvailability.feedPillShows(supported: true, recording: true))
    }

    @Test func theSystemSaysWhetherItHasTheAccessory() {
        if #available(iOS 26.1, *) {
            #expect(FeedAccessoryAvailability.supported)
        } else {
            #expect(!FeedAccessoryAvailability.supported)
        }
    }
}
