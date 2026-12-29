import SwiftUI

extension View {
    /// A full chart on the grey panel that sets it off from the page or card it sits on (DESIGN.md "Charts"), its axis labels inside and its
    /// title and figures above. On the violet header there is none. A sparkline or a bar in a strip takes none either.
    func chartPanel() -> some View {
        modifier(ChartPanel())
    }
}

/// The panel's measures and the ink that reads on it.
nonisolated enum ChartPanelStyle {
    static let padding: CGFloat = 12
    static let corner: CGFloat = 8
    /// How strong the label colour is for an axis label on the panel: the system's secondary label falls short of 4.5:1 there in light.
    static let mutedOpacity = 0.68
}

private struct ChartPanel: ViewModifier {
    @Environment(\.onHeader) private var onHeader

    func body(content: Content) -> some View {
        if onHeader {
            content
        } else {
            content
                .environment(\.onChartPanel, true)
                .padding(ChartPanelStyle.padding)
                .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: ChartPanelStyle.corner, style: .continuous))
        }
    }
}

/// A chart's quiet labels: `.muted`, or stronger on a panel.
nonisolated struct ChartMutedStyle: ShapeStyle {
    func resolve(in environment: EnvironmentValues) -> AnyShapeStyle {
        environment.onChartPanel
            ? AnyShapeStyle(Color(.label).opacity(ChartPanelStyle.mutedOpacity)) : MutedStyle().resolve(in: environment)
    }
}

nonisolated extension ShapeStyle where Self == ChartMutedStyle {
    static var chartMuted: ChartMutedStyle { ChartMutedStyle() }
}

nonisolated extension EnvironmentValues {
    /// Whether a view is drawn on a chart's panel.
    @Entry var onChartPanel = false
}
