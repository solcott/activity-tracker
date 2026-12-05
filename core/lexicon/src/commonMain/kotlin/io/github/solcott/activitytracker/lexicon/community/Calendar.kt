package io.github.solcott.activitytracker.lexicon.community

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.OpenUnionSerializer
import io.github.solcott.activitytracker.lexicon.atproto.StrongRef
import kotlin.time.Instant
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.KeepGeneratedSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Transient
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.JsonDecoder
import kotlinx.serialization.json.JsonEncoder
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/*
 * The Lexicon Community calendar (`community.lexicon.calendar.*`) and the locations it names (`community.lexicon.location.*`), mirrored
 * as `lexicons/community/lexicon/` holds them: copied from lexicon-community/lexicon at 91c50cbd (2026-05-18), MIT. Not ours: they keep
 * their own names, and our fields go in `app.activitytracker.club.eventDetails` and `club.rsvpDetails` instead (clubs/club-events). The
 * records keep fields this mirror doesn't know, so rewriting another calendar app's event never drops what it added.
 */

/** `community.lexicon.calendar.event#mode` values: full token references, as the lexicon gives them. An open string. */
object CalendarEventMode {
    const val IN_PERSON = "${Nsid.CALENDAR_EVENT}#inperson"
    const val VIRTUAL = "${Nsid.CALENDAR_EVENT}#virtual"
    const val HYBRID = "${Nsid.CALENDAR_EVENT}#hybrid"
}

/** `community.lexicon.calendar.event#status` values. An open string; absent or unknown reads as [SCHEDULED], the lexicon's default. */
object CalendarEventStatus {
    const val PLANNED = "${Nsid.CALENDAR_EVENT}#planned"
    const val SCHEDULED = "${Nsid.CALENDAR_EVENT}#scheduled"
    const val RESCHEDULED = "${Nsid.CALENDAR_EVENT}#rescheduled"
    const val CANCELLED = "${Nsid.CALENDAR_EVENT}#cancelled"
    const val POSTPONED = "${Nsid.CALENDAR_EVENT}#postponed"

    private val known = setOf(PLANNED, SCHEDULED, RESCHEDULED, CANCELLED, POSTPONED)

    /** [status] as a reader treats it. */
    fun of(status: String?): String = status?.takeIf { it in known } ?: SCHEDULED
}

/** `community.lexicon.calendar.rsvp#status` values. An open string; absent reads as [GOING], the lexicon's default. */
object CalendarRsvpStatus {
    const val GOING = "${Nsid.CALENDAR_RSVP}#going"
    /** Shown as Maybe. */
    const val INTERESTED = "${Nsid.CALENDAR_RSVP}#interested"
    const val NOT_GOING = "${Nsid.CALENDAR_RSVP}#notgoing"

    private val known = setOf(GOING, INTERESTED, NOT_GOING)

    /** [status] as a reader treats it, or null for a value no one knows. */
    fun of(status: String?): String? = if (status == null) GOING else status.takeIf { it in known }
}

/**
 * `community.lexicon.calendar.event`. A club writes its events as the club into its own copy of its `space.clubEvents` space, keyed by TID
 * (a series' occurrences by a TID derived from the series and the date). The lexicon itself sets no length limits; ours are in
 * [MAX_NAME_GRAPHEMES] and [MAX_DESCRIPTION_GRAPHEMES].
 */
@Immutable
@OptIn(ExperimentalSerializationApi::class)
@KeepGeneratedSerializer
@Serializable(with = CalendarEventRecordSerializer::class)
data class CalendarEventRecord(
    val name: String,
    val createdAt: Instant,
    val description: String? = null,
    val startsAt: Instant? = null,
    val endsAt: Instant? = null,
    /** A [CalendarEventMode] value; null reads as in person. */
    val mode: String? = null,
    /** A [CalendarEventStatus] value; null reads as scheduled. */
    val status: String? = null,
    val locations: List<CalendarLocation>? = null,
    val uris: List<CalendarUri>? = null,
    val rsvpExpected: Boolean? = null,
    @SerialName($$"$type") val type: String = Nsid.CALENDAR_EVENT,
    /** Fields this mirror doesn't know, written back as they came. */
    @Transient val unknownFields: JsonObject = EMPTY,
) {
    /** The first geo location: where a club event meets. */
    val meetingPoint: CalendarLocation.Geo?
        get() = locations?.firstNotNullOfOrNull { it as? CalendarLocation.Geo }

    companion object {
        const val MAX_NAME_GRAPHEMES = 120
        const val MAX_DESCRIPTION_GRAPHEMES = 3000
    }
}

