import SwiftUI

extension View {
    /// An edit form's page (edit gear, edit collection, edit activity, edit profile, the zone forms): titled [title] with no back of the
    /// stack's, which pops without asking the presenter, and Cancel leading the bar calling the form's `back()`, which Kotlin's
    /// `DiscardGuard` answers by leaving or by setting `confirmDiscard`; that shows "Discard changes?", whose Discard calls `discard()` and
    /// whose dismissal `keepEditing()` (`DiscardsChanges`). In a column beside Settings' list (`\.inPane`) the header's own back calls
    /// `back()` instead, so the page keeps its way back there.
    func unsavedEditor(title: Text, form: any DiscardsChanges) -> some View {
        modifier(UnsavedEditorTitle(title: title, back: { form.back() }))
            .alert(Text(.editDiscardTitle), isPresented: .shown(form.confirmDiscard, onDismiss: { form.keepEditing() })) {
                Button(.editDiscard, role: .destructive) { form.discard() }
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
