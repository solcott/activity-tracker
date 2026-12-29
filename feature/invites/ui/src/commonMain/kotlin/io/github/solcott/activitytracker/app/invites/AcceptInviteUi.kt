package io.github.solcott.activitytracker.app.invites

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.app.ui.ActivityForm
import io.github.solcott.activitytracker.app.ui.ContentStateLayout
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.PublishBar
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.RoutePreview
import io.github.solcott.activitytracker.app.ui.adaptive.AppBanner
import io.github.solcott.activitytracker.app.ui.adaptive.AppBannerTone
import io.github.solcott.activitytracker.app.ui.adaptive.AppGroup
import io.github.solcott.activitytracker.app.ui.adaptive.AppScaffold
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppTopBar
import io.github.solcott.activitytracker.app.ui.adaptive.ReadableScrollColumn
import io.github.solcott.activitytracker.app.ui.adaptive.StripMotion
import io.github.solcott.activitytracker.app.ui.adaptive.flushStart
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppTopBarScrollBehavior
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_sign_in_again
import io.github.solcott.activitytracker.data.di.SessionScope
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

@CircuitInject(AcceptInviteScreen::class, SessionScope::class)
@Composable
fun AcceptInviteUi(state: AcceptInviteState, modifier: Modifier = Modifier) {
    val scrollBehavior = rememberAppTopBarScrollBehavior()
    AppScaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            AppTopBar(
                title = AcceptInviteTexts.title.string(),
                onBack = { state.eventSink(AcceptInviteEvent.Back) },
                scrollBehavior = scrollBehavior,
            )
        },
        // Join in the publish bar (DESIGN.md "Save bar"): "Adds your copy" over the activity and who will see the copy.
        bottomBar = {
            if (state.invite != null) PublishBar(state, onPublish = { state.eventSink(AcceptInviteEvent.Accept) })
        },
    ) { padding ->
        val retry = { state.eventSink(AcceptInviteEvent.Retry) }
        ContentStateLayout(state.content, UiError.Kind.LoadActivityInvite, retry, contentPadding = padding) { invite ->
            val busy = state.busy
            ReadableScrollColumn(padding, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                RefreshStatus(state.content, UiError.Kind.LoadActivityInvite, retry)
                if (invite == null) {
                    Text(AcceptInviteTexts.gone.string())
                    return@ReadableScrollColumn
                }
                // Who added the athlete, as their person row (graph/people-lists), with Decline beside it: the decline is about the invite.
                AppGroup(top = 0.dp, inset = 0.dp) {
                    PersonRow(
                        invite.inviter,
                        onClick = null,
                        badge = state.inviterBadge,
                        activity = AcceptInviteTexts.addedYou,
                        trailing =
                            if (state.canDecline) {
                                {
                                    AppTextButton(onClick = { state.eventSink(AcceptInviteEvent.Decline) }, enabled = !busy) {
                                        Text(AcceptInviteTexts.decline.string())
                                    }
                                }
                            } else {
                                null
                            },
                    )
                }
                Explanation(AcceptInviteTexts.introLine, AcceptInviteTexts.introMore)
                // The overlap is a decision, so it stays a visible notice rather than folding under More.
                if (state.overlaps) {
                    AppBanner(AppBannerTone.Info) { Text(AcceptInviteTexts.overlap.string()) }
                }
                // The shared activity form, narrowed to what a copy holds: the map and figures, Title and Who sees it.
                ActivityForm(
                    title = state.title,
                    titlePlaceholder = null,
                    details = null,
                    sport = null,
                    figures = state.figures(LocalUnitSystem.current).toImmutableList(),
                    map =
                        invite.record.polyline?.let { line ->
                            { RoutePreview(line, Modifier.fillMaxWidth(), gaps = invite.record.polylineGaps?.toImmutableList()) }
                        },
                    visibility = state.visibility,
                    enabled = !busy,
                )
                state.error?.let { error ->
                    ErrorText(error)
                    if (state.offersSignInAgain) {
                        AppSecondaryButton(onClick = { state.eventSink(AcceptInviteEvent.SignInAgain) }) {
                            Text(stringResource(Res.string.action_sign_in_again))
                        }
                    }
                }
            }
        }
    }
}

/**
 * A one-line explanation with More (DESIGN.md, Explanations): [line] is its own sentence, and More opens [more], which adds to it, in
 * place.
 */
@Composable
private fun Explanation(line: AppText, more: AppText) {
    var open by rememberSaveable { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(line.string(), style = MaterialTheme.typography.bodyMedium)
        AnimatedVisibility(visible = open, enter = StripMotion.enter, exit = StripMotion.exit) {
            Text(more.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AppTextButton(onClick = { open = !open }, Modifier.flushStart()) { Text(AcceptInviteTexts.more(open).string()) }
    }
}
