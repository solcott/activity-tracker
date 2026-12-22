package io.github.solcott.activitytracker.lexicon.app

import io.github.solcott.activitytracker.lexicon.AtprotoNsid
import io.github.solcott.activitytracker.lexicon.OpenUnionSerializer
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject

/**
 * `app.bsky.feed.post`, as a client writes it when an athlete posts their Public activity to Bluesky (feed/bluesky-cross-post): text, its
 * link facets, a language and a link card. Nothing reads one back.
 */
@Serializable
data class BskyPostRecord(
    val text: String,
    val createdAt: Instant,
    val facets: List<RichTextFacet>? = null,
    val embed: BskyPostEmbed? = null,
    val langs: List<String>? = null,
    @SerialName($$"$type") val type: String = AtprotoNsid.BSKY_FEED_POST,
) {
    companion object {
        /** The lexicon's `maxGraphemes` for [text]. */
        const val MAX_TEXT_GRAPHEMES = 300

        /** The lexicon's `maxLength` for [text], in UTF-8 bytes. */
        const val MAX_TEXT_LENGTH = 3000

        /** The lexicon's `maxLength` for [langs]. */
        const val MAX_LANGS = 3
    }
}

/** A member of `app.bsky.feed.post#embed`, an open union: only the link card is written here, anything else is [Unknown]. */
@Serializable(with = BskyPostEmbedSerializer::class)
sealed interface BskyPostEmbed {
    data class Unknown(val json: JsonObject) : BskyPostEmbed
}

/** `app.bsky.embed.external`: a link and the card Bluesky draws for it. */
@Serializable
data class BskyExternalEmbed(val external: External, @SerialName($$"$type") val type: String = AtprotoNsid.BSKY_EMBED_EXTERNAL) :
    BskyPostEmbed {
    /** `app.bsky.embed.external#external`: [thumb] an image blob already uploaded to the author's repo, at most [MAX_THUMB_SIZE] bytes. */
    @Serializable data class External(val uri: String, val title: String, val description: String, val thumb: BlobRef? = null)

    companion object {
        /** The lexicon's `maxSize` for [External.thumb]. */
        const val MAX_THUMB_SIZE = 1_000_000L
    }
}

internal object BskyPostEmbedSerializer : OpenUnionSerializer<BskyPostEmbed>("BskyPostEmbed") {
    override fun memberFor(type: String?) =
        when (type) {
            AtprotoNsid.BSKY_EMBED_EXTERNAL -> BskyExternalEmbed.serializer()
            else -> null
        }

    override fun unknown(json: JsonObject) = BskyPostEmbed.Unknown(json)

    override fun encode(encoder: JsonEncoder, value: BskyPostEmbed) =
        when (value) {
            is BskyExternalEmbed -> encoder.encodeSerializableValue(BskyExternalEmbed.serializer(), value)
            is BskyPostEmbed.Unknown -> encoder.encodeJsonElement(value.json)
        }
}
