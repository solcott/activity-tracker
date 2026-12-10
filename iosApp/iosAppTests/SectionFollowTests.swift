import SwiftUI
import Testing

@testable import ActivityTracker

/// Which section a page's section bar names (`SectionFollow`): the first on screen, following the scroll, except the one just chosen,
/// until the reader scrolls themselves.
@MainActor
struct SectionFollowTests {
    private let keys = ["overview", "laps", "zones", "segments"]

    @Test func namesNothingWithNothingOnScreen() {
        #expect(SectionFollow().selected(in: keys) == nil)
    }

    @Test func followsTheFirstSectionOnScreen() {
        var follow = SectionFollow()
        follow.seen("zones", true)
        follow.seen("laps", true)
        #expect(follow.selected(in: keys) == 1)
        follow.seen("laps", false)
        #expect(follow.selected(in: keys) == 2)
        #expect(follow.shows("zones"))
        #expect(!follow.shows("laps"))
    }

    @Test func namesTheChosenSectionWhileTheOnesAboveItStillShow() {
        var follow = SectionFollow()
        follow.seen("laps", true)
        follow.seen("zones", true)
        follow.seen("segments", true)
        follow.choose("segments")
        #expect(follow.selected(in: keys) == 3)
        // Scrolling the page there itself doesn't let it go.
        follow.scrollPhase(.animating)
        follow.scrollPhase(.idle)
        #expect(follow.selected(in: keys) == 3)
    }

    @Test func followsTheScrollAgainOnceTheReaderScrolls() {
        var follow = SectionFollow()
        follow.seen("laps", true)
        follow.choose("segments")
        follow.scrollPhase(.interacting)
        #expect(follow.selected(in: keys) == 1)
    }

    @Test func aChosenKeyTheBarDoesNotHaveFallsBackToTheScroll() {
        var follow = SectionFollow()
        follow.seen("zones", true)
        // A story item's row the bar names no section for.
        follow.choose("photo:2")
        #expect(follow.selected(in: keys) == 2)
    }
}
