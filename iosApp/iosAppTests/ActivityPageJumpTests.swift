import SwiftUI
import Testing
import UIKit

@testable import ActivityTracker

/// A jump on the activity page (its effort picture's tap, the section bar, the header's story) scrolls the list to the section it names
/// (feed/effort-pictures, feed/activity-page-layout), which a snapshot can't show, since it draws without turning the run loop.
@MainActor
struct ActivityPageJumpTests {
    @Test func opensAtTheTopWithNoJump() async throws {
        #expect(try await scrolled(strength(), to: nil) < 1)
    }

    @Test func thePictureScrollsToTheSectionItIsDrawnFrom() async throws {
        let state = try strength()
        let section = try #require(try page(state).pictureJump)
        let offset = try await scrolled(state, to: section.key)
        #expect(offset > 100, "the sets are at the top of the page, not \(offset) down")
    }

    /// Every section the bar lists, those off screen the list hasn't placed yet included.
    @Test func theBarScrollsToEachSection() async throws {
        let state = try #require(Samples.activityDetailVariants["ownRide"])
        let keys = ActivityPageTexts.shared.jumps(page: try page(state)).map(\.key).filter { $0 != PageJump.Companion.shared.OVERVIEW }
        for key in [PageJump.Companion.shared.SEGMENTS, PageJump.Companion.shared.ALL_DATA] {
            #expect(keys.contains(key), "the sample has no \(key) to jump to")
        }
        for key in keys {
            let offset = try await scrolled(state, to: key)
            #expect(offset > 100, "\(key) is on screen, not \(offset) down")
        }
    }

    /// A section too near the end to reach the top is shown at the page's very end, and leaving for another tab and coming back, before
    /// the reader has scrolled, leaves the page there.
    @Test(arguments: [PageJump.Companion.shared.SEGMENTS, PageJump.Companion.shared.ALL_DATA])
    func aLateSectionHoldsThroughAnotherTab(key: String) async throws {
        let tabs = Tabs()
        let page = TabbedPage(state: try #require(Samples.activityDetailVariants["ownRide"]), tabs: tabs)
        try await shown(page, jump: key) { view in
            let atEnd = try await turns { Self.toEnd(in: view).map { abs($0) < 1 } == true }
            #expect(atEnd, "\(key) stops \(Self.toEnd(in: view) ?? -1) short of the end")
            let jumped = try await settled(in: view)
            tabs.page = false
            let left = try await turns { Self.list(in: view) == nil }
            #expect(left, "the other tab never showed")
            tabs.page = true
            let returned = try await turns { Self.list(in: view) != nil }
            #expect(returned, "the page never came back")
            let back = try await settled(in: view)
            #expect(abs(back - jumped) < 1, "\(key) was at \(jumped), and is at \(back) after another tab")
        }
    }

    /// Once a jump has shown the summits reached, the page is the reader's again: scrolled back up, it stays there.
    @Test func aJumpToTheSummitsLetsGoOnceTheyShow() async throws {
        let state = try #require(Samples.activityDetailVariants["summits"])
        let root = NavigationStack { ActivityPage(state: state) }
        try await shown(root, jump: PageJump.Companion.shared.SITES) { view in
            let offset = try await settled(in: view)
            #expect(offset > 20, "the summits are at the top of the page, not \(offset) down")
            let list = try #require(Self.list(in: view))
            let top = CGPoint(x: 0, y: -list.adjustedContentInset.top)
            list.setContentOffset(top, animated: false)
            for _ in 0..<10 {
                try await Task.sleep(for: .milliseconds(100))
                #expect(abs(list.contentOffset.y - top.y) < 1, "the jump pulled the page back to \(list.contentOffset.y)")
            }
        }
    }

    /// Whether `met` comes true within some turns of the run loop, counted rather than timed: the suites run at once on the main thread, so
    /// a second may pass between two of them.
    private func turns(until met: () -> Bool) async throws -> Bool {
        for _ in 0..<200 {
            if met() { return true }
            try await Task.sleep(for: .milliseconds(50))
        }
        return met()
    }

    /// How far the page's list still is from its end; nil while it isn't drawn.
    private static func toEnd(in view: UIView) -> CGFloat? {
        list(in: view).map { $0.contentSize.height + $0.adjustedContentInset.bottom - $0.bounds.height - $0.contentOffset.y }
    }

    private func strength() throws -> ActivityDetailState { try #require(Samples.activityDetailMosaics["strength"]) }

    private func page(_ state: ActivityDetailState) throws -> ActivityDetailPage {
        try #require(state.content.data as? ActivityDetailPage)
    }

    /// How far the page's list has scrolled once it settles after jumping to `key`.
    private func scrolled(_ state: ActivityDetailState, to key: String?) async throws -> CGFloat {
        try await shown(NavigationStack { ActivityPage(state: state) }, jump: key) { try await settled(in: $0) }
    }

    /// Draws `root`, whose page jumps to `key`, in a window of the app's scene while `check` reads it.
    private func shown<Root: View, Value>(_ root: Root, jump key: String?, check: (UIView) async throws -> Value) async throws -> Value {
        let scene = try #require(UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first)
        let window = UIWindow(windowScene: scene)
        window.frame = CGRect(origin: .zero, size: Snapshots.screen)
        let hosting = UIHostingController(rootView: root.environment(\.clock, Samples.clock).environment(\.opensAtJump, key))
        window.rootViewController = hosting
        // Shown but never key: the snapshot suites, which may run alongside, draw in the key window and replace its controller.
        window.isHidden = false
        defer { window.isHidden = true }
        return try await check(hosting.view)
    }

    /// How far the page's list has scrolled once its offset holds for a few turns; at the top, for two seconds, in case the jump is still
    /// to come.
    private func settled(in view: UIView) async throws -> CGFloat {
        var offset: CGFloat = 0
        var steady = 0
        var found = false
        for _ in 0..<100 {
            try await Task.sleep(for: .milliseconds(50))
            guard let list = Self.list(in: view) else { continue }
            found = true
            let now = list.contentOffset.y + list.adjustedContentInset.top
            steady = abs(now - offset) < 0.5 ? steady + 1 : 0
            offset = now
            if steady >= (offset > 1 ? 5 : 40) { break }
        }
        #expect(found, "the page's list was never laid out")
        return offset
    }

    /// The page's list: the tallest scroll view.
    private static func list(in view: UIView) -> UIScrollView? {
        scrollViews(in: view).filter { $0.contentSize.height > $0.bounds.height }.max { $0.contentSize.height < $1.contentSize.height }
    }

    private static func scrollViews(in view: UIView) -> [UIScrollView] {
        let own: [UIScrollView] = (view as? UIScrollView).map { [$0] } ?? []
        return own + view.subviews.flatMap { scrollViews(in: $0) }
    }
}

/// Which of `TabbedPage`'s tabs shows.
@Observable private final class Tabs {
    var page = true
}

/// The page in a tab, as the shell shows it, beside an empty one.
private struct TabbedPage: View {
    let state: ActivityDetailState
    @Bindable var tabs: Tabs

    var body: some View {
        TabView(selection: $tabs.page) {
            Tab(value: true) {
                NavigationStack { ActivityPage(state: state) }
            } label: {
                Text(verbatim: "Page")
            }
            Tab(value: false) {
                Color.clear
            } label: {
                Text(verbatim: "Other")
            }
        }
    }
}
