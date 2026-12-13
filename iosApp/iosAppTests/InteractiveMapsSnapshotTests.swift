import SwiftUI
import Testing

@testable import ActivityTracker

/// The enlarged segment map, segment and dive site browse, the Trail page and Accept invite in each of their sample states against their references
/// (segments/segment-map-viewer, segments/segment-browse, segments/path-page, sites/site-browse, feed/activity-invites, dev/ios-snapshot-tests). Snapshots run outside a session,
/// so every map draws its stand-in and loads no tiles (`\.liveMaps`).
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct InteractiveMapsSnapshotTests {
    nonisolated private static let mapSamples = [
        "loading", "failed", "loaded", "refreshFailed", "credited", "agency", "attributionLicence",
    ]
    nonisolated private static let browseSamples = [
        "loading", "failed", "loaded", "refreshFailed", "selected", "tooWide", "nameResults", "nothingHere", "nowhere", "locating",
    ]
    /// Segment browse also lists a segment group's segments as one row (segments/segment-groups); dive sites have no segment groups.
    nonisolated private static let segmentBrowseSamples =
        browseSamples + [
            "groupResults", "skiAndSnowboard", "winterValley", "snowmobile",
        ]
    /// The Trail page (segments/path-page).
    nonisolated private static let pathSamples = [
        "loading", "failed", "loaded", "refreshFailed", "selected", "ride", "empty", "oneWay", "sections", "sectionsCollapsed", "trail",
        "trailExpanded", "trailVarying", "filters", "filtered", "noMatches", "profile", "profileSelected",
        "conditions", "officialClosed", "stewarded", "stewardDisagrees", "media", "mediaExpanded", "sectionMedia", "sectionMediaExpanded",
        "pavedRoad", "pavedLongName", "snowshoe", "snowshoeExpanded",
    ]
    nonisolated private static let inviteSamples = ["loading", "failed", "empty", "loaded", "overlapping", "accepting", "signInAgain"]
    /// An 11-inch iPad on its side: wide enough for browse's list beside its map.
    private static let iPad = CGSize(width: 1_180, height: 820)
    private static let tall = CGSize(width: 393, height: 1_400)

    @Test(arguments: mapSamples)
    func segmentMap(sample: String) throws {
        let state = try #require(Samples.segmentMap[sample])
        assertAppSnapshot(of: NavigationStack { SegmentMapView(state: state) }, named: sample)
    }

    @Test(arguments: segmentBrowseSamples)
    func segmentBrowse(sample: String) throws {
        let state = try #require(Samples.segmentBrowse[sample])
        assertAppSnapshot(of: browse(state), named: sample)
    }

    @Test(arguments: pathSamples)
    func path(sample: String) throws {
        let state = try #require(Samples.path[sample])
        assertAppSnapshot(of: NavigationStack { PathPage(state: state) }, named: sample)
    }

    @Test func pathOnAnIPad() throws {
        let state = try #require(Samples.path["selected"])
        assertAppSnapshot(
            of: NavigationStack { PathPage(state: state) }, size: Self.iPad, named: "selected")
    }

    @Test func segmentBrowseOnAnIPad() throws {
        let state = try #require(Samples.segmentBrowse["selected"])
        assertAppSnapshot(of: browse(state), size: Self.iPad, named: "selected")
    }

    @Test(arguments: browseSamples)
    func diveSiteBrowse(sample: String) throws {
        let state = try #require(Samples.diveSiteBrowse[sample])
        assertAppSnapshot(of: sitesBrowse(state), named: sample)
    }

    /// A cave and a cavern, their rings holding the line arrow (sites/cave-dive-sites).
    @Test func diveSiteBrowseCaves() throws {
        let state = try #require(Samples.diveSiteBrowse["caves"])
        assertAppSnapshot(of: sitesBrowse(state), named: "caves")
    }

    @Test func diveSiteBrowseOnAnIPad() throws {
        let state = try #require(Samples.diveSiteBrowse["selected"])
        assertAppSnapshot(of: sitesBrowse(state), size: Self.iPad, named: "selected")
    }

    @Test(arguments: inviteSamples)
    func acceptInvite(sample: String) throws {
        let state = try #require(Samples.acceptInvite[sample])
        assertAppSnapshot(
            of: NavigationStack { AcceptInviteView(state: state) }, size: Self.tall, named: sample)
    }

    /// In a stack with an inline title, as the Search tab holds it under its bar.
    private func browse(_ state: SegmentBrowseState) -> some View {
        NavigationStack {
            SegmentBrowseView(state: state, memory: SegmentsMapMemory()).navigationBarTitleDisplayMode(.inline)
        }
    }

    /// Dive site browse, held the same way (sites/site-browse).
    private func sitesBrowse(_ state: SiteBrowseState) -> some View {
        NavigationStack {
            SiteBrowseView(state: state, memory: SegmentsMapMemory()).navigationBarTitleDisplayMode(.inline)
        }
    }
}
