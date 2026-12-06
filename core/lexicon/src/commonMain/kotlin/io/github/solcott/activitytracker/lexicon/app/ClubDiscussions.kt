package io.github.solcott.activitytracker.lexicon.app

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.OpenUnionSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject

/*
 * Club discussions (clubs/club-discussions): threads members write into their copies of a club's `space.clubDiscussion` space
 * ([Nsid.SPACE_CLUB_DISCUSSION]), the comments and likes on them (`feed.comment`, `feed.like`, written there too), and the club's pins.
 * The schema types are generated from `lexicons/app/activitytracker/club/` (dev/lexicon-mirror); what's here is how a reader takes a pin
 * in, and Bluesky's rich-text facet, which threads, comments and posts share.
 */

/** [kind] as a reader treats it: unknown reads as [ClubPinKind.PIN]. */
fun ClubPinKind.of(kind: String): String = if (kind == ANNOUNCEMENT) ANNOUNCEMENT else PIN

/**
 * `app.bsky.richtext.facet`: a UTF-8 byte range of text and what it is ([features]). Bluesky's lexicon, so other Atmosphere apps read the
 * same links and tags.
 */
@Immutable
@Serializable
data class RichTextFacet(val index: ByteSlice, val features: List<FacetFeature>) {
    /** `app.bsky.richtext.facet#byteSlice`: [byteStart] inclusive, [byteEnd] exclusive, both UTF-8 byte offsets, zero-based. */
    @Immutable @Serializable data class ByteSlice(val byteStart: Int, val byteEnd: Int)
}

/** A member of `app.bsky.richtext.facet#features`, an open union: [Mention], [Link] or [Tag], [Unknown] for anything newer. */
@Immutable
@Serializable(with = FacetFeatureSerializer::class)
sealed interface FacetFeature {
    /** `app.bsky.richtext.facet#mention` */
    @Immutable
    @Serializable
    data class Mention(val did: Did, @SerialName($$"$type") val type: String = TYPE) : FacetFeature {
        companion object {
            const val TYPE = "${Nsid.BSKY_RICHTEXT_FACET}#mention"
        }
    }

    /** `app.bsky.richtext.facet#link` */
    @Immutable
    @Serializable
    data class Link(val uri: String, @SerialName($$"$type") val type: String = TYPE) : FacetFeature {
        companion object {
            const val TYPE = "${Nsid.BSKY_RICHTEXT_FACET}#link"
        }
    }

    /** `app.bsky.richtext.facet#tag`: a hashtag, without its `#`. */
    @Immutable
    @Serializable
    data class Tag(val tag: String, @SerialName($$"$type") val type: String = TYPE) : FacetFeature {
        companion object {
            const val TYPE = "${Nsid.BSKY_RICHTEXT_FACET}#tag"
        }
    }

    @Immutable data class Unknown(val json: JsonObject) : FacetFeature
}

internal object FacetFeatureSerializer : OpenUnionSerializer<FacetFeature>("FacetFeature") {
    override fun memberFor(type: String?) =
        when (type) {
            FacetFeature.Mention.TYPE -> FacetFeature.Mention.serializer()
            FacetFeature.Link.TYPE -> FacetFeature.Link.serializer()
            FacetFeature.Tag.TYPE -> FacetFeature.Tag.serializer()
            else -> null
        }

    override fun unknown(json: JsonObject) = FacetFeature.Unknown(json)

    override fun encode(encoder: JsonEncoder, value: FacetFeature) =
        when (value) {
            is FacetFeature.Mention -> encoder.encodeSerializableValue(FacetFeature.Mention.serializer(), value)
            is FacetFeature.Link -> encoder.encodeSerializableValue(FacetFeature.Link.serializer(), value)
            is FacetFeature.Tag -> encoder.encodeSerializableValue(FacetFeature.Tag.serializer(), value)
            is FacetFeature.Unknown -> encoder.encodeJsonElement(value.json)
        }
}
