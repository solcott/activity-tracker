import MapKit
import Testing

@testable import ActivityTracker

/// What the interactive maps say and how the browse map converts MapKit's geometry to Kotlin's (segments/segment-browse,
/// segments/segment-map-viewer, dev/shared-display-text).
@MainActor
struct InteractiveMapsTextTests {
    @Test func aRegionIsReportedAsItsBoxAndCentre() {
        let region = MKCoordinateRegion(
            center: CLLocationCoordinate2D(latitude: 44.475, longitude: -73.21),
            span: MKCoordinateSpan(latitudeDelta: 0.01, longitudeDelta: 0.02))
        let viewport = SegmentsMapGeometry.viewport(region)
        #expect(viewport.minLat == 444_700_000)
        #expect(viewport.maxLat == 444_800_000)
        #expect(viewport.minLng == -732_200_000)
        #expect(viewport.maxLng == -732_000_000)
        #expect(viewport.centerLat == 444_750_000)
    }

    @Test func aTapsReachIsTheGroundDistanceToAFingersWidth() {
        let a = CLLocationCoordinate2D(latitude: 44.475, longitude: -73.21)
        let b = CLLocationCoordinate2D(latitude: 44.475 + 0.0001, longitude: -73.21)
        #expect(abs(SegmentsMapGeometry.meters(from: a, to: b) - 11.1) < 0.2)
    }

    @Test func browseListsTheSamplesRowsWithTheirDetails() throws {
        let state = try #require(Samples.segmentBrowse["loaded"])
        #expect(state.browse.listShows(mapSupported: true) == .Area)
        // Two segments on no path, the road Pine St, a third segment, then the trail Ann's (segments/segment-paths).
        #expect(state.areaRows.count == 5)
        let details = AppStrings.string(SegmentBrowseTexts.shared.details(run: state.areaRows[0], units: .Metric))
        #expect(details.hasSuffix("away"))
        #expect(details.contains(" · "))
        let anns = AppStrings.string(SegmentBrowseTexts.shared.details(run: state.areaRows[4], units: .Metric))
        #expect(anns.hasPrefix("Trail · "))
        #expect(anns.contains("2 segments"))
        #expect(state.areaRows[2].row is BrowseRow.Path)
    }

    @Test func aTapOnTheMapSelectsThroughKotlin() throws {
        let state = try #require(Samples.segmentBrowse["selected"])
        #expect(state.browse.segmentsMap.drawn.elements(as: MapSegment.self).last?.role == .Selected)
        #expect(state.isSelected(row: state.areaRows[1].row))
    }

    @Test func theTrailPageListsItsGroupsAndSharesTheSelection() throws {
        let state = try #require(Samples.path["selected"])
        #expect(state.groups.count == 2)
        #expect(state.isSelected(group: state.groups[1]))
        #expect(state.tapRowEvent(group: state.groups[1]) is PathEvent.TapRow)
        #expect(state.segmentsMap.drawn.elements(as: MapSegment.self).last?.role == .Selected)
        let path = try #require(state.path)
        #expect(AppStrings.string(PathTexts.shared.summary(path: path, units: .Metric)).hasPrefix("Trail · "))
    }

