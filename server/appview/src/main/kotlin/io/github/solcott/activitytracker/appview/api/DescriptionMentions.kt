package io.github.solcott.activitytracker.appview.api

import io.github.solcott.activitytracker.appview.index.storedFacets
import io.github.solcott.activitytracker.lexicon.AtUri
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.ActivityRecord
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet
import org.jetbrains.exposed.v1.jdbc.JdbcTransaction

/** The mentions [viewer] is served in the descriptions of [records], activities' by their URIs. */
internal fun JdbcTransaction.descriptionMentions(records: Map<String, ActivityRecord>, viewer: Did?): Map<String, List<RichTextFacet>> =
    servedMentions(
        records
            .filterValues { it.descriptionFacets != null }
            .mapValues { (uri, record) ->
                WrittenText(AtUri(uri).authority, record.description.orEmpty(), storedFacets(record.descriptionFacets))
            },
        viewer,
    )

/**
 * The record as an activity's view carries it to [viewer]: every view's goes through this one place. The mentions it holds as written go to
 * its [author] alone, who edits them; anyone else gets only those judged for them, beside it ([descriptionMentions]).
 */
internal fun ActivityRecord.servedTo(viewer: Did?, author: String): ActivityRecord =
    if (viewer?.value == author || descriptionFacets == null) this else copy(descriptionFacets = null)
