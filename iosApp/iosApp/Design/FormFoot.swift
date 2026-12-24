import SwiftUI

/// Where the mentions' list lies over a form's foot (feed/mentions, "The list in a form"), which a field reads to keep the line being
/// written above it (`CursorTextView`).
@Observable @MainActor
final class FootCover {
    /// The top of the list, in the window; nil with none open.
    fileprivate(set) var top: CGFloat?
    fileprivate(set) var height: CGFloat = 0
}

extension View {
    /// A form's foot: its `bar` in a `safeAreaInset`, and over it, while an @ is being written in the form, the list of `mentions` just
    /// above the keyboard, as wide as the form's cards. While it's open the form has room to scroll its last row above the list, and the
    /// form's ground fills in beside and under the list from the bar's top, so no part of the bar shows or takes a tap; nothing in the
    /// form changes size.
    func formFoot<Bar: View>(_ mentions: MentionPickerState?, @ViewBuilder bar: () -> Bar) -> some View {
        modifier(FormFoot(mentions: mentions, bar: bar()))
    }

    /// The same for a form with nothing at its foot (a sheet).
    func formFoot(_ mentions: MentionPickerState?) -> some View { formFoot(mentions) { EmptyView() } }
}

private struct FormFoot<Bar: View>: ViewModifier {
    let mentions: MentionPickerState?
    let bar: Bar
    @State private var cover = FootCover()
    @State private var barHeight: CGFloat = 0
    @State private var width: CGFloat = 0
    @Environment(\.verticalSizeClass) private var verticalSize

    /// Under the list.
    private static var gap: CGFloat { 8 }
    /// Over the list: the line being written.
    private static var line: CGFloat { 40 }
    /// Beside the list, and inside it beside its rows: what the system leaves beside a grouped form's cards at this width, and on a phone on its side.
    private var side: CGFloat { width >= 414 && verticalSize != .compact ? 20 : 16 }

    func body(content: Content) -> some View {
        let open = mentions?.open == true
        content
            .environment(cover)
            .safeAreaInset(edge: .bottom, spacing: 0) {
                VStack(spacing: 0) {
                    if open { Color.clear.frame(height: max(0, cover.height + Self.gap - barHeight)).accessibilityHidden(true) }
                    bar.onGeometryChange(for: CGFloat.self, of: { $0.size.height }, action: { barHeight = $0 }).accessibilityHidden(open)
                }
            }
            .overlay(alignment: .bottom) {
                if open, let mentions {
                    ZStack(alignment: .bottom) {
                        ground
                        MentionList(state: mentions, overForm: true, inset: side)
                            .onGeometryChange(
                                for: CGRect.self, of: { $0.frame(in: .global) },
                                action: {
                                    cover.top = $0.minY
                                    cover.height = $0.height
                                }
                            )
                            .padding(.horizontal, side)
                            .padding(.bottom, Self.gap)
                            .padding(.top, Self.line)
                            .accessibilityElement(children: .contain)
                            .accessibilitySortPriority(-1)
                    }
                }
            }
            .onGeometryChange(for: CGFloat.self, of: { $0.size.width }, action: { width = $0 })
            .onChange(of: open) { _, open in if !open { cover.top = nil } }
            .announcesMentions(mentions)
    }

    /// Over the bar and the hairline on its top edge, or with none from where the list's lower corners begin. As wide as the bar's own
    /// ground, which on a phone on its side reaches past the safe area.
    private var ground: some View {
        Color.clear
            .frame(height: max(barHeight + 1, Self.gap + MentionList.corner))
            .frame(maxWidth: .infinity)
            .background(Color(.systemGroupedBackground), ignoresSafeAreaEdges: [.horizontal, .bottom])
            .contentShape(Rectangle())
            .onTapGesture {}
            .accessibilityHidden(true)
    }
}
