package io.github.solcott.activitytracker.app.club

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.slack.circuit.codegen.annotations.CircuitInject
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.ui.ActivityListCard
import io.github.solcott.activitytracker.app.ui.ActivityMap
import io.github.solcott.activitytracker.app.ui.CirclesMap
import io.github.solcott.activitytracker.app.ui.ClubAvatar
import io.github.solcott.activitytracker.app.ui.ErrorText
import io.github.solcott.activitytracker.app.ui.ListScreen
import io.github.solcott.activitytracker.app.ui.LocalClock
import io.github.solcott.activitytracker.app.ui.LocalTimeZone
import io.github.solcott.activitytracker.app.ui.LocalUnitSystem
import io.github.solcott.activitytracker.app.ui.MarkBadge
import io.github.solcott.activitytracker.app.ui.PersonRow
import io.github.solcott.activitytracker.app.ui.RefreshStatus
import io.github.solcott.activitytracker.app.ui.SignInAgainNoticeUi
import io.github.solcott.activitytracker.app.ui.StatusBadges
import io.github.solcott.activitytracker.app.ui.adaptive.AppBottomSheet
import io.github.solcott.activitytracker.app.ui.adaptive.AppCard
import io.github.solcott.activitytracker.app.ui.adaptive.AppConfirmDialog
import io.github.solcott.activitytracker.app.ui.adaptive.AppIcon
import io.github.solcott.activitytracker.app.ui.adaptive.AppItemRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuChip
import io.github.solcott.activitytracker.app.ui.adaptive.AppMenuItem
import io.github.solcott.activitytracker.app.ui.adaptive.AppMoreMenu
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeader
import io.github.solcott.activitytracker.app.ui.adaptive.AppSectionHeaderGap
import io.github.solcott.activitytracker.app.ui.adaptive.AppSegmentedControl
import io.github.solcott.activitytracker.app.ui.adaptive.AppStat
import io.github.solcott.activitytracker.app.ui.adaptive.AppSwitchRow
import io.github.solcott.activitytracker.app.ui.adaptive.AppTextButton
import io.github.solcott.activitytracker.app.ui.adaptive.HighlightPlacement
import io.github.solcott.activitytracker.app.ui.adaptive.PlatformIcon
import io.github.solcott.activitytracker.app.ui.adaptive.readableWidth
import io.github.solcott.activitytracker.app.ui.adaptive.rememberAppSheetState
import io.github.solcott.activitytracker.app.ui.pagedFooter
import io.github.solcott.activitytracker.app.ui.pagedRefreshStatus
import io.github.solcott.activitytracker.app.ui.rememberFileHandOff
import io.github.solcott.activitytracker.app.ui.string
import io.github.solcott.activitytracker.composeApp.resources.Res
import io.github.solcott.activitytracker.composeApp.resources.action_edit
import io.github.solcott.activitytracker.composeApp.resources.allDrawableResources
import io.github.solcott.activitytracker.composeApp.resources.club_event_cancel
import io.github.solcott.activitytracker.composeApp.resources.club_event_choose_group
import io.github.solcott.activitytracker.composeApp.resources.club_event_delete
import io.github.solcott.activitytracker.composeApp.resources.club_event_directions
import io.github.solcott.activitytracker.composeApp.resources.club_event_keep
import io.github.solcott.activitytracker.composeApp.resources.club_event_menu
import io.github.solcott.activitytracker.composeApp.resources.club_event_pace_groups
import io.github.solcott.activitytracker.composeApp.resources.club_event_who_went
import io.github.solcott.activitytracker.composeApp.resources.club_event_who_went_note
import io.github.solcott.activitytracker.composeApp.resources.club_event_whos_coming
import io.github.solcott.activitytracker.data.clubs.RsvpAnswer
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.app.ClubEventView
import io.github.solcott.activitytracker.lexicon.app.cancelled
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A club event's page (clubs/club-events, design "Event page"): the meeting point's map beside the club's cover, the title block (name,
 * date line with the viewer's own time, the place opening directions, the kind and badges), a race's Course, pace groups, the description,
 * a race's Results, the route, Who's coming for members or Who went after it, and Add to calendar; the RSVP bar pinned at the bottom for
 * members while it's upcoming. The ⋯ menu holds Edit, Cancel event and Delete for organisers.
 */
