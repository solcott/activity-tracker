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

    @Test func aReportsPhotosAreNumberedToRemoveAmongSeveral() async throws {
        let several = try await labels(of: photos(["p1", "p2"]))
        #expect(several.contains("Remove photo 1") && several.contains("Remove photo 2"), "\(several)")
        let one = try await labels(of: photos(["p1"]))
        #expect(one.contains("Remove photo"), "\(one)")
    }

    @Test func aClubRulesMenuIsNamedByItsRule() async throws {
        let rule = try #require(Samples.clubSettings["loaded"]?.rules.elements(as: ClubRuleView.self).first)
        let read = try await labels(of: ClubRuleMenu(rule: rule, index: 0, count: 2) { _ in })
        #expect(read.contains("Actions for 1. \(rule.title)"), "\(read)")
    }

    /// The caption above or beside a field is hidden from VoiceOver, so the field itself has to say its name, empty or not.
    @Test(arguments: [AppTextField.Layout.stacked, .row, .multiline, .bare, .listRow], [false, true])
    func aFieldSaysItsName(layout: AppTextField.Layout, written: Bool) async throws {
        let state = TextFieldPackage.textFieldStateOf(initialText: written ? "Sunday ride" : "")
        let model = TextFieldModel(state)
        let read = try await labels(of: Form { AppTextField(label: .clubThreadTitle, model: model, state: state, layout: layout) })
        #expect(read.contains(String(localized: .clubThreadTitle)), "\(read)")
    }

    private func photos(_ keys: [String]) -> some View {
        Form {
            ReportPhotosSection(
                photos: keys.map { ReportPhotoChoice(key: $0, url: nil, alt: nil, fromNonPublic: false, picked: nil) },
                room: 0, canAdd: false, picked: .constant([]), preparing: false, addLabel: .trailPhotosTitle, remove: { _ in }
            ) {
                EmptyView()
            }
        }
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
