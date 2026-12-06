# Design

## Context

See proposal.md, Why. Today one `app.activitytracker.space.clubEvents` space per club (key `self`) holds five collections: `calendar.event` and `club.eventDetails` (club's copy), `calendar.rsvp` and `club.rsvpDetails` (members' copies) and `com.atproto.label.record` (club's copy). The AppView syncs it through `ClubSpaces` with the `app` role and indexes by `ClubSpaceTypes` (`index/ClubIndex.kt`). Clients reach it through `clubEventsSpace(club)`, scope checks in `SpaceScopes`, the club's group session grant in `ClubSpacePolicies` and the member grant in `AtprotoConfig`.

Three facts constrain the design:
- **The PDS enforces a space type's collections.** A session's `space:` grant is filled in from the type's declaration at sign-in, and a write outside it is refused (`ScopeMissingError`). So a `calendar.collection` space can hold only `calendar.event` and `calendar.rsvp`.
- **The PDS resolves the declaration by lexicon resolution.** Locally `PDS_LEXICON_AUTHORITY_DID` serves our own lexicons from `lexicons.test`. `community.lexicon.calendar.collection` would resolve through `lexicon.community`'s authority, which has to publish it as a lexicon record. Whether it does, and whether a PDS can be pointed at it locally, is unknown.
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

## Open Questions

- Whether `lexicon.community` publishes its lexicons as records for resolution, or only on Tangled. Decided by spike 1.2. It changes only how the local stack and production PDS resolve the type, not the design.
