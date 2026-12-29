import SwiftUI

/// The Inbox (graph/people-inbox; DESIGN.md "Inbox" and "Decisions lead"), drawn from the states `InboxPresenter` publishes, on the
/// open page (or, before any section answers or once all failed, only that progress or failure): the sign-in-again notice
/// once when the session can't decline (or, for clubs alone, can't accept a club invite), the counts of what waits and what's new, then Follow requests,
/// Activity invites and Club invites (clubs/club-invites), each its own section loading and failing on its own, every request and invite a
/// decision card (the person's or club's row, what they ask, Decline bordered and Approve, View or Accept the card's one prominent button),
/// then Club reports (clubs/club-moderation), one card per club the athlete moderates with Review as its one action,
/// then Your clubs (clubs/club-updates), a card for each club that approved a request and rows for the events that changed,
/// a long section folded to its first few cards, Declined folded in a disclosure group with its count, and last Latest
/// (graph/inbox-updates, graph/inbox-reactions), what reached the athlete, a page at a time. Which sections show, the counts, the words and when a card can be answered are Kotlin's (`InboxState`,
/// `InboxTexts`), shared with the Compose page. It is pushed over the athlete's own profile.
struct InboxView: View {
    let state: InboxState
    @State private var declinedOpen: Bool
    /// The sections showing every card, by `InboxKind.id`.
    @State private var unfolded: Set<String> = []
    @Environment(\.stats) private var stats
    @Environment(\.clock) private var clock

    /// `declinedOpen` starts the Declined fold open, for a snapshot.
    init(state: InboxState, declinedOpen: Bool = false) {
        self.state = state
        _declinedOpen = State(initialValue: declinedOpen)
    }

    var body: some View {
        page.pageTitle(Text(InboxTexts.shared.title))
    }

    /// Progress while neither section has answered, or the one failure (whose Try again retries both) when both failed, in place of the
    /// banner and sections; otherwise the list (ui/content-loading).
    @ViewBuilder private var page: some View {
        if let shown = state.pageShown {
            // Never content: Kotlin gives the page's status only while neither section shows.
            ContentStateView(shown, retry: { send(InboxEvent.Retry.shared) }) { EmptyView() }
        } else {
            list
        }
    }

    private var list: some View {
        List {
            // A refresh that failed for both sections, said once over them.
            if let error = state.pageRefreshError {
                ErrorMessage(error, layout: .row) { send(InboxEvent.Retry.shared) }.listStatusRow()
            }
            if let notice = state.notice {
                SignInAgainNoticeRow(notice: notice) { send(InboxEvent.SignInAgain.shared) }.listStatusRow()
            }
            // The numeral leads at title size (DESIGN.md, Decisions lead), read aloud as one phrase.
            WaitingBannerRow(
                figures: state.lead.figures.elements(as: InboxFigure.self).map { .init(number: $0.number, label: $0.label) },
                spoken: state.lead.spoken)
            if state.showsRequests {
                requests
            }
            if state.showsInvites {
                invites
            }
            if state.showsClubInvites {
                clubInvites
            }
            if state.showsClubReports {
                clubReports
            }
            if state.showsYourClubs {
                yourClubs
            }
            if state.showsDeclined {
                declined
            }
            if state.listsComments {
                comments
            }
        }
        .openPage()
        .pullToRefresh(refreshing: state.isRefreshing) { send(InboxEvent.Retry.shared) }
    }

    @ViewBuilder private var requests: some View {
        let accounts = state.pendingRequests.elements(as: ProfileViewBasic.self)
        section(
            InboxKind(
                id: "requests", title: InboxTexts.shared.requests, shown: state.requestsShown,
                retry: { send(InboxEvent.RetryRequests.shared) }, count: accounts.count)
        ) { index in
            requestCard(accounts[index])
        } empty: {
            Text(InboxTexts.shared.noRequests).foregroundStyle(.secondary)
        } footer: {
            if (state.requests.data as? InboxPackage.InboxRequests)?.truncated == true {
                Text(InboxTexts.shared.truncated)
            }
        }
    }

