import SwiftUI

/// A club thread's page (clubs/club-discussions "The thread page", redesign-club-page D6), drawn from the states `ClubThreadPresenter`
/// publishes, as the shared page lays it out: the post (the author's person line with their role's badge, the Pin icon and Announcement badge, the title,
/// the text, the photos, what it shares or "Unavailable", and its action row, `CardActionRow`), then its replies
/// with the shared comments block (`CommentsSection`) and, for members, the field at the foot reading "Reply to Carol's thread"; a non-member's comments are read-only (`CommentsState.readOnly`), with no field, Reply or like. The bar's menu
/// offers Pin, Mark as announcement and Unpin to owners and admins and Delete to the author, which asks first. Once a side pane fits
/// (`SidePane`), the club's threads stay in a 400-point pane beside it, the open one marked. A thread the AppView doesn't serve the
/// viewer says it isn't here. Named `ClubThreadPageView`, since `ClubThreadView` is the lexicon's thread and `ClubThreadPage` Kotlin's
/// loaded page. Every word and condition is Kotlin's (`ClubDiscussionTexts`, `ClubThreadPage`'s getters).
struct ClubThreadPageView: View {
    let state: ClubThreadState
    @State private var size: CGSize = .zero

    var body: some View {
        Group {
            if state.notFound {
                EmptyMessage(.clubThreadNotFound, fillsPage: true, lines: .leading)
            } else {
                ContentStateView(state.content, as: ClubThreadPage.self, errorKind: .LoadClubThread, retry: retry) { page in
                    if SidePane.fits(size) {
                        SidePaneStack(divided: false) {
                            threadsPane
                        } main: {
                            ClubThreadBody(page: page, state: state)
                        }
                    } else {
                        ClubThreadBody(page: page, state: state)
                    }
                }
            }
        }
        .onGeometryChange(for: CGSize.self) {
            $0.size
        } action: {
            size = $0
        }
        // The bar says where the thread lives; its own title heads the post.
        .pageTitle(Text(.clubTabDiscussions)) {
            if let page = state.page, !state.notFound {
                ClubThreadMenu(page: page) { state.eventSink($0) }
            }
        }
        .reporting(state.reporting)
        // The author's appeal of the club's action (clubs/club-moderation).
        .sheet(isPresented: .shown(state.page?.appealing == true) { state.eventSink(ClubThreadEvent.CloseAppeal.shared) }) {
            ClubAppealSheet(state: state, sending: state.page?.sendingAppeal == true)
        }
    }

    /// The club's threads beside the open one, the open one marked.
    private var threadsPane: some View {
        let threads = state.threadItems
        return List {
            OpenGroup(top: 12) {
                if let error = state.threadsError {
                    ErrorMessage(error, layout: .row) { state.eventSink(ClubThreadEvent.RetryThreads.shared) }
                        .openQuiet()
                }
                ForEach(threads, id: \.uri.value) { thread in
                    ClubThreadRow(
                        thread: thread, isNew: false, selected: state.isOpen(thread: thread),
                        shown: ClubLabels.shared.shown(thread: thread, viewer: state.page?.viewerDid.value ?? ""),
                        clubName: state.page?.clubName ?? ""
                    ) {
                        state.eventSink(ClubThreadEvent.OpenThread(uri: thread.uri.value))
                    }
                }
            } heading: {
                SectionHeader(.clubThreadsHeading)
            }
        }
        .openPage(edges: OpenEdges())
    }

    private func retry() {
        state.eventSink(ClubThreadEvent.Retry.shared)
    }
}

/// The loaded thread and its comments, as one list: its comments' paging and confirmations hang on it (`CommentsSection`), and a member's
/// field sits at its foot.
private struct ClubThreadBody: View {
    let page: ClubThreadPage
    let state: ClubThreadState
    @FocusState private var fieldFocused: Bool
    @Environment(\.clock) private var clock

