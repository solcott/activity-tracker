package io.github.solcott.activitytracker.lexicon

import io.github.solcott.activitytracker.lexicon.atgrp.ASSIGN_ALL
import io.github.solcott.activitytracker.lexicon.atgrp.AboutRecord
import io.github.solcott.activitytracker.lexicon.atgrp.ConfigRecord
import io.github.solcott.activitytracker.lexicon.atgrp.ConfirmationRecord
import io.github.solcott.activitytracker.lexicon.atgrp.DeclarationRecord
import io.github.solcott.activitytracker.lexicon.atgrp.InviteRecord
import io.github.solcott.activitytracker.lexicon.atgrp.JoinPolicy
import io.github.solcott.activitytracker.lexicon.atgrp.MembershipRecord
import io.github.solcott.activitytracker.lexicon.atgrp.RedeemInviteCode
import io.github.solcott.activitytracker.lexicon.atgrp.RequestJoin
import io.github.solcott.activitytracker.lexicon.atgrp.RoleRecord
import io.github.solcott.activitytracker.lexicon.atgrp.RuleRecord
import io.github.solcott.activitytracker.lexicon.atgrp.SpaceIndexRecord
import io.github.solcott.activitytracker.lexicon.atgrp.SpacePolicy
import io.github.solcott.activitytracker.lexicon.atproto.SpaceUri
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.time.Instant
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class AtgrpSerializationTest {
    private val at = Instant.parse("2026-12-01T10:00:00Z")

    private fun <T> roundTrips(serializer: KSerializer<T>, value: T, type: String?) {
        val json = AtJson.encodeToJsonElement(serializer, value).jsonObject
        assertEquals(type, json["\$type"]?.jsonPrimitive?.content)
        assertEquals(value, AtJson.decodeFromJsonElement(serializer, json))
    }

    @Test
    fun recordsRoundTripWithTheirTypes() {
        roundTrips(AboutRecord.serializer(), AboutRecord("Lone Peak Riders", website = "https://lonepeak.example"), "org.atgrp.about")
        roundTrips(ConfigRecord.serializer(), ConfigRecord(JoinPolicy.APPROVAL), "org.atgrp.config")
        roundTrips(DeclarationRecord.serializer(), DeclarationRecord(), "org.atgrp.declaration")
        roundTrips(MembershipRecord.serializer(), MembershipRecord(listOf("owner"), createdAt = at), "org.atgrp.membership")
        roundTrips(ConfirmationRecord.serializer(), ConfirmationRecord(at), "org.atgrp.confirmation")
        roundTrips(
            RoleRecord.serializer(),
            RoleRecord(displayName = "Admin", permissions = listOf("include:org.atgrp.authManageBasic"), canAssign = listOf("member")),
            "org.atgrp.role",
        )
        roundTrips(RuleRecord.serializer(), RuleRecord("Be kind", text = "No drops on no-drop rides.", order = 0), "org.atgrp.rule")
        roundTrips(
            SpaceIndexRecord.serializer(),
            SpaceIndexRecord(SpaceUri.of(Did("did:plc:club"), "org.atgrp.members", "self"), createdAt = at),
            "org.atgrp.space",
        )
        roundTrips(InviteRecord.serializer(), InviteRecord(at, expiresAt = at, message = "Come ride"), "org.atgrp.invite")
    }

    @Test
    fun omitsAbsentOptionalsAndKeepsUnknownJoinPolicies() {
        val role = AtJson.encodeToString(RoleRecord.serializer(), RoleRecord())
        assertFalse("canAssign" in role, role)
        assertFalse("default" in role, role)
        val config = AtJson.decodeFromString(ConfigRecord.serializer(), """{"${'$'}type":"org.atgrp.config","joinPolicy":"lottery"}""")
        assertEquals("lottery", config.joinPolicy)
    }

    @Test
    fun ignoresFieldsNewerHostsAdd() {
        val role =
            AtJson.decodeFromString(
                RoleRecord.serializer(),
                """{"${'$'}type":"org.atgrp.role","canAssign":["*"],"bot":false}""",
            )
        assertEquals(listOf(RoleRecord.ASSIGN_ALL), role.canAssign)
    }

    @Test
    fun policyAndRequestJoinMatchTheWire() {
        val policy =
            SpacePolicy(
                grants = listOf(SpacePolicy.Grant("member", read = true), SpacePolicy.Grant("app", read = true)),
                publicRead = true,
            )
        assertEquals(
            """{"grants":[{"role":"member","read":true},{"role":"app","read":true}],"publicRead":true}""",
            AtJson.encodeToString(SpacePolicy.serializer(), policy),
        )
        val output =
            AtJson.decodeFromString(
                RequestJoin.Output.serializer(),
                """{"status":"pending","request":{"member":"did:plc:bob","createdAt":"2026-12-01T10:00:00Z"}}""",
            )
        assertEquals(RequestJoin.Status.PENDING, output.status)
        assertEquals(Did("did:plc:bob"), output.request?.member)
    }

    @Test
    fun anAdmittedJoinNamesTheMembershipByItsSpaceUri() {
        // What group-host 0.8.0 answers an open club's join: the membership's URI is a space record URI, not an at:// one.
        val uri = "at:space/did:plc:club/org.atgrp.members/self/did:plc:club/org.atgrp.membership/did:plc:bob"
        val output =
            AtJson.decodeFromString(
                RequestJoin.Output.serializer(),
                """{"status":"admitted","membership":{"uri":"$uri","cid":"bafyreih4dbthqvcq"}}""",
            )
        assertEquals(RequestJoin.Status.ADMITTED, output.status)
        assertEquals(uri, output.membership?.uri)
    }

    @Test
    fun redeemingAnInviteCodeSendsOnlyTheCode() {
        // group-host 0.10.0's redeemInviteCode: the host admits the caller as a founder and answers an empty object.
        assertEquals(
            """{"code":"clubs-example-com-k3j9x-a8q2m"}""",
            AtJson.encodeToString(RedeemInviteCode.Input.serializer(), RedeemInviteCode.Input("clubs-example-com-k3j9x-a8q2m")),
        )
        assertEquals("org.atgrp.internal.redeemInviteCode", RedeemInviteCode.method.nsid)
    }
}
