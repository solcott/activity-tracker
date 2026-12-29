import SwiftUI

/// "+13" over the last photo of a row or mosaic that has more than it shows: a neutral scrim, so the count reads on any photo, with the
/// count in white. The tile under it still opens.
struct MorePhotosOverlay: View {
    let more: any AppText
    var font: Font = .title3

    var body: some View {
        ZStack {
            Color.black.opacity(0.45)
            Text(more).font(font.weight(.semibold)).foregroundStyle(.white)
                // The tile keeps its size, so a count too wide for it at a large text size shrinks rather than being cut.
                .lineLimit(1).minimumScaleFactor(0.4).padding(.horizontal, 4)
        }
    }
}
