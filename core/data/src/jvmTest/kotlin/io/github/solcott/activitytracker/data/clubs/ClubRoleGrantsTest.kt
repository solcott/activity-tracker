package io.github.solcott.activitytracker.data.clubs

import io.github.solcott.activitytracker.data.AppSpaceScopes
import io.github.solcott.activitytracker.data.GrantedWrites
import io.github.solcott.activitytracker.lexicon.AtJson
import io.github.solcott.activitytracker.lexicon.Nsid
import io.github.solcott.activitytracker.lexicon.app.AppScopes
import io.github.solcott.activitytracker.lexicon.app.ClubRole
import io.ktor.http.Parameters
import io.ktor.http.parseQueryString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * What each role may write once signed in as the club (clubs/club-hosting "Admins act as the club through a group session"): the club scope
 * as the group host narrows it for the role, over the roles and space policies the app gives a new club.
 *
 * The host keeps or drops a `space:` scope whole (group-host v0.15.0, `oauth_scope.rs`): one with a `manage` only for someone who may do
 * each to spaces of its type, whatever it writes, and any other only where the role writes every collection it names.
 */
class ClubRoleGrantsTest : ClubRepositoryFixture() {
    private val clubSpace = listOf(Nsid.CLUB_PROFILE, Nsid.CLUB_STEWARDSHIP_APPLICATION, Nsid.CLUB_GOAL).map { Nsid.SPACE_CLUB to it }
    private val pins = listOf(Nsid.SPACE_CLUB_DISCUSSION to Nsid.CLUB_PIN)
    private val threadLabels = listOf(Nsid.SPACE_CLUB_DISCUSSION to Nsid.LABEL_RECORD)
    private val events = listOf(Nsid.CALENDAR_EVENT, Nsid.CLUB_EVENT_DETAILS, Nsid.LABEL_RECORD).map { Nsid.SPACE_CLUB_EVENTS to it }
    private val trailUpdates = listOf(Nsid.SPACE_CLUB_TRAILS to Nsid.CLUB_TRAIL_UPDATE)
    private val everything = clubSpace + pins + threadLabels + events + trailUpdates

    private fun bodies(method: String): List<JsonObject> =
        calls.filter { it.second == method }.map { AtJson.parseToJsonElement(it.third).jsonObject }

    private fun JsonObject.permissions() = this["permissions"]?.jsonArray.orEmpty().map { it.jsonPrimitive.content }

    /** The `space:` permissions [role] holds in the club the app just made: its role record's, then each space policy's. */
    private fun permissionsOf(role: String): List<Pair<String, Parameters>> {
        val record =
            bodies("com.atproto.space.putRecord")
                .last { it.str("collection") == Nsid.ATGRP_ROLE && it.str("rkey") == role }
                .getValue("record")
                .jsonObject
        val granted =
            bodies("com.atproto.space.createSpace").flatMap { create ->
                val grants = create.getValue("policy").jsonObject["grants"]?.jsonArray.orEmpty().map { it.jsonObject }
                grants.filter { it.str("role") == role }.flatMap { it.permissions() }
            }
        return (record.permissions() + granted)
            .filter { it.startsWith("space:") }
            .map { it.removePrefix("space:").substringBefore('?') to parseQueryString(it.substringAfter('?', "")) }
    }

    /** The scopes of [requested] the host keeps for [role]. */
    private fun narrowed(role: String, requested: String): String {
        val held = permissionsOf(role)
        fun holds(type: String, name: String, value: String) = held.any { (of, params) ->
            (of == "*" || of == type) && params.getAll(name).orEmpty().any { it == "*" || it == value }
        }
        return requested
            .split(' ')
            .filter { scope ->
                if (!scope.startsWith("space:")) return@filter false
                val type = scope.removePrefix("space:").substringBefore('?')
                val params = parseQueryString(scope.substringAfter('?', ""))
                val manage = params.getAll("manage").orEmpty()
                if (manage.isNotEmpty()) manage.all { holds(type, "manage", it) }
                else params.getAll("collection").orEmpty().all { holds(type, "collection", it) }
            }
            .joinToString(" ")
    }

    private suspend fun makeClubWithTrails() {
        val repository = repository()
        repository.create("https://host.test", draft)
        repository.turnOnTrails(club)
    }

    @Test
    fun eachRoleKeepsEveryWriteItsPoliciesGrantAndNoOther() = runTest {
        makeClubWithTrails()
        val expected =
            mapOf(
                ClubRole.OWNER to everything,
                ClubRole.ADMIN to everything,
                ClubRole.MODERATOR to threadLabels + events,
                ClubRole.STEWARD to trailUpdates,
            )
        for ((role, writes) in expected) {
            val granted = GrantedWrites(narrowed(role, AppScopes.CLUB_SCOPE), club.value)
            for (action in listOf("create", "update", "delete")) {
                val kept = everything.filter { (type, collection) ->
                    granted.covers(collection, action, "at:space/${club.value}/$type/self")
                }
                assertEquals(writes, kept, "$role: $action")
            }
        }
    }

    @Test
    fun onlyOwnersMakeTheClubsSpaces() = runTest {
        makeClubWithTrails()
        val types = everything.map { it.first }.distinct()
        for (role in listOf(ClubRole.OWNER, ClubRole.ADMIN, ClubRole.MODERATOR, ClubRole.STEWARD)) {
            val scope = narrowed(role, AppScopes.CLUB_SCOPE)
            assertEquals(if (role == ClubRole.OWNER) types else emptyList(), types.filter { AppSpaceScopes.canCreate(scope, it) }, role)
        }
    }

    @Test
    fun aScopeAskingForMoreThanTheRoleHasIsLostWhole() = runTest {
        makeClubWithTrails()
        val writes = "action=read&action=create&action=update&action=delete"
        val profile = "space:${Nsid.SPACE_CLUB}?collection=${Nsid.CLUB_PROFILE}&$writes"
        assertEquals(profile, narrowed(ClubRole.ADMIN, "$profile $profile&manage=create&manage=update"))
        val both = "space:${Nsid.SPACE_CLUB_DISCUSSION}?collection=${Nsid.CLUB_PIN}&collection=${Nsid.LABEL_RECORD}&$writes"
        assertEquals("", narrowed(ClubRole.MODERATOR, both))
    }
}
