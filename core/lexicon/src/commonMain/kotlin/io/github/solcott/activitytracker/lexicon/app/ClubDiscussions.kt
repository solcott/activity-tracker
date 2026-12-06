package io.github.solcott.activitytracker.lexicon.app

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Cid
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.OpenUnionSerializer
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject

/*
 * Club discussions (clubs/club-discussions): threads members write into their copies of a club's `space.clubDiscussion` space
 * ([Nsid.SPACE_CLUB_DISCUSSION]), the comments and likes on them (`feed.comment`, `feed.like`, written there too), and the club's pins.
 */

/**
 * `app.activitytracker.club.thread`, written by a member into their own copy of the club's [Nsid.SPACE_CLUB_DISCUSSION] space, never their
 * repo. Its URI is repo-style (`at://<author>/app.activitytracker.club.thread/<rkey>`), which comments, likes and [ClubPinRecord] name.
 */
@Immutable
@Serializable
data class ClubThreadRecord(
    /** At most [MAX_TITLE_GRAPHEMES] graphemes ([MAX_TITLE_LENGTH] UTF-8 bytes), and not blank. */
    val title: String,
    val createdAt: Instant,
    /** At most [MAX_TEXT_GRAPHEMES] graphemes ([MAX_TEXT_LENGTH] UTF-8 bytes). */
    val text: String? = null,
    /** Links and tags in [text], by UTF-8 byte range. */
    val facets: List<RichTextFacet>? = null,
    /** At most [MAX_IMAGES] photos with alt text, re-encoded by the client without their metadata. */
    val images: List<ActivityMedia.Image>? = null,
    /** What the thread shares, at most one. */
    val embed: ClubThreadEmbed? = null,
    @SerialName($$"$type") val type: String = Nsid.CLUB_THREAD,
) {
    companion object {
        const val MAX_TITLE_GRAPHEMES = 120
        const val MAX_TITLE_LENGTH = 1200
        const val MAX_TEXT_GRAPHEMES = 3000
        const val MAX_TEXT_LENGTH = 30_000
        const val MAX_IMAGES = 4
    }
}

/**
 * `app.activitytracker.club.thread#embed`, an open union: an [Activity], a [Segment] or a [DiveSite] the thread shares, [Unknown] for
 * anything a newer client writes.
 */
@Immutable
@Serializable(with = ClubThreadEmbedSerializer::class)
sealed interface ClubThreadEmbed {
    /** `app.activitytracker.club.thread#activity`: the `feed.activity` at [subject]. */
    @Immutable
    @Serializable
    data class Activity(val subject: StrongRef, @SerialName($$"$type") val type: String = TYPE) : ClubThreadEmbed {
        companion object {
            const val TYPE = "${Nsid.CLUB_THREAD}#activity"
        }
    }

    /** `app.activitytracker.club.thread#segment`: the `feed.segment` (a trail) at [subject]. */
    @Immutable
    @Serializable
    data class Segment(val subject: StrongRef, @SerialName($$"$type") val type: String = TYPE) : ClubThreadEmbed {
        companion object {
            const val TYPE = "${Nsid.CLUB_THREAD}#segment"
        }
    }

    /** `app.activitytracker.club.thread#diveSite`: the `feed.diveSite` at [subject]. */
    @Immutable
    @Serializable
    data class DiveSite(val subject: StrongRef, @SerialName($$"$type") val type: String = TYPE) : ClubThreadEmbed {
        companion object {
            const val TYPE = "${Nsid.CLUB_THREAD}#diveSite"
        }
    }

    @Immutable data class Unknown(val json: JsonObject) : ClubThreadEmbed
}

internal object ClubThreadEmbedSerializer : OpenUnionSerializer<ClubThreadEmbed>("ClubThreadEmbed") {
    override fun memberFor(type: String?) =
        when (type) {
            ClubThreadEmbed.Activity.TYPE -> ClubThreadEmbed.Activity.serializer()
            ClubThreadEmbed.Segment.TYPE -> ClubThreadEmbed.Segment.serializer()
            ClubThreadEmbed.DiveSite.TYPE -> ClubThreadEmbed.DiveSite.serializer()
            else -> null
        }

    override fun unknown(json: JsonObject) = ClubThreadEmbed.Unknown(json)

    override fun encode(encoder: JsonEncoder, value: ClubThreadEmbed) =
        when (value) {
            is ClubThreadEmbed.Activity -> encoder.encodeSerializableValue(ClubThreadEmbed.Activity.serializer(), value)
            is ClubThreadEmbed.Segment -> encoder.encodeSerializableValue(ClubThreadEmbed.Segment.serializer(), value)
            is ClubThreadEmbed.DiveSite -> encoder.encodeSerializableValue(ClubThreadEmbed.DiveSite.serializer(), value)
            is ClubThreadEmbed.Unknown -> encoder.encodeJsonElement(value.json)
        }
}

/** Known values of [ClubPinRecord.kind] and [ClubThreadView.pin]. An open string: unknown reads as [PIN]. */
object ClubPinKind {
    /** Leads the club's Discussions. */
    const val PIN = "pin"
    /** Leads them with an Announcement badge. */
    const val ANNOUNCEMENT = "announcement"

    /** [kind] as a reader treats it. */
    fun of(kind: String): String = if (kind == ANNOUNCEMENT) ANNOUNCEMENT else PIN
}

/**
 * `app.activitytracker.club.pin`: a thread the club pinned, written as the club by an owner or admin into the club's own copy of its
 * [Nsid.SPACE_CLUB_DISCUSSION] space. Only the club's own copy counts, and only the latest pin per [subject].
 */
