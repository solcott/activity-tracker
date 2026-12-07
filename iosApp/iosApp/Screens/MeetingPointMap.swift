import MapKit
import SwiftUI

/// A club event's meeting point on a still MapKit map, framed `span` metres around its marker (the event page's header, the event form's
/// pin). Outside a session, where maps load no tiles, it is a tinted panel with the place's pin, over the club's `cover` when given.
struct MeetingPointMap: View {
    private let point: GeoPoint
    private let span: Double
    private let height: CGFloat
    private let cover: String?
    @Environment(\.liveMaps) private var liveMaps

    init(at point: GeoPoint, span: Double, height: CGFloat, cover: String? = nil) {
        self.point = point
        self.span = span
        self.height = height
        self.cover = cover
    }

    var body: some View {
        Group {
            if liveMaps {
                let center = point.coordinate
                Map(initialPosition: .region(MKCoordinateRegion(center: center, latitudinalMeters: span, longitudinalMeters: span))) {
                    Marker(String(localized: .clubEventMeetHere), coordinate: center)
                }
                .allowsHitTesting(false)
                // A moved pin frames the map afresh: its position is only an initial one.
                .id("\(point.lat),\(point.lng)")
            } else {
                ZStack {
                    if let cover {
                        RemoteImage(cover) { Color(.secondarySystemFill) }
                    }
                    Color.accentColor.opacity(0.12)
                    Image(.place).font(.title).foregroundStyle(.tint)
                }
            }
        }
        .frame(height: height)
        .clipped()
        .accessibilityHidden(true)
    }
}
