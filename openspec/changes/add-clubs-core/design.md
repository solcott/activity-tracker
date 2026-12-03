# Design

## Context

See proposal.md for why. This design depends on these facts:

- **The Atmosphere Groups spec** (`org.atgrp`, beta, 2026-11-27):
  - A group is an account on a *group host*. Its `meta` and `members` spaces hold `about`, `config`, `membership`, `confirmation`, `role`, `rule`, `labeler` and the space index.
  - The host decides every read and write from the space's `org.atgrp.policy` and the reader's roles.
  - Members write into group spaces from their own PDS. Records written as the group (roles, memberships, rules, pins, labels) live in the group's repo, written through a group session.
- **The reference host** is `bluesky-social/group-host` (Rust and SQLite, Apache-2.0 or MIT).
  - `org.atgrp.internal.provisionGroup` creates a group for a person and returns a group session to an app listed in `PROVISIONING_CLIENTS`. Its `joinPolicy` default is `approval`.
  - Other admins get group sessions through ordinary atproto OAuth against the group account. The host signs them in through their own PDS and checks their roles.
  - The host's scope names map to scopes, for example `group.configure` to `include:org.atgrp.authManageAdmin` and membership actions to `space:org.atgrp.members?skey=self&collection=org.atgrp.membership&action=…`.
- **Our AppView already syncs spaces it doesn't manage the way the spec expects:**
  - It signs delegation tokens as its own `did:web`, calls `authorizeSpaceSync` with `notify`, and pulls verified `listRepoOps`.
  - It keeps a set hash, reconciles every 5 minutes and contains failures per space (`SpaceSyncer`, spaces/appview-syncer).
  - What differs is who admits it: a group host admits it by role, where our tier spaces are decided by our own `checkAccess`.
- **Clients** have a hand-written Spaces client in `core/atproto` (spaces/client-protocol) and one OAuth session per signed-in account (`AuthCoordinator`, `SessionScope`).
- **"Group" is already taken** by `feed/group-activities` and `segments/segment-groups`. This feature is **clubs** everywhere except the `org.atgrp` records it mirrors.

## Goals / Non-Goals

**Goals:**
- A club made here is a standard Atmosphere group: another `org.atgrp` app can read it, join it and administer it.
- The AppView serves club pages, membership and search. It never widens what the club's own policies let someone read.
- Clubs on other group hosts can be joined and shown, as far as their policies let us read.
- The spaces and roles are laid out so the later changes (feed, stats, discussions, events, moderation) only add spaces and records.

**Non-Goals:**
- Club feed, stats, discussions, events and moderation. They are separate changes, and v1's page only leaves room for them.
- Club governance (voting), which the spec also leaves out.
- Running group-host code of our own. We deploy the pinned reference image and don't fork it.
- Migrating a club between hosts.

## Decisions

### D1. We host clubs on the pinned reference host
We run `group-host` as a docker service beside the AppView, with its own handle domain (`*.clubs.<appview host>`). The app's OAuth client is in its `PROVISIONING_CLIENTS`, and the image is pinned by digest (release 0.10.0), as docker.md pins the relay and Jetstream. From 0.10.0 a host starts groups, `provisionGroup` included, only for its founders (its operators, anyone an operator adds, and anyone who redeems an invite code with `org.atgrp.internal.redeemInviteCode`), and refuses anyone else `NotAllowed` once the app's client and DPoP proof check out. The local host sets `INVITE_REQUIRED=false`, so every test account may create a club. "Create club" calls `provisionGroup` and gets back the group's DID, its `meta` and `members` spaces, and a group session.

*Alternatives:*
- **Let users choose any host.** This gives no one-step creation, and every admin flow becomes a second OAuth.
- **Write our own host.** That is a second PDS to maintain against a beta spec.

Clubs on other hosts stay supported for reading and joining (D4).

