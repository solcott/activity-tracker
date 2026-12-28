import SwiftUI

/// How a field's keyboard behaves.
struct TextFieldOptions {
    var keyboard: UIKeyboardType = .default
    var capitalization: TextInputAutocapitalization = .sentences
    var autocorrection = true
    var contentType: UITextContentType?
    var submitLabel: SubmitLabel = .done
    /// Whether the field takes the keyboard as it first appears (a sheet opened to write one thing: a photo's description).
    var focusesOnAppear = false
    /// Told when the field gains or loses the keyboard (sign-in's suggestions show while its field has it).
    var onFocusChange: ((Bool) -> Void)?
    /// Whether the presenter follows the cursor (a field that takes mentions), which SwiftUI's field can't report soundly, so the text is
    /// then a `CursorTextField`.
    var reportsCursor = false
    /// What VoiceOver calls the field where its label is an abbreviation ("Distance in kilometers" for "Distance (km)").
    var spokenLabel: Text?
    /// A row's long label wraps beside its value, which keeps room for a number, instead of staying on one line.
    var wrapsLabel = false

    /// Whether the keyboard has no Return key of its own (the number and phone pads), so the field adds a Done above it to put it
    /// away.
    var needsDoneBar: Bool {
        switch keyboard {
        case .numberPad, .decimalPad, .phonePad, .asciiCapableNumberPad: true
        default: false
        }
    }
}

/// A text field over a Kotlin text field state, with its label and, when there is some, the text under it that explains it
/// (dev/ios-swift-interop, ui/ios-design-system). A field the screen marks as wrong shows that text in the error colour. A `warning`
/// (a reserved name) shows in its place in the warning tone, secondary text after the warning glyph, never the error colour, and an
/// error's text wins over it.
///
/// `layout` says where it sits: on its own, with its label above a filled box (sign-in); as a row of the system's grouped form, its label
/// leading and its text trailing on one line; or in a form with its label above text that grows to several lines (notes).
///
/// `hint` shows where the text goes while there is none, in the placeholder's colour (a sport's threshold: the default a blank one
/// falls back to), and VoiceOver reads it with the label.
///
/// The screen holds the model, so the rest of it can read the text as it is typed (a button enabled only once there is some). The
/// field keeps the model on the state it is given: when a presenter replaces the state object, the model moves to the new one.
struct AppTextField: View {
    /// Whether this field has the keyboard, so only its own Done shows over a number pad (each field's keyboard bar item would
    /// otherwise show at once).
    @ScaledMetric(relativeTo: .body) private var scaledValueWidth: CGFloat = 72
    @FocusState private var focused: Bool

    enum Layout {
        /// The label above a filled box, for a field on its own.
        case stacked
        /// A row of a grouped form: the label leading, the text trailing on one line.
        case row
        /// In a grouped form, the label above text that grows to several lines.
        case multiline
        /// The filled box alone, its label read by VoiceOver only: a field whose hint already names it, beside its own button (a
        /// comment's field and Send).
        case bare
        /// The text alone as a row of a grouped list, with no box of its own (the row is its box), its label read by VoiceOver only: a
        /// field whose section header names it (the feed side pane's Find athletes).
        case listRow
    }

    private let label: Text
    private let model: TextFieldModel
    private let state: KotlinTextFieldState
    private let layout: Layout
    private let options: TextFieldOptions
    private let hint: Text?
    private let supportingText: String?
    private let warning: String?
    private let isError: Bool
    private let onSubmit: () -> Void

    init(
        label: LocalizedStringResource, model: TextFieldModel, state: KotlinTextFieldState, layout: Layout = .stacked,
        options: TextFieldOptions = TextFieldOptions(), hint: Text? = nil, supportingText: String? = nil, warning: String? = nil,
        isError: Bool = false, onSubmit: @escaping () -> Void = {}
    ) {
        self.init(
            labelText: Text(label), model: model, state: state, layout: layout, options: options, hint: hint,
            supportingText: supportingText, warning: warning, isError: isError, onSubmit: onSubmit)
    }

    /// A field whose label Kotlin chooses (the starting distance's, by the athlete's units).
    init(
        label: any AppText, model: TextFieldModel, state: KotlinTextFieldState, layout: Layout = .stacked,
        options: TextFieldOptions = TextFieldOptions(), hint: Text? = nil, supportingText: String? = nil, warning: String? = nil,
        isError: Bool = false, onSubmit: @escaping () -> Void = {}
    ) {
        self.init(
            labelText: Text(label), model: model, state: state, layout: layout, options: options, hint: hint,
            supportingText: supportingText, warning: warning, isError: isError, onSubmit: onSubmit)
    }

    /// A field whose label its caller has drawn as a `Text`.
    init(
        label: Text, model: TextFieldModel, state: KotlinTextFieldState, layout: Layout = .stacked,
        options: TextFieldOptions = TextFieldOptions(), hint: Text? = nil, supportingText: String? = nil, warning: String? = nil,
        isError: Bool = false, onSubmit: @escaping () -> Void = {}
    ) {
        self.init(
            labelText: label, model: model, state: state, layout: layout, options: options, hint: hint,
            supportingText: supportingText, warning: warning, isError: isError, onSubmit: onSubmit)
    }

