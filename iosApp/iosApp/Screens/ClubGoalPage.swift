import SwiftUI

/// A club goal's page (goals/club-goals), drawn from the states `ClubGoalPresenter` publishes as the shared `ClubGoalUi` lays it out: the
/// kicker over the name, the club's total against its target with the span's running total against even pace, then for members You gave
/// (or Join), how many counted and Joined and the board's top people with their own place, all named by the goal's sport, and a footer
/// saying what counts, who sees it and, to a non-member, to join the club. The bar's menu holds Leave goal, and Change, End and Delete
/// (which asks first) for owners and admins.
/// Every word, figure and chart is Kotlin's (`ClubGoalState`, `ClubGoalTexts`, `GoalCharts`).
struct ClubGoalPage: View {
    let state: ClubGoalState
    @State private var headline = ListHeadline()
    @State private var titleGone = false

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
        let items = state.menu(page: page).elements(as: ClubGoalMenuItem.self)
        if !items.isEmpty {
            Menu {
                ForEach(items, id: \.action) { item in
                    Button(role: item.destructive ? .destructive : nil) {
                        send(item.event)
                    } label: {
                        Text(item.label)
                    }
                }
            } label: {
                AppIconLabel(.more)
            }
            .accessibilityLabel(Text(.clubGoalMore))
            .disabled(state.saving)
        }
    }

    private func list(_ page: ClubGoalContent) -> some View {
        List {
            RefreshStatusView(state: state.content, errorKind: .LoadGoal) { send(ClubGoalEvent.Retry.shared) }.listStatusRow()
            ListErrorRow(state.error)
            GoalHead(kicker: state.kicker(page: page), name: Text(verbatim: state.name(page: page)), headline: headline).openRow(top: 12)
            OpenGroup(top: 12) {
                GoalFigureCard(figure: state.progress(page: page), line: state.line(page: page)) {
                    if let chart = state.chart(page: page) {
                        LineChartView(chart: chart, height: 160).chartPanel()
                    }
                }
                .openInsets(top: 11, bottom: 0)
            }
            if state.isMember(page: page) {
                figures(page)
                riders(page)
            }
            VStack(alignment: .leading, spacing: 4) {
                Text(state.counts)
                Text(state.whoSees(page: page))
                if let joinClub = state.joinClub(page: page) { Text(joinClub) }
            }
            .font(.footnote)
            .foregroundStyle(.secondary)
            .openRow(top: PageRhythm.groupGap, bottom: 16)
        }
        .openPage()
        .listHeadlineTitle($titleGone, headline)
    }

    /// You gave (or Join, or not listed with List me), how many counted (named by the goal's sport) and Joined.
    private func figures(_ page: ClubGoalContent) -> some View {
        OpenGroup {
            // One under another where large text can't hold them side by side.
            ViewThatFits(in: .horizontal) {
                EqualColumns(spacing: 12, centered: true) { figureColumns(page) }
                VStack(alignment: .leading, spacing: 8) { figureColumns(page) }
            }
            .openInsets(top: 0, bottom: 0)
            .openQuiet()
            notListedRow(page)
        }
    }

    @ViewBuilder private func figureColumns(_ page: ClubGoalContent) -> some View {
        firstFigure(page)
        StatBlock(
            value: Text(state.contributors(page: page)), label: Text(state.countedLabel(page: page)), alignment: .leading, font: .headline)
        StatBlock(value: Text(state.joined(page: page)), label: Text(.clubGoalJoinedLabel), alignment: .leading, font: .headline)
    }

    /// Join, or You gave, or, while the member isn't listed, an empty first column so the other two keep their places.
    @ViewBuilder private func firstFigure(_ page: ClubGoalContent) -> some View {
        if state.offersJoin(page: page) {
            AppSecondaryButton(.clubGoalJoin, small: true) { send(ClubGoalEvent.Join.shared) }.disabled(state.saving)
        } else if let gave = state.gave(page: page), !state.notListed(page: page) {
            StatBlock(value: Text(gave), label: Text(.clubGoalYouGaveLabel), alignment: .leading, font: .headline)
        } else {
            Color.clear.frame(width: 0, height: 0)
        }
    }

    /// The note that the member isn't listed in the club's stats, with List me unless they left every club's.
    @ViewBuilder private func notListedRow(_ page: ClubGoalContent) -> some View {
        if state.notListed(page: page) {
            NotListedRow(text: ClubGoalTexts.shared.notListed, onListMe: state.canListMe(page: page) ? { listMe() } : nil)
        }
    }

    /// The first three ranks (or the whole first page once All is chosen), named by the goal's sport, then the member's own place while it
    /// isn't among them.
    @ViewBuilder private func riders(_ page: ClubGoalContent) -> some View {
        let shown = state.riders(page: page).elements(as: ClubLeaderEntry.self)
        if !shown.isEmpty {
            OpenGroup {
                ForEach(shown, id: \.actor.did.value) { riderRow(page, $0) }
                if state.offersAllRiders(page: page) {
                    AppTextButton(state.allLabel(page: page)) { send(ClubGoalEvent.AllRiders.shared) }.openQuiet()
                }
            } heading: {
                SectionHeader(Text(state.topTitle(page: page)))
            }
            if let own = state.ownRow(page: page) {
                YourPlaceSection { riderRow(page, own) }
            }
        }
    }

    private func riderRow(_ page: ClubGoalContent, _ entry: ClubLeaderEntry) -> some View {
        RankRow(
            rank: state.rank(entry: entry), accented: state.isPodium(entry: entry), athlete: entry.actor,
            detail: state.riderDetail(entry: entry), value: AppStrings.string(state.riderValue(page: page, entry: entry)),
            own: state.isOwn(page: page, entry: entry), opens: { send(ClubGoalEvent.OpenRider(did: entry.actor.did.value)) })
    }

    private func listMe() {
        send(ClubGoalEvent.ListMe.shared)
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
