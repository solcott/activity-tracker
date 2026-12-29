import SwiftUI

/// What Manage club and Invite people show without a session as the club on this device (design D6): why, and Sign in as the club,
/// which opens the club's host in the system's sign-in sheet. It is a step to take, not a failure, so it's a notice and never red. The shared pages' `ClubSignInNote`.
struct ClubSignInRows: View {
    let signingIn: Bool
    let signIn: () -> Void
    @Environment(\.openEdges) private var edges

    var body: some View {
        let texts = ClubTexts.shared
        Section {
            // A form's row is the notice's surface already; an open page has none.
            NoticeCard(title: texts.signInNeeded, line: texts.signInNeededLine, framed: edges != nil) {
                AppButton(texts.signIn(signingIn: signingIn), wide: true, action: signIn).disabled(signingIn)
            }
            .openInsets(vertical: 12)
        }
        .listSectionSeparator(edges != nil ? .hidden : .automatic)
    }
}
