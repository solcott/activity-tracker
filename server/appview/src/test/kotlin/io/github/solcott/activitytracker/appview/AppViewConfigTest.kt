package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.admin.AdminRole
import io.github.solcott.activitytracker.appview.segments.SegmentNameRules
import io.github.solcott.activitytracker.lexicon.Did
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class AppViewConfigTest {
    @Test
    fun managingAppServiceDefaultsToLocalhostDid() {
        assertEquals("did:web:localhost%3A8081#activitytracker_space", AppViewConfig.fromEnv(emptyMap()).managingAppService)
    }

    @Test
    fun managingAppServiceFollowsPublicUrl() {
        val config = AppViewConfig.fromEnv(mapOf("APPVIEW_PUBLIC_URL" to "https://quick-tunnel.trycloudflare.com"))
        assertEquals("did:web:quick-tunnel.trycloudflare.com#activitytracker_space", config.managingAppService)
    }

    @Test
    fun managingAppServiceFollowsExplicitDid() {
        val config = AppViewConfig.fromEnv(mapOf("APPVIEW_DID" to "did:web:appview.example.com"))
        assertEquals("did:web:appview.example.com#activitytracker_space", config.managingAppService)
    }

    @Test
    fun metricsAreOffUnlessAPortIsSet() {
        val config = AppViewConfig.fromEnv(emptyMap())
        assertEquals(null, config.metricsPort)
        assertEquals("127.0.0.1", config.metricsHost)
    }

    @Test
    fun metricsPortAndHostComeFromTheEnvironment() {
        val config = AppViewConfig.fromEnv(mapOf("METRICS_PORT" to " 9464 ", "METRICS_HOST" to "0.0.0.0"))
        assertEquals(9464, config.metricsPort)
        assertEquals("0.0.0.0", config.metricsHost)
    }

    @Test
    fun metricsAreNeverOnThePublicPort() {
        val error =
            assertFailsWith<IllegalArgumentException> { AppViewConfig.fromEnv(mapOf("APPVIEW_PORT" to "8081", "METRICS_PORT" to "8081")) }
        assertTrue("METRICS_PORT" in error.message.orEmpty())
    }

    @Test
    fun reindexLimitsHaveDefaultsAndReadOverrides() {
        assertEquals(AppViewConfig.ReindexLimits(), AppViewConfig.fromEnv(emptyMap()).reindex)
        val config =
            AppViewConfig.fromEnv(
                mapOf(
                    "REINDEX_MAX_CAR_BYTES" to "1000",
                    "REINDEX_MAX_BLOCKS" to "50",
                    "REINDEX_TIMEOUT" to "5m",
                    "REINDEX_WATCH_GRACE" to "90s",
                    "REINDEX_PARALLELISM" to "40",
                ),
            )
        assertEquals(
            AppViewConfig.ReindexLimits(maxCarBytes = 1000, maxBlocks = 50, timeout = 5.minutes, parallelism = 8, watchGrace = 90.seconds),
            config.reindex,
        )
        // Nonsense falls back to the defaults.
        assertEquals(
            AppViewConfig.ReindexLimits(),
            AppViewConfig.fromEnv(mapOf("REINDEX_TIMEOUT" to "soon", "REINDEX_PARALLELISM" to "0")).reindex,
        )
    }

    @Test
    fun jetstreamRewindMaxDefaultsToADayAndReadsAPositiveDuration() {
        assertEquals(24.hours, AppViewConfig.fromEnv(emptyMap()).jetstreamRewindMax)
        assertEquals(6.hours, AppViewConfig.fromEnv(mapOf("JETSTREAM_REWIND_MAX" to "6h")).jetstreamRewindMax)
        assertEquals(24.hours, AppViewConfig.fromEnv(mapOf("JETSTREAM_REWIND_MAX" to "a while")).jetstreamRewindMax)
        assertEquals(24.hours, AppViewConfig.fromEnv(mapOf("JETSTREAM_REWIND_MAX" to "-1h")).jetstreamRewindMax)
    }

    @Test
    fun signingKeyIsOptional() {
        assertEquals(null, AppViewConfig.fromEnv(emptyMap()).signingKey)
        assertEquals(null, AppViewConfig.fromEnv(mapOf("APPVIEW_SIGNING_KEY" to "  ")).signingKey)
        assertEquals(TEST_SIGNING_KEY, AppViewConfig.fromEnv(mapOf("APPVIEW_SIGNING_KEY" to " $TEST_SIGNING_KEY\n")).signingKey)
    }

    @Test
    fun labelersAreOptional() {
        val none = AppViewConfig.fromEnv(emptyMap())
        assertEquals(null, none.labeler)
        assertEquals(null, none.bskyLabeler)
        assertEquals(null, AppViewConfig.fromEnv(mapOf("LABELER_DID" to " ", "LABELER_URL" to "http://localhost:3010")).labeler)
    }

    @Test
    fun labelersComeFromTheirDidAndUrl() {
        val config =
            AppViewConfig.fromEnv(
                mapOf(
                    "LABELER_DID" to "did:plc:labeler",
                    "LABELER_URL" to "http://localhost:3010/",
                    "BSKY_LABELER_DID" to "did:plc:ar7c4by46qjdydhdevvrndac",
                ),
            )
        assertEquals(AppViewConfig.Labeler("did:plc:labeler", "http://localhost:3010"), config.labeler)
        // No URL: it's resolved from the DID document's #atproto_labeler.
        assertEquals(AppViewConfig.Labeler("did:plc:ar7c4by46qjdydhdevvrndac"), config.bskyLabeler)
    }

    @Test
    fun theTriageAccountNeedsADidAndAnAppPassword() {
        assertEquals(null, AppViewConfig.fromEnv(mapOf("APPVIEW_TRIAGE_DID" to "did:plc:triage")).triage)
        val config =
            AppViewConfig.fromEnv(mapOf("APPVIEW_TRIAGE_DID" to "did:plc:triage", "APPVIEW_TRIAGE_PASSWORD" to "abcd-efgh-ijkl-mnop"))
        assertEquals(AppViewConfig.Triage("did:plc:triage", "abcd-efgh-ijkl-mnop"), config.triage)
        assertEquals("Triage(did:plc:triage)", config.triage.toString(), "the password stays out of logs")
    }

    @Test
    fun segmentActiveAthletesDefaultsToThreeAndIsAtLeastOne() {
        assertEquals(3, AppViewConfig.fromEnv(emptyMap()).segmentActiveAthletes)
        assertEquals(2, AppViewConfig.fromEnv(mapOf("SEGMENT_ACTIVE_ATHLETES" to " 2 ")).segmentActiveAthletes)
        assertEquals(1, AppViewConfig.fromEnv(mapOf("SEGMENT_ACTIVE_ATHLETES" to "0")).segmentActiveAthletes)
        assertEquals(3, AppViewConfig.fromEnv(mapOf("SEGMENT_ACTIVE_ATHLETES" to "")).segmentActiveAthletes)
        assertEquals(3, AppViewConfig.fromEnv(mapOf("SEGMENT_ACTIVE_ATHLETES" to "many")).segmentActiveAthletes)
    }

    @Test
    fun theSegmentImporterIsOptionalAndMustBeADid() {
        assertEquals(null, AppViewConfig.fromEnv(emptyMap()).segmentImporter)
        assertEquals(null, AppViewConfig.fromEnv(mapOf("SEGMENT_IMPORTER_DID" to " ")).segmentImporter)
        assertEquals(null, AppViewConfig.fromEnv(mapOf("SEGMENT_IMPORTER_DID" to "importer.test")).segmentImporter)
        assertEquals(Did("did:plc:importer"), AppViewConfig.fromEnv(mapOf("SEGMENT_IMPORTER_DID" to " did:plc:importer\n")).segmentImporter)
    }

    @Test
    fun segmentJobParallelismDefaultsToOneAndIsAtLeastOne() {
        assertEquals(1, AppViewConfig.fromEnv(emptyMap()).segmentJobParallelism)
        assertEquals(4, AppViewConfig.fromEnv(mapOf("SEGMENT_JOB_PARALLELISM" to " 4 ")).segmentJobParallelism)
        assertEquals(1, AppViewConfig.fromEnv(mapOf("SEGMENT_JOB_PARALLELISM" to "0")).segmentJobParallelism)
        assertEquals(1, AppViewConfig.fromEnv(mapOf("SEGMENT_JOB_PARALLELISM" to "many")).segmentJobParallelism)
    }

    @Test
    fun spaceSyncParallelismIsBounded() {
        fun parallelism(value: String) = AppViewConfig.fromEnv(mapOf("SPACE_SYNC_PARALLELISM" to value)).spaceSyncParallelism
        assertEquals(16, AppViewConfig.fromEnv(emptyMap()).spaceSyncParallelism)
        assertEquals(listOf(8, 1, 64, 16), listOf(" 8 ", "0", "500", "many").map(::parallelism))
    }

    @Test
    fun segmentCandidateRidersDefaultsToThreeAndIsAtLeastOne() {
        assertEquals(3, AppViewConfig.fromEnv(emptyMap()).segmentCandidateRiders)
        assertEquals(5, AppViewConfig.fromEnv(mapOf("SEGMENT_CANDIDATE_RIDERS" to " 5 ")).segmentCandidateRiders)
        assertEquals(1, AppViewConfig.fromEnv(mapOf("SEGMENT_CANDIDATE_RIDERS" to "-2")).segmentCandidateRiders)
        assertEquals(3, AppViewConfig.fromEnv(mapOf("SEGMENT_CANDIDATE_RIDERS" to "")).segmentCandidateRiders)
        assertEquals(3, AppViewConfig.fromEnv(mapOf("SEGMENT_CANDIDATE_RIDERS" to "lots")).segmentCandidateRiders)
    }

    @Test
    fun segmentNameRulesHaveDefaultsAndIgnoreInvalidValues() {
        assertEquals(SegmentNameRules(), AppViewConfig.fromEnv(emptyMap()).segmentNames)
        val custom =
            AppViewConfig.fromEnv(
                    mapOf(
                        "SEGMENT_NAME_PROPOSER_DAYS" to "2",
                        "SEGMENT_NAME_MIN_UP" to " 1 ",
                        "SEGMENT_NAME_RIDER_PERCENT" to "0",
                        "SEGMENT_NAME_MIN_OPEN_DAYS" to "0",
                        "SEGMENT_NAME_REJECT_SCORE" to "-2",
                        "SEGMENT_NAME_EXPIRY_DAYS" to "30",
                        "SEGMENT_NAME_COOLDOWN_DAYS" to "0",
                    ),
                )
                .segmentNames
        assertEquals(SegmentNameRules(2, 1, 0, 0, -2, 30, 0), custom)
        val invalid =
            AppViewConfig.fromEnv(
                    mapOf(
                        "SEGMENT_NAME_PROPOSER_DAYS" to "0",
                        "SEGMENT_NAME_MIN_UP" to "lots",
                        "SEGMENT_NAME_RIDER_PERCENT" to "150",
                        "SEGMENT_NAME_MIN_OPEN_DAYS" to "-1",
                        "SEGMENT_NAME_REJECT_SCORE" to "3",
                        "SEGMENT_NAME_EXPIRY_DAYS" to "",
                        "SEGMENT_NAME_COOLDOWN_DAYS" to "-5",
                    ),
                )
                .segmentNames
        assertEquals(SegmentNameRules(), invalid)
    }

    @Test
    fun upNeededIsTheLargerOfTheMinimumAndTheRiderShareRoundedUp() {
        val rules = SegmentNameRules()
        assertEquals(5, rules.upNeeded(20))
        assertEquals(30, rules.upNeeded(300))
        assertEquals(31, rules.upNeeded(301))
    }

    @Test
    fun privateAddressesAreRefusedUnlessAllowed() {
        assertEquals(false, AppViewConfig.fromEnv(emptyMap()).allowPrivateAddresses)
        assertEquals(true, AppViewConfig.fromEnv(mapOf("APPVIEW_ALLOW_PRIVATE_ADDRESSES" to "true")).allowPrivateAddresses)
        assertEquals(false, AppViewConfig.fromEnv(mapOf("APPVIEW_ALLOW_PRIVATE_ADDRESSES" to "false")).allowPrivateAddresses)
    }

    @Test
    fun theSharedDevDatabaseIsOnlyNamedByItsSetting() {
        assertEquals(false, AppViewConfig.fromEnv(emptyMap()).sharedDevDatabase)
        assertEquals(true, AppViewConfig.fromEnv(mapOf("APPVIEW_SHARED_DEV_DATABASE" to "true")).sharedDevDatabase)
    }

    @Test
    fun terrainTilesAreOptional() {
        assertEquals(null, AppViewConfig.fromEnv(emptyMap()).terrainTiles)
        assertEquals(null, AppViewConfig.fromEnv(mapOf("TERRAIN_TILES_DIR" to " ")).terrainTiles)
        assertEquals(
            AppViewConfig.TerrainTilesConfig("build/terrain", 12),
            AppViewConfig.fromEnv(mapOf("TERRAIN_TILES_DIR" to "build/terrain")).terrainTiles,
        )
        assertEquals(
            AppViewConfig.TerrainTilesConfig("/tiles", 13),
            AppViewConfig.fromEnv(mapOf("TERRAIN_TILES_DIR" to "/tiles", "TERRAIN_TILES_ZOOM" to "13")).terrainTiles,
        )
    }

    @Test
    fun ownClientIdsDefaultToTheHostedClientMetadata() {
        val config = AppViewConfig.fromEnv(mapOf("APPVIEW_PUBLIC_URL" to "https://appview.example/"))
        assertEquals(
            setOf("https://appview.example/oauth/client-metadata.json", "https://appview.example/oauth/web-client-metadata.json"),
            config.ownClientIds,
        )
        assertFalse(config.isForeignClient("https://appview.example/oauth/web-client-metadata.json"))
        assertFalse(config.isForeignClient("https://appview.example/oauth/client-metadata.json"))
        assertTrue(config.isForeignClient("https://kimbia.example/oauth/client-metadata.json"))
    }

    @Test
    fun ownClientIdsComeFromTheEnvironment() {
        val config = AppViewConfig.fromEnv(mapOf("APPVIEW_OWN_CLIENT_IDS" to " https://a.example/c.json, https://b.example/c.json ,"))
        assertEquals(setOf("https://a.example/c.json", "https://b.example/c.json"), config.ownClientIds)
        assertTrue(config.isForeignClient(AppViewConfig.clientMetadataUrl(config.publicUrl)))
    }

    @Test
    fun permissionSetsAreOffUnlessSet() {
        // auth/permission-sets: a deployment declares the sets only once their lexicons are published.
        assertEquals(false, AppViewConfig.fromEnv(emptyMap()).permissionSets)
        assertEquals(true, AppViewConfig.fromEnv(mapOf("APPVIEW_PERMISSION_SETS" to "true")).permissionSets)
    }

    @Test
    fun webOriginsAreBareHttpsOrigins() {
        assertEquals(emptyList(), AppViewConfig.fromEnv(emptyMap()).webOrigins)
        assertEquals(
            listOf("https://web.example", "https://web-dev.example:8443"),
            AppViewConfig.fromEnv(
                    mapOf("APPVIEW_WEB_ORIGINS" to "https://web.example/, https://web-dev.example:8443,https://web.example:443"),
                )
                .webOrigins,
        )
        for (bad in
            listOf("http://web.example", "https://web.example/app", "https://web.example/?a=1", "web.example", "https://u@web.example")) {
            val error = assertFailsWith<IllegalArgumentException>(bad) { AppViewConfig.fromEnv(mapOf("APPVIEW_WEB_ORIGINS" to bad)) }
            assertTrue("APPVIEW_WEB_ORIGINS" in error.message.orEmpty())
        }
    }

    @Test
    fun aRecordNamingNoClientIsNeverAnotherApps() {
        assertFalse(AppViewConfig.fromEnv(emptyMap()).isForeignClient(null))
    }

    @Test
    fun adminsAreParsedWithRoles() {
        val config = AppViewConfig.fromEnv(mapOf("APPVIEW_ADMINS" to " did:plc:alice=operator, did:plc:bob = viewer ,"))
        assertEquals(mapOf(Did("did:plc:alice") to AdminRole.Operator, Did("did:plc:bob") to AdminRole.Viewer), config.admins)
    }

    @Test
    fun noAdminsWhenUnsetOrBlank() {
        assertEquals(emptyMap(), AppViewConfig.fromEnv(emptyMap()).admins)
        assertEquals(emptyMap(), AppViewConfig.fromEnv(mapOf("APPVIEW_ADMINS" to "  ")).admins)
    }

    @Test
    fun malformedAdminEntryFailsNamingIt() {
        for (bad in listOf("did:plc:alice", "did:plc:alice=root", "alice=operator", "=viewer", "did:=viewer")) {
            val e = assertFailsWith<IllegalArgumentException> { AppViewConfig.fromEnv(mapOf("APPVIEW_ADMINS" to "did:plc:ok=viewer,$bad")) }
            assertTrue(bad in e.message.orEmpty(), "${e.message} names $bad")
        }
    }

    @Test
    fun handleResolversNameASuffixAndItsResolver() {
        val config = AppViewConfig.fromEnv(mapOf("HANDLE_RESOLVERS" to " .clubs.test=http://localhost:2600/ , bad, nodot=http://x"))
        assertEquals(mapOf(".clubs.test" to "http://localhost:2600"), config.handleResolvers)
        assertEquals(emptyMap(), AppViewConfig.fromEnv(emptyMap()).handleResolvers, "none unless set")
    }
}