@CircuitInject(ClubEventScreen::class, SessionScope::class)
@Composable
fun ClubEventUi(state: ClubEventState, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()
    val retry = { state.eventSink(ClubEventEvent.Retry) }
    ListScreen(
        // The event's name heads its title block, so the bar names nothing over it.
        title = "",
        onBack = { state.eventSink(ClubEventEvent.Back) },
        content = state.content,
        errorKind = UiError.Kind.LoadClubEvent,
        onRetry = retry,
        modifier = modifier,
        listState = listState,
        verticalPadding = 12.dp,
        notFound = if (state.notFound) state.unavailable.string() else null,
        actions = { EventMenu(state) },
        bottomBar = { RsvpBar(state) },
        canLoadMore = state.showsWhoWent && state.activities.canLoadMore,
        onLoadMore = { state.eventSink(ClubEventEvent.LoadMoreActivities) },
    ) { page ->
        item(key = "refresh") { RefreshStatus(state.content, UiError.Kind.LoadClubEvent, retry) }
        eventPage(state, page)
    }
    state.choosingGroupFor?.let { GroupSheet(state) }
    state.confirm?.let { confirm ->
        AppConfirmDialog(
            title = state.confirmTitle(confirm).string(),
            message = state.confirmBody(confirm).string(),
            confirmLabel =
                stringResource(if (confirm == ClubEventConfirm.Cancel) Res.string.club_event_cancel else Res.string.club_event_delete),
            destructive = true,
            onConfirm = { state.eventSink(ClubEventEvent.Confirmed(true)) },
            onDismiss = { state.eventSink(ClubEventEvent.Confirmed(false)) },
            cancelLabel = stringResource(Res.string.club_event_keep),
        )
    }
}

