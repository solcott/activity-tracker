import SwiftUI
import Testing
import UIKit

@testable import ActivityTracker

/// A jump on the activity page (its effort picture's tap, the section bar, the panel's story) scrolls the list to the section it names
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

    private func strength() throws -> ActivityDetailState { try #require(Samples.activityDetailMosaics["strength"]) }

    private func page(_ state: ActivityDetailState) throws -> ActivityDetailPage {
        try #require(state.content.data as? ActivityDetailPage)
    }

    /// How far the page's list has scrolled once it settles after jumping to `key`, in a window of the app's scene.
    private func scrolled(_ state: ActivityDetailState, to key: String?) async throws -> CGFloat {
        let scene = try #require(UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first)
        let window = UIWindow(windowScene: scene)
        window.frame = CGRect(origin: .zero, size: Snapshots.screen)
        let hosting = UIHostingController(
            rootView: NavigationStack { ActivityPage(state: state) }
                .environment(\.clock, Samples.clock)
                .environment(\.opensAtJump, key))
        window.rootViewController = hosting
        // Shown but never key: the snapshot suites, which may run alongside, draw in the key window and replace its controller.
        window.isHidden = false
        defer { window.isHidden = true }
        var offset: CGFloat = 0
        var steady = 0
        var found = false
        // Until the offset holds for a few turns; at the top, for two seconds, in case the jump is still to come.
        for _ in 0..<100 {
            try await Task.sleep(for: .milliseconds(50))
            guard let list = Self.list(in: hosting.view) else { continue }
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
