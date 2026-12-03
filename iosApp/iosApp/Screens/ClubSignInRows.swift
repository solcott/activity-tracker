import SwiftUI

/// What Manage club and Invite people show without a session as the club on this device (design D6): why, and Sign in as the club,
/// which opens the club's host in the system's sign-in sheet. The shared pages' `ClubSignInNote`.
struct ClubSignInRows: View {
    let signingIn: Bool
    let signIn: () -> Void

    var body: some View {
        ErrorMessage(UiError(kind: .ClubSessionMissing, reason: nil)).listStatusRow()
        Section {
            AppButton(signingIn ? LocalizedStringResource.clubSigningIn : .clubSignInAs, wide: true, action: signIn).disabled(signingIn)
        }
    }
}
