import SwiftUI

/// A club's review (clubs/club-moderation), drawn from the states `ClubReviewPresenter` publishes: the club's open reports one at a
/// time, oldest first, as an inset grouped list. A muted line says where and when it was first reported; then one card, its rows split by
/// hairlines, holds the subject as the club shows it (a post under its author's small avatar and name; an event; a member's row), each
/// reason with its count, read as one phrase, the rule reporters cited, and the subject's earlier answers as a strip opening in place; the
/// reporters' notes are a card below it, the first quoted. The answer bar sits at the foot (a bottom `safeAreaInset`): Keep, Hide and Take
/// down sharing its width (Take down outlined in red), and a ⋯ menu with Remove member and Ban member (in red) for someone in the club;
/// none is filled. "1 of 3" and Skip sit in the navigation bar. Take down asks which of the club's rules it breaks in a sheet; Remove and
/// Ban ask first. After the last report the page says All reviewed, with Done. Without a session as the club it offers to sign in as it.
/// Every word and condition is Kotlin's (`ClubModerationTexts`, `ClubReviewState`'s getters), shared with the Compose page.
struct ClubReviewView: View {
    let state: ClubReviewState
    @Environment(\.clock) private var clock

    var body: some View {
        page
            .pageTitle(Text(ClubModerationTexts.shared.reviewTitle)) {
                if let position = state.position {
                    Text(position).font(.subheadline).foregroundStyle(.secondary).monospacedDigit()
                }
                if state.offersAnswers {
                    Button {
                        send(ClubReviewEvent.Skip.shared)
                    } label: {
                        Text(ClubModerationTexts.shared.skip)
                    }
                    .disabled(!state.canAnswer)
                }
            }
            .sheet(isPresented: .shown(state.notesOpen) { send(ClubReviewEvent.HideNotes.shared) }) {
                ClubReviewNotesSheet(state: state)
            }
            .sheet(isPresented: .shown(confirming(.TAKE_DOWN)) { send(ClubReviewEvent.CancelConfirm.shared) }) {
                ClubTakeDownSheet(state: state)
            }
            .alert(
                confirmTitle,
                isPresented: .shown(confirming(.REVERSE) || confirming(.REMOVE) || confirming(.BAN)) {
                    send(ClubReviewEvent.CancelConfirm.shared)
                }
            ) {
                if let confirm = state.confirming {
                    Button(role: confirm.destructive ? .destructive : nil) {
                        send(ClubReviewEvent.Confirm.shared)
                    } label: {
                        Text(ClubModerationTexts.shared.confirmButton(answer: confirm.answer))
                    }
                }
                Button(role: .cancel) {
                    send(ClubReviewEvent.CancelConfirm.shared)
                } label: {
                    Text(.actionCancel)
                }
            } message: {
                if let confirm = state.confirming {
                    Text(ClubModerationTexts.shared.confirmMessage(confirm: confirm, rule: nil))
                }
            }
    }

    /// The queue's first load or failure in place of the page, then the report under review, or All reviewed once every one is answered
    /// or skipped (ui/content-loading).
    @ViewBuilder private var page: some View {
        switch state.queueShown.sealedType() {
        case .progress:
            FirstLoadStatus(error: nil, retry: retry)
        case .failure(let failure):
            FirstLoadStatus(error: failure.value.error, retry: retry)
        case .content:
            if state.done {
                done
            } else {
                review.safeAreaInset(edge: .bottom, spacing: 0) {
                    if state.offersAnswers { ClubReviewAnswerBar(state: state) }
                }
            }
        }
    }

