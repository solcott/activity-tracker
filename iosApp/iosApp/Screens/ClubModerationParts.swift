import SwiftUI

// What club moderation leaves in the club (clubs/club-moderation), as the shared `ClubModerationParts` draws it: a taken-down thread's
// dashed placeholder, a hidden one's collapse, the author's notice with Appeal and the appeal sheet; and the rules to agree to before
// joining. Every word is Kotlin's (`ClubModerationTexts`).

/// In a taken-down thread's place: "Taken down by Lone Peak Riders" inside a dashed outline. `inRow` draws it as a list row of its
/// own, the outline taking the row's card shape in place of its background.
struct TakenDownPlaceholder: View {
    let text: any AppText
    var inRow = false

    var body: some View {
        if inRow {
            label
                .padding(.vertical, 4)
                .listRowBackground(outline(radius: 26))
        } else {
            label
                .padding(16)
                .overlay { outline(radius: 12) }
        }
    }

    private var label: some View {
        Text(text)
            .font(.subheadline)
            .foregroundStyle(.secondary)
            .frame(maxWidth: .infinity, alignment: .leading)
    }

    private func outline(radius: CGFloat) -> some View {
        RoundedRectangle(cornerRadius: radius, style: .continuous)
            .strokeBorder(Color(.separator), style: StrokeStyle(lineWidth: 1, dash: [4, 4]))
    }
}

/// A thread the club hid, collapsed: "Hidden by the club's moderators", then Show, which opens it.
struct HiddenCollapse: View {
    let show: () -> Void

    var body: some View {
        HStack(spacing: 8) {
            Text(ClubModerationTexts.shared.hidden)
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .frame(maxWidth: .infinity, alignment: .leading)
            AppTextButton(ClubModerationTexts.shared.show, action: show)
        }
    }
}

/// The author's notice over their own thread: what the club did and why, where an appeal stands, and Appeal (outlined) until they send
/// one.
struct ModerationNoticeView: View {
    let notice: ModerationNotice
    let appeal: () -> Void

    var body: some View {
        let texts = ClubModerationTexts.shared
        VStack(alignment: .leading, spacing: 6) {
            Text(texts.noticeTitle(notice: notice)).font(.headline).accessibilityAddTraits(.isHeader)
            Text(texts.noticeBody(notice: notice)).fixedSize(horizontal: false, vertical: true)
            if let state = texts.appealState(state: notice.appeal) {
                Text(state).font(.subheadline).foregroundStyle(.secondary).fixedSize(horizontal: false, vertical: true)
            }
            if notice.offersAppeal {
                AppSecondaryButton(texts.appeal, small: true, action: appeal).padding(.top, 4)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// The appeal sheet: an optional note to the club's moderators, with Cancel and Send appeal in its bar.
struct ClubAppealSheet: View {
    let state: ClubThreadState
    let sending: Bool
    @State private var note: TextFieldModel

    init(state: ClubThreadState, sending: Bool) {
        self.state = state
        self.sending = sending
        _note = State(initialValue: TextFieldModel(state.appealNote))
    }

    var body: some View {
        let texts = ClubModerationTexts.shared
        NavigationStack {
            Form {
                Section {
                    AppTextField(label: texts.appealNote, model: note, state: state.appealNote, layout: .multiline)
                        .disabled(sending)
                }
            }
            .navigationTitle(Text(texts.appealTitle))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { state.eventSink(ClubThreadEvent.CloseAppeal.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    AppBarAction(texts.appealSend, busy: sending, smallSpinner: true) {
                        state.eventSink(ClubThreadEvent.SendAppeal.shared)
                    }
                }
            }
        }
    }
}

/// The club's rules to agree to before joining: why, the rules numbered (title semibold, explanation muted), and Agree and join (or ask
/// to join, by the club's policy) as the sheet's one filled action, with Cancel in its bar.
struct ClubRulesSheet: View {
    let state: ClubState

    var body: some View {
        let texts = ClubModerationTexts.shared
        let rules = state.rules.elements(as: ClubRuleView.self)
        NavigationStack {
            List {
                Section {
                    Text(texts.rulesIntro(clubName: state.view?.basic.displayName ?? "")).fixedSize(horizontal: false, vertical: true)
                }
                Section {
                    ForEach(Array(rules.enumerated()), id: \.offset) { index, rule in
                        ClubRuleLines(rule: rule, index: index)
                    }
                }
            }
            .listStyle(.insetGrouped)
            .safeAreaInset(edge: .bottom, spacing: 0) {
                AppButton(state.action == .Request ? texts.agreeAndRequest : texts.agreeAndJoin, wide: true) {
                    state.eventSink(ClubEvent.AgreeAndJoin.shared)
                }
                .disabled(state.acting)
                .padding(16)
                .background(.bar)
            }
            .navigationTitle(Text(texts.rulesTitle))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { state.eventSink(ClubEvent.CloseRules.shared) }
                }
            }
        }
    }
}

#if DEBUG
    #Preview("Rules sheet") {
        SamplePages(Samples.clubVariants.filter { $0.key.hasPrefix("rulesSheet") }) { state in ClubRulesSheet(state: state) }
    }

    #Preview("Taken down, hidden") {
        VStack(spacing: 16) {
            TakenDownPlaceholder(text: ClubModerationTexts.shared.takenDownBy(clubName: "Lone Peak Riders"))
            HiddenCollapse {}
        }
        .padding()
    }
#endif
