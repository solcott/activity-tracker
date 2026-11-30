import SwiftUI

/// The trail's official photo (segments/path-media): across the row at 16:9, cropped from the centre, opening the trail's photos on a tap,
/// with its credit line under it. A photo that fails to load leaves only its credit, never an empty box.
struct OfficialPhotoRow: View {
    let photo: OfficialPhotoView
    let label: String
    let credit: MediaCredit?
    let open: () -> Void
    @State private var failed = false

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            if !failed {
                Button(action: open) {
                    Color.clear
                        .aspectRatio(shape, contentMode: .fit)
                        .overlay {
                            RemoteImage(photo.image.fullsize, failed: { failed = true }) { Color(.secondarySystemFill) }
                        }
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                        .contentShape(RoundedRectangle(cornerRadius: 8))
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Text(verbatim: label))
            }
            if let credit {
                MediaCreditText(credit: credit)
            }
        }
    }

    /// 16:9, cropped from the centre, so on a phone's sheet it never fills the sheet; the viewer shows it whole.
    private let shape: CGFloat = 16.0 / 9.0
}

/// The trail's official description (segments/path-media): its paragraphs folded to 4 lines on consecutive lines, with More when they run
/// past them, and shown whole 8 apart with Less; then its credit line.
struct OfficialDescription: View {
    let paragraphs: [String]
    let expanded: Bool
    let credit: MediaCredit?
    let toggle: () -> Void
    /// The folded text's height whole and as shown, measured as they're laid out, to tell whether the fold hides anything.
    @State private var wholeHeight: CGFloat = 0
    @State private var shownHeight: CGFloat = 0

    var body: some View {
        let folded = paragraphs.joined(separator: "\n")
        VStack(alignment: .leading, spacing: 4) {
            if expanded {
                VStack(alignment: .leading, spacing: 8) {
                    ForEach(Array(paragraphs.enumerated()), id: \.offset) { Text(verbatim: $0.element) }
                }
            } else {
                Text(verbatim: folded)
                    .lineLimit(4)
                    .onGeometryChange(for: CGFloat.self) {
                        $0.size.height
                    } action: {
                        shownHeight = $0
                    }
                    .background(alignment: .top) {
                        Text(verbatim: folded)
                            .fixedSize(horizontal: false, vertical: true)
                            .hidden()
                            .onGeometryChange(for: CGFloat.self) {
                                $0.size.height
                            } action: {
                                wholeHeight = $0
                            }
                            .accessibilityHidden(true)
                    }
            }
            if expanded || wholeHeight > shownHeight + 1 {
                AppTextButton(PathMediaTexts.shared.toggle(expanded: expanded), action: toggle)
                    .accessibilityLabel(Text(PathMediaTexts.shared.toggleLabel(expanded: expanded)))
            }
            if let credit {
                MediaCreditText(credit: credit)
            }
        }
    }
}

/// A media credit's line, muted, its licence's name a link to its deed when it has one.
struct MediaCreditText: View {
    let credit: MediaCredit
    var color: Color = .secondary
    var link: Color?

    var body: some View {
        Text(attributed).font(.footnote).foregroundStyle(color)
    }

    private var attributed: AttributedString {
        let line = AppStrings.string(credit.line)
        var text = AttributedString(line)
        if let url = credit.url.flatMap(URL.init(string:)), let range = text.range(of: credit.license, options: .backwards) {
            text[range].link = url
            if let link { text[range].foregroundColor = link }
        }
        return text
    }
}
