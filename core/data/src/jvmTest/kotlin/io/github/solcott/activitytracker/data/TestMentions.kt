package io.github.solcott.activitytracker.data

import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.app.FacetFeature
import io.github.solcott.activitytracker.lexicon.app.RichTextFacet

/** The mention of [who] in the bytes from [start] up to [end] of a text (feed/mentions). */
internal fun mention(start: Int, end: Int, who: Did = Did("did:plc:bob")): RichTextFacet =
    RichTextFacet(RichTextFacet.ByteSlice(byteStart = start, byteEnd = end), listOf(FacetFeature.Mention(who)))
