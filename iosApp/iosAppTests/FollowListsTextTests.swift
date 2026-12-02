import Testing

@testable import ActivityTracker

/// What the follow lists say and offer, read from Swift (graph/follow-requests, graph/people-lists, dev/shared-display-text,
/// dev/ios-swift-interop). The requests are the Inbox's (`InboxTextTests`).
@MainActor
struct FollowListsTextTests {
    private func read(_ text: (any AppText)?) -> String? { text.map { AppStrings.string($0) } }

    private func accounts(_ state: FollowListState) -> [ProfileViewBasic] {
        state.accounts.items.compactMap { $0 as? ProfileViewBasic }
    }

    private func handles(_ accounts: [ProfileViewBasic]) -> [String?] {
        accounts.map { read(LabelText.shared.handle(handle: $0.handle.value)) }
    }

    @Test func alicesFollowers() throws {
        let state = try #require(Samples.followList["loaded"])
        #expect(read(FollowListTexts.shared.title(kind: state.kind)) == "Followers")
        #expect(read(FollowListTexts.shared.subtitle(subject: state.subject)) == "@alice.test")
        #expect(accounts(state).map { AppPackage.getShownName($0) } == ["Bob", "Carol"])
        #expect(handles(accounts(state)) == ["@bob.test", "@carol.test"])
        #expect(state.loadErrorKind == .LoadFollowers)
        #expect(!state.canRemove)
        let groups = state.sections.elements(as: PeopleGroup.self)
        #expect(groups.map { read($0.title) } == ["Mutual (1)", "Follows you (1)"])
        #expect(groups.map { $0.accounts.elements(as: ProfileViewBasic.self).map { AppPackage.getShownName($0) } } == [["Bob"], ["Carol"]])
    }

    @Test func beforeTheFirstPageNoHandleShows() throws {
        #expect(try #require(Samples.followList["loading"]).subject == nil)
        #expect(read(FollowListTexts.shared.subtitle(subject: try #require(Samples.followList["loading"]).subject)) == nil)
        #expect(read(FollowListTexts.shared.empty(kind: try #require(Samples.followList["empty"]).kind)) == "No followers yet.")
    }

    @Test func bobsFollowing() throws {
        let state = try #require(Samples.followListVariants["following"])
        #expect(read(FollowListTexts.shared.title(kind: state.kind)) == "Following")
        #expect(read(FollowListTexts.shared.subtitle(subject: state.subject)) == "@bob.test")
        #expect(handles(accounts(state)) == ["@dave.test", "@fay.test", "@alice.test", "@carol.test"])
        #expect(state.loadErrorKind == .LoadFollowing)
        // Someone else's list, sectioned by each account's relationship to the viewer, with the unrelated and the viewer under Others.
        let groups = state.sections.elements(as: PeopleGroup.self)
        #expect(groups.map { read($0.title) } == ["Follows you (1)", "You follow (1)", "Others (2)"])
        let others = groups[2].accounts.elements(as: ProfileViewBasic.self)
        #expect(others.map { state.follows.follow(account: $0) } == [.Follow, nil])
        let empty = try #require(Samples.followListVariants["followingEmpty"])
        #expect(read(FollowListTexts.shared.empty(kind: empty.kind)) == "Not following anyone yet.")
    }

    @Test func aRemovalInFlightAndAFailedOne() throws {
        let state = try #require(Samples.followListVariants["removable"])
        #expect(state.canRemove)
        #expect(accounts(state).map { state.isRemoving(account: $0) } == [true, false])
        #expect(read(FollowListTexts.shared.remove(account: accounts(state)[1])) == "Remove Carol from your followers")
        #expect(state.actionError.map { AppStrings.string(ErrorTexts.shared.of(error: $0)) }?.contains("remove the follower") == true)
        #expect(state.actionError.map { AppStrings.string(ErrorTexts.shared.of(error: $0)) }?.contains("reach the server") == true)
    }
}
