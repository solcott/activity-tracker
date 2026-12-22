package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.app.AppScopes
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The exact scopes the app signs in with, one grant per line: moving them (dev/module-boundaries) left them unchanged, and a change to one
 * (oauth-permission-sets) shows here as a diff.
 */
class AppScopesTest {
    @Test
    fun clubDiscussionScopeIsUnchanged() {
        assertEquals(
            listOf(
                listOf(
                    "space:app.activitytracker.space.clubDiscussion",
                    "authority=*",
                    "collection=app.activitytracker.club.thread",
                    "collection=app.activitytracker.feed.comment",
                    "collection=app.activitytracker.feed.like",
                    "action=read",
                    "action=create",
                    "action=update",
                    "action=delete",
                ),
            ),
            grants(AppScopes.CLUB_DISCUSSION_SCOPE),
        )
    }

    @Test
    fun clubEventsScopeIsUnchanged() {
        assertEquals(
            listOf(
                listOf(
                    "space:community.lexicon.calendar.collection",
                    "authority=*",
                    "collection=community.lexicon.calendar.rsvp",
                    "collection=app.activitytracker.club.rsvpDetails",
                    "action=read",
                    "action=create",
                    "action=update",
                    "action=delete",
                ),
            ),
            grants(AppScopes.CLUB_EVENTS_SCOPE),
        )
    }

    @Test
    fun defaultScopeIsUnchanged() {
        assertEquals(
            listOf(
                listOf("atproto"),
                listOf("transition:generic"),
                listOf("include:org.atgrp.authParticipate"),
                listOf(
                    "space:app.activitytracker.space.clubDiscussion",
                    "authority=*",
                    "collection=app.activitytracker.club.thread",
                    "collection=app.activitytracker.feed.comment",
                    "collection=app.activitytracker.feed.like",
                    "action=read",
                    "action=create",
                    "action=update",
                    "action=delete",
                ),
                listOf(
                    "space:community.lexicon.calendar.collection",
                    "authority=*",
                    "collection=community.lexicon.calendar.rsvp",
                    "collection=app.activitytracker.club.rsvpDetails",
                    "action=read",
                    "action=create",
                    "action=update",
                    "action=delete",
                ),
                listOf(
                    "space:app.activitytracker.space.athlete",
                    "authority=*",
                    "action=read",
                    "action=read_self",
                    "action=create",
                    "action=update",
                    "action=delete",
                    "manage=create",
                    "manage=update",
                    "manage=delete",
                ),
            ),
            grants(AppScopes.DEFAULT_SCOPE),
        )
    }

    @Test
    fun clubScopeIsUnchanged() {
        assertEquals(
            listOf(
                listOf("atproto"),
                listOf("include:org.atgrp.authManageAdmin"),
                listOf(
                    "space:app.activitytracker.space.club",
                    "collection=app.activitytracker.club.profile",
                    "collection=app.activitytracker.club.stewardshipApplication",
                    "collection=app.activitytracker.club.goal",
                    "action=read",
                    "action=create",
                    "action=update",
                    "action=delete",
                    "manage=create",
                    "manage=update",
                ),
                listOf(
                    "space:app.activitytracker.space.clubDiscussion",
                    "collection=app.activitytracker.club.pin",
                    "collection=com.atproto.label.record",
                    "action=read",
                    "action=create",
                    "action=update",
                    "action=delete",
                    "manage=create",
                    "manage=update",
                ),
                listOf(
                    "space:community.lexicon.calendar.collection",
                    "collection=community.lexicon.calendar.event",
                    "collection=app.activitytracker.club.eventDetails",
                    "collection=com.atproto.label.record",
                    "action=read",
                    "action=create",
                    "action=update",
                    "action=delete",
                    "manage=create",
                    "manage=update",
                ),
                listOf(
                    "space:app.activitytracker.space.clubTrails",
                    "collection=app.activitytracker.club.trailUpdate",
                    "action=read",
                    "action=create",
                    "action=update",
                    "action=delete",
                    "manage=create",
                    "manage=update",
                ),
                listOf("repo:app.activitytracker.actor.vouch", "action=create", "action=update", "action=delete"),
                listOf(
                    "rpc:app.activitytracker.club.notifyClub",
                    "aud=*",
                ),
            ),
            grants(AppScopes.CLUB_SCOPE),
        )
    }

    @Test
    fun declaredScopeIsEveryGrantOnce() {
        assertEquals(
            (AppScopes.DEFAULT_SCOPE.split(' ') + AppScopes.CLUB_SCOPE.split(' ')).distinct(),
            AppScopes.DECLARED_SCOPE.split(' '),
        )
    }

    /** Each grant of [scope] as its resource and parameters, so a changed parameter shows as one line. */
    private fun grants(scope: String): List<List<String>> = scope.split(' ').map { it.split('?', '&') }
}
