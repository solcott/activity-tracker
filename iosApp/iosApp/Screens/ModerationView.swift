import SwiftUI

/// Moderation (moderation/private-subjects), drawn from the states `ModerationPresenter` publishes: a reported subject's AT-URI from the
/// labeler's queue, Open, and what the AppView answered. The subject shows who may see it, then the activity as the native card (inert,
/// as the shared page's is: no author link, Like or photo opening), or the comment's author and text, each with a badge of who may see
/// it, and under it a notice saying who may see it and, for a subject that isn't public, that this look was recorded; or the not under
/// review notice in its place.
/// What it says that follows a rule, and when Open is offered, is Kotlin's (`ModerationSubjectTexts`), shared with the Compose page.
///
/// Settings offers it only off mobile (ui/settings-layout); it is native so that every screen the iOS host can show has a view.
struct ModerationView: View {
    let state: ModerationState
    /// The URI as typed. It starts on the state's field and the field moves it when the presenter replaces that.
    @State private var uri: TextFieldModel

    init(state: ModerationState) {
        self.state = state
        _uri = State(initialValue: TextFieldModel(state.uri))
    }

    var body: some View {
        List {
            // Open acts on the field, so it sits under it.
            PageGroup(top: 16) {
                VStack(alignment: .leading, spacing: 12) {
                    AppTextField(
                        label: .moderationUri, model: uri, state: state.uri,
                        options: TextFieldOptions(keyboard: .URL, capitalization: .never, autocorrection: false, submitLabel: .go),
                        hint: Text(.moderationUriPlaceholder), onSubmit: open)
                    HStack(spacing: 12) {
                        AppButton(.moderationOpen, action: open)
                            .disabled(!ModerationSubjectTexts.shared.canOpen(state: state))
                        if state.loading {
                            AppProgress()
                        }
                    }
                }
                .openQuiet()
                if let error = state.error {
                    ErrorMessage(error, layout: .row).openQuiet()
                }
            } heading: {
                EmptyView()
            } footer: {
                Explanation(
                    ExplanationText(line: ModerationSubjectTexts.shared.help, more: ModerationSubjectTexts.shared.helpMore)
                )
            }
            if let subject = state.subject {
                self.subject(subject)
            }
        }
        .openPage()
        .pageTitle(Text(.moderationTitle), back: { state.eventSink(ModerationEvent.Back.shared) })
    }

    /// The subject (its author, the badge naming who may see it, the activity or the comment's text), then the notice of who
    /// may see it and, for a subject that isn't public, that this look was recorded; or the not under review notice in its place.
    @ViewBuilder private func subject(_ subject: any ModerationSubject) -> some View {
        let texts = ModerationSubjectTexts.shared
        if let shown = subject as? ModerationSubject.Activity {
            badge(shown.visibility).openRow(top: PageRhythm.groupGap, bottom: 8)
            OpenItem(divided: false) {
                ActivityCardView(
                    content: ActivityCardContent(activity: shown.activity, isOwn: false), authorClickable: false, showsActions: false,
                    send: { _ in })
            }
        } else if let shown = subject as? ModerationSubject.Comment {
            // Quoted, so on a grey tile.
            VStack(alignment: .leading, spacing: 6) {
                HStack(spacing: 8) {
                    Text(texts.commentAuthor(comment: shown.comment)).font(.subheadline.weight(.semibold))
                    badge(shown.visibility)
                }
                Text(verbatim: shown.comment.text)
            }
            .insetTile()
            .accessibilityElement(children: .combine)
            .openRow(top: PageRhythm.groupGap)
        }
        NoticeCard(title: texts.noticeTitle(subject: subject), line: texts.noticeLine(subject: subject))
            .openRow(top: subject is ModerationSubject.NotUnderReview ? PageRhythm.groupGap : 12)
    }

    /// Who may see the subject, Public included, read as "Visible to: …".
    private func badge(_ visibility: String) -> some View {
        MarkBadge(
            text: ModerationSubjectTexts.shared.badge(visibility: visibility),
            description: ModerationSubjectTexts.shared.visibility(visibility: visibility)
        )
        .textCase(nil)
    }

    private func open() {
        state.eventSink(ModerationEvent.Open.shared)
    }
}

#if DEBUG
    #Preview("Moderation") {
        SamplePages(Samples.moderation.merging(Samples.moderationVariants) { first, _ in first }) { state in
            NavigationStack { ModerationView(state: state) }
        }
    }
#endif
