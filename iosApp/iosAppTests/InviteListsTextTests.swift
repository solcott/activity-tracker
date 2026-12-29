import SwiftUI
import Testing

@testable import ActivityTracker

/// What the Inbox and Add people say and offer, read from Swift (graph/people-inbox, feed/activity-invites, dev/shared-display-text,
/// dev/ios-swift-interop).
@MainActor
struct InviteListsTextTests {
    private func read(_ text: (any AppText)?) -> String? { text.map { AppStrings.string($0) } }

    private func error(_ notice: SignInAgainNotice?) -> String? { notice.map { AppStrings.string(ErrorTexts.shared.of(error: $0.error)) } }

    // MARK: The Inbox (graph/people-inbox), which holds the follow requests, activity invites and club invites

    @Test func theInboxLeadsWithWhatsWaiting() throws {
        let state = try #require(Samples.inbox["loaded"])
        #expect(state.waiting == 7)  // 2 requests, 1 invite, 1 club invite, 3 club reports
        #expect(read(state.lead.spoken) == "7 waiting, 2 new")
        #expect(read(InboxTexts.shared.title) == "Inbox")
        #expect(state.showsRequests && state.showsInvites && state.showsClubInvites && state.showsDeclined)
        #expect(state.pendingRequests.elements(as: ProfileViewBasic.self).map { AppPackage.getShownName($0) } == ["Carol", "Fay"])
        let invite = try #require(state.pendingInvites.elements(as: InviteView.self).first)
        #expect(read(InboxTexts.shared.inviteTitle(invite: invite)) == "Gravel loop")
        #expect(read(InboxTexts.shared.inviteSummary(invite: invite, units: .Metric)) == "32.40 km · 1:05:00")
        #expect(read(ActivityInvitesTexts.shared.from(invite: invite)) == "Bob added you")
        #expect(state.declinedCount == 3)
        #expect(read(InboxTexts.shared.declined(count: Int32(state.declinedCount))) == "Declined (3)")
        #expect(state.offersDecline && state.notice == nil)
    }

    @Test func nothingWaitingAndInvitesOnly() throws {
        let none = try #require(Samples.inboxVariants["nothingWaiting"])
        #expect(read(none.lead.spoken) == "Nothing waiting")
        #expect(!none.showsRequests && !none.showsInvites && !none.showsDeclined)
        let invitesOnly = try #require(Samples.inboxVariants["invitesOnly"])
        #expect(!invitesOnly.showsRequests && invitesOnly.showsInvites)
    }

    @Test func whatWasSaidIsListedLastWithWhatIsNew() throws {
        let state = try #require(Samples.inbox["loaded"])
        #expect(state.listsComments)
        let why = state.listedComments.map { read(InboxTexts.shared.why(item: $0)) }
        #expect(why == ["Carol mentioned you", "Bob replied to you", "Carol commented", "Bob replied to you"])
        #expect(state.listedComments.map { $0.isNew == true } == [true, true, false, false])
        let first = try #require(state.listedComments.first)
        #expect(InboxTexts.shared.opens(item: first))
        let words = MentionedText.attributed(InboxTexts.shared.words(item: first, viewer: state.viewer), links: false)
        #expect(words.runs.contains { $0.foregroundColor == Color(.accent) })
        let onlyNew = try #require(Samples.inboxVariants["onlyNew"])
        #expect(read(onlyNew.lead.spoken) == "100+ new")
        let older = try #require(Samples.inboxVariants["olderSession"])
        #expect(!older.listsComments && older.notice != nil)
    }

    /// Where each text naming the viewer is, under its words (graph/inbox-updates).
    @Test func aMentionInATextSaysWhereItIs() throws {
        let state = try #require(Samples.inboxVariants["texts"])
        let lines = state.listedComments.map {
            read(InboxTexts.shared.line(item: $0, viewer: state.viewer, now: Samples.clock.now, zone: Samples.clock.kotlinZone))
        }
        for place in ["In Carol's Tuesday lap", "In Dave's post", "In a report on Wiggly Woods"] {
            #expect(lines.contains { $0?.hasPrefix(place) == true }, "\(place) in \(lines)")
        }
        #expect(state.listedComments.allSatisfy { InboxTexts.shared.opens(item: $0) })
    }

