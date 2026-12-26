import CoreGraphics
import Testing

@testable import ActivityTracker

/// What the feed's sky remembers and how its days are found (ui/phone-sky).
@MainActor
struct TabSkyTests {
    @Test func theFirstWeekShownRisesWithoutALanding() throws {
        let week = try #require(Samples.feed["loaded"]?.week)
        let sky = TabSky()
        sky.show(week)
        #expect(sky.thisWeek.days.count == 7)
        #expect(sky.thisWeek.days.contains { $0 > 0 })
        #expect(sky.landings == 0)
        #expect(sky.day == nil)
    }

    @Test func theSameWeekAgainChangesNothing() throws {
        let week = try #require(Samples.feed["loaded"]?.week)
        let sky = TabSky()
        sky.show(week)
        let before = sky.thisWeek
        sky.show(week)
        #expect(sky.thisWeek == before)
        #expect(sky.landings == 0)
    }

    @Test func aTallerTodayLandsWithItsLabel() throws {
        let empty = try #require(Samples.feed["weekFolded"]?.week)
        let week = try #require(Samples.feed["loaded"]?.week)
        let sky = TabSky()
        sky.show(empty)
        sky.show(week)
        #expect(sky.landings == 1)
        #expect(sky.day == SkyWeekTexts.shared.thisWeek(week: week).firstIndex { $0.today })
    }

    @Test func aPointReadsTheDayItIsOver() {
        let frame = WeekFrame(size: CGSize(width: 350, height: 148))
        #expect(frame.index(at: 0) == 0)
        #expect(frame.index(at: 175) == 3)
        #expect(frame.index(at: 349) == 6)
        #expect(frame.index(at: 900) == 6)
        #expect(frame.index(at: -5) == 0)
    }

    @Test func aWeekWithNothingYetAnimatesFromTheGround() {
        let week = DayShares(days: [0.5, 1])
        #expect(week - .zero == week)
        #expect(DayShares.zero + week == week)
    }
}
