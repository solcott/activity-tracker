package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.codegen.annotations.CircuitInject
import com.slack.circuit.retained.rememberRetained
import com.slack.circuit.runtime.Navigator
import io.github.solcott.activitytracker.app.profile.ProfileScreen
import io.github.solcott.activitytracker.app.rememberRankBoard
import io.github.solcott.activitytracker.app.rememberShownName
import io.github.solcott.activitytracker.data.di.SessionScope
import io.github.solcott.activitytracker.data.sites.SiteRepository
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.app.LeaderboardScope
import io.github.solcott.activitytracker.lexicon.app.RegularsPeriod
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteRegularEntry
import io.github.solcott.activitytracker.lexicon.app.currentName

@CircuitInject(SiteRegularsScreen::class, SessionScope::class)
@Composable
fun SiteRegularsPresenter(screen: SiteRegularsScreen, navigator: Navigator, sites: SiteRepository): SiteRegularsState {
    val uri = AtUri(screen.uri)
    var period by rememberRetained { mutableStateOf(RegularsPeriod.ALL_TIME) }
    var scope by rememberRetained { mutableStateOf(LeaderboardScope.EVERYONE) }
    // Each choice is its own list, as on the Mayors board: a new one starts from nothing in the same frame.
    val board =
        rememberRankBoard(
            uri,
            listOf(period, scope),
            viewerOf = { it.viewer },
            athleteOf = { entry: SiteRegularEntry -> entry.athlete },
        ) { cursor ->
            sites.regularsPage(uri, period, scope, cursor, sport = screen.sport)
        }

    val name = rememberShownName(screen.name, uri) { sites.site(uri).currentName }
    return SiteRegularsState(name, screen.kind ?: SiteKind.DIVE, period, scope, board.entries, board.viewerEntry) { event ->
        when (event) {
            SiteRegularsEvent.Back -> navigator.pop()
            is SiteRegularsEvent.PeriodChanged -> if (event.period in RegularsPeriod.all) period = event.period
            is SiteRegularsEvent.ScopeChanged -> if (event.scope in LeaderboardScope.all) scope = event.scope
            SiteRegularsEvent.LoadMore -> board.loadMore()
            SiteRegularsEvent.Retry -> board.retry()
            is SiteRegularsEvent.OpenAthlete -> navigator.goTo(ProfileScreen(event.did.value))
        }
    }
}
