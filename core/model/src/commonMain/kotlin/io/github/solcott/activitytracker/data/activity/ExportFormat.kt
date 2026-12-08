package io.github.solcott.activitytracker.data.activity

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.location.Gpx

/** A file format an activity exports as. */
enum class ExportFormat(val extension: String, val mimeType: String) {
    GPX("gpx", Gpx.MIME_TYPE),
    TCX("tcx", "application/vnd.garmin.tcx+xml"),
    FIT("fit", "application/vnd.ant.fit"),
    /** Dives only. Share targets know `application/xml`; logbook apps go by the `.uddf` extension. */
    UDDF("uddf", "application/xml"),
}

/** An exported file waiting to be handed to the platform. Equal by name, type and the very same bytes, so it's cheap to compare. */
@Immutable
class ExportedFile(val name: String, val mimeType: String, val bytes: ByteArray) {
    override fun equals(other: Any?): Boolean =
        other is ExportedFile && other.name == name && other.mimeType == mimeType && other.bytes === bytes

    override fun hashCode(): Int = name.hashCode() * HASH_PRIME + mimeType.hashCode()

    override fun toString(): String = "ExportedFile($name, $mimeType, ${bytes.size} bytes)"

    private companion object {
        const val HASH_PRIME = 31
    }
}