    /// What others did reads as one sentence, and opens what it is about (graph/inbox-reactions).
    @Test func whatOthersDidReadsAsOneSentence() throws {
        let state = try #require(Samples.inboxVariants["people"])
        let texts = InboxTexts.shared
        let spoken = state.listedComments.map {
            read(texts.spoken(item: $0, viewer: state.viewer, now: Samples.clock.now, zone: Samples.clock.kotlinZone))
        }
        // A day and a time follow those of days before.
        let starts = [
            "New. Bob and 6 others liked your activity, Ridge loop, 5 minutes ago",
            "New. Fay followed you, 40 minutes ago",
            "Fay liked your comment, That last climb is a proper wall., On Dave's Dusk loop, 4 hours ago",
            "Erin and 1 other reposted your post, 6 hours ago",
            "Dave quoted your post, This is the line to ride., 9 hours ago",
            "Carol liked your thread, Spare pumps, Lone Peak Riders, ",
            "Gus approved your request to follow, ",
            "Carol joined your activity, Ridge loop, ",
        ]
        #expect(spoken.count == starts.count)
        for (said, start) in zip(spoken, starts) { #expect(said?.hasPrefix(start) == true, "\(start) in \(said ?? "")") }
        #expect(state.listedComments.allSatisfy { texts.opens(item: $0) })
        #expect(read(state.lead.spoken) == "1 new")
    }

    /// A club's thread and its club apart, so the title alone is cut, and a description's mention as the club's (graph/inbox-updates).
    @Test func aClubsWordsSayWhichClub() throws {
        let state = try #require(Samples.inboxVariants["clubs"])
        let texts = InboxTexts.shared
        let items = state.listedComments
        let zone = Samples.clock.kotlinZone
        let thread = try #require(texts.threadLine(item: items[0], viewer: state.viewer, now: Samples.clock.now, zone: zone))
        #expect(read(thread.thread) == "In Who has the code for the upper gate this Saturday morning?")
        #expect(read(thread.clubAndTime)?.hasPrefix("Lone Peak Riders · ") == true)
        let description = try #require(items.last)
        #expect(read(texts.why(item: description)) == "Lone Peak Riders mentioned you" && texts.isClubs(item: description))
        #expect(texts.threadLine(item: description, viewer: state.viewer, now: Samples.clock.now, zone: zone) == nil)
    }

    /// What her clubs tell her: a card to open and rows that read as one phrase (clubs/club-updates).
    @Test func yourClubsSaysWhatChanged() throws {
        let state = try #require(Samples.inboxVariants["yourClubs"])
        let texts = InboxClubTexts.shared
        #expect(state.showsYourClubs && read(texts.title) == "Your clubs")
        #expect(read(state.lead.spoken) == "1 waiting, 3 new")
        #expect(state.yourClubs.approvedShown(open: false).elements(as: ClubViewBasic.self).count == 1)
        #expect(read(texts.approved) == "Approved your request to join" && read(texts.open) == "Open")
        let updates = state.yourClubs.updatesShown(open: false).elements(as: ClubEventUpdate.self)
        let spoken = updates.map { read(texts.spoken(update: $0, now: Samples.clock.now, zone: Samples.clock.kotlinZone)) }
        #expect(spoken.first??.hasPrefix("New. Lone Peak Riders cancelled an event, Tuesday night ride, Tue, ") == true)
        #expect(spoken.first??.hasSuffix(" and 4 more dates") == true)
        #expect(spoken.last??.hasPrefix("Lone Peak Riders changed an event's time, Saturday dawn patrol, Sat, ") == true)
        #expect(updates.map { read(texts.status(update: $0)?.text) } == ["Cancelled", "Time changed"])
        let folded = try #require(Samples.inboxVariants["yourClubsFolded"]).yourClubs
        #expect(folded.updatesShown(open: false).elements(as: ClubEventUpdate.self).count == 2)
        #expect(folded.updatesShown(open: true).elements(as: ClubEventUpdate.self).count == 3)
        let first = try #require(folded.updatesShown(open: true).elements(as: ClubEventUpdate.self).first)
        #expect(texts.status(update: first) == nil && read(texts.answer(update: first)) == "You're going")
    }

    @Test func aLongSectionFoldsToThree() {
        #expect(InboxFold.shared.shown(count: 8, open: false) == 3 && InboxFold.shared.shown(count: 8, open: true) == 8)
        #expect(InboxFold.shared.offersAll(count: 8, open: false) && !InboxFold.shared.offersAll(count: 3, open: false))
        #expect(read(InboxTexts.shared.showAll(count: 8)) == "Show all 8")
    }

    @Test func aFailedSectionStillShowsAndTheOtherLoads() throws {
        let state = try #require(Samples.inboxVariants["invitesFailed"])
        #expect(state.showsInvites && state.showsRequests)
        #expect(state.pendingRequests.elements(as: ProfileViewBasic.self).count == 2)
    }

    @Test func signingInAgainOfferedOnceAndNoDecline() throws {
        let state = try #require(Samples.inboxVariants["needsSignIn"])
        #expect(!state.offersDecline)
        #expect(state.notice?.offersSignInAgain == true)
        #expect(error(state.notice)?.hasPrefix("Sign in again") == true)
    }

    @Test func anAnswerInFlightHoldsItsCardAlone() throws {
        let state = try #require(Samples.inboxVariants["answering"])
        let accounts = state.pendingRequests.elements(as: ProfileViewBasic.self)
        #expect(accounts.map { state.canAnswer(account: $0) } == [false, true])
        #expect(error(state.notice)?.contains("answer the follow request") == true)
        #expect(read(InboxTexts.shared.wantsToFollow) == "Wants to follow you")
        #expect(read(InboxTexts.shared.approve) == "Approve")
        #expect(read(InboxTexts.shared.view) == "View")
    }

    private func invitees(_ state: AddPeopleState) -> [InviteeView] { state.invitees.elements(as: InviteeView.self) }

    private func followers(_ state: AddPeopleState) -> [ProfileViewBasic] { state.followers.elements(as: ProfileViewBasic.self) }

    @Test func oneJoinedOneToAdd() throws {
        let state = try #require(Samples.addPeople["loaded"])
        #expect(invitees(state).map { AppPackage.getShownName($0.invitee) } == ["Bob"])
        #expect(invitees(state).map { read(AddPeopleTexts.shared.status(invitee: $0)) } == ["Joined"])
        #expect(invitees(state).map { read(AddPeopleTexts.shared.remove(invitee: $0)) } == ["Remove"])
        #expect(followers(state).map { AppPackage.getShownName($0) } == ["Carol"])
        #expect(invitees(state).allSatisfy { state.canRemove(invitee: $0) })
        #expect(followers(state).allSatisfy { state.canAdd(follower: $0) })
        #expect(!state.full && state.notice == nil)
    }

    @Test func aPendingInviteeAndAnAddInFlight() throws {
        let state = try #require(Samples.addPeopleVariants["pending"])
        #expect(invitees(state).map { read(AddPeopleTexts.shared.status(invitee: $0)) } == ["Pending"])
        #expect(invitees(state).map { read(AddPeopleTexts.shared.remove(invitee: $0)) } == ["Cancel"])
        #expect(followers(state).map { state.canAdd(follower: $0) } == [false])
        #expect(error(state.notice)?.contains("reach the server") == true)
        let removing = try #require(Samples.addPeopleVariants["removing"])
        #expect(invitees(removing).map { removing.canRemove(invitee: $0) } == [false])
    }

    @Test func aFullActivity() throws {
        let state = try #require(Samples.addPeopleVariants["full"])
        #expect(invitees(state).count == 20)
        #expect(state.full)
        #expect(followers(state).map { state.canAdd(follower: $0) } == [false])
        #expect(invitees(state).allSatisfy { state.canRemove(invitee: $0) })
    }

    @Test func noFollowersAndASessionThatCantInvite() throws {
        #expect(followers(try #require(Samples.addPeopleVariants["noFollowers"])).isEmpty)
        let state = try #require(Samples.addPeopleVariants["needsSignIn"])
        #expect(state.notice?.offersSignInAgain == true)
        #expect(!followers(state).contains { state.canAdd(follower: $0) })
        #expect(!invitees(state).contains { state.canRemove(invitee: $0) })
        #expect(try #require(Samples.addPeople["failed"]).invitees.elements(as: InviteeView.self).isEmpty)
    }

    @Test func theEventsCarryWhatSwiftHolds() throws {
        let inbox = try #require(Samples.inbox["loaded"])
        let invite = try #require(inbox.pendingInvites.elements(as: InviteView.self).first)
        #expect(InboxEvent.View(invite: invite.uri).invite.value == invite.uri.value)
        let invitee = invitees(try #require(Samples.addPeople["loaded"]))[0]
        #expect(AddPeopleEvent.Remove(invitee: invitee).invitee.invitee.did.value == "did:plc:bob")
    }
}
