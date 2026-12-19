import SwiftUI

/// Why an action failed, or that the session must sign in again, with Sign in again when Kotlin's `SignInAgainNotice` offers it: the row
/// a list or form shows over its content. `signInAgain` sends the screen's own Sign in again event.
///
/// Signing in again is a notice (DESIGN.md "Notices"), as the shared `SignInAgainCard`: "New permissions needed", why in one line, the
/// error's own words under More, and Sign in again. A list's row draws it as a card; a form's row (`alignment: .leading`) is the card
/// already, so it draws the notice alone. Any other failure stays `ErrorMessage` in the error colour, with Sign in again under it when the
/// session needs it too: a list's row centres it, a form's starts it at the leading edge, as its other rows' text.
struct SignInAgainNoticeRow: View {
    let notice: SignInAgainNotice
    var alignment: HorizontalAlignment = .center
    let signInAgain: () -> Void

    var body: some View {
        if AppPackage.getAsksSignInAgain(notice.error) {
            NoticeCard(
                title: Text(.noticePermissionsTitle), line: Text(.loginSignInAgain),
                more: Text(ErrorTexts.shared.of(error: notice.error)), framed: alignment == .center
            ) {
                AppSecondaryButton(.actionSignInAgain, action: signInAgain)
            }
        } else {
            VStack(alignment: alignment, spacing: 8) {
                ErrorMessage(notice.error, layout: .row)
                if notice.offersSignInAgain {
                    AppSecondaryButton(.actionSignInAgain, action: signInAgain)
                }
            }
            .frame(maxWidth: .infinity, alignment: Alignment(horizontal: alignment, vertical: .center))
        }
    }
}

/// A form's failure at its top: a save refused for a permission the session lacks as the sign-in-again notice with Sign in again
/// (Kotlin's `SignInAgainNotice.forFailure`, the state's `signInAgainNotice`), any other failure as `FormErrorSection`'s text.
struct FormFailureSection: View {
    let error: UiError?
    let notice: SignInAgainNotice?
    let signInAgain: () -> Void

    init(_ error: UiError?, notice: SignInAgainNotice?, signInAgain: @escaping () -> Void) {
        self.error = error
        self.notice = notice
        self.signInAgain = signInAgain
    }

    var body: some View {
        if let notice {
            Section { SignInAgainNoticeRow(notice: notice, alignment: .leading, signInAgain: signInAgain) }
        } else {
            FormErrorSection(error)
        }
    }
}