### D2. Fixed roles at creation: an owner tier, plus an `app` role for the AppView
Atmosphere Groups has no owner: every holder of a role with `canAssign: *` can remove every other, the creator included, and anyone who can write roles or policies can grant anything. So the clubs we create put an owner tier on top, built only from standard role records, so the host enforces it through `canAssign` and other apps see ordinary roles. On creation the client writes, as the group:

| Role | Permissions | `canAssign` |
|---|---|---|
| `owner` | `include:org.atgrp.authManageAdmin` (roles, policies, spaces, deletion) | `*` |
| `admin` | `authManageBasic`, `authManageMembers`, `authModerate` (profile, members, moderation; no role or policy writes) | `moderator`, `member`, `app` |
| `moderator` | `authModerate` and membership actions | `member` |
| `member` | default | (none) |
| `app` | read grants on `meta`, `members` and every club space this app adds later | (none) |

- **Owners.** The creator is the first owner. A club has one to three owners, so a club whose only owner disappears isn't stuck. With one owner, club settings show a muted note suggesting a second.
- **Admins.** Admins can't make or remove admins or owners, because neither role is in their `canAssign`. That rules out a coup between admins.
- **Hand over.** "Hand over the club" picks a member and, in one membership write each, gives them `owner` and removes it from the caller. The caller can keep `admin` or leave. It is refused if no owner would remain.
- **Stepping down.** When an athlete loses `owner` or `admin`, the app drops their group session for the club. The host needs no revoking call: it checks the member's roles at every write, a group token lasts 15 minutes and is never refreshed, and every app password a member made goes, with its sessions, once they no longer hold `repo:*` (spike 1.3).
- **Promotions** apply only to confirmed members. Invites carry no role, so a new admin is invited, joins, then is promoted.
- **Later work:** owners adding a personal recovery key to the club's DID (`addRecoveryKey`), so the club survives losing its host. Its permissions on group-host still need checking.

*Alternatives:*
- Flat admins, as the spec has them: any admin can remove the creator.
- A single owner: a vanished owner leaves the club stuck until an operator steps in.

**The AppView joins as a reader.** The host admits a membership only for someone who asked to join, and every membership must hold `member`. So after creation the client calls `notifyClub`, the AppView calls `org.atgrp.requestJoin` itself with service auth signed by its own key, and the client, acting as the club, approves that request with `["member", "app"]`. An invite-only club refuses every request (`JoinClosed`), and the AppView has no inbox for an invite, so the client creates every club with `approval`, admits the AppView, and only then writes the chosen join policy. Turning "Show this club in Activity Tracker" back on for an invite-only club does the same: approval for the moment the AppView is admitted, then invite again; requests that arrive in that moment stay pending for admins.

The AppView counts as a reader, never as a member: it is left out of member counts, lists and search. Admin settings show the app's access as a switch ("Show this club in Activity Tracker"), not as a member row, so an admin turns it off on purpose rather than by removing a stranger.

*Alternative:* `publicRead` on every space. That would make every club's members public, which an invite-only club shouldn't be forced into.

*Spike results (tasks 1.2–1.4, group-host 0.8.0, 2026-12-01):*
- A new group starts with the host's `admin` (everything, `canAssign: *`) and `member` (default). The client builds the table above in this order: write `owner` with the host admin's permissions, give the creator `["owner", "member"]`, write `moderator` and `app`, then rewrite `admin` narrower. `canAssign` may name only roles that already exist (`no such roles`).
- An admin is refused making an owner, taking `owner` from someone and ejecting an owner (`NotAssignable`), writing roles (`ScopeMissing`) and creating a space (`Forbidden`). It may edit `about`.
- The last owner can't give up `owner` (`LastConfigurer`): the guard counts holders of `authManageAdmin`, which here are the owners.
- The owner creates `app.activitytracker.space.club` with an `org.atgrp.policy` granting `owner` and `admin` the profile collection.
- The AppView, a repo-less `did:web`, may `requestJoin` with service auth it signs, and once it holds `app` and `member`, `authorizeSpaceSync` with its own delegation token gives it a credential for `meta`, `members` and the club space.