    private var review: some View {
        List {
            RefreshStatusView(state: state.queue, errorKind: .LoadClubReports, retry: retry).listStatusRow()
            if !state.canReview {
                ClubSignInRows(signingIn: state.signingIn) { send(ClubReviewEvent.SignInAsClub.shared) }
            }
            if let error = state.error {
                Section {
                    ErrorMessage(error, layout: .row)
                    AppTextButton(.actionOk) { send(ClubReviewEvent.DismissError.shared) }
                }
            }
            if let current = state.current {
                let texts = ClubModerationTexts.shared
                clock.text(texts.reportedIn(clubName: state.clubName, firstReportedAt: current.firstReportedAt, now: clock.now))
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .listStatusRow()
            }
            switch state.detailShown.sealedType() {
            case .progress:
                FirstLoadStatus(error: nil, inList: true, retry: retry)
            case .failure(let failure):
                FirstLoadStatus(error: failure.value.error, inList: true, retry: retry)
            case .content:
                if let detail = state.shownDetail {
                    ClubReviewDetailSections(detail: detail, historyOpen: state.historyOpen, send: send)
                }
            }
        }
        .listStyle(.insetGrouped)
    }

    /// All reviewed, with how many were answered and skipped, and Done back to where the review was opened.
    private var done: some View {
        List {
            Section {
                VStack(spacing: 8) {
                    Image(.check)
                        .font(.largeTitle)
                        .foregroundStyle(.tint)
                        .accessibilityHidden(true)
                    Text(ClubModerationTexts.shared.allReviewed).font(.title2.weight(.semibold))
                    if state.answered + state.skipped > 0 {
                        Text(ClubModerationTexts.shared.doneSummary(answered: state.answered, skipped: state.skipped))
                            .foregroundStyle(.secondary)
                    }
                }
                .frame(maxWidth: .infinity)
                .padding(.top, 24)
                .accessibilityElement(children: .combine)
                AppSecondaryButton(.actionDone) { send(ClubReviewEvent.Back.shared) }
                    .frame(maxWidth: .infinity)
                    .padding(.bottom, 24)
            }
            .listRowSeparator(.hidden)
        }
        .listStyle(.insetGrouped)
    }

    private func confirming(_ answer: ReviewAnswer) -> Bool {
        state.confirming?.answer == answer
    }

    /// Remove's and Ban's question, naming the member.
    private var confirmTitle: Text {
        guard let confirm = state.confirming, let current = state.current else { return Text(verbatim: "") }
        return Text(
            ClubModerationTexts.shared.confirmTitle(confirm: confirm, kind: current.kind, name: ClubReviewNames.member(state)))
    }

    private func retry() {
        send(ClubReviewEvent.Retry.shared)
    }

    private func send(_ event: any ClubReviewEvent) {
        state.eventSink(event)
    }
}

/// Whose the report under review is, by name: the member's or the author's shown name, else their DID.
enum ClubReviewNames {
    static func member(_ state: ClubReviewState) -> String {
        let subject = state.shownDetail?.subject
        if let member = subject as? ReviewSubject.Member {
            return member.actor.map { AppPackage.getShownName($0) } ?? member.did
        }
        if let thread = subject as? ReviewSubject.Thread, let author = thread.author {
            return AppPackage.getShownName(author)
        }
        if let comment = subject as? ReviewSubject.Comment, let author = comment.author {
            return AppPackage.getShownName(author)
        }
        return state.current?.author ?? ""
    }
}

/// The report in one card, its rows split by the list's hairlines: the subject as the club shows it, why it was reported with the rule
/// the reporters cite, and the earlier answers as a strip opening in place; then the reporters' notes in a card of their own, the first
/// quoted under its count.
private struct ClubReviewDetailSections: View {
    let detail: ReviewDetail
    let historyOpen: Bool
    let send: (any ClubReviewEvent) -> Void
    @Environment(\.clock) private var clock