    @Test func aOneWayTrailSaysWhichSportGoesOneWay() throws {
        let state = try #require(Samples.path["oneWay"])
        let lines = state.groups.map { AppStrings.string(PathTexts.shared.details(group: $0, units: .Imperial)) }
        #expect(lines == ["1.26 mi · Run, Hike both ways · Ride uphill only"])
        #expect(AppStrings.string(PathTexts.shared.name(group: state.groups[0])) == "Clarks")
        let path = try #require(state.path)
        #expect(
            AppStrings.string(PathTexts.shared.summary(path: path, units: .Imperial)) == "Trail · 1.26 mi · Run, Hike · Ride uphill only")
    }

    @Test func aTrailsSectionsFoldTheirRowsAndOfferAllSections() throws {
        let state = try #require(Samples.path["sections"])
        #expect(state.items.count == 4)
        let section = try #require(state.items.first as? PathListItem.Section)
        #expect(AppStrings.string(PathTexts.shared.name(section: section)) == "Through the Trees Trail")
        #expect(
            AppStrings.string(PathTexts.shared.details(section: section, units: .Imperial))
                == "4.16 mi · Ride · Downhill only · 3 segments")
        #expect(state.isExpanded(section: section))
        #expect(state.offersAllSections && state.allSectionsExpanded)
        #expect(state.allSectionsEvent is PathEvent.SetAllSections)
        let collapsed = try #require(Samples.path["sectionsCollapsed"])
        #expect(!collapsed.isExpanded(section: try #require(collapsed.sections.first)))
        #expect(AppStrings.string(PathTexts.shared.allSections(allExpanded: collapsed.allSectionsExpanded)) == "Expand all")
    }

    @Test func siteBrowseListsTheSamplesSitesWithTheirDetails() throws {
        let state = try #require(Samples.diveSiteBrowse["loaded"])
        #expect(state.browse.listShows(mapSupported: true) == .Area)
        #expect(state.areaSites.count == 3)
        let details = AppStrings.string(DiveSiteBrowseTexts.shared.details(browsed: state.areaSites[0], units: .Metric))
        #expect(details.hasSuffix("away"))
        #expect(details.contains(" · "))
    }

    @Test func aTapOnTheSiteMapSelectsThroughKotlin() throws {
        let state = try #require(Samples.diveSiteBrowse["selected"])
        #expect(state.browse.segmentsMap.drawn.elements(as: MapSegment.self).last?.role == .Selected)
        #expect(state.isSelected(site: state.areaSites[1].site))
    }

    @Test func aRowTapSelectsAndSaysWhatItDoes() throws {
        let state = try #require(Samples.segmentBrowse["selected"])
        let hogback = state.areaRows[1].row
        #expect(state.tapRowEvent(row: hogback) is SegmentBrowseEvent.TapRow)
        #expect(AppStrings.string(MapBrowseTexts.shared.rowAction(selected: false, touch: true)) == "Show on map")
        #expect(AppStrings.string(MapBrowseTexts.shared.rowAction(selected: true, touch: true)) == "Open")
    }

    @Test func aBoxRequestIsFramedAtTheMapsSize() {
        let box = MapBounds(west: -73.22, south: 44.47, east: -73.20, north: 44.48)
        let request = MapCameraRequest.Companion.shared.fit(id: 1, bounds: box)
        let small = request.frame(width: 390, height: 300, bottom: 0)
        let large = request.frame(width: 1180, height: 820, bottom: 0)
        #expect(abs(small.latitude - 44.475) < 0.001)
        #expect(large.zoom > small.zoom)
    }

    @Test func anOsmCreditLinksAndNamesItsLicence() throws {
        let state = try #require(Samples.segmentMap["credited"])
        let content = try #require(state.content.data as? SegmentMapContent)
        let credit = try #require(content.credit)
        let lines = SegmentCreditTexts.shared.lines(credit: credit)
        #expect(lines.first?.url == PlaceTexts.shared.OSM_COPYRIGHT_URL)
        #expect(lines.map { AppStrings.string($0.text) } == ["© OpenStreetMap contributors", "Data licence: ODbL-1.0"])
        #expect(content.routeMap != nil)
    }

    @Test func acceptingHoldsTheFormAndSaysSo() throws {
        let state = try #require(Samples.acceptInvite["accepting"])
        #expect(state.busy)
        #expect(AppStrings.string(AcceptInviteTexts.shared.accept(accepting: state.accepting)) == "Joining…")
        #expect(AppStrings.string(AcceptInviteTexts.shared.accept(accepting: false)) == "Join")
        #expect(AppStrings.string(AcceptInviteTexts.shared.introLine).hasPrefix("Joining adds your own copy"))
        #expect(AppStrings.string(AcceptInviteTexts.shared.introMore).contains("none of their heart rate"))
        #expect(state.figures(units: .Metric).map { AppStrings.string($0.label) }.contains("Time"))
        #expect(state.routeMap != nil)
        #expect(try #require(Samples.acceptInvite["signInAgain"]).offersSignInAgain)
    }
}