    @ViewBuilder private var invites: some View {
        let invites = state.pendingInvites.elements(as: InviteView.self)
        section(
            InboxKind(
                id: "invites", title: InboxTexts.shared.invites, shown: state.invitesShown, retry: { send(InboxEvent.RetryInvites.shared) },
                count: invites.count)
        ) { index in
            inviteCard(invites[index])
        } empty: {
            EmptyView()
        } footer: {
            EmptyView()
        }
    }

    @ViewBuilder private var clubInvites: some View {
        let invites = state.pendingClubInvites.elements(as: ClubInvite.self)
        section(
            InboxKind(
                id: "clubInvites", title: InboxTexts.shared.clubInvitesTitle, shown: state.clubInvitesShown,
                retry: { send(InboxEvent.RetryClubInvites.shared) }, count: invites.count)
        ) { index in
            clubInviteCard(invites[index])
        } empty: {
            EmptyView()
        } footer: {
            EmptyView()
        }
    }

    /// The clubs the athlete moderates with open reports (clubs/club-moderation), one card each: the club's row, how many wait, and
    /// Review, the card's one prominent action.
    @ViewBuilder private var clubReports: some View {
        let waiting = state.waitingClubReports.elements(as: ClubReportsWaiting.self)
        section(
            InboxKind(
                id: "clubReports", title: InboxTexts.shared.clubReportsTitle, shown: state.clubReportsShown,
                retry: { send(InboxEvent.RetryClubReports.shared) }, count: waiting.count)
        ) { index in
            clubReportsCard(waiting[index])
        } empty: {
            EmptyView()
        } footer: {
            EmptyView()
        }
    }

    private func clubReportsCard(_ waiting: ClubReportsWaiting) -> some View {
        DecisionCard(
            enabled: true, decline: nil, primary: InboxTexts.shared.review, asks: InboxTexts.shared.clubReports(waiting: waiting),
            onDecline: {}, onPrimary: { send(InboxEvent.ReviewClub(did: waiting.club)) }
        ) {
            if let club = waiting.view {
                ClubRow(club: club, kind: .Member) { send(InboxEvent.OpenClub(did: waiting.club)) }
            } else {
                Text(InboxTexts.shared.clubName(waiting: waiting)).font(.headline)
            }
        }
    }

    /// What the athlete's clubs tell them (clubs/club-updates): a card for each club that approved their request, with Open, which finishes
    /// joining, as its one action, then their events that changed as rows of one section, folded together. It loads and fails with Latest,
    /// which says so.
    @ViewBuilder private var yourClubs: some View {
        let id = "yourClubs"
        let open = unfolded.contains(id)
        let clubs = state.yourClubs.approvedShown(open: open).elements(as: ClubViewBasic.self)
        let updates = state.yourClubs.updatesShown(open: open).elements(as: ClubEventUpdate.self)
        OpenGroup {
        } heading: {
            SectionHeader(Text(InboxClubTexts.shared.title))
        }
        ForEach(clubs, id: \.did.value) { club in
            OpenItem(divided: club.did.value != clubs.first?.did.value, banded: false) { approvedClubCard(club) }
        }
        if !updates.isEmpty {
            OpenItem(divided: !clubs.isEmpty, banded: false) {
                ForEach(updates, id: \.uri.value) { update in
                    InboxClubUpdateRow(update: update) { send(InboxEvent.OpenEvent(update: update)) }.openInsets()
                }
            }
        }
        if InboxFold.shared.offersAll(count: state.yourClubs.count, open: open) {
            showAll(state.yourClubs.count, id: id)
        }
    }

    /// "Show all 8", under a folded section's first few.
    private func showAll(_ count: Int32, id: String) -> some View {
        AppTextButton(InboxTexts.shared.showAll(count: count)) { unfolded.insert(id) }
            .frame(maxWidth: .infinity, alignment: .leading)
            .listStatusRow()
    }

