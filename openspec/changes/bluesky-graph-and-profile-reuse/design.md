## Context

Every account gets an empty `app.activitytracker.actor.profile` at its first sign-in (`ProfileSetup.ensureProfile`, run by `SessionRunner`), lands on an empty feed and follows no one. Most athletes arrive with a Bluesky account that already has a name, a bio, an avatar and a follow graph in the same repo. The app reads none of it today: `app.bsky.actor.profile` is vendored as JSON only (the AppView reads its `!no-unauthenticated` self-label), and `app.bsky.graph.follow` isn't vendored at all.

What exists to build on:
- Own-repo reads: `SessionClients.readOwnRepoRecord` (getRecord) and `ListRecords` (typed, `core/lexicon-atproto/.../Repo.kt`), paged by hand in several places (`LeaveJob.readPages`).
- Profile writes: `ProfileRepository.save` queues `FieldChange`s merged by `RecordMerge.apply`, plus a `QueuedAvatar` for `AvatarEdit.Keep | Remove | Replace(bytes)`.
- People: `PersonRow`/`PersonFollowButton` (Compose and iOS), `RowFollows` with single-flight toggles, `listedProfiles` on the AppView (basic profiles, viewer state, latest activity per page).
- AppView filters: `accountShownTo`, `notMuted`, `blocked`, `effectiveFollow`, and `actors.has_profile`.
- Local per-account state: Room's `key_value` table and the `AccountCleanup` set.

## Goals / Non-Goals

**Goals:**
- A new athlete with a Bluesky profile starts with their profile filled and a list of people they already follow who are here.
- The same suggestions stay reachable from the empty feed and Search until dismissed.
- Nothing new stored anywhere: no copy of the follow graph on the AppView or in a record.

**Non-Goals:**
- Keeping the two profiles in sync after onboarding.
- Following on Bluesky, or writing any `app.bsky.*` record.
- Suggestions beyond the athlete's own Bluesky follows (friends of friends, popular athletes).
- Onboarding for athletes without a Bluesky profile (a later change can add a plain first run).

## Decisions

**1. Onboarding is a screen pushed on the Feed tab, decided by a check the feed runs once.** `OnboardingCheck` (`:core-data-profile`) answers whether to open: the device hasn't recorded it done for this account (`key_value` `onboarding.done.<did>`), the app profile record has no display name, description or avatar, and `app.bsky.actor.profile` exists. `FeedPresenter` asks once per session and `goTo(OnboardingScreen)`; `OnboardingScreen` joins `TopLevelDestination.FullScreenFlows`. This works the same through Circuit and the iOS presenter host, needs no new `SessionMode`, and a failed read simply doesn't open (asked again next session). Alternative considered: a `SessionMode.Onboarding` in `SessionRunner`; rejected because it blocks the whole app on a PDS read and the flow is skippable anyway. Race with `ensureProfile`: the check reads the record's fields, not its existence, so the empty record created moments earlier still counts as empty.

**2. A new `feature/onboarding` with one screen of two steps.** `OnboardingScreen` / `OnboardingState` hold `step` (Profile, People), `stepCount` (2 only once the suggestions answered with at least one), the profile form and the suggestions `PagedState`. One screen rather than two keeps Skip and the step count in one presenter and one stack entry. The profile step reuses edit profile's pieces: its form fields and limits (`EditProfileLimits`), the avatar picker and `AvatarImage`, moved to `:app-common-api`/`-presenter`/`-ui` where they're still in `feature/profile`. The suggestions load starts while the profile step shows, so step 2 knows at Continue whether it exists.

**3. The avatar is reused by its blob.** A new `AvatarEdit.Reuse(blob: BlobRef)` writes `FieldChange(["avatar"], blob)` with no upload: the blob is already referenced by the athlete's Bluesky profile in the same repo, so the PDS keeps it. Shown before saving through `ownBlobUrl`. If the athlete picks a new photo, it's an ordinary `Replace`.