    var body: some View {
        let texts = ClubModerationTexts.shared
        let reasons = detail.reasons.elements(as: ReviewReason.self)
        let notes = detail.notes.elements(as: ReviewNote.self)
        let history = detail.history.elements(as: ReviewHistoryEntry.self)
        Section {
            ClubReviewSubjectCard(subject: detail.subject)
            if let appeal = detail.appeal {
                VStack(alignment: .leading, spacing: 4) {
                    clock.text(texts.appealed(appeal: appeal, now: clock.now))
                    if let note = texts.appealQuote(appeal: appeal) {
                        Text(note).font(.subheadline).foregroundStyle(.secondary)
                    }
                }
                .accessibilityElement(children: .combine)
                .padding(.vertical, 4)
            }
            if !reasons.isEmpty || detail.citedRule != nil {
                VStack(alignment: .leading, spacing: 8) {
                    if !reasons.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            ForEach(Array(reasons.enumerated()), id: \.offset) { _, reason in
                                HStack(alignment: .firstTextBaseline) {
                                    Text(texts.reason(reasonType: reason.reasonType))
                                    Spacer(minLength: 12)
                                    Text(texts.reportCount(count: reason.count)).font(.subheadline).foregroundStyle(.secondary)
                                }
                            }
                        }
                        .accessibilityElement(children: .ignore)
                        .accessibilityLabel(texts.reasonsSpoken(reasons: reasons).map { Text($0) } ?? Text(verbatim: ""))
                    }
                    if let rule = detail.citedRule {
                        Text(texts.cited(rule: rule)).font(.subheadline).foregroundStyle(.secondary)
                    }
                }
                .padding(.vertical, 4)
            }
            if let summary = texts.historySummary(history: history, zone: clock.kotlinZone) {
                DisclosureGroup(isExpanded: .strip(isOpen: { historyOpen }, toggle: { send(ClubReviewEvent.ToggleHistory.shared) })) {
                    ForEach(Array(history.enumerated()), id: \.offset) { _, entry in
                        Text(texts.historyLine(entry: entry, zone: clock.kotlinZone)).font(.subheadline).foregroundStyle(.secondary)
                    }
                } label: {
                    Text(summary)
                }
            }
        }
        if let first = notes.first {
            Section {
                AppListRow(opens: { send(ClubReviewEvent.ShowNotes.shared) }) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(texts.notes(count: Int32(notes.count)))
                        Text(verbatim: "\u{201C}\(first.text)\u{201D}").font(.subheadline).foregroundStyle(.secondary).lineLimit(1)
                    }
                    .accessibilityElement(children: .combine)
                }
            }
        }
    }
}

/// The reported thing as it shows in the club, read as one element: a thread's author, title and text; a comment's author and text under
/// its thread's title; an event's name, when and where; a member's person row; or that the host can't show it anymore.
private struct ClubReviewSubjectCard: View {
    let subject: any ReviewSubject
    @Environment(\.clock) private var clock

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            if let thread = subject as? ReviewSubject.Thread {
                if let author = thread.author { ClubReviewByline(author: author) }
                Text(verbatim: thread.title).font(.headline)
                if let text = thread.text { Text(verbatim: text) }
            } else if let comment = subject as? ReviewSubject.Comment {
                if let author = comment.author { ClubReviewByline(author: author) }
                Text(verbatim: comment.text)
                if let title = comment.threadTitle {
                    Text(verbatim: title).font(.subheadline).foregroundStyle(.secondary)
                }
            } else if let event = subject as? ReviewSubject.Event {
                Text(verbatim: event.name).font(.headline)
                if let startsAt = event.startsAt {
                    clock.text(TextPackage.DayText.shared.dayAndTime(at: startsAt, now: clock.now, zone: clock.kotlinZone))
                        .foregroundStyle(.secondary)
                }
                if let place = event.place {
                    Text(verbatim: place).foregroundStyle(.secondary)
                }
            } else if let member = subject as? ReviewSubject.Member {
                if let actor = member.actor {
                    PersonRow(actor)
                } else {
                    Text(verbatim: member.did)
                }
            } else if let gone = subject as? ReviewSubject.Unavailable {
                Text(ClubModerationTexts.shared.unavailable(kind: gone.kind)).foregroundStyle(.secondary)
            }
        }
        .padding(.vertical, 4)
        .frame(maxWidth: .infinity, alignment: .leading)
        .accessibilityElement(children: .combine)
    }
}

/// A post's author as the club's discussions name them: a small avatar and the name, with no handle.
private struct ClubReviewByline: View {
    let author: ProfileViewBasic

    var body: some View {
        let name = AppPackage.getShownName(author)
        HStack(spacing: 8) {
            Avatar(url: author.avatar, name: name, size: 24)
            Text(verbatim: name).font(.subheadline).foregroundStyle(.secondary)
        }
    }
}