*Local-stack checks (tasks 3.3 and 4.3, 2026-12-01):* a club made through `provisionGroup` with a DPoP-bound session took every create step as the club: the owner tier, the club space, its profile, admitting the AppView after `notifyClub` and the invite policy. The AppView then backfilled all three spaces with verified `listRepoOps`, read the creator's confirmation from their PDS through the writer set, and served the club with full access, one member and the AppView left out.
- **The group session's scope names the profile collection.** A group host grants a space write only for collections a scope lists and reads no space declaration, so `CLUB_SCOPE` is `space:app.activitytracker.space.club?collection=app.activitytracker.club.profile&…`; without it the profile write is `ScopeMissing`. Every scope a `provisionGroup` asks for must also be in the app's client metadata (`DECLARED_SCOPE`).
- **Members the AppView has no profile for** (they joined from another Atmosphere app) are listed by DID with `handle.invalid`, never dropped.
- **Locally, club handles show `handle.invalid`:** the AppView resolves handles through the PDS, which can't resolve `.clubs.test`. A deployed host's handles resolve by DNS or `/.well-known`.

*What the spike set out to check:* check that group-host lets the owner create the `app.activitytracker.space.club` space and lets `owner` and `admin` write the profile there as the club (D7), that it enforces `canAssign` as the table expects (an admin is refused when making an admin or removing an owner), that its last-configurer guard counts owners, and whether creating club spaces needs the owner's permission set. Also check that group-host admits a repo-less `did:web` reader holding a role, and issues it a credential from our self-signed delegation token. If it doesn't, the fallback is that a public club's `meta` is `publicRead` and its `members` list is served only from what members' own clients report. Club search and member lists would then be weaker, and the design would need revisiting before the later changes.

### D3. Two axes: who can find the club and who can join
- **Join**, from `config.joinPolicy`:
  - `open`: "Anyone can join"
  - `approval`: "Approve requests"
  - `invite`: "Invite only"
- **Visibility**, from the space policies:
  - *Public*: `meta` is `publicRead` and listed in search.
  - *Unlisted*: `meta` is `publicRead`, the club page opens from a link, and it is not in search.
  - *Private*: `meta` is read by members and `app` only. The club shows to non-members only through an invite.
- **Member list** (a third, smaller choice): Anyone or Members only. This is `publicRead` on `members`.

The defaults are Public, Approve requests, and members visible to Members only.

### D4. Discovery: Jetstream first, notifyClub as a backstop
- We add `org.atgrp.declaration` to `Nsid.indexedCollections`.
- The AppView treats a declaration seen on Jetstream as "a club exists here" and starts syncing its `meta` and, if admitted, its `members` space.
- Our relay crawls our group host once it's registered (locally a `group-host-crawl` one-shot through the relay's admin API; deployed, the host's `PDS_CRAWLERS` names our relay), and a new club's declaration then reaches Jetstream (spike 1.4). A Private club, whose `meta` isn't `publicRead`, publishes no declaration, so only `notifyClub` finds it.
- Our relay may not crawl other group hosts. So clients also call a new `app.activitytracker.club.notifyClub` (service auth) after creating, joining or opening a club by link. The AppView then tries the same sync, and if it isn't a member yet it calls `requestJoin` (D2).

Syncing a club it isn't granted gives one of two levels:
- **Limited:** the `meta` space can be read publicly. The page shows the about and join controls, the members show as "not shared with Activity Tracker", and the club is not in search.
- **Unavailable:** nothing can be read. The link opens an "Unavailable in Activity Tracker" state.

### D5. What the AppView stores, and to whom it serves it
**Stored:**
- `clubs`: DID, handle, `about`, `config`, `club.profile` (from the club space), visibility, member list visibility, sync level.
- `club_members`: member DID, roles, and whether membership and confirmation are both present.
- `club_rules`.

`club_members` is private data in the CLAUDE.md sense, and the privacy statement there gains it.

