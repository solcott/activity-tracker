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

    private fun written(space: String, vararg collections: String) =
        listOf(space) + collections.map { "collection=$it" } + listOf("action=read", "action=create", "action=update", "action=delete")

    private fun managed(space: String) = listOf(space, "action=read", "manage=create", "manage=update")

    @Test
    fun clubScopeIsUnchanged() {
        assertEquals(
            listOf(
                listOf("atproto"),
                listOf("include:org.atgrp.authManageAdmin"),
                written("space:app.activitytracker.space.club", "app.activitytracker.club.profile"),
                written("space:app.activitytracker.space.club", "app.activitytracker.club.stewardshipApplication"),
                written("space:app.activitytracker.space.club", "app.activitytracker.club.goal"),
                managed("space:app.activitytracker.space.club"),
                written("space:app.activitytracker.space.clubDiscussion", "app.activitytracker.club.pin"),
                written("space:app.activitytracker.space.clubDiscussion", "com.atproto.label.record"),
                managed("space:app.activitytracker.space.clubDiscussion"),
                written(
                    "space:community.lexicon.calendar.collection",
                    "community.lexicon.calendar.event",
                    "app.activitytracker.club.eventDetails",
                ),
                written("space:community.lexicon.calendar.collection", "com.atproto.label.record"),
                managed("space:community.lexicon.calendar.collection"),
                written("space:app.activitytracker.space.clubTrails", "app.activitytracker.club.trailUpdate"),
                managed("space:app.activitytracker.space.clubTrails"),
                listOf("repo:app.activitytracker.actor.vouch", "action=create", "action=update", "action=delete"),
                listOf("blob:image/*"),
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
