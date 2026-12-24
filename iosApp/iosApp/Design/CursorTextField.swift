import SwiftUI
import UIKit

/// A field whose presenter knows where the cursor is and can put text there (feed/mentions, dev/ios-swift-interop): a `UITextView` over a
/// `TextFieldModel`, drawn and behaving as the system's field does. SwiftUI's own `TextField(text:selection:)` hands over a selection
/// before the text it belongs to and stops the app when the two are read together, so a text view is used for these fields alone.
///
/// It grows with its text to `maxLines` and then scrolls, and Return submits and closes the keyboard, as the system's one-line field has it.
struct CursorTextField: View {
    let model: TextFieldModel
    let label: Text
    let hint: Text?
    let options: TextFieldOptions
    let onSubmit: () -> Void

    var body: some View {
        // Read here so that a presenter's change, or a refused edit, updates the text view.
        let _ = (model.refusals, model.placement.count)
        CursorTextView(model: model, text: model.text, options: options, onSubmit: onSubmit)
            .background(alignment: .leading) {
                if model.text.isEmpty, let hint {
                    hint.foregroundStyle(Color(.placeholderText)).lineLimit(1).allowsHitTesting(false).accessibilityHidden(true)
                }
            }
            .accessibilityLabel(label)
    }
}

/// The text view itself. What it holds is written to the model with its cursor; what the model holds is shown when it differs, and the
/// cursor is moved only when the presenter placed it (`TextFieldModel.placement`), never by typed text coming back.
struct CursorTextView: UIViewRepresentable {
    /// The most lines it grows to before it scrolls.
    static let maxLines = 5

    let model: TextFieldModel
    let text: String
    let options: TextFieldOptions
    let onSubmit: () -> Void

    @MainActor
    final class Coordinator: NSObject, UITextViewDelegate {
        var parent: CursorTextView
        /// The placement last shown.
        var shown: Int32
        /// Whether the view is being given text or a cursor, which it reports as if the athlete had made the change.
        private var placing = false

        init(_ parent: CursorTextView) {
            self.parent = parent
            shown = parent.model.placement.count
        }

        /// Shows what the model holds.
        func show(in view: UITextView) {
            let model = parent.model
            let placed = model.placement.count != shown
            guard placed || view.text != model.text else { return }
            placing = true
            if view.text != model.text { view.text = model.text }
            if placed {
                let end = view.text.utf16.count
                view.selectedRange = NSRange(location: min(model.placement.cursor ?? end, end), length: 0)
                shown = model.placement.count
            }
            placing = false
            view.invalidateIntrinsicContentSize()
        }

        private func report(_ view: UITextView) {
            guard !placing else { return }
            let selection = view.selectedRange
            parent.model.edit(view.text, cursor: selection.length == 0 ? selection.location : nil)
        }

        func textViewDidChange(_ view: UITextView) {
            report(view)
            // An edit the rules cut or refused leaves the view showing what was typed.
            show(in: view)
            view.invalidateIntrinsicContentSize()
        }

        func textViewDidChangeSelection(_ view: UITextView) { report(view) }

        func textView(_ view: UITextView, shouldChangeTextIn range: NSRange, replacementText text: String) -> Bool {
            guard text == "\n" else { return true }
            parent.onSubmit()
            // The system's field closes the keyboard on Return.
            view.resignFirstResponder()
            return false
        }

        func textViewDidBeginEditing(_ view: UITextView) { parent.options.onFocusChange?(true) }

        func textViewDidEndEditing(_ view: UITextView) { parent.options.onFocusChange?(false) }
    }

    func makeCoordinator() -> Coordinator { Coordinator(self) }

    func makeUIView(context: Context) -> UITextView {
        let view = UITextView()
        view.delegate = context.coordinator
        view.backgroundColor = .clear
        view.font = .preferredFont(forTextStyle: .body)
        view.adjustsFontForContentSizeCategory = true
        view.textContainerInset = .zero
        view.textContainer.lineFragmentPadding = 0
        view.isScrollEnabled = false
        view.keyboardType = options.keyboard
        view.autocorrectionType = options.autocorrection ? .default : .no
        view.returnKeyType = .done
        view.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        view.text = model.text
        return view
    }

    func updateUIView(_ view: UITextView, context: Context) {
        context.coordinator.parent = self
        context.coordinator.show(in: view)
    }

    func sizeThatFits(_ proposal: ProposedViewSize, uiView view: UITextView, context: Context) -> CGSize? {
        guard let width = proposal.width, width.isFinite else { return nil }
        let line = view.font?.lineHeight ?? 0
        let most = (line * CGFloat(Self.maxLines)).rounded(.up)
        let height = view.sizeThatFits(CGSize(width: width, height: .greatestFiniteMagnitude)).height
        let scrolls = height > most
        if view.isScrollEnabled != scrolls { view.isScrollEnabled = scrolls }
        return CGSize(width: width, height: min(height, most))
    }
}
