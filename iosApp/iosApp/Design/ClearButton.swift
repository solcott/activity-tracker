import SwiftUI

/// The filled cross that empties a field or lets go of a choice, muted, which takes the font around it. Its target is 44 points around the
/// glyph; it is laid out as large as that too, unless `tight`, when the target reaches past a button laid out as its glyph.
struct ClearButton: View {
    let label: Text
    var tight = false
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: "xmark.circle.fill")
                .foregroundStyle(.secondary)
                .frame(minWidth: tight ? nil : 44, minHeight: tight ? nil : 44)
                .contentShape(Rectangle().inset(by: tight ? -11 : 0))
        }
        .buttonStyle(.plain)
        .accessibilityLabel(label)
    }
}
