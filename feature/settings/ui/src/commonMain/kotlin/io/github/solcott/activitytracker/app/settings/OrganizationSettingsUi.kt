package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppDestructiveButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * Settings → Organization (clubs/organization-accounts): what an organization is, then Make this account an organization or its card of
 * kind and club strips with About and Contact, the note that it's public, Save, and Stop being an organization.
 */
@CircuitInject(OrganizationSettingsScreen::class, SessionScope::class)
@Composable
fun OrganizationSettingsUi(state: OrganizationSettingsState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(OrganizationSettingsEvent.Retry) }
    val texts = OrganizationSettingsTexts
    ListScreen(
        title = texts.title.string(),
        onBack = { state.eventSink(OrganizationSettingsEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadOrganization,
        onRetry = retry,
        modifier = modifier,
    ) { _ ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadOrganization, onRetry = retry) }
        item(key = "intro") {
            Text(
                texts.intro.string(),
                Modifier.padding(bottom = 12.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        errorItem(state.error)
        state.clubNotices.forEach { notice ->
            item(key = "club-${notice.club}") { ClubNotice(notice, busy = state.signingInAsClub, onEvent = state.eventSink) }
        }
        if (!state.declared) {
            item(key = "declare") {
                AppButton({ state.eventSink(OrganizationSettingsEvent.Declare) }) { Text(texts.declare.string()) }
            }
        } else {
            item(key = "form") { OrganizationForm(state) }
        }
    }
    if (state.confirmingUndeclare) {
        AppAlertDialog(
            texts.undeclareTitle.string(),
            texts.undeclareBody.string(),
            persistentListOf(
                AppDialogAction(texts.undeclareConfirm.string(), destructive = true) {
                    state.eventSink(OrganizationSettingsEvent.ConfirmUndeclare)
                },
            ),
            stringResource(Res.string.action_cancel),
            onDismiss = { state.eventSink(OrganizationSettingsEvent.DismissUndeclare) },
        )
    }
}

/**
 * A club whose own profile didn't follow the save: what it still says, why, and Sign in as the club or Try again when either fixes it
 * (clubs/organization-accounts).
 */
@Composable
private fun ClubNotice(notice: OrganizationClubNotice, busy: Boolean, onEvent: (OrganizationSettingsEvent) -> Unit) {
    val label = notice.action?.string()
    AppBanner(
        AppBannerTone.Info,
        Modifier.padding(bottom = 12.dp),
        action =
            label?.let {
                {
                    AppTextButton(
                        {
                            onEvent(
                                if (notice.offersSignIn) OrganizationSettingsEvent.SignInAsClub(notice.club)
                                else OrganizationSettingsEvent.RetryClub(notice.club),
                            )
                        },
                        enabled = !busy,
                    ) {
                        Text(it)
                    }
                }
            },
    ) {
        Text(notice.text.string())
        notice.help?.let { Text(it.string(), style = MaterialTheme.typography.bodySmall) }
    }
}

/** The kind and club strips, About and Contact, the public note, Save, and Stop being an organization while one is stored. */
@Composable
private fun OrganizationForm(state: OrganizationSettingsState) {
    val texts = OrganizationSettingsTexts
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    fun toggle(strip: String) {
        open = if (open == strip) null else strip
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsCard(null) {
            ChoiceStrip(
                texts.kindLabel.string(),
                texts.kind(state.kind).string(),
                texts.kindOptions,
                state.kind,
                enabled = !state.saving,
                isOpen = open == "kind",
                onToggle = { toggle("kind") },
                onSelect = { state.eventSink(OrganizationSettingsEvent.KindChanged(it)) },
            )
            AppStripDivider()
            ChoiceStrip(
                texts.clubLabel.string(),
                state.clubName.string(),
                state.clubOptions,
                state.clubKey,
                enabled = !state.saving,
                isOpen = open == "club",
                onToggle = { toggle("club") },
                onSelect = { state.eventSink(OrganizationSettingsEvent.ClubChanged(texts.clubOf(it))) },
                note = if (state.clubs.isEmpty()) texts.noClubs else state.linkNote,
                explanation = ExplanationText(texts.clubHelp),
            )
        }
        AppTextField(
            state.about,
            Modifier.fillMaxWidth(),
            label = texts.about.string(),
            enabled = !state.saving,
        )
        AppTextField(
            state.contact,
            Modifier.fillMaxWidth(),
            label = texts.contact.string(),
            enabled = !state.saving,
        )
        AppSectionFooter(texts.publicNote.string())
        AppButton({ state.eventSink(OrganizationSettingsEvent.Save) }, enabled = state.canSave) { Text(texts.save.string()) }
        if (state.stored) {
            AppDestructiveButton({ state.eventSink(OrganizationSettingsEvent.Undeclare) }, enabled = !state.saving) {
                Text(texts.undeclare.string())
            }
        }
    }
}
