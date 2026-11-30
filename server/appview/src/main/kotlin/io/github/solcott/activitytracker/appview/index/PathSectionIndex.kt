package io.github.solcott.activitytracker.appview.index

import io.github.solcott.activitytracker.appview.db.PathSectionMedia
import io.github.solcott.activitytracker.appview.db.PathSectionSegments
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.OfficialPhoto
import io.github.solcott.activitytracker.lexicon.app.OfficialText
import io.github.solcott.activitytracker.lexicon.app.PathRecord
import io.github.solcott.activitytracker.lexicon.app.PathSection
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction
import org.jetbrains.exposed.v1.jdbc.batchInsert
import org.jetbrains.exposed.v1.jdbc.deleteWhere

// Indexing of a `feed.path`'s sections (segments/segment-paths): the importer's segments named after each section of its trail family.

/**
 * Replaces [uri]'s sections with [sections] (segments/segment-paths): each named, its record keys naming segments in [author]'s repo, the
 * importer's. A blank-named section, a key that isn't one, and anything past the lexicon's limits are skipped; a key in two sections stays
 * in the first. Keys naming no indexed segment are stored too, and simply never served. Each section's valid description and photo are kept
 * by its place (segments/path-media); an invalid one drops alone.
 */
internal fun JdbcTransaction.replaceSections(uri: AtUri, author: Did, sections: List<PathSection>) {
    PathSectionSegments.deleteWhere { pathUri eq uri.value }
    PathSectionMedia.deleteWhere { pathUri eq uri.value }
    val rows = linkedMapOf<String, Pair<String, Int>>()
    val media = mutableListOf<Triple<Int, OfficialText?, OfficialPhoto?>>()
    sections.take(PathRecord.MAX_SECTIONS).forEachIndexed { order, section ->
        val name = section.name.trim().takeIf { it.isNotEmpty() }?.take(MAX_NAME_LENGTH) ?: return@forEachIndexed
        val description = section.description?.let(::validDescription)
        val photo = section.photo?.let(::validPhoto)
        if (description != null || photo != null) media += Triple(order, description, photo)
        for (key in section.segments.take(PathSection.MAX_SEGMENTS)) {
            if (!RECORD_KEY.matches(key)) continue
            rows.putIfAbsent("at://${author.value}/${Nsid.FEED_SEGMENT}/$key", name to order)
        }
    }
    PathSectionSegments.batchInsert(rows.entries) { (segment, section) ->
        this[PathSectionSegments.pathUri] = uri.value
        this[PathSectionSegments.segmentUri] = segment
        this[PathSectionSegments.sectionName] = section.first
        this[PathSectionSegments.sectionOrder] = section.second
    }
    PathSectionMedia.batchInsert(media) { (order, description, photo) ->
        this[PathSectionMedia.pathUri] = uri.value
        this[PathSectionMedia.sectionOrder] = order
        this[PathSectionMedia.authorDid] = author.value
        this[PathSectionMedia.description] = description?.text
        this[PathSectionMedia.descriptionAttribution] = description?.attribution
        this[PathSectionMedia.descriptionLicense] = description?.license
        this[PathSectionMedia.photoCid] = photo?.image?.ref?.link
        this[PathSectionMedia.photoAlt] = photo?.alt
        this[PathSectionMedia.photoWidth] = photo?.aspectRatio?.width
        this[PathSectionMedia.photoHeight] = photo?.aspectRatio?.height
        this[PathSectionMedia.photoAttribution] = photo?.attribution
        this[PathSectionMedia.photoLicense] = photo?.license
    }
}

/** An atproto record key: 1 to 512 of its allowed characters, never `.` or `..`. */
private val RECORD_KEY = Regex("""^(?!\.{1,2}$)[A-Za-z0-9._:~-]{1,512}$""")
