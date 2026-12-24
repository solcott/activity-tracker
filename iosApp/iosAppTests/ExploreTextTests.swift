import MapKit
import SwiftUI
import Testing

@testable import ActivityTracker

/// What Explore lists, says and sends, and how its map places and frames things under what floats over it (places/explore,
/// dev/shared-display-text).
@MainActor
struct ExploreTextTests {
    private let size = CGSize(width: 390, height: 800)

    private func read(_ text: (any AppText)?) -> String? { text.map(AppStrings.string) }

    @Test func itListsEveryKindOfPlaceNearestFirst() throws {
        let state = try #require(Samples.explore["loaded"])
        #expect(state.browse.listShows() == .Area)
        #expect(state.areaPlaces.count == 8)
        #expect(read(state.heading) == "In this area · 8")
        #expect(state.areaPlaces.prefix(2).map { read(ExploreTexts.shared.name(place: $0.place)) } == ["Ridge Trail", "General Butler"])
        #expect(ExploreTexts.shared.mark(place: state.areaPlaces[1].place) is BrowseMark.Site)
        #expect(read(ExploreTexts.shared.line(place: state.areaPlaces[7].place, units: .Metric))?.contains("2 segments") == true)
    }

    @Test func eachKindHasACapsuleAndOnlyTrailsHaveFilters() throws {
        let state = try #require(Samples.explore["loaded"])
        #expect(
            state.kindChips.map { read($0.label) }
                == ["All", "Trails & roads", "Dive sites", "Crags", "Summits", "Water", "Venues"])
        #expect(state.kindChips.map { state.isChosen(chip: $0) } == [true, false, false, false, false, false, false])
        #expect(state.kindChips[1].event is ExploreEvent.KindChanged)
        #expect(state.filterMenus.isEmpty)
        let trails = try #require(Samples.explore["trails"])
        #expect(trails.filterMenus.map { read($0.label) }.first == "Sport")
        #expect(trails.filterMenus.allSatisfy { !$0.shownChoices.isEmpty })
    }

    @Test func aRowTapChoosesAndSaysWhatItDoes() throws {
        let state = try #require(Samples.explore["selectedTrail"])
        let anns = state.areaPlaces[7].place
        #expect(state.isSelected(place: anns))
        #expect(state.browse.segmentsMap.drawn.elements(as: MapSegment.self).last?.role == .Selected)
        #expect(state.tapRowEvent(place: anns) is ExploreEvent.TapRow)
        #expect(state.openSelectedEvent is ExploreEvent.Open)
        #expect(read(MapBrowseTexts.shared.rowAction(selected: false, touch: true)) == "Show on map")
        #expect(read(MapBrowseTexts.shared.rowAction(selected: true, touch: true)) == "Open")
    }

    @Test func aNameThatMatchesNothingSaysSoAndOffersEverywhere() throws {
        let state = try #require(Samples.explore["nothingHere"])
        #expect(state.browse.offersScope && state.browse.offersSearchEverywhere)
        #expect(read(ExploreTexts.shared.noResults(state: state))?.contains("hog") == true)
    }

    /// A place asked for lands in the middle of what the sheet leaves open, and the area reported back is that part's.
    @Test func thePartLeftOpenIsWhatIsFramedAndListed() {
        let edges = MapEdges(top: 150, bottom: 400)
        let request = MapCameraRequest(id: 1, lat: 44.4759, lng: -73.2121, zoom: 12, bounds: nil)
        let rect = MapCamera.rect(request, size: size, top: edges.top, bottom: edges.bottom)
        let place = GeoPoint(lat: 44.4759, lng: -73.2121)
        let at = rect.place(place, size: size)
        #expect(abs((at?.x ?? 0) - 195) < 0.5)
        #expect(abs((at?.y ?? 0) - 275) < 0.5)
        let viewport = MapCamera.frame(rect, size: size).viewport(width: 390, height: 800, insets: edges.insets(.leftToRight))
        #expect(abs(viewport.centerLat - 444_759_000) < 200)
        #expect(abs(viewport.centerLng + 732_121_000) < 200)
        // The box is the open 250 points of 800, not the page.
        let page = MapCamera.frame(rect, size: size).viewport(width: 390, height: 800, insets: MapEdges().insets(.leftToRight))
        #expect(abs(Double(viewport.maxLat - viewport.minLat) / Double(page.maxLat - page.minLat) - 250.0 / 800) < 0.01)
    }

    @Test func thePanelIsOnTheLeadingSide() {
        let panel = MapEdges(leading: 416)
        #expect(panel.left(.leftToRight) == 416 && panel.right(.leftToRight) == 0)
        #expect(panel.left(.rightToLeft) == 0 && panel.right(.rightToLeft) == 416)
    }

    /// Marks that would overlap give way to the nearer one, and never the chosen one's; a tap takes the nearest within a finger's reach.
    @Test func crowdedMarksGiveWayButNotTheChosen() throws {
        let marks = try #require(Samples.explore["loaded"]).browse.shownPlaceMarks
        #expect(marks.count == 5)
        let spots: [String: CGPoint] = [marks[0].uri: CGPoint(x: 100, y: 100), marks[1].uri: CGPoint(x: 110, y: 100)]
        let place = { (point: GeoPoint) in marks.first { $0.point.lat == point.lat }.flatMap { spots[$0.uri] } }
        #expect(PlaceMapMarks.uncrowded(marks, chosen: nil, place: place).map(\.mark.uri) == [marks[0].uri])
        let drawn = PlaceMapMarks.uncrowded(marks, chosen: marks[1].uri, place: place)
        #expect(drawn.map(\.mark.uri) == [marks[1].uri])
        #expect(PlaceMapMarks.hit(drawn, at: CGPoint(x: 125, y: 100))?.uri == marks[1].uri)
        #expect(PlaceMapMarks.hit(drawn, at: CGPoint(x: 160, y: 100)) == nil)
    }

    @Test(arguments: [LayoutDirection.leftToRight, .rightToLeft])
    func theOpenPartAndTheWholeMapTurnIntoEachOther(direction: LayoutDirection) {
        let whole = MKMapRect(x: 1_000, y: 2_000, width: 3_900, height: 8_000)
        let edges = MapEdges(top: 100, bottom: 300, leading: 60, trailing: 30)
        let open = whole.open(edges, size: size, direction)
        #expect(open.minX == (direction == .leftToRight ? 1_600 : 1_300))
        #expect(open.minY == 3_000)
        #expect(open.width == 3_000)
        #expect(open.height == 4_000)
        let back = open.whole(edges, size: size, direction)
        #expect(abs(back.minX - whole.minX) < 0.001 && abs(back.minY - whole.minY) < 0.001)
        #expect(abs(back.width - whole.width) < 0.001 && abs(back.height - whole.height) < 0.001)
    }

    @Test func aMapThatWasMovedIsNoLongerWhereItWasSent() {
        let sent = MKMapRect(x: 1_000, y: 2_000, width: 400, height: 800)
        #expect(sent.offsetBy(dx: 1, dy: -2).isAbout(sent))
        #expect(!sent.offsetBy(dx: 0, dy: 60).isAbout(sent))
        #expect(!MKMapRect(x: 1_100, y: 2_200, width: 200, height: 400).isAbout(sent))
    }

    @Test func aTurnKeepsTheMapsMiddleAndZoom() {
        let upright = MKMapRect(x: 1_000, y: 2_000, width: 400, height: 800)
        let turned = upright.resized(from: CGSize(width: 100, height: 200), to: CGSize(width: 200, height: 100))
        #expect(turned.isAbout(MKMapRect(x: 800, y: 2_200, width: 800, height: 400)))
        #expect(upright.resized(from: .zero, to: CGSize(width: 200, height: 100)).isAbout(upright), "not laid out yet")
    }

    @Test func aSheetOverTheWholeMapStillLeavesMapKitAPartToFrame() {
        let edges = MapEdges(top: 160, bottom: 760, leading: 0).within(size)
        #expect(edges == MapEdges(top: 160, bottom: size.height - 160 - MapEdges.leastOpen, leading: 0))
        #expect(MapEdges(top: 160, bottom: 300, leading: 0).within(size) == MapEdges(top: 160, bottom: 300, leading: 0))
    }
}
