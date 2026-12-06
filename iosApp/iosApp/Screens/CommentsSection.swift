import SwiftUI

/// A subject's comments (feed/comments) as sections of a native `List`, in the order and words of the shared list, all Kotlin's
/// (`CommentsTexts.rows`): the count, then each thread a section of the inset grouped list, so the system draws it as the shared list's
/// thread card: its comment or "Comment unavailable", its replies indented past the comment's avatar with hairlines from there, the
/// viewer's just-sent replies and "View n more replies"; the viewer's just-sent comments, each a section of its own; hidden comments
/// dimmed with their note, Reply, the like, and a menu whose Delete and Block author ask first; then the next page's progress or failure.
/// The field is `CommentComposer`, at the Comments screen's foot. It is the screen's whole `List`, with the screen's own `top` rows over
/// the count, so its paging and confirmations hang on the list rather than on a section that may be empty or scrolled away.
///
/// It asks for the next page once a row of one of the last five threads, a just-sent comment or the rows after them shows, as the shared
/// list does. Given the page's `Reporting`, others' comments offer Report where a labeler is configured, sending the comment's
/// `ReportingEvent.Open` that Kotlin builds (`Reporting.reportComment`); the page shows the sheet (`reporting(_:)`). Without one they
/// offer no Report.
struct CommentsSection<Top: View>: View {
    let state: CommentsState
    let reporting: Reporting?
    let heading: (any AppText)?
    @ViewBuilder let top: () -> Top
    @State private var onScreen: Set<String> = []
    @State private var confirming: Confirmation?

    init(state: CommentsState, reporting: Reporting? = nil, heading: (any AppText)? = nil, @ViewBuilder top: @escaping () -> Top) {
        self.state = state
        self.reporting = reporting
        self.heading = heading
        self.top = top
    }

    /// A chosen item that asks first, with what it asks (`CommentsTexts.confirmation`).
    private struct Confirmation {
        let item: CommentMenuItem
        let texts: CommentConfirmation
    }

    var body: some View {
        let rows = CommentsTexts.shared.rows(state: state, reportAvailable: reporting?.available ?? false).elements(as: CommentRow.self)
        let wantsMore = CommentsTexts.shared.wantsMore(shown: Array(onScreen), state: state)
        List {
            top()
            // The screen's bar already says they're comments; the header over the threads counts them, or is the page's own.
            Section {
            } header: {
                SectionHeader(heading ?? CommentsTexts.shared.count(state: state))
            }
            ForEach(CommentThreads.of(rows), id: \.key) { thread in
                Section {
                    ForEach(thread.rows, id: \.key) { row in
                        CommentRowView(row: row, send: send) { item, author in choose(item, row: row, author: author) }
                            .padding(.leading, row.isReply ? CommentThreads.replyIndent : 0)
                            // The hairlines between a thread's rows start where its replies do.
                            .alignmentGuide(.listRowSeparatorLeading) { _ in CommentThreads.replyIndent }
                            .onAppear { onScreen.insert(row.key) }
                            .onDisappear { onScreen.remove(row.key) }
                    }
                }
            }
            loading
                .onAppear { onScreen.insert(CommentsTexts.shared.LOADING_KEY) }
                .onDisappear { onScreen.remove(CommentsTexts.shared.LOADING_KEY) }
        }
        .listStyle(.insetGrouped)
        .cardSpacing()
        .onChange(of: wantsMore, initial: true) { _, wants in
            if wants { send(CommentEvent.LoadMore.shared) }
        }
        .alert(
            confirmTitle, isPresented: .shown(confirming != nil) { confirming = nil }, presenting: confirming
        ) { confirmation in
            Button(role: .destructive) {
                if let event = confirmation.item.event() { send(event) }
            } label: {
                Text(confirmation.texts.confirm)
            }
            Button(role: .cancel) {
            } label: {
                Text(CommentsTexts.shared.cancel)
            }
        } message: { confirmation in
            Text(confirmation.texts.message)
        }
    }

    private var confirmTitle: Text {
        guard let confirming else { return Text(verbatim: "") }
        return Text(confirming.texts.title)
    }

    @ViewBuilder private var loading: some View {
        if let failure = CommentsTexts.shared.loadFailure(state: state) {
            ErrorMessage(failure, layout: .row) { send(CommentEvent.Retry.shared) }.listStatusRow()
        } else if CommentsTexts.shared.loading(state: state) {
            AppProgress(small: true).frame(maxWidth: .infinity).listStatusRow()
        }
    }

    /// The author as the report sheet names them, as the shared list does: their display name, else their `@handle`.
    private static func reportName(_ author: ProfileViewBasic) -> String {
        AppStrings.string(LabelText.shared.shownName(account: author))
    }

    private func choose(_ item: CommentMenuItem, row: CommentRow, author: any AppText) {
        if item.action == .Report {
            if let reporting, let comment = row.comment {
                reporting.eventSink(reporting.reportComment(comment: comment, authorName: Self.reportName(comment.author)))
            }
        } else if let texts = CommentsTexts.shared.confirmation(action: item.action, author: author) {
            confirming = Confirmation(item: item, texts: texts)
        } else if let event = item.event() {
            send(event)
        }
    }

    private func send(_ event: any CommentEvent) {
        state.eventSink(event)
    }
}

/// The comment list's rows grouped as the shared list's thread cards: a top-level row (a comment, its placeholder or a just-sent comment)
/// starts a thread, and the replies, just-sent replies and More replies under it join it.
struct CommentThreads {
    let key: String
    let rows: [CommentRow]

