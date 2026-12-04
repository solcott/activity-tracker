# Tasks

## 1. Lexicons and scopes

- [x] 1.1 Add `space/clubDiscussion.json` (the space type), `club/thread.json` and `club/pin.json` (`lexicon-change` skill):
  - `club.thread` has a title of 1–120 graphemes, text of at most 3000 with facets, at most 4 images with alt text, and an optional embed union of activity, segment and dive-site strong refs.
  - `club.pin` has a `subject` strong ref and `kind` as an open enum `pin` | `announcement`.
  - Mirror both in `core/lexicon`, add their `Nsid`s, and keep them out of `indexedCollections`.
  - Verify with round-trip tests for both records.
- [x] 1.2 Add `club/getThreads.json` (club, cursor, limit) and `club/getThread.json` (uri), with `#threadView` in `club/defs.json`:
  - the thread's URI, author, title, text (the start only in lists), images, embed view or unavailable
  - reply and like counts, the viewer's like, `lastActivity`, and the pin kind
  
  Add the `GetThreads` and `GetThread` descriptors. Update `feed.comment`'s and `feed.like`'s subject descriptions to allow a club thread. Verify with descriptor tests.
- [x] 1.3 Widen the scopes:
  - the user `space:` scope gains `space.clubDiscussion` with `club.thread`, `feed.comment` and `feed.like`
  - `CLUB_SCOPE` gains creating `space.clubDiscussion` and writing `club.pin` there
  
  Verify with `AtprotoConfig` scope tests that check the new grants and that a session without them reports the scope as missing.
- [x] 1.4 Run the `lexicon-auditor` agent over these lexicons and fix what it reports.

## 2. AppView: sync and index

- [x] 2.1 Add migration V91 (the next free number):
  - `club_threads`: uri, club_did, author, rkey, title, text, facets JSON, images JSON, embed, indexed_at, day_utc, origin
  - `club_pins`: club_did, subject_uri, kind, uri, indexed_at
  - an index on `comments(subject_uri, indexed_at)`
  
  Verify `MigrationTest` passes on H2.
- [x] 2.2 Add the discussion space and its collections to `ClubSpaceTypes`, so `ClubDiscovery.found` announces it and `SpaceSyncer` syncs it. Make `notifyClub` from the club add it at once. Verify with a `ClubSpaces` sync test: a club with the space gains it in the syncer, and a refused one backs off and is dropped after 24 hours.
- [x] 2.3 Index `club.thread` from discussion spaces only. Drop:
  - one in a repo or any other space
  - one with an empty or overlong title or text
  - one from an author with no membership row in that club
  - the 11th and later from one author in one club in a UTC day
  
  Delete it with its comments' and likes' rows. Verify with indexer tests for each case and for replayed ops.
- [x] 2.4 Index `feed.comment` and `feed.like` from discussion spaces into the existing tables, with the space as their origin and no audience. Index `club.pin` only from the club account's copy, keeping the latest per subject. Verify with indexer tests: a pin from a member's copy is ignored, a later pin replaces an earlier one, and other collections in the space are ignored.
- [x] 2.5 Drop a club's threads, pins, comments and likes 24 hours after its discussion space stops being readable, alongside its members. Verify with a test using the existing clock fake.

## 3. AppView: serving

- [x] 3.1 Add `Subject.THREAD`, and have `CommentQueries` and `InteractionCounts` decide comments and likes on threads by the club's admission instead of tier and audience:
  - `readsMembers`, `access == FULL`
  - blocks either way, the viewer's mutes for comments
  
  Verify with tests:
  - members versus a non-member of a members-only club
  - a public club for a signed-in non-member
  - a blocked commenter, a muted commenter
  - counts equal the listed comments across pages
- [x] 3.2 Add `club.getThreads`:
  - admission as `getClubFeed`, otherwise `NotAllowed`
  - pinned threads first by pin time, then by last activity with comments filtered per viewer
  - keyset cursor on (pinned, lastActivity, uri)
  - leave out threads by blocked and muted authors
  
  Verify with tests for the ordering, a bump from a new comment, a blocked commenter not bumping, and paging without repeats.
- [x] 3.3 Add `club.getThread`: `NotFound` to a viewer who isn't admitted. The embed view is served only when the viewer may see the activity, segment or dive site, otherwise unavailable. Verify with tests for a Followers activity embed shown to a non-follower and to a follower.
- [x] 3.4 Serve thread photos through the space-media route with `PrivateMediaTokens`, gated by club admission. Verify with a test that an expired or other viewer's URL is refused, and a member's URL is served.
- [x] 3.5 Update the AppView privacy statement in `AGENTS.md` and `.agents/rules/appview.md`: what is stored from discussion spaces, who it is served to, and the 24-hour drop. Verify `scripts/check-agent-sync.sh` passes.

