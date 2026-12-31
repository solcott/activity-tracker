import SwiftUI

// The pieces of a ranked board (segments' leaderboards and Mayors, dive sites' Regulars) the three native boards share, as the shared
// `RankBoards.kt` is. What each choice offers and says, and which ranks are accented, is Kotlin's (`BoardChoice`, `RankBoardTexts`,
// `SegmentBoardTexts`, `SiteRegularsTexts`, the states' getters).

/// A board's choices over its entries: the segmented one, when there is one, then the menus in a row that wraps, together in one of
/// the list's status rows, so they read as part of the page and take one row's padding.
struct BoardFilters<Segments: View, Menus: View>: View {
    @Environment(\.openEdges) private var edges
    private let segments: Segments
    private let menus: Menus

    init(@ViewBuilder segments: () -> Segments, @ViewBuilder menus: () -> Menus) {
        self.segments = segments()
        self.menus = menus()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            if Segments.self != EmptyView.self {
                segments
            }
            // Wrapping onto a second line when they don't fit, as the shared filters' FlowRow does.
            FlowRow { menus }
        }
        .listRowInsets(EdgeInsets(top: 4, leading: edges?.leading ?? 16, bottom: 4, trailing: edges?.trailing ?? 16))
        .listStatusRow()
    }
}

/// A view of one of a board's choices that sends the option chosen (`BoardSegments`, `BoardMenu`), made with the choice first.
protocol BoardChoiceView: View {
    var choice: BoardChoice { get }
    var send: (String?) -> Void { get }

    init(choice: BoardChoice, send: @escaping (String?) -> Void)
}

extension BoardChoiceView {
    init(_ choice: BoardChoice, send: @escaping (String?) -> Void) {
        self.init(choice: choice, send: send)
    }
}

/// A board's choice as a segmented control of its options (All time, This year, This month), sending the option chosen.
struct BoardSegments: BoardChoiceView {
    let choice: BoardChoice
    let send: (String?) -> Void

    var body: some View {
        let options = choice.options.elements(as: BoardOption.self)
        Picker(selection: .chosenIndex(in: options, isChosen: choice.isChosen(option:)) { send($0.value) }) {
            ForEach(options.indices, id: \.self) { index in
                Text(options[index].label).tag(index)
            }
        } label: {
            Text(choice.label)
        }
        .segmentedChoice()
        .labelsHidden()
    }
}

/// A segment board's choices as menus in the caller's row (`BoardFilterFields`, shared by the leaderboard and the Mayors board): the date
/// range, the scope, the type while there are several to choose, then the age group, weight class (in `units`) and gender, then race
/// efforts on a raced segment, each its own chip naming its choice, each choice sent to the fields' own sink. While race efforts are
/// hidden their chip leads the row instead, so a phone's narrow row never scrolls the cause of a thinner board out of sight
/// (`raceEffortsLead`, which the row's `boardChips(resetting:)` takes so it starts over at its leading edge when the chip moves).
struct SegmentBoardMenus: View {
    let fields: BoardFilterFields
    let units: UnitSystem

    /// Whether the race efforts chip leads the row: while it hides race efforts (segments/segment-leaderboards).
    static func raceEffortsLead(_ fields: BoardFilterFields) -> Bool { fields.raceEffortsChoice?.narrows == true }

    var body: some View {
        let lead = Self.raceEffortsLead(fields)
        if lead { raceEffortsMenu }
        BoardMenu(fields.periodChoice) { if let period = $0 { fields.eventSink(BoardFilterEvent.PeriodChanged(period: period)) } }
        BoardMenu(fields.scopeChoice) { if let scope = $0 { fields.eventSink(BoardFilterEvent.ScopeChanged(scope: scope)) } }
        if let type = fields.typeChoice {
            BoardMenu(type) { if let board = $0 { fields.eventSink(BoardFilterEvent.BoardChanged(board: board)) } }
        }
        BracketMenus(
            ageGroup: fields.ageGroupChoice, weightClass: fields.weightClassChoice(units: units), gender: fields.genderChoice,
            send: fields.eventSink)
        if !lead { raceEffortsMenu }
    }

