import SwiftUI

extension ScrollViewProxy {
    /// Opens a list at the row `id`, held at `anchor`. A list scrolls only to a row it has placed, so it is tried again while the rows around
    /// it are laid out, until `isShown` says the row is on screen (the list tracks its rows by `onAppear`).
    func land(on id: some Hashable, anchor: UnitPoint, isShown: () -> Bool) async {
        await ScrollLanding.land(scroll: { scrollTo(id, anchor: anchor) }, isShown: isShown)
    }
}

/// How a list gets to a row it opens at: apart from the list, so it can be tested.
enum ScrollLanding {
    /// Two seconds in all, for a long list on a slow phone; then the list stays wherever it got to.
    static let tries = 40

    /// Calls `scroll` until `isShown`, `pause` apart, and once more to settle the row where it belongs now that its neighbours are placed.
    /// Stops when the page goes.
    static func land(pause: Duration = .milliseconds(50), scroll: () -> Void, isShown: () -> Bool) async {
        for _ in 0..<tries where !Task.isCancelled {
            scroll()
            try? await Task.sleep(for: pause)
            if isShown() { break }
        }
        scroll()
    }
}
