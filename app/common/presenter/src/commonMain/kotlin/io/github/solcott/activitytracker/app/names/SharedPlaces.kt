package io.github.solcott.activitytracker.app.names

import io.github.solcott.activitytracker.data.segments.SharedPlace
import io.github.solcott.activitytracker.lexicon.app.SegmentKind
import io.github.solcott.activitytracker.lexicon.app.SegmentView
import io.github.solcott.activitytracker.lexicon.app.SegmentViewBasic
import io.github.solcott.activitytracker.lexicon.app.SiteView
import io.github.solcott.activitytracker.lexicon.app.SiteViewBasic
import io.github.solcott.activitytracker.lexicon.app.currentName

/** [segment] as a post sharing a proposal for it shows it until the AppView lists the post (feed/posts). */
fun sharedPlaceOf(segment: SegmentView): SharedPlace =
    SharedPlace(
        segment =
            SegmentViewBasic(
                uri = segment.uri,
                name = segment.currentName,
                sport = segment.record.sport,
                distanceMeters = segment.distanceMeters,
                status = segment.status,
                kind = segment.record.kind?.takeIf { it != SegmentKind.RUN },
            ),
    )

/** [site] as a post sharing a proposal for it shows it, as for a segment. */
fun sharedPlaceOf(site: SiteView): SharedPlace =
    SharedPlace(site = SiteViewBasic(site.uri, kind = site.kind, name = site.currentName, status = site.status))