    private func approvedClubCard(_ club: ClubViewBasic) -> some View {
        let open = { send(InboxEvent.OpenApprovedClub(did: club.did)) }
        return DecisionCard(
            enabled: true, decline: nil, primary: InboxClubTexts.shared.open, asks: InboxClubTexts.shared.approved, onDecline: {},
            onPrimary: open
        ) {
            ClubRow(club: club, kind: .Invite, open: open)
        }
    }

    /// One kind's cards under the kind's heading, split by hairlines, or its first load's progress or failure with Try again in
    /// their place, so one kind failing leaves the other listed (ui/content-loading).
    @ViewBuilder private func section<Card: View, Empty: View, Footer: View>(
        _ kind: InboxKind, @ViewBuilder card: @escaping (Int) -> Card, @ViewBuilder empty: () -> Empty,
        @ViewBuilder footer: () -> Footer
    ) -> some View {
        let shown = kind.shown
        let retry = kind.retry
        let count = kind.count
        let header = SectionHeader(Text(kind.title))
        let footer = footer()
        let empty = empty()
        let refresh = refreshStatus(shown, retry: retry)
        switch shown.sealedType() {
        case .progress:
            OpenGroup {
                AppProgress(small: true).frame(maxWidth: .infinity)
            } heading: {
                header
            }
        case .failure(let failure):
            OpenGroup {
                ErrorMessage(failure.value.error, layout: .row, retry: retry)
            } heading: {
                header
            }
        case .content:
            if count == 0 {
                PageGroup {
                    refresh.openQuiet()
                    empty
                } heading: {
                    header
                } footer: {
                    footer
                }
            } else {
                let open = unfolded.contains(kind.id)
                let cards = Int(InboxFold.shared.shown(count: Int32(count), open: open))
                PageGroup {
                    refresh.openQuiet()
                } heading: {
                    header
                }
                ForEach(0..<cards, id: \.self) { index in
                    OpenItem(divided: index > 0, banded: false) { card(index) }
                }
                footer.font(.footnote).foregroundStyle(.secondary).openRow()
                if InboxFold.shared.offersAll(count: Int32(count), open: open) {
                    showAll(Int32(count), id: kind.id)
                }
            }
        }
    }

    /// Over a loaded section: its own refresh's failure with Retry (unless the page says it for both), or a small spinner while it runs.
    @ViewBuilder private func refreshStatus(_ shown: ContentShown, retry: @escaping () -> Void) -> some View {
        if let error = state.sectionRefreshError(shown: shown) {
            ErrorMessage(error, layout: .row, retry: retry)
        } else if refreshing(shown), state.pageRefreshError == nil {
            AppProgress(small: true).frame(maxWidth: .infinity)
        }
    }

    private func requestCard(_ account: ProfileViewBasic) -> some View {
        DecisionCard(
            enabled: state.canAnswer(account: account), decline: decline(), primary: InboxTexts.shared.approve,
            asks: InboxTexts.shared.wantsToFollow, onDecline: { send(InboxEvent.DeclineRequest(did: account.did)) },
            onPrimary: { send(InboxEvent.Approve(did: account.did)) }
        ) {
            PersonRow(account, badge: state.badge(account: account), opens: { send(InboxEvent.OpenProfile(did: account.did)) })
        }
    }

    private func inviteCard(_ invite: InviteView) -> some View {
        DecisionCard(
            enabled: state.canAnswer(invite: invite), decline: decline(), primary: InboxTexts.shared.view,
            onDecline: { send(InboxEvent.DeclineInvite(invite: invite.uri)) }, onPrimary: { send(InboxEvent.View(invite: invite.uri)) }
        ) {
            PersonRow(
                invite.inviter, badge: state.badge(account: invite.inviter),
                opens: { send(InboxEvent.OpenProfile(did: invite.inviter.did)) })
        } asks: {
            VStack(alignment: .leading, spacing: 2) {
                Text(InboxTexts.shared.inviteTitle(invite: invite))
                Text(InboxTexts.shared.inviteSummary(invite: invite, units: stats.units)).font(.subheadline).foregroundStyle(.secondary)
            }
            .accessibilityElement(children: .combine)
        }
    }

