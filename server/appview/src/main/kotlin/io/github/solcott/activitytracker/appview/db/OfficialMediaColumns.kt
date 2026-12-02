package io.github.solcott.activitytracker.appview.db

import io.github.solcott.activitytracker.lexicon.app.OfficialPhoto
import io.github.solcott.activitytracker.lexicon.app.OfficialText
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.statements.UpdateBuilder

/**
 * An official description and photo (segments/path-media) as a table holds them, with their credit: the photo's blob CID (never its bytes),
 * alt and size. [Paths] holds one per path and [PathSectionMedia] one per section; both are written with [write] and read with [textOf] and
 * [photoOf], so the two can't drift.
 */
class OfficialMediaColumns(table: Table) {
    val description: Column<String?>
    val descriptionAttribution: Column<String?>
    val descriptionLicense: Column<String?>
    val photoCid: Column<String?>
    val photoAlt: Column<String?>
    val photoWidth: Column<Int?>
    val photoHeight: Column<Int?>
    val photoAttribution: Column<String?>
    val photoLicense: Column<String?>

    init {
        with(table) {
            description = text("description").nullable()
            descriptionAttribution = varchar("description_attribution", MAX_ATTRIBUTION).nullable()
            descriptionLicense = varchar("description_license", MAX_LICENSE).nullable()
            photoCid = varchar("photo_cid", MAX_CID).nullable()
            photoAlt = varchar("photo_alt", MAX_ATTRIBUTION).nullable()
            photoWidth = integer("photo_width").nullable()
            photoHeight = integer("photo_height").nullable()
            photoAttribution = varchar("photo_attribution", MAX_ATTRIBUTION).nullable()
            photoLicense = varchar("photo_license", MAX_LICENSE).nullable()
        }
    }

    /** Writes an already validated [description] and [photo] into [row]; null clears either. */
    fun write(row: UpdateBuilder<*>, description: OfficialText?, photo: OfficialPhoto?) {
        row[this.description] = description?.text
        row[descriptionAttribution] = description?.attribution
        row[descriptionLicense] = description?.license
        row[photoCid] = photo?.image?.ref?.link
        row[photoAlt] = photo?.alt
        row[photoWidth] = photo?.aspectRatio?.width
        row[photoHeight] = photo?.aspectRatio?.height
        row[photoAttribution] = photo?.attribution
        row[photoLicense] = photo?.license
    }

    /** [row]'s description, with its credit; null without text or attribution. */
    fun textOf(row: ResultRow): StoredOfficialText? {
        val text = row[description]
        val attribution = row[descriptionAttribution]
        return if (text == null || attribution == null) null else StoredOfficialText(text, attribution, row[descriptionLicense].orEmpty())
    }

    /** [row]'s photo, with its credit; null without a CID or attribution. */
    fun photoOf(row: ResultRow): StoredOfficialPhoto? {
        val cid = row[photoCid]
        val attribution = row[photoAttribution]
        if (cid == null || attribution == null) return null
        return StoredOfficialPhoto(cid, row[photoAlt], row[photoWidth], row[photoHeight], attribution, row[photoLicense].orEmpty())
    }

    private companion object {
        const val MAX_ATTRIBUTION = 1000
        const val MAX_LICENSE = 64
        const val MAX_CID = 255
    }
}

/** An official description as stored: its [text] and credit. */
data class StoredOfficialText(val text: String, val attribution: String, val license: String)

/** An official photo as stored: its blob [cid], [alt], size when known, and credit. */
data class StoredOfficialPhoto(
    val cid: String,
    val alt: String?,
    val width: Int?,
    val height: Int?,
    val attribution: String,
    val license: String,
)
