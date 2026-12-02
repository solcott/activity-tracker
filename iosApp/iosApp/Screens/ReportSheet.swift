import SwiftUI

/// The report sheet drawn natively (moderation/reports), from the report sub-screen's states the presenter host runs: a failed Send's
/// error first, then the reasons as a choice list, each with what it covers, the note (required for Other, at most its limit) and what
/// moderators may see, kept in view, with Cancel and Send in its own bar; once sent, the thanks, what happens next (numbered when there's
/// more than one step), then, when Block is offered, a card asking "Stop seeing Bob?" with what blocking does and Done beside the
/// destructive Block, else Done. Every word and condition is Kotlin's (`ReportTexts`, `ReportState`), shared with the Compose sheet.
///
/// A page shows it with `reporting(_:)`, which asks the host for the sub-screen.
struct ReportSheet: View {
    let state: ReportState
    @State private var note: TextFieldModel

    init(state: ReportState) {
        self.state = state
        _note = State(initialValue: TextFieldModel(state.note, rules: TextFieldRules(maxLength: Int(ReportTexts.shared.noteLimit))))
    }

    var body: some View {
        NavigationStack {
            Group {
                if state.sent {
                    thanks
                } else {
                    form
                }
            }
            .navigationTitle(Text(ReportTexts.shared.title(authorName: state.authorName)))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar { bar }
        }
    }

    // MARK: Choosing

    private var form: some View {
        Form {
            // A failed Send says so first, under the bar, where it's in view at any height and above the keyboard.
            FormErrorSection(state.error)
            Section {
                ChoiceList(
                    Text(ReportTexts.shared.reasonPrompt), options: reasonOptions, selected: chosenKey, enabled: !state.sending
                ) { key in
                    if let index = Int(key), reasons.indices.contains(index) {
                        send(ReportEvent.PickReason(reason: reasons[index].reason))
                    }
                }
            } header: {
                SectionHeader(Text(ReportTexts.shared.reasonPrompt))
            }
            Section {
                AppTextField(label: ReportTexts.shared.note(state: state), model: note, state: state.note, layout: .multiline)
                    .disabled(state.sending)
            } footer: {
                // What moderators may see stays in view: a privacy fact the athlete decides with.
                Text(ReportTexts.shared.privateNote)
            }
        }
    }

    private var reasons: [ReportReasonChoice] { ReportTexts.shared.reasons.elements(as: ReportReasonChoice.self) }

    /// Each reason as a choice keyed by its place in the list, with what it covers under its name.
    private var reasonOptions: [ChoiceOption] {
        reasons.enumerated().map { index, choice in
            ChoiceOption(
                key: String(index), title: choice.label, line: ReportTexts.shared.reasonDescription(reason: choice.reason),
                unavailable: nil)
        }
    }

    /// The chosen reason's key, or none before one is chosen.
    private var chosenKey: String {
        reasons.firstIndex { state.chose(choice: $0) }.map(String.init) ?? ""
    }

    @ToolbarContentBuilder private var bar: some ToolbarContent {
        if !state.sent {
            ToolbarItem(placement: .cancellationAction) {
                Button(.actionCancel) { send(ReportEvent.Close.shared) }
            }
            ToolbarItem(placement: .confirmationAction) {
                AppBarAction(ReportTexts.shared.send, busy: state.sending, smallSpinner: true, enabled: state.canSend) {
                    send(ReportEvent.Send.shared)
                }
            }
        }
    }

    // MARK: Sent