    /// A club invite's card: the club's row (opening its page), that it invites the athlete, its message, when it lapses, then Decline
    /// and Accept, which is left out while the session predates clubs.
    private func clubInviteCard(_ invite: ClubInvite) -> some View {
        DecisionCard(
            enabled: state.canAnswer(invite: invite), decline: decline(offers: true),
            primary: state.offersClubAccept ? InboxTexts.shared.accept : nil,
            onDecline: { send(InboxEvent.DeclineClubInvite(uri: invite.uri)) },
            onPrimary: { send(InboxEvent.AcceptClubInvite(uri: invite.uri)) }
        ) {
            ClubRow(club: invite.club, kind: .Invite) { send(InboxEvent.OpenClub(did: invite.club.did)) }
        } asks: {
            VStack(alignment: .leading, spacing: 2) {
                Text(InboxTexts.shared.clubInviteAsks)
                if let message = InboxTexts.shared.clubInviteMessage(invite: invite) {
                    Text(message).font(.subheadline)
                }
                if let expiry = InboxTexts.shared.clubInviteExpiry(invite: invite, zone: clock.kotlinZone) {
                    Text(expiry).font(.subheadline).foregroundStyle(.secondary)
                }
            }
            .accessibilityElement(children: .combine)
        }
    }

    /// A card's Decline, left out while the session can't decline (`offers`, the page's rule unless given).
    private func decline(offers: Bool? = nil) -> (any AppText)? {
        (offers ?? state.offersDecline) ? InboxTexts.shared.decline : nil
    }

    /// Every kind's declined ones, folded with how many it holds: a declined request with Approve, a declined invite with View, a declined
    /// club invite with Accept, each kind under its note.
    private var declined: some View {
        let accounts = state.declinedRequests.elements(as: ProfileViewBasic.self)
        let invites = state.declinedInvites.elements(as: InviteView.self)
        let clubInvites = state.declinedClubInvites.elements(as: ClubInvite.self)
        return OpenGroup {
            DisclosureGroup(isExpanded: $declinedOpen) {
                if !accounts.isEmpty {
                    Text(InboxTexts.shared.declinedRequestsNote).font(.footnote).foregroundStyle(.secondary).openQuiet()
                    ForEach(accounts, id: \.did.value) { account in
                        PersonRow(account, opens: { send(InboxEvent.OpenProfile(did: account.did)) }) {
                            AppSecondaryButton(InboxTexts.shared.approve, small: true) { send(InboxEvent.Approve(did: account.did)) }
                                .disabled(!state.canAnswer(account: account))
                        }
                    }
                }
                if !invites.isEmpty {
                    Text(InboxTexts.shared.declinedInvitesNote).font(.footnote).foregroundStyle(.secondary).openQuiet()
                    ForEach(invites, id: \.uri.value) { invite in
                        PersonRow(
                            invite.inviter, activity: InboxTexts.shared.inviteTitle(invite: invite),
                            opens: { send(InboxEvent.OpenProfile(did: invite.inviter.did)) }
                        ) {
                            AppSecondaryButton(InboxTexts.shared.view, small: true) { send(InboxEvent.View(invite: invite.uri)) }
                        }
                    }
                }
                if !clubInvites.isEmpty {
                    Text(InboxTexts.shared.declinedClubInvitesNote).font(.footnote).foregroundStyle(.secondary).openQuiet()
                    ForEach(clubInvites, id: \.uri) { invite in
                        ClubRow(club: invite.club, kind: .Invite, open: { send(InboxEvent.OpenClub(did: invite.club.did)) }) {
                            if state.offersClubAccept {
                                AppSecondaryButton(InboxTexts.shared.accept, small: true) {
                                    send(InboxEvent.AcceptClubInvite(uri: invite.uri))
                                }
                                .disabled(!state.canAnswer(invite: invite))
                            }
                        }
                    }
                }
            } label: {
                Text(InboxTexts.shared.declined(count: Int32(state.declinedCount)))
            }
        }
    }

