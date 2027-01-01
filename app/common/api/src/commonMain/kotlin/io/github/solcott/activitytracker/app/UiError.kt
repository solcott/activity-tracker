package io.github.solcott.activitytracker.app

import androidx.compose.runtime.Immutable
import io.github.solcott.dataresult.DataError

/**
 * A failure for a screen to show. Presenters have no UI resources, so they say what failed ([kind]) and why, when the failure was
 * classified ([reason]); the UI shows localized text for both and never the failure's own message.
 */
@Immutable
data class UiError(val kind: Kind, val reason: DataError? = null) {
    enum class Kind {
        LoadFeed,
        LoadImportBatch,
        LoadActivity,
        LoadSegment,

        /** The owner's full track couldn't be read, so a segment can't be cut from it. */
        LoadRoute,
        LoadStarredSegments,

        /** The segments in the browse map's area (segments/segment-browse). */
        LoadAreaPlaces,
        LoadPath,
        SearchSegments,
        LoadLeaderboard,
        LoadMayors,

        /** Who a race's course crosses, for its Course closures sheet (segments/trail-updates). */
        LoadCourseCrossings,
        UpdateStar,

        /** A new segment's line couldn't be checked for duplicates, so it wasn't published. */
        CheckSegment,

        /** A new segment couldn't be queued to be published. */
        PublishSegment,
        LoadDiveSite,
        LoadDiveSiteDives,
        LoadRegulars,

        /** The dive sites in the browse map's area (sites/site-browse). */

        /** A dive's own track couldn't be read, so its entry position, a new dive site's centre, isn't known. */
        LoadDivePosition,

        /** A new dive site's position couldn't be checked for duplicates, so it wasn't published. */
        CheckDiveSite,

        /** A new dive site couldn't be queued to be published. */
        PublishDiveSite,

        /** A climbing route's page, a crag's routes, and an athlete's pyramid of sends (climbing/route-records, climbing/route-ticks). */
        LoadClimbingRoute,
        LoadCragRoutes,
        LoadPyramid,

        /** A new route couldn't be checked for duplicates, so it wasn't published. */
        CheckRoute,

        /** A new route couldn't be queued to be published. */
        PublishRoute,
        LoadLikes,
        LoadReposts,
        LoadComments,
        LoadReplies,
        LoadProfile,
        LoadActivities,
        UpdateFollow,
        UpdateBlock,
        UpdateMute,
        SendReport,

        /** A segment name proposal, or an edit of one, wasn't sent (segments/segment-names). */
        ProposeSegmentName,
        VoteSegmentName,
        DeleteSegmentName,

        /** A trail detail suggestion wasn't sent (segments/trail-detail-suggestions). */
        SuggestTrailDetail,

        /** A vote on a trail detail suggestion, or a confirmation of a trail detail, wasn't sent. */
        VoteTrailDetail,

        /** A trail report wasn't posted (segments/trail-reports). */
        PostTrailReport,

        /** A trail report, or one of its photos, wasn't deleted. */
        DeleteTrailReport,

        /** A segment's trail reports or photos couldn't be loaded. */
        LoadTrailReports,

        /** How the athlete's proposal is shared to the feed couldn't be read, so its sharing can't be changed (feed/posts). */
        LoadPostShare,

        /** An athlete's posts couldn't be loaded (feed/posts). */
        LoadPosts,

        /** A post couldn't be loaded for its page (feed/post-page). */
        LoadPost,

        /** A post's quotes couldn't be loaded (feed/quote-posts). */
        LoadQuotes,

        /** A quote couldn't be posted, or the athlete's own quote deleted (feed/quote-posts). */
        QuotePost,
        DeleteQuote,
        OpenSubject,

        /** Text typed as a moderation subject isn't an AT-URI, so nothing was asked for. */
        InvalidSubjectUri,
        LoadBlocks,
        LoadMutes,
        LoadFollowers,
        LoadFollowing,
        LoadFollowRequests,

        /** Bluesky follows who use the app (graph/bluesky-suggestions). */
        LoadBlueskySuggestions,
        AnswerFollowRequest,
        LoadActivityInvites,

        /** Every section of the Inbox at once (graph/people-inbox). */
        LoadInbox,

