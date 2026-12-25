package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Nsid
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

// Mentions in a text (feed/mentions), as facets of it: a person as Bluesky's FacetFeature.Mention, a place as our PlaceMention. Bluesky's
// module names nothing of ours (dev/module-boundaries), so a place reads there as a feature it doesn't know, which these see through.

/** The collections a place's mention may name: a path's, a segment's and a site's. */
val MENTIONED_PLACES: Set<String> = setOf(Nsid.FEED_PATH, Nsid.FEED_SEGMENT, Nsid.FEED_SITE)

/** `app.activitytracker.richtext.facet#place`, which no union of ours lists, so the generated class doesn't write it. */
private const val PLACE_TYPE = "${Nsid.RICHTEXT_FACET}#place"

/** The feature of a facet that names the place [uri], a path, a segment or a site. */
fun placeMention(uri: AtUri): FacetFeature =
    FacetFeature.Unknown(
        JsonObject(mapOf($$"$type" to JsonPrimitive(PLACE_TYPE)) + AtJson.encodeToJsonElement(PlaceMention(uri)).jsonObject),
    )

/** The place this feature names; null for any other feature, one that can't be read, and a record that isn't a place. */
fun FacetFeature.placeOrNull(): AtUri? =
    (this as? FacetFeature.Unknown)
        ?.json
        ?.takeIf { (it[$$"$type"] as? JsonPrimitive)?.contentOrNull == PLACE_TYPE }
        ?.let { runCatching { AtJson.decodeFromJsonElement<PlaceMention>(it).uri }.getOrNull() }
        ?.takeIf { it.collection in MENTIONED_PLACES }

/** A text and the facets beside it, whose ranges are true of this text alone: the two are kept, moved and dropped together. */
data class FacetedText(val text: String, val facets: List<RichTextFacet>? = null)

/**
 * [text] as it is written and as the AppView stores it: trimmed, and cut to [maxGraphemes] ([clampText]), null when blank. Each of its
 * [facets] moves with its words, and one that reaches into what was taken off is left out (feed/mentions). At most
 * [ActivityRecord.MAX_DESCRIPTION_FACETS] are kept, as every lexicon that holds them allows.
 */
fun publishedText(text: String?, facets: List<RichTextFacet>?, maxGraphemes: Int): FacetedText? {
    val kept = ActivityRecord.clampText(text.orEmpty().trim(), maxGraphemes).trimEnd()
    if (text == null || kept.isEmpty()) return null
    val before = text.takeWhile { it.isWhitespace() }.encodeToByteArray().size
    val size = kept.encodeToByteArray().size
    val moved =
        facets
            ?.map { it.copy(index = it.index.copy(byteStart = it.index.byteStart - before, byteEnd = it.index.byteEnd - before)) }
            ?.filter { (index) -> index.byteStart in 0..<index.byteEnd && index.byteEnd <= size }
            ?.take(ActivityRecord.MAX_DESCRIPTION_FACETS)
    return FacetedText(kept, moved?.ifEmpty { null })
}

/** [text] as it is written when it has no facets: trimmed, and cut to [maxGraphemes], null when blank. */
fun publishedText(text: String?, maxGraphemes: Int): String? = publishedText(text, null, maxGraphemes)?.text

/** What's typed after an @, as `getMentionSuggestions` takes it; null for nothing. */
fun GetMentionSuggestions.askedOf(q: String): String? = q.trim().take(MAX_Q_LENGTH).ifEmpty { null }
