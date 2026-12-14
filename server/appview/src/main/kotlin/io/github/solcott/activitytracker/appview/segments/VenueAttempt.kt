package io.github.solcott.activitytracker.appview.segments

import io.github.solcott.activitytracker.location.TimedPoint

/** What a venue pick is checked against: the activity's sport and sub-sport, and its usable track's pieces (empty with none). */
internal class VenueAttempt(val sport: String, val subSport: String?, val pieces: List<List<TimedPoint>>)
