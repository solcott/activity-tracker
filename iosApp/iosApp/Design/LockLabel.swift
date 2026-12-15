import SwiftUI

/// A narrower detail's lock line (a map or routes only some see): the lock glyph and its words, read as one phrase that says who sees it.
/// The place sets its font and colour. Named apart from Kotlin's `LockLine`, which it draws.
struct LockLabel: View {
    private let text: Text
    private let spoken: Text

    init(_ text: Text, spoken: Text) {
        self.text = text
        self.spoken = spoken
    }

    /// Kotlin's lock line: its words, and the phrase read for it.
    init(_ lock: LockLine) {
        self.init(Text(lock.text), spoken: Text(lock.spoken))
    }

    var body: some View {
        HStack(spacing: 4) {
            Image(.lock)
            text
        }
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(spoken)
    }
}
