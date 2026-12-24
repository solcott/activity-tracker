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
    /// The row the page was opened at, kept once it's been scrolled to, and how strongly it is lit.
    @State private var landing: String?
    @State private var light = 0.0
    /// While the list is on its way to that row, so the page keeps its spinner and never shows its top first.
    @State private var isLanding = false
    @AccessibilityFocusState private var spoken: String?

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
        ScrollViewReader { proxy in
            list
                .onChange(of: CommentsTexts.shared.landingKey(state: state), initial: true) { _, key in
                    guard let key else { return }
                    landing = key
                    light = 1
                    // In the first thread it's there from the start.
                    isLanding = CommentsTexts.shared.landingThread(state: state) != 0
                }
                .opacity(isLanding ? 0 : 1)
                .overlay { if isLanding { AppProgress() } }
                .task(id: landing) { await land(proxy) }
        }
    }

    /// Opens the list at the comment it was opened at (feed/comments), a quarter of the way down so what comes before it shows above: tried
    /// again while the rows around it are laid out, since a list scrolls only to a row it has placed. Then VoiceOver starts from it, and
    /// its light goes. Coming back to the page finds nothing left to land on.
    private func land(_ proxy: ScrollViewProxy) async {
        guard let landing, state.landOn != nil else {
            isLanding = false
            return
        }
        for _ in 0..<40 {
            proxy.scrollTo(landing, anchor: UnitPoint(x: 0.5, y: 0.25))
            try? await Task.sleep(for: .milliseconds(50))
            if onScreen.contains(landing) { break }
        }
        proxy.scrollTo(landing, anchor: UnitPoint(x: 0.5, y: 0.25))
        isLanding = false
        // Laying the rows out can take longer than the light lasts, so it's timed from when they show.
        try? await Task.sleep(for: .milliseconds(50))
        spoken = landing
        send(CommentEvent.Landed.shared)
        try? await Task.sleep(for: .seconds(1.5))
        light = 0
    }

    private var list: some View {
        let rows = CommentsTexts.shared.rows(state: state, reportAvailable: reporting?.available ?? false).elements(as: CommentRow.self)
        let wantsMore = CommentsTexts.shared.wantsMore(shown: Array(onScreen), state: state)
        return List {
            if state.notThere {
                Text(CommentsTexts.shared.notThere).foregroundStyle(.secondary).listStatusRow()
            }
            top()
            // The screen's bar already says they're comments; the header over the threads counts them, or is the page's own.
            Section {
            } header: {
                SectionHeader(heading ?? CommentsTexts.shared.count(state: state))
            }
            ForEach(CommentThreads.of(rows), id: \.key) { thread in
                Section {
                    ForEach(thread.rows, id: \.key) { row in
                        CommentRowView(row: row, spoken: $spoken, send: send) { item, author in choose(item, row: row, author: author) }
                            .padding(.leading, row.isReply ? CommentThreads.replyIndent : 0)
                            // The hairlines between a thread's rows start where its replies do.
                            .alignmentGuide(.listRowSeparatorLeading) { _ in CommentThreads.replyIndent }
                            .listRowBackground(row.key == landing ? LandingBackground(light: light) : nil)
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

/// Behind the row a page was opened at: the row's own background, lit as a chosen row is (DESIGN.md "Interactive highlight").
private struct LandingBackground: View {
    let light: Double
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        // A list row's background doesn't take the animation of the change that redraws it, so it has its own.
        Color(.secondarySystemGroupedBackground)
            .overlay(Color.secondaryContainer.opacity(light).animation(reduceMotion ? nil : .easeOut(duration: 0.6), value: light))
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
    /// The row VoiceOver was sent to, by its key.
    let spoken: AccessibilityFocusState<String?>.Binding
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
            Avatar(
                url: row.comment?.author.avatar, name: AppStrings.string(author), size: row.isReply ? 24 : 32,
                blurred: row.comment.map { ModerationTexts.shared.avatarBlurred(account: $0.author) } ?? false
            )
            .opacity(row.hidden ? 0.55 : 1)
            .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 4) {
                CommentAuthorLine(author: Text(author)) { row.posted(now: $0.now, zone: $0.kotlinZone) }
                    .accessibilityElement(children: .combine)
                    .accessibilityFocused(spoken, equals: row.key)
                notices
                if let text = row.text {
                    MentionedText(text: text) { send(CommentEvent.OpenMention(target: $0)) }
                }
                if let note = row.hiddenNote {
                    Text(note).font(.caption).foregroundStyle(.secondary)
                }
                if row.showsActions {
                    actions(author)
                }
            }
            .opacity(row.hidden ? 0.55 : 1)
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    /// The comment's action row (DESIGN.md "Action row"): its like (feed/comment-likes), a button on someone else's and filled in the like
    /// colour once liked, its count alone on the viewer's own; Reply, an icon with its word; then its menu.
    private func actions(_ author: any AppText) -> some View {
        let texts = CommentsTexts.shared
        return CardActionRow(
            like: row.showsLike
                ? .like(
                    count: row.likes, label: texts.like, liked: row.liked,
                    toggle: row.offersLike ? { send(CommentEvent.Like(uri: row.uri)) } : nil)
                : nil,
            comment: row.offersReply
                ? CardAction(
                    icon: .reply, count: nil, label: texts.reply, text: texts.reply,
                    action: { send(CommentEvent.ReplyTo(uri: row.uri)) })
                : nil
        ) {
            menu(author)
        }
        .font(.footnote)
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
            CardActionMenu(label: CommentsTexts.shared.more) {
                ForEach(Array(items.enumerated()), id: \.offset) { _, item in
                    Button(role: item.destructive ? .destructive : nil) {
                        choose(item, author)
                    } label: {
                        Text(item.label)
                    }
                }
            }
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
