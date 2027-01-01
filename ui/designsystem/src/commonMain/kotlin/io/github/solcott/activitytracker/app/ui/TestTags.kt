package io.github.solcott.activitytracker.app.ui

/**
 * Stable test anchors on the shared loading pieces and the top bar's back button (dev/ui-test-harness), applied with `Modifier.testTag`.
 * They don't depend on the text shown or its language, and mean nothing beyond tests: screen readers still read the pieces' own text.
 */
object TestTags {
    /** The media gallery's ALT badge over a described photo (feed/photo-descriptions). */
    const val MEDIA_ALT_BADGE = "media-alt-badge"
    const val PHOTO_DESCRIPTION_SHEET = "photo-description-sheet"
    const val PHOTO_REMINDER = "photo-reminder"

    /** The ALT chip on a form's [index]th photo (from 0). */
    fun photoAltChip(index: Int): String = "photo-alt-chip-$index"

    /** The web shell's site footer ([io.github.solcott.activitytracker.app.ui.adaptive.WebChromeFooter]): its band across the window. */
    const val WEB_FOOTER = "web-footer"

    /** The page pane's small header beside Settings' list ([io.github.solcott.activitytracker.app.ui.adaptive.PaneHeader.Compact]). */
    const val PANE_HEADER = "pane-header"

    /** A page's views: `AppTabs`' scrolling row. */
    const val VIEW_ROW = "viewRow"

    /** The name sheet's Share to feed switch (feed/posts). */
    const val SHARE_TO_FEED = "shareToFeed"

    /** A post card's up and down vote buttons (feed/posts). */
    const val POST_VOTE_UP = "postVoteUp"
    const val POST_LIKE = "postLike"
    const val POST_REPOST = "postRepost"
    const val POST_REPOSTED_BY = "postRepostedBy"
    const val POST_QUOTE = "postQuote"
    const val QUOTED_POST = "quotedPost"
    const val QUOTED_POST_LINK = "quotedPostLink"
    const val QUOTED_POST_UNAVAILABLE = "quotedPostUnavailable"
    const val QUOTE_TEXT = "quoteText"
    const val POST_VOTE_DOWN = "postVoteDown"

    /** A card's action row (feed/feed-cards): Like with its count, and the comment count that opens the Comments screen. */
    const val CARD_LIKE = "cardLike"

    /** An activity's effort picture (feed/effort-pictures), heading a card or a page or beside its photos. */
    const val EFFORT_PICTURE = "effortPicture"

    /** An activity card's line naming the goals it met, after its figures. */
    const val CARD_GOALS_MET = "cardGoalsMet"

    /** An activity card's highlight line (feed/feed-cards). */
    const val CARD_HIGHLIGHTS = "cardHighlights"
    const val CARD_COMMENTS = "cardComments"

    /** A card's mosaic photo, by its index among the activity's media: [cardMosaicPhoto]. */
    const val CARD_MOSAIC_PHOTO = "cardMosaicPhoto"

    /** The tag of the mosaic photo at [index]. */
    fun cardMosaicPhoto(index: Int): String = "$CARD_MOSAIC_PHOTO$index"

    /** The first-load spinner: `ContentStateLayout`'s, or a paged list's before it answers. */
    const val LOADING = "loading"

    /** Why the first load failed. */
    const val LOAD_ERROR = "loadError"

    /** The first load's retry. */
    const val RETRY = "retry"

    /** The spinner over loaded content while it refreshes. */
    const val REFRESHING = "refreshing"

    /** Why a refresh of loaded content failed, with its retry. */
    const val REFRESH_ERROR = "refreshError"

    /** A paged list's spinner below its items while the next page loads. */
    const val PAGE_LOADING = "pageLoading"

    /** Why a paged list's next page failed. */
    const val PAGE_ERROR = "pageError"

    /** The failed page's retry. */
    const val PAGE_RETRY = "pageRetry"

    /** Below a paged list's items once every page is listed. */
    const val LIST_END = "listEnd"

    /** The top bar's back button. */
    const val BACK = "back"

    /** A section's row on the Trail page, which collapses or expands it (segments/path-page). */
    const val PATH_SECTION = "pathSection"

    /** A Trail row's leader column (segments/path-page). */
    const val PATH_LEADER = "pathLeader"

    /** The Trail page's control that expands or collapses every section. */
    const val PATH_ALL_SECTIONS = "pathAllSections"

    /** The Trail page's Trail details control, which unfolds and folds its cards (segments/trail-attributes). */
    const val PATH_DETAILS_TOGGLE = "pathDetailsToggle"

    /** The Trail page's search field (segments/path-filters). */
    const val PATH_SEARCH = "pathSearch"

    /** The Trail page's clear-filters control, when nothing matches. */
    const val PATH_CLEAR_FILTERS = "pathClearFilters"

    /** The Trail page's elevation profile (segments/path-profile). */
    const val PATH_PROFILE = "pathProfile"