    /// What was said to the athlete and what others did, newest first: a page at a time as rows of one section, or that nothing has been yet.
    @ViewBuilder private var comments: some View {
        let retry = { send(InboxEvent.RetryComments.shared) }
        if let error = state.commentsRefreshError {
            ErrorMessage(error, layout: .row, retry: retry).listStatusRow()
        }
        PagedRows(
            state.comments, items: state.listedComments, errorKind: .LoadInboxComments, id: { InboxTexts.shared.id(item: $0) },
            retry: retry,
            loadMore: { send(InboxEvent.LoadMoreComments.shared) }, rows: true, showsRefresh: false
        ) {
            SectionHeader(Text(InboxTexts.shared.comments))
        } row: { item in
            InboxCommentRow(item: item, viewer: state.viewer) { send(InboxEvent.OpenComment(item: item)) }
        } empty: {
            Text(InboxTexts.shared.noComments).foregroundStyle(.secondary)
        }
    }

    private func send(_ event: any InboxEvent) {
        state.eventSink(event)
    }
}

/// Something that reached the athlete (graph/inbox-updates, graph/inbox-reactions; DESIGN.md "Inbox"), as the shared `InboxCommentRow`:
/// who wrote it, or did it last, and why it's here, a dot before that while it's new, up to two lines of its words if it has any, then
/// where it was written, or what was liked or joined, and when. The whole row opens that, and reads as one element (Kotlin's `InboxTexts.spoken`).
private struct InboxCommentRow: View {
    let item: NotificationItem
    let viewer: Did
    let open: () -> Void
    @Environment(\.clock) private var clock

