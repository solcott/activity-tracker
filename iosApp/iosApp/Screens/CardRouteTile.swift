import SwiftUI

/// An activity card's route as its mosaic's large tile (`MediaMosaicView`): the route on a map image in a signed-in session
/// (`\.liveMaps`), and elsewhere, as previews and snapshots draw it, the line preview Kotlin places on the tile (`RouteShape`).
struct CardRouteTile: View {
    let content: ActivityCardContent

    @Environment(\.liveMaps) private var liveMaps

    var body: some View {
        if liveMaps, let map = content.routeMap {
            RouteMapImage(map: map)
        } else {
            RouteSketch { size in content.routeShape(width: size.width, height: size.height, pad: 12) }
        }
    }
}