    /// How far replies are indented under their thread's comment: past its avatar, so they start in line with its text.
    nonisolated static let replyIndent: CGFloat = 40

    static func of(_ rows: [CommentRow]) -> [CommentThreads] {
        var threads: [CommentThreads] = []
        for row in rows {
            if row.isReply, let last = threads.popLast() {
                threads.append(CommentThreads(key: last.key, rows: last.rows + [row]))
            } else {
                threads.append(CommentThreads(key: row.key, rows: [row]))
            }
        }
        return threads
    }
}

/// One row of the comment list: a comment with its author, notices, text, hidden note, Reply and menu; the placeholder for one that
/// isn't listed; or a thread's "View more replies", its progress or why its replies couldn't load.
struct CommentRowView: View {
    let row: CommentRow
    let send: (any CommentEvent) -> Void
    let choose: (CommentMenuItem, any AppText) -> Void

    var body: some View {
        switch row.kind {
        case .Unavailable:
            Text(CommentsTexts.shared.unavailable).italic().foregroundStyle(.secondary)
        case .MoreReplies:
            more
        default:
            comment
        }
    }

    @ViewBuilder private var more: some View {
        let load = { send(CommentEvent.LoadMoreReplies(thread: row.uri)) }
        if row.repliesLoading {
            AppProgress(small: true)
        } else if let error = row.repliesError {
            ErrorMessage(error, layout: .row, retry: load)
        } else if let more = row.more {
            AppTextButton(more, action: load).font(.footnote)
        }
    }

    private var comment: some View {
        let author = row.author ?? AppText.Companion.shared.written(text: "")
        return HStack(alignment: .top, spacing: 8) {
            Avatar(url: row.comment?.author.avatar, name: AppStrings.string(author), size: row.isReply ? 24 : 32)
                .blur(radius: Self.avatarBlurred(row) ? 6 : 0)
                .opacity(row.hidden ? 0.55 : 1)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 4) {
                CommentAuthorLine(author: Text(author)) { row.posted(now: $0.now, zone: $0.kotlinZone) }
                notices
                if let text = row.text {
                    Text(verbatim: text)
                }
                if let note = row.hiddenNote {
                    Text(note).font(.caption).foregroundStyle(.secondary)
                }
                if row.offersReply || row.offersLike || row.likeCount > 0 {
                    HStack(spacing: 16) {
                        if row.offersReply {
                            AppTextButton(CommentsTexts.shared.label(action: .Reply)) {
                                send(CommentEvent.ReplyTo(uri: row.uri))
                            }
                            .font(.footnote)
                        }
                        likes
                    }
                }
            }
            .opacity(row.hidden ? 0.55 : 1)
            .frame(maxWidth: .infinity, alignment: .leading)
            menu(author)
        }
    }

    /// The like button (filled in the like colour once liked) and the count after it (feed/comment-likes); on the viewer's own comment,
    /// which can't be liked, the icon and count alone.
    @ViewBuilder private var likes: some View {
        HStack(spacing: 4) {
            if row.offersLike {
                LikeButton(liked: row.liked, label: row.likeLabel, compact: true) {
                    send(CommentEvent.Like(uri: row.uri))
                }
            } else if row.likeCount > 0 {
                Image(.like).likeTint(row.liked).accessibilityHidden(true)
            }
            if let number = row.likeNumber {
                Text(verbatim: number).foregroundStyle(.secondary).accessibilityLabel(Text(row.likeCountText))
            }
        }
        .font(.footnote)
    }

    /// The author's labels blur their avatar, as everywhere it shows.
    private static func avatarBlurred(_ row: CommentRow) -> Bool {
        guard let author = row.comment?.author else { return false }
        return ModerationDecision.Companion.shared.mediaOf(labels: nil, authorLabels: author.labels) != nil
    }

    @ViewBuilder private var notices: some View {
        let notices = row.notices.elements(as: NoticeText.self)
        ForEach(Array(notices.enumerated()), id: \.offset) { _, notice in
            NoticeChip(notice: notice)
        }
    }

    @ViewBuilder private func menu(_ author: any AppText) -> some View {
        let items = row.menu.elements(as: CommentMenuItem.self)
        if !items.isEmpty {
            Menu {
                ForEach(Array(items.enumerated()), id: \.offset) { _, item in
                    Button(role: item.destructive ? .destructive : nil) {
                        choose(item, author)
                    } label: {
                        Text(item.label)
                    }
                }
            } label: {
                AppIconLabel(.more)
            }
            .accessibilityLabel(Text(CommentsTexts.shared.more))
        }
    }
}

/// A comment's author and, after them, when it was written (`posted`, Kotlin's `CommentsTexts.posted`: "5 minutes ago" today, "Yesterday at
/// 6:12 PM" before), on the environment's clock, so previews and snapshots fix it. The name gives way first.
struct CommentAuthorLine: View {
    let author: Text
    let posted: (ShownClock) -> (any AppText)?
    @Environment(\.clock) private var clock

    var body: some View {
        HStack(alignment: .firstTextBaseline, spacing: 6) {
            author.font(.subheadline.weight(.semibold)).lineLimit(1)
            if let posted = posted(clock) {
                clock.text(posted).font(.footnote).foregroundStyle(.secondary).lineLimit(1).layoutPriority(1)
            }
        }
    }
}