**4. Bluesky lexicons on the client.** Vendor `app.bsky.graph.follow` (JSON, pin in `lexicons/upstream.json`, hand-written `BskyFollowRecord`, `AtprotoNsid.BSKY_GRAPH_FOLLOW`) and give `app.bsky.actor.profile` a Kotlin type (`BskyProfileRecord`: displayName, description, avatar), dropping its `exclude` in `core/lexicon-atproto/lexicon-overrides.json`. Both are read-only on the client; `NoDirectPdsWrites` and a test hold that nothing writes them.

**5. `BlueskyFollows` reads the follows, pages them through the AppView and keeps them in memory.** A `SessionScope` class in `:core-data-profile`: it lists `app.bsky.graph.follow` with `listRecords` newest first, up to 2,000 records (20 pages of 100), extracts subject DIDs in order, de-duplicates, and asks the AppView in batches of 50. It exposes `suggestionsPage(cursor)` as `Outcome<Page<ProfileViewBasic, Unit>>` for `rememberRetainedPaging`, where the cursor is the offset into the DID list. The DID list is held for the session only; the AppView's answers aren't cached, so a follow or block is reflected on the next load.

**6. AppView query `app.activitytracker.graph.getBlueskyMatches`.** Viewer-required (`xrpcViewerQuery`), `actors` array of DIDs, `maxLength` 50 (as `getPaths`' `uris`), returns `profiles: profileViewBasic[]` in the order given. Filter: `actors.has_profile`, `accountShownTo(viewer)` (blocks either way, served, unhidden), `notMuted`, not the viewer, and no `follows` row from the viewer to them (effective or pending, so requested accounts drop out too). Built with `listedProfiles` so rows carry the viewer state and latest activity like search. Stores and logs nothing (the call log already records paths only). The global per-address limit covers it: a full read is at most 40 calls; no route-specific limit is added (dev/rate-limits has none to extend).

**7. Dismissal is one local flag per account.** `key_value` `bskySuggestions.dismissed.<did>`, read by the feed and Search, cleared by an `AccountCleanup`. Seeing all or following doesn't dismiss.

**8. Placement.** Feed: `FeedState.blueskySuggestions` (up to three, plus dismissed/available) under `EmptyFeed`'s message only when `emptyOffersFind`. Search: a section after Recent before typing (`AthleteSearchState.bluesky`), up to five. See all opens `BlueskySuggestionsScreen` (in `feature/search`), a `ListScreen` of `pagedPeople` with person rows. All rows follow through the shared `RowFollows`.

**9. iOS.** `OnboardingView` (a `Form` with `NoticeCard`, the edit profile photo and fields, Skip in the bar via `pageTitle(actions:)`, Continue/Done in a `SaveBar`-style bottom bar; step 2 a `PagedList` of `PersonRow`), `BlueskySuggestionsView`, and the feed and Search sections, each registered in `ScreenRegistry` with previews and snapshots.

## Risks / Trade-offs

- [The follow list is large or slow to page] → cap at 2,000, read lazily as pages are asked for, and an onboarding screen 2 shown only once the first page answers.
- [Suggestions reveal who uses the app] → only accounts with a public `actor.profile` the viewer is served, which search already lists; blocks and mutes apply.
- [The athlete's Bluesky bio breaks a limit] → shown over the limit with the counter; Continue waits, as Edit profile does.
- [Reusing the blob while the Bluesky profile later drops its avatar] → our record still references the blob, so the PDS keeps it.
- [Onboarding never shows on a device where it was skipped elsewhere] → it's per device by design; the profile being filled stops it everywhere.

## Migration Plan

Client-only flags and one new AppView query; no table or migration. Ship the AppView first (the query must exist before clients call it); a client that gets `MethodNotImplemented` shows no suggestions. Remove the BACKLOG item.

## Open Questions

None.