@Suppress("LongMethod") // The page's sections, in reading order.
private fun LazyListScope.eventPage(state: ClubEventState, page: ClubEventPage) {
    val event = page.event
    val pad = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
    item(key = "header") { Header(state, page, pad) }
    item(key = "title") { TitleBlock(state, event, pad) }
    if (state.needsClubSignIn) {
        item(key = "club-sign-in") {
            ClubSignInNote(state.acting, onSignIn = { state.eventSink(ClubEventEvent.SignInAsClub) }, pad)
        }
    }
    state.error?.let { error -> item(key = "error") { ErrorText(error, pad) } }
    raceCourse(state, pad)
    if (event.paceGroups.isNotEmpty()) item(key = "groups") { PaceGroupsCard(state, pad) }
    state.about?.let { about ->
        item(key = "about") {
            AppCard(pad) { Text(about, Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium) }
        }
    }
    raceResults(state, pad)
    if (state.routeLine != null && state.meetingCircle != null) {
        item(key = "route") {
            Column(pad) {
                AppSectionHeader(ClubEventTexts.routeTitle(event).string(), gap = AppSectionHeaderGap)
                AppCard { ActivityMap(state.routeLine.orEmpty(), height = ROUTE_HEIGHT) }
            }
        }
    }
    val sections = state.attendeeSections
    if (sections.isNotEmpty() && !state.past) {
        item(key = "coming-head") { ClubListHeading(stringResource(Res.string.club_event_whos_coming)) }
        sections.forEachIndexed { index, section ->
            item(key = "coming-$index") {
                Column(pad, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    section.title?.let {
                        Text(it.string(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    AppCard {
                        Column {
                            section.people.forEach { person ->
                                PersonRow(
                                    person.actor,
                                    onClick = { state.eventSink(ClubEventEvent.OpenMember(person.actor.did.value)) },
                                    badge = state.attendeeBadge(person),
                                )
                            }
                        }
                    }
                }
            }
        }
        state.allAttendees
            ?.takeIf { !state.showingAll }
            ?.let { all ->
                item(key = "coming-all") {
                    Box(pad) { AppTextButton({ state.eventSink(ClubEventEvent.ShowAll) }) { Text(all.string()) } }
                }
            }
    }
    if (state.showsWhoWent) {
        item(key = "went-head") { ClubListHeading(stringResource(Res.string.club_event_who_went)) }
        val retryActivities = { state.eventSink(ClubEventEvent.RetryActivities) }
        pagedRefreshStatus(state.activities, UiError.Kind.LoadEventActivities, retryActivities)
        items(state.activities.items, key = { it.uri.value }) { activity ->
            ActivityListCard(
                activity,
                state.viewerDid,
                authorClickable = true,
                state.revealed,
                onEvent = { state.eventSink(ClubEventEvent.Activity(it)) },
                modifier = pad,
            )
        }
        pagedFooter(state.activities, UiError.Kind.LoadEventActivities, onRetry = retryActivities) {}
        item(key = "went-note") {
            Text(
                stringResource(Res.string.club_event_who_went_note),
                pad,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    item(key = "calendar") { AddToCalendar(state, pad) }
}

/** The meeting point's map as the large tile beside the club's cover; the cover alone, or nothing, without one. */
@Composable
private fun Header(state: ClubEventState, page: ClubEventPage, modifier: Modifier = Modifier) {
    val circle = state.meetingCircle
    val bounds = state.meetingBounds
    val cover = page.cover
    // A race's map draws its course in order, with its start and finish, in the meeting point's place.
    val course = state.courseLine
    val route = state.routeLine
    if (listOfNotNull(circle, cover, route, course).isEmpty()) return
    Row(modifier.fillMaxWidth().height(HEADER_HEIGHT), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val tile = Modifier.fillMaxHeight().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceVariant)
        when {
            course != null ->
                Box(Modifier.weight(if (cover != null) MAP_SHARE else 1f).then(tile)) {
                    ActivityMap(course.polyline, height = HEADER_HEIGHT, gaps = course.gaps)
                }
            circle != null && bounds != null ->
                Box(Modifier.weight(if (cover != null) MAP_SHARE else 1f).then(tile)) {
                    CirclesMap(
                        persistentListOf(circle),
                        bounds,
                        page.event.meetingPoint?.name ?: circle.label.string(),
                        height = HEADER_HEIGHT,
                    )
                }
            route != null ->
                Box(Modifier.weight(if (cover != null) MAP_SHARE else 1f).then(tile)) { ActivityMap(route, height = HEADER_HEIGHT) }
        }
        cover?.let {
            AsyncImage(it, contentDescription = null, modifier = Modifier.weight(1f).then(tile), contentScale = ContentScale.Crop)
        }
    }
}

/**
 * The name, the date line with the viewer's own time, the kind with its sport's icon, the badges, the place (opening directions) and the
 * club.
 */
@Composable
private fun TitleBlock(state: ClubEventState, event: ClubEventView, modifier: Modifier = Modifier) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val uris = LocalUriHandler.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            event.name,
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.SemiBold,
            color = if (event.cancelled) muted else MaterialTheme.colorScheme.onSurface,
        )
        state.raceBand?.let { RaceBandUi(it) }
        state.dateLine?.let { Text(it.string(), style = MaterialTheme.typography.titleMedium) }
        ClubEventTexts.ownTime(event, LocalTimeZone.current)?.let {
            Text(it.string(), style = MaterialTheme.typography.bodyMedium, color = muted)
        }
        state.kindLine?.let { kind ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                state.sportIcon
                    ?.let { Res.allDrawableResources[it] }
                    ?.let { Icon(painterResource(it), null, Modifier.size(20.dp), tint = muted) }
                Text(kind.string(), style = MaterialTheme.typography.bodyMedium, color = muted)
            }
        }
        state.raceMark?.let { MarkBadge(it.string()) }
        StatusBadges(state.badges.toImmutableList())
        val point = event.meetingPoint
        val url = state.directionsUrl
        if (point != null && url != null) {
            val label = stringResource(Res.string.club_event_directions)
            AppItemRow(
                title = { Text(point.name ?: ClubEventTexts.meetHere.string(), style = MaterialTheme.typography.bodyLarge) },
                onClick = { uris.openUri(url) },
                placement = HighlightPlacement.Bleed,
                leading = { PlatformIcon(AppIcon.Place, label, size = 20.dp, tint = muted) },
            )
        }
        AppItemRow(
            title = { Text(state.page?.club?.displayName.orEmpty(), style = MaterialTheme.typography.bodyMedium) },
            onClick = { state.eventSink(ClubEventEvent.OpenClub) },
            placement = HighlightPlacement.Bleed,
            leading = { state.page?.club?.let { ClubAvatar(it, 24.dp) } },
        )
    }
}

/** A row per pace group: its name, its pace and its Going count; the viewer's own group tinted. */
@Composable
private fun PaceGroupsCard(state: ClubEventState, modifier: Modifier = Modifier) {
    val units = LocalUnitSystem.current
    // The heading owns its gap above the card (DESIGN.md "Section headings").
    Column(modifier) {
        AppSectionHeader(stringResource(Res.string.club_event_pace_groups), gap = AppSectionHeaderGap)
        AppCard {
            Column {
                state.paceGroups.forEach { group ->
                    val own = state.isOwnGroup(group)
                    AppItemRow(
                        title = {
                            Text(
                                group.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (own) FontWeight.SemiBold else null,
                            )
                        },
                        // The tint spans the card; the row keeps a card row's 16dp by 12dp inside it (DESIGN.md "Card rows").
                        modifier =
                            (if (own) Modifier.background(MaterialTheme.colorScheme.secondaryContainer) else Modifier).padding(
                                horizontal = 16.dp,
                                vertical = 12.dp,
                            ),
                        placement = null,
                        trailing = {
                            AppStat(
                                ClubEventTexts.goingCount(group).string(),
                                ClubEventTexts.going.string(),
                                horizontalAlignment = Alignment.End,
                            )
                        },
                    ) {
                        state.pace(group, units)?.let {
                            Text(
                                it.string(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddToCalendar(state: ClubEventState, modifier: Modifier = Modifier) {
    val handOff = rememberFileHandOff()
    val clock = LocalClock.current
    Box(modifier) {
        AppTextButton({ state.calendarFile(clock.now())?.let(handOff) }) {
            PlatformIcon(AppIcon.Calendar, null, size = 18.dp)
            Text(state.addToCalendar.string(), Modifier.padding(start = 8.dp))
        }
    }
}

/** The ⋯ menu: Edit, Cancel event and Delete, for organisers. */
@Composable
private fun EventMenu(state: ClubEventState) {
    if (!state.offersEdit) return
    val send = state.eventSink
    val edit = stringResource(Res.string.action_edit)
    val cancel = stringResource(Res.string.club_event_cancel)
    val delete = stringResource(Res.string.club_event_delete)
    val items =
        listOfNotNull(
                AppMenuItem(edit) { send(ClubEventEvent.Edit) },
                AppMenuItem(cancel) { send(ClubEventEvent.Ask(ClubEventConfirm.Cancel)) }.takeIf { state.offersCancel },
                AppMenuItem(delete, destructive = true) { send(ClubEventEvent.Ask(ClubEventConfirm.Delete)) },
            )
            .toImmutableList()
    AppMoreMenu(stringResource(Res.string.club_event_menu), items, enabled = !state.acting)
}

/**
 * The RSVP bar, for members while the event is upcoming: the sign-in note when the session can't answer, the waitlist line, Going, Maybe
 * and Can't go (48dp segments), and the pace group chip; on a cancelled event, its muted line instead.
 */
@Composable
private fun RsvpBar(state: ClubEventState) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    state.cancelledLine?.let {
        Text(
            it.string(),
            Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer).navigationBarsPadding().padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = muted,
        )
        return
    }
    if (!state.showsBar && !state.showsRaceSwitch) return
    // The bar's ground spans the window; its controls keep to the page's readable column, as the cards above do.
    Column(
        Modifier.fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .navigationBarsPadding()
            .readableWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (state.showsBar) RsvpAnswers(state)
        if (state.showsRaceSwitch) RaceSwitch(state)
    }
}

/**
 * "Show me on this race's results" under the bar's answer (segments/race-boards, design 3B): the viewer's choice, off by default for
 * everyone; the sign-in note in its place when the session's scope can't make it.
 */
@Composable
private fun RaceSwitch(state: ClubEventState) {
    state.raceSignInNotice?.let { SignInAgainNoticeUi(it, onSignInAgain = { state.eventSink(ClubEventEvent.SignInAgain) }) }
    AppSwitchRow(
        RaceTexts.showMe.string(),
        state.raceShown,
        { state.eventSink(ClubEventEvent.ShowOnResults(it)) },
        enabled = state.canSwitchRace,
        placement = HighlightPlacement.Bleed,
    )
}

/** The bar's answers: the sign-in note when the session can't answer, the waitlist line, the three answers and the pace group chip. */
@Composable
private fun RsvpAnswers(state: ClubEventState) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.signInNotice?.let { SignInAgainNoticeUi(it, onSignInAgain = { state.eventSink(ClubEventEvent.SignInAgain) }) }
        state.barLine?.let { Text(it.string(), style = MaterialTheme.typography.bodySmall, color = muted) }
        AppSegmentedControl(
            labels = state.answerLabels.map { it.string() }.toImmutableList(),
            selected = state.shownAnswer?.let { RsvpAnswer.entries.indexOf(it) } ?: -1,
            onSelect = { state.eventSink(ClubEventEvent.Answer(RsvpAnswer.entries[it])) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
            enabled = state.canAnswer,
        )
        state.groupChip?.let { chip ->
            val groups = state.paceGroups
            AppMenuChip(
                label = chip.string(),
                // Never filled: the answer is the bar's one strong mark, the group a quiet choice beside it.
                selected = false,
                items =
                    groups
                        .map { group ->
                            AppMenuItem(group.name, checked = group.id == state.paceGroup) {
                                state.eventSink(ClubEventEvent.GroupChosen(group.id))
                            }
                        }
                        .toImmutableList(),
            )
        }
    }
}

/** Which pace group, asked before Going or Maybe on an event with groups. */
@Composable
private fun GroupSheet(state: ClubEventState) {
    val units = LocalUnitSystem.current
    AppBottomSheet(onDismiss = { state.eventSink(ClubEventEvent.GroupChosen(null)) }, sheetState = rememberAppSheetState()) {
        Text(
            stringResource(Res.string.club_event_choose_group),
            Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp),
            style = MaterialTheme.typography.titleLarge,
        )
        Column(Modifier.padding(bottom = 24.dp)) {
            state.paceGroups.forEach { group ->
                AppItemRow(
                    title = { Text(group.name, style = MaterialTheme.typography.bodyLarge) },
                    onClick = { state.eventSink(ClubEventEvent.GroupChosen(group.id)) },
                    placement = HighlightPlacement.Gutter,
                ) {
                    state.pace(group, units)?.let {
                        Text(it.string(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

private val HEADER_HEIGHT = 200.dp
private val ROUTE_HEIGHT = 200.dp
private const val MAP_SHARE = 2f
