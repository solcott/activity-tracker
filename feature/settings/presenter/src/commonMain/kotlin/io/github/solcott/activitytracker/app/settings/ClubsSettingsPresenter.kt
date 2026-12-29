package io.github.solcott.activitytracker.app.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.mapContent
import io.github.solcott.activitytracker.app.rememberOptimisticSetting
import io.github.solcott.activitytracker.app.rememberReload
import io.github.solcott.activitytracker.app.rememberSingleFlight
import io.github.solcott.activitytracker.data.clubs.ClubEventRepository
import io.github.solcott.activitytracker.data.clubs.ClubFeedChoices
import io.github.solcott.activitytracker.data.clubs.ClubPrefsRepository
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.dataresult.mapData
import io.github.solcott.uistate.circuit.produceRetainedContentState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.map

private const val SAVE = "save"

@CircuitInject(ClubsSettingsScreen::class, SessionScope::class)
@Composable
fun ClubsSettingsPresenter(
    navigator: Navigator,
    clubs: ClubRepository,
    prefs: ClubPrefsRepository,
    events: ClubEventRepository,
): ClubsSettingsState {
    var error by remember { mutableStateOf<UiError?>(null) }
    val reload = rememberReload()
    val flights = rememberSingleFlight()
    // Read again on opening, as another device may have changed them; a save shows its value until it fails.
    val read =
        rememberSettingsRead({
            prefs.refresh()
            !prefs.canUse || prefs.current.value != null
        })
    val stored by prefs.current.collectAsState()
    val saveWaiting by prefs.waiting.collectAsState(false)
    val setting = rememberOptimisticSetting<ClubFeedChoices>(flights, SAVE)
    val choices = setting.shown(stored)
    val content =
        produceRetainedContentState<ImmutableList<ClubFeedChoiceRow>>(persistentListOf(), reload.key) {
            clubs.myClubsOutcome().map { outcome ->
                outcome.mapData { list ->
                    list
                        .map {
                            ClubFeedChoiceRow(
                                it.did.value,
                                it.displayName.ifBlank { it.handle.value },
                                it.avatar,
                                shown = true,
                                membersShown = it.membersShown == true,
                                club = it,
                            )
                        }
                        .toImmutableList()
                }
            }
        }

    fun save(next: ClubFeedChoices, write: suspend () -> Unit) {
        if (setting.saving) return
        error = null
        setting.save(next, UiError.Kind.SaveClubFeedChoice, { error = it }, write)
    }

    val rows =
        choices?.let { current ->
            content.mapContent { list ->
                list
                    .map {
                        it.copy(
                            shown = current.shownIn(Did(it.did)),
                            listed = Did(it.did) !in current.statsHiddenClubs,
                            toNonMembers = current.shownToNonMembers(Did(it.did)),
                        )
                    }
                    .toImmutableList()
            }
        } ?: content
    return ClubsSettingsState(
        clubs = rows,
        showByDefault = choices?.let { !it.hideByDefault },
        listedInStats = choices?.let { !it.statsHidden },
        canUse = prefs.canUse,
        saving = setting.saving,
        error = error,
        readError = read.error,
        saveWaiting = saveWaiting,
        calendarFeeds = rememberCalendarFeeds(events),
    ) { event ->
        when (event) {
            ClubsSettingsEvent.Back -> navigator.pop()
            ClubsSettingsEvent.Retry -> reload.retry()
            ClubsSettingsEvent.RetryChoices -> read.retry()
            is ClubsSettingsEvent.ShowByDefaultChanged ->
                choices?.let { current ->
                    save(current.copy(hideByDefault = !event.show)) { prefs.setShowByDefault(event.show) }
                }
            // Only once the choices are read (canChangeClubs): before that a row's switch doesn't show what's stored.
            is ClubsSettingsEvent.ClubShownChanged ->
                choices?.let { current ->
                    val club = Did(event.club)
                    save(current.withShownIn(club, event.show)) { prefs.setShownIn(club, event.show) }
                }
            is ClubsSettingsEvent.ListedInStatsChanged ->
                choices?.let { current ->
                    save(current.copy(statsHidden = !event.listed)) { prefs.setStatsHidden(!event.listed) }
                }
            is ClubsSettingsEvent.ClubListedChanged ->
                choices?.let { current ->
                    val club = Did(event.club)
                    save(current.withListedInStats(club, event.listed)) { prefs.setClubStatsHidden(club, !event.listed) }
                }
            is ClubsSettingsEvent.ClubNonMembersChanged ->
                choices?.let { current ->
                    val club = Did(event.club)
                    save(current.withShownToNonMembers(club, event.shown)) { prefs.setListedIn(club, event.shown) }
                }
        }
    }
}
