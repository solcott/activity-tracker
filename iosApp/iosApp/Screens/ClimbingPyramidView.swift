import SwiftUI

/// An athlete's climbing pyramid (climbing/route-ticks), pushed over their profile from its Climbing card, drawn from the states
/// `ClimbingPyramidPresenter` publishes: the Routes and Boulders chips (a chip only for a kind with sends), the period's menu chip (12
/// months or All time) and, when the kind has sends in several systems, a chip per system; then Hardest, Sends and Most at as Stat
/// Blocks, the pyramid (`PyramidChartView`) whose bars list a grade's routes under it when tapped, each opening the route. Titled Climbing
/// with whose it is under it. Every word is Kotlin's (`ClimbingPyramidState`, `RouteTexts`).
struct ClimbingPyramidView: View {
    let state: ClimbingPyramidState

    var body: some View {
        ContentStateView(state.content, errorKind: .LoadPyramid, retry: retry) {
            List {
                RefreshStatusView(state: state.content, errorKind: .LoadPyramid, retry: retry).listStatusRow()
                Section {
                    choices
                }
                if let chart = state.chart {
                    Section {
                        FigureRow(state.figures, spacing: 0, font: .headline).padding(.vertical, 4)
                    }
                    Section {
                        PyramidChartView(chart: chart, selected: state.grade) { send(ClimbingPyramidEvent.SelectGrade(grade: $0)) }
                            .padding(.vertical, 8)
                    } footer: {
                        Text(state.caption)
                    }
                    if let grade = state.shownGrade {
                        Section {
                            ForEach(Array(grade.routes.enumerated()), id: \.offset) { _, sent in
                                RouteRow(route: sent.route, best: sent.result) {
                                    send(ClimbingPyramidEvent.OpenRoute(uri: sent.route.uri.value))
                                }
                            }
                        } header: {
                            SectionHeader(Text(state.gradeHeading(grade: grade)))
                        }
                    }
                } else {
                    EmptyMessage(state.empty).listStatusRow()
                }
            }
        }
        .pageTitle(Text(state.title), subtitle: state.name.map { Text(verbatim: $0) })
    }

    /// The kind chips, the period's menu chip and, with several systems, a chip per system, wrapping.
    private var choices: some View {
        VStack(alignment: .leading, spacing: 8) {
            FlowRow {
                ForEach(state.kinds.elements(as: String.self), id: \.self) { kind in
                    let chosen = kind == state.shownKind
                    AppChip(filled: chosen) {
                        send(ClimbingPyramidEvent.SelectKind(kind: kind))
                    } label: {
                        Text(state.kindLabel(kind: kind))
                    }
                    .accessibilityAddTraits(chosen ? .isSelected : [])
                }
                AppMenuChip(
                    nil, filled: false,
                    selection: Binding(get: { state.period }, set: { send(ClimbingPyramidEvent.SelectPeriod(period: $0)) }),
                    options: ClimbingPyramidState.Companion.shared.PERIODS.elements(as: String.self),
                    optionLabel: { AppStrings.string(state.periodLabel(period: $0)) })
            }
            if state.offersSystems {
                FlowRow {
                    ForEach(state.systems.elements(as: String.self), id: \.self) { system in
                        let shown = state.isShown(system: system)
                        AppChip(filled: shown) {
                            send(ClimbingPyramidEvent.SelectSystem(system: system))
                        } label: {
                            Text(state.systemLabel(system: system))
                        }
                        .accessibilityAddTraits(shown ? .isSelected : [])
                    }
                }
            }
        }
        .padding(.vertical, 4)
    }

    private func retry() {
        send(ClimbingPyramidEvent.Retry.shared)
    }

    private func send(_ event: any ClimbingPyramidEvent) {
        state.eventSink(event)
    }
}

/// The profile's Climbing card (climbing/route-ticks), after the Goals card, as the shared `ProfileClimbingCard`: the hardest route and
/// the hardest boulder as Stat Blocks beside a still mini-pyramid of the system with the most sends, then "47 sends in 12 months" with the
/// disclosure mark; the whole card opens the pyramid page.
struct ProfileClimbingCard: View {
    let state: ProfileState
    let open: () -> Void

    var body: some View {
        Section {
            Button(action: open) {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(alignment: .center, spacing: 16) {
                        FigureRow(state.climbingFigures, spacing: 12, font: .headline)
                        if let chart = state.climbingChart {
                            PyramidChartView(chart: chart, compact: true).frame(width: 96)
                        }
                    }
                    HStack {
                        Text(state.climbingSends).font(.subheadline).foregroundStyle(.secondary)
                        Spacer(minLength: 8)
                        DisclosureMark()
                    }
                }
                .padding(.vertical, 4)
                .foregroundStyle(Color(.label))
                .contentShape(Rectangle())
            }
            .buttonStyle(.plain)
        } header: {
            SectionHeader(Text(state.climbingTitle))
        }
    }
}

#if DEBUG
    #Preview("Climbing pyramid") {
        SamplePages(Samples.climbingPyramid) { state in NavigationStack { ClimbingPyramidView(state: state) } }
    }
#endif
