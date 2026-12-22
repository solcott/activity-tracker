import SwiftUI

/// The Bluesky composer drawn natively (feed/bluesky-cross-post), from the composer sub-screen's states the presenter host runs: the
/// post's text with its grapheme count, the link card as Bluesky draws it, and that replies and likes stay on Bluesky; Cancel and Post in
/// its own bar, and the sign-in-again notice in Post's place when the session can't post. Every word and condition is Kotlin's
/// (`BlueskyComposeTexts`, `BlueskyComposeState`), shared with the Compose sheet.
struct BlueskyComposeSheet: View {
    let state: BlueskyComposeState
    @State private var text: TextFieldModel

    init(state: BlueskyComposeState) {
        self.state = state
        // The field refuses no long edit, as the shared sheet's doesn't: the count says how far over it is and Post is held back.
        _text = State(initialValue: TextFieldModel(state.text))
    }

    var body: some View {
        NavigationStack {
            form
                .navigationTitle(Text(BlueskyComposeTexts.shared.title))
                .navigationBarTitleDisplayMode(.inline)
                .appToolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button(.actionCancel) { send(BlueskyComposeEvent.Cancel.shared) }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        AppBarAction(BlueskyComposeTexts.shared.post, busy: state.posting, smallSpinner: true, enabled: state.canPost) {
                            send(BlueskyComposeEvent.Post.shared)
                        }
                    }
                }
        }
    }

    private var form: some View {
        let texts = BlueskyComposeTexts.shared
        return Form {
            if let notice = state.signInNotice {
                Section {
                    SignInAgainNoticeRow(notice: notice, alignment: .leading) { send(BlueskyComposeEvent.SignInAgain.shared) }
                }
            }
            ListErrorRow(state.error)
            Section {
                AppTextField(label: texts.textLabel, model: text, state: state.text, layout: .multiline, isError: state.overLimit)
                    .disabled(state.posting)
            } footer: {
                HStack {
                    Spacer()
                    Text(texts.count(state: state))
                        .monospacedDigit()
                        .foregroundStyle(state.overLimit ? Color.error : Color.secondary)
                        .accessibilityLabel(Text(texts.countDescription(state: state)))
                }
            }
            Section {
                card
            } footer: {
                Text(texts.repliesNote)
            }
        }
    }

    /// The link card as Bluesky draws it: the picture, the title, two lines of description and the link's host.
    @ViewBuilder private var card: some View {
        if let card = state.card {
            VStack(alignment: .leading, spacing: 8) {
                if let image = card.imageUrl {
                    RemoteImage(image) { Color.secondary.opacity(0.15) }
                        .aspectRatio(1.91, contentMode: .fit)
                        .frame(maxWidth: .infinity)
                        .clipShape(RoundedRectangle(cornerRadius: 8))
                }
                Text(card.title).font(.subheadline.weight(.semibold)).lineLimit(2)
                if !card.summary.isEmpty {
                    Text(card.summary).font(.footnote).foregroundStyle(.secondary).lineLimit(2)
                }
                Text(card.host).font(.caption).foregroundStyle(.secondary)
            }
            .padding(.vertical, 4)
            .accessibilityElement(children: .combine)
        } else {
            Text(BlueskyComposeTexts.shared.cardLoading).foregroundStyle(.secondary)
        }
    }

    private func send(_ event: any BlueskyComposeEvent) {
        state.eventSink(event)
    }
}

extension View {
    /// The Bluesky composer while `screen` is open (feed/bluesky-cross-post), run by the presenter host as the page's sub-screen
    /// (`subScreenSheet`): `closed` for a swipe down or Cancel, `posted` with the queued post.
    func blueskyComposer(
        _ screen: BlueskyComposeScreen?, closed: @escaping () -> Void, outerEvent: @escaping (BlueskyComposeOuterEvent) -> Void
    ) -> some View {
        subScreenSheet(
            screen,
            closed: closed,
            outerEvent: { event in
                if let event = event as? BlueskyComposeOuterEvent { outerEvent(event) }
            },
            content: { (state: BlueskyComposeState) in BlueskyComposeSheet(state: state) },
            question: SubScreenQuestion(
                title: Text(verbatim: ""), asked: false, dismissed: {}, actions: { EmptyView() }, message: { EmptyView() }))
    }
}

#if DEBUG
    #Preview("Bluesky composer") {
        SamplePages(Samples.blueskyCompose) { state in BlueskyComposeSheet(state: state) }
    }
#endif