        /** The Inbox's comments, replies and mentions (graph/inbox-updates). */
        LoadInboxComments,
        LoadClubs,
        LoadClub,
        LoadClubFeed,
        LoadClubStats,
        LoadClubLeaderboard,
        SearchClubs,
        CreateClub,
        SearchPlaces,
        LoadClubInvites,
        AnswerClubInvite,
        JoinClub,
        CancelJoinRequest,
        LeaveClub,
        InviteToClub,
        RevokeClubInvite,
        SaveClub,
        /** Show my activities here, or a club's switch in Settings → Clubs (clubs/club-feed). */
        SaveClubFeedChoice,
        SaveClubStatsChoice,
        SaveClubListingChoice,
        /** Settings → Organization (clubs/organization-accounts): reading the account's declaration, saving it, and ending it. */
        LoadOrganization,
        SaveOrganization,
        /** An organization's vouches (clubs/delegated-verification): its list, its members tab, searching, vouching and revoking. */
        LoadVouches,
        LoadVouched,
        SearchVouchable,
        SaveVouch,
        RevokeVouch,
        Undeclare,
        LoadJoinRequests,
        AnswerJoinRequest,
        ChangeClubRole,
        HandOverClub,
        DeleteClub,

        /** The invitee has no club inbox yet: they need to open Clubs in the app first. */
        ClubInboxMissing,

        /** The club's last owner tried to leave, or a fourth owner was asked for: hand the club over first. */
        ClubLastOwner,

        /** The club host creates clubs only for people it has admitted, and this athlete isn't one. */
        ClubHostClosed,

        /** The club host keeps every club's members list to its members (Atmosphere Groups' `MembersSpaceFixed`). */
        ClubMembersPrivate,

        /** This account holds no session as the club, so it can't write as it here. */
        ClubSessionMissing,

        /** Only a club's owners may write its vouches (clubs/delegated-verification), and this account isn't one. */
        ClubVouchOwnersOnly,

        /** Signing in as the club at its host didn't start or didn't finish. */
        SignInAsClub,

        /** A club's discussions (clubs/club-discussions): its threads, one thread, posting, deleting, pinning and turning them on. */
        LoadClubThreads,
        LoadClubThread,
        PostClubThread,
        DeleteClubThread,
        PinClubThread,
        TurnOnDiscussions,
        /**
         * A club's events (clubs/club-events): the list, one event, answering, saving, cancelling, deleting, turning them on, the feed URL.
         */
        LoadClubEvents,
        /** The next events across all the athlete's clubs (the feed's Coming up, feed/feed-cards). */
        LoadUpcomingEvents,
        LoadClubEvent,
        LoadEventActivities,
        AnswerClubEvent,
        SaveRaceChoice,
        LoadRaceBoard,
        SaveClubEvent,
        CancelClubEvent,
        DeleteClubEvent,
        TurnOnEvents,
        LoadCalendarFeed,
        /** Looking after trails (clubs/trail-stewards): Our trails, posting an update, checking and using a domain, and applying. */
        LoadClubTrails,
        PostTrailUpdate,
        CheckDomain,
        UseDomain,
        ApplyToSteward,
        /** A club's moderation (clubs/club-moderation): its open reports, answering one, and a member's own notice and appeal. */
        LoadClubReports,
        AnswerClubReport,
        LoadModerationNotice,
        SendAppeal,
        ResetCalendarFeed,
        LoadActivityInvite,
        AnswerActivityInvite,
        LoadInvitees,
        UpdateInvitees,
        RemoveFollower,
        SearchAthletes,
        SaveActivity,

        /** A recording couldn't be saved to the athlete's log: it's still on the device. */
        SaveRecording,

        /** A new activity couldn't be saved: what was entered or read stays on the screen. */
        SaveNewActivity,
        LoadTrim,
        SaveTrim,
        DeleteActivity,
        DeleteComment,
        HideComment,
        UnhideComment,
        LikeComment,
        UngroupActivity,
        CombineActivity,
        SplitActivity,
        LoadDataSources,
        SaveDataSource,
        LoadCombineCandidates,
        ReadActivityFile,
        UnsupportedActivityFile,
        /** Settings kept in the athlete's account couldn't be read (ui/settings-layout). */
        LoadSettings,
        SaveSettings,
        /** Leaving or rejoining the group on an activity (feed/group-activities). */
        ChangeGroup,
        SaveProfile,
        SaveZones,
        LoadPrivacyZones,

        /** The athlete's AI preference records (profile/ai-preference). */
        LoadAiUse,
        SavePrivacyZones,
        LoadGear,

        /** One gear item's page (gear/gear-usage), the athlete's own or someone else's. */
        LoadGearItem,

        /** The activities counted in a gear item's usage. */
        LoadGearActivities,
        SaveGear,
        DeleteGear,
        LoadGearCollection,
        SaveGearCollection,
        DeleteGearCollection,

        /** An athlete's Goals page (goals/goals-page). */
        LoadGoals,

        /** One goal's page, or the goal the form changes. */
        LoadGoal,

        /** A goal couldn't be added, changed, skipped, paused or ended. */
        SaveGoal,

        /** A mount, unmount or replace couldn't be saved (gear/gear-components). */
        SaveMount,

