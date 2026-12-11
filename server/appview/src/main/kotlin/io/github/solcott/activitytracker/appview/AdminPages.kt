package io.github.solcott.activitytracker.appview

import io.github.solcott.activitytracker.appview.admin.AccountsPage
import io.github.solcott.activitytracker.appview.admin.AdminPage
import io.github.solcott.activitytracker.appview.admin.HealthPage
import io.github.solcott.activitytracker.appview.admin.HealthSources
import io.github.solcott.activitytracker.appview.admin.JobQueuesPage
import io.github.solcott.activitytracker.appview.admin.SegmentsPage
import io.github.solcott.activitytracker.appview.admin.StewardsPage
import io.github.solcott.activitytracker.appview.index.Indexer
import io.github.solcott.activitytracker.appview.segments.BoundaryCandidateStore
import io.github.solcott.activitytracker.appview.segments.ClubDomains
import io.github.solcott.activitytracker.appview.segments.SegmentQueue
import io.github.solcott.activitytracker.appview.segments.StewardshipDecisions
import org.jetbrains.exposed.v1.jdbc.Database

/**
 * The admin site's operator pages `main` mounts, in navigation order (admin/admin-site). [accounts] is built in `main`, since it shares the
 * block backfill worker's instance (admin/account-tools).
 */
@Suppress("LongParameterList") // The pages' collaborators, built once in main.
internal fun adminPages(
    config: AppViewConfig,
    db: Database,
    indexer: Indexer,
    health: HealthSources,
    accounts: AccountsPage,
    clubDomains: ClubDomains,
): List<AdminPage> =
    listOf(
        HealthPage(health),
        JobQueuesPage(SegmentQueue(db, indexer.segmentJobs)),
        SegmentsPage.of(config, db, indexer.segmentPins, indexer.segmentJobs),
        StewardsPage(StewardshipDecisions(db, clubDomains), BoundaryCandidateStore(db, config.segmentImporter)),
        accounts,
    )
