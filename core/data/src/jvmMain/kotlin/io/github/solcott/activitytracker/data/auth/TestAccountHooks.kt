package io.github.solcott.activitytracker.data.auth

import io.github.solcott.activitytracker.data.activity.AthleteWeekCleanup
import io.github.solcott.activitytracker.data.activity.UploadQueue
import io.github.solcott.activitytracker.data.activity.UploadQueuePendingWork
import io.github.solcott.activitytracker.data.clubs.ClubSessionCleanup
import io.github.solcott.activitytracker.data.clubs.GroupSessionStore
import io.github.solcott.activitytracker.data.clubs.testClubSessions
import io.github.solcott.activitytracker.data.db.AppDatabase
import io.github.solcott.activitytracker.data.export.DataExportCleanup
import io.github.solcott.activitytracker.data.export.DataExportPendingWork
import io.github.solcott.activitytracker.data.export.DataExports
import io.github.solcott.activitytracker.data.export.testDataExports
import io.github.solcott.activitytracker.data.importsave.ImportSaveCleanup
import io.github.solcott.activitytracker.data.importsave.ImportSavePendingWork
import io.github.solcott.activitytracker.data.importsave.ImportSaves
import io.github.solcott.activitytracker.data.importsave.testImportSaves
import io.github.solcott.activitytracker.data.inbox.InboxCleanup
import io.github.solcott.activitytracker.data.profile.RecentSearchesCleanup
import io.github.solcott.activitytracker.data.segments.LiveSegmentsCleanup

/** Every domain's [AccountCleanup], as the app graph collects them, over the given stores. */
fun testAccountCleanups(
    db: AppDatabase,
    saves: ImportSaves = testImportSaves(db),
    exports: DataExports = testDataExports(db),
    clubSessions: GroupSessionStore = testClubSessions(db),
): Set<AccountCleanup> =
    setOf(
        ImportSaveCleanup(saves),
        DataExportCleanup(exports),
        ClubSessionCleanup(clubSessions),
        RecentSearchesCleanup(db),
        LiveSegmentsCleanup(db),
        AthleteWeekCleanup(db),
        InboxCleanup(db),
    )

/** Every domain's [PendingWorkCheck], as the session graph collects them. */
fun testPendingWork(queue: UploadQueue, saves: ImportSaves, exports: DataExports): Set<PendingWorkCheck> =
    setOf(UploadQueuePendingWork(queue), ImportSavePendingWork(saves), DataExportPendingWork(exports))