    var body: some View {
        let list = CommentsSection(
            state: page.comments, reporting: state.reporting, heading: ClubPageTexts.shared.repliesHeading(comments: page.comments)
        ) {
            RefreshStatusView(state: state.content, errorKind: .LoadClubThread) { send(ClubThreadEvent.Retry.shared) }
                .listStatusRow()
            if let error = state.clubError {
                ErrorMessage(error, layout: .row) { send(ClubThreadEvent.Retry.shared) }
                    .listStatusRow()
            }
            thread
        }
        .alert(
            Text(.clubThreadDeleteQuestion), isPresented: .shown(page.confirmDelete) { send(ClubThreadEvent.DismissDelete.shared) }
        ) {
            Button(role: .destructive) {
                send(ClubThreadEvent.ConfirmDelete.shared)
            } label: {
                Text(.clubThreadDelete)
            }
            Button(role: .cancel) {
            } label: {
                Text(.actionCancel)
            }
        } message: {
            Text(.clubThreadDeleteDetail)
        }
        if page.comments.readOnly && page.comments.undoDelete == nil {
            list
        } else {
            list.commentComposer(page.comments, focused: $fieldFocused, hint: ClubPageTexts.shared.replyHint(thread: page.thread))
        }
    }

    /// The thread: what failed, the author's notice of the club's action, then the thread whole, or in its place the dashed placeholder
    /// (taken down) or the collapse whose Show opens it (hidden; clubs/club-moderation).
    @ViewBuilder private var thread: some View {
        // The author's notice is a tile of its own over the thread.
        if let notice = page.notice {
            ModerationNoticeView(notice: notice) { send(ClubThreadEvent.Appeal.shared) }.openRow(top: 12)
        }
        if page.shown == .TakenDown {
            if let error = page.error {
                ErrorMessage(error, layout: .row).listStatusRow()
            }
            // Nothing of what it said, in a dashed outline.
            TakenDownPlaceholder(text: page.takenDownLine).openRow(top: 12)
        } else {
            OpenGroup(top: page.notice == nil ? 12 : PageRhythm.groupGap) {
                VStack(alignment: .leading, spacing: 12) {
                    if let error = page.error {
                        ErrorMessage(error)
                    }
                    if page.shown == .Hidden {
                        HiddenCollapse { send(ClubThreadEvent.ShowHidden.shared) }
                    } else {
                        whole
                    }
                }
                .openInsets(vertical: 0)
                .openQuiet()
            }
        }
    }

