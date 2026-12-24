import SwiftUI
import Testing

@testable import ActivityTracker

/// The enlarged segment map, the Trail page and Accept invite in each of their sample states against their references
/// (segments/segment-map-viewer, segments/path-page, feed/activity-invites, dev/ios-snapshot-tests). Snapshots run outside a session,
/// so every map draws its stand-in and loads no tiles (`\.liveMaps`).
@MainActor
@Suite(.enabled(if: Snapshots.comparesHere, Snapshots.skipped))
struct InteractiveMapsSnapshotTests {
    nonisolated private static let mapSamples = [
        "loading", "failed", "loaded", "refreshFailed", "credited", "agency", "attributionLicence",
    ]
    /// The Trail page (segments/path-page).
    nonisolated private static let pathSamples = [
        "loading", "failed", "loaded", "refreshFailed", "selected", "ride", "empty", "oneWay", "sections", "sectionsCollapsed", "trail",
        "trailExpanded", "trailVarying", "filters", "filtered", "noMatches", "profile", "profileSelected",
        "conditions", "officialClosed", "stewarded", "stewardDisagrees", "media", "mediaExpanded", "sectionMedia", "sectionMediaExpanded",
        "pavedRoad", "pavedLongName", "snowshoe", "snowshoeExpanded",
    ]
    nonisolated private static let inviteSamples = ["loading", "failed", "empty", "loaded", "overlapping", "accepting", "signInAgain"]
    /// An 11-inch iPad on its side: wide enough for the Trail page's list beside its map.
    private static let iPad = CGSize(width: 1_180, height: 820)
    private static let tall = CGSize(width: 393, height: 1_400)

    @Test(arguments: mapSamples)
    func segmentMap(sample: String) throws {
        let state = try #require(Samples.segmentMap[sample])
        assertAppSnapshot(of: NavigationStack { SegmentMapView(state: state) }, named: sample)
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

    @Test(arguments: inviteSamples)
    func acceptInvite(sample: String) throws {
        let state = try #require(Samples.acceptInvite[sample])
        assertAppSnapshot(
            of: NavigationStack { AcceptInviteView(state: state) }, size: Self.tall, named: sample)
    }
}
