# Proposal

## Why

Athletes train with clubs: a Saturday ride group, a running crew, a masters swim team. The app has no way to gather them. Atmosphere Groups (`org.atgrp.*`, https://www.atmospheregroups.org/, beta) is the emerging open spec for groups on atproto. A group is its own account, holding membership, roles and join policy in spaces, so a club made here is a real atproto group that other apps can read and join. It builds on the Spaces work our AppView and clients already do. This change adds the club itself. The feed, stats, discussions, events and moderation follow as their own changes (`add-club-activity-feed`, `add-club-stats`, `add-club-discussions`, `add-club-events`, `add-club-moderation`). Last comes `add-trail-stewards`, which lets verified trail organizations post trail status, notices and work days to the trails they look after.

## What Changes

- **Our own group host.** Run the pinned reference host (`bluesky-social/group-host`) beside the AppView, locally in the docker stack and in production, with the app registered as its provisioning client.
- **Create a club.** One step from the app: the host provisions a group account, and the app writes the club's `org.atgrp.about` (name, description, avatar, website) and `org.atgrp.config` (join policy `open`, `approval` or `invite`). It also creates a club space of ours (`app.activitytracker.space.club`, readable by the same people as `meta`, since the host lets a club write only `about` and `config` in `meta`) and writes our `app.activitytracker.club.profile` there: sports, home location and area, cover photo, and a `kind` (`club`, or `organization` for trail organizations and other local groups, used by a later change). The creator becomes its admin.
- **Roles.** Every club the app creates has `owner`, `admin`, `moderator`, `member` (the default) and `app` roles. The creator is its first owner.
  - A club has one to three owners, and only owners add or remove admins and owners, change roles, or delete the club.
  - Admins run the club day to day.
  - The `app` role is held by the AppView's DID and lets it read the club's spaces so it can serve them.
- **Handing over.** An owner can make a member an admin or an owner, and can hand the club over: make a member owner and step down in one step. Stepping down drops their access to act as the club.
- **Join and leave.** An open club admits at once, an approval club queues a request that admins approve or deny, and an invite-only club admits only with an invite. Members can leave, and a requester can cancel. A member counts only when both the club's `org.atgrp.membership` and the member's `org.atgrp.confirmation` exist.
- **Invites.** Admins invite athletes by handle. Invites arrive in the invitee's `org.atgrp.inbox` space and show in the app's Inbox beside follow requests and activity invites, where the invitee accepts or declines.
- **A Clubs tab** between Search and You, holding My clubs, a row opening the Inbox while invites are pending, clubs near you and Create club.
- **Club page and search.** A club page whose header is a mosaic of the cover photo and a home-area map, with header, about, rules, member count and members. A My clubs list. A search over public, listed clubs by name, sport and place.
- **Club settings.** Admins edit about, profile and join policy, manage rules and join requests, and promote, demote or remove moderators and members. Owners also manage admins and owners, hand the club over and delete it.
- **AppView.** It discovers clubs from `org.atgrp.declaration` records on Jetstream, syncs each club's `meta` and `members` spaces as a syncer, indexes clubs and confirmed members, and serves `app.activitytracker.club.*` queries. Clients also announce a club with `club.notifyClub`, because our relay may not crawl group hosts. A non-public club's members are served only to its members.
- **Clients.** A user session gains the scopes for joining, leaving and the invites inbox. An admin gets a group session per club for writes as the club.

## Capabilities

### New Capabilities
- `clubs/club-hosting`: our group host, provisioning, the `app` role and its grants, group sessions for admins.
- `clubs/club-records`: the club's records and where each lives (`about`, `config`, `club.profile`, roles, rules), and which the AppView indexes.
- `clubs/club-membership`: join policies, requests, approval, leaving, removal, role changes and the bidirectional membership rule.
- `clubs/club-invites`: inviting, the inbox space, answering in the app's Inbox, revoking and expiry.
- `clubs/club-page`: the club page, My clubs and admin settings in the clients.
- `clubs/club-search`: which clubs search lists, to whom, and how it filters.

### Modified Capabilities
- `graph/people-inbox`: the Inbox also counts, lists and answers club invites, keeps declined ones in Declined with Accept, and `/clubs/invites` opens it.
- `spaces/client-protocol`: clients also ask for the `org.atgrp` participation scope and the inbox space scope, and keep a group session per administered club.
- `spaces/appview-syncer`: the AppView also syncs club `meta` and `members` spaces, read under the `app` role rather than a managing-app policy, and indexes only club records from them.

## Impact

- New lexicons `app.activitytracker.space.club` (a space type), `app.activitytracker.club.profile`, `club.getClub`, `club.getClubs`, `club.searchClubs`, `club.getMembers`, `club.getClubViews` and `club.notifyClub`, plus a Kotlin mirror of the `org.atgrp` records and methods in `core/lexicon`.
- AppView: club discovery, club space sync, the `clubs`, `club_members` and `club_roles` tables (Flyway), routes and views. The privacy statement in CLAUDE.md gains club member lists.
- Docker stack: a pinned `group-host` service, its `PROVISIONING_CLIENTS` and OAuth client config, and `scripts/dev.sh`.
- Clients: OAuth scopes, a group-session store, new `feature/club/{api,presenter,ui}` modules, `:app-fixtures` samples, a Clubs destination, deep links, and SwiftUI screens.
- Dependencies: the group-host image, which is beta like Spaces.
