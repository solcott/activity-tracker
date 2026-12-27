import SwiftUI

/// An activity's route and photos as one mosaic (feed/activity-page-layout), as the shared `MediaMosaicUi` lays them out: the large tile
/// (the route's map, or the first photo without a route) two thirds wide, and the photos Kotlin's `MediaMosaic` picks stacked beside it,
/// the last saying how many more there are over a dark scrim. One tile alone fills the width. A photo under a media label is blurred and
/// offered to Show until the viewer reveals the activity's photos, a tap then revealing rather than opening it; the owner's taken-down
/// activity shows placeholders. Whether each applies is Kotlin's (`ActivityCardContent`).
struct MediaMosaicView<MapTile: View>: View {
    let mosaic: MediaMosaic
    let content: ActivityCardContent
    let revealed: Bool
    let reveal: () -> Void
    let open: (Int32) -> Void
    var height: CGFloat = MediaMosaicLayout.height
    /// The tiles' corner and the gap between them: rounded and apart on a page, square and 4 apart where the mosaic heads a card, whose
    /// own corners clip it (feed/feed-cards).
    var corner: CGFloat = MediaMosaicLayout.corner
    var gap: CGFloat = MediaMosaicLayout.gap
    /// The effort picture `mosaic.effort` gives the last tile to, and what tapping it opens, if anything (feed/effort-pictures).
    var effort: EffortPicture?
    var openEffort: (() -> Void)?
    /// The route, drawn at the size the mosaic gives it; used only when `mosaic.map` is set.
    @ViewBuilder let map: () -> MapTile

    var body: some View {
        let photos = content.media.elements(as: MediaPhoto.self)
        let beside = Int(mosaic.beside)
        let firstBeside = mosaic.map ? 0 : 1
        GeometryReader { geometry in
            let largeWidth = beside > 0 ? (geometry.size.width - gap) * 2 / 3 : geometry.size.width
            let sideWidth = geometry.size.width - largeWidth - gap
            let sideHeight = beside > 0 ? (geometry.size.height - gap * CGFloat(beside - 1)) / CGFloat(beside) : 0
            HStack(spacing: gap) {
                if mosaic.map {
                    map().frame(width: largeWidth, height: geometry.size.height)
                        .clipShape(MediaMosaicLayout.tile(corner: corner))
                } else if let first = photos.first {
                    tile(first, index: 0, size: CGSize(width: largeWidth, height: geometry.size.height), last: beside == 0)
                }
                if beside > 0 {
                    VStack(spacing: gap) {
                        let stacked = mosaic.effort ? beside - 1 : beside
                        ForEach(0..<stacked, id: \.self) { i in
                            let index = firstBeside + i
                            if index < photos.count {
                                tile(
                                    photos[index], index: index, size: CGSize(width: sideWidth, height: sideHeight), last: i == stacked - 1)
                            }
                        }
                        if mosaic.effort, let effort {
                            EffortPictureTile(picture: effort)
                                .frame(width: sideWidth, height: sideHeight)
                                .clipShape(MediaMosaicLayout.tile(corner: corner))
                                .opensPicture(openEffort)
                        }
                    }
                }
            }
        }
        .frame(height: height)
    }

    private func tile(_ photo: MediaPhoto, index: Int, size: CGSize, last: Bool) -> some View {
        let more = last ? mosaic.moreText : nil
        return MediaPhotoTile(
            photo: photo, index: index, content: content, size: size, corner: corner, revealed: revealed, reveal: reveal,
            open: { open(Int32(index)) }, accessibilityValue: more.map { Text($0) }
        ) {
            if let more { MorePhotosOverlay(more: more, font: .title2) }
        }
    }
}

/// The mosaic's measures, the shared mosaic's.
enum MediaMosaicLayout {
    static let height: CGFloat = 300
    /// An activity card's mosaic (feed/feed-cards), as the shared `CARD_MOSAIC_HEIGHT`, and from a card `wideCard` wide, as the shared
    /// `WIDE_MOSAIC_HEIGHT`, so a wide card's picture isn't a thin band.
    static let cardHeight: CGFloat = 200
    static let wideCardHeight: CGFloat = 280
    nonisolated static let wideCard: CGFloat = 480
    /// Between the tiles of a card's mosaic, which sit flush to its edges.
    static let cardGap: CGFloat = 4
    static let gap: CGFloat = 8
    static let corner: CGFloat = 16
    /// A mosaic tile's shape: rounded on a page (a club's header mosaic as well), square where the mosaic heads a card.
    static func tile(corner: CGFloat = MediaMosaicLayout.corner) -> RoundedRectangle {
        RoundedRectangle(cornerRadius: corner, style: .continuous)
    }
}
