package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.AppScopes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The scopes each sign-in asks for (auth/permission-sets "Broad scopes need a reason"), spelled out here rather than read from [AppScopes],
 * so asking for another, or for more, is a change to this list. A null reason is a scope that isn't [broad].
 */
class ScopeBreadthTest {
    private val athlete =
        mapOf(
            "atproto" to null,
            "include:app.activitytracker.authAthlete?aud=did:web:appview.test%23activity_appview" to null,
            "blob?accept=image/*&accept=application/gzip&accept=application/json&accept=application/xml&accept=application/gpx%2Bxml" +
                "&accept=application/vnd.ant.fit&accept=application/vnd.garmin.tcx%2Bxml&accept=application/octet-stream" to
                "Photos keep the format they were picked in, and a source file may be of no known type.",
            "repo:space.for-my.activity" to "The public mirror of an activity: created, rewritten when it is edited, deleted with it.",
            "repo:community.lexicon.preference.ai" to "The athlete's AI preference: written, changed and taken back from Settings.",
            "include:org.atgrp.authParticipate" to null,
            CLUB_EVENTS to "Any club's events, so any authority: an RSVP is made, changed and withdrawn, in the member's own copy.",
            "rpc?lxm=org.atgrp.internal.provisionGroup&lxm=org.atgrp.internal.deleteGroup&lxm=org.atgrp.internal.listSpaceRecords" +
                "&lxm=org.atgrp.internal.checkGroupHandle&lxm=org.atgrp.internal.updateGroupHandle&aud=*" to
                "The group host differs per club and deployment; the methods are named.",
            "rpc:com.atproto.moderation.createReport?aud=*" to "The labeler a report goes to differs per deployment and per club.",
            "repo:app.bsky.feed.post?action=create&action=delete" to null,
        )

    private val clubEventsHost =
        mapOf(
            "space:community.lexicon.calendar.collection?collection=community.lexicon.calendar.event" +
                "&collection=app.activitytracker.club.eventDetails$EVERY_WRITE" to
                "The club creates, edits and deletes its events; the space is the community calendar's.",
            "space:community.lexicon.calendar.collection?collection=com.atproto.label.record$EVERY_WRITE" to
                "The club labels what is reported in its events, changes a label and takes it back.",
            "space:community.lexicon.calendar.collection$MANAGE" to null,
        )

    private val club =
        mapOf(
            "atproto" to null,
            "include:org.atgrp.authManageAdmin" to null,
            "include:app.activitytracker.authClub" to null,
            "blob:image/*" to CLUB_PHOTOS,
        ) + clubEventsHost

    private val athleteFallback =
        mapOf(
            "atproto" to null,
            "transition:generic" to "Only for a deployment whose namespace doesn't resolve, so its PDS can't read the permission sets.",
            "include:org.atgrp.authParticipate" to null,
            "space:app.activitytracker.space.clubDiscussion?authority=*&collection=app.activitytracker.club.thread" +
                "&collection=app.activitytracker.feed.comment&collection=app.activitytracker.feed.like$EVERY_WRITE" to
                "Any club's discussions, so any authority: the member writes only their own copy.",
            CLUB_EVENTS to "As in the athlete's sign-in with the sets.",
            "space:app.activitytracker.space.athlete?authority=*&action=read&action=read_self&action=create&action=update&action=delete" +
                "&manage=create&manage=update&manage=delete" to
                "Reads other athletes' spaces, each still gated by its own policy; the collections are those the type declares.",
        )

    private val clubFallback =
        mapOf(
            "atproto" to null,
            "include:org.atgrp.authManageAdmin" to null,
            "space:app.activitytracker.space.club?collection=app.activitytracker.club.profile$EVERY_WRITE" to null,
            "space:app.activitytracker.space.club?collection=app.activitytracker.club.stewardshipApplication$EVERY_WRITE" to null,
            "space:app.activitytracker.space.club?collection=app.activitytracker.club.goal$EVERY_WRITE" to null,
            "space:app.activitytracker.space.club$MANAGE" to null,
            "space:app.activitytracker.space.clubDiscussion?collection=app.activitytracker.club.pin$EVERY_WRITE" to null,
            "space:app.activitytracker.space.clubDiscussion?collection=com.atproto.label.record$EVERY_WRITE" to
                "The club labels what is reported in its discussions, changes a label and takes it back.",
            "space:app.activitytracker.space.clubDiscussion$MANAGE" to null,
            "space:app.activitytracker.space.clubTrails?collection=app.activitytracker.club.trailUpdate$EVERY_WRITE" to null,
            "space:app.activitytracker.space.clubTrails$MANAGE" to null,
            "repo:app.activitytracker.actor.vouch?action=create&action=update&action=delete" to null,
            "blob:image/*" to CLUB_PHOTOS,
            "rpc:app.activitytracker.club.notifyClub?aud=*" to "The AppView's DID differs per deployment.",
        ) + clubEventsHost

