package io.github.solcott.activitytracker.lexicon.app

/*
 * Clubs (`app.activitytracker.club.*`), built on Atmosphere Groups (`lexicon.atgrp`): a club's name, description, avatar, website and
 * join policy are its `org.atgrp.about` and `config`; what's ours is its [ClubProfileRecord] and the AppView's views. The schema types
 * are generated from `lexicons/app/activitytracker/club/` (dev/lexicon-mirror). What's here is what they can't hold: how a reader takes
 * an open value in, the limits no field states, and the role keys, which no lexicon lists.
 */

/** [kind] as a reader treats it: absent or unknown reads as [ClubKind.CLUB]. */
fun ClubKind.of(kind: String?): String = if (kind == ORGANIZATION) ORGANIZATION else CLUB

/** The role keys clubs made here start with (design D2). Other apps' clubs may name others. */
object ClubRole {
    const val OWNER = "owner"
    const val ADMIN = "admin"
    const val MODERATOR = "moderator"
    /** Every membership holds it; the default for those who join. */
    const val MEMBER = "member"
    /** The AppView's reader role: never shown as a member. */
    const val APP = "app"
    /**
     * A banned member's only role (clubs/club-moderation): it grants nothing, and the kept membership keeps them from joining again. The
     * AppView treats its holder as a non-member.
     */
    const val BANNED = "banned"

    /** The roles that open Manage club. */
    val MANAGERS: Set<String> = setOf(OWNER, ADMIN, MODERATOR)
}

/** The fewest sports a club names. */
val ClubProfileRecord.Companion.MIN_SPORTS: Int
    get() = 1

/** The reason type's longest value, as the AppView stores it. */
val ClubLabelReason.Companion.MAX_REASON_TYPE: Int
    get() = 128

/**
 * The reason from [reasonType] and [rule], blanks dropped and each cut to its limit, or null when neither says anything: how a club writes
 * one and how a reader takes one in.
 */
fun ClubLabelReason.Companion.of(reasonType: String?, rule: String?): ClubLabelReason? {
    val type = reasonType?.trim()?.ifEmpty { null }?.take(MAX_REASON_TYPE)
    val title = rule?.trim()?.ifEmpty { null }?.take(ClubLabelReason.MAX_RULE_LENGTH)
    return if (type == null && title == null) null else ClubLabelReason(reasonType = type, rule = title)
}