    /// A raced segment's leaderboard only (segments/segment-leaderboards).
    @ViewBuilder private var raceEffortsMenu: some View {
        if let raceEfforts = fields.raceEffortsChoice {
            BoardMenu(raceEfforts) { fields.eventSink(fields.raceEffortsEvent(value: $0)) }
        }
    }
}

/// A board's brackets as menus in the caller's row: age group, weight class and gender, each sent to the fields' sink.
struct BracketMenus: View {
    let ageGroup: BoardChoice
    let weightClass: BoardChoice
    let gender: BoardChoice
    let send: (any BoardFilterEvent) -> Void

    var body: some View {
        BoardMenu(ageGroup) { send(BoardFilterEvent.AgeGroupChanged(ageGroup: $0)) }
        BoardMenu(weightClass) { send(BoardFilterEvent.WeightClassChanged(weightClass: $0)) }
        BoardMenu(gender) { send(BoardFilterEvent.GenderChanged(gender: $0)) }
    }
}

extension View {
    /// Pins a board's `chips` in one row under the navigation bar (segments/segment-leaderboards), scrolling sideways when they don't fit
    /// and never wrapping, with the list starting right under them. The list scrolls under the row as it does under the system's bar:
    /// with the scroll edge effect on iOS 26, and over the bar material with a hairline before it. A change of `resetting` scrolls the
    /// row back to its leading edge (a chip that moved to lead it). Over an `open` page's list it starts where the list's text does.
    func boardChips(resetting: Bool = false, open: Bool = false, @ViewBuilder _ chips: () -> some View) -> some View {
        let row = ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) { chips() }
                .padding(.vertical, 8)
        }
        .scrollBounceBehavior(.basedOnSize, axes: .horizontal)
        .modifier(BoardBarEdges(open: open, margin: 16, scrolls: true))
        .id(resetting)
        return contentMargins(.top, 4, for: .scrollContent).pageBar { row }
    }
}

extension View {
    /// This bar's content on the edges of the open page's list it stands over.
    func openBarEdges() -> some View { modifier(BoardBarEdges(open: true, margin: PageRhythm.gutter)) }
}

/// A board's bar, its chips or the viewer's own place, on the edges of the list it stands over: an `open` page's text, else `margin` in.
private struct BoardBarEdges: ViewModifier {
    let open: Bool
    let margin: CGFloat
    /// Whether the bar scrolls sideways, so its content passes the edges as it moves.
    var scrolls = false
    @State private var measured = OpenEdges()

    func body(content: Content) -> some View {
        let edges = open ? measured : OpenEdges(leading: margin, trailing: margin)
        let insets = EdgeInsets(top: 0, leading: edges.leading, bottom: 0, trailing: edges.trailing)
        Group {
            if scrolls { content.contentMargins(.horizontal, insets, for: .scrollContent) } else { content.padding(insets) }
        }
        .frame(maxWidth: .infinity)
        .onGeometryChange(for: OpenEdges.self) {
            .of(width: $0.size.width)
        } action: {
            measured = $0
        }
    }
}

/// A board's choice as a filter menu of its options, filled while it narrows the board, or its label alone when there is only one
/// option (a segment with one type).
struct BoardMenu: BoardChoiceView {
    let choice: BoardChoice
    let send: (String?) -> Void

    var body: some View {
        let options = choice.options.elements(as: BoardOption.self)
        if choice.offersMenu {
            AppMenuChip(
                nil, filled: choice.narrows,
                selection: .chosenIndex(in: options, isChosen: choice.isChosen(option:)) { send($0.value) },
                options: Array(options.indices), optionLabel: { AppStrings.string(options[$0].label) })
        } else {
            Text(choice.label).font(.subheadline.weight(.medium)).padding(.vertical, 6)
        }
    }
}

/// The winner's band (segments/segment-leaderboards, DESIGN.md "Winner's band"), in the first entry's place on a full board: the app's
/// dusk with the athlete's picture, their name (with "You" when it is the viewer's) and the entry's day line, and the time or count as the
/// largest figure on the screen, in gold, led by a Mayor's crown and followed by a count's unit. The figure stands under the name on a
/// phone and at the trailing edge, on the picture's line, from 600 points; it never wraps. It opens what the entry's row would, and
/// VoiceOver reads it as one, in the shared words.
struct WinnerBand: View {
    let leader: BoardLeader
    let opens: () -> Void

