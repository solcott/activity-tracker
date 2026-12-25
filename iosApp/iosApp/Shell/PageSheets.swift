import SwiftUI

extension EnvironmentValues {
    /// The key of the page on top of the tab on screen, or "" in a tab that isn't on screen; nil outside the host's stacks, as in a
    /// preview or a snapshot. A page whose sheet is part of it for as long as it shows (Record) presents that sheet only while it is this
    /// page: SwiftUI keeps a covered page's sheet up over whatever covers it.
    @Entry var topPageKey: String?
}

extension View {
    /// Closes what the page on top of this stack had up (a sheet, a cover, a question) once another page takes its place, as a link does
    /// (ui/ios-native-shell). SwiftUI leaves such a sheet over the new page, and one whose page left the stack has no presenter left to
    /// answer it, so none of its buttons work. `page` is the key of the page on top, nil while the tab isn't on screen.
    func closingSheets(whenLeaving page: String?) -> some View {
        modifier(PageSheetsModifier(page: page))
    }
}

private struct PageSheetsModifier: ViewModifier {
    let page: String?
    @State private var window = WindowReference()

    func body(content: Content) -> some View {
        content
            .background(WindowReader(reference: window))
            .onChange(of: page) { PageSheets.closeLeft(in: window.window) }
    }
}

@MainActor enum PageSheets {
    /// Closes the sheet up over `window` now, unless it is closing by itself a moment later: a page that closes its sheet and opens another
    /// page in one step does so, and so does Record's. One the new page brings up meanwhile is left alone.
    static func closeLeft(in window: UIWindow?) {
        guard let root = window?.rootViewController, let sheet = root.presentedViewController else { return }
        Task {
            guard root.presentedViewController === sheet, !sheet.isBeingDismissed else { return }
            root.dismiss(animated: true)
        }
    }
}

/// Holds the window a view is in, without keeping it alive.
@MainActor private final class WindowReference {
    weak var window: UIWindow?
}

/// Tells `reference` the window this view is in, so an iPad with two windows closes only this one's sheet.
private struct WindowReader: UIViewRepresentable {
    let reference: WindowReference

    func makeUIView(context: Context) -> Reader { Reader(reference: reference) }

    func updateUIView(_ view: Reader, context: Context) {}

    final class Reader: UIView {
        private let reference: WindowReference

        init(reference: WindowReference) {
            self.reference = reference
            super.init(frame: .zero)
            isUserInteractionEnabled = false
        }

        @available(*, unavailable) required init?(coder: NSCoder) { nil }

        override func didMoveToWindow() {
            super.didMoveToWindow()
            if let window { reference.window = window }
        }
    }
}
