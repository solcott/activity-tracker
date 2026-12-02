package io.github.solcott.activitytracker.app.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.data.auth.AuthCoordinator.Status
import org.jetbrains.compose.resources.stringResource

/** Create an account (auth/create-account) as a sheet over sign-in: [CreateAccountContent] in the platform's sheet. */
@Composable
fun CreateAccountSheet(state: CreateAccountState) {
    AppBottomSheet(onDismiss = { state.eventSink(CreateAccountEvent.Close) }, sheetState = rememberAppSheetState()) {
        CreateAccountContent(state)
    }
}

/**
 * The page: a title with Close, the intro, the listed hosts as one card of rows (name, what its check found, how sign-up works there, and
 * Sign up), then Another host by address. The sign-up's status sits under the intro, in view on coming back from the browser.
 */
@Composable
fun CreateAccountContent(state: CreateAccountState, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                CreateAccountTexts.title.string(),
                Modifier.weight(1f),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
            )
            AppTextButton(onClick = { state.eventSink(CreateAccountEvent.Close) }) { Text(stringResource(Res.string.action_cancel)) }
        }
        Text(CreateAccountTexts.intro.string(), style = MaterialTheme.typography.bodyMedium)
        // Where the athlete looks on coming back from the browser: waiting, the host's page opened, or why sign-up failed.
        CreateAccountTexts.status(state.status)?.let { line ->
            Text(
                line.string(),
                style = MaterialTheme.typography.bodyMedium,
                color = if (state.status is Status.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            )
        }
        if (state.hosts.isNotEmpty()) {
            AppSectionHeader(CreateAccountTexts.hostsHeading.string(), Modifier.padding(top = 8.dp), inset = 0.dp)
            AppCard {
                Column {
                    state.hosts.forEachIndexed { index, row ->
                        if (index > 0) AppStripDivider()
                        HostRowContent(row, state)
                    }
                }
            }
        }
        AppSectionHeader(CreateAccountTexts.anotherHost.string(), Modifier.padding(top = 8.dp), inset = 0.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            AppTextField(
                state = state.address,
                label = CreateAccountTexts.addressLabel.string(),
                lineLimits = TextFieldLineLimits.SingleLine,
                enabled = !state.busy,
                keyboardOptions =
                    KeyboardOptions(
                        capitalization = KeyboardCapitalization.None,
                        autoCorrectEnabled = false,
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Go,
                    ),
                onKeyboardAction = { state.eventSink(CreateAccountEvent.CheckAddress) },
                modifier = Modifier.weight(1f),
            )
            AppSecondaryButton(onClick = { state.eventSink(CreateAccountEvent.CheckAddress) }, enabled = !state.busy) {
                Text(CreateAccountTexts.check.string())
            }
        }
        if (state.addressRefused) {
            Text(
                CreateAccountTexts.addressRefused.string(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        state.typed?.let { row -> AppCard { HostRowContent(row, state) } }
    }
}

/** One host: its name, what its check found and how sign-up works there, and Sign up, offered whatever the check found. */
@Composable
private fun HostRowContent(row: HostRow, state: CreateAccountState) {
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.host.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(CreateAccountTexts.privateData(row).string(), style = MaterialTheme.typography.bodyMedium)
            CreateAccountTexts.method(row)?.let {
                Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        AppSecondaryButton(onClick = { state.eventSink(CreateAccountEvent.SignUp(row.host)) }, enabled = !state.busy) {
            Text(CreateAccountTexts.signUp.string())
        }
    }
}
