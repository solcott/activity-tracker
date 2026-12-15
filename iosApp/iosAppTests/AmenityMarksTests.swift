import MapKit
import Testing
import UIKit

@testable import ActivityTracker

/// Which amenity discs a MapKit map draws and takes a tap on (places/amenities), and that every kind's glyph is a symbol the system has or a drawable the app has.
@MainActor
struct AmenityMarksTests {
    private let centre = CLLocationCoordinate2D(latitude: 40.0, longitude: -111.0)

    private func mark(_ index: Int, selected: Bool = false) -> AmenityMark {
        AmenityMark(
            id: "a\(index)", glyph: .DrinkingWater, point: GeoPoint(lat: 40.0 + Double(index) * 0.0001, lng: -111.0),
            selected: selected, numeral: nil, whitewaterClass: nil)
    }

    @Test func everyKindsGlyphIsASymbolTheSystemHas() {
        let symbols = AmenityGlyph.allCases.compactMap(\.sfSymbol)
        #expect(!symbols.isEmpty)
        let missing = symbols.filter { UIImage(systemName: $0) == nil }
        #expect(missing.isEmpty, "No SF Symbol named \(missing)")
    }

    @Test func everyGlyphWithoutASymbolIsADrawableTheAppHas() {
        let drawables = AmenityGlyph.allCases.filter { $0.sfSymbol == nil }.map { $0.nativeDrawable }
        #expect(!drawables.isEmpty)
        let missing = drawables.filter { name in name.map { UIImage(named: "Drawable/\($0)") == nil } ?? true }
        #expect(missing.isEmpty, "No drawable for \(missing)")
    }

    @Test func zoomedOutDrawsOnlyTheSelected() {
        let marks = [mark(1), mark(2, selected: true), mark(3)]
        #expect(AmenityMarks.drawn(marks, span: 0.2, centre: centre).map(\.id) == ["a2"])
    }

    @Test func streetLevelDrawsEvery() {
        let marks = [mark(1), mark(2), mark(3)]
        #expect(AmenityMarks.drawn(marks, span: 0.01, centre: centre).count == 3)
    }

    @Test func manyDrawTheNearestAndTheSelected() {
        let far = mark(500, selected: true)
        let marks = (0..<100).map { mark($0) } + [far]
        let drawn = AmenityMarks.drawn(marks, span: 0.01, centre: centre)
        #expect(drawn.count == Int(AmenityMark.Companion.shared.MAX_DRAWN))
        #expect(drawn.contains { $0.id == "a500" })
        #expect(drawn.contains { $0.id == "a0" })
        #expect(!drawn.contains { $0.id == "a99" })
    }

    @Test func aStandInDropsDiscsThatWouldOverlapAHigherOne() {
        let easy = AmenityMark(
            id: "ii", glyph: .Rapid, point: GeoPoint(lat: 40.0, lng: -111.0), selected: false, numeral: "II", whitewaterClass: 2)
        let hard = AmenityMark(
            id: "iv", glyph: .Rapid, point: GeoPoint(lat: 40.0, lng: -111.0), selected: false, numeral: "IV", whitewaterClass: 4)
        let apart = mark(3)
        let place: (AmenityMark) -> CGPoint? = { CGPoint(x: 100, y: ($0.point.lat - 40.0) * 100_000) }
        #expect(AmenityMarks.uncrowded([easy, hard, apart], place: place).map(\.mark.id) == ["a3", "iv"])
        let chosen = mark(4, selected: true)
        #expect(AmenityMarks.uncrowded([chosen, apart], place: place).map(\.mark.id) == ["a4"])
    }

    @Test func aTapTakesTheNearestDiscWithinReach() {
        let marks = [mark(1), mark(2)]
        let place: (CLLocationCoordinate2D) -> CGPoint? = { CGPoint(x: 100, y: ($0.latitude - 40.0) * 100_000) }
        #expect(AmenityMarks.hit(marks, at: CGPoint(x: 104, y: 18), place: place)?.id == "a2")
        #expect(AmenityMarks.hit(marks, at: CGPoint(x: 160, y: 10), place: place) == nil)
    }
}
