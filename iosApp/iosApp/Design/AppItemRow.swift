import SwiftUI

/// A row of a list of things rather than of settings (ui/ios-design-system): a picture, a title with lines under it, a summary of a
/// value, and, when tapping it opens something, the system's disclosure mark. A control at its trailing end (Unblock) stays outside
/// the row's own button and takes its own taps. It goes in the system's `List`; `AppListRow` is for settings' rows. A `figure` (a Trail
/// row's leader) stands at the end of the title's first line, its value over its caption; with one, a small `leading` mark (a rating
/// swatch) sits on the title's first line too, so a wrapped title and the lines under it start under the title. At accessibility text
/// sizes the summary, figure or control goes under the texts, at the trailing edge, so a short name never breaks apart beside it.
struct AppItemRow<Leading: View, Trailing: View>: View {
    private let title: Text
    private let lines: [Text]
    private let summary: Text?
    private var summaryNote: Text?
    private var figure: AppItemFigure?
    private var firstLine = false
    private var linesWarn = false
    private var lineMark: (any AppText)?
    private var note: Text?
    private var solidBadge: (any AppText)?
    private var markAfterTrailing = false
    private let leading: Leading
    private let opens: (() -> Void)?
    private let disclosure: Bool
    private let trailing: Trailing

    /// A row with a control at its trailing end, such as a button; tapping the rest of it opens what `opens` opens.
    init(
        _ title: Text, lines: [Text] = [], summary: Text? = nil, opens: (() -> Void)? = nil, @ViewBuilder leading: () -> Leading,
        @ViewBuilder trailing: () -> Trailing
    ) {
        self.title = title
        self.lines = lines
        self.summary = summary
        self.leading = leading()
        self.opens = opens
        disclosure = false
        self.trailing = trailing()
    }

    @Environment(\.dynamicTypeSize) private var typeSize

    var body: some View {
        // The control goes under the row at accessibility sizes, as a person row's action does.
        let layout =
            typeSize.isAccessibilitySize
            ? AnyLayout(VStackLayout(alignment: .trailing, spacing: 8)) : AnyLayout(HStackLayout(spacing: 12))
        layout {
            if let opens {
                // Plain, so it is this button alone that takes the taps on it: a list row's buttons in the default style would all fire.
                Button(action: opens) { content.contentShape(Rectangle()) }
                    .buttonStyle(.plain)
            } else {
                content
            }
            trailing
            if markAfterTrailing, opens != nil {
                DisclosureMark()
            }
        }
    }

    private var content: some View {
        HStack(spacing: 12) {
            if firstLine {
                // The mark, title and figure share the title's first line; the disclosure mark stays centred on the row.
                HStack(alignment: .firstTextBaseline, spacing: 12) {
                    leading.alignmentGuide(.firstTextBaseline) { [raise = Self.markRaise] in
                        $0[VerticalAlignment.center] + raise
                    }
                    if typeSize.isAccessibilitySize {
                        VStack(alignment: .trailing, spacing: 2) {
                            texts
                            figure?.view(maxWidth: .infinity)
                        }
                    } else {
                        texts
                        figure?.view(maxWidth: 112)
                    }
                }
                disclosureMark
            } else {
                leading
                if typeSize.isAccessibilitySize {
                    VStack(alignment: .trailing, spacing: 2) {
                        texts
                        summaries
                    }
                    disclosureMark
                } else {
                    texts
                    HStack(spacing: 6) {
                        summaries
                        disclosureMark
                    }
                }
            }
        }
        .accessibilityElement(children: .combine)
    }

    @ViewBuilder private var summaries: some View {
        if let summaryNote {
            VStack(alignment: .trailing, spacing: 2) {
                summary?.foregroundStyle(.secondary).lineLimit(1).fixedSize(horizontal: true, vertical: false)
                summaryNote.font(.footnote).foregroundStyle(.secondary).lineLimit(1).fixedSize(horizontal: true, vertical: false)
            }
        } else {
            summary?.foregroundStyle(.secondary).lineLimit(1).fixedSize(horizontal: true, vertical: false)
        }
    }

    /// How far above the title's baseline a first-line mark is centred: half the body text's capital height, at the reader's text size.
    private static var markRaise: CGFloat { UIFont.preferredFont(forTextStyle: .body).capHeight / 2 }

    @ViewBuilder private var disclosureMark: some View {
        if disclosure {
            DisclosureMark()
        }
    }

