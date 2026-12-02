package io.github.solcott.activitytracker.android.screenshots

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.PreviewParameter
import com.android.tools.screenshot.PreviewTest
import io.github.solcott.activitytracker.app.login.CreateAccountContent
import io.github.solcott.activitytracker.app.login.CreateAccountSamples
import io.github.solcott.activitytracker.app.login.CreateAccountState
import io.github.solcott.activitytracker.app.login.LoginSamples
import io.github.solcott.activitytracker.app.login.LoginState
import io.github.solcott.activitytracker.app.login.LoginUi

@PreviewTest
@PreviewScreenSizes
@PreviewScreenVariants
@Composable
private fun LoginLoaded() {
    ScreenPreview { LoginUi(LoginSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun LoginStates(@PreviewParameter(LoginStates::class) state: LoginState) {
    ScreenPreview { LoginUi(state) }
}

class LoginStates : OtherSamples<LoginState>(LoginSamples.all)

/** The Create an account page's content, drawn flat: layoutlib doesn't render a modal sheet. */
@PreviewTest
@PreviewScreenVariants
@Composable
private fun CreateAccountLoaded() {
    ScreenPreview { CreateAccountContent(CreateAccountSamples.all.loaded()) }
}

@PreviewTest
@PreviewPhoneSize
@Composable
private fun CreateAccountStates(@PreviewParameter(CreateAccountStates::class) state: CreateAccountState) {
    ScreenPreview { CreateAccountContent(state) }
}

class CreateAccountStates : OtherSamples<CreateAccountState>(CreateAccountSamples.all)
