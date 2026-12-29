import SwiftUI

/// The athlete's Goals page (goals/goals-page), drawn from the states `GoalsPresenter` publishes as the shared `GoalsUi` lays it out: This
/// week (the kicker and sentence, the week strip, a row per weekly goal over its bar, a skipped one dimmed with Undo, and the last weeks as
/// bars), then a section per kind of longer goal (a span with its running total against even pace, or its bar; an event with its date
/// block), and the paused goals folded into one strip. With no goals it offers a goal of each kind. New goal and Pause goals are the bar's.
/// Every word, figure and chart is Kotlin's (`GoalsState`, `GoalTexts`, `GoalCharts`).
struct GoalsView: View {
    let state: GoalsState
    @State private var pausedOpen = false
    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        ContentStateView(state.content, as: GoalsPage.self, errorKind: .LoadGoals, retry: { send(GoalsEvent.Retry.shared) }) { page in
            list(page)
        }
        .pageTitle(Text(state.title)) { actions }
    }

    private func list(_ page: GoalsPage) -> some View {
        List {
            RefreshStatusView(state: state.content, errorKind: .LoadGoals) { send(GoalsEvent.Retry.shared) }.listStatusRow()
            ListErrorRow(state.error)
            if page.isEmpty {
                empty
            } else {
                if let week = page.week {
                    weekGroup(page, week)
                }
                let cards = page.cards.elements(as: GoalCard.self)
                ForEach(cards, id: \.kind) { card in
                    OpenGroup(top: PageRhythm.top(first: page.week == nil && card.kind == cards.first?.kind, titled: true)) {
                        ForEach(card.goals.elements(as: GoalView.self), id: \.uri.value) { goal in
                            switch card.kind {
                            case .Events: eventRow(goal)
                            case .Marks: markRow(goal)
                            case .Club: clubRow(goal)
                            default: longerRow(page, goal)
                            }
                        }
                    } heading: {
                        SectionHeader(Text(state.cardTitle(card: card)))
                    }
                }
                let paused = page.paused.elements(as: GoalView.self)
                if !paused.isEmpty {
                    OpenGroup(top: page.week == nil && cards.isEmpty ? 12 : PageRhythm.groupGap) {
                        DisclosureGroup(isExpanded: $pausedOpen) {
                            ForEach(paused, id: \.uri.value) { goal in
                                Button {
                                    open(goal)
                                } label: {
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text(state.name(goal: goal)).foregroundStyle(Color(.label))
                                        Text(GoalTexts.shared.paused(until: goal.pausedUntil)).font(.subheadline).foregroundStyle(
                                            .secondary)
                                    }
                                    .foregroundStyle(Color(.label))
                                }
                            }
                        } label: {
                            StripLabel(Text(.goalPausedStrip), summary: state.pausedLine(page: page).map { Text($0) })
                        }
                    }
                }
            }
        }
        .openPage()
        .pullToRefresh(refreshing: refreshing(state.content, .LoadGoals)) { send(GoalsEvent.Refresh.shared) }
    }

    /// This week: the kicker, the sentence, the week strip (own page only), a row per weekly goal and the last weeks as bars.
    private func weekGroup(_ page: GoalsPage, _ week: GoalWeek) -> some View {
        OpenGroup(top: 12) {
            VStack(alignment: .leading, spacing: 16) {
                VStack(alignment: .leading, spacing: 4) {
                    GoalKicker(text: state.weekKicker(week: week))
                    Text(state.weekSentence(week: week)).font(.title3.weight(.semibold))
                }
                if state.showsWeekStrip {
                    WeekStrip(
                        days: state.weekDays(week: week).elements(as: WeekDay.self),
                        spoken: AppStrings.string(state.weekStripSpoken(week: week)), onDay: { _ in })
                }
            }
            .openRow(bottom: 6)
            ForEach(week.goals.elements(as: GoalView.self), id: \.uri.value) { goal in weekRow(goal) }
            if let bars = state.recentBars(page: page) {
                VStack(alignment: .leading, spacing: 6) {
                    Text(bars.spoken).font(.caption).foregroundStyle(.secondary)
                    PeriodBars(chart: bars, height: 56, labelled: false)
                }
                // The last 8 weeks on the tile tone, set apart from this week's rows above.
                .padding(12)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 12, style: .continuous))
                .openRow(top: 8)
            }
        }
    }

    /// A weekly goal: its name and figure (with a check once met) over its bar, opening its page; skipped, it's dimmed with Skipped this
    /// week and Undo.
    private func weekRow(_ goal: GoalView) -> some View {
        let skipped = state.isSetAside(goal: goal)
        return VStack(spacing: 6) {
            HStack(spacing: 8) {
                HStack(spacing: 8) {
                    Text(state.name(goal: goal)).frame(maxWidth: .infinity, alignment: .leading).opacity(skipped ? 0.55 : 1)
                    if let badge = state.setAsideBadge(goal: goal) {
                        Text(badge).font(.caption).foregroundStyle(.secondary)
                    } else {
                        if let progress = state.progress(goal: goal) {
                            Text(progress).font(.subheadline.weight(.semibold))
                        }
                        if state.isMet(goal: goal) {
                            Image(AppIcon.check).font(.subheadline).foregroundStyle(Color.accentColor)
                        }
                    }
                }
                .accessibilityElement(children: .ignore)
                .accessibilityLabel(Text(state.spoken(goal: goal)))
                if state.offersUndoSkip(goal: goal) {
                    AppTextButton(.goalUndo) { send(GoalsEvent.Skip(uri: goal.uri.value, undo: true)) }
                }
            }
            GoalBar(
                share: state.share(goal: goal), pace: skipped ? nil : state.paceShare(goal: goal), dimmed: skipped)
            if let saidSo = state.saidSo(goal: goal), let by = state.markedBy(goal: goal) {
                // The activity showing the mark, to its athlete alone; it opens that activity, not the goal (goals/goal-met-marks).
                Button {
                    send(GoalsEvent.OpenActivity(uri: by.uri.value))
                } label: {
                    VStack(alignment: .leading, spacing: 2) {
                        HStack(spacing: 6) {
                            Image(AppIcon.goalMet)
                            Text(saidSo).font(.subheadline.weight(.medium))
                        }
                        if let line = state.markLine(goal: goal) {
                            Text(line).font(.footnote).foregroundStyle(.secondary)
                        }
                    }
                    // A button's label centres its lines; these read as a paragraph.
                    .multilineTextAlignment(.leading)
                    .frame(maxWidth: .infinity, alignment: .leading)
                }
                .tint(Color(.label))
            }
        }
        // A weekly goal shows only in this card, so its row is the way to its page; Undo keeps its own tap.
        .contentShape(Rectangle())
        .onTapGesture { open(goal) }
        .accessibilityAddTraits(.isButton)
        .accessibilityAction { open(goal) }
        .buttonStyle(.borderless)
    }

    /// A longer goal's running total on the page.
    private static let paceHeight: CGFloat = 96

    /// A longer goal: its name, its line ("248 km · 3 days ahead"), and its chart once its running total loads, else its bar.
    private func longerRow(_ page: GoalsPage, _ goal: GoalView) -> some View {
        let dimmed = state.isPaused(goal: goal)
        return Button {
            open(goal)
        } label: {
            VStack(alignment: .leading, spacing: 8) {
                HStack(spacing: 8) {
                    Text(state.name(goal: goal)).foregroundStyle(Color(.label)).frame(maxWidth: .infinity, alignment: .leading)
                    if state.isOwn { GoalAudience(visibility: goal.visibility) }
                }
                if let line = state.line(goal: goal) {
                    Text(line).font(.subheadline).foregroundStyle(.secondary)
                }
                if let chart = state.paceChart(page: page, goal: goal) {
                    LineChartView(chart: chart, height: Self.paceHeight, interactive: false).chartPanel()
                } else if state.chartsTotal(page: page, goal: goal) {
                    // A chart still loading keeps its height, so the card doesn't jump when it arrives.
                    GoalBar(share: state.share(goal: goal), pace: state.paceShare(goal: goal), dimmed: dimmed)
                        .frame(maxWidth: .infinity, minHeight: Self.paceHeight + 2 * ChartPanelStyle.padding, alignment: .bottomLeading)
                } else if goal.current != nil {
                    GoalBar(share: state.share(goal: goal), pace: state.paceShare(goal: goal), dimmed: dimmed)
                }
            }
            .foregroundStyle(Color(.label))
            .opacity(dimmed ? 0.55 : 1)
            .padding(.vertical, 4)
        }
    }

    /// A joined club goal (goals/club-goals), as a Distance & time goal is drawn: the club's avatar, the name, the club and sport, the club's
    /// total against pace and its chart, and the athlete's share or the not-listed line with List me; one whose club goal is gone says why,
    /// with Delete.
    private func clubRow(_ goal: GoalView) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Button {
                if let clubGoal = goal.clubGoal { send(GoalsEvent.OpenClubGoal(uri: clubGoal.uri.value)) }
            } label: {
                VStack(alignment: .leading, spacing: 8) {
                    HStack(spacing: 12) {
                        if let club = goal.clubGoal?.club { ClubAvatar(club: club, size: 36) }
                        VStack(alignment: .leading, spacing: 2) {
                            Text(state.name(goal: goal)).foregroundStyle(Color(.label))
                            if let line = state.clubLine(goal: goal) {
                                // The label's own colour: `.secondary` in a borderless button is a shade of its tint.
                                Text(line).font(.subheadline).foregroundStyle(Color(.secondaryLabel))
                            }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                    }
                    if let total = state.clubTotal(goal: goal) {
                        Text(total).font(.subheadline).foregroundStyle(Color(.label))
                    }
                    if let chart = state.clubChart(goal: goal) {
                        LineChartView(chart: chart, height: Self.paceHeight, interactive: false).chartPanel()
                    }
                    if let gave = state.clubGave(goal: goal) {
                        Text(gave).font(.subheadline.weight(.semibold)).foregroundStyle(Color(.label))
                    }
                }
            }
            .buttonStyle(.borderless)
            // A goal whose club goal is gone has no page to open, so only Delete answers a tap.
            .disabled(goal.clubGoal == nil)
            if state.offersDeleteGone(goal: goal) {
                AppDestructiveButton(.clubGoalDelete, small: true) { send(GoalsEvent.DeleteGone(uri: goal.uri.value)) }
            }
            if state.isNotListed(goal: goal) {
                NotListedRow(
                    text: ClubGoalTexts.shared.notListed,
                    onListMe: state.canListMe(goal: goal) ? { send(GoalsEvent.ListMe(uri: goal.uri.value)) } : nil)
            }
        }
        .padding(.vertical, 4)
    }

    /// An event's or a mark's name over its line, filling the row's width up to what trails it; at the largest text who sees it goes under
    /// them, or it would leave them a few letters.
    private func nameAndLine(_ goal: GoalView) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(state.name(goal: goal)).foregroundStyle(Color(.label))
            if let line = state.line(goal: goal) {
                Text(line).font(.subheadline).foregroundStyle(.secondary)
            }
            if state.isOwn && typeSize.isAccessibilitySize { GoalAudience(visibility: goal.visibility) }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// An event: its date block, name and line ("Under 3:30 · 21 weeks to go").
    private func eventRow(_ goal: GoalView) -> some View {
        Button {
            open(goal)
        } label: {
            HStack(spacing: 12) {
                GoalDateBlock(month: state.eventMonth(goal: goal), day: state.eventDay(goal: goal))
                nameAndLine(goal)
                if state.isOwn && !typeSize.isAccessibilitySize { GoalAudience(visibility: goal.visibility) }
            }
            .foregroundStyle(Color(.label))
        }
    }

    /// A mark: its name and line ("Best 4:05 · 5 s to go · by Jan 31"), and its best at the trailing end, with a check once met.
    private func markRow(_ goal: GoalView) -> some View {
        Button {
            open(goal)
        } label: {
            HStack(spacing: 8) {
                nameAndLine(goal)
                Text(state.markFigure(goal: goal)).font(.subheadline.weight(.semibold))
                if state.isMet(goal: goal) {
                    Image(AppIcon.check).font(.subheadline).foregroundStyle(Color.accentColor)
                }
                if state.isOwn && !typeSize.isAccessibilitySize { GoalAudience(visibility: goal.visibility) }
            }
            .foregroundStyle(Color(.label))
        }
    }

    /// Set your first goal: the line saying goals count as activities come in and stay Only me, then a row per kind with its example; on
    /// someone else's page, only that there are no goals to show.
    @ViewBuilder private var empty: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(state.emptyTitle).font(.title2.weight(.semibold))
            Text(state.emptyLine).foregroundStyle(.secondary)
        }
        .openRow(top: 12)
        if state.offersKinds {
            kinds
        }
        if let page = state.content.data as? GoalsPage {
            fromYourClubs(page)
        }
    }

    /// From your clubs: the athlete's clubs' goals in progress, each with an outlined Join (goals/club-goals).
    @ViewBuilder private func fromYourClubs(_ page: GoalsPage) -> some View {
        let goals = page.fromClubs.elements(as: ClubGoalView.self)
        if !goals.isEmpty {
            OpenGroup {
                ForEach(goals, id: \.uri.value) { goal in
                    HStack(spacing: 12) {
                        Button {
                            send(GoalsEvent.OpenClubGoal(uri: goal.uri.value))
                        } label: {
                            HStack(spacing: 12) {
                                ClubAvatar(club: goal.club, size: 36)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text(goal.record.name).foregroundStyle(Color(.label))
                                    Text(state.fromClubsLine(goal: goal)).font(.subheadline).foregroundStyle(Color(.secondaryLabel))
                                }
                                .frame(maxWidth: .infinity, alignment: .leading)
                            }
                        }
                        .buttonStyle(.borderless)
                        AppSecondaryButton(.clubGoalJoin, small: true) { send(GoalsEvent.JoinClubGoal(uri: goal.uri.value)) }
                    }
                }
            } heading: {
                // Its line is the group's help, under its title, as the shared page sets it.
                SectionHeader(.clubGoalFromYourClubs, help: .clubGoalFromYourClubsLine)
            }
        }
    }

    /// A row per kind of goal with its example, opening New goal on the athlete's own page.
    @ViewBuilder private var kinds: some View {
        OpenGroup(top: 12) {
            ForEach(GoalsPackage.goalKinds.elements(as: String.self), id: \.self) { kind in
                if state.offersNew {
                    AppListRow(Text(state.kindName(kind: kind)), summary: Text(state.kindExample(kind: kind))) {
                        send(GoalsEvent.New(kind: kind))
                    }
                } else {
                    AppListRow(Text(state.kindName(kind: kind)), summary: Text(state.kindExample(kind: kind)))
                }
            }
        }
    }

    /// New goal, and a menu holding Pause goals, as the shared page's bar has them.
    @ViewBuilder private var actions: some View {
        if state.offersNew {
            AppIconButton(.add, label: .goalNew) { send(GoalsEvent.New(kind: nil)) }
        }
        if let page = state.content.data as? GoalsPage, state.offersPauseSeveral(page: page) {
            Menu {
                Button(.goalPausesTitle) { send(GoalsEvent.PauseSeveral.shared) }
            } label: {
                AppIconLabel(.more)
            }
            .accessibilityLabel(Text(.goalMore))
        }
    }

    private func open(_ goal: GoalView) {
        send(GoalsEvent.Open(uri: goal.uri.value))
    }

    private func send(_ event: any GoalsEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview("Goals") {
        SamplePages(Samples.goals.merging(Samples.goalsVariants) { a, _ in a }) { state in NavigationStack { GoalsView(state: state) } }
    }
#endif
