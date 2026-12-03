import SwiftUI

/// A club page's header (clubs/club-page, design D9), as the shared `ClubHeaderMosaic` lays it out: the activity page's mosaic with the
/// club's cover photo as the large tile, two thirds wide, and its home area's map beside it; either alone fills the width. The map is
/// static, marks no start or end, and outlines the area dashed in ink, never violet (DESIGN.md: violet is for doing). Decorative: the club's name is always shown under it. What it holds is Kotlin's (`ClubMosaic`).
struct ClubHeaderMosaic: View {
    let mosaic: ClubMosaic
    var height: CGFloat = ClubHeaderMosaic.height

    /// A club header's mosaic height, the shared `CLUB_MOSAIC_HEIGHT`.
    static let height: CGFloat = 180

    var body: some View {
        GeometryReader { geometry in
            let gap = MediaMosaicLayout.gap
            let coverWidth = mosaic.both ? (geometry.size.width - gap) * 2 / 3 : geometry.size.width
            let mapWidth = mosaic.both ? geometry.size.width - coverWidth - gap : geometry.size.width
            HStack(spacing: gap) {
                if let cover = mosaic.cover {
                    RemoteImage(cover) { Color(.secondarySystemFill) }
                        .frame(width: coverWidth, height: geometry.size.height)
                        .clipShape(MediaMosaicLayout.tile())
                }
                if let map = mosaic.map {
                    RouteMapView(map: map, height: geometry.size.height, area: true)
                        .frame(width: mapWidth)
                        .clipShape(MediaMosaicLayout.tile())
                }
            }
        }
        .frame(height: height)
        .accessibilityHidden(true)
    }
}
