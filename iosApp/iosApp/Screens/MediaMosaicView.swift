import SwiftUI

/// An activity's route and photos as one mosaic (feed/activity-page-layout), as the shared `MediaMosaicUi` lays them out: the large tile
/// (the route's map, or the first photo without a route) two thirds wide, and the photos Kotlin's `MediaMosaic` picks stacked beside it,
/// the last saying how many more there are over a dark scrim. One tile alone fills the width. A photo under a media label is blurred and
/// offered to Show until the viewer reveals the activity's photos, a tap then revealing rather than opening it; the owner's taken-down
/// activity shows placeholders. Whether each applies is Kotlin's (`ActivityCardContent`). `framed`, a photo alone or beside one
/// other tile goes by its shape (`FramedMosaic`).
struct MediaMosaicView<MapTile: View>: View {
    let mosaic: MediaMosaic
    let content: ActivityCardContent
    let revealed: Bool
    let reveal: () -> Void
    let open: (Int32) -> Void
    /// Nil fills the height it is given.
    var height: CGFloat? = MediaMosaicLayout.height
    /// The tiles' corner and the gap between them: rounded and apart on a page, square and close where the mosaic runs to its page's or card's edges
    /// (the activity header, feed/feed-cards).
    var corner: CGFloat = MediaMosaicLayout.corner
    var gap: CGFloat = MediaMosaicLayout.gap
    /// The rounded frame around the tiles in a wide header (feed/activity-page-layout), by its corner; nil draws none.
    var framed: CGFloat?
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
            // In a frame, one photo alone or beside one other tile goes by its shape.
            let single = framed != nil && mosaic.photos == 1 && beside <= 1
            let ratio = photos.first?.aspectRatio.map { CGFloat($0) }
            let size = single && beside == 0 ? FramedMosaic.alone(ratio, in: geometry.size) : geometry.size
            let photoWidth = FramedMosaic.besideOne(ratio, in: size, gap: gap)
            let third = (size.width - gap) / 3
            let sideWidth = beside == 0 ? 0 : !single ? third : mosaic.map ? photoWidth : size.width - gap - photoWidth
            let largeWidth = beside > 0 ? size.width - gap - sideWidth : size.width
            let sideHeight = beside > 0 ? (size.height - gap * CGFloat(beside - 1)) / CGFloat(beside) : 0
            HStack(spacing: gap) {
                if mosaic.map {
                    map().frame(width: largeWidth, height: size.height)
                        .clipShape(MediaMosaicLayout.tile(corner: corner))
                } else if let first = photos.first {
                    tile(first, index: 0, size: CGSize(width: largeWidth, height: size.height), last: beside == 0)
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
            .clipShape(MediaMosaicLayout.tile(corner: framed ?? 0))
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topTrailing)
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

/// How a wide header's frame gives one photo room (feed/activity-page-layout): a portrait one whole, at its own shape.
nonisolated enum FramedMosaic {
    /// The least of the frame the map or effort picture keeps beside a photo.
    static let leastOther: CGFloat = 0.4

    /// The frame round a photo of `ratio` alone: the photo's own shape as tall as the frame, or as wide where that is too wide; all of
    /// `size` for any but a portrait.
    static func alone(_ ratio: CGFloat?, in size: CGSize) -> CGSize {
        guard let ratio, ratio > 0, ratio < 1 else { return size }
        let width = min(size.height * ratio, size.width)
        return CGSize(width: width, height: width / ratio)
    }

    /// The width of a photo of `ratio` beside the map or the effort picture: a portrait one's own shape, less only to leave the other its
    /// least; half the frame for any other, so it isn't cropped to a strip.
    static func besideOne(_ ratio: CGFloat?, in size: CGSize, gap: CGFloat) -> CGFloat {
        guard let ratio, ratio > 0, ratio < 1 else { return (size.width - gap) / 2 }
        return min(size.height * ratio, size.width * (1 - leastOther) - gap)
    }
}

/// The mosaic's measures, the shared mosaic's.
enum MediaMosaicLayout {
    static let height: CGFloat = 300
    /// An activity card's mosaic (feed/feed-cards), and from a card `wideCard` wide, so a wide card's picture isn't a thin band.
    static let cardHeight = CGFloat(LayoutSizes.shared.CARD_MOSAIC_HEIGHT)
    static let wideCardHeight = CGFloat(LayoutSizes.shared.WIDE_MOSAIC_HEIGHT)
    nonisolated static let wideCard = CGFloat(LayoutSizes.shared.WIDE_CARD_WIDTH)
    /// Between the tiles of an activity card's mosaic, and their corners where it keeps to its text's column.
    static let cardGap: CGFloat = 4
    static let cardCorner: CGFloat = 12
    static let gap: CGFloat = 8
    static let corner: CGFloat = 16
    /// A mosaic tile's shape: rounded on a page (a club's header mosaic as well), square where the mosaic runs to an edge.
    static func tile(corner: CGFloat = MediaMosaicLayout.corner) -> RoundedRectangle {
        RoundedRectangle(cornerRadius: corner, style: .continuous)
    }
}
