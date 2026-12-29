package io.github.solcott.activitytracker.app.uploads

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.flushEnd
import io.github.solcott.activitytracker.app.ui.adaptive.highlight
import io.github.solcott.activitytracker.app.ui.adaptive.highlightInset
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_sign_in_again
import io.github.solcott.activitytracker.composeApp.resources.uploads_cancel
import io.github.solcott.activitytracker.composeApp.resources.uploads_send_again
import io.github.solcott.activitytracker.data.activity.RejectedChange
import io.github.solcott.activitytracker.data.activity.UploadItem
import io.github.solcott.activitytracker.data.activity.UploadState
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun ItemRow(item: UploadItem, first: Boolean, state: UploadsState) {
    val name = itemName(item)
    val rkey = item.uri?.rkey
    val busy = rkey != null && state.isBusy(rkey)
    val uri = item.uri
    val opens = state.opens(item)
    Column {
        if (!first) AppStripDivider()
        Row(
            Modifier.fillMaxWidth()
                .highlight(placement = HighlightPlacement.Bleed)
                .then(
                    if (opens && uri != null) {
                        Modifier.clickable(role = Role.Button) { state.eventSink(UploadsEvent.OpenActivity(uri.value)) }
                    } else {
                        Modifier
                    },
                )
                .highlightInset(clickable = opens && uri != null),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(name.string(), style = MaterialTheme.typography.bodyLarge)
                Detail(UploadsTexts.state(item).string(), error = item.state == UploadState.Refused)
            }
            if (rkey != null && state.offersSendAgain(item)) {
                SendAgainButton(name, busy) { state.eventSink(UploadsEvent.SendAgain(rkey)) }
            }
            if (state.offersSignInAgain(item)) SignInAgainButton(name) { state.eventSink(UploadsEvent.SignInAgain) }
            if (rkey != null && state.offersCancel(item)) CancelButton(name, busy) { state.eventSink(UploadsEvent.Cancel(rkey)) }
        }
    }
}

@Composable
internal fun RefusedChangeRow(change: RejectedChange, first: Boolean, state: UploadsState) {
    val name = changeName(change)
    val busy = state.isBusy(change.holdKey)
    Column {
        if (!first) AppStripDivider()
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(name.string(), style = MaterialTheme.typography.bodyLarge)
                Detail(UploadsTexts.changeState(change).string(), error = true)
            }
            if (change.needsSignIn) {
                // Held until a new session sends it: nothing to retry or discard here (auth/permission-sets).
                SignInAgainButton(name) { state.eventSink(UploadsEvent.SignInAgain) }
            } else {
                SendAgainButton(name, busy) { state.eventSink(UploadsEvent.SendAgain(change.holdKey)) }
                CancelButton(name, busy) { state.eventSink(UploadsEvent.Cancel(change.holdKey)) }
            }
        }
    }
}

@Composable
private fun SendAgainButton(name: AppText, busy: Boolean, onClick: () -> Unit) {
    val description = UploadsTexts.sendAgain(name).string()
    AppTextButton(onClick = onClick, Modifier.flushEnd().semantics { contentDescription = description }, enabled = !busy) {
        Text(stringResource(Res.string.uploads_send_again))
    }
}

@Composable
private fun SignInAgainButton(name: AppText, onClick: () -> Unit) {
    val description = UploadsTexts.signInAgain(name).string()
    AppTextButton(onClick = onClick, Modifier.flushEnd().semantics { contentDescription = description }) {
        Text(stringResource(Res.string.action_sign_in_again))
    }
}

@Composable
private fun CancelButton(name: AppText, busy: Boolean, onClick: () -> Unit) {
    val description = UploadsTexts.cancel(name).string()
    AppTextButton(onClick = onClick, Modifier.flushEnd().semantics { contentDescription = description }, enabled = !busy) {
        Text(stringResource(Res.string.uploads_cancel))
    }
}

@Composable
internal fun Note(text: String) {
    Text(
        text,
        Modifier.padding(vertical = 2.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun Detail(text: String, error: Boolean = false) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