    @Environment(\.openEdges) private var edges
    @Environment(\.dynamicTypeSize) private var typeSize
    @ScaledMetric(relativeTo: .largeTitle) private var figureSize: CGFloat = 56
    private static let pictureSize: CGFloat = 72

    var body: some View {
        let wide = edges?.bleeds == false
        Button(action: opens) {
            HStack(spacing: 12) {
                if wide {
                    HStack(spacing: 16) {
                        who
                        figure
                    }
                } else {
                    VStack(alignment: .leading, spacing: 12) {
                        who
                        figure
                    }
                }
                DisclosureMark()
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .onHeader()
        .openInsets(vertical: 20)
        .listRowSeparator(.hidden)
        .rowBand(Color(.shellDusk))
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(leader.spoken))
        .accessibilityAddTraits(.isButton)
        .accessibilityAction(.default, opens)
    }

    /// The picture beside the name and day, or over them at the accessibility sizes, where a name has no room beside it.
    private var who: some View {
        let layout =
            typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .leading, spacing: 10)) : AnyLayout(HStackLayout(spacing: 16))
        let name = AppStrings.string(leader.name)
        return layout {
            Avatar(account: leader.athlete, name: name, size: Self.pictureSize)
                .overlay(Circle().strokeBorder(HeaderColors.ink, lineWidth: 2))
            VStack(alignment: .leading, spacing: 2) {
                HStack(alignment: .firstTextBaseline, spacing: 8) {
                    Text(verbatim: name).font(.title3.weight(.semibold))
                    if leader.own {
                        Text(.rankBoardYou)
                            .font(.caption.weight(.bold))
                            .foregroundStyle(HeaderColors.onGold)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 2)
                            .background(HeaderColors.gold, in: Capsule())
                            .fixedSize()
                    }
                }
                // A race board says the day above, so its band has no line here at all.
                if leader.day != nil || leader.mark != nil {
                    HStack(spacing: 8) {
                        if let day = leader.day {
                            Text(day).font(.subheadline).foregroundStyle(HeaderColors.muted)
                        }
                        MarkBadge(text: leader.mark)
                    }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
    }

    /// The time or count on one line, shrinking to the width; its size grows with the text only a little, being the largest already.
    private var figure: some View {
        HStack(alignment: .firstTextBaseline, spacing: 8) {
            if leader.crowned {
                Image(AppIcon.crown).font(.title.weight(.semibold))
            }
            Text(leader.figure)
                .font(.system(size: min(figureSize, 67), weight: .bold).monospacedDigit())
            if let unit = leader.unit {
                Text(unit).font(.headline)
            }
        }
        .foregroundStyle(HeaderColors.gold)
        .lineLimit(1)
        .minimumScaleFactor(0.4)
    }
}

/// An entry of a ranked board: the winner's band when it is the board's `leader`, else its `row`. The band `opens` what the row would.
struct BoardEntryRow<Row: View>: View {
    let leader: BoardLeader?
    let athlete: ProfileViewBasic
    let opens: () -> Void
    @ViewBuilder let row: Row

    var body: some View {
        if let leader, leader.athlete.did.value == athlete.did.value {
            WinnerBand(leader: leader, opens: opens)
        } else {
            row
        }
    }
}

/// One athlete's place on a board: the rank (a gold medallion on the podium or for the leader), their picture and name, a line under it
/// (the day of the effort, or the day the count was reached), a `note` under that when there is one (the viewer's gap to first), and the
/// value (a time or a count) in figures of equal width, with how far it is behind first under it, kept whole while the name wraps, opening
/// what the entry opens. The viewer's `own` row has a tinted background in a list and a heavier name, and says "You" to VoiceOver.
struct RankRow: View {
    let rank: any AppText
    let accented: Bool
    /// Whose place it is; nil for the viewer's own place a board holds apart from its rows (a race's finish), named by `name`.
    let athlete: ProfileViewBasic?
    /// A name in the athlete's place: "You" on the viewer's own pinned finish.
    var name: String?
    /// The line under the name (a day); nil when the board says it once above its rows.
    let detail: (any AppText)?
    let value: String
    /// How far behind first it is, muted under the value ("+0:15"), said in words.
    var gap: RowGap?
    /// A mark after `detail` (a race effort's Race mark, segments/segment-leaderboards).
    var badge: (any AppText)?
    var own = false
    var note: (any AppText)?
    /// Without a rank cell the avatar leads (a route's ascents, climbing/route-ticks; the rank-less init below).
    var showsRank = true
    /// A view in the value's place (an ascent's result chip); nil shows `value`.
    var trailing: AnyView?
    let opens: () -> Void

