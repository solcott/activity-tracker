package io.github.solcott.activitytracker.lexicon.app

// Helpers beside the generated DiveType constants (feed.defs#diveType): a cave or cavern dive site is an overhead site
// (sites/site-records).

/** Whether [type] is an overhead type: a cave or a cavern. An unknown value isn't. */
fun DiveType.isOverhead(type: String?): Boolean = type == DiveType.CAVE || type == DiveType.CAVERN

/**
 * The site's overhead dive type, `cave` or `cavern`, read only on a dive site: null for another kind, for no type, and for a type this
 * build doesn't know.
 */
val SiteRecord.overheadType: String?
    get() = diveType.takeIf { kind == SiteKind.DIVE && DiveType.isOverhead(it) }
