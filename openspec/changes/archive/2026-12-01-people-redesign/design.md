# Design

## Context

- **The lists today:**
  - Search (`AthleteSearchUi`, iOS `AthleteSearchView`), Followers and Following (`FollowListUi`, `FollowListView`) and the blocked and muted lists (`BlockListUi`, `BlockListView`) draw each account as an initial or avatar, a name and a handle.
  - Follow requests (`FollowRequestsUi`, `FollowRequestsView`) and Activity invites (`ActivityInvitesUi`, `ActivityInvitesView`) are separate pages. Each has an Invites/Requests and Declined segmented choice and two pill buttons per row. The profile has a separate entry for each.
  - Join activity (`AcceptInviteUi`, `AcceptInviteView`) is a stock form: the summary, a line preview, an intro paragraph, the title field and visibility pickers.
- **What the AppView serves per account:** every list (`searchActors`, `getFollowers`, `getFollows`, `getFollowRequests`, `getBlocks`, `getMutes`, and `inviteView.inviter`) returns `actor.defs#profileViewBasic`: DID, handle, display name, avatar and labels. It has no relationship to the viewer, no sports and no activity. `profileView` has `viewer` (`viewerState`) and `sports`, but only `getProfile` serves it.
- **Links:** `AppLinkRoutes` gives Follow requests and Activity invites their own paths.
- **Directions:** the chosen direction is in `.impeccable/surfaces/tivitytracker-app-profile-followlistui-kt-f552c44b.md`. The DESIGN.md entries are Person row, Relationship sections and Inbox.
- **The shared activity form** comes from `record-import-redesign` (`:app-common-ui`, `iosApp/iosApp/Design`). This change builds on it.

## Goals / Non-Goals

**Goals:**
- One person row, drawn by one shared part on each platform, wherever an account is listed in this group.
- Search shows recent searches before typing, and results under You follow and Others.
- Followers and Following are sectioned by relationship, with counts.
- One Inbox holds follow requests and activity invites, with one profile entry and a combined count.
- Join activity uses the shared activity form.
- Every rule in `graph/follow-requests`, `graph/blocks`, `graph/mutes` and `feed/activity-invites` stays: effective follows, private declines, what a viewer may see, blocks hiding accounts.
- Both UIs draw the same content and words, chosen in Kotlin.

**Non-Goals:**
- Suggested people, or search over anything but accounts.
- Notifications. The Inbox only holds things the athlete answers.
- Add people (`AddPeopleScreen`), which is `edit-activity-redesign`'s.
- Syncing recent searches between devices.

## Decisions

**1. `profileViewBasic` gains the row's data, all optional.**
- **New fields:**
  - `sports`: the sports the athlete lists, as `profileView.sports`;
  - `viewer`: the existing `viewerState` (`following`, `followedBy`, `followRequested`), only for a signed-in caller;
  - `latestActivity`: a new `actor.defs#latestActivity` with the activity's URI, sport, distance and, when the viewer may see its Start time category, its start.
- **Who may see the latest activity:**
  - It is the newest activity the caller may see under `visibleTo`.
  - Its start is shown only at the activity's Start time category's tier.
  - It's absent when the caller may see none. It's never served in `getBlocks` or `getMutes`, so those rows show no activity.
- **Cost:**
  - The AppView fills these for a whole page in one query per field, over the page's DIDs: a `ROW_NUMBER()` over `(author ORDER BY start DESC)` restricted by `visibleTo`, plus one viewer-state join.
  - Both are H2-portable.
  - The existing `activities (author, start)` index serves the window, or the migration adds it.
- **Lexicon change:** it follows the `lexicon-change` skill (JSON, `core/lexicon`, the views, tests). All fields are optional, so older clients ignore them.
- *Alternative:* the client calls `getProfile` per row. Rejected: one call per row, and no latest activity.

**2. The person row is one shared part.**
- **The parts:** `PersonRow` in `:app-common-ui`, and `PersonRow` in `iosApp/iosApp/Design`.
- **What it draws:**
  - avatar, name, handle;
  - an optional relationship badge;
  - the sport icons (the generated sport images);
  - the latest activity line;
  - one trailing slot.
- **The trailing slot** takes the follow action or a list's own action: Remove, Unblock, Unmute, or the Inbox's answers.
- **Shared text:** the latest activity line is an `AppText` built in shared code (`PeopleTexts`), e.g. "Ride · 2 days ago · 42 km", in the viewer's units. A missing start drops "when".
- **The relationship** comes from `viewer` in shared code: Mutual when both `following` and `followedBy` are set, Follows you, You follow, or none. The badge is hidden in lists already sectioned by it (decision 4).
- **Following from a row:** the trailing follow action uses the profile's existing follow, unfollow and cancel writes and their single-flight. It reads Follow, Following or Requested, as `graph/follow-requests` says.

**3. Recent searches are a Room table per account.**
- **Storage:** `recent_searches` in `AppDatabase` (`core/data`):
  - the account's DID, the searched account's DID, handle, display name, avatar URL and when;
  - capped at 20 per account, oldest dropped first.