    @ScaledMetric(relativeTo: .headline) private var rankWidth: CGFloat = 26

    var body: some View {
        let name = self.name ?? athlete.map { AppStrings.string(LabelText.shared.name(account: $0)) } ?? ""
        let title = Text(verbatim: name).fontWeight(own ? .semibold : nil)
        // The day in the footnote's size, as the shared row's small line; it wraps beside a long count rather than shrinking.
        let lines = (detail.map { [Text($0).font(.footnote)] } ?? []) + noteLine
        Group {
            if let trailing {
                AppItemRow(title, lines: lines, opens: opens) {
                    leading(name)
                } trailing: {
                    trailing
                }
                .lineMark(badge)
            } else {
                AppItemRow(
                    title, lines: lines, summary: Text(verbatim: value).font(.headline.monospacedDigit()).foregroundStyle(.primary),
                    opens: opens
                ) { leading(name) }
                .summaryNote(gap.map { Text($0.short).accessibilityLabel(Text($0.spoken)) })
                .lineMark(badge)
            }
        }
        .accessibilityValue(own ? Text(.rankBoardYou) : Text(verbatim: ""))
        .rowBand(own ? Color.accentColor.opacity(0.12) : nil)
    }

    /// The rank (or nothing) and the avatar.
    private func leading(_ name: String) -> some View {
        HStack(spacing: 10) {
            // The list insets a separator to a row's first text, which a centred rank moves, so every row's separator starts at the
            // rank column instead.
            if !showsRank {
                EmptyView()
            } else {
                rankMark
                    // Centred, so plain ranks and medallions share one centre line.
                    .frame(minWidth: rankWidth, alignment: .center)
                    // A long rank ("140") widens its column rather than wrapping.
                    .fixedSize()
                    .alignmentGuide(.listRowSeparatorLeading) { $0[.leading] }
            }
            // The shared row's size, leaving the day line room beside a count.
            Avatar(account: athlete, name: name, size: 36)
        }
    }

    /// An accented rank on a gold medallion, the same in light and dark, else the plain number.
    @ViewBuilder private var rankMark: some View {
        let number = Text(rank).font(.headline.monospacedDigit())
        if accented {
            number
                .foregroundStyle(HeaderColors.onGold)
                .frame(minWidth: rankWidth, minHeight: rankWidth)
                .background(HeaderColors.gold, in: Capsule())
        } else {
            number.foregroundStyle(Color.primary)
        }
    }

    private var noteLine: [Text] {
        note.map { [Text($0).font(.footnote)] } ?? []
    }
}

extension RankRow {
    /// A place with no rank, the avatar leading, whose value is a view of its own: a route's ascent with its result chip
    /// (climbing/route-ticks).
    init(
        athlete: ProfileViewBasic?, detail: any AppText, own: Bool, note: (any AppText)?, opens: @escaping () -> Void,
        @ViewBuilder trailing: () -> some View
    ) {
        self.init(
            rank: AppText.Companion.shared.written(text: ""), accented: false, athlete: athlete, detail: detail, value: "", own: own,
            note: note, showsRank: false, trailing: AnyView(trailing()), opens: opens)
    }
}

/// The viewer's own place under "Your place", in a bar fixed to the bottom of a board while they aren't among the entries loaded
/// (`pinnedPlace`, a `pageBar`), which the list scrolls under and insets to.
struct YourPlace<Row: View>: View {
    private let open: Bool
    private let row: Row