@Immutable
@Serializable
data class ClubPinRecord(
    /** The `club.thread` pinned. */
    val subject: StrongRef,
    /** A [ClubPinKind] value. */
    val kind: String,
    val createdAt: Instant,
    @SerialName($$"$type") val type: String = Nsid.CLUB_PIN,
) {
    companion object {
        /** The lexicon's `maxLength` for [kind]. */
        const val MAX_KIND_LENGTH = 64
    }
}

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

/** `app.activitytracker.club.defs#threadView`: a club discussion thread as the viewer may see it. */
@Immutable
@Serializable
data class ClubThreadView(
    /** Repo-style, though the record is in the author's copy of the club's discussion space. */
    val uri: AtUri,
    val cid: Cid,
    val club: Did,
    val author: ProfileViewBasic,
    val title: String,
    /** As the record gives it, capped at [indexedAt]. */
    val createdAt: Instant,
    val indexedAt: Instant,
    /** The later of [indexedAt] and the newest comment the viewer is shown. */
    val lastActivity: Instant,
    /** The whole text from [GetThread], only its start from [GetThreads]; null when the thread has none. */
    val text: String? = null,
    /** The record's facets that fall within [text] as served. */
    val facets: List<RichTextFacet>? = null,
    /** Through the AppView's space media route; null when there are none. */
    val images: List<ActivityMediaView.Image>? = null,
    /** What the thread shares as the viewer may see it now, or [ClubThreadEmbedView.Unavailable]; null when it shares nothing. */
    val embed: ClubThreadEmbedView? = null,
    /** Comments and replies the viewer is shown, matching `getComments`. */
    val replyCount: Long = 0,
    /** Likes the viewer is shown. */
    val likeCount: Long = 0,
    val viewer: ClubThreadViewerState? = null,
    /** The club's latest pin's [ClubPinKind]; null when not pinned. */
    val pin: String? = null,
    /**
     * The club's own labels (clubs/club-moderation); null when none. One the club took down is served to anyone but its author with no
     * title, text, photos or embed.
     */
    val labels: List<LabelView>? = null,
)

/** `app.activitytracker.club.defs#threadViewerState`: the viewer's [like] on a thread, if any (repo-style, though stored in the space). */
@Immutable @Serializable data class ClubThreadViewerState(val like: AtUri? = null)

/**
 * A member of `app.activitytracker.club.defs#threadView.embed`, an open union: what a thread shares as the viewer may see it, or
 * [Unavailable]; [Unknown] for a kind this client can't show, which it shows as unavailable.
 */
@Immutable
@Serializable(with = ClubThreadEmbedViewSerializer::class)
sealed interface ClubThreadEmbedView {
    /** `app.activitytracker.club.defs#threadActivityEmbed` */
    @Immutable
    @Serializable
    data class Activity(val activity: ActivityView, @SerialName($$"$type") val type: String = TYPE) : ClubThreadEmbedView {
        companion object {
            const val TYPE = "${Nsid.CLUB_DEFS}#threadActivityEmbed"
        }
    }

    /** `app.activitytracker.club.defs#threadSegmentEmbed` */
    @Immutable
    @Serializable
    data class Segment(val segment: SegmentViewBasic, @SerialName($$"$type") val type: String = TYPE) : ClubThreadEmbedView {
        companion object {
            const val TYPE = "${Nsid.CLUB_DEFS}#threadSegmentEmbed"
        }
    }

    /** `app.activitytracker.club.defs#threadDiveSiteEmbed` */
    @Immutable
    @Serializable
    data class DiveSite(val diveSite: DiveSiteViewBasic, @SerialName($$"$type") val type: String = TYPE) : ClubThreadEmbedView {
        companion object {
            const val TYPE = "${Nsid.CLUB_DEFS}#threadDiveSiteEmbed"
        }
    }

    /** `app.activitytracker.club.defs#threadEmbedUnavailable`: something the viewer may not see, saying nothing of what it was. */
    @Immutable
    @Serializable
    data class Unavailable(@SerialName($$"$type") val type: String = TYPE) : ClubThreadEmbedView {
        companion object {
            const val TYPE = "${Nsid.CLUB_DEFS}#threadEmbedUnavailable"
        }
    }

    @Immutable data class Unknown(val json: JsonObject) : ClubThreadEmbedView
}

internal object ClubThreadEmbedViewSerializer : OpenUnionSerializer<ClubThreadEmbedView>("ClubThreadEmbedView") {
    override fun memberFor(type: String?) =
        when (type) {
            ClubThreadEmbedView.Activity.TYPE -> ClubThreadEmbedView.Activity.serializer()
            ClubThreadEmbedView.Segment.TYPE -> ClubThreadEmbedView.Segment.serializer()
            ClubThreadEmbedView.DiveSite.TYPE -> ClubThreadEmbedView.DiveSite.serializer()
            ClubThreadEmbedView.Unavailable.TYPE -> ClubThreadEmbedView.Unavailable.serializer()
            else -> null
        }

    override fun unknown(json: JsonObject) = ClubThreadEmbedView.Unknown(json)

    override fun encode(encoder: JsonEncoder, value: ClubThreadEmbedView) =
        when (value) {
            is ClubThreadEmbedView.Activity -> encoder.encodeSerializableValue(ClubThreadEmbedView.Activity.serializer(), value)
            is ClubThreadEmbedView.Segment -> encoder.encodeSerializableValue(ClubThreadEmbedView.Segment.serializer(), value)
            is ClubThreadEmbedView.DiveSite -> encoder.encodeSerializableValue(ClubThreadEmbedView.DiveSite.serializer(), value)
            is ClubThreadEmbedView.Unavailable -> encoder.encodeSerializableValue(ClubThreadEmbedView.Unavailable.serializer(), value)
            is ClubThreadEmbedView.Unknown -> encoder.encodeJsonElement(value.json)
        }
}