**Served:**
- A member row is served only when the club's `members` policy would let the viewer read it, recomputed per viewer: Anyone, or a confirmed member.
- The member count is served to anyone who may see the club, since it shows nothing about who the members are.
- A block hides each athlete from the other in member lists, as it does everywhere else.
- A member is a member only with both records. A lone `membership` is "invited, not confirmed", shown only to admins. A lone `confirmation` is ignored, as the spec requires.

**Not stored:** join requests. They are private host state, and admins read them live through `org.atgrp.listJoinRequests` with the group session.

### D6. Sessions: the user session for participation, a group session for administration
- **User session:** gains the `org.atgrp.authParticipate` permission set (`requestJoin`, `cancelJoinRequest`, `leaveGroup`) and a `space:` scope for the user's own `org.atgrp.inbox` space. The client creates the inbox, with `com.atproto.memberspace.policy` set to publicWrite and no members, the first time the user opens Clubs, and writes `confirmation` records into club `members` spaces.
- **Group session:** one per administered club. It is kept in the secret store keyed by club DID and created by `provisionGroup` at creation or by "Manage club", which starts OAuth for the club's account. All writes as the club go through it: roles, memberships, rules, about and config.
- Both sessions sit in `SessionScope`, so signing out drops them with the account.

*Alternative:* the AppView acting as the club. We reject it: the AppView never writes to repos or spaces (CLAUDE.md data flow), and that stays true here.

### D7. Lexicons
- **Mirror `org.atgrp.*` exactly.** The records, methods and defs this change uses get a Kotlin mirror in `core/lexicon` under `lexicon.atgrp`, plus a copy of the JSON under `lexicons/org/atgrp/` taken from the spec at a pinned commit. We never extend their schemas.
- **Our own data lives in `app.activitytracker.club.profile`**, keyed `self` in the club's own `app.activitytracker.space.club` space (key `self`), not in `meta`. The host lets a group write only `about`, `config` and labels in `meta` (group-host's spaces design), so the profile needs a space of ours. The client creates it at creation, right after the roles, with a policy that follows `meta`'s: `publicRead` when the club is Public or Unlisted, otherwise read for every role and `app`, and the permission to write the profile as the club for `owner` and `admin`. Changing the club's visibility updates both policies. Later changes may keep other club-wide settings of ours there. The profile holds:
  - `sports`: open-enum sport groups
  - `homeLocation`: a coarse point plus a place name
  - `cover`: an image blob
  - `homeArea`: an optional bounding box for the map tile
  - `kind`: an open enum, `club` (the default) or `organization`. It is reserved for add-trail-stewards, where an operator-verified organization can speak for the trails it looks after. Core only stores and returns it.
- **Queries:** `club.getClub`, `club.getClubs` (mine, with my role), `club.searchClubs` (query, sport, near), `club.getMembers`, `club.getClubViews` (rows for named clubs: the client reads its own inbox, since the AppView stores no invites, and asks for the clubs behind them) and `club.notifyClub`.

### D8. Modules and navigation
- **Feature modules:** `feature/club/{api,presenter,ui}`, with these screens:
  - `ClubsHomeScreen` (the tab)
  - `ClubScreen`
  - `ClubSearchScreen`
  - `CreateClubScreen`
  - `ClubSettingsScreen` with sub-pages
- **Navigation:** `TopLevelDestination` gains **Clubs**, between Search and You.
- **Deep links:** `AppLinkRoutes` gains `/club/{handle-or-did}`, and `/clubs/invites` opens the Inbox over the Clubs tab (D11).
- **iOS:** draws every screen in SwiftUI from `iosApp/iosApp/Design`. The contracts pass the Swift export guards (no `Pair`, no Compose types).

### D9. UI: screen-by-screen brief (impeccable shape, inside the Trailhead Board world)
**Mode:** Operate. **Audience:** athletes deciding whether to join, and members checking in. Phone first, with wide windows for admins.