/// The answer bar at the page's foot: Keep, Hide and Take down sharing its width (1 : 1 : 1.2), Take down outlined in red (Hide and Take
/// down left out for a member), then a ⋯ menu with Remove member and Ban member in red, for a report about someone in the club. On a
/// subject its author appealed, Reverse and Keep (naming what it keeps) share the bar (1 : 1.4), and the other label joins the menu. None
/// is filled (DESIGN.md never fills a destructive action), and all wait while an answer is on its way.
struct ClubReviewAnswerBar: View {
    let state: ClubReviewState

    var body: some View {
        let texts = ClubModerationTexts.shared
        HStack(spacing: 8) {
            if state.offersReverse {
                // On an appeal: Reverse, then Keep naming what it keeps; the other label waits in the ⋯ menu.
                WeightedRow(weights: [1, 1.4], spacing: 8) {
                    AppSecondaryButton(texts.answer(answer: .REVERSE), small: true, wide: true) { answer(.REVERSE) }
                    AppSecondaryButton(state.keepText, small: true, wide: true) { answer(.KEEP) }
                }
            } else if state.offersLabels {
                // The answers share the bar's width, Take down a little wider for its longer name.
                WeightedRow(weights: [1, 1, 1.2], spacing: 8) {
                    AppSecondaryButton(state.keepText, small: true, wide: true) { answer(.KEEP) }
                    AppSecondaryButton(texts.answer(answer: .HIDE), small: true, wide: true) { answer(.HIDE) }
                    AppDestructiveButton(texts.answer(answer: .TAKE_DOWN), small: true, wide: true) { answer(.TAKE_DOWN) }
                }
            } else {
                AppSecondaryButton(state.keepText, small: true) { answer(.KEEP) }
                Spacer(minLength: 0)
            }
            if state.offersMenu {
                Menu {
                    ForEach(Self.menuOrder.filter { state.inMenu(answer: $0) }, id: \.self) { item in
                        Button(role: item == ReviewAnswer.HIDE ? nil : .destructive) {
                            answer(item)
                        } label: {
                            Text(texts.answer(answer: item))
                        }
                    }
                } label: {
                    AppIconLabel(.more)
                }
                .accessibilityLabel(Text(texts.more))
            }
        }
        .disabled(!state.canAnswer)
        .padding(.horizontal, 16)
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity)
        .background(.bar)
        .overlay(alignment: .top) { Divider() }
    }

    /// The ⋯ menu's answers in the order Kotlin's `inMenu` is asked.
    private static let menuOrder: [ReviewAnswer] = [.HIDE, .TAKE_DOWN, .REMOVE, .BAN]

    private func answer(_ answer: ReviewAnswer) {
        state.eventSink(ClubReviewEvent.Answer(answer: answer))
    }
}

/// Views side by side sharing the width they're given by `weights`, as the shared UI's weighted rows do.
private struct WeightedRow: Layout {
    let weights: [CGFloat]
    var spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let widths = columnWidths(proposal.width ?? subviews.map { $0.sizeThatFits(.unspecified).width }.reduce(0, +), subviews)
        let height = zip(subviews, widths).map { $0.sizeThatFits(ProposedViewSize(width: $1, height: nil)).height }.max() ?? 0
        return CGSize(width: widths.reduce(0, +) + spacing * CGFloat(max(subviews.count - 1, 0)), height: height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX
        for (subview, width) in zip(subviews, columnWidths(bounds.width, subviews)) {
            subview.place(
                at: CGPoint(x: x, y: bounds.midY), anchor: .leading, proposal: ProposedViewSize(width: width, height: bounds.height))
            x += width + spacing
        }
    }

    private func columnWidths(_ width: CGFloat, _ subviews: Subviews) -> [CGFloat] {
        let shares = subviews.indices.map { $0 < weights.count ? weights[$0] : 1 }
        let total = shares.reduce(0, +)
        let room = max(width - spacing * CGFloat(max(subviews.count - 1, 0)), 0)
        return shares.map { room * $0 / total }
    }
}

