package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.slack.circuit.retained.rememberRetained
import io.github.solcott.activitytracker.app.SEARCH_DEBOUNCE
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.lexicon.app.SearchSegmentNames
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.dataresult.dataOrNull
import kotlinx.coroutines.delay

/** The Race card's course search (clubs/race-events): its box and what it found. */
internal class RaceCourseSearch(val query: TextFieldState, val results: List<RaceCourseField>, val searching: Boolean)

/**
 * The course picker's search: once the box rests with enough typed, the segments named like it of [sportGroup] (each a segment group's
 * member in one direction, so the organiser picks the direction by the member), nearest [nearLat], [nearLng] (1e-7 degrees) first. A
 * segment of another sport group is left out, as the AppView would drop it from the course; a failed search shows nothing found.
 */
@Composable
internal fun rememberRaceCourseSearch(segments: SegmentRepository, sportGroup: String?, nearLat: Int?, nearLng: Int?): RaceCourseSearch {
    val query = rememberTextFieldState()
    var results by rememberRetained { mutableStateOf(emptyList<RaceCourseField>()) }
    var searching by rememberRetained { mutableStateOf(false) }
    val typed = query.text.trim().toString()
    LaunchedEffect(typed, sportGroup) {
        if (sportGroup == null || typed.length < ClubEventEditState.MIN_COURSE_QUERY) {
            results = emptyList()
            return@LaunchedEffect
        }
        delay(SEARCH_DEBOUNCE)
        searching = true
        val found =
            segments
                .namesPage(SearchSegmentNames.Params(typed, nearLat = nearLat, nearLng = nearLng, sport = sportGroup, limit = LIMIT))
                .dataOrNull()
                ?.items
                .orEmpty()
        results = found.filter { it.record.sport == sportGroup }.map(SegmentView::courseField)
        searching = false
    }
    return RaceCourseSearch(query, results, searching)
}

/** A segment as the Race card holds it. */
internal fun SegmentView.courseField(): RaceCourseField = RaceCourseField(uri.value, cid.value, currentName, distanceMeters)

private const val LIMIT = 20
