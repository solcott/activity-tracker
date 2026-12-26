import SwiftUI

/// A text and its mentions (feed/mentions, Kotlin's `MentionText`), each in semibold violet. Given `open`, each is a link that calls it
/// with whom or what it mentions; without, they are only coloured, for a text shown in full in something that opens as a whole (one cut
/// short is a `CutMentionedText`). Where it is read in full on its own page it is `selectable` (ui/text-selection), never on a card or row
/// that opens.
struct MentionedText: View {
    let text: MentionText
    /// The font around it, which a mention takes in semibold.
    var font = Font.body
    var selectable = false
    var open: ((String) -> Void)?

    var body: some View {
        let targets = text.links.elements(as: MentionLink.self).map(\.target)
        Text(Self.attributed(text, links: open != nil, font: font))
            .font(font)
            .environment(
                \.openURL,
                OpenURLAction { url in
                    guard let open, let index = Self.index(of: url), targets.indices.contains(index) else { return .systemAction }
                    open(targets[index])
                    return .handled
                }
            )
            .selectable(selectable)
    }

    /// The text as SwiftUI draws it. A mention's link names it by its place in the text's mentions (`mention:1`), which `index(of:)`
    /// reads back.
    static func attributed(_ text: MentionText, links: Bool, font: Font = .body) -> AttributedString {
        var drawn = AttributedString(text.text)
        for (index, link) in text.links.elements(as: MentionLink.self).enumerated() {
            let units = NSRange(location: Int(link.start), length: Int(link.end - link.start))
            guard let range = Range(units, in: text.text), let words = Range(range, in: drawn) else { continue }
            drawn[words].font = font.weight(.semibold)
            drawn[words].foregroundColor = .accentColor
            if links { drawn[words].link = URL(string: "\(scheme):\(index)") }
        }
        return drawn
    }

    static func index(of url: URL) -> Int? {
        guard url.scheme == scheme else { return nil }
        return Int(url.absoluteString.dropFirst(scheme.count + 1))
    }

    private static let scheme = "mention"
}

/// A text cut to `lines`, in something that opens as a whole (feed/mentions, "A text cut short colours its mentions"): its mentions
/// coloured, but plain where the cut runs through one.
struct CutMentionedText: View {
    let text: MentionText
    let lines: Int
    var font = Font.subheadline
    /// The mention the cut runs through, by its place in the text's.
    @State private var cut: Int?

    var body: some View {
        if text.links.elements(as: MentionLink.self).isEmpty {
            Text(verbatim: text.text).font(font).lineLimit(lines)
        } else {
            ZStack(alignment: .topLeading) {
                drawn(plain: cut)
                // Every mention as it would be drawn, to see where the cut falls whatever this shows.
                drawn(plain: nil)
                    .hidden()
                    .accessibilityHidden(true)
                    .onPreferenceChange(Text.LayoutKey.self) { layouts in
                        let found = layouts.first.flatMap { Self.cutMention(in: $0.layout, lengths: lengths) }
                        Task { @MainActor in cut = found }
                    }
            }
        }
    }

    private var lengths: [Int] { text.links.elements(as: MentionLink.self).map { Int($0.end - $0.start) } }

    private func drawn(plain: Int?) -> some View { Self.styled(text, plain: plain, font: font).font(font).lineLimit(lines) }

    /// The text in pieces, each mention marked with its place in the text's so it can be found once laid out.
    static func styled(_ text: MentionText, plain: Int?, font: Font) -> Text {
        let whole = text.text as NSString
        var drawn: [Text] = []
        var from = 0
        for (index, link) in text.links.elements(as: MentionLink.self).enumerated() {
            let (start, end) = (Int(link.start), Int(link.end))
            guard start >= from, end <= whole.length else { continue }
            drawn.append(Text(verbatim: whole.substring(with: NSRange(location: from, length: start - from))))
            let words = Text(verbatim: whole.substring(with: NSRange(location: start, length: end - start)))
            drawn.append(
                index == plain
                    ? words
                    : words.font(font.weight(.semibold)).foregroundStyle(Color.accentColor).customAttribute(MentionMark(index: index)))
            from = end
        }
        return drawn.reduce(Text(verbatim: ""), +) + Text(verbatim: whole.substring(from: from))
    }

    /// Which mention the cut at the end of `layout` runs through, knowing how many UTF-16 units each has; nil for none.
    nonisolated static func cutMention(in layout: Text.Layout, lengths: [Int]) -> Int? {
        guard layout.isTruncated, let last = layout.last, let end = last.flatMap(\.characterIndices).max() else { return nil }
        guard let index = last.compactMap({ $0[MentionMark.self]?.index }).max(), lengths.indices.contains(index) else { return nil }
        let start = layout.joined().filter { $0[MentionMark.self]?.index == index }.flatMap(\.characterIndices).min()
        return start.flatMap { $0.distance(to: end) < lengths[index] ? index : nil }
    }
}

/// Marks a mention in a laid out text by its place in the text's mentions.
private nonisolated struct MentionMark: TextAttribute {
    let index: Int
}
