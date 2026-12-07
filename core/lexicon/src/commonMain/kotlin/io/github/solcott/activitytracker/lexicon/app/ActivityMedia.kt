package io.github.solcott.activitytracker.lexicon.app

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.OpenUnionSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject

/**
 * A member of `app.activitytracker.feed.defs#activityView.media`, an open union like [ActivityMedia]: [Image] today, [Unknown] for a kind
 * this client can't show.
 */
@Immutable
@Serializable(with = ActivityMediaViewSerializer::class)
sealed interface ActivityMediaView {
    /** `app.activitytracker.feed.defs#imageView` */
    @Immutable
    @Serializable
    data class Image(
        /** URL of the photo as uploaded. */
        val fullsize: String,
        val alt: String? = null,
        val aspectRatio: AspectRatio? = null,
        @SerialName("\$type") val type: String = TYPE,
    ) : ActivityMediaView {
        companion object {
            const val TYPE = "${Nsid.FEED_DEFS}#imageView"
        }
    }

    @Immutable data class Unknown(val json: JsonObject) : ActivityMediaView
}

internal object ActivityMediaViewSerializer : OpenUnionSerializer<ActivityMediaView>("ActivityMediaView") {
    override fun memberFor(type: String?) = ActivityMediaView.Image.serializer().takeIf { type == ActivityMediaView.Image.TYPE }

    override fun unknown(json: JsonObject) = ActivityMediaView.Unknown(json)

    override fun encode(encoder: JsonEncoder, value: ActivityMediaView) =
        when (value) {
            is ActivityMediaView.Image -> encoder.encodeSerializableValue(ActivityMediaView.Image.serializer(), value)
            is ActivityMediaView.Unknown -> encoder.encodeJsonElement(value.json)
        }
}
