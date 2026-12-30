import SwiftUI

/// A screen's main action: the filled button in the app's colour (ui/ios-design-system).
///
/// Its label is drawn in the colour that reads on the fill (`OnAccentColor`, the theme's on-primary), since the system's white label
/// doesn't on the dark theme's light violet. A destructive action is never filled: it is `AppDestructiveButton`.
struct AppButton: View {
    private let button: AppStyledButton

    /// `small` is the size for a list row's trailing end (Approve), and the default the size of a screen's own buttons. `wide` fills the
    /// width it's given.
    init(_ title: LocalizedStringResource, small: Bool = false, wide: Bool = false, action: @escaping () -> Void) {
        button = AppStyledButton(title: Text(title), filled: true, size: small ? .small : .large, wide: wide, action: action)
    }

    /// A button whose label Kotlin chose (a profile's Follow). `wide` fills the width it's given, as a bar of controls shares it
    /// (Record's).
    init(_ title: any AppText, small: Bool = false, wide: Bool = false, action: @escaping () -> Void) {
        button = AppStyledButton(title: Text(title), filled: true, size: small ? .small : .large, wide: wide, action: action)
    }

    /// One of a choice's buttons in line with what it answers (a trail detail's answers, a name's vote): filled while `filled` (the
    /// answer chosen, or the vote still to give), else tinted as `AppSecondaryButton` is, at the size of the controls around it.
    init(_ title: LocalizedStringResource, filled: Bool, wide: Bool = false, action: @escaping () -> Void) {
        button = AppStyledButton(title: Text(title), filled: filled, size: nil, wide: wide, action: action)
    }

    /// A choice's button whose label Kotlin chose, with `icon` before it (a vote given, checked).
    init(_ title: any AppText, filled: Bool, icon: AppIcon? = nil, wide: Bool = false, action: @escaping () -> Void) {
        button = AppStyledButton(title: Text(title), filled: filled, size: nil, wide: wide, icon: icon, action: action)
    }

    var body: some View { button }
}

/// An action beside the main one, or a screen's only action when it isn't the point of the screen: tinted, not filled.
struct AppSecondaryButton: View {
    private let button: AppStyledButton

    /// `small` is the size for a list row's trailing end (Unblock), and the default the size of a screen's own buttons.
    init(_ title: LocalizedStringResource, small: Bool = false, action: @escaping () -> Void) {
        button = AppStyledButton(title: Text(title), filled: false, size: small ? .small : .large, wide: false, action: action)
    }

    /// A button whose label Kotlin chose. `wide` fills the width it's given, as `AppButton`'s does.
    init(_ title: any AppText, small: Bool = false, wide: Bool = false, action: @escaping () -> Void) {
        button = AppStyledButton(title: Text(title), filled: false, size: small ? .small : .large, wide: wide, action: action)
    }

    /// An action among a form's controls, at their size rather than a screen's (Trim's Earlier and Later).
    init(inline title: LocalizedStringResource, action: @escaping () -> Void) {
        button = AppStyledButton(title: Text(title), filled: false, size: nil, wide: false, action: action)
    }

    var body: some View { button }
}

/// An action that removes or cuts off (Block): the system's bordered button with the destructive role, its label and tint in red,
/// never filled, so it never takes the region's one filled action (DESIGN.md "Buttons").
struct AppDestructiveButton: View {
    private let button: AppStyledButton

    init(_ title: LocalizedStringResource, small: Bool = false, wide: Bool = false, action: @escaping () -> Void) {
        button = AppStyledButton(
            title: Text(title), filled: false, size: small ? .small : .large, wide: wide, role: .destructive, action: action)
    }

    /// A button whose label Kotlin chose ("Block Bob").
    init(_ title: any AppText, small: Bool = false, wide: Bool = false, action: @escaping () -> Void) {
        button = AppStyledButton(
            title: Text(title), filled: false, size: small ? .small : .large, wide: wide, role: .destructive, action: action)
    }

    /// An action among a row's controls, at their size rather than a screen's (a calendar feed's Reset).
    init(inline title: any AppText, action: @escaping () -> Void) {
        button = AppStyledButton(title: Text(title), filled: false, size: nil, wide: false, role: .destructive, action: action)
    }

    var body: some View { button }
}

/// What `AppButton`, `AppSecondaryButton` and `AppDestructiveButton` share: the app's colour filled, or tinted, at a screen's or a row's size, or with no `size`
/// at the size of the controls around it.
private struct AppStyledButton: View {
    let title: Text
    let filled: Bool
    let size: ControlSize?
    let wide: Bool
    var role: ButtonRole?
    var icon: AppIcon?
    let action: () -> Void
    @Environment(\.controlSize) private var aroundSize

    var body: some View {
        if filled {
            Button(action: action) {
                AppButtonLabel(title: title, icon: icon, onAccent: true).wideLabel(wide)
            }
            .buttonStyle(.borderedProminent)
            .controlSize(size ?? aroundSize)
        } else {
            Button(role: role, action: action) { AppButtonLabel(title: title, icon: icon, onAccent: false).wideLabel(wide) }
                .buttonStyle(.bordered)
                .controlSize(size ?? aroundSize)
        }
    }
}

private struct AppButtonLabel: View {
    let title: Text
    /// Drawn before the title, when there is one.
    let icon: AppIcon?
    /// Whether the label sits on the app's colour fill (a filled button), else it takes the button's own tint.
    let onAccent: Bool
    @Environment(\.isEnabled) private var isEnabled
    @Environment(\.headerGround) private var headerGround

