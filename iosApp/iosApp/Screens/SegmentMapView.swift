import SwiftUI

/// A segment's enlarged map (segments/segment-map-viewer), drawn from the states `SegmentMapPresenter` publishes: the segment's line on the
/// native route map, panned and zoomed north-up with Recenter, titled with the segment's name, over a card of its first three figures and
/// then its data credit, so nothing lies over the line. What the figures and credit say is Kotlin's (`SegmentPageTexts`,
/// `SegmentCreditTexts`), shared with the Compose page and the segment page. Its amenities (places/amenities) are discs from street level:
/// a tap on one shows its row, lines and Directions in the card in place of the figures, until the map is tapped elsewhere.
struct SegmentMapView: View {
    let state: SegmentMapState
    @Environment(\.stats) private var stats
    @Environment(\.openURL) private var openURL

    var body: some View {
        ContentStateView(state.content, as: SegmentMapContent.self, errorKind: .LoadSegment, retry: retry) { content in
            loaded(content)
        }
        .pageTitle(Text(verbatim: (state.content.data as? SegmentMapContent)?.name ?? ""))
    }

    private func loaded(_ content: SegmentMapContent) -> some View {
        let figures = state.figures(units: stats.units)
        return VStack(spacing: 0) {
            ZStack(alignment: .top) {
                if let map = content.routeMap {
                    RouteMapView(
                        map: map, height: nil, interactive: true, amenities: state.amenities.map(MapAmenities.init), tapClosesAmenity: true)
                }
                RefreshStatusView(state: state.content, errorKind: .LoadSegment, retry: retry).padding(SegmentMapLayout.margin)
            }
            if let amenity = state.pinnedAmenity {
                EnlargedMapCard {
                    AmenityRowLabel(row: amenity)
                    AmenityRowDetails(row: amenity, wide: true) {
                        if let url = URL(string: amenity.directionsUrl) { openURL(url) }
                    }
                }
            } else if !figures.isEmpty || content.credit != nil {
                EnlargedMapCard {
                    if !figures.isEmpty {
                        FigureRow(figures, columns: EnlargedMapCard<EmptyView>.columns, font: .headline)
                    }
                    if let credit = content.credit {
                        VStack(alignment: .leading, spacing: 2) { CreditLines(credit: credit, compact: true) }
                    }
                }
            }
        }
    }

    private func retry() {
        state.eventSink(SegmentMapEvent.Retry.shared)
    }
}

/// The card under an enlarged map (DESIGN.md "Map browse"): its figures in thirds as `StatBlock`s, then anything after them (a segment's
/// credit), on the grouped background's raised card.
struct EnlargedMapCard<Content: View>: View {
    @ViewBuilder let content: Content

    var body: some View {
        AppCard { VStack(alignment: .leading, spacing: 12) { content } }
            .padding(16)
            // The grouped ground under the map, so the card reads as one.
            .background(Color(uiColor: .systemGroupedBackground))
    }

    /// The figures' thirds, kept even when a segment lacks one.
    static var columns: Int { 3 }
}

/// How far from the map's edges the enlarged map keeps its refresh status.
enum SegmentMapLayout {
    static let margin: CGFloat = 8
}

#if DEBUG
    #Preview("Enlarged segment map") {
        SamplePages(Samples.segmentMap) { state in NavigationStack { SegmentMapView(state: state) } }
    }
#endif
