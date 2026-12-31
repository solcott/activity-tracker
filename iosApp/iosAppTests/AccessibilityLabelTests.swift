import Nuke
import SwiftUI
import Testing
import UIKit

@testable import ActivityTracker

/// What VoiceOver is told where a picture can't say it: labels only the accessibility tree holds, which no snapshot shows.
/// One at a time: the switch that builds the tree (`setAutomation`) is the whole process's, so a test that ended would turn it off under
/// another still reading.
@MainActor
@Suite(.serialized)
struct AccessibilityLabelTests {
    @Test func anOrganizationsLabelledAvatarSaysWhyItIsBlurredAndShow() async throws {
        let state = try #require(Samples.profileVariants["organizationLabeled"])
        let blur = try #require(state.avatarBlur)
        let why = AppStrings.string(ModerationTexts.shared.show(reason: blur))
        // The portrait drops Show over a photo that can't load, and the sample's URL can't: a drawn one stands for it.
        seedPhoto(at: try #require(state.profile?.avatar))
        let read = try await labels(of: ProfilePage(state: state).environment(\.clock, Samples.clock), until: why)
        #expect(read.contains(why), "\(read)")
        let plain = try #require(Samples.profileVariants["organization"])
        // The handle stands beside the avatar, so once it is read the avatar would be too.
        let profile = try #require(plain.profile)
        let handle = AppStrings.string(try #require(LabelText.shared.handleLine(handle: profile.handle.value)))
        let unlabelled = try await labels(of: ProfilePage(state: plain).environment(\.clock, Samples.clock), until: handle)
        #expect(unlabelled.contains(handle) && !unlabelled.contains(why), "\(unlabelled)")
    }

    private func seedPhoto(at url: String) {
        let size = CGSize(width: Snapshots.screen.width, height: Snapshots.screen.width)
        let photo = UIGraphicsImageRenderer(size: CGSize(width: 8, height: 8)).image { $0.fill(CGRect(x: 0, y: 0, width: 8, height: 8)) }
        for scale in [2.0, 3.0] {
            if let request = RemoteImages.request(for: url, maxSize: size, scale: scale) {
                ImagePipeline.shared.cache[request] = ImageContainer(image: photo)
            }
        }
    }

    @Test func aReportsPhotosAreNumberedToRemoveAmongSeveral() async throws {
        let several = try await labels(of: photos(["p1", "p2"]), until: "Remove photo 2")
        #expect(several.contains("Remove photo 1") && several.contains("Remove photo 2"), "\(several)")
        let one = try await labels(of: photos(["p1"]), until: "Remove photo")
        #expect(one.contains("Remove photo"), "\(one)")
    }

    @Test func aClubRulesMenuIsNamedByItsRule() async throws {
        let rule = try #require(Samples.clubSettings["loaded"]?.rules.elements(as: ClubRuleView.self).first)
        let name = "Actions for 1. \(rule.title)"
        let read = try await labels(of: ClubRuleMenu(rule: rule, index: 0, canMoveUp: false, canMoveDown: true) { _ in }, until: name)
        #expect(read.contains(name), "\(read)")
    }

    /// The caption above or beside a field is hidden from VoiceOver, so the field itself has to say its name, empty or not.
    @Test(arguments: [AppTextField.Layout.stacked, .row, .multiline, .bare, .listRow], [false, true])
    func aFieldSaysItsName(layout: AppTextField.Layout, written: Bool) async throws {
        let state = TextFieldPackage.textFieldStateOf(initialText: written ? "Sunday ride" : "")
        let model = TextFieldModel(state)
        let name = String(localized: .clubThreadTitle)
        let read = try await labels(
            of: Form { AppTextField(label: .clubThreadTitle, model: model, state: state, layout: layout) }, until: name)
        #expect(read.contains(name), "\(read)")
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

    /// A closed set of zones is one button: its name, its thresholds and the kind its blocks show ("Zone blocks").
    @Test func aClosedSetOfZonesIsReadAsOneControl() async throws {
        let state = try #require(Samples.trainingZonesVariants["runAndRide"])
        let ride = "Ride zones"
        let read = try await labels(of: NavigationStack { TrainingZonesView(state: state) }, until: ride)
        let set = try #require(read.first { $0.contains(ride) }, "\(read)")
        #expect(set.contains("265 W") && set.contains("Power zones"), "\(set)")
        #expect(!set.contains("399+"), "\(set)")
    }

    /// A title that can be selected (ui/text-selection) is still read once, as a heading.
    @Test func aSelectableTitleIsReadOnceAsAHeading() async throws {
        let page = try #require(Samples.clubThread["loaded"])
        let title = try #require(page.page?.thread.title)
        let read = try await elements(of: ClubThreadPageView(state: page).environment(\.clock, Samples.clock)) { shown in
            shown.contains { $0.label == title }
        }
        .filter { $0.label == title }
        #expect(read.map(\.heading) == [true], "\(read)")
    }

    /// A post opens from its card in a list, but on its own page it is no button (ui/text-selection).
    @Test func aPostOffersToOpenOnlyInAList() async throws {
        let content = PostCardContent.Companion.shared.of(
            post: try #require(Samples.postCards["proposal"]), viewerDid: Samples.postViewer, reason: nil)
        let open = AppStrings.string(PostCardContent.Companion.shared.open())
        // The proposed name is on the card either way, so an action missing beside it is one the card doesn't offer.
        let name = try #require(content.proposal?.name)
        func actions(onItsPage: Bool) async throws -> [String] {
            let read = try await elements(
                of: List { PostCardView(content: content, send: { _ in }, onItsPage: onItsPage) }.environment(\.clock, Samples.clock)
            ) { shown in shown.contains { $0.label == name } }
            try #require(read.contains { $0.label == name }, "\(read)")
            return read.flatMap(\.actions)
        }
        let listed = try await actions(onItsPage: false)
        #expect(listed.contains(open), "\(listed)")
        let onItsPage = try await actions(onItsPage: true)
        #expect(!onItsPage.contains(open), "\(onItsPage)")
    }

    /// What VoiceOver is given for one element.
    private struct Element: Equatable {
        let label: String?
        let heading: Bool
        let actions: [String]
    }

    /// Every accessibility label in `view` once it has `label`.
    private func labels(of view: some View, until label: String) async throws -> [String] {
        try await elements(of: view) { shown in shown.contains { $0.label == label } }.compactMap(\.label)
    }

    /// Every accessibility element in `view`, shown in a window of the app's scene until `ready` holds and two reads in a row agree. Two
    /// that agree aren't enough: on a slow machine the bar is there well before the page under it. After `reads` it gives what there is, for
    /// the test to say what is missing. It counts reads, not time: the other suites share the main thread, and can hold it for longer
    /// between two reads than any limit worth setting.
    private func elements(
        of view: some View, reads: Int = 400, until ready: ([Element]) -> Bool
    ) async throws -> [Element] {
        let was = try Self.setAutomation(true)
        defer { _ = try? Self.setAutomation(was) }
        let scene = try #require(UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }.first)
        let window = UIWindow(windowScene: scene)
        window.frame = CGRect(origin: .zero, size: Snapshots.screen)
        window.rootViewController = UIHostingController(rootView: NavigationStack { view })
        // Shown but never key: the snapshot suites draw in the key window (`ActivityDataScrollTests`).
        window.isHidden = false
        defer { window.isHidden = true }
        var found: [Element] = []
        for _ in 0..<reads {
            try await Task.sleep(for: .milliseconds(50))
            let now = Self.elements(in: window)
            if ready(now) && now == found { break }
            found = now
        }
        return found
    }

    private static func elements(in node: NSObject) -> [Element] {
        let own = Element(
            label: node.accessibilityLabel, heading: node.accessibilityTraits.contains(.header),
            actions: node.accessibilityCustomActions?.map(\.name) ?? [])
        let count = node.accessibilityElementCount()
        let inside = count == NSNotFound ? [] : (0..<count).compactMap { node.accessibilityElement(at: $0) as? NSObject }
        let children = inside.isEmpty ? ((node as? UIView)?.subviews ?? []) : inside
        return [own] + children.flatMap { elements(in: $0) }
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
