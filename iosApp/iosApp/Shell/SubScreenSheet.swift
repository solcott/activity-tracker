import KotlinRuntimeSupport
import SwiftUI

extension View {
    /// A carrier's sheet sub-screen drawn natively (dev/presenter-host): SwiftUI's own sheet while `screen` (the carrier's open sheet) is
    /// set, drawing the sub-screen's states with `content`, and the carrier's question (Block, delete) once the sheet has gone, since an
    /// alert doesn't present over a sheet that is still dismissing. It reads the page's record from the environment (`\.hostRecord`; nil
    /// in previews and snapshots, where it shows nothing), keeps drawing the screen it opened with while the sheet slides away after the
    /// carrier cleared it, tells the carrier when a swipe down closes it (`closed`), and closes the sub-record once the sheet has gone, so
    /// the next one opens afresh. `outerEvent` gets the sub-screen's outer events, as `SubScreenView` hands them on.
    func subScreenSheet<Screen: KotlinRuntimeSupport._KotlinBridgeable, SubState, Sheet: View, Actions: View, Message: View>(
        _ screen: Screen?,
        closed: @escaping () -> Void,
        outerEvent: @escaping (any SubCircuitOuterEvent) -> Void,
        @ViewBuilder content: @escaping (SubState) -> Sheet,
        question: SubScreenQuestion<Actions, Message>
    ) -> some View {
        modifier(
            SubScreenSheetModifier(screen: screen, closed: closed, outerEvent: outerEvent, content: content, question: question))
    }
}

/// The carrier's alert a sheet sub-screen holds back until the sheet has gone: its title, buttons and message, shown while `asked` (the
/// carrier holds the question), and `dismissed` for the alert going some other way than its buttons.
struct SubScreenQuestion<Actions: View, Message: View> {
    let title: Text
    let asked: Bool
    let dismissed: () -> Void
    @ViewBuilder let actions: () -> Actions
    @ViewBuilder let message: () -> Message
}

private struct SubScreenSheetModifier<Screen: KotlinRuntimeSupport._KotlinBridgeable, SubState, Sheet: View, Actions: View, Message: View>:
    ViewModifier
{
    let screen: Screen?
    let closed: () -> Void
    let outerEvent: (any SubCircuitOuterEvent) -> Void
    let content: (SubState) -> Sheet
    let question: SubScreenQuestion<Actions, Message>
    @Environment(\.hostRecord) private var record
    /// The screen the sheet shows, from when the carrier opens it until the sheet has gone.
    @State private var shown: Screen?

    func body(content page: Content) -> some View {
        page
            .onChange(of: screen != nil, initial: true) {
                if let screen { shown = screen }
            }
            .sheet(isPresented: presented, onDismiss: gone) {
                if let record, let screen = shown ?? screen {
                    SubScreenView(record, screen: screen, outerEvent: outerEvent, content: content)
                }
            }
            .alert(question.title, isPresented: asking, actions: question.actions, message: question.message)
    }

    /// Open while the carrier holds a sheet, in a page the host draws. A swipe down tells the carrier the sheet closed, as the shared
    /// sheet does.
    private var presented: Binding<Bool> {
        .shown(record != nil && screen != nil, onDismiss: closed)
    }

    private var asking: Binding<Bool> {
        // A tap on either button answers already; this is for the alert going some other way.
        .shown(question.asked && shown == nil, onDismiss: question.dismissed)
    }

    private func gone() {
        if let record, let shown {
            record.sub(screen: shown, outerEventSink: { _ in }).close()
        }
        shown = nil
    }
}