internal object CalendarEventRecordSerializer :
    KeepUnknownFieldsSerializer<CalendarEventRecord>(CalendarEventRecord.generatedSerializer()) {
    override fun unknownOf(value: CalendarEventRecord) = value.unknownFields

    override fun withUnknown(value: CalendarEventRecord, unknown: JsonObject) = value.copy(unknownFields = unknown)
}

/**
 * `community.lexicon.calendar.rsvp`. A club member writes theirs into their own copy of the club's `space.clubEvents` space, keyed with the
 * event's own key, so they have one per event and changing it is a `putRecord` of the same key.
 */
@Immutable
@OptIn(ExperimentalSerializationApi::class)
@KeepGeneratedSerializer
@Serializable(with = CalendarRsvpRecordSerializer::class)
data class CalendarRsvpRecord(
    /** The `community.lexicon.calendar.event`. */
    val subject: StrongRef,
    /** A [CalendarRsvpStatus] value. */
    val status: String = CalendarRsvpStatus.GOING,
    @SerialName($$"$type") val type: String = Nsid.CALENDAR_RSVP,
    /** Fields this mirror doesn't know, written back as they came. */
    @Transient val unknownFields: JsonObject = EMPTY,
)

internal object CalendarRsvpRecordSerializer : KeepUnknownFieldsSerializer<CalendarRsvpRecord>(CalendarRsvpRecord.generatedSerializer()) {
    override fun unknownOf(value: CalendarRsvpRecord) = value.unknownFields

    override fun withUnknown(value: CalendarRsvpRecord, unknown: JsonObject) = value.copy(unknownFields = unknown)
}

/** `community.lexicon.calendar.event#uri`: a link the event names, and a location kind of its own. */
@Immutable
@Serializable
data class CalendarUri(val uri: String, val name: String? = null, @SerialName($$"$type") val type: String = TYPE) {
    companion object {
        const val TYPE = "${Nsid.CALENDAR_EVENT}#uri"
    }
}

/**
 * A member of `community.lexicon.calendar.event#locations`, an open union of a link, an address, a Foursquare place, a WGS84 point and an
 * H3 cell; [Unknown] for anything newer. Coordinates are decimal degrees as text, as the lexicon has them.
 */
@Immutable
@Serializable(with = CalendarLocationSerializer::class)
sealed interface CalendarLocation {
    @Immutable
    @Serializable
    data class Uri(val uri: String, val name: String? = null, @SerialName($$"$type") val type: String = CalendarUri.TYPE) : CalendarLocation

    /** `community.lexicon.location.address`. */
    @Immutable
    @Serializable
    data class Address(
        /** ISO 3166, preferably its 2-letter code. */
        val country: String,
        val postalCode: String? = null,
        val region: String? = null,
        val locality: String? = null,
        val street: String? = null,
        val name: String? = null,
        @SerialName($$"$type") val type: String = Nsid.LOCATION_ADDRESS,
    ) : CalendarLocation

    /** `community.lexicon.location.fsq`. */
    @Immutable
    @Serializable
    data class Fsq(
        @SerialName("fsq_place_id") val fsqPlaceId: String,
        val latitude: String? = null,
        val longitude: String? = null,
        val name: String? = null,
        @SerialName($$"$type") val type: String = Nsid.LOCATION_FSQ,
    ) : CalendarLocation

