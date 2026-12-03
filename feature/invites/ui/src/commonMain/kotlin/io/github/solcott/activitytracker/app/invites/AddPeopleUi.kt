package io.github.solcott.activitytracker.app.invites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ListNote
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.PeopleCard
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.SearchField
import io.github.solcott.activitytracker.app.ui.adaptive.AppExplanation
import io.github.solcott.activitytracker.app.ui.adaptive.AppSecondaryButton
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.signInAgainItem
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.add_people_add
import io.github.solcott.activitytracker.composeApp.resources.add_people_followers
import io.github.solcott.activitytracker.composeApp.resources.add_people_full
import io.github.solcott.activitytracker.composeApp.resources.add_people_no_followers
import io.github.solcott.activitytracker.composeApp.resources.add_people_notice
import io.github.solcott.activitytracker.composeApp.resources.add_people_notice_more
import io.github.solcott.activitytracker.composeApp.resources.add_people_on_activity
import io.github.solcott.activitytracker.composeApp.resources.add_people_search
import io.github.solcott.activitytracker.composeApp.resources.add_people_title
import io.github.solcott.activitytracker.composeApp.resources.search_clear
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.textfield.clearText
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

@CircuitInject(AddPeopleScreen::class, SessionScope::class)
@Composable
fun AddPeopleUi(state: AddPeopleState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(AddPeopleEvent.Retry) }
    ListScreen(
        title = stringResource(Res.string.add_people_title),
        onBack = { state.eventSink(AddPeopleEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadInvitees,
        onRetry = retry,
        modifier = modifier,
        edgeToEdge = true,
    ) { content ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadInvitees, retry, Modifier.padding(horizontal = 16.dp)) }
        item(key = "notice") {
            AppExplanation(
                stringResource(Res.string.add_people_notice),
                Modifier.padding(horizontal = 32.dp, vertical = 16.dp),
                more = stringResource(Res.string.add_people_notice_more),
            )
        }
        signInAgainItem(state.error, needsSignIn = !state.canInvite) { state.eventSink(AddPeopleEvent.SignInAgain) }
        // Person rows in cards (DESIGN.md "Person row"): an invitee's status on its line, and one outlined action per row.
        if (content.invitees.isNotEmpty()) {
            item(key = "invitees") {
                val byDid = content.invitees.associateBy { it.invitee.did }
                PeopleCard(stringResource(Res.string.add_people_on_activity), content.invitees.map { it.invitee }.toImmutableList()) {
                    profile ->
                    val invitee = byDid.getValue(profile.did)
                    PersonRow(profile, onClick = null, activity = AddPeopleTexts.status(invitee)) {
                        AppSecondaryButton(
                            onClick = { state.eventSink(AddPeopleEvent.Remove(invitee)) },
                            enabled = state.canRemove(invitee),
                        ) {
                            Text(AddPeopleTexts.remove(invitee).string())
                        }
                    }
                }
            }
        }
        item(key = "followersHeading") { Heading(stringResource(Res.string.add_people_followers)) }
        if (state.full) item(key = "full") { ListNote(stringResource(Res.string.add_people_full)) }
        if (content.followers.isEmpty()) {
            item(key = "noFollowers") { ListNote(stringResource(Res.string.add_people_no_followers)) }
        } else {
            item(key = "search") {
                SearchField(state.query, stringResource(Res.string.add_people_search), Modifier.fillMaxWidth().padding(horizontal = 16.dp))
            }
            if (state.noMatch) {
                item(key = "noMatch") {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(AddPeopleTexts.noMatch(state.searched).string(), style = MaterialTheme.typography.bodyMedium)
                        AppTextButton(onClick = { state.query.clearText() }) { Text(stringResource(Res.string.search_clear)) }
                    }
                }
            }
        }
        if (state.shownFollowers.isNotEmpty()) {
            item(key = "followers") {
                PeopleCard(null, state.shownFollowers) { follower ->
                    PersonRow(follower, onClick = null) {
                        AppSecondaryButton(
                            onClick = { state.eventSink(AddPeopleEvent.Add(follower.did)) },
                            enabled = state.canAdd(follower),
                        ) {
                            Text(stringResource(Res.string.add_people_add))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Heading(text: String) {
    // Inset like PeopleCard's own heading, so "Added" and "Your followers" line up.
    AppSectionHeader(text, Modifier.padding(horizontal = 16.dp).padding(top = 16.dp))
}
