package io.github.solcott.activitytracker.lexicon.app

/*
 * Club discussions (clubs/club-discussions): threads members write into their copies of a club's `space.clubDiscussion` space
 * ([Nsid.SPACE_CLUB_DISCUSSION]), the comments and likes on them (`feed.comment`, `feed.like`, written there too), and the club's pins.
 * The schema types are generated from `lexicons/app/activitytracker/club/` (dev/lexicon-mirror); what's here is how a reader takes a pin
 * in. Bluesky's rich-text facet, which threads, comments and posts share, is `RichTextFacet` in :core-lexicon-atproto.
 */

/** [kind] as a reader treats it: unknown reads as [ClubPinKind.PIN]. */
fun ClubPinKind.of(kind: String): String = if (kind == ANNOUNCEMENT) ANNOUNCEMENT else PIN
