package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef

// What the generated `app.activitytracker.feed.defs` views can't state: derived values read beside their fields.

/** [ActivityView.visibility] as a known value: [Visibility.PUBLIC] when absent, [Visibility.SELF] when unknown. */
val ActivityView.visibilityOrPublic: String
    get() = Visibility.known(visibility)

/** This comment as a strong ref, for a reply to it. */
val CommentView.ref: StrongRef
    get() = StrongRef(uri, cid)

/** [SegmentView.name], or the original name when the AppView didn't send one. The iOS app reads it through `PlaceNameTexts.currentName`. */
val SegmentView.currentName: String
    get() = name ?: record.name

/** [SegmentView.group], or the segment itself when the AppView didn't send one. */
val SegmentView.groupKey: AtUri
    get() = group ?: uri

/** Whether the land manager says the trail is closed. */
val OfficialStatus.closed: Boolean
    get() = state == OfficialTrailState.CLOSED

/** Whether an agency advisory applies (sites/water-spots): a water spot's sign reads Advisory and its band takes the error container. */
val OfficialStatus.isAdvisory: Boolean
    get() = state == OfficialTrailState.ADVISORY

/**
 * [DiveSiteView.name], or the original name when the AppView didn't send one. The iOS app reads it through `PlaceNameTexts.currentName`.
 */
val DiveSiteView.currentName: String
    get() = name ?: record.name

/** [SiteView.name], or the original name when the AppView didn't send one. The iOS app reads it through `PlaceNameTexts.currentName`. */
val SiteView.currentName: String
    get() = name ?: record.name
