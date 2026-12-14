package io.github.solcott.activitytracker.lexicon.app

// Helpers beside the generated amenity types (feed.defs#amenityKind, #amenityView; places/amenities): limits no field states, and the
// kinds this build knows, which both the AppView (refusing others when loading) and the apps (leaving others out) read.

/** The kinds this build knows, in the lexicon's order: the AppView refuses to load any other, and the apps leave any other out. */
val AmenityKind.known: List<String>
    get() = all

/** Whether this build knows [kind] ([known]). */
fun AmenityKind.isKnown(kind: String?): Boolean = kind in all

/** The widest box side [SearchAmenities] answers, in 1e-7 degrees (0.05°): a wider box returns none, with `tooWide`. */
val SearchAmenities.MAX_SPAN_E7: Int
    get() = 500_000

/** The most amenities [SearchAmenities] returns. */
val SearchAmenities.MAX_RESULTS: Int
    get() = 300

/** The most amenities [GetPlaceAmenities] returns along a path or segment. */
val GetPlaceAmenities.MAX_ALONG_LINE: Int
    get() = 200

/** The most amenities [GetPlaceAmenities] returns near a site. */
val GetPlaceAmenities.MAX_NEAR_SITE: Int
    get() = 20