    /// `open` lines it up with an open page's list, else with the system's grouped one.
    init(open: Bool = false, @ViewBuilder row: () -> Row) {
        self.open = open
        self.row = row()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(.leaderboardYourPlace).font(.footnote.weight(.semibold)).foregroundStyle(.secondary)
                .accessibilityAddTraits(.isHeader)
            row
        }
        .padding(.vertical, 10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .modifier(BoardBarEdges(open: open, margin: 20))
    }
}

extension View {
    /// This board with the viewer's own place, when `own` is set, pinned under it in a `YourPlace` bar.
    func pinnedPlace<Row: View>(_ own: Bool, open: Bool = false, @ViewBuilder row: @escaping () -> Row) -> some View {
        pageBar(edge: .bottom) {
            if own {
                YourPlace(open: open, row: row)
            }
        }
    }
}

/// The viewer's own place as a group of its own under a board's rows, headed "Your place", while it isn't among them (a club's
/// board, a club goal's riders); `pinnedPlace` is a full board's.
struct YourPlaceSection<Row: View>: View {
    private let row: Row

    init(@ViewBuilder row: () -> Row) {
        self.row = row()
    }

    var body: some View {
        OpenGroup(top: PageRhythm.groupGap) {
            row
        } heading: {
            SectionHeader(.leaderboardYourPlace)
        }
    }
}

/// That the viewer isn't listed on a board (a club's stats, a club goal's riders), muted across the row, then List me while `onListMe`
/// is given: a member who left every club's stats gets the note alone, since only Settings lists them again. As the shared
/// `NotListedRow`.
struct NotListedRow: View {
    let text: any AppText
    let onListMe: (() -> Void)?

    var body: some View {
        HStack {
            Text(text).font(.subheadline).foregroundStyle(.secondary).frame(maxWidth: .infinity, alignment: .leading)
            if let onListMe {
                Spacer(minLength: 8)
                AppTextButton(.clubStatsListMe, action: onListMe)
            }
        }
    }
}

/// Two `LeaderCardView`s side by side (a segment's Leaderboard and Mayor, a dive site's Top regular and Your dives), one under the other
/// when too narrow.
struct LeaderCardsRow<Cards: View>: View {
    @ViewBuilder let cards: Cards

    var body: some View {
        ViewThatFits(in: .horizontal) {
            HStack(alignment: .top, spacing: PageRhythm.gutter) { cards }
            VStack(alignment: .leading, spacing: PageRhythm.groupGap) { cards }
        }
        .openQuiet()
    }
}

/// A board's leader in brief, on the page it belongs to (a segment's Mayor, a dive site's top Regular), as an open block with no surface:
/// the board's title as a group's heading with the disclosure mark after it, the leader's picture, name and count, or that there is none
/// yet, and the viewer's own count; a tap anywhere on it opens the board. Its words are Kotlin's.
struct LeaderCardView: View {
    let title: any AppText
    let leader: ProfileViewBasic?
    let value: (any AppText)?
    /// What it says while the board has no leader; nil for none at all, a board that hasn't loaded.
    let none: (any AppText)?
    let own: (any AppText)?
    /// Puts the value under the name, for a card that shares its row with another.
    var stacked = false
    let open: () -> Void

    var body: some View {
        Button(action: open) {
            VStack(alignment: .leading, spacing: 6) {
                HStack(alignment: .firstTextBaseline, spacing: 6) {
                    Text(title).font(.title3.weight(.semibold))
                    DisclosureMark()
                }
                .padding(.bottom, PageRhythm.headingGap - 6)
                if let leader {
                    let name = AppStrings.string(LabelText.shared.name(account: leader))
                    HStack(spacing: 12) {
                        Avatar(account: leader, name: name, size: 36)
                        if stacked {
                            VStack(alignment: .leading, spacing: 0) {
                                if let value {
                                    Text(value).font(.headline).monospacedDigit()
                                }
                                Text(verbatim: name).font(.subheadline).lineLimit(1)
                            }
                            .frame(maxWidth: .infinity, alignment: .leading)
                        } else {
                            Text(verbatim: name).frame(maxWidth: .infinity, alignment: .leading)
                            if let value {
                                Text(value).fontWeight(.semibold).monospacedDigit()
                            }
                        }
                    }
                } else if let none {
                    Text(none).foregroundStyle(.secondary)
                }
                if let own {
                    Text(own).font(.footnote).foregroundStyle(.secondary)
                }
            }
            .foregroundStyle(.primary)
            // At least 150 points, and as wide as its row allows.
            .frame(minWidth: 150, maxWidth: .infinity, alignment: .leading)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits([.isButton, .isHeader])
    }
}
