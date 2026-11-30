import SwiftUI

/// Why an action failed, or that the session must sign in again, with Sign in again when Kotlin's `SignInAgainNotice` offers it: the row
/// a list or form shows over its content. `signInAgain` sends the screen's own Sign in again event. A list's row centres it; a form's
/// row starts it at the leading edge, as its other rows' text.
struct SignInAgainNoticeRow: View {
    let notice: SignInAgainNotice
    var alignment: HorizontalAlignment = .center
    let signInAgain: () -> Void

    var body: some View {
        VStack(alignment: alignment, spacing: 8) {
            ErrorMessage(notice.error, layout: .row)
            if notice.offersSignInAgain {
                AppSecondaryButton(.actionSignInAgain, action: signInAgain)
            }
        }
        .frame(maxWidth: .infinity, alignment: Alignment(horizontal: alignment, vertical: .center))
    }
}
