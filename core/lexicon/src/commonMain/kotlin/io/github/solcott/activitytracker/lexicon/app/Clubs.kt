package io.github.solcott.activitytracker.lexicon.app

import androidx.compose.runtime.Immutable
import io.github.solcott.activitytracker.lexicon.Did
import io.github.solcott.activitytracker.lexicon.Handle
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.XrpcProcedure
import io.github.solcott.activitytracker.lexicon.XrpcQuery
import io.github.solcott.activitytracker.lexicon.atproto.BlobRef
import kotlin.time.Instant
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

/*
 * Clubs (`app.activitytracker.club.*`), built on Atmosphere Groups (`lexicon.atgrp`): a club's name, description, avatar, website and
 * join policy are its `org.atgrp.about` and `config`; what's ours is its [ClubProfileRecord] and the AppView's views.
 */

/** Known values of [ClubProfileRecord.kind]. An open string: absent or unknown reads as [CLUB]. */
object ClubKind {
    const val CLUB = "club"
    /** A trail organization or other local group (add-trail-stewards). */
    const val ORGANIZATION = "organization"

    /** [kind] as a reader treats it. */
    fun of(kind: String?): String = if (kind == ORGANIZATION) ORGANIZATION else CLUB
}

/** Known values of [ClubViewBasic.visibility]: who can find the club. */
object ClubVisibility {
    /** Its meta is public, and it's in search. */
    const val PUBLIC = "public"
    /** Its meta is public, but it opens only from a link. */
    const val UNLISTED = "unlisted"
    /** Only its members and invitees see it. */
    const val PRIVATE = "private"
}

/** Known values of [ClubView.memberListVisibility]. */
object ClubMemberListVisibility {
    const val ANYONE = "anyone"
    const val MEMBERS = "members"
}

/** Known values of [ClubViewBasic.access]: how much of the club the AppView reads. */
object ClubAccess {
    /** With its `app` role: meta, members and the club space. */
    const val FULL = "full"
    /** Only a publicly readable meta: no members, not in search. */
    const val LIMITED = "limited"
    /** Nothing. */
    const val UNAVAILABLE = "unavailable"
}

/** The role keys clubs made here start with (design D2). Other apps' clubs may name others. */
object ClubRole {
    const val OWNER = "owner"
    const val ADMIN = "admin"
    const val MODERATOR = "moderator"
    /** Every membership holds it; the default for those who join. */
    const val MEMBER = "member"
    /** The AppView's reader role: never shown as a member. */
    const val APP = "app"

    /** The roles that open Manage club. */
    val MANAGERS: Set<String> = setOf(OWNER, ADMIN, MODERATOR)
}

/** `app.activitytracker.club.defs#place`: a club's home, rounded to about 1 km. */
@Immutable
@Serializable
data class ClubPlace(
    /** Latitude in 1e-7 degrees, rounded to 0.01 degrees. */
    val lat: Int,
    /** Longitude in 1e-7 degrees, rounded to 0.01 degrees. */
    val lng: Int,
    /** Such as "Draper, Utah"; at most 64 graphemes. */
    val name: String,
)

/** `app.activitytracker.club.defs#area`: the box a club rides in, in 1e-7 degrees. */
@Immutable @Serializable data class ClubArea(val minLat: Int, val minLng: Int, val maxLat: Int, val maxLng: Int)

/** `app.activitytracker.club.profile`, written as the club in its [Nsid.SPACE_CLUB] space. Key `self`. */
@Immutable
@Serializable
data class ClubProfileRecord(
    /** [SegmentSportGroup] values, one to ten; an open string. */
    val sports: List<String>,
    val createdAt: Instant,
    val homeLocation: ClubPlace? = null,
    val homeArea: ClubArea? = null,
    /** PNG, JPEG or WebP, at most 2 MB. */
    val cover: BlobRef? = null,
    /** A [ClubKind] value. */
    val kind: String? = null,
    /** Left out of search though its meta is public (Unlisted). Absent means `false`. */
    val unlisted: Boolean? = null,
    @SerialName("\$type") val type: String = Nsid.CLUB_PROFILE,
) {
    companion object {
        const val MIN_SPORTS = 1
        const val MAX_SPORTS = 10
        /** [ClubPlace.name]'s `maxGraphemes`. */
        const val MAX_PLACE_NAME = 64
    }
}

/** `app.activitytracker.club.defs#viewerState`: the viewer's standing, as far as the AppView has synced it. */
@Immutable
@Serializable
data class ClubViewerState(
    /** Both their membership and their confirmation are there. */
    val member: Boolean,
    /** [ClubRole] keys of their membership. */
    val roles: List<String>,
    /** The club wrote their membership but their confirmation is missing, so the client writes it. */
    val unconfirmed: Boolean? = null,
)

/** `app.activitytracker.club.defs#clubViewBasic`: what a club row shows. */
@Immutable
@Serializable
data class ClubViewBasic(
    val did: Did,
    val handle: Handle,
    val displayName: String,
    /** Empty when the club has no [ClubProfileRecord]. */
    val sports: List<String>,
    /** A [ClubKind] value. */
    val kind: String,
    /** An `org.atgrp` join policy; unknown means invite. */
    val joinPolicy: String,
    /** A [ClubVisibility] value. */
    val visibility: String,
    /** Confirmed members, never the AppView. */
    val memberCount: Int,
    /** A [ClubAccess] value. */
    val access: String,
    val avatar: String? = null,
    val homeLocation: ClubPlace? = null,
    /** Meters from the point searched near, when ranked by distance. */
    val distance: Int? = null,
    val viewer: ClubViewerState? = null,
)