**The world doesn't change.** Plain grey ground, white hairline cards at 16px, Ridgeline Violet only on the one main action and on selection, amber only on likes, and trail-sign colours never used for club colour. Every Compose screen is built from `ui/adaptive`, and iOS uses system lists, sheets and `.borderedProminent`.

**Thesis.** The club page reads like a trailhead board for a group: where it goes, who's in it, the house rules, and one clear way in. It refuses the social-network banner page of chrome and counts.

**Shared pieces only** (DESIGN.md: Card pages, Strips, Read and edit, Badges and audience):
- **Cards:** a column of cards 12px apart with 16px padding. Each group has a section heading above it, 8px from what it names.
- **Strips and rows:** forms and settings fold into summary strips (`AppSummaryStrip`, iOS `StripLabel`). Rows that open a page are `AppListRow`.
- **Numbers:** every figure is value over label, through `AppStat` / `StatBlock`.
- **Labels on rows:** role and status labels (Admin, Moderator, Pending, Invite only) are small badges (`MarkBadge`), never violet or amber. A non-public club carries a `VisibilityBadge`.
- **Colour:** sports and places are ink or ink muted, because violet is only for what can be acted on. iOS screens use no colour literals.
- **New pieces:** anything that repeats (a club row, the header mosaic) goes to `ui/adaptive` and `iosApp/iosApp/Design` the second time it's drawn.

- **Clubs tab (home).**
  - *Top:* an Invites row when any are pending. It shows a count and opens the Inbox (D11), as a plain row.
  - *Then:* "Your clubs", as rows with the avatar, name, sports icons and member count. Your role shows as a muted label (Admin, Moderator), plus a "Pending" label on requests.
  - *Then:* "Find clubs", a search field that opens Club search, and below it "Near you", which lists up to five public clubs by home location.
  - *Actions:* "Create club" is the region's one primary button. On iOS it sits in the toolbar's `+`.
  - *Empty:* with no clubs, the search field and Create are the whole first viewport, with one line on what clubs are.
- **Club page.**
  - *Header mosaic:* the activity page's signature, reused. The cover photo is the large tile and the home-area map the side tile. With one of them missing, the other fills the width. With both missing, a plain header card shows.
  - *Identity block:* the avatar overlaps the mosaic's lower edge, then the name (headline), the sports icons and the place, then a row of member faces with the count (Numbers Lead: the count is the value, "members" the muted label).
  - *Main action, set by membership state:*

    | State | Main action |
    |---|---|
    | Not a member, `open` | **Join** (primary) |
    | Not a member, `approval` | **Request to join**, then "Requested" (secondary, with Cancel) |
    | Not a member, `invite` | No button, a muted "Invite only" note. With an invite: **Accept invite** and Decline. |
    | Member | A quiet "Member ▾" menu holding Leave, Invite people and, for admins, Manage club |

  - *Below:* an About card (description and website), a Rules section (numbered rows, folded after three) and a Members section (first eight rows, then "See all").
  - *Tabs:* the tab row (Overview, Feed, Events, Discussions) does not ship in v1. The page is laid out as Overview so later changes add tabs above it without moving it.
  - *Wide windows:* a 400dp side pane holds the mosaic, identity and main action beside About, Rules and Members, as on the activity page.
- **Club search.**
  - Results are rows (avatar, name, sports, place and distance, member count, a join-policy label).
  - Filter chips: sport (the browse chips) and Near me.
  - A Join or Request button on each row is deliberately left out, so joining happens from the page after reading the rules.
- **Create club.**
  - Phone: a full-screen form. Wide windows: a 720dp column.
  - One card of summary strips, each opening in place:
    1. Name and avatar
    2. Sports
    3. Home (place search plus an optional area on the map)
    4. Cover photo (optional)
    5. Description
    6. Access (who can find it, who can join, who can see members)
  - Each strip's summary is its current choice, for example "Public · Approve requests · Members only".
  - The Access choices are the app's pickers (a menu field on Android, desktop and web, `AppPickerRow` on iOS), with one line of help under who can find it.
  - "Create club" is primary and disabled until there is a name and a sport. A strip with an error opens itself, and on failure the form stays filled and shows a `UiError`.