- **What's added:**
  - opening an account from search results;
  - opening a profile from a recent search, which moves it to the top.
- **Clearing:**
  - Clear removes them all, and each row has a remove.
  - Signing out deletes that account's rows, as it does its other local data.
  - A Room migration adds the table.
- **Before typing,** Search shows them as person rows without the activity line (it isn't stored). An empty list shows the existing prompt.
- *Alternative:* DataStore. Rejected: the repo has no DataStore, and Room already holds per-account local data.

**4. Lists are sectioned by relationship in shared code.**
- **The rule:** a shared `PeopleSections` function groups a loaded page's accounts from `viewer`:
  - Followers: Mutual, Follows you;
  - Following: Mutual, You follow;
  - Search results: You follow (Mutual and You follow), Others.
- **Counts:**
  - Each section's count is of loaded accounts, so it grows as pages load.
  - The list's own total (the profile's count) stays in the bar's subtitle.
- **Empty sections** are left out.
- **Rows don't jump:** a row followed or unfollowed in place keeps its section until the list loads again (DESIGN.md, Relationship sections).
- **Someone else's lists:** a viewer on someone else's Followers sees those sections relative to themselves (Mutual with the viewer, and so on). Accounts with no relation to the viewer go under Others.

**5. The Inbox is a new feature screen over the existing data.**
- **The module:** `feature/inbox` (`:feature-inbox-api`, `-presenter`, `-ui`) holds `InboxScreen`.
- **Its presenter** reads follow requests and activity invites through the same repositories `FollowRequestsPresenter` and `ActivityInvitesPresenter` use, and writes the same approvals and declines. It opens profiles and Join activity through `-api` screens.
- **The page:**
  - a count banner ("3 waiting");
  - a Follow requests section, shown only while the policy is `approve` or there are requests;
  - an Activity invites section, shown only with invites;
  - one Declined fold at the end, holding both kinds' declined lists.
- **Decision cards:**
  - a person row with what they ask ("Wants to follow you", or the activity's title, distance and time);
  - Decline outlined, and Approve or View as the card's one filled action.
- **Loading:** each section loads and pages on its own, following `ui/content-loading`. A section's failure shows in that section.
- **Sign in again:** a session that can't read or write declines says so once at the top, with Sign in again. Every request and invite is then listed as pending, as today.
- **Retiring the old pages:**
  - `FollowRequestsScreen` and `ActivityInvitesScreen`, with their UIs, presenters and iOS views, are removed.
  - Their link paths open `InboxScreen`, and the Inbox gets its own path, `you/inbox`.
- **The profile entry:**
  - The own profile's two entries become one Inbox entry, with the number of undeclined requests plus pending undeclined invites.
  - It's shown when that number is above zero, or when the policy is `approve`.
  - `ProfileState` gains that count. Today's two counts are its parts.
- *Alternative:* keep both pages and add a combined entry. Rejected: the direction has one place for what's asked of the athlete, and DESIGN.md says new kinds join it.

**6. Join activity uses the shared activity form, narrowed to what a copy allows.**
- **The form shows:**
  - who added the athlete, as a person row;
  - the map-and-figures card from the invite's route and figures;
  - Title;
  - Who sees it, with the copy's category visibilities.
- **No Photos, Gear, Sport or description strips:** the copy takes none of the original's (`feed/activity-invites`). The athlete edits their copy afterward like any activity.
- **The intro** becomes an explanation: one line, with More for what's copied and left out. The overlap warning stays a visible notice, since it's a decision.
- **Buttons:** Join is the filled action, and Decline is a quiet text action, shown only when the session can decline.

**7. Blocked and muted lists** use the person row with Unblock or Unmute in the trailing slot. They show no activity line, so a block list never shows what a blocked account did.

## Risks / Trade-offs

- **[The latest activity reveals more than the old rows]**
  - It is only an activity the viewer could already open, at its own tier. Its start is shown only at the Start time tier.
  - AppView tests cover each tier, a block, and a viewer who may see nothing.
- **[Extra queries on every list page]**
  - One windowed query and one join per page, bounded by the page size.
  - Measured in the AppView tests' query count, like the existing list views.
- **[Recent searches keep other people's names on the device]**
  - Only accounts the athlete opened, capped at 20, cleared on sign-out, with Clear.
- **[Removing two screens breaks saved links]** → Their paths open the Inbox.
- **[Section counts of loaded accounts read as totals]** → The total stays in the bar. The sections' counts are the loaded ones, and they grow as the list pages.

## Migration Plan

- **Lexicon and AppView:** optional fields on `profileViewBasic`, so no stored-data change. If an index is needed, it comes with a Flyway migration.
- **Client:** a Room migration adds `recent_searches`.
- **Rollout order:** older clients ignore the new fields. New clients show rows without sports, relationship or activity against an older AppView. The AppView ships first.