    @Test
    fun `each sign-in asks for the listed scopes and no other`() {
        val appView = "did:web:appview.test"
        assertListed("athlete", athlete, AppScopes.athlete(appView, permissionSets = true))
        assertListed("club", club, AppScopes.club(permissionSets = true))
        assertListed("athlete without the sets", athleteFallback, AppScopes.athlete(appView, permissionSets = false))
        assertListed("club without the sets", clubFallback, AppScopes.club(permissionSets = false))
    }

    @Test
    fun `a broad scope is listed with its reason, and only a broad one`() {
        for (scopes in listOf(athlete, club, athleteFallback, clubFallback)) {
            val unexplained = scopes.filter { (scope, reason) -> broad(scope) && reason.isNullOrBlank() }.keys
            assertEquals(emptySet(), unexplained, "Broad: name only the kinds of write (`action=`) and names it needs, or give a reason")
            assertEquals(emptySet(), scopes.filter { (scope, reason) -> !broad(scope) && reason != null }.keys, "A reason nothing needs")
        }
    }

    @Test
    fun `broad is a transition scope, a wildcard, or every kind of write on another namespace's collection`() {
        val broad =
            listOf(
                "transition:generic",
                "repo:*",
                "repo:*?action=create",
                "repo:app.bsky.feed.post",
                "repo?collection=app.bsky.feed.post&action=create&action=update&action=delete",
                "rpc:*?aud=did:web:a.test",
                "rpc:a.b.c?aud=*",
                "blob:*/*",
                "space:app.activitytracker.space.club?authority=*&action=read",
            )
        for (scope in broad) assertTrue(broad(scope), scope)
        for (scope in listOf("atproto", "repo:app.bsky.feed.post?action=create", "repo:app.activitytracker.feed.like", "blob:image/webp")) {
            assertFalse(broad(scope), scope)
        }
    }

    private fun assertListed(signIn: String, listed: Map<String, String?>, scope: String) {
        val asked = scope.split(' ').toSet()
        assertEquals(emptySet(), asked - listed.keys, "The $signIn sign-in asks for scopes this list doesn't have")
        assertEquals(emptySet(), listed.keys - asked, "The $signIn sign-in no longer asks for these")
    }

    private fun broad(scope: String): Boolean {
        val resource = scope.substringBefore('?').substringBefore(':')
        val named = scope.substringBefore('?').substringAfter(':', "")
        val params =
            scope.substringAfter('?', "").split('&').filter { '=' in it }.groupBy({ it.substringBefore('=') }, { it.substringAfter('=') })
        val wildcard = '*' in named || params.values.flatten().any { '*' in it }
        val collections = params["collection"].orEmpty() + listOfNotNull(named.takeIf { resource == "repo" && it.isNotEmpty() })
        val everyWrite = params["action"]?.containsAll(listOf("create", "update", "delete")) ?: true
        val foreign = collections.any { !it.startsWith("${Nsid.NAMESPACE}.") }
        return resource == "transition" || wildcard || (foreign && everyWrite)
    }

    private companion object {
        const val CLUB_PHOTOS = "A club's avatar and cover are JPEG, and its trail updates' photos keep the format they were picked in."
        const val EVERY_WRITE = "&action=read&action=create&action=update&action=delete"
        const val MANAGE = "?action=read&manage=create&manage=update"
        const val CLUB_EVENTS =
            "space:community.lexicon.calendar.collection?authority=*&collection=community.lexicon.calendar.rsvp" +
                "&collection=app.activitytracker.club.rsvpDetails$EVERY_WRITE"
    }
}
