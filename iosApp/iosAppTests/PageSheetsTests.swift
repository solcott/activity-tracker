import SwiftUI
import Testing
import UIKit

@testable import ActivityTracker

/// A sheet goes with its page once another takes its place, as a link does (ui/ios-native-shell). The page is plain and its sheet UIKit's
/// own, so nothing but `closingSheets` can close it: a navigation stack with a sheet, alive here, changes the edges of the back arrow in
/// the pictures drawn meanwhile (RouteSnapshotTests).
@MainActor
@Suite(.serialized)
struct PageSheetsTests {
    @Observable final class Pages {
        var top = "thread"
    }

    private struct Page: View {
        let pages: Pages

        var body: some View { Text(verbatim: pages.top).closingSheets(whenLeaving: pages.top) }
    }

    private let pages = Pages()
    private let window: UIWindow
    private let root: UIViewController

    init() throws {
        let scene = try #require(UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first)
        root = UIHostingController(rootView: Page(pages: pages))
        window = UIWindow(windowScene: scene)
        window.rootViewController = root
        // Visible, not key: the pictures drawn meanwhile are drawn in the key window.
        window.isHidden = false
        window.layoutIfNeeded()
    }

    /// Waits up to ten seconds for `sheet` to be the one up, or for none to be.
    private func waits(for sheet: UIViewController?) async throws -> Bool {
        for _ in 0..<200 {
            if root.presentedViewController === sheet { return true }
            try await Task.sleep(for: .milliseconds(50))
        }
        return false
    }

    @Test func aSheetClosesOnceItsPageIsReplaced() async throws {
        defer { window.isHidden = true }
        let sheet = UIViewController()
        root.present(sheet, animated: false)
        #expect(try await waits(for: sheet))
        pages.top = "review"
        #expect(try await waits(for: nil))
    }

    @Test func theNextPagesOwnSheetStaysUp() async throws {
        defer { window.isHidden = true }
        let sheet = UIViewController()
        root.present(sheet, animated: false)
        #expect(try await waits(for: sheet))
        // What a sheet's own button that opens another page does, and that page then brings up a sheet of its own.
        root.dismiss(animated: true)
        pages.top = "review"
        #expect(try await waits(for: nil))
        let next = UIViewController()
        root.present(next, animated: false)
        try await Task.sleep(for: .milliseconds(500))
        #expect(root.presentedViewController === next)
    }
}