    private var thanks: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Text(ReportTexts.shared.thanksTitle)
                    .font(.title2.weight(.semibold))
                    .accessibilityAddTraits(.isHeader)
                VStack(alignment: .leading, spacing: 8) {
                    SectionHeader(Text(ReportTexts.shared.nextTitle))
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.secondary)
                    AppCard { steps }
                }
                if state.offerBlock {
                    blockOffer
                } else {
                    AppButton(ReportTexts.shared.done, wide: true) { send(ReportEvent.Close.shared) }
                }
            }
            .padding(16)
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(Color(.systemGroupedBackground))
    }

    /// What happens next: one step as a plain sentence, two or more as numbered rows.
    @ViewBuilder private var steps: some View {
        let steps = ReportTexts.shared.nextSteps(state: state).elements(as: (any AppText).self)
        if steps.count == 1, let step = steps.first {
            Text(step).font(.subheadline).fixedSize(horizontal: false, vertical: true)
        } else {
            VStack(alignment: .leading, spacing: 12) {
                ForEach(Array(steps.enumerated()), id: \.offset) { index, step in
                    NumberedRow(index + 1) {
                        Text(step).font(.subheadline).fixedSize(horizontal: false, vertical: true)
                    }
                }
            }
        }
    }

    /// The offer to block the author: "Stop seeing Bob?", what blocking does, and Done beside the destructive Block, which the host
    /// confirms.
    private var blockOffer: some View {
        AppCard {
            VStack(alignment: .leading, spacing: 8) {
                Text(ReportTexts.shared.blockTitle(authorName: state.authorName))
                    .font(.headline)
                    .fixedSize(horizontal: false, vertical: true)
                    .accessibilityAddTraits(.isHeader)
                Text(ReportTexts.shared.blockEffect).font(.subheadline).fixedSize(horizontal: false, vertical: true)
                ViewThatFits(in: .horizontal) {
                    HStack(spacing: 8) {
                        Spacer(minLength: 0)
                        blockButtons
                    }
                    VStack(alignment: .trailing, spacing: 8) { blockButtons }
                        .frame(maxWidth: .infinity, alignment: .trailing)
                }
                .padding(.top, 4)
            }
        }
    }

    @ViewBuilder private var blockButtons: some View {
        AppSecondaryButton(ReportTexts.shared.done) { send(ReportEvent.Close.shared) }
        AppDestructiveButton(ReportTexts.shared.blockOffer(authorName: state.authorName)) { send(ReportEvent.Block.shared) }
    }

    private func send(_ event: any ReportEvent) {
        state.eventSink(event)
    }
}

extension View {
    /// A page's `Reporting` drawn natively (moderation/reports): the report sheet while it is open, run by the presenter host as the page's
    /// sub-screen, and the Block confirmation once its offer is taken. Any native page carrying `Reporting` adds it (the profile, a post's
    /// page or card), and opens the sheet by sending `ReportingEvent.Open`, which Kotlin builds.
    func reporting(_ reporting: Reporting) -> some View {
        modifier(ReportingModifier(reporting: reporting))
    }
}

/// Shows a `Reporting`'s sheet and confirmation. The sheet keeps drawing the screen it opened with while it slides away after the page
/// cleared it, and once it has gone the sub-screen is closed in the host, so the next one opens afresh (dev/presenter-host). The Block
/// confirmation waits for the sheet to go: an alert doesn't present over a sheet that is still dismissing.
private struct ReportingModifier: ViewModifier {
    let reporting: Reporting
    @Environment(\.hostRecord) private var record
    /// The screen the sheet shows, from when the page opens it until the sheet has gone.
    @State private var shown: ReportScreen?

    func body(content: Content) -> some View {
        content
            .onChange(of: reporting.sheet != nil, initial: true) {
                if let sheet = reporting.sheet { shown = sheet }
            }
            .sheet(isPresented: presented, onDismiss: closed) {
                if let record, let screen = shown ?? reporting.sheet {
                    SubScreenView(record, screen: screen, outerEvent: outer) { (state: ReportState) in
                        ReportSheet(state: state)
                    }
                }
            }
            .alert(
                Text(reporting.confirmBlock.map { ReportTexts.shared.blockConfirmTitle(offer: $0) } ?? ReportTexts.shared.block),
                isPresented: confirming
            ) {
                Button(role: .destructive) {
                    reporting.eventSink(ReportingEvent.ConfirmBlock(confirmed: true))
                } label: {
                    Text(ReportTexts.shared.block)
                }
                Button(.actionCancel, role: .cancel) { reporting.eventSink(ReportingEvent.ConfirmBlock(confirmed: false)) }
            } message: {
                Text(ReportTexts.shared.blockConfirmMessage)
            }
    }

    /// Open while the page holds a sheet, in a page the host draws. A swipe down tells the page the sheet closed, as the shared sheet does.
    private var presented: Binding<Bool> {
        .shown(record != nil && reporting.sheet != nil) {
            reporting.eventSink(ReportingEvent.Sheet(event: ReportOuterEvent.Closed.shared))
        }
    }

    private var confirming: Binding<Bool> {
        // A tap on either button answers already; this is for the alert going some other way.
        .shown(reporting.confirmBlock != nil && shown == nil) {
            reporting.eventSink(ReportingEvent.ConfirmBlock(confirmed: false))
        }
    }

    private func outer(_ event: any SubCircuitOuterEvent) {
        if let event = event as? ReportOuterEvent {
            reporting.eventSink(ReportingEvent.Sheet(event: event))
        }
    }

    private func closed() {
        if let record, let shown {
            record.sub(screen: shown, outerEventSink: { _ in }).close()
        }
        shown = nil
    }
}

#if DEBUG
    #Preview("Report sheet") {
        SamplePages(Samples.report) { state in ReportSheet(state: state) }
    }
#endif
