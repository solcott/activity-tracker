package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.atproto.crypto.sha256Hex
import io.github.solcott.activitytracker.lexicon.app.FacetedText
import io.github.solcott.activitytracker.lexicon.app.GetMentionSuggestions
import io.github.solcott.activitytracker.lexicon.app.publishedText

/**
 * This club with [description] as what it says of itself: the words in its about, which is the group's own record, and the mentions in its
 * profile with a fingerprint of the words they belong to, both or neither (clubs/club-hosting "A description's mentions are kept beside
 * it").
 */
suspend fun ClubProfileEdit.describedAs(description: FacetedText): ClubProfileEdit {
    // Its length is the host's to refuse, so the limit is one no text exceeds.
    val written = publishedText(description.text, description.facets, description.text.length)
    val facets = written?.facets
    return ClubProfileEdit(
        about.copy(description = written?.text),
        profile?.copy(descriptionFacets = facets, descriptionSha256 = facets?.let { sha256Hex(written.text.encodeToByteArray()) }),
    )
}

/**
 * What the club says of itself, with the mentions its profile holds of it: none once another app has rewritten the words they belong to.
 */
suspend fun ClubProfileEdit.description(): FacetedText? {
    val text = about.description ?: return null
    val facets = profile?.descriptionFacets?.takeIf { profile.descriptionSha256 == sha256Hex(text.encodeToByteArray()) }
    return FacetedText(text, facets)
}

/** What's typed after an @, as `getMentionSuggestions` takes it; null for nothing. */
internal fun askedOf(q: String): String? = q.trim().take(GetMentionSuggestions.MAX_Q_LENGTH).ifEmpty { null }