- **Invites** are answered in the Inbox (D11). Each is a decision card: the club's row (avatar, name, sports and place), "Invites you to join", an optional message and the expiry, Decline (outlined) and Accept (filled). An invite record does not name who sent it, so the card names the club only. Accepting opens the club page as a member.
  - *Reading them:* the client lists its inbox's writers (`listWriters`, on its own PDS), then each club's `org.atgrp.invite`s with a member's credential, and names the clubs with `getClubViews`. Clubs the AppView doesn't serve the athlete (blocked, gone) are left out.
  - *Answering* is kept on the account, because the participation scope can't delete a club's record from the inbox; the invite stays there until it lapses or an admin revokes it. An accepted invite is left out of every list (`club_invites_hidden.<did>`). A declined one moves to the Inbox's Declined section, where Accept still works (`club_invites_declined.<did>`). Both live in `ClubMarks`.
- **Club settings (owners and admins).**
  - A settings list in the `ui/settings-layout` split on wide windows. Each page shows only what the viewer's roles can change.
  - **Read and edit:** the Profile and Access pages reuse Create club's strips, and the club page's About card shows those strips' titles and summaries without the fold.
  - Sections, each with its own heading:
    - Profile
    - Access
    - Join requests: the count as an `AppStat`, then rows with Approve (primary) and Deny (text)
    - Members & roles: each row has a role badge and a menu limited to the viewer's `canAssign` (Make owner, Make admin, Make moderator, Remove), with owners and admins listed first
    - Owners only: "Hand over the club", a member picker, then a confirm sheet naming what the caller keeps (stay admin or leave)
    - Rules: reorder, add and edit
    - Activity Tracker access: an `AppListRow` switch, with muted help explaining what turning it off hides
    - Owners only: Delete club, behind a confirm step that names the club
  - An owner whose club has no description, rules or cover sees "Add…" rows on the club page that open the matching strip. Other viewers see nothing there.
- **States everywhere:** content-loading (`ui/content-loading`), "Unavailable in Activity Tracker" (D4), limited clubs whose members aren't shared, and offline writes refused with a message. Club writes go straight to the host, not through the outbox.

**Copy:** "Club", never "group", in the UI.

**What the host doesn't tell the app, kept on the device (tasks 6.1–6.5, 2026-12-01).**
- *Requests.* `org.atgrp` gives a requester no read of their own request. So the account keeps the clubs it asked to join (`club_requests.<did>` in key_value) until it cancels, is admitted, leaves, or the AppView serves it as a member. The Clubs tab lists them as Pending through `getClubViews`. A denied request stays Requested until the athlete cancels it: `cancelJoinRequest` on a request the host no longer holds (404, or an error ending `NotFound`) counts as cancelled, and Request to join comes back.
- *Sent invites.* The host lists none of a club's records across the inboxes it wrote to. So each account keeps the invites it sent as a club (`club_invites_sent.<did>.<club>`), and Invite people lists those with Revoke. Another admin's invites aren't listed on this device; they lapse or are revoked from the device that sent them.
- *An invitee with no inbox.* Writing the invite fails with `SpaceNotFound`. The app says they need to open Clubs first, and remembers nothing.
- *Confirmation after approval.* When the club page loads with `viewer.unconfirmed`, it writes the athlete's confirmation.

**Manage club is one page (task 6.6).** Its sections are Profile, Access, Join requests, Members & roles, Rules, Activity Tracker access and Hand over the club. Each is gated by the viewer's roles (`ClubSettingsState`), and the role menu offers only what the viewer's `canAssign` reaches. It is a single page rather than the `ui/settings-layout` split, because that split belongs to the app's own Settings stack. Every write goes to the host at once. A refused change puts the earlier value back and says why. A hand-over writes the new owner first, then the caller's step-down to admin or out, then drops the caller's session. The cap of three owners and the last-owner refusal are checked before anything is written.

