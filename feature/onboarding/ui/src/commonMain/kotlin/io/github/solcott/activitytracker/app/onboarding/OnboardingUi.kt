package io.github.solcott.activitytracker.app.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.profile.LimitedTextField
import io.github.solcott.activitytracker.app.profile.ProfilePhotoButton
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.PersonFollowButton
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppNotice
import io.github.solcott.activitytracker.app.ui.adaptive.AppSaveBar
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.errorItem
import io.github.solcott.activitytracker.app.ui.pagedPeople
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_done
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_description
import io.github.solcott.activitytracker.composeApp.resources.edit_profile_display_name
import io.github.solcott.activitytracker.composeApp.resources.onboarding_continue
import io.github.solcott.activitytracker.composeApp.resources.onboarding_notice_line
import io.github.solcott.activitytracker.composeApp.resources.onboarding_notice_title
import io.github.solcott.activitytracker.composeApp.resources.onboarding_people_bar_line
import io.github.solcott.activitytracker.composeApp.resources.onboarding_people_bar_title
import io.github.solcott.activitytracker.composeApp.resources.onboarding_people_intro
import io.github.solcott.activitytracker.composeApp.resources.onboarding_people_title
import io.github.solcott.activitytracker.composeApp.resources.onboarding_profile_bar_line
import io.github.solcott.activitytracker.composeApp.resources.onboarding_profile_bar_title
import io.github.solcott.activitytracker.composeApp.resources.onboarding_skip
import io.github.solcott.activitytracker.composeApp.resources.onboarding_welcome
import io.github.solcott.activitytracker.data.di.SessionScope
import org.jetbrains.compose.resources.stringResource

/**
 * Onboarding (profile/onboarding), full screen over the feed: Welcome, the profile started from Bluesky under a notice saying so, then
 * People you know, Bluesky follows who use the app, each with its own Follow. Skip is in the bar on both pages, Continue or Done in the
 * foot bar, and the step count under the title only while there are two pages. A wide window keeps one readable column.
 */
@CircuitInject(OnboardingScreen::class, SessionScope::class)
@Composable
fun OnboardingUi(state: OnboardingState, modifier: Modifier = Modifier) {
    val people = state.step == OnboardingStep.People
    ListScreen(
        title = stringResource(if (people) Res.string.onboarding_people_title else Res.string.onboarding_welcome),
        onBack = { state.eventSink(OnboardingEvent.Skip) },
        modifier = modifier,
        subtitle = state.stepText?.string(),
        edgeToEdge = people,
        actions = {
            AppTextButton(onClick = { state.eventSink(OnboardingEvent.Skip) }) { Text(stringResource(Res.string.onboarding_skip)) }
        },
        bottomBar = {
            if (people) {
                AppSaveBar(
                    title = stringResource(Res.string.onboarding_people_bar_title),
                    line = stringResource(Res.string.onboarding_people_bar_line),
                    saveLabel = stringResource(Res.string.action_done),
                    onSave = { state.eventSink(OnboardingEvent.Done) },
                )
            } else {
                AppSaveBar(
                    title = stringResource(Res.string.onboarding_profile_bar_title),
                    line = stringResource(Res.string.onboarding_profile_bar_line),
                    saveLabel = stringResource(Res.string.onboarding_continue),
                    onSave = { state.eventSink(OnboardingEvent.Continue) },
                    enabled = state.canContinue,
                    busy = state.continuing,
                )
            }
        },
        canLoadMore = people && state.suggestions.canLoadMore,
        onLoadMore = { state.eventSink(OnboardingEvent.LoadMore) },
    ) {
        if (people) {
            errorItem(state.actionError, key = "action-error")
            item(key = "intro") {
                Text(
                    stringResource(Res.string.onboarding_people_intro),
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            pagedPeople(
                state.suggestions,
                UiError.Kind.LoadBlueskySuggestions,
                onRetry = { state.eventSink(OnboardingEvent.Retry) },
                empty = null,
            ) { account ->
                PersonRow(account, onClick = { state.eventSink(OnboardingEvent.Open(account.did)) }) {
                    PersonFollowButton(account, state.follows)
                }
            }
        } else {
            errorItem(state.actionError, key = "action-error")
            item(key = "notice") {
                AppNotice(
                    title = stringResource(Res.string.onboarding_notice_title),
                    line = stringResource(Res.string.onboarding_notice_line),
                )
            }
            item(key = "profile") { ProfileCard(state, Modifier.padding(top = 12.dp)) }
        }
    }
}

/** The photo over the name and bio, each held to edit profile's limits (a counter near them, Continue waiting past them). */
@Composable
private fun ProfileCard(state: OnboardingState, modifier: Modifier = Modifier) {
    AppCard(modifier) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ProfilePhotoButton(
                avatar = state.avatar,
                name = state.shownName,
                enabled = state.loaded && !state.continuing,
                onPick = { state.eventSink(OnboardingEvent.AvatarPicked(it)) },
                onRemove = { state.eventSink(OnboardingEvent.RemoveAvatar) },
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            LimitedTextField(
                state.displayName,
                label = stringResource(Res.string.edit_profile_display_name),
                counter = state.nameCounter,
                isError = state.nameTooLong,
                enabled = state.loaded && !state.continuing,
                singleLine = true,
            )
            LimitedTextField(
                state.description,
                label = stringResource(Res.string.edit_profile_description),
                counter = state.bioCounter,
                isError = state.bioTooLong,
                enabled = state.loaded && !state.continuing,
                singleLine = false,
            )
        }
    }
}