    private init(
        labelText: Text, model: TextFieldModel, state: KotlinTextFieldState, layout: Layout, options: TextFieldOptions, hint: Text?,
        supportingText: String?, warning: String?, isError: Bool, onSubmit: @escaping () -> Void
    ) {
        label = labelText
        self.hint = hint
        self.model = model
        self.state = state
        self.layout = layout
        self.options = options
        self.supportingText = supportingText
        self.warning = warning
        self.isError = isError
        self.onSubmit = onSubmit
    }

    var body: some View {
        // Read here so a refused edit redraws the field, which otherwise keeps showing what was typed.
        let _ = model.refusals
        VStack(alignment: .leading, spacing: 4) {
            switch layout {
            case .stacked:
                caption
                field(axis: .horizontal)
                    // Whatever the screen around it does: a field's text starts at its leading edge.
                    .multilineTextAlignment(.leading)
                    .fieldBox(isError: isError)
            case .row:
                HStack(spacing: 12) {
                    label
                        .foregroundStyle(isError ? AnyShapeStyle(.error) : AnyShapeStyle(.primary))
                        .fixedSize(horizontal: !options.wrapsLabel, vertical: true)
                        .layoutPriority(options.wrapsLabel ? 1 : 0)
                        .accessibilityHidden(true)
                    field(axis: .horizontal)
                        .multilineTextAlignment(.trailing)
                        .frame(minWidth: options.wrapsLabel ? valueWidth : nil)
                }
            case .multiline:
                caption
                field(axis: .vertical).lineLimit(Self.manyLines).multilineTextAlignment(.leading)
            case .bare:
                field(axis: .horizontal)
                    .multilineTextAlignment(.leading)
                    .fieldBox(isError: isError)
            case .listRow:
                field(axis: .horizontal).multilineTextAlignment(.leading)
            }
            if let warning, !isError {
                // An HStack, not a Label: a grouped form gives a Label's icon a wide column of its own.
                HStack(alignment: .firstTextBaseline, spacing: 4) {
                    Image(AppIcon.warning).imageScale(.small).accessibilityHidden(true)
                    Text(warning)
                }
                .font(.caption)
                .foregroundStyle(.secondary)
                .padding(.leading, layout == .stacked || layout == .bare ? 4 : 0)
                .frame(maxWidth: .infinity, alignment: .leading)
                .multilineTextAlignment(.leading)
            } else if let supportingText {
                Text(supportingText)
                    .font(.caption)
                    .foregroundStyle(isError ? AnyShapeStyle(.error) : AnyShapeStyle(.secondary))
                    .padding(.leading, layout == .stacked || layout == .bare ? 4 : 0)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .multilineTextAlignment(.leading)
            }
        }
        .follows(model, state: state)
    }

    /// The lines of a field of several.
    private static let manyLines = 3...12

    /// What a wrapping label leaves for its row's value: room for a long number at the text size, short of crowding the label out.
    private var valueWidth: CGFloat { min(scaledValueWidth, 150) }

    private var caption: some View {
        label
            .font(.caption)
            .foregroundStyle(isError ? AnyShapeStyle(.error) : AnyShapeStyle(.secondary))
            .padding(.leading, layout == .stacked ? 4 : 0)
            .frame(maxWidth: .infinity, alignment: .leading)
            .accessibilityHidden(true)
    }

    @ViewBuilder private func field(axis: Axis) -> some View {
        if options.reportsCursor {
            let many = axis == .vertical
            CursorTextField(
                model: model, label: label, hint: hint, options: options, lines: many ? Self.manyLines : CursorTextView.oneLine,
                writesLines: many, onSubmit: onSubmit)
        } else {
            systemField(axis: axis)
        }
    }

    private func systemField(axis: Axis) -> some View {
        TextField(text: model.binding, prompt: hint ?? Text(verbatim: ""), axis: axis) { label }
            // Said outright: with a prompt, even an empty one, the system's field doesn't tell VoiceOver its label.
            .accessibilityLabel(options.spokenLabel ?? label)
            .keyboardType(options.keyboard)
            .textInputAutocapitalization(options.capitalization)
            .autocorrectionDisabled(!options.autocorrection)
            .textContentType(options.contentType)
            .submitLabel(options.submitLabel)
            .onSubmit(onSubmit)
            .focused($focused)
            .onAppear { if options.focusesOnAppear { focused = true } }
            .onChange(of: focused) { options.onFocusChange?(focused) }
            .toolbar {
                if options.needsDoneBar && focused {
                    ToolbarItemGroup(placement: .keyboard) {
                        Spacer()
                        Button(.actionDone) {
                            focused = false
                            onSubmit()
                        }
                    }
                }
            }
    }
}

extension View {
    /// A field's box: the text inset in a filled rounded box, outlined in the error colour while `isError`, as a stacked or bare field and the comment
    /// preview's Add a comment draw it.
    func fieldBox(isError: Bool = false) -> some View {
        padding(.horizontal, 12)
            .padding(.vertical, 11)
            .background(Color(.tertiarySystemFill), in: RoundedRectangle(cornerRadius: 10))
            .overlay {
                if isError { RoundedRectangle(cornerRadius: 10).strokeBorder(.error, lineWidth: 1) }
            }
    }
}