    private var texts: some View {
        VStack(alignment: .leading, spacing: 2) {
            title.foregroundStyle(.primary)
            ForEach(Array(lines.enumerated()), id: \.offset) { index, line in
                let styled = line.font(.subheadline).foregroundStyle(linesWarn ? AnyShapeStyle(.error) : AnyShapeStyle(.secondary))
                    .lineLimit(3)
                if index == 0, let lineMark {
                    HStack(spacing: 6) {
                        styled
                        MarkBadge(text: lineMark)
                    }
                } else {
                    styled
                }
            }
            note?.font(.footnote.weight(.medium)).foregroundStyle(.secondary)
            if let solidBadge {
                MarkBadge(text: solidBadge, icon: .trophy, solid: true).padding(.top, 2)
            }
        }
        // The summary or figure keeps its width, and the title and its lines wrap in what is left, as the shared row lays them out.
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    /// This row with its lines in the error colour while `warns` (a stewardship that lapsed), else the secondary one.
    func linesWarn(_ warns: Bool) -> Self {
        var row = self
        row.linesWarn = warns
        return row
    }

    /// This row with a badge after its first line (a race effort's Race mark after a leaderboard row's date), or as it is when `mark` is
    /// nil.
    func lineMark(_ mark: (any AppText)?) -> Self {
        var row = self
        row.lineMark = mark
        return row
    }

    /// This row with a muted `note` under its lines ("First time" on a summit's row), or as it is when `note` is nil.
    func note(_ note: Text?) -> Self {
        var row = self
        row.note = note
        return row
    }

    /// This row with a solid badge and trophy under its lines ("New hardest send" on a route's row), or as it is when `badge` is nil.
    func solidBadge(_ badge: (any AppText)?) -> Self {
        var row = self
        row.solidBadge = badge
        return row
    }

    /// This row with the disclosure mark after its trailing control, for a row with one that also opens something when tapped (a
    /// trail's status pill on Our trails).
    func disclosed() -> Self {
        var row = self
        row.markAfterTrailing = true
        return row
    }

    /// This row with a muted `note` under its summary (a best lap's "of 18 laps"), or as it is when `note` is nil.
    func summaryNote(_ note: Text?) -> Self {
        var row = self
        row.summaryNote = note
        return row
    }

    /// This row laid out on its title's first line, with `figure` at its end when there is one (no leader, no figure).
    func figure(_ figure: AppItemFigure?) -> Self {
        var row = self
        row.figure = figure
        row.firstLine = true
        return row
    }
}

/// A figure at the end of an item row's first line (segments/path-page: a Trail row's leader): its value, heavier than the row's text and
/// in even-width digits so values line up down the list, over a caption cut short when long.
struct AppItemFigure {
    let value: Text
    let caption: Text?

    fileprivate func view(maxWidth: CGFloat) -> some View {
        CappedWidth(max: maxWidth) {
            VStack(alignment: .trailing, spacing: 2) {
                value.font(.body.weight(.semibold)).monospacedDigit().foregroundStyle(.primary).lineLimit(1)
                caption?.font(.caption).foregroundStyle(.secondary).lineLimit(1).truncationMode(.tail)
            }
        }
    }
}

/// Its one subview at its own width, no wider than `max` (a frame's `maxWidth` would stretch it to `max`), so the row's text gets the rest.
private struct CappedWidth: Layout {
    let max: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        guard let view = subviews.first else { return .zero }
        let width = Swift.min(view.sizeThatFits(.unspecified).width, max, proposal.width ?? .infinity)
        return CGSize(width: width, height: view.sizeThatFits(ProposedViewSize(width: width, height: nil)).height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        subviews.first?.place(at: bounds.origin, proposal: ProposedViewSize(width: bounds.width, height: bounds.height))
    }
}

extension AppItemRow where Trailing == EmptyView {
    /// A row that opens something when tapped, with the disclosure mark, or one that only shows when `opens` is nil.
    init(
        _ title: Text, lines: [Text] = [], summary: Text? = nil, opens: (() -> Void)? = nil, @ViewBuilder leading: () -> Leading
    ) {
        self.title = title
        self.lines = lines
        self.summary = summary
        self.leading = leading()
        self.opens = opens
        disclosure = opens != nil
        trailing = EmptyView()
    }
}

extension AppItemRow where Leading == EmptyView, Trailing == EmptyView {
    /// A row with no picture: one that opens something when tapped, with the disclosure mark, or one that only shows when `opens` is nil.
    init(_ title: Text, lines: [Text] = [], summary: Text? = nil, opens: (() -> Void)? = nil) {
        self.init(title, lines: lines, summary: summary, opens: opens, leading: { EmptyView() })
    }
}