**Signing in as a club elsewhere (task 6.9).** The group host is the OAuth authorization server for its groups' accounts. An owner, admin or moderator with no session as the club on this device gets "Sign in as the club" on Manage club and Invite people. It starts ordinary atproto OAuth for the club's DID with `OAuthClientConfig.CLUB_SCOPE`, and the host signs them in through their own PDS and grants what their roles allow. The browser comes back to the app's one redirect URI, so `AuthCoordinator.handleRedirect` first asks `ClubSignIns.owns(state)` and hands a club's redirect there, never to the account's sign-in. The pending sign-in is kept encrypted under its `state`, so a web reload or an Android process death finds it. A grant for any DID but the club's is refused, and the session lands in `GroupSessionStore` for the account that started it.

**Deleting a club (task 6.10).** group-host (since 0.8.0) has a host-specific `org.atgrp.internal.deleteGroup` (`{group}`), which its console uses. It deletes the group's account, repo, spaces and the host's state, and tombstones its `did:plc` when no steward holds a recovery key. It needs `group.configure`, and it takes the caller's service auth like the other member calls: a non-member's call is refused with `Forbidden` (`docker/scripts/clubs-host-smoke.py`). Owners get Delete club at the foot of Manage club, behind a confirm naming the club. Afterwards the app drops its session as the club and what it kept about it. Members' records in the club's spaces stay on their own PDS. The AppView drops the club when the tombstone or deleted account reaches it on Jetstream.


### D10. Place search: through the AppView, Photon locally, a hosted provider after a written yes

Create club's Home strip finds a place by name or by a pin on the map. Nothing in the app searched places before, and a search sends what the athlete types to whoever answers it, so:

