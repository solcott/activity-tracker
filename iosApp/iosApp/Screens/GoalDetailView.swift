import SwiftUI

/// A goal's page (goals/goals-page), drawn from the states `GoalDetailPresenter` publishes as the shared `GoalDetailUi` lays it out: the
/// kicker and title (with who sees it on the athlete's own), this period (a taller panel; an event's or mark's figure and how it
/// stands), its history (bars
/// against the target with their legend for a repeating goal, the running total against even pace for a span) and figures, then for its
/// owner the Who sees it and Pause or skip strips, Change the goal, and End this goal, which asks first. Every word, figure and chart is
/// Kotlin's (`GoalDetailState`, `GoalTexts`, `GoalCharts`).
struct GoalDetailView: View {
    let state: GoalDetailState
    @State private var headline = ListHeadline()
    @State private var titleGone = false
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        let detail = state.content.data as? GoalHistory
        ContentStateView(state.content, as: GoalHistory.self, errorKind: .LoadGoal, retry: { send(GoalDetailEvent.Retry.shared) }) {
            loaded in
            list(loaded)
        }
        .pageTitle(detail.map { Text(state.name(detail: $0)) } ?? Text(verbatim: ""), titleShown: titleGone)
        .alert(
            Text(.goalEndTitle),
            isPresented: .shown(state.confirmingEnd) { send(GoalDetailEvent.Dismiss.shared) }
        ) {
            Button(.goalEndConfirm, role: .destructive) { send(GoalDetailEvent.ConfirmEnd.shared) }
            Button(.actionCancel, role: .cancel) {}
        } message: {
            Text(.goalEndLine)
        }
    }

    private func list(_ detail: GoalHistory) -> some View {
        List {
            RefreshStatusView(state: state.content, errorKind: .LoadGoal) { send(GoalDetailEvent.Retry.shared) }.listStatusRow()
            ListErrorRow(state.error)
            GoalHead(kicker: state.kicker(detail: detail), name: Text(state.name(detail: detail)), headline: headline) {
                if state.isOwn { GoalAudience(visibility: detail.goal.visibility) }
            }
            .openRow(top: 12)
            if detail.saveWaiting {
                Text(GoalTexts.shared.saveWaiting).foregroundStyle(.secondary).openRow(top: 12)
            }
            thisPeriod(detail)
            history(detail)
            if state.offersChanges {
                strips(detail)
                OpenGroup {
                    Text(.goalEndLine).foregroundStyle(.secondary).openQuiet()
                    Button(role: .destructive) {
                        send(GoalDetailEvent.End.shared)
                    } label: {
                        Text(.goalEnd)
                    }
                    .buttonStyle(.bordered)
                    .disabled(state.saving)
                }
            }
        }
        .openPage()
        .listHeadlineTitle($titleGone, headline)
        .pullToRefresh(refreshing: refreshing(state.content, .LoadGoal)) { send(GoalDetailEvent.Refresh.shared) }
    }

    /// This period: one taller panel for a goal with a running total, else (an event, a mark) its figure large and how it stands.
    @ViewBuilder private func thisPeriod(_ detail: GoalHistory) -> some View {
        if let panel = state.panel(detail: detail) {
            OpenGroup(top: 16) {
                GoalPanel(content: panel, tall: true).openRow(picture: true)
            }
        } else if let progress = state.progress(detail: detail) {
            OpenGroup {
                GoalFigureCard(figure: progress, line: state.periodLine(detail: detail)) {
                    if state.showsBar(detail: detail) {
                        GoalBar(
                            share: state.share(detail: detail), pace: state.paceShare(detail: detail),
                            dimmed: state.isDimmed(detail: detail))
                    }
                }
                // The figure sits close under its heading.
                .openInsets(top: 0, bottom: 11)
            } heading: {
                SectionHeader(Text(state.periodTitle(detail: detail)))
            }
        }
    }

    /// History: the bars with their headline, legend and set-aside periods, or the running total; then the figures.
    @ViewBuilder private func history(_ detail: GoalHistory) -> some View {
        let showsBars = state.showsBars(detail: detail)
        let bars = showsBars ? state.bars(detail: detail) : nil
        let pace = showsBars ? nil : state.paceChart(detail: detail)
        let marks = state.markChart(detail: detail)
        let first = state.firstPeriodLine(detail: detail)
        let figures = state.figures(detail: detail)
        if bars != nil || pace != nil || marks != nil || first != nil || !figures.isEmpty {
            OpenGroup {
                // Only with something to draw, so a goal with no finished period shows no empty row.
                if bars != nil || pace != nil || marks != nil || first != nil {
                    VStack(alignment: .leading, spacing: 12) {
                        if let first {
                            Text(first).font(.subheadline).foregroundStyle(.secondary)
                        }
                        if let bars {
                            VStack(alignment: .leading, spacing: 2) {
                                if let headline = state.headline(detail: detail) {
                                    Text(headline).font(.headline)
                                }
                                if let line = state.headlineDetail(detail: detail) {
                                    Text(line).font(.subheadline).foregroundStyle(.secondary)
                                        .fixedSize(horizontal: false, vertical: true)
                                }
                            }
                            PeriodBars(chart: bars, height: 120).chartPanel()
                            legend
                            ForEach(Array(state.setAside(detail: detail).enumerated()), id: \.offset) { _, line in
                                Text(line).font(.subheadline).foregroundStyle(.secondary)
                            }
                        }
                        if let pace {
                            LineChartView(chart: pace, height: 160).chartPanel()
                        }
                        if let marks {
                            if let headline = state.attemptsHeadline(detail: detail) {
                                Text(headline).font(.headline)
                            }
                            LineChartView(chart: marks, height: 160).chartPanel()
                        }
                    }
                    .openInsets(top: 0, bottom: 11)
                    .openQuiet()
                }
                if !figures.isEmpty {
                    FigureRow(figures, font: .headline).padding(.vertical, 4).openQuiet()
                }
            } heading: {
                SectionHeader(Text(.goalHistory))
            }
        }
    }

    /// Met, Missed, Skipped and Paused, each beside its bar's look.
    private var legend: some View {
        FlowRow(spacing: 16) {
            ForEach(Array(state.legend.enumerated()), id: \.offset) { _, entry in
                HStack(spacing: 6) {
                    PeriodBarSwatch(kind: entry.kind)
                    Text(entry.label).font(.caption).foregroundStyle(.secondary)
                }
            }
        }
    }

    /// Who sees it and Pause or skip, each folded to its summary, then Change the goal.
    private func strips(_ detail: GoalHistory) -> some View {
        OpenGroup {
            DisclosureGroup(isExpanded: strip(state.choosingVisibility, GoalDetailEvent.ChooseVisibility.shared)) {
                ChoiceList(
                    Text(.goalWhoSees),
                    options: state.visibilityOptions(detail: detail),
                    selected: detail.goal.visibility ?? "self", enabled: !state.saving
                ) { send(GoalDetailEvent.VisibilityChosen(visibility: $0)) }
            } label: {
                StripLabel(Text(.goalWhoSees), summary: Text(state.visibility(detail: detail)))
            }
            if state.offersSayWhenMet(detail: detail) {
                SayWhenMetToggle(isOn: state.sayWhenMet(detail: detail), line: state.sayWhenMetLine) {
                    send(GoalDetailEvent.SayWhenMetChanged(on: $0))
                }
                .disabled(state.saving)
            }
            if state.offersPauseOrSkip(detail: detail) {
                DisclosureGroup(isExpanded: strip(state.choosingPause, GoalDetailEvent.ChoosePause.shared)) {
                    pauseChoices(detail)
                } label: {
                    StripLabel(Text(.goalPauseOrSkip), summary: Text(state.pauseSummary(detail: detail)))
                }
            }
            if typeSize.isAccessibilitySize {
                // Beside the title at these sizes the line would break inside its words.
                AppListRow(opens: { send(GoalDetailEvent.Edit.shared) }) {
                    StripLabel(Text(.goalChange), summary: Text(.goalChangeLine))
                }
            } else {
                AppListRow(Text(.goalChange), summary: Text(.goalChangeLine)) { send(GoalDetailEvent.Edit.shared) }
            }
        }
    }

    /// Keep counting, Skip this week and Pause, then Pause's optional Until date.
    @ViewBuilder private func pauseChoices(_ detail: GoalHistory) -> some View {
        let options = state.pauseOptions(detail: detail)
        let chosen = state.pauseChoice(detail: detail)
        ChoiceList(
            Text(.goalPauseOrSkip),
            options: options.enumerated().map { index, option in
                ChoiceOption(key: String(index), title: option.label, line: option.help, unavailable: nil)
            },
            selected: options.firstIndex { $0.choice == chosen }.map { String($0) } ?? "",
            enabled: !state.saving
        ) { key in
            if let index = Int(key), index < options.count { send(GoalDetailEvent.PauseChosen(choice: options[index].choice)) }
        }
        OptionalDayRow(goal: .goalUntil, shown: state.pauseUntilShown, day: state.pauseUntil) {
            send(GoalDetailEvent.PauseUntilChanged(until: $0))
        }
    }

    /// A strip's open state as Kotlin holds it: opening sends its choose event, closing Dismiss.
    private func strip(_ open: Bool, _ choose: any GoalDetailEvent) -> Binding<Bool> {
        Binding(get: { open }, set: { send($0 ? choose : GoalDetailEvent.Dismiss.shared) })
    }

    private func send(_ event: any GoalDetailEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Goal") {
        SamplePages(Samples.goalDetail.merging(Samples.goalDetailVariants) { a, _ in a }) { state in
            NavigationStack { GoalDetailView(state: state) }
        }
    }
#endif
