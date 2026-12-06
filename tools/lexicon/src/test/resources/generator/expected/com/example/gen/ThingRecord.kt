// Generated from lexicons/ by :tools-lexicon (dev/lexicon-mirror). Don't edit: change the lexicon or the overrides.
package com.example.gen

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import kotlin.Int
import kotlin.Long
import kotlin.String
import kotlin.collections.List
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

/**
 * `com.example.gen.thing`: A thing.
 */
@Immutable
@Serializable
public data class ThingRecord(
    /**
     * What it's called.
     */
    public val name: String,
    public val createdAt: Instant,
    public val shapes: List<Shape>,
    public val count: Int? = null,
    public val distance: Long? = null,
    public val author: Did? = null,
    public val kind: String = Kind.BIG,
    public val status: String? = null,
    public val tags: List<String>? = null,
    public val pick: Pick? = null,
    public val parts: List<Part>? = null,
    public val spare: Spare? = null,
    @SerialName("fsq_id")
    public val fsqId: String? = null,
    @SerialName("self")
    public val link: String? = null,
    public val photo: BlobRef? = null,
    public val extra: JsonElement? = null,
    @SerialName("${'$'}type")
    public val type: String = TYPE,
) {
    public companion object {
        public const val TYPE: String = "com.example.gen.thing"

        public const val MAX_NAME_GRAPHEMES: Int = 64

        public const val MAX_NAME_LENGTH: Int = 640

        public const val MAX_COUNT: Int = 100

        public const val MAX_TAGS: Int = 5

        public const val MAX_PHOTO_SIZE: Int = 1_000_000
    }

    /**
     * `com.example.gen.thing#part`: One part.
     */
    @Immutable
    @Serializable
    public data class Part(
        public val label: String,
    ) {
        public companion object
    }

    /**
     * Known values of `com.example.gen.thing.status`, an open string.
     */
    public object Status {
        public const val OPEN: String = "open"

        public const val CLOSED: String = "closed"

        /**
         * Every known value, in the lexicon's order.
         */
        public val all: List<String> = listOf(OPEN, CLOSED)
    }
}
