import SwiftUI

/// The wide feed's side pane (feed/feed-cards), beside the timeline once a side pane fits (`SidePane`): Coming up, the next events
/// across the athlete's clubs, each opening its page, while they have clubs; then Find athletes, whose field opens Search with what was
/// typed. Every word and condition is Kotlin's (`FeedSideTexts`, `FeedSide`), shared with the Compose column.
struct FeedSideView: View {
    let side: FeedSide
    let send: (any FeedEvent) -> Void
    @State private var find: TextFieldModel
    @Environment(\.clock) private var clock

    init(side: FeedSide, send: @escaping (any FeedEvent) -> Void) {
        self.side = side
        self.send = send
        _find = State(initialValue: TextFieldModel(side.find))
    }

    var body: some View {
        List {
            if side.showsComingUp {
                comingUp
            }
            findAthletes
        }
        .openPage(edges: OpenEdges())
    }

    /// The events, or that none is coming up, under the load's progress or failure (ui/content-loading), the failure as a row of the
    /// card in the pane's smaller type rather than a page's centred message.
    private var comingUp: some View {
        OpenGroup(top: 24) {
            ContentStateRows(side.upcomingShown, compact: true, retry: retry) {
                ForEach(side.events, id: \.event.uri.value) { (upcoming: UpcomingClubEvent) in
                    AppItemRow(
                        Text(upcoming.event.name),
                        lines: [Text(FeedSideTexts.shared.summary(upcoming: upcoming, zone: clock.kotlinZone))],
                        opens: { send(side.openEvent(upcoming: upcoming)) })
                }
                if side.noneComingUp {
                    Text(FeedSideTexts.shared.noEvents()).font(.subheadline).foregroundStyle(.secondary)
                }
                RefreshStatusView(state: side.upcoming, errorKind: .LoadUpcomingEvents, retry: retry).listStatusRow()
            }
        } heading: {
            SectionHeader(FeedSideTexts.shared.comingUp())
        }
    }

    private var findAthletes: some View {
        OpenGroup(top: side.showsComingUp ? PageRhythm.sectionGap : 24) {
            AppTextField(
                label: FeedSideTexts.shared.findAthletes(), model: find, state: side.find, layout: .listRow,
                options: TextFieldOptions(capitalization: .never, autocorrection: false, submitLabel: .search),
                hint: Text(FeedSideTexts.shared.findHint())
            ) { send(FeedEvent.Find.shared) }
            .fieldBox()
            .openQuiet()
            Text(FeedSideTexts.shared.findLine()).font(.footnote).foregroundStyle(.secondary).openRow()
        } heading: {
            SectionHeader(FeedSideTexts.shared.findAthletes())
        }
    }

    private func retry() {
        send(FeedEvent.RetrySide.shared)
    }
}
