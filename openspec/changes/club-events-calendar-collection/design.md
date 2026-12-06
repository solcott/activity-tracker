# Design

## Context

See proposal.md, Why. Today one `app.activitytracker.space.clubEvents` space per club (key `self`) holds five collections: `calendar.event` and `club.eventDetails` (club's copy), `calendar.rsvp` and `club.rsvpDetails` (members' copies) and `com.atproto.label.record` (club's copy). The AppView syncs it through `ClubSpaces` with the `app` role and indexes by `ClubSpaceTypes` (`index/ClubIndex.kt`). Clients reach it through `clubEventsSpace(club)`, scope checks in `SpaceScopes`, the club's group session grant in `ClubSpacePolicies` and the member grant in `AtprotoConfig`.

Three facts constrain the design:
- **The PDS enforces a session's scope, not a space type's declaration.** A write to a space is checked only against the session's `space:` grant (`ScopeMissingError`). A bare `space:<type>` grant is filled in from the type's declaration at sign-in, but a grant that names its collections is minted as asked, even when they aren't declared. Our clients always name them. So nothing in the PDS stops `club.rsvpDetails` going into a `calendar.collection` space; only the community type's declaration and README say it doesn't belong there. See Spike findings.
- **The PDS resolves the declaration by lexicon resolution.** `lexicon.community`'s authority publishes `calendar.collection` as a lexicon record, and locally `lexicons.test` serves a copy under the same NSID. See Spike findings.
- **The type is a draft.** It was added 2026-11-16 and its README calls it a draft for permissioned data.

## Goals / Non-Goals

**Goals**
- Other calendar apps a member uses can read their club's events and write their RSVPs.
- Pace groups, the cap, series, routes and moderation keep working unchanged for our clients.
- Existing clubs move without losing events or answers.

**Non-Goals**
- Public events readable without the AppView. Spaces stay member-only, as today.
- Reading events another app writes into a club's calendar space as anything but plain calendar events. They already read as workouts with no details.
- Contributing upstream changes to the community lexicon. We ask, below, but don't depend on it.

## Decisions

### 1. Two spaces, joined by key

Events and RSVPs go in a `calendar.collection` space. Details, pace groups and labels stay in `space.clubEvents`, whose collections drop the two calendar ones. Each detail record keeps its event's or RSVP's key, as now, so the join is the same one the AppView and clients already make. Only the space URI in it changes.

Alternatives:
- **Fold details into the event record as unknown fields.** The record keeps unknown fields, so this would round-trip. But the community lexicon's README forbids extending its records, other apps may drop the fields when they rewrite, and our validation would mean trusting fields on a record we don't own. Rejected.
- **Details in the club's repo, public.** Pace groups and caps aren't secret, but RSVP details are a member's, and repo records are public. Rejected.
- **Stay in our own type and wait.** No interoperability until upstream allows extensions. Kept as the fallback if the gate in decision 4 never opens.

### 2. Labels live in the details space and may name calendar-space records

`calendar.collection` can't hold `com.atproto.label.record`, so the club's labels about events and RSVPs go in the club's own copy of the details space. clubs/club-moderation already allows this: a label counts when the club wrote it in one of its spaces, about a subject in one of its spaces. The code is narrower. It honours a label only about a record in the same space, and that check widens for this pair of spaces only (`api/ClubLabelViews.kt`'s event and RSVP patterns, `index/ClubLabelIndex.kt`). Labels about anything else stay same-space.

### 3. Migration by copy, original kept until the copy is indexed

Only an account can write its own copy, so each client moves its own records: an organiser's client the club's events, each member's client their RSVPs. A copy keeps its key. The AppView reads both spaces during the move. Where an event exists in both, the calendar-space one wins. An RSVP in the details space counts for its event wherever the event is. The client deletes an original only after the AppView lists the copy, so a crash mid-move leaves both, and both read as one. The AppView's dual read is removed in a later change, once every local and test club has moved. That's a small set pre-launch.

### 4. Gated rollout

Tasks group 1 lands first and alone: vendoring the type, mirroring it, and a spike against a PDS. The client and AppView move (groups 2 to 4) starts only when:
- a PDS resolves `community.lexicon.calendar.collection` from its authority, and the local stack can do the same, by proxy or by publishing a copy under the same NSID on the local lexicon authority;
- the Lexicon Community has marked the type stable, or answered that no breaking change is planned.

If upstream says it will allow extension collections, decision 1 collapses to one space and this design is revised first.

## Risks / Trade-offs

- [Two spaces per club double sync work and failure modes] → The syncer already handles four club spaces. Each space backs off on its own, and an event missing its details reads with defaults, as it does for other apps' events today.
- [The draft changes its key or collections] → The gate. The mirror's drift check also flags any change to the vendored JSON on the next bump.
- [A member never opens the app after the update, so their RSVP never moves] → The AppView's dual read counts it. When the dual read is removed, it's lost. That's acceptable pre-launch, and should be revisited if clubs have real members by then.
- [Other apps write events into the calendar space as the club] → They already can in today's space. They read as events with no details.
- [Sessions without the new grant] → The existing sign-in-again path (`ScopeMissingError`, `UiError.Kind.SignInAgain`), as for every scope change.

## Migration Plan

1. Land group 1. Nothing changes for users.
2. When the gate opens, land groups 2 to 4 together. The OAuth scope gains the calendar space, so members and club sessions sign in again on their next event write.
3. Clients copy as described in decision 3, and the AppView serves both spaces.
4. A follow-up change removes the dual read, and `calendar.event`/`calendar.rsvp` reading from the details space.

Rollback before step 4: revert the client and AppView. The originals are still in the details space until each copy is indexed, and copies already indexed are plain calendar records that the reverted AppView ignores.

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

So the premise of decision 1 is false for this PDS version. Keeping details out of the calendar space is still the community type's contract (its declaration and README), and another PDS or a later release may enforce declarations. That is a choice to make before group 2, not something this spike settles; see task 1.3.

**Live member sign-in (2026-12-06).** alice.test stood in for the club: `createSpace` of `community.lexicon.calendar.collection` (skey `calspike`, `memberspace` policy), with bob.test added by `putMembers` as a writer. bob.test then signed in through the PDS's own consent page from a throwaway loopback client (DPoP, PKCE, pushed authorization request) and wrote into his copy of the space with the token:

| Requested grant | Granted | `calendar.rsvp` | `club.rsvpDetails` |
|---|---|---|---|
| `space:…calendar.collection?authority=*` | filled in: `collection=…calendar.event&collection=…calendar.rsvp` | written | refused, 403 `ScopeMissingError` |
| `…?authority=*&collection=…calendar.rsvp&collection=app.activitytracker.club.rsvpDetails` | as asked | written | written |

Each written record was deleted again, then the space was deleted. So a member can RSVP in a calendar space, and the declaration limits a write only when the sign-in leaves the collections to it.