    /** A map's rating legend (segments/trail-ratings). */
    const val TRAIL_RATING_LEGEND = "trailRatingLegend"

    /** A rated row's or legend line's rating swatch (segments/trail-ratings). */
    const val TRAIL_RATING_SWATCH = "trailRatingSwatch"
    const val SEGMENT_TILE = "segmentTile"

    /** A place page's sign, heading its sheet (ui/card-pages). */
    const val PLACE_SIGN = "placeSign"

    /** A place sign's name, and the paved sign's centre line under it. */
    const val PLACE_SIGN_NAME = "placeSignName"
    const val PLACE_SIGN_CENTRE_LINE = "placeSignCentreLine"
    const val PLACE_SIGN_TILE = "placeSignTile"

    /** A running track's lane lines and a velodrome's or circuit's kerb band, in the centre line's row (segments/lap-tracks). */
    const val PLACE_SIGN_LANE_LINES = "placeSignLaneLines"
    const val PLACE_SIGN_KERB = "placeSignKerb"

    /** A lap track's swatch on the activity page's Tracks card. */
    const val TRACK_SWATCH = "trackSwatch"

    /** A dive site's ring in a place row or selection card. */
    const val PLACE_MARK_SITE = "placeMarkSite"
    const val PLACE_MARK_CRAG = "placeMarkCrag"

    /**
     * A route's grade chip, a tick's result chip (a send's dark outline or another's light one), and a pyramid's bars
     * (climbing/route-ticks).
     */
    const val GRADE_CHIP = "gradeChip"
    const val RESULT_CHIP_SEND = "resultChipSend"
    const val RESULT_CHIP_OTHER = "resultChipOther"
    const val PYRAMID_BAR = "pyramidBar"
    const val GRADE_BAR = "gradeBar"
    const val PLACE_MARK_WATER = "placeMarkWater"
    const val PLACE_MARK_VENUE = "placeMarkVenue"

    /** A venue sign's row of facility chips (sites/venues). */
    const val PLACE_SIGN_CHIPS = "placeSignChips"

    /** The list an @ opens over a field that takes mentions. */
    const val MENTION_LIST = "mentionList"

    /** The line arrow inside a cave's or cavern's ring. */
    const val PLACE_MARK_LINE_ARROW = "placeMarkLineArrow"

    /** A cave's or cavern's overhead band at the foot of its dive sign. */
    const val PLACE_SIGN_WARNING = "placeSignWarning"

    /** The card a map browse selection pins over the list. */
    const val BROWSE_SELECTION = "browseSelection"

    /** The card of figures (and any credit) under an enlarged map. */
    const val MAP_FIGURES = "mapFigures"

    /** An amenity's neutral tile holding its glyph (places/amenities). */
    const val PLACE_MARK_AMENITY = "placeMarkAmenity"

    /** A graded rapid's neutral tile holding its class numeral (places/amenities). */
    const val PLACE_MARK_RAPID = "placeMarkRapid"

    /** A whitewater section's flow at the head of its Conditions card (segments/path-page). */
    const val RIVER_FLOW = "riverFlow"

    /** The flow's range bar: its track, its runnable range and the reading's marker. */
    const val RIVER_FLOW_BAR = "riverFlowBar"

    /** The flow's gauge line, which opens the gauge's USGS page. */
    const val RIVER_GAUGE_LINE = "riverGaugeLine"

    /** A downstream chevron along a river line on a map's preview stand-in (segments/segment-direction). */
    const val DOWNSTREAM_CHEVRONS = "downstreamChevrons"

    /** A page's card of amenities ("Along the way", "Nearby"). */
    const val AMENITY_CARD = "amenityCard"

    /** An amenity row in a page's card; its open lines and Directions follow it while it is open. */
    const val AMENITY_ROW = "amenityRow"

    /** An open amenity row's outlined Directions. */
    const val AMENITY_DIRECTIONS = "amenityDirections"

    /** An amenity's disc on a map's preview stand-in, which a test taps; the live map draws a symbol layer, with no node. */
    const val AMENITY_MAP_MARK = "amenityMapMark"

    /** A site's mark on a map's preview (places/explore). */
    const val PLACE_MAP_MARK = "placeMapMark"

    /** Explore's floating panel, in an expanded window. */
    const val EXPLORE_PANEL = "explorePanel"

    /** Explore's list down the side of a short, wide window, or the chosen place's card in its place. */
    const val EXPLORE_SIDE = "exploreSide"

    /** The web sky's ranges when they draw the athlete's weeks (ui/web-shell). */
    const val SKY_WEEK = "skyWeek"

    /** An Android tab's heading in the sky (ui/phone-sky). */
    const val TAB_SKY = "tabSky"

    /** The label over a peak of the web sky's week. */
    const val SKY_DAY_LABEL = "skyDayLabel"

    /** "Last week" over the far range's peak. */
    const val SKY_LAST_WEEK = "skyLastWeek"
}
