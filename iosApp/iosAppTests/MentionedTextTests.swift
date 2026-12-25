import SwiftUI
import Testing
import UIKit

@testable import ActivityTracker

/// A text's mentions as SwiftUI draws them (feed/mentions): Kotlin counts their ranges in UTF-16 units, which a character outside the
/// basic plane or an accent makes differ from Swift's characters.
@MainActor
struct MentionedTextTests {
    private func mentioned(_ sample: String) throws -> MentionText {
        let state = try #require(Samples.commentsVariants[sample])
        let comments = try #require(state.page?.comments)
        let rows = CommentsTexts.shared.rows(state: comments, reportAvailable: false).elements(as: CommentRow.self)
        return try #require(rows.first?.text)
    }

    private func linked(_ text: AttributedString) -> [(String, Int?)] {
        text.runs.compactMap { run in run.link.map { (String(text[run.range].characters), MentionedText.index(of: $0)) } }
    }

    @Test func eachMentionIsALinkOnItsOwnWords() throws {
        let drawn = MentionedText.attributed(try mentioned("mentioned"), links: true)
        let links = linked(drawn)
        #expect(links.map(\.0) == ["@winnie.test", "Wiggly Woods"])
        #expect(links.map(\.1) == [0, 1])
        #expect(String(drawn.characters).hasPrefix("@winnie.test you should take Wiggly Woods"))
    }

    @Test func charactersOfTwoUnitsBeforeAMentionKeepItOnItsWords() throws {
        // Swift has no way to make the list of links a new text takes, so this writes over a sample's, which drops its mentions.
        let plain = try mentioned("mentioned").editedTo(edited: "Très bien 🚵🏽 bob", cursor: nil)
        let start = Int32("Très bien 🚵🏽 ".utf16.count)
        let text = plain.withMention(start: start, end: start + 3, words: "@bob.test", target: "did:plc:bob", then: "")
        #expect(linked(MentionedText.attributed(text, links: true)).map(\.0) == ["@bob.test"])
    }

    @Test func aPreviewsMentionsAreColouredAndNoLinks() throws {
        let drawn = MentionedText.attributed(try mentioned("mentioned"), links: false)
        #expect(linked(drawn).isEmpty)
        #expect(drawn.runs.filter { $0.foregroundColor != nil }.count == 2)
    }

    @Test func anotherLinkIsNotAMention() throws {
        #expect(MentionedText.index(of: try #require(URL(string: "https://example.com/1"))) == nil)
    }
}

/// Where the cut of a shortened text falls (feed/mentions, "A text cut short colours its mentions"): a mention it runs through is plain, one
/// it leaves whole is coloured, at every width.
@MainActor
struct CutMentionedTextTests {
    private static let mention = "@winnie.test"

    private func text() throws -> MentionText {
        let state = try #require(Samples.commentsVariants["mentioned"])
        let rows = CommentsTexts.shared.rows(state: try #require(state.page?.comments), reportAvailable: false)
            .elements(as: CommentRow.self)
        let before = "🚵🏽 Up the canyon and back with a long stop at the top for coffee, all of it with "
        let plain = try #require(rows.first?.text).editedTo(edited: before + "bob, who had to be home by noon.", cursor: nil)
        let start = Int32(before.utf16.count)
        return plain.withMention(start: start, end: start + 3, words: Self.mention, target: "did:plc:winnie", then: "")
    }

    /// What TextKit leaves out of `text` in two lines of `width`: the first UTF-16 unit not shown, or nil when all are.
    private func firstLeftOut(_ text: MentionText, width: CGFloat) -> Int? {
        let font = UIFont.preferredFont(forTextStyle: .subheadline)
        let bold = font.fontDescriptor.addingAttributes([.traits: [UIFontDescriptor.TraitKey.weight: UIFont.Weight.semibold]])
        let drawn = NSMutableAttributedString(string: text.text, attributes: [.font: font])
        drawn.addAttribute(
            .font, value: UIFont(descriptor: bold, size: font.pointSize), range: (text.text as NSString).range(of: Self.mention))
        let storage = NSTextStorage(attributedString: drawn)
        let layout = NSLayoutManager()
        let container = NSTextContainer(size: CGSize(width: width, height: .greatestFiniteMagnitude))
        container.lineFragmentPadding = 0
        container.maximumNumberOfLines = 2
        container.lineBreakMode = .byTruncatingTail
        layout.addTextContainer(container)
        storage.addLayoutManager(layout)
        layout.ensureLayout(for: container)
        let last = layout.glyphRange(for: container).upperBound - 1
        let cut = layout.truncatedGlyphRange(inLineFragmentForGlyphAt: last)
        return cut.location == NSNotFound ? nil : layout.characterIndexForGlyph(at: cut.location)
    }

    @Test func aMentionTheCutRunsThroughIsFound() async throws {
        let text = try text()
        let start = (text.text as NSString).range(of: Self.mention).location
        let window = UIWindow(frame: CGRect(x: 0, y: 0, width: 700, height: 200))
        window.isHidden = false
        defer { window.isHidden = true }
        var seen: Set<Bool> = []
        for width in stride(from: CGFloat(230), through: 400, by: 10) {
            var laidOut: Text.Layout?
            let view = CutMentionedText.styled(text, plain: nil, font: .subheadline).font(.subheadline).lineLimit(2)
                .frame(width: width, alignment: .leading)
                .onPreferenceChange(Text.LayoutKey.self) { layouts in MainActor.assumeIsolated { laidOut = layouts.first?.layout } }
            window.rootViewController = UIHostingController(rootView: view)
            window.layoutIfNeeded()
            for _ in 0..<50 where laidOut == nil { try await Task.sleep(for: .milliseconds(10)) }
            let layout = try #require(laidOut)
            let cut = CutMentionedText.cutMention(in: layout, lengths: [Self.mention.utf16.count]) != nil
            let end = firstLeftOut(text, width: width)
            // One the cut leaves nothing of isn't drawn, whichever way it's coloured.
            guard end.map({ $0 > start }) ?? true else { continue }
            #expect(cut == (end.map { $0 < start + Self.mention.utf16.count } ?? false), "\(width) points wide, cut at \(end ?? -1)")
            seen.insert(cut)
        }
        #expect(seen == [true, false], "some widths cut through the mention and some don't")
    }
}
