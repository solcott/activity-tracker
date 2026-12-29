import SwiftUI

/// A place's status (a segment's or a dive site's: proposed, duplicate, archived), what it means under it, and Open the
/// original when it is a duplicate of one. Its words are Kotlin's (`PlaceTexts`), as the shared pages' are.
struct PlaceStatusHelp: View {
    let status: (any AppText)?
    let help: any AppText
    let offersOriginal: Bool
    let openOriginal: () -> Void

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            if let status {
                Text(status).font(.subheadline.weight(.semibold))
            }
            Text(help).font(.footnote).foregroundStyle(.secondary)
        }
        .accessibilityElement(children: .combine)
        if offersOriginal {
            Button(action: openOriginal) { Text(PlaceTexts.shared.openOriginal).foregroundStyle(.tint) }
        }
    }
}

/// A credit's lines (Kotlin's `CreditLine`): a segment's or a dive site's data credit, or a trail's official photo or description, as
/// the shared pages draw them. A line that links whole is a link (OpenStreetMap's credit to its copyright page, an attribution licence to
/// its deed); one whose licence's name links (`linked`) links that name alone, in `link` when given; the rest are muted in `color`.
/// `compact` for the box over a map, whose lines are a size smaller.
struct CreditLines: View {
    let lines: [CreditLine]
    var compact = false
    var color: Color = .secondary
    var link: Color?

    init(lines: [CreditLine], compact: Bool = false, color: Color = .secondary, link: Color? = nil) {
        self.lines = lines
        self.compact = compact
        self.color = color
        self.link = link
    }

    /// One line: a photo's or a description's credit.
    init(_ line: CreditLine, color: Color = .secondary, link: Color? = nil) {
        self.init(lines: [line], color: color, link: link)
    }

    /// A segment's data credit (`SegmentCreditTexts`).
    init(credit: SegmentCredit, compact: Bool = false) {
        self.init(lines: SegmentCreditTexts.shared.lines(credit: credit), compact: compact)
    }

    var body: some View {
        ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
            if let url = line.url.flatMap(URL.init(string:)) {
                if let linked = line.linked {
                    Text(attributed(line, linked: linked, url: url)).font(.footnote).foregroundStyle(color)
                } else if compact {
                    Link(destination: url) { Text(line.text) }.font(.footnote).foregroundStyle(.tint)
                } else {
                    Link(destination: url) { Text(line.text) }.foregroundStyle(.tint)
                }
            } else {
                Text(line.text).font(compact ? .caption : .footnote).foregroundStyle(color)
            }
        }
    }

    /// The line with its last `linked` a link to `url`.
    private func attributed(_ line: CreditLine, linked: String, url: URL) -> AttributedString {
        var text = AttributedString(AppStrings.string(line.text))
        if let range = text.range(of: linked, options: .backwards) {
            text[range].link = url
            if let link { text[range].foregroundColor = link }
        }
        return text
    }
}
