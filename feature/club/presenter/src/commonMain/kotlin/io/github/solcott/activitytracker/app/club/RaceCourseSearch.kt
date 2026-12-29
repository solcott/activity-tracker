package io.github.solcott.activitytracker.app.club

import androidx.compose.runtime.Composable
import io.github.solcott.activitytracker.app.UiError
import io.github.solcott.activitytracker.app.rememberDebouncedSearch
import io.github.solcott.activitytracker.data.segments.SegmentRepository
import io.github.solcott.activitytracker.lexicon.app.SearchSegmentNames
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.currentName
import io.github.solcott.activitytracker.textfield.TextFieldState
import io.github.solcott.activitytracker.textfield.rememberTextFieldState
import io.github.solcott.dataresult.Outcome
import io.github.solcott.dataresult.dataOrNull

/** The Race card's course search (clubs/race-events): its box, what it found, and why the last search failed. */
internal class RaceCourseSearch(
    val query: TextFieldState,
    val results: List<RaceCourseField>,
    val searching: Boolean,
    val error: UiError?,
)

/**
 * The course picker's search: once the box rests with enough typed, the segments named like it of [sportGroup] (each a segment group's
 * member in one direction, so the organiser picks the direction by the member), nearest [nearLat], [nearLng] (1e-7 degrees) first. A
 * segment of another sport group is left out, as the AppView would drop it from the course; a failed search says so rather than that
 * nothing was found.
 */
@Composable
internal fun rememberRaceCourseSearch(segments: SegmentRepository, sportGroup: String?, nearLat: Int?, nearLng: Int?): RaceCourseSearch {
    val query = rememberTextFieldState()
    val typed = query.text.trim().toString()
    val asked = typed.takeIf { sportGroup != null && it.length >= ClubEventEditState.MIN_COURSE_QUERY }
    val search =
        rememberDebouncedSearch(asked, sportGroup) { name ->
            val params = SearchSegmentNames.Params(name, nearLat = nearLat, nearLng = nearLng, sport = sportGroup, limit = LIMIT)
            val found = segments.namesPage(params)
            CourseAnswer(
                found.dataOrNull()?.items.orEmpty().filter { it.record.sport == sportGroup }.map(SegmentView::courseField),
                (found as? Outcome.Error)?.let { UiError(UiError.Kind.SearchSegments, it.cause) },
            )
        }
    // The last failure isn't said of a search still on its way.
    val error = search.answer?.error.takeUnless { search.searching }
    return RaceCourseSearch(query, search.answer?.results.orEmpty(), search.searching, error)
}

private class CourseAnswer(val results: List<RaceCourseField>, val error: UiError?)

/** A segment as the Race card holds it. */
internal fun SegmentView.courseField(): RaceCourseField = RaceCourseField(uri.value, cid.value, currentName, distanceMeters)

private const val LIMIT = 20
