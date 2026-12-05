# Proposal

## Why

The client has two write paths with two failure models. Publishing, edits, likes, comments, blocks and mutes go through the Room outbox: they're journaled, ordered, retried and finished in the background, and a refused write shows in the upload queue. About twenty other writes are direct XRPC calls that run only while the screen waits: activity and detail visibility changes, profile and units saves, follows and follow approvals, gear, activity invites, and every settings record in the `self` space.

When one of those direct calls is cut off, nothing journals what was left. A visibility change from Public to Followers that dies after its first steps leaves the activity in two places until `repairOnce` happens to run in a later session. Correctness depends on four repair sweeps written to compensate. Every write is also a blind overwrite, so two devices saving the profile or a settings record replace each other's changes without either knowing. Fixing this before launch is cheapest: no installed app has queued work of the old shapes, and no real athlete's data depends on the repairs.

## What Changes

- **Operations in the outbox.** The outbox gains journaled *operations*: an ordered list of steps (put, delete, upload blob, ensure a tier space) that belong to one change. An operation's steps run in order, a step that may pass is retried, and an operation cut off by a crash, sign-out or the system ending a background run resumes at its next step on the next run, on that device. The single-record writes queued today become one-step operations; their order, holding, pacing and rejection behaviour don't change.
- **Every athlete write goes through the outbox.** Activity and detail visibility changes (including recordings and combined members, and the zones records that move with them), profile saves (public and tier details, avatar, units), follows, unfollows, follow approvals and declines (including approving every pending follower when the approve policy is turned on), gear items, collections and auto-assign, activity invites and declines, and the settings records in `self` (activity defaults, segment prefs, club prefs, leaderboard brackets) are all queued as operations. **BREAKING (behaviour):** these saves now return at once and work offline; a server refusal shows in the upload queue with Retry and Discard instead of on the form.
- **Exceptions stay immediate.** Saving privacy zones and the grouping choice keep their specified immediate save and failure (`profile/privacy-zones`, `feed/group-activities`). Writes made as a club account, club creation and the club host's own calls, account deletion (`LeaveJob`) and the first-session profile creation stay as they are.
- **Conflict-aware singletons.** A profile save writes `actor.profile` with `swapRecord` on the CID it was edited from; when another device changed it meanwhile, the client re-reads, keeps the other device's changes to fields this save didn't touch, and writes again. Settings records in spaces, whose `putRecord` has no swap, are merged by field against a fresh read just before their step runs, so a save changes only the fields the athlete changed.
- **Repairs become a safety net.** `repairOnce` and the zones sweep stay, but they only queue repairs as operations and never write directly, and they skip records an operation already covers. `RouteTrimmer` and `SegmentTrackSweeper` are unchanged in what they detect.
- **The upload queue names operations.** A refused visibility change, profile save or settings change is listed among the refused items by what it changes ("Visibility of Morning ride", "Profile", "Activity defaults").

## Capabilities

### New Capabilities

None. The behaviour belongs to existing capabilities.

### Modified Capabilities

- `data/outbox`: queued operations with ordered, resumable steps; every athlete write goes through the outbox, with the stated exceptions; conflict handling for singleton records; the athlete's saves no longer fail on the form for a server refusal.
- `data/upload-queue`: visibility changes, profile saves and settings changes are counted while they upload and listed by what they change when refused.
- `feed/activity-visibility`: a visibility change shows at once and finishes later, on that device, even if the app closes partway.
- `feed/detail-visibility`: the same for category visibility changes.
- `profile/private-details`: a profile save is queued; a detail-visibility move resumes; conflicting saves from two devices keep both devices' changes to different fields.
- `ui/content-loading`: following and saving the profile offline are queued, not reported as failures.
- `ui/settings-layout`: settings pages no longer report a server failure on the page; a refused setting is listed in the upload queue.
- `clubs/club-feed`: club choices are queued rather than saved at once.

## Impact

- **Client data layer (`core/data`):** the outbox schema (Room migration: an operation table and step rows, replacing the flat `outbox` rows), `OutboxProcessor`, `OutboxWriter`, `ActivityManager.setVisibility`, `ActivityPlaces` (`save`, `repairOnce`), `ActivityZonesStore`, `ProfileRepository`, `UnitsRepository`, `FollowRequestsRepository`, `AthleteSpaces`, `ActivityDefaults`, `SegmentPrefsRepository`, `ClubPrefsRepository`, `LeaderboardBracketsRepository`, `GearRepository`, `GearCollections`, `GearDefaults`, `ActivityInvitesRepository`, and the upload log (`UploadDao`).
- **Lexicon mirror (`core/lexicon`):** `com.atproto.repo.putRecord` input gains `swapRecord`, and the `InvalidSwap` error is recognised.
- **Presenters and UIs:** screens that show a save's failure from the server (edit profile, settings pages, club choices, follow) report only local failures (validation, missing `space:` scope, no Spaces support) and otherwise show the change at once. The upload queue and the feed's counts gain operation kinds. iOS views follow the shared states.
- **Background drains** (Android `OutboxWorker`, iOS `IosBackgroundUploads`) need no new entry points; they run operations as they run writes now.
- **AppView:** unchanged. It already catches up from Jetstream and space sync.
- **Out of scope:** writes as a club account, club host calls, privacy zones and grouping-choice saves, account deletion, and cross-device locking. A step of an operation queued on one device is never resumed by another device; the repair sweeps cover a device that never returns.
