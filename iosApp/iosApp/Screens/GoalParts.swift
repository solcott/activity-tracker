import SwiftUI

/// A goal card's kicker: small capitals in the muted colour ("THIS WEEK · DEC 7–13"), as the shared `GoalKicker`.
struct GoalKicker: View {
    let text: any AppText

    var body: some View {
        Text(text).textCase(.uppercase).font(.caption.weight(.semibold)).foregroundStyle(.secondary)
    }
}

/// An event's date block: the month over the day on a tile, as the shared `GoalDateBlock`.
struct GoalDateBlock: View {
    let month: (any AppText)?
    let day: (any AppText)?

    var body: some View {
        VStack(spacing: 0) {
            if let month { Text(month).textCase(.uppercase).font(.caption2.weight(.semibold)).foregroundStyle(.secondary) }
            if let day { Text(day).font(.title2.weight(.semibold)) }
        }
        .frame(minWidth: 48)
        .padding(.vertical, 6)
        .padding(.horizontal, 8)
        .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 10, style: .continuous))
    }
}

/// Who may see a goal, as the athlete's own pages mark it ("Only me"); a goal with no stored audience is Only me.
struct GoalAudience: View {
    let visibility: String?
    var color: Color?

    var body: some View {
        AudienceMark(visibility: visibility ?? "self", columned: false, color: color)
    }
}

/// A goal page's head (a goal's and a club goal's), as the shared UIs' `Head`: the kicker over the name, then what `below` adds (who
/// sees the athlete's own goal). The name reports where it ends on screen to `headline`, so the bar shows it once it has scrolled away
/// (`listHeadlineTitle`).
struct GoalHead<Below: View>: View {
    private let kicker: any AppText
    private let name: Text
    private let headline: ListHeadline
    private let below: Below

    init(kicker: any AppText, name: Text, headline: ListHeadline, @ViewBuilder below: () -> Below) {
        self.kicker = kicker
        self.name = name
        self.headline = headline
        self.below = below()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            GoalKicker(text: kicker)
            name.font(.title2.weight(.semibold)).accessibilityAddTraits(.isHeader)
                .onGeometryChange(for: CGFloat.self) {
                    $0.frame(in: .global).maxY
                } action: {
                    headline.placed(maxY: $0)
                }
            below
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

extension GoalHead where Below == EmptyView {
    init(kicker: any AppText, name: Text, headline: ListHeadline) {
        self.init(kicker: kicker, name: name, headline: headline) { EmptyView() }
    }
}

/// A goal page's figure card's content (this period's on a goal's page, the club's total on a club goal's): the figure large, the line
/// saying how it stands, and what `graphic` draws under them (the period's bar, the span's running total against even pace).
struct GoalFigureCard<Graphic: View>: View {
    private let figure: any AppText
    private let line: (any AppText)?
    private let graphic: Graphic

    init(figure: any AppText, line: (any AppText)?, @ViewBuilder graphic: () -> Graphic) {
        self.figure = figure
        self.line = line
        self.graphic = graphic()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(figure).font(.title2.weight(.semibold))
            if let line {
                Text(line).font(.subheadline).foregroundStyle(.secondary)
            }
            graphic
        }
        .padding(.vertical, 6)
    }
}

extension OptionalDayRow {
    /// A goal's day (its start, end or event date, or the day a pause lasts until): a future day, with the goal form's Choose and Clear
    /// labels, sending the day picked, or nil once cleared.
    init(
        goal label: LocalizedStringResource, shown: (any AppText)?, day: KotlinLocalDate?, pick: @escaping (KotlinLocalDate?) -> Void
    ) {
        self.init(
            label: label, shown: shown, day: day, chooseLabel: .goalChooseDate, clearLabel: .goalClearDate, pick: { pick($0) },
            clear: { pick(nil) }, future: true)
    }
}
