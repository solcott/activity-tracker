import SwiftUI

extension View {
    /// An edit form's page (edit gear, edit collection, edit activity, the zone forms): titled [title] with no back of the stack's, which
    /// pops without asking the presenter, and Cancel leading the bar sending `back`, which Kotlin's `DiscardGuard` answers by leaving or by
    /// setting `confirmingDiscard`; that shows "Discard changes?", whose Discard sends `discard` and whose dismissal sends `keepEditing`.
    /// In a column beside Settings' list (`\.inPane`) the header's own back sends `back` instead, so the page keeps its way back there.
    func unsavedEditor(
        title: Text, confirmingDiscard: Bool, back: @escaping () -> Void, discard: @escaping () -> Void,
        keepEditing: @escaping () -> Void
    ) -> some View {
        modifier(UnsavedEditorTitle(title: title, back: back))
            .alert(Text(.editDiscardTitle), isPresented: .shown(confirmingDiscard, onDismiss: keepEditing)) {
                Button(.editDiscard, role: .destructive, action: discard)
                Button(.actionCancel, role: .cancel) {}
            } message: {
                Text(.editDiscardMessage)
            }
    }
}

/// The title of an `unsavedEditor`: Cancel in place of the stack's back, or the column header's back in a column.
private struct UnsavedEditorTitle: ViewModifier {
    let title: Text
    let back: () -> Void
    @Environment(\.inPane) private var inPane

    func body(content: Content) -> some View {
        if inPane {
            content.pageTitle(title, back: back)
        } else {
            content
                .pageTitle(title, canGoBack: false)
                .appToolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button(.actionCancel, action: back)
                    }
                }
        }
    }
}