    /// The post's content: the pin's sign-in, the author's person line (opening their profile) with the Pin icon and badge, the
    /// title, the text, the photos, what it shares, then the like and reply counts.
    @ViewBuilder private var whole: some View {
        let texts = ClubDiscussionTexts.shared
        let thread = page.thread
        Group {
            if page.pinNeedsClubSignIn {
                VStack(alignment: .leading, spacing: 4) {
                    Text(.clubThreadPinSignIn).foregroundStyle(.secondary)
                    AppTextButton(ClubSettingsTexts.shared.signIn(signingIn: page.signingInAsClub)) {
                        send(ClubThreadEvent.SignInAsClub.shared)
                    }
                    .disabled(page.signingInAsClub)
                }
            }
            HStack(spacing: 12) {
                Button {
                    send(ClubThreadEvent.OpenProfile(did: thread.author.did.value))
                } label: {
                    HStack(spacing: 12) {
                        Avatar(account: thread.author, name: AppStrings.string(LabelText.shared.name(account: thread.author)))
                            .accessibilityHidden(true)
                        VStack(alignment: .leading, spacing: 2) {
                            HStack(spacing: 8) {
                                Text(verbatim: AppStrings.string(LabelText.shared.name(account: thread.author))).font(
                                    .body.weight(.semibold)
                                ).lineLimit(1)
                                if let role = page.authorRole {
                                    MarkBadge(text: role)
                                }
                            }
                            clock.text(CommentsTexts.shared.posted(at: thread.createdAt, now: clock.now, zone: clock.kotlinZone))
                                .font(.footnote)
                                .foregroundStyle(.secondary)
                        }
                    }
                    .accessibilityElement(children: .combine)
                }
                .buttonStyle(.plain)
                .frame(maxWidth: .infinity, alignment: .leading)
                if thread.pin != nil {
                    Image(.pin).foregroundStyle(.secondary).accessibilityLabel(Text(texts.pinned))
                }
                if let badge = texts.badge(thread: thread) {
                    MarkBadge(text: badge)
                }
            }
            Text(verbatim: thread.title).font(.title2.weight(.semibold)).accessibilityAddTraits(.isHeader).selectable()
            if let text = page.text {
                MentionedText(text: text, selectable: true) { send(ClubThreadEvent.OpenMention(target: $0)) }
            }
            ForEach(Array(page.photos.enumerated()), id: \.offset) { _, photo in
                Color(.secondarySystemFill)
                    .aspectRatio(CGFloat(photo.ratio), contentMode: .fit)
                    .overlay { RemoteImage(photo.url) { Color(.secondarySystemFill) } }
                    .tileShape()
                    .accessibilityElement()
                    .accessibilityLabel(photo.alt ?? "")
                    .accessibilityAddTraits(.isImage)
                    .accessibilityHidden(photo.alt == nil)
            }
            if let embed = thread.embed {
                embedCard(embed)
            }
            CardActionRow(
                like: .like(
                    count: CommentsTexts.shared.likes(count: thread.likeCount), label: CommentsTexts.shared.like, liked: page.liked,
                    toggle: page.offersLike ? { send(ClubThreadEvent.Like.shared) } : nil),
                comment: CardAction(
                    icon: .comment, count: ClubPageTexts.shared.replies(comments: page.comments),
                    label: ClubPageTexts.shared.repliesLabel, action: nil)
            )
        }
    }

    /// What the thread shares as a card that opens it, or "Unavailable" for one the viewer may not see.
    @ViewBuilder private func embedCard(_ embed: ClubThreadEmbedView) -> some View {
        let texts = ClubDiscussionTexts.shared
        let kind = texts.embedKind(embed: embed)
        let label = VStack(alignment: .leading, spacing: 2) {
            if let kind {
                Text(kind).font(.footnote).foregroundStyle(.secondary)
            }
            Text(texts.embed(embed: embed)).foregroundStyle(kind == nil ? .secondary : .primary)
        }
        .insetTile()
        if kind != nil {
            Button {
                send(ClubThreadEvent.OpenEmbed.shared)
            } label: {
                label.contentShape(Rectangle())
            }
            .buttonStyle(.plain)
        } else {
            label
        }
    }

    private func send(_ event: any ClubThreadEvent) {
        state.eventSink(event)
    }
}

/// The bar's "…" menu, when the viewer may do anything to the thread: its items as Kotlin offers them, in order; Delete asks first.
private struct ClubThreadMenu: View {
    let page: ClubThreadPage
    let send: (any ClubThreadEvent) -> Void

    var body: some View {
        let options = page.menuOptions.elements(as: ClubThreadMenuOption.self)
        if !options.isEmpty {
            Menu {
                ForEach(Array(options.enumerated()), id: \.offset) { _, option in
                    Button(role: option.destructive ? .destructive : nil) {
                        send(option.event)
                    } label: {
                        Text(option.label)
                    }
                }
            } label: {
                AppIconLabel(.more)
            }
            .disabled(page.acting)
            .accessibilityLabel(Text(.clubThreadMenu))
        }
    }
}

#if DEBUG
    #Preview("Thread") {
        SamplePages(Samples.clubThread.merging(Samples.clubThreadVariants) { a, _ in a }) { state in
            NavigationStack { ClubThreadPageView(state: state) }
        }
        .environment(\.clock, Samples.clock)
    }
#endif