/** `app.activitytracker.club.defs#rule`. */
@Immutable
@Serializable
data class ClubRuleView(
    /** The `org.atgrp.rule`'s space record URI, which reports cite. */
    val uri: String,
    val title: String,
    val text: String,
)

/** `app.activitytracker.club.defs#clubView`: a club page. */
@Immutable
@Serializable
data class ClubView(
    val basic: ClubViewBasic,
    /** A [ClubMemberListVisibility] value. */
    val memberListVisibility: String,
    /** In order; empty when the viewer may not read the members space. */
    val rules: List<ClubRuleView>,
    val description: String? = null,
    val website: String? = null,
    /** URL of the cover photo. */
    val cover: String? = null,
    val homeArea: ClubArea? = null,
)

/** `app.activitytracker.club.defs#memberView`. */
@Immutable
@Serializable
data class ClubMemberView(
    val actor: ProfileViewBasic,
    /** [ClubRole] keys; clients label only owner, admin and moderator. */
    val roles: List<String>,
)

/** A club page as the viewer may see it. `ClubNotFound` when the AppView has never heard of it. */
object GetClub {
    @Serializable
    data class Params(
        /** The club's handle or DID. */
        val club: String,
    )

    @Serializable data class Output(val club: ClubView)

    val method = XrpcQuery(Nsid.CLUB_GET_CLUB, Params.serializer(), Output.serializer())

    /** The error for a club the AppView has never heard of. */
    const val NOT_FOUND = "ClubNotFound"
}

/** The viewer's own clubs, most recently joined first. */
object GetClubs {
    @Serializable data class Params(val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val clubs: List<ClubViewBasic>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.CLUB_GET_CLUBS, Params.serializer(), Output.serializer())
}

/** Rows for the clubs named, such as those behind the invites in the viewer's own inbox. Unknown clubs are left out. */
object GetClubViews {
    const val MAX_CLUBS = 25

    @Serializable data class Params(val clubs: List<Did>)

    @Serializable data class Output(val clubs: List<ClubViewBasic>)

    val method = XrpcQuery(Nsid.CLUB_GET_CLUB_VIEWS, Params.serializer(), Output.serializer())
}

/** Public clubs: by name or handle, sport, and distance from a point. */
object SearchClubs {
    /** The lexicon's `maxLength` for [Params.q]. */
    const val MAX_QUERY_LENGTH = 100

    @Serializable
    data class Params(
        val q: String? = null,
        /** Any one of these sport groups. */
        val sports: List<String>? = null,
        /** 1e-7 degrees; with [lng], ranks nearest first. */
        val lat: Int? = null,
        /** 1e-7 degrees. */
        val lng: Int? = null,
        val limit: Int? = null,
        val cursor: String? = null,
    )

    @Serializable data class Output(val clubs: List<ClubViewBasic>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.CLUB_SEARCH_CLUBS, Params.serializer(), Output.serializer())
}

/** A club's confirmed members, to a viewer its members space admits (`NotAllowed` otherwise). */
object GetMembers {
    /** [actors]: only those of these athletes who are members, at most [MAX_ACTORS]. */
    @Serializable data class Params(val club: Did, val limit: Int? = null, val cursor: String? = null, val actors: List<Did>? = null)

    @Serializable data class Output(val members: List<ClubMemberView>, val cursor: String? = null)

    /** [Params.actors]' `maxLength`. */
    const val MAX_ACTORS = 25

    val method = XrpcQuery(Nsid.CLUB_GET_MEMBERS, Params.serializer(), Output.serializer())
}

/**
 * A club's feed (clubs/club-feed): its confirmed members' activities the viewer may already see, newest first by start time, less those
 * kept off club feeds. `NotAllowed` to a viewer the club's members space doesn't admit.
 */
object GetClubFeed {
    @Serializable data class Params(val club: Did, val limit: Int? = null, val cursor: String? = null)

    @Serializable data class Output(val activities: List<ActivityView>, val cursor: String? = null)

    val method = XrpcQuery(Nsid.CLUB_GET_CLUB_FEED, Params.serializer(), Output.serializer())
}

/** A club exists or changed, so the AppView syncs it and asks to join as a reader. Harmless to repeat. */
object NotifyClub {
    /** [join]: ask to join [club] again, as when an owner turns the app's access back on; otherwise only a club new to the AppView. */
    @Serializable data class Input(val club: Did, val join: Boolean? = null)

    val method = XrpcProcedure(Nsid.CLUB_NOTIFY_CLUB, Input.serializer(), JsonObject.serializer())
}

/** `app.activitytracker.place.searchPlaces#placeView`: a place a geocoder found. */
@Immutable
@Serializable
data class PlaceView(
    /** Such as "Draper, Utah". */
    val name: String,
    /** 1e-7 degrees. */
    val lat: Int,
    /** 1e-7 degrees. */
    val lng: Int,
    val area: ClubArea? = null,
)

/** Places by name, for a club's home (design D10): asked of the AppView's geocoder, never of one directly. */
object SearchPlaces {
    const val MIN_QUERY_LENGTH = 2
    const val MAX_QUERY_LENGTH = 100
    const val MAX_LIMIT = 10

    /** No geocoder is configured, or it didn't answer. */
    const val UNAVAILABLE = "PlaceSearchUnavailable"

    @Serializable data class Params(val q: String, val limit: Int? = null)

    @Serializable data class Output(val places: List<PlaceView>, val attribution: String)

    val method = XrpcQuery(Nsid.PLACE_SEARCH_PLACES, Params.serializer(), Output.serializer())
}
