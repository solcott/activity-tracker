package io.github.solcott.activitytracker.data.activity

import io.github.solcott.activitytracker.lexicon.app.ActivityMedia
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.ActivityType
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet

/** One entry of an activity's edited media list, in order. */
sealed interface MediaEdit {
    /** A photo the record already has, named by its blob's CID, with its description now ([alt]): the blob stays as it is. */
    data class Keep(val cid: String, val alt: String?) : MediaEdit

    data class Add(val photo: NewPhoto) : MediaEdit
}

/**
 * The athlete's changes to their activity's details. Blank text clears a field, a description's mentions ([descriptionFacets], by its UTF-8
 * bytes, feed/mentions) with it; a null [diveSite] leaves the site as it is (the activity isn't a dive). [cardPreview] is what its feed
 * card shows ([ActivityRecord.cardPreview], feed/feed-cards), null for automatic. [type] is its sport and sub-sport, null to leave them as
 * they are. [clubsHidden] keeps it off club feeds (clubs/club-feed), null to leave it as it is.
 */
data class ActivityEdit(
    val title: String,
    val description: String,
    val diveSite: String?,
    val media: List<MediaEdit>,
    val cardPreview: String? = null,
    val type: ActivityType? = null,
    val clubsHidden: Boolean? = null,
    val descriptionFacets: List<RichTextFacet>? = null,
)

/** The blob CID of a photo the record holds, or null for a kind this client doesn't know. */
val ActivityMedia.cid: String?
    get() = (this as? ActivityMedia.Image)?.image?.ref?.link
