import Foundation
import Testing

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