    /** `community.lexicon.location.geo`: where a club event meets. */
    @Immutable
    @Serializable
    data class Geo(
        val latitude: String,
        val longitude: String,
        val altitude: String? = null,
        val name: String? = null,
        @SerialName($$"$type") val type: String = Nsid.LOCATION_GEO,
    ) : CalendarLocation {
        /** [latitude] in 1e-7 degrees, or null when it isn't a number in range. */
        val latE7: Int?
            get() = e7(latitude, MAX_LAT_DEGREES)

        /** [longitude] in 1e-7 degrees, or null when it isn't a number in range. */
        val lngE7: Int?
            get() = e7(longitude, MAX_LNG_DEGREES)

        companion object {
            private const val MAX_LAT_DEGREES = 90.0
            private const val MAX_LNG_DEGREES = 180.0
            private const val E7 = 1e7
            private const val DECIMALS = 7

            /** A point at [latE7], [lngE7] (1e-7 degrees), written with 7 decimals. */
            fun of(latE7: Int, lngE7: Int, name: String? = null) = Geo(degrees(latE7), degrees(lngE7), name = name)

            private fun e7(text: String, max: Double): Int? =
                text.trim().toDoubleOrNull()?.takeIf { it.isFinite() && it in -max..max }?.let { kotlin.math.round(it * E7).toInt() }

            private fun degrees(e7: Int): String {
                val sign = if (e7 < 0) "-" else ""
                val abs = kotlin.math.abs(e7.toLong())
                return "$sign${abs / E7.toLong()}.${(abs % E7.toLong()).toString().padStart(DECIMALS, '0')}"
            }
        }
    }

    /** `community.lexicon.location.hthree`. */
    @Immutable
    @Serializable
    data class HThree(val value: String, val name: String? = null, @SerialName($$"$type") val type: String = Nsid.LOCATION_HTHREE) :
        CalendarLocation

    @Immutable data class Unknown(val json: JsonObject) : CalendarLocation
}

internal object CalendarLocationSerializer : OpenUnionSerializer<CalendarLocation>("CalendarLocation") {
    override fun memberFor(type: String?) =
        when (type) {
            CalendarUri.TYPE -> CalendarLocation.Uri.serializer()
            Nsid.LOCATION_ADDRESS -> CalendarLocation.Address.serializer()
            Nsid.LOCATION_FSQ -> CalendarLocation.Fsq.serializer()
            Nsid.LOCATION_GEO -> CalendarLocation.Geo.serializer()
            Nsid.LOCATION_HTHREE -> CalendarLocation.HThree.serializer()
            else -> null
        }

    override fun unknown(json: JsonObject) = CalendarLocation.Unknown(json)

    override fun encode(encoder: JsonEncoder, value: CalendarLocation) =
        when (value) {
            is CalendarLocation.Uri -> encoder.encodeSerializableValue(CalendarLocation.Uri.serializer(), value)
            is CalendarLocation.Address -> encoder.encodeSerializableValue(CalendarLocation.Address.serializer(), value)
            is CalendarLocation.Fsq -> encoder.encodeSerializableValue(CalendarLocation.Fsq.serializer(), value)
            is CalendarLocation.Geo -> encoder.encodeSerializableValue(CalendarLocation.Geo.serializer(), value)
            is CalendarLocation.HThree -> encoder.encodeSerializableValue(CalendarLocation.HThree.serializer(), value)
            is CalendarLocation.Unknown -> encoder.encodeJsonElement(value.json)
        }
}

private val EMPTY = JsonObject(emptyMap())

/**
 * A record that keeps the fields its class doesn't declare: decoding puts them in the value ([withUnknown]) and encoding writes them back
 * beside the known ones, which win a clash. [known] is the class's generated serializer.
 */
internal abstract class KeepUnknownFieldsSerializer<T : Any>(private val known: KSerializer<T>) : KSerializer<T> {
    override val descriptor: SerialDescriptor = known.descriptor

    private val names: Set<String> by lazy { (0 until descriptor.elementsCount).mapTo(mutableSetOf()) { descriptor.getElementName(it) } }

    protected abstract fun unknownOf(value: T): JsonObject

    protected abstract fun withUnknown(value: T, unknown: JsonObject): T

    override fun deserialize(decoder: Decoder): T {
        val json = decoder as? JsonDecoder ?: throw SerializationException("$descriptor decodes only from JSON")
        val element = json.decodeJsonElement() as? JsonObject ?: throw SerializationException("$descriptor must be an object")
        val value = json.json.decodeFromJsonElement(known, element)
        val unknown = element.filterKeys { it !in names }
        return if (unknown.isEmpty()) value else withUnknown(value, JsonObject(unknown))
    }

    override fun serialize(encoder: Encoder, value: T) {
        val json = encoder as? JsonEncoder ?: throw SerializationException("$descriptor encodes only to JSON")
        val written = json.json.encodeToJsonElement(known, value).jsonObject
        json.encodeJsonElement(JsonObject(unknownOf(value) + written))
    }
}
