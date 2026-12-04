import SwiftUI

extension View {
    /// An edit form's page (edit gear, edit collection, edit activity): titled [title] with no back of the stack's, which pops without
    /// asking the presenter, and Cancel leading the bar sending `back`, which Kotlin's `DiscardGuard` answers by leaving or by setting
    /// `confirmingDiscard`; that shows "Discard changes?", whose Discard sends `discard` and whose dismissal sends `keepEditing`.
    func unsavedEditor(
        title: Text, confirmingDiscard: Bool, back: @escaping () -> Void, discard: @escaping () -> Void,
        keepEditing: @escaping () -> Void
    ) -> some View {
        pageTitle(title, canGoBack: false)
            .appToolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button(.actionCancel, action: back)
                }
            }
            .alert(Text(.editDiscardTitle), isPresented: .shown(confirmingDiscard, onDismiss: keepEditing)) {
                Button(.editDiscard, role: .destructive, action: discard)
                Button(.actionCancel, role: .cancel) {}
            } message: {
                Text(.editDiscardMessage)
            }
    }
}
