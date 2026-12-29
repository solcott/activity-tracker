import SwiftUI
import Testing
import UIKit

@testable import ActivityTracker

/// The activity page's bar takes its title only once the header's title has scrolled under it (feed/activity-page-layout, the
/// Headline Names The Page Rule), and is dark for the violet header only while that is under it, which a snapshot can't show, since it draws without turning the run loop or scrolling.
@MainActor
struct ActivityPageTitleTests {
    @Test func theBarNamesThePageOnceTheHeadersTitleHasGone() async throws {
        let state = try #require(Samples.activityDetailVariants["ownRide"])
        let page = try #require(state.content.data as? ActivityDetailPage)
        let title = AppStrings.string(ActivityPageTexts.shared.heading(activity: page.activity))

        let scene = try #require(UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first)
        let window = UIWindow(windowScene: scene)
        window.overrideUserInterfaceStyle = .light
        window.frame = CGRect(origin: .zero, size: Snapshots.screen)
        let hosting = UIHostingController(rootView: NavigationStack { ActivityPage(state: state) }.environment(\.clock, Samples.clock))
        window.rootViewController = hosting
        // Shown but never key: the snapshot suites, which may run alongside, draw in the key window and replace its controller.
        window.isHidden = false
        defer { window.isHidden = true }

        let list = try await settled { Self.list(in: hosting.view) }
        // Laid out at the top, the header's title names the page and the bar's stays empty.
        try await Task.sleep(for: .milliseconds(300))
        #expect(!Self.barShows(title, in: window), "the header names the page at the top")
        #expect(Self.barStyle(in: window) == .dark, "the bar is the header's at the top")

        // Scrolled to the end, again as the list lays out more rows, until the bar names the page.
        let shown = try? await settled { () -> Bool? in
            let end = max(list.contentSize.height + list.adjustedContentInset.bottom - list.bounds.height, 0)
            if list.contentOffset.y < end - 1 { list.setContentOffset(CGPoint(x: 0, y: end), animated: false) }
            return Self.barShows(title, in: window) ? true : nil
        }
        #expect(shown == true, "the bar names the page once the header's title has gone")
        let system = try? await settled { Self.barStyle(in: window) == .light ? true : nil }
        #expect(system == true, "the bar is the system's once the header has gone")
    }

    /// The first non-nil answer of `probe`, asked every twentieth of a second for up to five seconds.
    private func settled<T>(_ probe: () -> T?) async throws -> T {
        for _ in 0..<100 {
            if let answer = probe() { return answer }
            try await Task.sleep(for: .milliseconds(50))
        }
        return try #require(probe())
    }

    /// Whether the navigation bar shows `title`: a label holding it with nothing between it and the bar hidden or transparent (a removed
    /// title keeps its label, in a wrapper faded out).
    private static func barShows(_ title: String, in window: UIWindow) -> Bool {
        guard let bar = views(in: window).first(where: { $0 is UINavigationBar }) else { return false }
        return views(in: bar).contains { view in
            guard (view as? UILabel)?.text == title else { return false }
            var current: UIView? = view
            while let shown = current, shown !== bar {
                if shown.isHidden || shown.alpha < 0.01 { return false }
                current = shown.superview
            }
            return true
        }
    }

    private static func barStyle(in window: UIWindow) -> UIUserInterfaceStyle? {
        views(in: window).first { $0 is UINavigationBar }?.traitCollection.userInterfaceStyle
    }

    /// The page's list: the tallest scroll view.
    private static func list(in view: UIView) -> UIScrollView? {
        views(in: view).compactMap { $0 as? UIScrollView }.filter { $0.contentSize.height > $0.bounds.height }
            .max { $0.contentSize.height < $1.contentSize.height }
    }

    private static func views(in view: UIView) -> [UIView] {
        [view] + view.subviews.flatMap { views(in: $0) }
    }
}