- **The client never calls a provider.** It calls `app.activitytracker.place.searchPlaces` on the AppView (service auth), which asks the configured provider and answers with up to ten places: a name ("Draper, Utah"), a point and, when the provider has one, a box. The provider sees the AppView's address and the typed text, never the athlete's IP or account. The AppView limits each athlete's searches, caches answers by query for a day, and logs no query text.
- **US only for now** (`countrycode=us`), a setting rather than code.
- **Providers sit behind one interface** (`PlaceSearch`), chosen by `PLACE_SEARCH_PROVIDER`:
  - `photon`: a self-hosted [Photon](https://github.com/komoot/photon) (Apache-2.0, OSM data under ODbL) at `PHOTON_URL`. The local stack runs it as an opt-in compose profile (`places`) over GraphHopper's US dump (about 10.5 GB), fetched by `docker/scripts/fetch-photon.sh`; without it, search answers `PlaceSearchUnavailable`.
  - `geoapify`: Geoapify's free plan (3,000 requests a day; production use allowed with "Powered by Geoapify" and OSM attribution; request bodies and IPs kept 24 hours). Its pages don't say whether results may be stored permanently, which a club's public profile does, so this adapter is switched on only after Geoapify confirms that in writing. Until then production runs Photon.
  - Checked 2026-12-01 and ruled out at no cost: OpenCage (free trial is "testing only"; $50/month for production, permanent storage allowed), Stadia (free tier non-commercial; storing results needs the $80/month Standard plan), LocationIQ (storage terms contradict each other: stored "forever" but cached 48 hours on free accounts).
- **The pin needs no provider.** The Home strip also offers "Pin on the map": a map with a fixed centre mark the athlete pans under, and the place's name typed by hand. When search is unavailable, the pin is the only way.
- **What's stored** is the club's choice, rounded as `ClubPlace` requires (0.01°), and the name as chosen or typed. The page credits "© OpenStreetMap contributors" wherever a searched name shows.

### D11. Club invites live in the Inbox
DESIGN.md sends everything someone asks of the athlete to one Inbox (`graph/people-inbox`), and a new kind of request joins it rather than getting its own page. A club invite is one, so it is not a separate Invites page.
- **Sections:** the Inbox gains a Club invites section after Activity invites. Its count and the profile's Inbox entry include pending club invites.
- **Declined:** the Declined fold lists declined club invites with Accept, under a note that the athlete can still accept until the club withdraws it or it expires.
- **Older sessions:** a session without the participation scope can still decline, a mark on the device, but not accept. The Inbox asks it once to sign in again for clubs (`UiError.Kind.ClubSignInAgain`).
- **The Clubs tab:** it keeps a plain Invites row with the count while any are pending, and the row opens the Inbox. `/clubs/invites` stays a link and opens the Inbox over the Clubs tab.
- **Removed:** `ClubInvitesScreen` and its iOS view.
- **Why not keep both:** two places to answer the same invite would need to agree on every answer. The Inbox already has the decision-card, Declined and sign-in-again patterns, so one place costs less.

## Risks / Trade-offs

- **[The Atmosphere Groups spec and Spaces are both beta and may break.]** → Pin the spec commit for the lexicon copies and the host image by digest. Keep `org.atgrp` behind one client facade and one AppView module, and add a contract test against the pinned host in the docker stack.
- **[group-host might not admit a repo-less `did:web` reader.]** → Task 1 is a spike, with the D2 fallback written down.
- **[An admin removes the `app` role and the club goes dark.]** → The settings switch names the consequence. The AppView keeps the last synced `meta` read-only for 24 hours (as with `SpaceNotFound`), then drops the club's private rows.
- **[Writes as the club bypass the outbox, so they fail offline.]** → This is accepted: admin actions are rare and need the host's answer, such as `canAssign` checks.
- **[Handles on a clubs subdomain need DNS and TLS for wildcard handles.]** → The operator sets this up once, and the docker stack uses `*.clubs.test`.
- **[The private member list is held by the AppView.]** → It is served by the club's own policy (D5), dropped with the club, and named in the privacy statement.

## Migration Plan

- **No data migration**, since the tables are new.
- **Rollout order:** deploy group-host, then deploy the AppView with discovery, then clients behind a "Clubs" feature flag until the spike's fallback is ruled out.
- **Rollback:** hide the tab. Clubs created in the meantime stay valid Atmosphere groups on our host.

## Open Questions

- The web app and hosts without CORS. group-host 0.8.0 sent no CORS headers, so the web app couldn't call it (found in 7.1) and our local host sat behind a proxy; 0.9.0 answers any origin and its preflights on every route, so the proxy is gone. A club on someone else's host that runs an older release, or sends no CORS, stays unreachable from the web app; Android, iOS and desktop are unaffected.
- The clubs' handle domain (`name.clubs.<domain>`), settled when deploying (BACKLOG.md, Before deploying). A taken handle isn't replaced by a random slug: Create club asks the host's `checkAddress` as the handle is typed and says it's taken, and a `HandleNotAvailable` from `provisionGroup` says the same. Any club can later switch to its own domain handle, and add-trail-stewards builds organization identity on that.
- The form of the invite URI `requestJoin` takes. The lexicon says `at-uri`, but an inbox record's URI is a space record URI (`at:space/…`), which the client sends as written. Confirm against the host on the local stack (7.1).
- Whether Geoapify allows storing a searched place permanently on its free plan (D10). Until it says yes in writing, production place search runs Photon.
- Who our deployed host starts clubs for (group-host 0.10.0's founders), settled when deploying: `INVITE_REQUIRED=false` lets anyone signed in create one, by the app or by service auth straight to the host; leaving it on means admitting each athlete (`atgrp admin founder add`, or an invite code they redeem). Either way the app should say what `NotAllowed` from `provisionGroup` means rather than a generic failure.
- Deleting a club goes through a host-specific method (`org.atgrp.internal.deleteGroup`), not the `org.atgrp` spec. A club on another host may not offer it, and Delete club then says it failed. Ask upstream to standardise it.
- The exact size cap for cover images: start with the spec's avatar limit (2 MB) and tune it once real covers are up (BACKLOG.md, Before deploying).
