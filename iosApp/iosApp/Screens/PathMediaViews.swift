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

/// A section's official photo (segments/path-media): a 72-point square cropped from the centre, about its description's three folded lines
/// high, opening the trail's photos on a tap. A photo that fails to load leaves nothing, so only its credit shows.
struct OfficialThumbnail: View {
    let photo: OfficialPhotoView
    let label: String
    let open: () -> Void
    @State private var failed = false

    var body: some View {
        if !failed {
            Button(action: open) {
                Color.clear
                    .frame(width: side, height: side)
                    .overlay {
                        RemoteImage(photo.image.fullsize, maxSize: CGSize(width: side, height: side), failed: { failed = true }) {
                            Color(.secondarySystemFill)
                        }
                    }
                    .clipShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
                    .contentShape(RoundedRectangle(cornerRadius: 8, style: .continuous))
            }
            .buttonStyle(.plain)
            .accessibilityLabel(Text(verbatim: label))
        }
    }

    private let side: CGFloat = 72
}

/// The trail's official description (segments/path-media): its paragraphs folded to 4 lines on consecutive lines, with More when they run
/// past them, and shown whole 8 apart with Less; then its credit line.
struct OfficialDescription: View {
    let paragraphs: [String]
    let expanded: Bool
    let credit: MediaCredit?
    let toggle: () -> Void
    /// How many lines it shows folded: 4 for a trail's, 3 for a section's, whose rows follow at once.
    var lines: Int = 4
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
                    .lineLimit(lines)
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
