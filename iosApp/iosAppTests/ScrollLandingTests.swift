import Testing

@testable import ActivityTracker

/// How a list opens at a row (`ScrollLanding`): it keeps scrolling until the row is on screen, however long the rows around it take.
@MainActor
struct ScrollLandingTests {
    /// How often a list scrolls to a row that shows after `needed` tries.
    private func scrolls(needed: Int) async -> Int {
        var scrolls = 0
        await ScrollLanding.land(pause: .zero, scroll: { scrolls += 1 }, isShown: { scrolls >= needed })
        return scrolls
    }

    @Test func aRowPlacedLateIsStillReached() async {
        // Once more after it shows, which settles it at its anchor.
        #expect(await scrolls(needed: 12) == 13)
    }

    @Test func aRowThereAtOnceStopsTheTrying() async {
        #expect(await scrolls(needed: 1) == 2)
    }

    @Test func aRowThatNeverShowsIsGivenUp() async {
        #expect(await scrolls(needed: .max) == ScrollLanding.tries + 1)
    }
}
