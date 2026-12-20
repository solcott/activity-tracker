package io.github.solcott.activitytracker.app.site

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.SingleFlight
import io.github.solcott.activitytracker.app.club.TrailStatusSheet
import io.github.solcott.activitytracker.app.club.rememberTrailStatusDraft
import io.github.solcott.activitytracker.app.edit.PhotoReminder
import io.github.solcott.activitytracker.app.text.AppText
import io.github.solcott.activitytracker.coroutines.runSuspendCatching
import io.github.solcott.activitytracker.data.clubs.ClubRepository
import io.github.solcott.activitytracker.data.clubs.ClubSignIn
import io.github.solcott.activitytracker.data.clubs.ClubTrailRepository
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ClubViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteKind
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.canPostTrailUpdates
import io.github.solcott.activitytracker.lexicon.app.currentName
import kotlin.time.Clock
import kotlinx.collections.immutable.persistentListOf
import kotlinx.datetime.plus

/** A crag's steward status (sites/crags): the club the viewer may post a status for, if any, and the sheet while it's open. */
class CragStatus(val club: ClubViewBasic?, val sheet: TrailStatusSheet?, val open: () -> Unit)

/**
 * Posting a crag's status as its steward or land manager (sites/crags, segments/trail-updates): offered when the viewer may post for the
 * club that looks after [site] (owner, admin or steward of its land manager or, without one, its steward), from its Conditions card, on the
 * trail status sheet with the crag tags. Posts as the club as Our trails does, signing in as it again first when needed.
 */
@Composable
@Suppress("LongParameterList") // The repositories it works through.
fun rememberCragStatus(
    site: SiteView?,
    clubs: ClubRepository,
    trails: ClubTrailRepository,
    signIn: ClubSignIn,
    flights: SingleFlight,
    clock: Clock,
    reminder: PhotoReminder = PhotoReminder.Off,
): CragStatus {
    val crag = site?.takeIf { it.kind == SiteKind.CRAG }
    val stewards = listOfNotNull(crag?.landManager?.club?.did, crag?.stewardship?.club?.did)
    var mine by rememberRetained { mutableStateOf<List<ClubViewBasic>?>(null) }
    LaunchedEffect(stewards.isNotEmpty()) {
        if (stewards.isNotEmpty() && mine == null) runSuspendCatching { clubs.myClubs() }.onSuccess { mine = it }
    }
    val club = stewards.firstNotNullOfOrNull { did -> mine?.firstOrNull { it.did == did && it.canPostTrailUpdates } }
    val did: Did? = club?.did

    val draft =
        rememberTrailStatusDraft(
            did,
            clubs,
            trails,
            signIn,
            flights,
            subjects = { listOfNotNull(crag?.uri) },
            conditions = { it.toList() },
        )

    val sheet =
        if (draft.open && club != null && crag != null) {
            TrailStatusSheet(
                title = AppText.written(crag.currentName),
                subjects = persistentListOf(crag.uri.value),
                closed = draft.closed,
                reopensOn = draft.reopensOn,
                notice = draft.notice,
                noticeFits = TrailStatusSheet.noticeFits(draft.notice.text.toString()),
                surface = CragPageTexts.toggles(draft.tags),
                photos = draft.photoChoices,
                descriptions = draft.describer.state(reminder),
                postedAs = draft.postedAs(club.displayName, clock.now()),
                posting = draft.posting,
                needsClubSignIn = draft.needsClubSignIn,
                error = draft.error,
                surfaceTitle = null,
                // One crag: no picker, and no Schedule.
                eventSink = { draft.onEvent(it) },
            )
        } else null

    return CragStatus(club, sheet) { if (club != null) draft.open = true }
}
