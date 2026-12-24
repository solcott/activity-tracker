import SwiftUI
import UIKit

/// A field whose presenter knows where the cursor is and can put text there (feed/mentions, dev/ios-swift-interop): a `UITextView` over a
/// `TextFieldModel`, drawn and behaving as the system's field does. SwiftUI's own `TextField(text:selection:)` hands over a selection
/// before the text it belongs to and stops the app when the two are read together, so a text view is used for these fields alone.
///
/// It grows with its text to the most of its `lines` and then scrolls. Return submits and closes the keyboard, as the system's one-line
/// field has it, unless the field is one `writesLines`, where it starts a new line.
struct CursorTextField: View {
    let model: TextFieldModel
    let label: Text
    let hint: Text?
    let options: TextFieldOptions
    var lines = CursorTextView.oneLine
    var writesLines = false
    let onSubmit: () -> Void
    @Environment(FootCover.self) private var cover: FootCover?

    var body: some View {
        // Read here so that a presenter's change, or a refused edit, updates the text view.
        let _ = (model.refusals, model.placement.count)
        CursorTextView(
            model: model, text: model.text, options: options, lines: lines, writesLines: writesLines, coveredFrom: cover?.top,
            onSubmit: onSubmit
        )
        .background(alignment: writesLines ? .topLeading : .leading) {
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
    /// The lines of a field that starts as one and grows.
    static let oneLine = 1...5
    /// Under the line being written, over the list.
    private static let gap: CGFloat = 8

    let model: TextFieldModel
    let text: String
    let options: TextFieldOptions
    /// The fewest lines it is tall, and the most it grows to before it scrolls.
    var lines = Self.oneLine
    /// Whether Return starts a new line.
    var writesLines = false
    /// Where a list over the form's foot starts, in the window (`FootCover`); nil for none. The line being written stays above it.
    var coveredFrom: CGFloat?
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
            keepClear(view)
        }

        func textViewDidChangeSelection(_ view: UITextView) {
            report(view)
            keepClear(view)
        }

        func scrollViewDidScroll(_ scrollView: UIScrollView) {
            if let view = scrollView as? UITextView { keepClear(view) }
        }

        /// Scrolls the form once it's laid out, so that the line being written is above the list over its foot, but never so far that the
        /// line's own top goes under the title bar.
        func keepClear(_ view: UITextView) {
            guard parent.coveredFrom != nil else { return }
            DispatchQueue.main.async { [weak self, weak view] in
                guard let view, let top = self?.parent.coveredFrom, view.isFirstResponder, let cursor = view.selectedTextRange?.end,
                    let form = sequence(first: view.superview, next: { $0?.superview }).lazy.compactMap({ $0 as? UIScrollView }).first
                else { return }
                view.superview?.layoutIfNeeded()
                let line = view.convert(view.caretRect(for: cursor), to: nil)
                let bar = form.convert(form.bounds, to: nil).minY + form.adjustedContentInset.top
                let down = min(max(0, line.maxY + CursorTextView.gap - top), line.minY - bar)
                guard abs(down) > 0.5 else { return }
                form.setContentOffset(CGPoint(x: form.contentOffset.x, y: form.contentOffset.y + down), animated: false)
            }
        }

        func textView(_ view: UITextView, shouldChangeTextIn range: NSRange, replacementText text: String) -> Bool {
            guard text == "\n", !parent.writesLines else { return true }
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
        view.returnKeyType = writesLines ? .default : .done
        view.setContentCompressionResistancePriority(.defaultLow, for: .horizontal)
        view.text = model.text
        return view
    }

    func updateUIView(_ view: UITextView, context: Context) {
        let moved = context.coordinator.parent.coveredFrom != coveredFrom
        context.coordinator.parent = self
        context.coordinator.show(in: view)
        if moved { context.coordinator.keepClear(view) }
    }

    func sizeThatFits(_ proposal: ProposedViewSize, uiView view: UITextView, context: Context) -> CGSize? {
        guard let width = proposal.width, width.isFinite else { return nil }
        let line = view.font?.lineHeight ?? 0
        let least = lines.lowerBound > 1 ? (line * CGFloat(lines.lowerBound)).rounded(.up) : 0
        let most = (line * CGFloat(lines.upperBound)).rounded(.up)
        let height = view.sizeThatFits(CGSize(width: width, height: .greatestFiniteMagnitude)).height
        let scrolls = height > most
        if view.isScrollEnabled != scrolls { view.isScrollEnabled = scrolls }
        return CGSize(width: width, height: min(max(height, least), most))
    }
}
