import SwiftUI

/// A goal as a panel (DESIGN.md "Goal panel"), as the shared `GoalPanel`: its name at the top, its figure as the largest text at the foot
/// with what's left trailing it, and a violet fill as wide as the share done, closed by a solid line along the fill's foot, with a notch at
/// the panel's top and foot where even pace stands. Met, it is solid violet with a check; set aside, it is empty and its figure muted. The
/// whole panel is one button, and Undo a control of its own in its top trailing corner.
struct GoalPanel<Title: View>: View {
    private let content: GoalPanelContent
    private let tall: Bool
    private let open: (() -> Void)?
    private let undo: (() -> Void)?
    private let title: (Color) -> Title

    @ScaledMetric(relativeTo: .largeTitle) private var figureSize = 44.0
    @Environment(\.openEdges) private var edges
    @Environment(\.dynamicTypeSize) private var typeSize

    /// A panel under `title`, which is handed the colour of its muted lines; `tall` is the one on a goal's own page.
    init(
        content: GoalPanelContent, tall: Bool = false, open: (() -> Void)? = nil, undo: (() -> Void)? = nil,
        @ViewBuilder title: @escaping (_ muted: Color) -> Title
    ) {
        self.content = content
        self.tall = tall
        self.open = open
        self.undo = undo
        self.title = title
    }

    var body: some View {
        Group {
            if let open {
                Button(action: open) { panel }.buttonStyle(.plain)
            } else {
                panel
            }
        }
        .accessibilityElement(children: .ignore)
        // The goal is read before its Undo, which sits higher on the screen.
        .accessibilitySortPriority(1)
        .accessibilityLabel(Text(content.spoken))
        .accessibilityAddTraits(open == nil ? [] : .isButton)
        .accessibilityAction { open?() }
        .overlay(alignment: .topTrailing) {
            if content.offersUndo, let undo {
                Button(action: undo) {
                    Text(.goalUndo).font(.callout.weight(.semibold))
                        .frame(minWidth: 48, minHeight: 48, alignment: .trailing)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.borderless)
                .padding(.trailing, 16)
                // Its words stand on the name's line.
                .padding(.top, 2)
            }
        }
        .accessibilityElement(children: .contain)
    }

    private var ink: Color { content.met ? .white : Color(.label) }

    private var muted: Color { content.met ? .white : Color(.label).opacity(ChartPanelStyle.mutedOpacity) }

    private var radius: CGFloat { edges?.bleeds == false ? 12 : 0 }

    private var panel: some View {
        SpreadColumn(minHeight: tall ? 220 : 132, spacing: 8) {
            header
            figures
        }
        .padding(16)
        .foregroundStyle(ink)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background { ground }
        .clipShape(RoundedRectangle(cornerRadius: radius, style: .continuous))
        .contentShape(Rectangle())
    }

    private var header: some View {
        HStack(alignment: .top, spacing: 8) {
            VStack(alignment: .leading, spacing: 4) {
                title(muted)
                // At accessibility sizes who sees it goes under the name, which would otherwise be squeezed beside it.
                if typeSize.isAccessibilitySize { audienceMark }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            if content.met {
                Image(AppIcon.check).font(.title3.weight(.semibold))
            }
            if !typeSize.isAccessibilitySize { audienceMark }
            if content.offersUndo {
                // Holds Undo's place; the button lies over it.
                Text(.goalUndo).font(.callout.weight(.semibold)).hidden()
            }
        }
    }

    @ViewBuilder private var audienceMark: some View {
        if let audience = content.audience {
            GoalAudience(visibility: audience, color: muted)
        }
    }

    /// The figure with what's left trailing it, under it at accessibility sizes and where one line can't hold both.
    @ViewBuilder private var figures: some View {
        if typeSize.isAccessibilitySize {
            stacked
        } else {
            ViewThatFits(in: .horizontal) {
                HStack(alignment: .lastTextBaseline, spacing: 12) {
                    figure.fixedSize()
                    Spacer(minLength: 0)
                    trailing.fixedSize()
                }
                stacked
            }
        }
    }

    private var stacked: some View {
        VStack(alignment: .leading, spacing: 4) {
            figure
            trailing.fixedSize(horizontal: false, vertical: true)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }

    private var figure: some View {
        Text(content.figure)
            .font(.system(size: figureSize, weight: .bold))
            .monospacedDigit()
            .lineLimit(1)
            .minimumScaleFactor(0.4)
            .foregroundStyle(content.setAside ? muted : ink)
    }

    @ViewBuilder private var trailing: some View {
        if let line = content.trailing {
            Text(line).font(.callout.weight(.semibold)).foregroundStyle(content.setAside ? muted : ink)
        }
    }

    @ViewBuilder private var ground: some View {
        if content.met {
            Color(.goalMet)
        } else {
            GeometryReader { geometry in
                let width = geometry.size.width
                ZStack(alignment: .leading) {
                    Color(.goalPanel)
                    if content.share > 0 {
                        Color(.goalFill)
                            .overlay(alignment: .bottom) { Color.accentColor.frame(height: 6) }
                            .frame(width: width * min(content.share, 1))
                    }
                    if let pace = content.pace {
                        let x = min(max(width * pace - 1.5, 0), width - 3)
                        notch.padding(.leading, x).frame(maxHeight: .infinity, alignment: .top)
                        // The foot's notch stands on the line, a gap of the panel's ground round it.
                        notch.padding([.top, .horizontal], 2).background(Color(.goalPanel))
                            .padding(.leading, x - 2)
                            .frame(maxHeight: .infinity, alignment: .bottom)
                    }
                }
            }
        }
    }

    private var notch: some View {
        Color(.label).frame(width: 3, height: 12)
    }
}

extension GoalPanel where Title == GoalPanelName {
    /// A panel under its goal's own name.
    init(content: GoalPanelContent, tall: Bool = false, open: (() -> Void)? = nil, undo: (() -> Void)? = nil) {
        self.init(content: content, tall: tall, open: open, undo: undo) { _ in GoalPanelName(name: content.name) }
    }
}

struct GoalPanelName: View {
    let name: any AppText

    var body: some View {
        Text(name).font(.callout)
    }
}

/// Two views at least `minHeight` tall together, the first at the top and the last at the foot.
private struct SpreadColumn: Layout {
    let minHeight: CGFloat
    let spacing: CGFloat

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) -> CGSize {
        let sizes = subviews.map { $0.sizeThatFits(ProposedViewSize(width: proposal.width, height: nil)) }
        let content = sizes.reduce(0) { $0 + $1.height } + spacing * CGFloat(max(sizes.count - 1, 0))
        // The padding round the column is part of the panel's least height.
        return CGSize(width: proposal.width ?? sizes.map(\.width).max() ?? 0, height: max(content, minHeight - 32))
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) {
        let width = ProposedViewSize(width: bounds.width, height: nil)
        subviews.first?.place(at: bounds.origin, anchor: .topLeading, proposal: width)
        subviews.last?.place(at: CGPoint(x: bounds.minX, y: bounds.maxY), anchor: .bottomLeading, proposal: width)
    }
}