        /** A mount would overlap one the item already has. */
        MountOverlap,

        /** A mount would make an item mounted on itself. */
        MountLoop,

        /** A mount would go more than three levels below a top-level item. */
        MountTooDeep,

        /** An unmount date isn't after the mount's start. */
        MountEndsBeforeStart,

        /** Gear an import added for a new device, or its mount or collections, couldn't be saved (gear/gear-sensors). */
        SaveNewGear,

        /** The devices the athlete marked as not gear couldn't be read. */
        LoadIgnoredSensors,

        /** A sensor or profile link, or an ignored device, couldn't be changed. */
        SaveGearLinks,

        /** Newly linked gear couldn't be added to every earlier import offered. */
        ApplyGearToPast,

        /** The session predates gear in the athlete's spaces, so it can save Public gear only until they sign in again. */
        GearSignInAgain,

        /** The session predates clubs, so it can't join, create or answer invites to clubs until the athlete signs in again. */
        ClubSignInAgain,

        /** An athlete already has the most privacy zones they can keep. */
        TooManyZones,

        /** The current location couldn't be found for a new privacy zone. */
        NoLocation,

        /** The session predates access to the athlete's spaces, where non-public details live; signing in again grants it. */
        SignInAgain,

        /**
         * The session predates posting to Bluesky, so the composer can't post until the athlete signs in again (feed/bluesky-cross-post).
         */
        BlueskySignInAgain,

        /** A Bluesky post couldn't be queued (feed/bluesky-cross-post). */
        PostToBluesky,

        /** A Bluesky post's delete couldn't be queued (feed/bluesky-cross-post). */
        DeleteBlueskyPost,

        /**
         * The athlete's PDS refused a call for a permission the session wasn't granted (a repo write, an upload, service auth;
         * auth/permission-sets): the app now asks for more than when they signed in, and signing in again grants it. The session stays
         * signed in.
         */
        PermissionsSignInAgain,

        /**
         * The athlete's PDS doesn't host spaces, so a non-public save was refused before anything was written; signing in again can't help.
         */
        SpacesUnsupported,

        /** Another app's shared activity couldn't be read from the athlete's repo to bring it in (feed/formy-adoption). */
        ReadSharedActivity,

        /** The shared activity was already brought in, from another device or an earlier visit (feed/formy-adoption). */
        AlreadyBroughtIn,

        /** The athlete's shared workouts couldn't be listed from their repo for Bring in all (feed/formy-adoption). */
        ListSharedWorkouts,

        /** Bring in all found no workout from another app that isn't in the app already (feed/formy-adoption). */
        NoSharedWorkouts,

        /** Writes the save depends on haven't been sent yet (offline, or refused for now); trying again later sends them. */
        WritesPending,

        /** The activity's track or streams couldn't be read for an export. */
        ExportActivity,

        /** The activity still has writes waiting to be sent, so it can't be exported yet. */
        ExportNotSent,

        /** An activity's exported file couldn't be written for the share sheet (no room on the device). */
        ShareActivityExport,

        /** The activity's original file couldn't be read for download. */
        DownloadOriginal,

        /** A data export couldn't be started or cancelled (auth/data-export). */
        StartDataExport,

        /** A finished data export couldn't be written where the athlete chose (no room, the destination went away). */
        SaveDataExport,

        /** The activity's original file is still waiting to be sent, so it can't be downloaded yet. */
        OriginalNotSent,

        /** A change the server refused couldn't be sent again (data/outbox). */
        RetryChange,

        /** A change the server refused couldn't be discarded (data/outbox). */
        DiscardChange,

        /** The upload queue couldn't be read (data/upload-queue). */
        LoadUploads,

        /** An upload couldn't be cancelled, or had started by then (data/upload-queue). */
        CancelUpload,

        /** Imports couldn't be paused or resumed (data/upload-queue). */
        PauseImports,

        /** Finished uploads couldn't be cleared (data/upload-queue). */
        ClearUploads,

        /** The athlete's segments and dive sites couldn't be counted for the leave screen (auth/leaving). */
        LoadSharedPlaces,

        /** Leaving couldn't start, the PDS couldn't be reached say, so nothing was discarded (auth/leaving). */
        StartLeave,

        /** A leave under way stopped on a refusal; Retry carries on (auth/leaving). */
        Leave,

        /** Rejoining after leaving on another device failed (auth/leaving). */
        Rejoin,

        /** This device's work couldn't be discarded after leaving on another device (auth/leaving). */
        DiscardLeftElsewhere,

    }

    /** Room for `UiError.of(kind, cause)`, which classifies a failure and so lives with the presenters (`:app-common-presenter`). */
    companion object
}
