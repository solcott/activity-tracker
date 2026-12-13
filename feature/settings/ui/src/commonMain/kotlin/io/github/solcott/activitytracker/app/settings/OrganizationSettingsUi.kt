package io.github.solcott.activitytracker.app.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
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
import io.github.solcott.activitytracker.app.text.BrandNotice
import io.github.solcott.activitytracker.app.text.ExplanationText
import io.github.solcott.activitytracker.app.text.VouchTexts
import io.github.solcott.activitytracker.app.ui.ChangesSaveBar
import io.github.solcott.activitytracker.app.ui.DiscardChangesDialog
import io.github.solcott.activitytracker.app.ui.EditFormScaffold
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppAlertDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppDialogAction
import io.github.solcott.activitytracker.app.ui.adaptive.AppListRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionFooter
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppStripDivider
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextField
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_cancel
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * Settings → Organization (clubs/organization-accounts): what an organization is, then Make this account an organization or its card of
 * kind and club strips, any club notices under it, About and Contact with the note that they're public, and Stop being an organization in a
 * card of its own at the end. Save is in [ChangesSaveBar] naming what changed (DESIGN.md "Save bar"); Back asks before dropping changes.
 */
@CircuitInject(OrganizationSettingsScreen::class, SessionScope::class)
@Composable
fun OrganizationSettingsUi(state: OrganizationSettingsState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(OrganizationSettingsEvent.Retry) }
    val texts = OrganizationSettingsTexts
    EditFormScaffold(
        title = texts.title.string(),
        onBack = { state.eventSink(OrganizationSettingsEvent.Back) },
        content = state.content,
        loadError = UiError.Kind.LoadOrganization,
        onRetry = retry,
        showsSaveBar = state.showsSaveBar,
        saveBar = { inPane -> ChangesSaveBar(state, onSave = { state.eventSink(OrganizationSettingsEvent.Save) }, inPane = inPane) },
        modifier = modifier,
        sidePane = false,
    ) {
        RefreshStatus(state.content, UiError.Kind.LoadOrganization, onRetry = retry)
        // The reserved name notice takes the intro's place (DESIGN.md "Notices"), so the form never moves.
        if (state.content.data.noticeTitle != null) {
            ReservedNameNotice(state)
        } else {
            Text(state.intro.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        state.error?.let { ErrorText(it) }
        if (!state.declared) {
            AppButton({ state.eventSink(OrganizationSettingsEvent.Declare) }) { Text(texts.declare.string()) }
        } else {
            OrganizationForm(state)
        }
    }
    DiscardChangesDialog(state)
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

/** "Your name is reserved" (identity/reserved-names): the account's name will show as its handle, with Edit profile to change it. */
@Composable
private fun ReservedNameNotice(state: OrganizationSettingsState) {
    val load = state.content.data
    val title = load.noticeTitle ?: return
    val body = load.noticeBody ?: return
    AppNotice(
        title.string(),
        body.string(),
        action = {
            AppSecondaryButton({ state.eventSink(OrganizationSettingsEvent.EditProfile) }) { Text(load.noticeAction.string()) }
        },
    )
}

/** A brand's review notice (clubs/organization-accounts): where its review stands and what comes next, over the form it is about. */
@Composable
private fun BrandReviewNotice(notice: BrandNotice) {
    AppBanner(AppBannerTone.Info) {
        Text(notice.title.string(), style = MaterialTheme.typography.titleSmall)
        Text(notice.body.string(), style = MaterialTheme.typography.bodySmall)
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

/**
 * The kind and club strips, then the notices of clubs whose profiles didn't follow (beside the Club strip they're about), About and Contact
 * with the public note, and Stop being an organization in its own card while one is stored.
 */
@Composable
private fun OrganizationForm(state: OrganizationSettingsState) {
    val texts = OrganizationSettingsTexts
    var open by rememberSaveable { mutableStateOf<String?>(null) }
    fun toggle(strip: String) {
        open = if (open == strip) null else strip
    }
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
        // A brand names no club and applies for nothing (clubs/organization-accounts): no club strip or link note.
        if (state.showsClub) {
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
    }
    state.brandNotice?.let { BrandReviewNotice(it) }
    state.clubNotices.forEach { notice -> ClubNotice(notice, busy = state.signingInAsClub, onEvent = state.eventSink) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppTextField(state.about, Modifier.fillMaxWidth(), label = texts.about.string(), enabled = !state.saving)
        AppTextField(state.contact, Modifier.fillMaxWidth(), label = texts.contact.string(), enabled = !state.saving)
        AppSectionFooter(texts.publicNote.string())
    }
    // The organizations this one verifies (clubs/delegated-verification), offered only while a trust lets it vouch.
    if (state.offersVerifiedOrganizations) {
        AppStripCard {
            AppListRow(
                VouchTexts.title.string(),
                summary = state.verifiedOrganizationsLine?.string(),
                onClick = { state.eventSink(OrganizationSettingsEvent.OpenVerifiedOrganizations) },
                placement = HighlightPlacement.Fill,
            )
        }
    }
    if (state.stored) {
        AppStripCard {
            AppListRow(
                texts.undeclare.string(),
                summary = texts.undeclareLine.string(),
                onClick = { state.eventSink(OrganizationSettingsEvent.Undeclare) },
                enabled = !state.saving,
                placement = HighlightPlacement.Fill,
                destructive = true,
            )
        }
    }
}
