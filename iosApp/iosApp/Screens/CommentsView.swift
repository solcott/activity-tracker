import SwiftUI

/// A subject's comments on a screen of their own (feed/comments), drawn from the states `CommentsPresenter` publishes: the count, the
/// threads a page at a time, each with its replies and actions (`CommentsSection`), and the field at the foot above the keyboard
/// (`CommentComposer`). Opened from "Add a comment" the field takes focus once; choosing Reply takes it again. Report on others'
/// comments opens the native report sheet from the screen's `Reporting` (`reporting(_:)`).
struct CommentsView: View {
    let state: CommentsScreenState
    @FocusState private var fieldFocused: Bool
    @State private var focusedOnOpen = false

    var body: some View {
        ContentStateView(state.content, errorKind: state.loadError, retry: { state.eventSink(CommentsScreenEvent.Retry.shared) }) {
            if let page = state.page {
                CommentsSection(state: page.comments, reporting: state.reporting) {
                    RefreshStatusView(state: state.content, errorKind: state.loadError) {
                        state.eventSink(CommentsScreenEvent.Retry.shared)
                    }
                    .listStatusRow()
                }
                .commentComposer(page.comments, focused: $fieldFocused)
                .task {
                    // Once, as the screen first opens from "Add a comment"; not again on coming back to it.
                    if state.focus && !focusedOnOpen {
                        focusedOnOpen = true
                        fieldFocused = true
                    }
                }
            }
        }
        .pageTitle(Text(CommentsTexts.shared.title), subtitle: state.page?.subtitle.map { Text($0) })
        .reporting(state.reporting)
    }
}

extension View {
    /// A list of comments (`CommentsSection`) with the field to add one at its foot (`CommentComposer`), in the page's bottom bar, which
    /// takes the focus whenever Reply is chosen, and the list an @ opens over the comments (`mentionList`): the Comments screen and a club
    /// thread's page, for a member, both place it.
    func commentComposer(_ state: CommentsState, focused: FocusState<Bool>.Binding, hint: (any AppText)? = nil) -> some View {
        mentionList(state.mentions)
            .pageBar(edge: .bottom, overSelectable: true) {
                CommentComposer(state: state, focused: focused, hint: hint)
            }
            .onChange(of: state.replyingTo?.uri.value) { _, replying in
                if replying != nil { focused.wrappedValue = true }
            }
    }
}

/// The field to add a comment, at the Comments screen's foot over the bar material, under "Comment deleted" with Undo while the viewer's
/// last delete can be taken back, and that alone where they may only read: which comment it answers with a way back to a
/// top-level one, who mentioned won't see it, the field and Send, and why the last send, delete, hide or block failed (feed/comments). `hint` replaces the field's
/// "Add a comment" (a club thread's "Reply to Carol's thread").
struct CommentComposer: View {
    let state: CommentsState
    let focused: FocusState<Bool>.Binding
    let hint: (any AppText)?
    @State private var draft: TextFieldModel

    init(state: CommentsState, focused: FocusState<Bool>.Binding, hint: (any AppText)? = nil) {
        self.state = state
        self.focused = focused
        self.hint = hint
        _draft = State(initialValue: TextFieldModel(state.draft))
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if let deleted = state.undoDelete {
                HStack {
                    Text(CommentsTexts.shared.deleted).font(.subheadline).foregroundStyle(.secondary)
                    Spacer()
                    AppTextButton(CommentsTexts.shared.undo) { send(CommentEvent.UndoDelete(uri: deleted)) }
                }
            }
            if !state.readOnly {
                field
            }
            if let error = state.error {
                ErrorMessage(error, layout: .row)
            }
        }
        .padding(.horizontal, 16)
        .padding(.vertical, 8)
        .frame(maxWidth: .infinity)
        // Nothing takes the focus to the notice, so VoiceOver is told.
        .onChange(of: state.undoDelete?.value, initial: true) { _, deleted in
            if deleted != nil { AccessibilityNotification.Announcement(AppStrings.string(CommentsTexts.shared.deleted)).post() }
        }
    }

    /// Which comment it answers, who mentioned won't see it, the field and Send.
    private var field: some View {
        VStack(alignment: .leading, spacing: 8) {
            if let replying = CommentsTexts.shared.replyingTo(state: state) {
                HStack {
                    Text(replying).font(.footnote).foregroundStyle(.secondary)
                    Spacer()
                    AppIconButton(.close, label: CommentsTexts.shared.cancelReply) { send(CommentEvent.CancelReply.shared) }
                }
            }
            if let unseen = state.mentions?.unseen {
                UnseenLine(text: unseen)
            }
            HStack(spacing: 4) {
                AppTextField(
                    label: hint ?? CommentsTexts.shared.placeholder, model: draft, state: state.draft, layout: .bare,
                    options: TextFieldOptions(reportsCursor: true), hint: Text(hint ?? CommentsTexts.shared.placeholder),
                    onSubmit: { send(CommentEvent.Send.shared) }
                )
                .focused(focused)
                AppIconButton(.send, label: CommentsTexts.shared.send) { send(CommentEvent.Send.shared) }
            }
        }
    }

    private func send(_ event: any CommentEvent) {
        state.eventSink(event)
    }
}

/// A subject's comments in brief (feed/comments), rows of its page's social section under its action row (`CardActionRow`, which has
/// the comment count): the first comments (two lines each), or "Loading comments…" by a spinner while they load, "View all" at the end
/// while there are more, and "Add a comment", shaped like a field but a button. Each opens the Comments screen.
struct CommentsPreviewRows: View {
    let preview: CommentsPreview

    var body: some View {
        let open = { preview.eventSink(CommentsPreviewEvent.OpenAll.shared) }
        if let loading = preview.loadingText {
            HStack(spacing: 8) {
                AppProgress()
                Text(loading).foregroundStyle(.secondary)
            }
            .frame(maxWidth: .infinity)
            .alignmentGuide(.listRowSeparatorLeading) { _ in 0 }
            .accessibilityElement(children: .combine)
            .openQuiet()
        }
        ForEach(preview.rows.elements(as: CommentPreviewRow.self), id: \.key) { row in
            Button(action: open) {
                VStack(alignment: .leading, spacing: 2) {
                    CommentAuthorLine(author: Text(LabelText.shared.name(name: row.author))) {
                        row.posted(now: $0.now, zone: $0.kotlinZone)
                    }
                    CutMentionedText(text: row.text, lines: 2, font: .body)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .contentShape(Rectangle())
            }
            // A comment reads as content, not a link: View all and Add a comment carry the tint.
            .buttonStyle(.plain)
            .openQuiet()
        }
        if let viewAll = preview.viewAll {
            AppTextButton(viewAll, action: open).frame(maxWidth: .infinity, alignment: .trailing)
                .alignmentGuide(.listRowSeparatorLeading) { _ in 0 }
                .openQuiet()
        }
        Button {
            preview.eventSink(CommentsPreviewEvent.Compose.shared)
        } label: {
            Text(preview.addComment)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
                .fieldBox()
        }
        .buttonStyle(.plain)
        .openQuiet()
    }
}

#if DEBUG
    #Preview("Comments") {
        SamplePages(Samples.comments) { state in NavigationStack { CommentsView(state: state) } }
    }

    #Preview("Comments, beyond loading") {
        SamplePages(Samples.commentsVariants) { state in NavigationStack { CommentsView(state: state) } }
    }
#endif