    var body: some View {
        let texts = InboxTexts.shared
        let opens = texts.opens(item: item)
        Button(action: open) {
            HStack(alignment: .top, spacing: 12) {
                picture
                VStack(alignment: .leading, spacing: 2) {
                    InboxSentence(
                        sentence: AppStrings.string(texts.why(item: item)), name: AppStrings.string(texts.writer(item: item)),
                        isNew: item.isNew == true)
                    NoticeChips(notices: texts.notices(item: item).elements())
                    let words = texts.words(item: item, viewer: viewer)
                    if !words.text.isEmpty {
                        CutMentionedText(text: words, lines: 2)
                    }
                    if let line = texts.threadLine(item: item, viewer: viewer, now: clock.now, zone: clock.kotlinZone) {
                        InboxThreadLineView(thread: AppStrings.string(line.thread), rest: clock.string(line.clubAndTime))
                    } else {
                        Text(verbatim: clock.string(texts.line(item: item, viewer: viewer, now: clock.now, zone: clock.kotlinZone)))
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .allowsHitTesting(opens)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(
            Text(verbatim: clock.string(texts.spoken(item: item, viewer: viewer, now: clock.now, zone: clock.kotlinZone)))
        )
        .accessibilityAddTraits(opens ? .isButton : [])
        .accessibilityAction { if opens { open() } }
        // From the avatar's edge, where the system would start it at the initial inside it.
        .alignmentGuide(.listRowSeparatorLeading) { $0[.leading] }
    }

    /// The picture of whoever wrote it or did it last, a club's square one for the club's own words.
    @ViewBuilder private var picture: some View {
        let author = InboxTexts.shared.author(item: item)
        let name = AppStrings.string(InboxTexts.shared.writer(item: item))
        if InboxTexts.shared.isClubs(item: item) {
            ClubAvatar(did: author.did.value, name: name, avatar: author.avatar)
        } else {
            Avatar(account: author, name: name)
        }
    }
}

/// An event of the athlete's that changed (clubs/club-updates), as the shared `ClubUpdateRow`: the club's square picture, what happened, a
/// dot before that while it's new, the event with when it starts, and the event page's own badge for it. The whole row opens the event, and
/// reads as one element (Kotlin's `InboxClubTexts.spoken`).
private struct InboxClubUpdateRow: View {
    let update: ClubEventUpdate
    let open: () -> Void
    @Environment(\.clock) private var clock

    var body: some View {
        let texts = InboxClubTexts.shared
        let club = AppStrings.string(texts.club(update: update))
        Button(action: open) {
            HStack(alignment: .top, spacing: 12) {
                ClubAvatar(did: update.club.value, name: club, avatar: update.clubAvatar)
                VStack(alignment: .leading, spacing: 2) {
                    InboxSentence(sentence: AppStrings.string(texts.what(update: update)), name: club, isNew: update.isNew == true)
                    Text(verbatim: clock.string(texts.line(update: update, now: clock.now, zone: clock.kotlinZone)))
                        .font(.footnote)
                        .foregroundStyle(.secondary)
                    if let status = texts.status(update: update) {
                        StatusBadge(mark: status).padding(.top, 4)
                    }
                    if let answer = texts.answer(update: update) {
                        MarkBadge(text: answer).padding(.top, 4)
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: clock.string(texts.spoken(update: update, now: clock.now, zone: clock.kotlinZone))))
        .accessibilityAddTraits(.isButton)
        .accessibilityAction(.default, open)
        // From the picture's edge, as the rows of Latest are.
        .alignmentGuide(.listRowSeparatorLeading) { $0[.leading] }
    }
}

/// Why a row is there ("Carol mentioned you"), `name` set apart wherever the language puts it, after a dot while it's new.
private struct InboxSentence: View {
    let sentence: String
    let name: String
    let isNew: Bool

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 6) {
            if isNew { UnreadDot() }
            Text(AttributedString(sentence, emphasizing: name, AttributeContainer().font(.body.weight(.semibold))))
        }
    }
}

/// Where something said in a club's thread is: the thread, then the club and the time, which are never cut. Too long for the row, the
/// thread ends in an ellipsis; where that would leave it hardly any letters, as in large text, the club and the time go under it.
private struct InboxThreadLineView: View {
    let thread: String
    let rest: String
    /// The least a cut thread keeps on its line: "In Saturday…".
    @ScaledMetric(relativeTo: .footnote) private var least: CGFloat = 78

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(spacing: 0) {
                title
                after
            }
            HStack(spacing: 0) {
                title.frame(minWidth: least, idealWidth: least, alignment: .leading)
                after
            }
            VStack(alignment: .leading, spacing: 0) {
                title
                // Its lines at its own height: the fit offers it only one line's, which would cut the time.
                Text(verbatim: rest).fixedSize(horizontal: false, vertical: true)
            }
        }
        .font(.footnote)
        .foregroundStyle(.secondary)
    }

    private var title: some View { Text(verbatim: thread).lineLimit(1) }
    private var after: some View { Text(verbatim: " · \(rest)").lineLimit(1).fixedSize() }
}

/// One kind of what the Inbox holds, as a section shows it: its heading, how its load stands, its retry and how many cards it has.
private struct InboxKind {
    let id: String
    let title: any AppText
    let shown: ContentShown
    let retry: () -> Void
    let count: Int
}

#if DEBUG
    #Preview("Inbox") {
        SamplePages(Samples.inbox) { state in NavigationStack { InboxView(state: state) } }
    }

    #Preview("Invites only, nothing waiting, failures") {
        SamplePages(Samples.inboxVariants) { state in NavigationStack { InboxView(state: state) } }
    }
#endif
