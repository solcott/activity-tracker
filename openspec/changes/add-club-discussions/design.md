# Design

## Context

- **Spaces.** In Atmosphere Groups, a group's modality spaces are created by the group (`createSpace` with an `org.atgrp.policy`) and listed in its space index. Members write records into them from their own PDS, and the host checks each write against the policy.
- **What clubs have today.** `add-clubs-core` creates each club with three spaces:
  - `meta` and `members`, made by the host
  - `app.activitytracker.space.club`, written only by the club
  
  The club space is created in `ClubRepository.createClubSpace` with `policyOf`. The AppView syncs all three through `ClubDiscovery` and `ClubSpaces`, and the collections it indexes are fixed in `ClubSpaceTypes` (`index/ClubIndex.kt`).
- **Who reads what.** Feed and stats are read by viewers `readsMembers` admits (`api/ClubViews.kt`): confirmed members, or anyone when the club shows its members to Anyone. The club's `access` must be `FULL`.
- **Comments and likes.** The `comments` and `likes` tables already carry an `origin` (`repo` or a space URI). Comment visibility lives in `api/CommentQueries.kt`, but it only knows the subjects in `api/Subject.kt` (activity and post) and judges audiences against the subject's author's follows.
- **Scopes.**
  - `CLUB_SCOPE` (`AtprotoConfig.kt`) covers only `club.profile` in the club space. Creating another space, or writing `club.pin`, needs it widened.
  - The user scope has no `space:` grant for a club-owned space.

## Goals / Non-Goals

**Goals:**
- A discussion lives in the club's space, so another Atmosphere app can show the same threads.
- Reads and writes are decided by the club's roles.
- Reading uses the same rule as the club feed, so a club has one "who can see inside" choice.

**Non-Goals:**
- Real-time chat.
- Threads visible outside the club's audience.
- Cross-club threads.
- Turning discussions off, hiding others' comments, and taking threads down. Those belong to `add-club-moderation`.

## Decisions

- **One space per club: `app.activitytracker.space.clubDiscussion`, key `self`.** It is a new space type rather than a wider policy on `space.club`, because the club space is written only by the club and holds its profile. Opening that space to member writes would need per-collection grants just to protect the profile. *Alternative:* a space per thread, which multiplies syncs for no gain.

  Its policy:

  | Role | Grants |
  |---|---|
  | `member`, `moderator` | read; write (in the writer set) |
  | `owner`, `admin` | the same, plus permissions to write `club.pin` as the club |
  | `app` | read |

  An `org.atgrp.policy` grant is per role, not per collection: writers may put any of the declaration's collections in their own copy. The user's `space:` scope names only `club.thread`, `feed.comment` and `feed.like`, and only the club account's `club.pin` is indexed, so a member's pin has no effect.

  `publicRead` equals the members space's. `setPublicRead` already rewrites one space's policy. Saving "who can see members" now rewrites both spaces' policies in one save, reverting the first if the second fails.
- **Records.**
  - `club.thread` (title ≤ 120 graphemes, text ≤ 3000 with facets, ≤ 4 images with alt, an optional embed): a strong ref to an activity, segment or dive site. "Trail" from the proposal is a segment.
  - `feed.comment` and `feed.like` naming a thread or a thread's comment, written into the member's copy of the discussion space. The comment carries no `audience`.
  - `club.pin` (`subject` strong ref, `kind`: `pin` | `announcement`), written by the club. Only the club account's copy is indexed, and the latest pin per subject wins.
  
  Comment and like stay shared lexicons, so threading, deletes and the comments UI carry over.
- **Serving comments on threads.** Add a `THREAD` value to `Subject`. Its visibility is not tier-and-audience. A comment or like on a thread is served when:
  - the viewer passes the club's `readsMembers`
  - the club's access is `FULL`
  - no block stands between the viewer and the author
  - the viewer doesn't mute the author (for threads and comments)
  
  `CommentQueries` branches on subject kind there, so the audience code for activities and posts doesn't change. `feed.getComments` takes the thread URI.
