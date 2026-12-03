## 1. Lexicons

- [x] 1.1 Add optional `clubsHidden: boolean` to `feed/activity.json` and `ActivityRecord`, documented as public and never widening the activity (`lexicon-change` skill)
- [x] 1.2 Add `actor/clubPrefs.json` (key `literal:self`: `hideByDefault`, `hiddenClubs` as club DIDs, `updatedAt`), its Kotlin record, `Nsid.ACTOR_CLUB_PREFS`, and list it in `AthleteSpaceDeclaration`, `AppCollections` and the grant groups in `GrantStatus`
- [x] 1.3 Add `club/getClubFeed.json` (club, limit, cursor → activities, cursor) and its `GetClubFeed` descriptor beside `GetMembers`
- [x] 1.4 Run the `lexicon-auditor` agent over the three changes

## 2. AppView

- [x] 2.1 Migration V86: `activities.clubs_hidden` (default false) and a `club_prefs` table (did, hide_by_default, updated_at) with `club_pref_hidden` (did, club_did)
- [x] 2.2 Index `clubsHidden` in `Activities.upsert`; index and delete `actor.clubPrefs` from `self` only (SpaceRkeys singleton, `SELF_COLLECTIONS`, `ACCOUNT_ROWS`)
- [x] 2.3 `clubFeed` in `Views`: confirmed non-app members of the club, `feedRows(viewer)`, `notMuted`, not `clubs_hidden`, not in that member's hidden clubs, keyset-paged on `started_at` then uri; hydrated like the timeline
- [x] 2.4 Route `club.getClubFeed`: refuse viewers the members space doesn't admit and clubs taken down or not FULL, as `getMembers` does
- [x] 2.5 Tests: tier filtering per viewer, mutes, blocks, takedown, left member, joined after recording, app half, both opt-outs, refusal, paging without repeats; self-only indexing of `actor.clubPrefs`

## 3. Client data

- [x] 3.1 `FeedRepository.clubFeedPage(club, cursor)` (beside `importBatchPage`, which it reuses the deletes and feed shaping of) returning `Outcome<Page<ActivityView, Unit>>`, modelled on `importBatchPage`
- [x] 3.2 `ClubPrefsRepository` over `readSelfRecord` / `writeSelfRecord`: load, set the default, set one club
- [x] 3.3 `ActivityDraft` and `ActivityEdit` carry `clubsHidden`; new activities take it from the default; `ActivityManager.edit` writes it
- [x] 3.4 Tests for the repositories and the record round trip

## 4. Club page Feed (shared UI and iOS)

- [x] 4.1 `ClubState` gains the Feed and About tab, the paged feed and Show my activities here; members open on Feed, non-members on About, Feed only for viewers who may read it
- [x] 4.2 Compose: the compact identity row and the pinned Feed | About `AppSegmentedControl`, the feed through `activityItems` with "No activities you can see yet", Show my activities here in the Member menu; wide windows keep the side pane
- [x] 4.3 iOS `ClubPage.swift`: the same with a segmented `Picker`, from `iosApp/iosApp/Design`
- [x] 4.4 Samples, presenter and UI tests, `ContentLoadingConformanceTest`, screenshots and the iOS snapshot suite

## 5. Show in club feeds on the activity forms

- [x] 5.1 A switch row inside Who sees it on Save, Manual activity, single-file import and Edit activity, only for athletes in a club; the strip's summary adds "Not in clubs" when off (both platforms)
- [x] 5.2 Edit activity counts it as a change in the save bar
- [x] 5.3 Presenter tests and screenshots

## 6. Settings → Clubs

- [x] 6.1 `ClubsSettingsScreen` (a `SettingsPage`): the default as a summary strip with its explanation, then one switch row per club; each saved at once, reverting with what failed
- [x] 6.2 Settings entry and search results; iOS `ClubsSettingsView`
- [x] 6.3 Samples, tests, screenshots and snapshots

## 7. Finish

- [x] 7.1 Impeccable pass over the new UI against the club surface brief and DESIGN.md; record the club page's Feed | About control and compact header in DESIGN.md
- [x] 7.2 CLAUDE.md's data-flow paragraph lists the club feed choices among what the AppView stores
- [x] 7.3 `./gradlew format` and `./gradlew check`
