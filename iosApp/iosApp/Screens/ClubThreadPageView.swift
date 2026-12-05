import SwiftUI

/// A club thread's page (clubs/club-discussions "The thread page"), drawn from the states `ClubThreadPresenter` publishes, as the shared
/// page lays it out: the body (the Pin icon and Announcement badge, the title, the author and when it was posted, the text, the photos),
/// what it shares or "Unavailable" and its like, then its comments with the shared comments block (`CommentsSection`) and, for members,
/// the field at the foot; a non-member's comments are read-only (`CommentsState.readOnly`), with no field, Reply or like. The bar's menu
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
                        SidePaneStack {
                            threadsPane
                        } main: {
                            ClubThreadBody(page: page, state: state).frame(maxWidth: 720)
                        }
                        .background(Color(.systemGroupedBackground))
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
        // The thread's title heads its body, so the bar names nothing over it.
        .pageTitle(Text(verbatim: "")) {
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
            Section {
            } header: {
                SectionHeader(.clubThreadsHeading)
            }
            ForEach(threads, id: \.uri.value) { thread in
                Section {
                    ClubThreadRow(
                        thread: thread, isNew: false, selected: state.isOpen(thread: thread),
                        shown: ClubLabels.shared.shown(thread: thread, viewer: state.page?.viewerDid.value ?? ""),
                        clubName: state.page?.clubName ?? ""
                    ) {
                        state.eventSink(ClubThreadEvent.OpenThread(uri: thread.uri.value))
                    }
                }
            }
        }
        .listStyle(.insetGrouped)
        .cardSpacing()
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
        let list = CommentsSection(state: page.comments, reporting: state.reporting) {
            RefreshStatusView(state: state.content, errorKind: .LoadClubThread) { send(ClubThreadEvent.Retry.shared) }
                .listStatusRow()
            thread
            if page.shown == .Whole {
                shared
            }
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
        if page.comments.readOnly {
            list
        } else {
            list.commentComposer(page.comments, focused: $fieldFocused)
        }
    }

    /// The thread: what failed, the author's notice of the club's action, then the thread whole, or in its place the dashed placeholder
    /// (taken down) or the collapse whose Show opens it (hidden; clubs/club-moderation).
    @ViewBuilder private var thread: some View {
        // The author's notice is a card of its own over the thread.
        if let notice = page.notice {
            Section {
                ModerationNoticeView(notice: notice) { send(ClubThreadEvent.Appeal.shared) }.padding(.vertical, 4)
            }
        }
        if page.shown == .TakenDown {
            if let error = page.error {
                Section { ErrorMessage(error, layout: .row) }
            }
            // Nothing of what it said, in a dashed outline of the card's shape.
            Section {
                TakenDownPlaceholder(text: page.takenDownLine, inRow: true)
            }
        } else {
            Section {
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
                .padding(.vertical, 4)
            }
        }
    }

    /// The thread whole: the pin's sign-in, the Pin icon and badge, the title, author and time, the text and the photos.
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
            if thread.pin != nil {
                HStack(spacing: 8) {
                    Image(.pin).foregroundStyle(.secondary).accessibilityLabel(Text(texts.pinned))
                    if let badge = texts.badge(thread: thread) {
                        MarkBadge(text: badge)
                    }
                }
            }
            Text(verbatim: thread.title).font(.title2.weight(.semibold))
            Button {
                send(ClubThreadEvent.OpenProfile(did: thread.author.did.value))
            } label: {
                HStack(spacing: 8) {
                    Avatar(url: thread.author.avatar, name: AppPackage.getShownName(thread.author), size: 28)
                    clock.text(texts.posted(thread: thread, now: clock.now, zone: clock.kotlinZone))
                        .foregroundStyle(.secondary)
                }
            }
            .buttonStyle(.plain)
            if let text = thread.text {
                Text(verbatim: text)
            }
            ForEach(Array(page.photos.enumerated()), id: \.offset) { _, photo in
                Color(.secondarySystemFill)
                    .aspectRatio(CGFloat(photo.ratio), contentMode: .fit)
                    .overlay { RemoteImage(photo.url) { Color(.secondarySystemFill) } }
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .accessibilityElement()
                    .accessibilityLabel(photo.alt ?? "")
                    .accessibilityAddTraits(.isImage)
                    .accessibilityHidden(photo.alt == nil)
            }
        }
    }

    /// What the thread shares, opening it, or "Unavailable" for one the viewer may not see; then its like and count.
    @ViewBuilder private var shared: some View {
        let texts = ClubDiscussionTexts.shared
        let likes = texts.likes(thread: page.thread)
        if page.thread.embed != nil || page.offersLike || likes != nil {
            Section {
                if let embed = page.thread.embed {
                    let kind = texts.embedKind(embed: embed)
                    let label = VStack(alignment: .leading, spacing: 2) {
                        if let kind {
                            Text(kind).font(.footnote).foregroundStyle(.secondary)
                        }
                        Text(texts.embed(embed: embed)).foregroundStyle(kind == nil ? .secondary : .primary)
                    }
                    if kind != nil {
                        AppListRow(opens: { send(ClubThreadEvent.OpenEmbed.shared) }) { label }
                    } else {
                        label
                    }
                }
                if page.offersLike || likes != nil {
                    HStack(spacing: 8) {
                        if page.offersLike {
                            LikeButton(liked: page.liked, label: texts.likeLabel(liked: page.liked)) {
                                send(ClubThreadEvent.Like.shared)
                            }
                        }
                        if let likes {
                            Text(likes).foregroundStyle(.secondary)
                        }
                    }
                }
            }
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
