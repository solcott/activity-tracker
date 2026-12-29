import SwiftUI
import Testing
import UIKit

@testable import ActivityTracker

/// The list an @ opens over a form's foot (feed/mentions, "The list in a form"), in a window: the line being written stays above it as the
/// text goes on, nothing in the form changes size, and Return starts a new line.
@MainActor
@Suite(.serialized)
struct FormMentionsTests {
    private let window: UIWindow

    init() throws {
        let scene = try #require(UIApplication.shared.connectedScenes.first as? UIWindowScene)
        window = UIWindow(windowScene: scene)
        window.frame = CGRect(x: 0, y: 0, width: 393, height: 560)
        let state = try #require(Samples.editActivityVariants["mentionList"])
        window.rootViewController = UIHostingController(rootView: NavigationStack { EditActivityView(state: state) })
        window.makeKeyAndVisible()
        window.layoutIfNeeded()
    }

    private func find(_ view: UIView) -> UITextView? { view as? UITextView ?? view.subviews.lazy.compactMap(find).first }

    private func eventually(_ holds: () -> Bool) async -> Bool {
        for _ in 0..<150 where !holds() { try? await Task.sleep(for: .milliseconds(20)) }
        return holds()
    }

    private func lineBottom(_ view: UITextView) -> CGFloat {
        guard let cursor = view.selectedTextRange?.end else { return .infinity }
        return view.convert(view.caretRect(for: cursor), to: nil).maxY
    }

    private func coveredFrom(_ view: UITextView) -> CGFloat? {
        (view.delegate as? CursorTextView.Coordinator)?.parent.coveredFrom
    }

    @Test func theLineBeingWrittenStaysAboveTheList() async throws {
        #expect(await eventually { find(window) != nil })
        let view = try #require(find(window))
        view.hidesKeyboard()
        #expect(
            await eventually {
                window.makeKeyAndVisible()
                return view.becomeFirstResponder() && coveredFrom(view) != nil
            })
        view.selectedRange = NSRange(location: view.text.utf16.count, length: 0)
        for line in 1...8 {
            view.insertText("\nLine \(line)")
            let clear = await eventually { coveredFrom(view).map { lineBottom(view) <= $0 } ?? false }
            #expect(clear, "line \(line) ends at \(lineBottom(view)), the list starts at \(coveredFrom(view) ?? -1)")
        }
        #expect(view.text.hasSuffix("Line 7\nLine 8"))
    }

    @Test func returnStartsANewLineInAFieldOfSeveral() async throws {
        #expect(await eventually { find(window) != nil })
        let view = try #require(find(window))
        view.hidesKeyboard()
        let range = NSRange(location: view.text.utf16.count, length: 0)
        #expect(view.delegate?.textView?(view, shouldChangeTextIn: range, replacementText: "\n") == true)
    }
}
