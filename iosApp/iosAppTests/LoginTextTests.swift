import Testing

@testable import ActivityTracker

/// What sign-in says (auth/sign-in, ui/error-messages). The wording is chosen in Kotlin (`LoginTexts`, with its own tests); these hold
/// that the catalog reads each choice as the shared UI does.
@MainActor
struct LoginTextTests {
    private func failure(_ stage: AuthStatus.Stage, _ reason: DataError? = nil) -> String {
        AppStrings.string(LoginTexts.shared.failure(status: AuthStatus.Failed(stage: stage, reason: reason, host: nil)))
    }

    @Test func eachStageSaysWhatFailed() {
        #expect(failure(.Start) == "Couldn't start sign-in")
        #expect(failure(.Complete) == "Sign-in failed")
        #expect(failure(.FindAccount) == "No account found for that handle")
    }

    @Test func aReasonWorthSayingFollowsWhatFailed() {
        #expect(failure(.Start, DataError.Network.shared) == "Couldn't start sign-in. Couldn't reach the server.")
        #expect(failure(.Complete, DataError.Serialization.shared) == "Sign-in failed. The app couldn't read the server's reply.")
    }

    @Test func theLeftNoticeNamesTheAccount() {
        let notice = LoginNotice.Left(handle: "alice.test")
        #expect(AppStrings.string(LoginTexts.shared.noticeTitle(notice: notice)) == "You've left Activity Tracker")
        #expect(
            AppStrings.string(LoginTexts.shared.noticeLine(notice: notice))
                == "Your ATProto account alice.test and its other apps are unchanged.")
    }

    @Test func anExpiryWithARecordingSaysItStillRuns() {
        #expect(
            AppStrings.string(LoginTexts.shared.noticeLine(notice: LoginNotice.Expired(recording: true)))
                == "Sign in again to carry on. Your recording is still running.")
    }

    @Test func signInReadsSignInAgainAfterAnExpiry() throws {
        #expect(AppStrings.string(LoginTexts.shared.signIn(state: try #require(Samples.login["expired"]))) == "Sign in again")
        #expect(AppStrings.string(LoginTexts.shared.signIn(state: try #require(Samples.login["left"]))) == "Sign in")
    }

    @Test func aSignUpThatCouldntBeFinishedSaysToSignIn() {
        #expect(failure(.FinishSignUp) == "Couldn't finish signing up. Sign in with your new handle")
    }
}
