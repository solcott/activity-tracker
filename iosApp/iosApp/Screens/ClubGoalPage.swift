import SwiftUI

/// A club goal's page (goals/club-goals), drawn from the states `ClubGoalPresenter` publishes as the shared `ClubGoalUi` lays it out: the
/// kicker over the name, the club's total against its target with the span's running total against even pace, then for members You gave
/// (or Join), Riders counted and Joined and the top riders with their own place, and a footer saying what counts and who sees it. The bar's
/// menu holds Leave goal, and Change, End and Delete (which asks first) for owners and admins. Every word, figure and chart is Kotlin's
/// (`ClubGoalState`, `ClubGoalTexts`, `GoalCharts`).
struct ClubGoalPage: View {
    let state: ClubGoalState
    @State private var headline = ListHeadline()
    @State private var titleGone = false

    private static let actions: [ClubGoalAction] = [.Leave, .Change, .End, .Delete]

    var body: some View {
        let content = state.content.data as? ClubGoalContent
        ContentStateView(state.content, as: ClubGoalContent.self, errorKind: .LoadGoal, retry: { send(ClubGoalEvent.Retry.shared) }) {
            loaded in
            list(loaded)
        }
        .pageTitle(content.map { Text(verbatim: state.name(page: $0)) } ?? Text(verbatim: ""), titleShown: titleGone) {
            if let content { menu(content) }
        }
        .alert(
            Text(.clubGoalDeleteTitle),
            isPresented: .shown(state.confirmingDelete) { send(ClubGoalEvent.ConfirmDelete(confirmed: false)) }
        ) {
            Button(role: .destructive) {
                send(ClubGoalEvent.ConfirmDelete(confirmed: true))
            } label: {
                Text(state.actionLabel(action: .Delete))
            }
            Button(.actionCancel, role: .cancel) {}
        } message: {
            Text(.clubGoalDeleteLine)
        }
    }

    @ViewBuilder private func menu(_ page: ClubGoalContent) -> some View {
        let offered = Self.actions.filter { state.offers(page: page, action: $0) }
        if !offered.isEmpty {
            Menu {
                ForEach(offered, id: \.self) { action in
                    Button(role: action == .Delete || action == .Leave ? .destructive : nil) {
                        send(event(action))
                    } label: {
                        Text(state.actionLabel(action: action))
                    }
                }
            } label: {
                AppIconLabel(.more)
            }
            .accessibilityLabel(Text(.clubGoalMore))
            .disabled(state.saving)
        }
    }

    private func event(_ action: ClubGoalAction) -> ClubGoalEvent {
        switch action {
        case .Leave: ClubGoalEvent.Leave.shared
        case .Change: ClubGoalEvent.Change.shared
        case .End: ClubGoalEvent.End.shared
        case .Delete: ClubGoalEvent.Delete.shared
        }
    }

    private func list(_ page: ClubGoalContent) -> some View {
        List {
            RefreshStatusView(state: state.content, errorKind: .LoadGoal) { send(ClubGoalEvent.Retry.shared) }.listStatusRow()
            ListErrorRow(state.error)
            head(page).listStatusRow()
            Section {
                VStack(alignment: .leading, spacing: 10) {
                    Text(state.progress(page: page)).font(.title2.weight(.semibold))
                    Text(state.line(page: page)).foregroundStyle(.secondary)
                    if let chart = state.chart(page: page) {
                        LineChartView(chart: chart, height: 160)
                    }
                }
                .padding(.vertical, 4)
            }
            if state.isMember(page: page) {
                figures(page)
                riders(page)
            }
            Section {
            } footer: {
                VStack(alignment: .leading, spacing: 4) {
                    Text(state.counts)
                    Text(state.whoSees(page: page))
                }
            }
        }
        .listStyle(.insetGrouped)
        .listHeadlineTitle($titleGone, headline)
    }

    private func head(_ page: ClubGoalContent) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            GoalKicker(text: state.kicker(page: page))
            Text(verbatim: state.name(page: page)).font(.title2.weight(.semibold)).accessibilityAddTraits(.isHeader)
                .onGeometryChange(for: CGFloat.self) {
                    $0.frame(in: .global).maxY
                } action: {
                    headline.placed(maxY: $0)
                }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// You gave (or Join, or not listed with List me), Riders counted and Joined.
    @ViewBuilder private func figures(_ page: ClubGoalContent) -> some View {
        Section {
            HStack(alignment: .center, spacing: 12) {
                Group {
                    if state.offersJoin(page: page) {
                        AppSecondaryButton(.clubGoalJoin, small: true) { send(ClubGoalEvent.Join.shared) }.disabled(state.saving)
                    } else if let gave = state.gave(page: page), !state.notListed(page: page) {
                        StatBlock(value: Text(gave), label: Text(.clubGoalYouGaveLabel), alignment: .leading, font: .headline)
                    } else {
                        Color.clear.frame(height: 1)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                StatBlock(
                    value: Text(state.contributors(page: page)), label: Text(.clubGoalRidersCounted), alignment: .leading, font: .headline
                )
                .frame(maxWidth: .infinity, alignment: .leading)
                StatBlock(value: Text(state.joined(page: page)), label: Text(.clubGoalJoinedLabel), alignment: .leading, font: .headline)
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            .padding(.vertical, 4)
            if state.notListed(page: page) {
                HStack {
                    Text(.clubGoalNotListed).foregroundStyle(.secondary)
                    Spacer(minLength: 8)
                    AppTextButton(.clubStatsListMe) { send(ClubGoalEvent.ListMe.shared) }
                }
            }
        }
    }

    /// The first three ranks (or the whole first page once All riders is chosen), then the member's own place while it isn't among them.
    @ViewBuilder private func riders(_ page: ClubGoalContent) -> some View {
        let shown = state.riders(page: page).elements(as: ClubLeaderEntry.self)
        if !shown.isEmpty {
            Section {
                ForEach(shown, id: \.actor.did.value) { riderRow(page, $0) }
                if state.offersAllRiders(page: page) {
                    AppTextButton(.clubGoalAllRiders) { send(ClubGoalEvent.AllRiders.shared) }
                }
            } header: {
                SectionHeader(Text(.clubGoalTopRiders))
            }
            if let own = state.ownRow(page: page) {
                Section {
                    riderRow(page, own)
                } header: {
                    SectionHeader(.leaderboardYourPlace)
                }
            }
        }
    }

    private func riderRow(_ page: ClubGoalContent, _ entry: ClubLeaderEntry) -> some View {
        RankRow(
            rank: state.rank(entry: entry), accented: state.isPodium(entry: entry), athlete: entry.actor,
            detail: state.riderDetail(entry: entry), value: AppStrings.string(state.riderValue(page: page, entry: entry)),
            own: state.isOwn(page: page, entry: entry), opens: { send(ClubGoalEvent.OpenRider(did: entry.actor.did.value)) })
    }

    private func send(_ event: ClubGoalEvent) {
        state.eventSink(event)
    }
}

#if DEBUG
    #Preview {
        SamplePages(Samples.clubGoal) { ClubGoalPage(state: $0) }
    }
#endif