    var body: some View {
        // A disabled button keeps the system's dimmed label.
        if isEnabled && onAccent {
            content.foregroundStyle(headerGround ?? Color(.onAccent))
        } else {
            content
        }
    }

    @ViewBuilder private var content: some View {
        if let icon {
            Label {
                title
            } icon: {
                Image(icon)
            }
        } else {
            title
        }
    }
}

/// An action in line with what it acts on, drawn as text in the app's colour: Retry beside an error, Cancel under a notice.
struct AppTextButton: View {
    private let title: Text
    private let action: () -> Void
    private var leading = false

    init(_ title: LocalizedStringResource, action: @escaping () -> Void) {
        self.title = Text(title)
        self.action = action
    }

    /// A button whose words Kotlin chose (`AppText`), such as the Trail page's Expand all or Collapse all.
    init(_ title: any AppText, action: @escaping () -> Void) {
        self.title = Text(title)
        self.action = action
    }

    /// A button named by what it opens (a trail's name).
    init(verbatim title: String, action: @escaping () -> Void) {
        self.title = Text(verbatim: title)
        self.action = action
    }

    /// The same button with its words wrapping from the leading edge, as a row's text does, where the system centres a label that
    /// wraps: the last row of sign-in's suggestions.
    func leadingAligned() -> AppTextButton {
        var button = self
        button.leading = true
        return button
    }

    var body: some View {
        Button(action: action) {
            if leading {
                title.multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading)
            } else {
                title
            }
        }
        .buttonStyle(.borderless)
    }
}

/// A button that shows only an icon. VoiceOver reads `label`, which every icon button must have. `filled` draws the icon's selected
/// or active form (a starred segment's star).
struct AppIconButton: View {
    private let icon: AppIcon
    private let label: Text
    private let filled: Bool
    private let action: () -> Void

    init(_ icon: AppIcon, label: LocalizedStringResource, filled: Bool = false, action: @escaping () -> Void) {
        self.init(icon, labelText: Text(label), filled: filled, action: action)
    }

    /// An icon button whose label Kotlin chooses (a post's Undo repost, a vote naming its proposal).
    init(_ icon: AppIcon, label: any AppText, filled: Bool = false, action: @escaping () -> Void) {
        self.init(icon, labelText: Text(label), filled: filled, action: action)
    }

    private init(_ icon: AppIcon, labelText: Text, filled: Bool = false, action: @escaping () -> Void) {
        self.icon = icon
        self.label = labelText
        self.filled = filled
        self.action = action
    }

    var body: some View {
        Button(action: action) { Image(icon, filled: filled) }
            .buttonStyle(.borderless)
            // The system's smallest comfortable target, whatever the symbol's own size.
            .frame(minWidth: 44, minHeight: 44)
            .contentShape(Rectangle())
            .accessibilityLabel(label)
    }
}

/// An icon-only action that repeats while held, such as a nudge: `onStep` hears 0 for the press and, while it stays pressed, how many steps
/// came before each repeat. Each press starts again at 0, however soon after the last, so quick taps never count as a hold.
struct AppRepeatIconButton: View {
    private let icon: AppIcon
    private let label: Text
    private let onStep: (Int32) -> Void
    @State private var repeats = RepeatCount()

    init(_ icon: AppIcon, label: any AppText, onStep: @escaping (Int32) -> Void) {
        self.icon = icon
        self.label = Text(label)
        self.onStep = onStep
    }

    var body: some View {
        Button {
            onStep(repeats.next(at: .now))
        } label: {
            Image(icon, filled: false)
        }
        .buttonStyle(RepeatButtonStyle { repeats.released() })
        .buttonRepeatBehavior(.enabled)
        .frame(minWidth: 44, minHeight: 44)
        .contentShape(Rectangle())
        .accessibilityLabel(label)
    }
}

/// How many steps a held repeating button has taken: SwiftUI repeats its action without saying which step it is, so the count grows
/// with each action until the press ends (`released`), or, for an action with no press (VoiceOver's), until `gap` passes without one.
struct RepeatCount {
    static let gap: TimeInterval = 0.7
    private var last: Date?
    private var count: Int32 = 0

    mutating func next(at now: Date) -> Int32 {
        if let last, now.timeIntervalSince(last) < Self.gap {
            count += 1
        } else {
            count = 0
        }
        last = now
        return count
    }

    mutating func released() {
        last = nil
    }
}

/// A borderless button's look that also says when a press ends, which `AppRepeatIconButton` needs to start each press at 0.
private struct RepeatButtonStyle: ButtonStyle {
    let released: () -> Void

    func makeBody(configuration: Configuration) -> some View {
        RepeatButtonBody(configuration: configuration, released: released)
    }
}

private struct RepeatButtonBody: View {
    let configuration: ButtonStyleConfiguration
    let released: () -> Void
    @Environment(\.isEnabled) private var isEnabled

    var body: some View {
        configuration.label
            .foregroundStyle(isEnabled ? AnyShapeStyle(.tint) : AnyShapeStyle(.tertiary))
            .opacity(configuration.isPressed ? 0.3 : 1)
            .onChange(of: configuration.isPressed) { _, pressed in
                if !pressed { released() }
            }
    }
}

extension View {
    /// A wide button's label fills the width it's given.
    fileprivate func wideLabel(_ wide: Bool) -> some View {
        frame(maxWidth: wide ? .infinity : nil)
    }
}
