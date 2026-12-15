import SwiftUI

/// A filter over a list (ui/ios-design-system): a capsule naming the option chosen, with a chevron, that opens a menu of `options`
/// with the chosen one checked. It is filled while `filled` (its choice narrows the list) and plain while the choice shows everything,
/// as the shared filter chip is selected or not. `name`, when given, is what VoiceOver calls it, with the choice as its value; without
/// one VoiceOver reads the choice. Each option is shown as `optionLabel` words it.
///
/// A menu holding an inline picker, as `AppPickerRow`'s, so the menu checks the chosen option itself.
struct AppMenuChip<Value: Hashable>: View {
    private let name: String?
    private let shown: String?
    private let filled: Bool
    private let selection: Binding<Value>
    private let options: [Value]
    private let optionLabel: (Value) -> String

    /// `shown`, when given, is what the chip says in place of the chosen option (a filter's name at its first choice, "Sport").
    init(
        _ name: String?, shown: String? = nil, filled: Bool, selection: Binding<Value>, options: [Value],
        optionLabel: @escaping (Value) -> String
    ) {
        self.name = name
        self.shown = shown
        self.filled = filled
        self.selection = selection
        self.options = options
        self.optionLabel = optionLabel
    }

    var body: some View {
        let chosen = optionLabel(selection.wrappedValue)
        let shown = self.shown ?? chosen
        Menu {
            Picker(selection: selection) {
                ForEach(options, id: \.self) { option in
                    Text(verbatim: optionLabel(option)).tag(option)
                }
            } label: {
                Text(verbatim: name ?? shown)
            }
            .pickerStyle(.inline)
        } label: {
            AppMenuChipLabel(Text(verbatim: shown), filled: filled)
        }
        .chipStyle(filled: filled)
        .accessibilityLabel(Text(verbatim: name ?? shown))
        .accessibilityValue(Text(verbatim: name == nil ? "" : chosen))
    }
}

/// A menu chip's label (`AppMenuChip`'s): the choice on one line and the chevron, for a chip whose menu holds more than one picker of
/// options (the feed's dates, with Custom after them).
struct AppMenuChipLabel: View {
    private let text: Text
    private let filled: Bool

    init(_ text: Text, filled: Bool) {
        self.text = text
        self.filled = filled
    }

    var body: some View {
        HStack(spacing: 4) {
            text.lineLimit(1)
            AppMenuChipChevron()
        }
        .chipLabel(filled: filled)
    }
}

/// The chevron a menu chip ends with, for a chip that opens a sheet rather than a menu (the feed's types, an `AppChip`), as the shared
/// `AppMenuChipChevron` is.
struct AppMenuChipChevron: View {
    var body: some View {
        Image(.chevronDown).font(.caption.weight(.semibold)).accessibilityHidden(true)
    }
}

/// A filter chip that acts rather than opens a menu (ui/ios-design-system): a capsule button, filled while `filled` (its choice narrows
/// the list, or it is the one chosen), as the shared filter chip is selected or not. A chip that opens a menu is `AppMenuChip`.
struct AppChip<Label: View>: View {
    let filled: Bool
    /// Whether VoiceOver reads the filled chip as selected: a choice among chips, not a filter that only narrows.
    private let marksSelected: Bool
    let action: () -> Void
    let label: () -> Label

    init(filled: Bool, action: @escaping () -> Void, @ViewBuilder label: @escaping () -> Label) {
        self.filled = filled
        marksSelected = false
        self.action = action
        self.label = label
    }

    /// A chip that is one of several choices, filled while `selected` and read as selected then.
    init(selected: Bool, action: @escaping () -> Void, @ViewBuilder label: @escaping () -> Label) {
        filled = selected
        marksSelected = true
        self.action = action
        self.label = label
    }

    var body: some View {
        Button(action: action) {
            label().lineLimit(1).chipLabel(filled: filled)
        }
        .chipStyle(filled: filled)
        .accessibilityAddTraits(marksSelected && filled ? .isSelected : [])
    }
}

/// Choices as chips (ui/ios-design-system), one per item, each filled and read as selected while `isChosen` says so, a tap sending it to
/// `choose`; they go in a `FlowRow`, which wraps them.
struct ChipChoices<Item, ID: Hashable, Label: View>: View {
    let items: [Item]
    let id: KeyPath<Item, ID>
    let isChosen: (Item) -> Bool
    let choose: (Item) -> Void
    @ViewBuilder let label: (Item) -> Label

    var body: some View {
        ForEach(items, id: id) { item in
            AppChip(selected: isChosen(item)) {
                choose(item)
            } label: {
                label(item)
            }
        }
    }
}

extension View {
    /// A chip's label: on the fill the colour that reads on it, as `AppButton`'s label (the system's white doesn't on the dark theme's
    /// violet), else the tint.
    func chipLabel(filled: Bool) -> some View {
        font(.subheadline.weight(.medium))
            .foregroundStyle(filled ? AnyShapeStyle(Color(.onAccent)) : AnyShapeStyle(.tint))
    }

    /// A capsule button at its own size, filled in the app's colour or tinted, as a filter chip is drawn.
    @ViewBuilder func chipStyle(filled: Bool) -> some View {
        if filled {
            buttonStyle(.borderedProminent).buttonBorderShape(.capsule).controlSize(.small).fixedSize()
        } else {
            buttonStyle(.bordered).buttonBorderShape(.capsule).controlSize(.small).fixedSize()
        }
    }
}
