import SwiftUI
import Testing
import UIKit

@testable import ActivityTracker

/// What VoiceOver is told where a picture can't say it: labels only the accessibility tree holds, which no snapshot shows.
@MainActor
struct AccessibilityLabelTests {
    @Test func anOrganizationsLabelledAvatarSaysWhyItIsBlurred() async throws {
        let state = try #require(Samples.profileVariants["organizationLabeled"])
        let blur = try #require(state.avatarBlur)
        let read = try await labels(of: ProfilePage(state: state).environment(\.clock, Samples.clock))
        #expect(read.contains(AppStrings.string(ModerationTexts.shared.blur(reason: blur))), "\(read)")
        let plain = try #require(Samples.profileVariants["organization"])
        let unlabelled = try await labels(of: ProfilePage(state: plain).environment(\.clock, Samples.clock))
        #expect(!unlabelled.isEmpty && !unlabelled.contains(AppStrings.string(ModerationTexts.shared.blur(reason: blur))))
    }

    /// Every accessibility label in `view`, shown in a window of the app's scene until it has some.
    private func labels(of view: some View) async throws -> [String] {
        let was = try Self.setAutomation(true)
        defer { _ = try? Self.setAutomation(was) }
        let scene = try #require(UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first)
        let window = UIWindow(windowScene: scene)
        window.frame = CGRect(origin: .zero, size: Snapshots.screen)
        window.rootViewController = UIHostingController(rootView: NavigationStack { view })
        // Shown but never key: the snapshot suites draw in the key window (`ActivityDataScrollTests`).
        window.isHidden = false
        defer { window.isHidden = true }
        var found: [String] = []
        for _ in 0..<40 {
            try await Task.sleep(for: .milliseconds(50))
            let now = Self.labels(in: window)
            if !now.isEmpty && now == found { break }
            found = now
        }
        return found
    }

    private static func labels(in node: NSObject) -> [String] {
        let own = node.accessibilityLabel.map { [$0] } ?? []
        let count = node.accessibilityElementCount()
        let elements = count == NSNotFound ? [] : (0..<count).compactMap { node.accessibilityElement(at: $0) as? NSObject }
        let children = elements.isEmpty ? ((node as? UIView)?.subviews ?? []) : elements
        return own + children.flatMap { labels(in: $0) }
    }

    /// Turns on what a UI test does, returning whether it was on. SwiftUI builds its accessibility tree only while something reads it, as
    /// VoiceOver or a UI test does, and only the system's own library has the switch.
    private static func setAutomation(_ on: Bool) throws -> Bool {
        let library = try #require(dlopen("/usr/lib/libAccessibility.dylib", RTLD_NOW))
        let get = try #require(dlsym(library, "_AXSAutomationEnabled"))
        let set = try #require(dlsym(library, "_AXSSetAutomationEnabled"))
        let was = unsafeBitCast(get, to: (@convention(c) () -> Int32).self)() != 0
        unsafeBitCast(set, to: (@convention(c) (Int32) -> Void).self)(on ? 1 : 0)
        return was
    }
}
