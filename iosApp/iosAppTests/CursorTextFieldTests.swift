import SwiftUI
import Testing

@testable import ActivityTracker

extension UITextView {
    /// Takes focus with no keyboard: it would come up over every window of the scene, and move the pages the other suites are measuring.
    func hidesKeyboard() {
        inputView = UIView()
    }
}

/// The text view behind a field that reports its cursor (feed/mentions, dev/ios-swift-interop), in a window: it takes the focus a screen
/// gives it, says where the cursor is, goes where the presenter puts it, and grows with its text.
@MainActor
@Suite(.serialized)
struct CursorTextFieldTests {
    @Observable
    final class Page {
        var wantsFocus = false
        var hasFocus = false
        var submits = 0
    }

    private final class FakeText: FieldText {
        var value = ""
        private(set) var position: Int32?
        private(set) var placements: Int32 = 0

        func edit(value: String, position: Int32?) {
            self.value = value
            self.position = position
        }

        func presenterSets(_ text: String, cursor: Int32) {
            value = text
            position = cursor
            placements += 1
        }
    }

    private struct Host: View {
        let model: TextFieldModel
        let page: Page
        @FocusState private var focused: Bool

        var body: some View {
            CursorTextField(model: model, label: Text(verbatim: "Comment"), hint: nil, options: TextFieldOptions(reportsCursor: true)) {
                page.submits += 1
            }
            .focused($focused)
            .onChange(of: page.wantsFocus) { focused = page.wantsFocus }
            .onChange(of: focused) { page.hasFocus = focused }
        }
    }

    private let state = FakeText()
    private let page = Page()
    private let model: TextFieldModel
    private let window: UIWindow
    private let host: UIViewController

    init() throws {
        model = TextFieldModel(state)
        let scene = try #require(UIApplication.shared.connectedScenes.first as? UIWindowScene)
        window = UIWindow(windowScene: scene)
        host = UIHostingController(rootView: Host(model: model, page: page))
        show()
    }

    /// Puts the page in the window, and the window in front. A snapshot suite running meanwhile draws in whichever window is key, and leaves
    /// that window without what it showed.
    private func show() {
        if window.rootViewController !== host { window.rootViewController = host }
        window.makeKeyAndVisible()
        window.layoutIfNeeded()
    }

    private func textView() throws -> UITextView {
        func find(_ view: UIView) -> UITextView? { view as? UITextView ?? view.subviews.lazy.compactMap(find).first }
        let view = try #require(find(window))
        view.hidesKeyboard()
        return view
    }

    /// Waits for what SwiftUI does on a later turn of the run loop, for at most two seconds.
    private func eventually(_ holds: () -> Bool) async -> Bool {
        for _ in 0..<100 where !holds() { try? await Task.sleep(for: .milliseconds(20)) }
        return holds()
    }

    @Test func takesAndGivesUpTheFocusItsScreenGives() async throws {
        let view = try textView()
        // A request made while another suite holds the window is lost, so it is made again.
        for _ in 0..<5 where !page.hasFocus {
            show()
            page.wantsFocus = true
            if await eventually({ view.isFirstResponder && page.hasFocus }) { break }
            page.wantsFocus = false
            try await Task.sleep(for: .milliseconds(100))
        }
        #expect(view.isFirstResponder)
        #expect(page.hasFocus)
        page.wantsFocus = false
        #expect(await eventually { !view.isFirstResponder })
    }

    @Test func tellsItsScreenWhenATapFocusesIt() async throws {
        let view = try textView()
        #expect(
            await eventually {
                show()
                view.becomeFirstResponder()
                return page.hasFocus
            })
        view.resignFirstResponder()
        #expect(await eventually { !page.hasFocus })
    }

    @Test func typingReportsTheTextAndTheCursorTogether() async throws {
        let view = try textView()
        view.becomeFirstResponder()
        view.insertText("🚵🏽‍♀️ @bo")
        #expect(state.value == "🚵🏽‍♀️ @bo")
        #expect(state.position == Int32("🚵🏽‍♀️ @bo".utf16.count))
        view.selectedRange = NSRange(location: 0, length: 0)
        #expect(await eventually { state.position == 0 })
        view.selectAll(nil)
        #expect(await eventually { state.position == nil })
    }

    @Test func goesWhereThePresenterPutsIt() async throws {
        let view = try textView()
        view.becomeFirstResponder()
        view.insertText("Hey @bo, nice")
        state.presenterSets("Hey @bob.test, nice", cursor: 13)
        model.refresh()
        #expect(await eventually { view.text == "Hey @bob.test, nice" && view.selectedRange == NSRange(location: 13, length: 0) })
    }

    @Test func returnSubmitsAddsNoLineAndClosesTheKeyboard() async throws {
        let view = try textView()
        #expect(view.becomeFirstResponder())
        view.insertText("nice")
        let typed = view.delegate?.textView?(view, shouldChangeTextIn: NSRange(location: 4, length: 0), replacementText: "\n")
        #expect(typed == false)
        #expect(page.submits == 1)
        #expect(view.text == "nice")
        #expect(!view.isFirstResponder)
    }

    @Test func growsToFiveLinesAndThenScrolls() async throws {
        let view = try textView()
        let line = view.bounds.height
        view.insertText(String(repeating: "a word or two ", count: 12))
        #expect(await eventually { view.bounds.height > line * 1.5 })
        #expect(!view.isScrollEnabled)
        view.insertText(String(repeating: "a word or two ", count: 60))
        #expect(await eventually { view.isScrollEnabled })
        #expect(view.bounds.height < line * 5.5)
    }
}