## 4. Client data

- [x] 4.1 `ClubRepository`:
  - Create the discussion space in `create`, idempotent on retry, with the role grants and `publicRead` from the members space. Add `turnOnDiscussions(club)`, which creates it and sends `notifyClub`.
  - Make `saveVisibility` rewrite both policies, reverting the first if the second fails.
  - Reconcile a differing discussion `publicRead` when Club settings opens.
  
  Verify with `MockEngine` tests: a retry after a failed space create, a scope-missing group session, and the second-policy failure reverting.
- [x] 4.2 Add a `ClubDiscussionRepository`:
  - `threadsPage(club, cursor)` and `thread(uri)`
  - `postThread(club, title, text, images, embed)`, writing to the member's copy of the space through the outbox, with an optimistic list entry
  - `deleteThread`, `pin(club, thread, kind)` and `unpin` through the group session
  - a refusal before writing when the user scope lacks the space
  
  Verify with repository tests.
- [x] 4.3 Make `CommentRepository` and `LikeRepository` write comments and likes on threads, and on comments under threads, into the member's copy of the discussion space with no audience. Verify with tests, plus a test that activity and post comments still go to the repo or `interactions` space.
- [x] 4.4 Add a Room table `club_discussion_seen(club, lastOpened)` and `unreadCount(club, threads)`. Verify with an in-memory database test.

## 5. Club page Discussions

- [x] 5.1 `ClubTab.Discussions` between Feed and Stats, offered with Feed. `ClubState` gains:
  - the threads as a `PagedState`
  - `discussionsOn`, `canTurnOn` and `canPost`
  - the unread count and new-row marks
  
  `ClubDiscussionTexts` in `-api` holds the last-activity text and the empty and off lines. Verify with presenter tests: tab offering for members and non-members, opening clears unread, "Turn on" only for owners and admins, and the scope-missing prompt.
- [x] 5.2 Compose `ClubDiscussionsUi`:
  - thread rows with a Pin icon and the neutral "Announcement" badge
  - New thread for members, "No threads yet", the members' off state, and the admins' "Turn on discussions"
  - the control pinned under the bar with a folded header
  
  Add samples in `:app-fixtures`, a UI test, a `ContentLoadingConformanceTest` entry, and screenshots. Verify `:feature-club-ui:jvmTest` and the screenshot suite pass after updating references, and look at them.
- [x] 5.3 Add the compose sheet (`ClubThreadComposeScreen` or a sub-screen): title and text fields per DESIGN.md, and photo and embed pickers as summary strips. Post is enabled within limits, the sheet closes on post, and the text is kept on a refusal. Verify with presenter and UI tests for the limits, posting and the scope refusal.
- [x] 5.4 Add `ClubThreadScreen(club, thread)`:
  - the body (title, author, time, text, photos, embed or unavailable), then the comments block and field
  - a menu with Delete for the author, and Pin, Unpin and Mark as announcement for owners and admins
  - in wide windows, the thread list in the 400dp side pane
  
  Add a link route `/club/{club}/thread/{rkey}` under the club page with a `LinkSample`. Verify with presenter, UI, `LinkCoverageTest` and screenshot tests.

## 6. iOS

- [x] 6.1 Add `.Discussions` to `ClubPage.swift`'s `tabPicker`, and native `ClubDiscussionsView`, `ClubThreadView` and the compose sheet from `iosApp/iosApp/Design`, with `ScreenRegistry` entries, `KotlinTypes` aliases, generated strings (`generateIosResources`), `#Preview`s and snapshot suites. Verify the iOS build passes with no new Swift export stubs, and the snapshot suites on an iOS 26.0 simulator.

## 7. Integration

- [ ] 7.1 On the local stack, test end to end:
  - create a club and check it has a discussion space
  - a second member posts a thread with a photo and comments
  - the admin pins it as an announcement
  - a non-member of a members-only club is refused
  - switching members to Anyone lets them read
  - an old club turns discussions on
  
  Record what was exercised in the change's design.md.
- [x] 7.2 Run `./gradlew check` and the iOS snapshot suites, and fix what they report.

## Workflow follow-up

- Archive with `openspec-archive-change add-club-discussions` once verified.
- `add-club-moderation` builds on this change: hiding and taking down threads and comments, reports, and moderators' pin rights.
