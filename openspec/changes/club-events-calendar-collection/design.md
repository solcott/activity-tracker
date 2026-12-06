# Design

## Context

See proposal.md, Why. Today one `app.activitytracker.space.clubEvents` space per club (key `self`) holds five collections: `calendar.event` and `club.eventDetails` (club's copy), `calendar.rsvp` and `club.rsvpDetails` (members' copies) and `com.atproto.label.record` (club's copy). The AppView syncs it through `ClubSpaces` with the `app` role and indexes by `ClubSpaceTypes` (`index/ClubIndex.kt`). Clients reach it through `clubEventsSpace(club)`, scope checks in `SpaceScopes`, the club's group session grant in `ClubSpacePolicies` and the member grant in `AtprotoConfig`.

Four facts shape the design:
- **A space may hold any record type.** Proposal 0016 says so, and a type's declared collections are only the default for a `space:` grant that names none (Research). PDS 0.6.0 behaves that way: it checks a write against the session's grant alone, and mints a grant that names its collections as asked (Spike findings). Our clients always name them.
- **Other calendar apps read by collection.** A calendar app looks for `calendar.event` and `calendar.rsvp` records. Records of other collections in the same space don't change what it shows.
- **The PDS resolves the declaration by lexicon resolution.** `lexicon.community`'s authority publishes `calendar.collection`, and locally `lexicons.test` serves a copy under the same NSID, which `publish-lexicons.sh` already publishes (Spike findings).
- **The type is a draft, and we're pre-production.** It was added 2026-11-16. Nothing deployed holds club events, so a change upstream, or this move, costs only local and test data.

## Goals / Non-Goals

**Goals**
- Other calendar apps a member uses can read their club's events and write their RSVPs.
- Pace groups, the cap, series, routes and moderation keep working unchanged for our clients.
- One space per club for events, as today, so sync, scopes and labels keep their current shape.

**Non-Goals**
- Keeping local or test clubs' existing events. They're dropped (decision 3).
- Public events readable without the AppView. Spaces stay member-only, as today.
- Reading events another app writes into a club's space as anything but plain calendar events. They already read as workouts with no details.
- Contributing upstream changes to the community lexicon. We ask (task 1.3), but don't depend on it.

## Decisions

### 1. One space, of the community calendar type

A club's events space becomes a `community.lexicon.calendar.collection` space, key `self`, holding the same five collections as today. `app.activitytracker.space.clubEvents` is retired: its lexicon and generated `ClubEventsSpaceType` go, and `Nsid.SPACE_CLUB_EVENTS` names the calendar type. The `club.eventDetails` and `club.rsvpDetails` records stay, keyed by their event or RSVP as now. Grants name every collection they write, so the declaration's default of events and RSVPs never narrows ours.

Alternatives:
- **Two spaces, joined by key.** Events and RSVPs in the calendar space, details, pace groups and labels in `clubEvents`. This was the plan while we believed the PDS enforced declarations. It doubles sync and scope work and needs a cross-space label rule, for a boundary the protocol doesn't draw. Rejected.
- **Fold details into the event record as unknown fields.** Other apps may drop them when they rewrite the event, and we'd be trusting fields on a record we don't own. Rejected.
- **Details in the club's repo, public.** RSVP details are a member's, and repo records are public. Rejected.
- **Stay in our own type.** No interoperability. Kept as the fallback if upstream objects (task 1.3).

### 2. Labels stay beside what they label

The club's `com.atproto.label.record` labels stay in the club's own copy of the events space, the same space as the events and RSVPs they're about. clubs/club-moderation and the AppView's same-space rule (`api/ClubLabelViews.kt`, `index/ClubLabelIndex.kt`) are unchanged; only the space type in the URIs differs. Other calendar apps ignore labels, as they would in any design.

### 3. No migration: local clubs' events are dropped

Nothing deployed holds club events, so there's no copy step and no dual read. After the switch, a club's old `clubEvents` space is ignored by clients and the AppView. The AppView's ordinary drop wouldn't reach it: once the type is no club space, `dropClubSpace` doesn't cover it, and a leftover `space_sync` row would be routed to the athlete handler, its key being `self`. So a data migration (V98) deletes every event, RSVP, writer and link row (all read from old spaces), the old spaces' labels and their `space_sync` rows, keeping feed tokens. Local stacks reset or re-create test clubs (`scripts/dev.sh --reset`, or "Turn on events" on an existing club, which creates the new space). If clubs have real members before this lands, this decision is revisited first.

### 4. No gate

Group 1 proved resolution in production and locally. The draft's churn costs only local data while we're pre-production, and the mirror's drift check flags any change to the vendored JSON when we re-pin. Groups 2 to 4 may start now. The courtesy question to upstream (task 1.3) waits on the pre-1.0 checklist (`docs/release-checklist.md`) and blocks nothing; an answer that objects to sibling collections sends us to the fallback in decision 1.

## Risks / Trade-offs

- [Another calendar app a member grants read access to calendar spaces can also read our detail records in them, since read access ignores collection] → They hold caps, routes, pace groups and labels, which members can already see. Accepted.
- [The draft changes its key or collections] → Pre-production, so we re-pin and reset. The drift check catches the change.
- [A later PDS enforces declared collections] → Against proposal 0016 as written. If it happens, the two-space alternative is the fallback, with no data to migrate before launch.
- [Other apps write events into the space as the club, or other collections into members' copies] → Events already read as events with no details. Collections the AppView doesn't index are ignored.
- [Sessions without the new grant] → The existing sign-in-again path (`ScopeMissingError`, `UiError.Kind.SignInAgain`), as for every scope change.

## Migration Plan

1. Group 1 has landed: the type is vendored and mirrored, and resolution is proven.
2. Land groups 2 to 4 together. The OAuth scopes name the calendar type, so members and club sessions sign in again on their next event write.
3. Reset local stacks, or turn events on again for existing test clubs.

Rollback: revert the client and AppView. Records written in calendar spaces are then ignored, as old `clubEvents` spaces are after the switch.

## Research (2026-12-06)

- **Proposal 0016** ([bluesky-social/proposals](https://github.com/bluesky-social/proposals/blob/main/0016-permissioned-data/README.md)): a space type's `collections` are those clients "should expect"; all spaces "may contain records of any type"; a declaration may list collections "from any NSID domain"; an omitted `collection` in a `space:` scope defaults to the declaration's, and clients may request broader permissions. Apps wanting a fixed set should enumerate collections.
- **Upstream calendar README** (tangled.org/lexicon.community/lexicons, `community/lexicon/calendar/README.md` at `6276dfc7`): describes the type as a draft holding ordinary `event` and `rsvp` records, with access up to the space's policy. It says nothing against other collections. The "never extend" rule we had cited is our own vendoring README's, about the record schemas.
- **Nick Gerakines, "Permissioned Data Shapes: Private Events"** ([leaflet](https://ngerakines.leaflet.pub/3mqxalpvn4k2e)): the same space type for private events, in a strawman whose declaration lists `app.bsky.feed.post` beside events and RSVPs for discussion, noting the protocol doesn't constrain which collections a space holds.

## Spike findings (task 1.2, 2026-12-06, `@atproto/pds` 0.6.0)

**Resolution in production.** `_lexicon.calendar.lexicon.community` has TXT `did=did:plc:mtr7qrqtcyseedx3jyr5o7db` (`lexicons.lexicon.community`, PDS `eurosky.social`). That repo holds `com.atproto.lexicon.schema/community.lexicon.calendar.collection`, identical to our vendored copy at `6276dfc7` (`jq -S` diff, `$type` aside), as well as `calendar.event` and `calendar.rsvp`. A PDS with no lexicon override resolves it from there.

**Resolution locally.** With `PDS_LEXICON_AUTHORITY_DID` set, the PDS sends every NSID to that DID (`context.js`, `onResolveAuthority` returns `cfg.lexicon.didAuthority`), so the real authority is never asked. `docker/scripts/publish-lexicons.sh` publishes every `"type": "space"` file under `lexicons/`, so the vendored `collection.json` now goes to `lexicons.test` like ours. Checked by a pushed authorization request as a loopback client (`http://localhost?redirect_uri=…&scope=…`, no sign-in) and loading `/oauth/authorize` with browser fetch-metadata headers:
- `space:community.lexicon.calendar.collection`: 200; the consent page lists `calendar.event` and `calendar.rsvp`. The PDS log has `Resolved lexicon DID … did:plc:7yd3kz5gfeob4apviqtbrnvn hook` (`lexicons.test`) and `Fetched lexicon`.
- `space:app.activitytracker.space.clubEvents` (control): 200.
- `space:community.lexicon.calendar.nonexistent` (control): 303 to the client with `error=invalid_scope`, "Unable to retrieve space declarations".

Task 4.1 is therefore mostly done by vendoring: `dev.sh` publishes the declaration on every `up`.

**Collections aren't enforced by the declaration.**
- `com.atproto.space.putRecord` checks only `auth.credentials.permissions?.assertSpace(ref, {action, collection})`, the session's scope. A password session has no permissions and isn't checked.
- The OAuth provider (`lexicon-manager.js`) fills in a declaration's collections only for a bare `space:<type>`. A grant with `collection=` is passed through as asked, and the declaration becomes optional, for the consent page only.
- A pushed authorization request for `space:community.lexicon.calendar.collection?authority=*&collection=community.lexicon.calendar.rsvp&collection=app.activitytracker.club.rsvpDetails` was accepted (consent page 200, listing both).
- The PDS's own `ScopePermissions` (`@atproto/oauth-scopes` 0.6.0, run in the container) with that grant allows creating `club.rsvpDetails` in `at:space/<club>/community.lexicon.calendar.collection/self`. With only the declared collection it refuses it (`ScopeMissingError`), as with today's grants.

So nothing in the PDS keeps our collections out of a calendar space, and Research below shows that's by design. Decision 1 follows from it.

**Live member sign-in (2026-12-06).** alice.test stood in for the club: `createSpace` of `community.lexicon.calendar.collection` (skey `calspike`, `memberspace` policy), with bob.test added by `putMembers` as a writer. bob.test then signed in through the PDS's own consent page from a throwaway loopback client (DPoP, PKCE, pushed authorization request) and wrote into his copy of the space with the token:

| Requested grant | Granted | `calendar.rsvp` | `club.rsvpDetails` |
|---|---|---|---|
| `space:…calendar.collection?authority=*` | filled in: `collection=…calendar.event&collection=…calendar.rsvp` | written | refused, 403 `ScopeMissingError` |
| `…?authority=*&collection=…calendar.rsvp&collection=app.activitytracker.club.rsvpDetails` | as asked | written | written |

Each written record was deleted again, then the space was deleted. So a member can RSVP in a calendar space, and the declaration limits a write only when the sign-in leaves the collections to it.
