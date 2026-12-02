package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.Avatar
import io.github.solcott.activitytracker.app.ui.ClubHeaderMosaic
import io.github.solcott.activitytracker.app.ui.ListNote
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.club_about
import io.github.solcott.activitytracker.composeApp.resources.club_rules
import io.github.solcott.activitytracker.composeApp.resources.club_title
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubView
import org.jetbrains.compose.resources.stringResource

/**
 * A club's page (clubs/club-page): who it is, how to join, then About and Rules, as cards 12dp apart (design D9). Laid out as the page's
 * Overview, so later tabs go above it without moving it.
 */
@CircuitInject(ClubScreen::class, SessionScope::class)
@Composable
fun ClubUi(state: ClubState, modifier: Modifier = Modifier) {
    val retry = { state.eventSink(ClubEvent.Retry) }
    ListScreen(
        title = state.view?.basic?.displayName ?: stringResource(Res.string.club_title),
        onBack = { state.eventSink(ClubEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadClub,
        onRetry = retry,
        modifier = modifier,
    ) { club ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClub, retry, Modifier.padding(horizontal = 16.dp)) }
        item(key = "header") { Header(club, state.mosaic) }
        state.accessNote?.let { note -> item(key = "access") { ListNote(note.string()) } }
        club.description
            ?.takeIf { it.isNotBlank() }
            ?.let { about ->
                item(key = "about") {
                    Section(stringResource(Res.string.club_about)) { Text(about, style = MaterialTheme.typography.bodyMedium) }
                }
            }
        if (state.rules.isNotEmpty()) {
            item(key = "rules") {
                Section(stringResource(Res.string.club_rules)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        state.rules.forEachIndexed { index, rule ->
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${index + 1}. ${rule.title}", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    rule.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * The club's header: its cover and home-area mosaic with the avatar over its lower edge, then the name, sports and place, member count, how
 * to join and, for a non-public club, its visibility. Without a mosaic the avatar sits beside the name in a plain card.
 */
@Composable
private fun Header(club: ClubView, mosaic: ClubMosaic?) {
    val basic = club.basic
    Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
        if (mosaic != null) {
            Box {
                ClubHeaderMosaic(mosaic, Modifier.padding(bottom = AVATAR_OVERLAP))
                Avatar(
                    basic.avatar,
                    basic.displayName,
                    AVATAR_SIZE,
                    Modifier.align(Alignment.BottomStart)
                        .padding(start = 16.dp)
                        .border(3.dp, MaterialTheme.colorScheme.surface, CircleShape),
                )
            }
        }
        AppCard(Modifier.padding(top = if (mosaic != null) 8.dp else 0.dp)) {
            Row(
                Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (mosaic == null) Avatar(basic.avatar, basic.displayName, AVATAR_SIZE)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(basic.displayName, style = MaterialTheme.typography.headlineSmall)
                    ClubTexts.summary(basic)?.let {
                        Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(ClubTexts.members(basic).string(), style = MaterialTheme.typography.bodyMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        ClubTexts.role(basic)?.let { MarkBadge(it.string()) }
                        MarkBadge(ClubTexts.joinPolicy(basic).string())
                        ClubTexts.visibility(basic)?.let { MarkBadge(it.string()) }
                    }
                }
            }
        }
    }
}

private val AVATAR_SIZE = 64.dp
private val AVATAR_OVERLAP = 32.dp

/** A titled card: the heading 8dp above it, as DESIGN.md's card pages lay groups out. */
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        AppSectionHeader(title)
        AppCard { Column(Modifier.padding(16.dp)) { content() } }
    }
}