- **Who wrote it.** The host enforces membership at write time. The AppView doesn't recheck current membership when reading. A member who leaves also leaves the space's writer set, and the host stops syncing their copy; the AppView keeps their threads, comments and likes as last read (a like still counts only while its giver may read the club's discussions), and reads their copy again in full if they return. So a departed member's later deletes aren't seen until then; removing their threads belongs to `add-club-moderation`. This keeps data the host no longer serves, which the AppView's privacy statement names. A non-member's record can't appear in the space, except one written before the host enforced its policy. The indexer still drops a thread from an author who has never held a membership row for that club.
- **Rate limit.** At most 10 threads per author per club per UTC day, checked at index time, as `TRAIL_REPORTS_PER_DAY` and `DAILY_SEGMENT_LIMIT` are.
- **Ordering.** `club_threads` stores `indexed_at`. Last activity is `max(indexed_at, newest comment served to the viewer)`, computed in the page query by joining comments through the same block and mute filters. Pinned threads sort first by pin time. The cursor is `(pinned, last_activity, uri)`.
- **Photos.** These are blobs in the member's space. They are served through the space-media path with short-lived signed URLs (`PrivateMediaTokens`), gated by `readsMembers` rather than tier. A publicly readable space uses the same path, so there is one route.
- **Existing clubs.** "Turn on discussions" appears to owners and admins.
  - It creates the space and sends `notifyClub` so the AppView adds it at once.
  - New clubs get the space in `ClubRepository.create`, which stays idempotent on retry.
  - A group session without the widened `CLUB_SCOPE` gets `ScopeMissing`, and the app asks the admin to sign in as the club again.
- **User scope.** The user's `space:` scope gains `app.activitytracker.space.clubDiscussion` with `club.thread`, `feed.comment` and `feed.like`. A session without it is refused before writing, as comments in `interactions` spaces are.
- **Unread on device.** A Room table keeps one `lastOpened` per club. `getThreads` returns `lastActivity`. The count covers the threads in the first page whose last activity is later than `lastOpened`. It's on this device only and never sent anywhere.
- **UI.**
  - The control becomes Feed, Discussions, Stats, About (`ClubTab.Discussions`), and iOS's `tabPicker` gains the case.
  - The thread list rows are title, author, the start of the text, reply count and last activity. Pinned rows lead with a Pin icon. Announcements get an "Announcement" neutral badge, never amber or violet.
  - The thread page is the body, then the comments block and field.
  - Compose is a sheet: title field, text field, and photo and embed pickers as summary strips.
  - The embed picker is one list grouped by kind, each group shown only when it has choices: the athlete's own activities from the last 30 days, their starred segments (`feed.segmentStar` in `self`), and the dive sites of those recent dives (`ActivityView.diveSite`). Segments and sites are looked up for their CID.
  - Wide windows keep the thread list in the 400dp side pane beside the open thread.
  - The thread page is a new screen, `ClubThreadScreen(club, thread)`, with a link at `/club/{club}/thread/{rkey}` under the club page.

## Risks / Trade-offs

- [Spam from members] → The daily per-author limit at index time. Removal and reports come in `add-club-moderation`.
- [Space creation needs a re-authorised group session for existing clubs] → The "Turn on" prompt appears only to owners and admins and explains it. Members see a quiet empty state.
- [Two policies rewritten in one save can diverge] → Revert the first on failure. A reconcile on opening Club settings rewrites the discussion policy if its `publicRead` differs from the members space's.
- [Last activity per viewer costs a join] → Bounded by the page size. An index on `comments(subject_uri, indexed_at)` covers it.
- [Beta spec drift] → The space type and `club.*` records are ours. Only the policy shape comes from `org.atgrp`, and it's already mirrored.

## Open Questions

- None blocking. Thread titles start at 120 graphemes.

## Integration (7.1)

Exercised on the local stack (PDS 0.28.0's OAuth provider, group host 0.10.0, Jetstream). The AppView ran from this change's code on :8091 over a copy of the local database. The steps are in `ClubDiscussionsLiveTest` (`core/data` jvmTest), which runs only when `CLUB_DISCUSSIONS_LIVE` names four fresh test accounts:

- **Create.** Creating a members-only club makes its discussion space, and the AppView syncs it and admits the founder.
- **Thread.** A second member requests, is approved and confirms. They post a thread with a JPEG; the AppView lists it within seconds, and its signed photo URL answers 200.
- **Comment.** A comment on the thread is counted (`replyCount` 1) and listed by `feed.getComments`.
- **Pin.** The founder pins the thread as an announcement, and it leads the list.
- **Outsider.** A non-member gets `NotAllowed` from `club.getThreads`, and `getThread` refuses them.
- **Members to Anyone.** Not exercised. Group host 0.10.0 refuses any policy change on the members space with `MembersSpaceFixed` ("member reads and writes in the members space, and nobody else reads it"). The save fails whole, the discussion space stays members-only (the reconcile has nothing to change), and the outsider is still refused. This is the existing members-visibility save from `add-clubs-core`: no club on this host can show members to Anyone, and creating one with Anyone fails the same way.
- **Old club.** A club made without a discussion space turns discussions on, and a member's thread there is listed.

Findings:

- **(a) User scope.** The PDS keeps the user's `space:` grant for `space.clubDiscussion` exactly as asked: `club.thread`, `feed.comment` and `feed.like` with read, create, update and delete. It isn't widened to the declaration's `club.pin`, so a member can't write a pin.
- **(b) Club session.** The host grants the club session `club.pin` in the discussion space with read, create, update and delete, plus `manage=create` and `manage=update`, with no `authority`, and `rpc:…club.notifyClub`. `SpaceScopes.canCreate` and `canWrite(club.pin)` both pass, so neither create nor turning on throws `ClubDiscussionScopeMissingException`.
- **Fixed: reading pins.** Reading pins as the club session failed with "missing space credential", because the club's grant has `action=read`, not `read_self`. `ClubDiscussionRepository` now reads the club's pins as the athlete, with a member credential, and the jvm fixture host refuses the club session's `listRecords` as the real one does.
