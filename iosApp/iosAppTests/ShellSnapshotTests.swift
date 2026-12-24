import SwiftUI
import Testing

@testable import ActivityTracker

/// The signed-in shell's pieces against their references (ui/ios-native-shell, ui/app-shell, dev/ios-snapshot-tests): the tab bar's
/// accessory pills, the iPhone tab bar with Search apart and You as the photo, the iPad sidebar with Add activity and Your clubs, and
/// Settings beside the sidebar at an iPad's two widths. The references' OS (26.0) is below the accessory's 26.1, so the pills are drawn
/// on their own and the tab bar as 26.0 shows it.
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct ShellSnapshotTests {
    private let pill = CGSize(width: 393, height: 88)
    /// A 13-inch iPad in landscape, and an 11-inch upright.
    private let large = CGSize(width: 1_376, height: 1_032)
    private let small = CGSize(width: 834, height: 1_194)

    @Test(arguments: ["full", "folded", "oneRun", "bestDay"])
    func weekPill(sample: String) {
        assertAppSnapshot(of: DesignGallery.weekPill(sample), size: pill, named: "weekPill-\(sample)")
    }

    @Test(arguments: DesignGallery.recordingPillNames)
    func recordingPill(sample: String) {
        assertAppSnapshot(of: DesignGallery.recordingPill(sample), size: pill, named: "recordingPill-\(sample)")
    }

    /// By name: a Kotlin enum isn't `Sendable`, which a test's arguments must be.
    @Test(arguments: ["Feed", "Clubs", "You"])
    func phoneTabBar(chosen: String) {
        let tab: TopLevelDestination =
            switch chosen {
            case "Clubs": .Clubs
            case "You": .You
            default: .Feed
            }
        assertAppSnapshot(of: DesignGallery.shellTabs(chosen: tab, sidebar: false), named: "phoneTabs-\(chosen)")
    }

    /// You's badge while the Inbox holds something (ui/app-shell): a count, and one past what's counted.
    @Test(arguments: [3, 100])
    func phoneTabBarWithTheInboxsBadge(new: Int32) {
        assertAppSnapshot(
            of: DesignGallery.shellTabs(sidebar: false, inbox: DesignGallery.inbox(new: new, more: new == 100)),
            named: "phoneTabs-inbox\(new)")
    }

    @Test func sidebarWithTheInboxsBadge() {
        assertAppSnapshot(
            of: DesignGallery.shellTabs(sidebar: true, clubs: [], inbox: DesignGallery.inbox(new: 3)), size: large,
            named: "sidebar-inbox", pad: true)
    }

    /// The iPad sidebar, drawn on the iPhone simulator with the pad idiom and regular size classes (`pad: true`). Its dark image
    /// shows the sidebar as an overlay (no Your clubs header) wherever dark is drawn: an artifact of faking the idiom on a phone,
    /// which the light image, drawn first, doesn't have. With the clubs, and beside Settings on a large iPad, the overlay also
    /// starts dimming the page beside it, and the image caught that a step in, further on in a slow process; those two are drawn
    /// with animations off (`animated: false`), which leaves the page undimmed as the other two and the light images have it.
    @Test func sidebarWithBadges() {
        assertAppSnapshot(of: DesignGallery.shellTabs(sidebar: true), size: large, named: "sidebar-clubs", pad: true, animated: false)
    }

    @Test func sidebarWithNoClubs() {
        assertAppSnapshot(of: DesignGallery.shellTabs(sidebar: true, clubs: []), size: large, named: "sidebar-noClubs", pad: true)
    }

    @Test func settingsBesideTheSidebarOnALargeIPad() {
        assertAppSnapshot(
            of: DesignGallery.settingsBesideSidebar(), size: large, named: "settings-13inchLandscape", pad: true, animated: false)
    }

    @Test func settingsBesideTheSidebarOnASmallIPad() {
        assertAppSnapshot(of: DesignGallery.settingsBesideSidebar(), size: small, named: "settings-11inchPortrait", pad: true)
    }
}
