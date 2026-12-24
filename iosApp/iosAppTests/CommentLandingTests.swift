import Testing

@testable import ActivityTracker

/// The row a comments page opens at (feed/comments): the key Kotlin gives for it is one of the rows the list draws, so the list can scroll
/// to it and light it.
@MainActor
struct CommentLandingTests {
    private func comments(_ sample: String) throws -> CommentsState {
        try #require(Samples.commentsVariants[sample]?.page?.comments)
    }

    private func rows(_ state: CommentsState) -> [CommentRow] {
        CommentsTexts.shared.rows(state: state, reportAvailable: false).elements(as: CommentRow.self)
    }

    @Test func theRowToLandOnIsTheReplyTheInboxNamed() throws {
        let state = try comments("landing")
        let key = try #require(CommentsTexts.shared.landingKey(state: state))
        let row = try #require(rows(state).first { $0.key == key })
        #expect(row.isReply)
        #expect(row.comment?.uri.value == state.landOn?.value)
        // Its thread is the first card, the reply its second row.
        let thread = try #require(CommentThreads.of(rows(state)).first)
        #expect(thread.rows.map(\.key).firstIndex(of: key) == 1)
        // So the page shows it from the start, with nothing to wait for.
        #expect(CommentsTexts.shared.landingThread(state: state) == 0)
    }

    @Test func aCommentThatIsntThereLandsNowhere() throws {
        let state = try comments("notThere")
        #expect(state.notThere && CommentsTexts.shared.landingKey(state: state) == nil)
    }
}