/// The reporters' notes, oldest first, each with when it was written, in a sheet with Done.
struct ClubReviewNotesSheet: View {
    let state: ClubReviewState
    @Environment(\.clock) private var clock

    var body: some View {
        let notes = state.shownDetail?.notes.elements(as: ReviewNote.self) ?? []
        NavigationStack {
            List {
                ForEach(Array(notes.enumerated()), id: \.offset) { _, note in
                    VStack(alignment: .leading, spacing: 4) {
                        Text(verbatim: note.text)
                        clock.text(TextPackage.DayText.shared.dayAndTime(at: note.at, now: clock.now, zone: clock.kotlinZone))
                            .font(.footnote)
                            .foregroundStyle(.secondary)
                    }
                    .padding(.vertical, 2)
                    .accessibilityElement(children: .combine)
                }
            }
            .listStyle(.insetGrouped)
            .navigationTitle(Text(ClubModerationTexts.shared.notes(count: Int32(notes.count))))
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button(.actionDone) { state.eventSink(ClubReviewEvent.HideNotes.shared) }
                }
            }
        }
    }
}

/// Take down's confirmation: what it does, naming the rule chosen, then which of the club's rules it breaks (or none in particular), with
/// Cancel and Take down in its bar.
struct ClubTakeDownSheet: View {
    let state: ClubReviewState

    var body: some View {
        let texts = ClubModerationTexts.shared
        let rules = state.rules.elements(as: ClubRuleView.self)
        let chosen = rules.first { state.isChosenRule(rule: $0) }
        NavigationStack {
            List {
                if let confirm = state.confirming {
                    Section {
                        // The question heads the sheet's body rather than its bar, where it wouldn't fit beside Cancel and Take down.
                        VStack(alignment: .leading, spacing: 6) {
                            title.font(.headline).accessibilityAddTraits(.isHeader)
                            Text(texts.confirmMessage(confirm: confirm, rule: chosen?.title))
                        }
                        .fixedSize(horizontal: false, vertical: true)
                        .padding(.vertical, 4)
                    }
                }
                Section {
                    Picker(
                        selection: Binding(get: { chosen?.uri ?? "" }, set: { send(ClubReviewEvent.PickRule(rule: $0.isEmpty ? nil : $0)) })
                    ) {
                        Text(texts.noRule).tag("")
                        ForEach(Array(rules.enumerated()), id: \.offset) { index, rule in
                            Text(texts.numberedRule(number: Int32(index + 1), title: rule.title)).tag(rule.uri)
                        }
                    } label: {
                        Text(texts.whichRule)
                    }
                    .pickerStyle(.inline)
                    .labelsHidden()
                } header: {
                    SectionHeader(Text(texts.whichRule))
                }
            }
            .listStyle(.insetGrouped)
            .navigationBarTitleDisplayMode(.inline)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel) { send(ClubReviewEvent.CancelConfirm.shared) }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button(role: .destructive) {
                        send(ClubReviewEvent.Confirm.shared)
                    } label: {
                        Text(texts.confirmButton(answer: .TAKE_DOWN)).foregroundStyle(.red)
                    }
                    .disabled(state.answering)
                }
            }
        }
    }

    private var title: Text {
        guard let confirm = state.confirming, let current = state.current else { return Text(verbatim: "") }
        return Text(ClubModerationTexts.shared.confirmTitle(confirm: confirm, kind: current.kind, name: ClubReviewNames.member(state)))
    }

    private func send(_ event: any ClubReviewEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Club review") {
        SamplePages(Samples.clubReview.merging(Samples.clubReviewVariants) { first, _ in first }) { state in
            NavigationStack { ClubReviewView(state: state) }
        }
        .environment(\.clock, Samples.clock)
    }

    #Preview("Take down, notes") {
        SamplePages(Samples.clubReviewVariants.filter { ["confirmTakeDown", "notes"].contains($0.key) }) { state in
            if state.notesOpen { ClubReviewNotesSheet(state: state) } else { ClubTakeDownSheet(state: state) }
        }
        .environment(\.clock, Samples.clock)
    }
#endif
