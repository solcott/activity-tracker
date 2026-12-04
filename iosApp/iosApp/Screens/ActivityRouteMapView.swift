import SwiftUI

/// An activity's enlarged route map (feed/route-map-viewer), drawn from the states `RouteMapPresenter` publishes: the route on the native
/// map under the system's bar, panned and zoomed north up with Recenter, as the detail page's map draws it, over a card of its feed card's
/// three figures, titled with the activity's title or type (`RouteMapTexts`, which the Compose page asks too). Named so because `RouteMapView` is the map itself.
struct ActivityRouteMapView: View {
    let state: RouteMapState
    @Environment(\.stats) private var stats

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadActivity, retry: retry) {
            let figures = state.figures(units: stats.units)
            VStack(spacing: 0) {
                ZStack(alignment: .top) {
                    if let content = state.content.data as? RouteMapContent, let map = RouteMapTexts.shared.routeMap(content: content) {
                        RouteMapView(map: map, height: nil, interactive: true)
                    }
                    RefreshStatusView(state: state.content, errorKind: .LoadActivity, retry: retry).padding(8)
                }
                // The feed card's three figures under the map; none when the viewer may see none of them.
                if !figures.isEmpty {
                    EnlargedMapCard {
                        EqualColumns(columns: EnlargedMapCard<EmptyView>.columns, spacing: 12) {
                            ForEach(Array(figures.enumerated()), id: \.offset) { _, figure in
                                StatBlock(value: Text(figure.value), label: Text(figure.label), alignment: .leading, font: .headline)
                            }
                        }
                    }
                }
            }
        }
        .pageTitle(Text(RouteMapTexts.shared.title(content: state.content.data as? RouteMapContent)))
    }

    private func retry() {
        state.eventSink(RouteMapEvent.Retry.shared)
    }
}

#if DEBUG
    #Preview("Enlarged route map") {
        SamplePages(Samples.routeMap) { state in NavigationStack { ActivityRouteMapView(state: state) } }
    }
#endif
