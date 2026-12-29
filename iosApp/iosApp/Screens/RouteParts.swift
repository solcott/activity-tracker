import SwiftUI

/// A route's row (climbing/route-records), as the shared `RouteRow`: the grade chip, the name, its line (style and length with the viewer's
/// best result led by a check, "Sport · 20 m · ✓ Flash", unless the row gives its own, a tick's) and its ascents trailing, or a control of the row's own
/// there (a tick's result chip, Tick this instead). Tapping it opens the route, or the tick.
struct RouteRow<Trailing: View>: View {
    let route: RouteViewBasic
    var name: Text?
    var line: (any AppText)?
    /// A solid badge with a trophy under the line ("New hardest send").
    var badge: (any AppText)?
    /// The viewer's best result ending `line` (`RouteTexts.rowBest`), which a check icon leads.
    var best: (any AppText)?
    var ascents: Int32?
    /// With no `line` of the row's own: the viewer's best result for the route's style and length line, which needs the viewer's units.
    var routeBest: String?
    var routeLine = false
    /// Whether the disclosure mark follows the trailing control, for a row whose control is a mark (a tick's result) and that opens a page.
    var markAfterTrailing = false
    let opens: (() -> Void)?
    @ViewBuilder var trailing: () -> Trailing
    @Environment(\.stats) private var stats

    var body: some View {
        let count = ascents.flatMap { RouteTexts.shared.ascents(count: $0) }
        let shownLine = line ?? (routeLine ? RouteTexts.shared.rowLine(route: route, units: stats.units, best: routeBest) : nil)
        let lines = shownLine.map { [RouteLine.text($0, best: best).font(.footnote)] } ?? []
        let title = name ?? Text(verbatim: route.name)
        if Trailing.self == EmptyView.self {
            AppItemRow(
                title, lines: lines, summary: count.map { Text($0) }, opens: opens
            ) {
                GradeChip(grade: route.grade)
            }
        } else if markAfterTrailing {
            AppItemRow(title, lines: lines, opens: opens) {
                GradeChip(grade: route.grade)
            } trailing: {
                trailing()
            }
            .solidBadge(badge)
            .disclosed()
        } else {
            AppItemRow(title, lines: lines, opens: opens) {
                GradeChip(grade: route.grade)
            } trailing: {
                trailing()
            }
            .solidBadge(badge)
        }
    }

    /// This row with the disclosure mark after its trailing control (a tick's result chip on a row that opens the route).
    func disclosed() -> Self {
        var row = self
        row.markAfterTrailing = true
        return row
    }
}

extension RouteRow where Trailing == EmptyView {
    /// A route's row with its ascents trailing: `line` the row's own, or the route's style and length with the viewer's `best` result.
    init(route: RouteViewBasic, best: String? = nil, ascents: Int32? = nil, line: (any AppText)? = nil, opens: (() -> Void)?) {
        self.init(
            route: route, name: nil, line: line,
            best: line == nil ? RouteTexts.shared.rowBest(route: route, best: best) : nil, ascents: ascents, routeBest: best,
            routeLine: line == nil, opens: opens
        ) { EmptyView() }
    }

    /// A served route's row: its ascents and the viewer's best result.
    init(served: RouteView, opens: @escaping (RouteViewBasic) -> Void) {
        let basic = RouteTexts.shared.basic(view: served)
        self.init(route: basic, best: served.viewer?.best, ascents: served.ascents) { opens(basic) }
    }
}

/// Routes under a subheading per grade band, easiest first (climbing/route-records): a crag's Routes card, Add route's crag routes. `row`
/// draws each route.
struct RouteBandRows<Row: View>: View {
    let bands: [RouteBand]
    @ViewBuilder let row: (RouteViewBasic) -> Row

    var body: some View {
        ForEach(Array(bands.enumerated()), id: \.offset) { _, band in
            RowSubheading(Text(band.heading)).openInsets(top: 14, bottom: 0).openQuiet()
            ForEach(band.routes.elements(as: RouteViewBasic.self), id: \.uri.value) { route in
                row(route)
            }
        }
    }
}

/// A route row's line with the viewer's best result led by a check icon, as the shared `RouteRow` draws it: the line's text up to the
/// best result, the check, a no-break space, then the result.
enum RouteLine {
    static func text(_ line: any AppText, best: (any AppText)?) -> Text {
        let whole = AppStrings.string(line)
        guard let best else { return Text(verbatim: whole) }
        let result = AppStrings.string(best)
        guard !result.isEmpty, whole.hasSuffix(result) else { return Text(verbatim: whole) }
        let lead = String(whole.dropLast(result.count))
        return Text(verbatim: lead) + Text(Image(systemName: "checkmark")) + Text(verbatim: "\u{00A0}" + result)
    }
}
