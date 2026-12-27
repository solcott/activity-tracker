import ExportedKotlinPackages
import FeatureReportApi
import SwiftUI

/// The report sheet drawn natively (moderation/reports), from the report sub-screen's states the presenter host runs: a failed Send's
/// error first, then, inside a club, Send to (its moderators or the app's), then the reasons as a choice list, each with what it covers, the note (required for Other, at most its limit) and what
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
            if state.destination != nil {
                // Inside a club: who it goes to, the club's moderators first (clubs/club-moderation).
                Section {
                    Picker(selection: destination) {
                        ForEach(destinations, id: \.self) { destination in
                            Text(ReportTexts.shared.destination(destination: destination)).tag(destination)
                        }
                    } label: {
                        Text(ReportTexts.shared.sendTo)
                    }
                    .pickerStyle(.segmented)
                    .labelsHidden()
                    .disabled(state.sending)
                } header: {
                    SectionHeader(Text(ReportTexts.shared.sendTo))
                }
            }
            Section {
                ChoiceList(
                    Text(ReportTexts.shared.reasonPrompt), options: state.reasonOptions,
                    selected: state.chosenReasonKey ?? "", enabled: !state.sending
                ) { key in
                    if let event = state.pick(key: key) { send(event) }
                }
            } header: {
                SectionHeader(Text(ReportTexts.shared.reasonPrompt))
            }
            Section {
                AppTextField(label: ReportTexts.shared.note(state: state), model: note, state: state.note, layout: .multiline)
                    .disabled(state.sending)
            } footer: {
                // What the app's moderators may see stays in view: a privacy fact the athlete decides with. A club's own moderators read
                // the report at the club's host, so it isn't said there.
                if !state.toClub {
                    Text(ReportTexts.shared.privateNote)
                }
            }
        }
    }

    /// Where a report inside a club can go, in the order Send to lists them.
    private let destinations = Array(ReportDestination.allCases)

    /// Send to's choice, as the state has it; choosing sends `PickDestination`.
    private var destination: Binding<ReportDestination> {
        Binding(
            get: { destinations.first { state.isDestination(destination: $0) } ?? .Club },
            set: { send(ReportEvent.PickDestination(destination: $0)) })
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
    /// sub-screen, and the Block confirmation once its offer is taken and the sheet has gone (`subScreenSheet`). Any native page carrying
    /// `Reporting` adds it (the profile, a post's page or card), and opens the sheet by sending `ReportingEvent.Open`, which Kotlin builds.
    func reporting(_ reporting: Reporting) -> some View {
        subScreenSheet(
            reporting.sheet,
            closed: { reporting.eventSink(ReportingEvent.Sheet(event: ReportOuterEvent.Closed.shared)) },
            outerEvent: { event in
                if let event = event as? ReportOuterEvent { reporting.eventSink(ReportingEvent.Sheet(event: event)) }
            },
            content: { (state: ReportState) in ReportSheet(state: state) },
            question: SubScreenQuestion(
                title: Text(reporting.confirmBlock.map { ReportTexts.shared.blockConfirmTitle(offer: $0) } ?? ReportTexts.shared.block),
                asked: reporting.confirmBlock != nil,
                dismissed: { reporting.eventSink(ReportingEvent.ConfirmBlock(confirmed: false)) },
                actions: {
                    Button(role: .destructive) {
                        reporting.eventSink(ReportingEvent.ConfirmBlock(confirmed: true))
                    } label: {
                        Text(ReportTexts.shared.block)
                    }
                    Button(.actionCancel, role: .cancel) { reporting.eventSink(ReportingEvent.ConfirmBlock(confirmed: false)) }
                },
                message: { Text(ReportTexts.shared.blockConfirmMessage) }))
    }
}

#if DEBUG
    #Preview("Report sheet") {
        SamplePages(Samples.report) { state in ReportSheet(state: state) }
    }
#endif
