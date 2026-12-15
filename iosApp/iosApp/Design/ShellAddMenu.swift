import SwiftUI

/// Add as the shell's action on iOS (ui/app-shell, DESIGN.md "App shells"): the system's `Menu` of Kotlin's choices (`ShellAddChoices`:
/// Record where the device records, then Manual activity, then Import a file), each with its icon. Whoever places it gives the label
/// (the folded Your week card's violet Add, the coming tab bar accessory's) and opens the choice (`SessionHost.add`, or the feed's
/// `FeedEvent.Add`). The menu carries Add's name for VoiceOver.
struct ShellAddMenu<Label: View>: View {
    let canRecord: Bool
    let choose: (ShellAddKind) -> Void
    @ViewBuilder let label: () -> Label

    var body: some View {
        Menu {
            ForEach(Array(ShellAddChoices.shared.choices(canRecord: canRecord).enumerated()), id: \.offset) { _, choice in
                Button {
                    choose(choice.kind)
                } label: {
                    SwiftUI.Label {
                        Text(choice.label)
                    } icon: {
                        Image(Self.icon(choice.kind))
                    }
                }
            }
        } label: {
            label()
        }
        .accessibilityLabel(Text(ShellAddChoices.shared.label()))
    }

    static func icon(_ kind: ShellAddKind) -> AppIcon {
        switch kind {
        case .Record: .record
        case .Manual: .manualEntry
        case .Import: .import
        default: .add
        }
    }
}

/// Add's own label: a violet disc with the plus, the shell's selected colour whatever the ground.
struct ShellAddLabel: View {
    var size: CGFloat = 36

    var body: some View {
        ShellDisc(
            image: Image(AppIcon.add), size: size, font: .system(size: size * 0.45, weight: .semibold), ink: ShellColors.onDusk,
            ground: ShellColors.selected)
    }
}

/// A shell control's round button face: `image` in `ink` on a `size`-point disc of `ground`, in a tap target of at least 44 points (Add's
/// violet disc, the dusk pill's white one).
struct ShellDisc: View {
    let image: Image
    let size: CGFloat
    let font: Font
    let ink: Color
    let ground: Color

    var body: some View {
        image
            .font(font)
            .foregroundStyle(ink)
            .frame(width: size, height: size)
            .background(ground, in: Circle())
            .frame(minWidth: 44, minHeight: 44)
            .contentShape(Rectangle())
    }
}
