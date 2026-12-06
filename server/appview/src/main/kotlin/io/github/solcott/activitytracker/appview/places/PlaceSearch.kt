package io.github.solcott.activitytracker.appview.places

import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.app.ClubArea
import io.github.solcott.activitytracker.lexicon.app.PlaceView
import io.github.solcott.activitytracker.location.toE7
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.isSuccess
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * A geocoder the AppView asks on the client's behalf (openspec add-clubs-core design D10), so no client ever calls one: it sees the
 * AppView's address and the typed text only. Each answers places in one country.
 */
interface PlaceSearch {
    /** The credit its data needs wherever a name it found shows. */
    val attribution: String

    /** Up to [limit] places matching [query], best first; throws [PlaceSearchFailed] when the geocoder doesn't answer. */
    suspend fun search(query: String, limit: Int): List<PlaceView>
}

/** The geocoder didn't answer, or answered something unreadable. */
class PlaceSearchFailed(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * A self-hosted [Photon](https://github.com/komoot/photon) at [baseUrl] (OpenStreetMap data, ODbL): towns, parks, peaks and the like in
 * [countryCode], never street addresses, each named with its state ("Draper, Utah") and boxed by its extent when Photon has one.
 */
class PhotonPlaceSearch(private val http: HttpClient, baseUrl: String, private val countryCode: String) : PlaceSearch {
    private val api = "${baseUrl.trimEnd('/')}/api"

    override val attribution = OSM_ATTRIBUTION

    override suspend fun search(query: String, limit: Int): List<PlaceView> {
        val body =
            try {
                http
                    .get(api) {
                        parameter("q", query)
                        parameter("limit", limit)
                        parameter("lang", "en")
                        parameter("countrycode", countryCode.uppercase())
                        LAYERS.forEach { parameter("layer", it) }
                    }
                    .takeIf { it.status.isSuccess() }
                    ?.bodyAsText()
            } catch (e: java.io.IOException) {
                throw PlaceSearchFailed("Photon unreachable", e)
            }
        val features = body?.let { runCatching { AtJson.parseToJsonElement(it).jsonObject["features"]?.jsonArray }.getOrNull() }
        return features?.mapNotNull { (it as? JsonObject)?.let(::placeOf) }?.distinctBy { it.name }?.take(limit)
            ?: throw PlaceSearchFailed("Photon answered no places")
    }

    private fun placeOf(feature: JsonObject): PlaceView? {
        val properties = feature["properties"] as? JsonObject
        fun text(key: String) = properties?.get(key)?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
        val name = text("name")
        val point = ((feature["geometry"] as? JsonObject)?.get("coordinates") as? JsonArray)?.numbers()?.takeIf { it.size >= 2 }
        if (name == null || point == null) return null
        val label = listOfNotNull(name, text("city"), text("state")).distinct().joinToString(", ")
        return PlaceView(
            label,
            lat = point[1].toE7(),
            lng = point[0].toE7(),
            area = (properties?.get("extent") as? JsonArray)?.let(::areaOf),
        )
    }

    /** Photon's extent is `[west, north, east, south]`. */
    private fun areaOf(extent: JsonArray): ClubArea? {
        val box = extent.numbers().takeIf { it.size == EXTENT_SIZE } ?: return null
        return ClubArea(minLat = box[SOUTH].toE7(), minLng = box[WEST].toE7(), maxLat = box[NORTH].toE7(), maxLng = box[EAST].toE7())
            .takeIf { it.maxLat > it.minLat && it.maxLng > it.minLng }
    }

    private fun JsonArray.numbers(): List<Double> = mapNotNull { runCatching { it.jsonPrimitive.double }.getOrNull() }

    private companion object {
        const val EXTENT_SIZE = 4
        const val WEST = 0
        const val NORTH = 1
        const val EAST = 2
        const val SOUTH = 3

        /** Places a club rides from; Photon's `house` and `street` layers are addresses. */
        val LAYERS = listOf("city", "district", "locality", "county", "state", "other")
    }
}

const val OSM_ATTRIBUTION = "© OpenStreetMap contributors"
