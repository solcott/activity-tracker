import CoreLocation
import Foundation
import OrgJetbrainsKotlinxKotlinxIoBytestring
import SwiftUI

// Kotlin values as Swift takes them and back (dev/ios-swift-interop).

extension KotlinByteString {
    /// The bytes as Swift's `Data`, copied in bulk through kotlinx-io.
    nonisolated var data: Data { ExportedKotlinPackages.kotlinx.io.bytestring.toNSData(self) as Data }
}

extension Data {
    /// The bytes as Kotlin's `ByteString`, copied in bulk through kotlinx-io.
    nonisolated var kotlinByteString: KotlinByteString { ExportedKotlinPackages.kotlinx.io.bytestring.toByteString(self as NSData) }
}

extension GeoPoint {
    /// The point as MapKit takes it, for every native map (`RouteMapView`, `SegmentsMapView`, the zones and recording maps).
    var coordinate: CLLocationCoordinate2D { CLLocationCoordinate2D(latitude: lat, longitude: lng) }
}

extension MapLine {
    /// The line's points as MapKit takes them, in order.
    var coordinates: [CLLocationCoordinate2D] { points.elements(as: GeoPoint.self).map(\.coordinate) }
}

extension MapSegment {
    /// The segment's points as MapKit takes them, in order.
    var coordinates: [CLLocationCoordinate2D] { points.elements(as: GeoPoint.self).map(\.coordinate) }
}

extension ShapePoint {
    /// A point Kotlin placed on a stand-in tile (`RouteShape`, `SegmentsMap.sketch`), as a canvas takes it.
    var cgPoint: CGPoint { CGPoint(x: x, y: y) }
}

extension RoutePiece {
    /// The piece's points on its tile, in order.
    var cgPoints: [CGPoint] { points.elements(as: ShapePoint.self).map(\.cgPoint) }
}

extension AppPackage.SketchedSegment {
    /// The segment's points on its tile, in order.
    var cgPoints: [CGPoint] { points.elements(as: ShapePoint.self).map(\.cgPoint) }
}

extension Path {
    /// A line through `points` in order; empty with none.
    init(polyline points: [CGPoint]) {
        self.init()
        guard let first = points.first else { return }
        move(to: first)
        for point in points.dropFirst() { addLine(to: point) }
    }

    /// A route's `pieces`, each a line of its own; empty with none.
    init(pieces: [RoutePiece]) {
        self.init()
        for piece in pieces { addPath(Path(polyline: piece.cgPoints)) }
    }
}

extension KotlinActivityType {
    /// What tells one type from another in a list.
    var key: String { "\(sport)/\(subSport ?? "")" }
}

/// A calendar day as a contract holds it (`LocalDate`) and as a SwiftUI date picker takes it (a `Date`), the same day either way in any
/// time zone (dev/ios-swift-interop). A day becomes the start of that day in `calendar`'s zone; a `Date` becomes the day it falls on there.
struct CalendarDay: Equatable {
    let year: Int
    let month: Int
    let day: Int

    init(year: Int, month: Int, day: Int) {
        self.year = year
        self.month = month
        self.day = day
    }

    init(_ date: KotlinLocalDate) {
        // The month is kotlinx-datetime's `Month`, whose raw value is its ordinal.
        self.init(year: Int(date.year), month: Int(date.month.rawValue) + 1, day: Int(date.day))
    }

    /// The day `date` falls on in `calendar`.
    init(_ date: Date, in calendar: Calendar) {
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        self.init(year: parts.year ?? 1970, month: parts.month ?? 1, day: parts.day ?? 1)
    }

    /// The start of the day in `calendar`, which is what a date picker shows as this day.
    func date(in calendar: Calendar) -> Date {
        calendar.date(from: DateComponents(year: year, month: month, day: day)) ?? Date(timeIntervalSince1970: 0)
    }

    var localDate: KotlinLocalDate {
        KotlinLocalDate(year: Int32(year), month: Int32(month), day: Int32(day))
    }
}

extension Binding where Value == Date {
    /// A date picker's selection over a Kotlin day: `day` shown as its start in `calendar` (`otherwise` while there is none), and a pick
    /// handed to `pick` as the day it falls on.
    static func day(
        _ day: KotlinLocalDate?, otherwise: Date = .distantPast, in calendar: Calendar, pick: @escaping (KotlinLocalDate) -> Void
    ) -> Binding<Date> {
        Binding(
            get: { day.map { CalendarDay($0).date(in: calendar) } ?? otherwise },
            set: { pick(CalendarDay($0, in: calendar).localDate) })
    }
}

extension ClosedRange where Bound == Date {
    /// The days a date picker offers: from the start of `first` (a Kotlin day) in `calendar`, through `last` (the shown clock's now, for
    /// no day after today); open at an end given none.
    static func days(from first: KotlinLocalDate? = nil, through last: Date? = nil, in calendar: Calendar) -> ClosedRange<Date> {
        (first.map { CalendarDay($0).date(in: calendar) } ?? .distantPast)...(last ?? .distantFuture)
    }

    /// The days a date picker offers from `now`'s day in `calendar` on: today and later.
    static func days(fromDayOf now: Date, in calendar: Calendar) -> ClosedRange<Date> {
        days(from: CalendarDay(now, in: calendar).localDate, in: calendar)
    }
}
