# Proposal

## Why

`app.activitytracker.club` is the largest namespace still mirrored by hand. It has 26 defs, 5 records and 17 methods, spread over about 1,000 lines in `app/Clubs.kt`, `app/ClubEvents.kt` and `app/ClubDiscussions.kt`. Every club lexicon change needs a hand edit, and `LexiconMirrorTest` only catches the drift afterwards. Every namespace it refers to except `feed` is generated now: `actor`, `moderation`, `community.lexicon` and `org.atgrp`. Generating it leaves `feed` as the last hand-written namespace.

## What Changes

- Add `app.activitytracker.club` to the overrides' `generated` list. Delete its hand-written schema types from `Clubs.kt`, `ClubEvents.kt` and `ClubDiscussions.kt`.
- **Names stay.** `kotlin` overrides keep every current class name the convention doesn't give: `ClubPlace`, `ClubProfileRecord`, `ClubViewBasic`, `ClubEventView`, `ClubEventDetailsRecord.PaceGroup`, `ClubThreadRecord`, the `ClubThreadEmbed` and `ClubThreadEmbedView` unions, and the rest.
- **Constants objects.** Each one that is a field's `knownValues` gets a `constants` override:
  - `ClubKind`, `ClubVisibility`, `ClubAccess` and `ClubMemberListVisibility`
  - `ClubEventKind`, `ClubEventRouteKind`, `ClubEventsWhen` and `ClubPinKind`
  - `ClubRankBy`, `ClubStatsPeriod` and `ClubStatSport`

  `ClubRole` is no lexicon's `knownValues`, so it stays hand-written.
- **Helpers become extensions** in those same files, with call sites reading the same:
  - `ClubKind.of`, `ClubEventKind.of` and `ClubPinKind.of`
  - `ClubLabelReason.of`
  - `ClubStatSport`'s `of`, `hasDistance`, `rankings` and `maxSpeedMmPerS`
  - `ClubEventView`'s `cancelled`, `rescheduled`, `full` and `rkey`
  - query constants no field states: `GetClub.NOT_FOUND`, `GetClubViews.MAX_CLUBS`, `GetMembers.MAX_ACTORS`, `GetUpcomingEvents.MAX_LIMIT`
  - limits no field states
- **Limits.** Limits the lexicon states take the generated names (`MAX_<FIELD>`, `MAX_<FIELD>_LENGTH`, `MAX_<FIELD>_GRAPHEMES`), and callers follow.
- **Swift.** The iOS app reads one of those helpers as a member: `event.cancelled` in `ClubEventCard.swift`. An extension isn't a member in Swift, so `ClubEventTexts` gains `cancelled(event:)`, which the card calls instead.
- **`Nsid`.** The `CLUB_*` constants alias the generated `TYPE` and `NSID`.
- **No serialized change.** No serialized form, package or class name changes. Positional calls are named by the old parameter order.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `dev/lexicon-mirror`: adds that a helper the iOS app reads as a member of a schema type stays reachable from Swift once the type is generated.

## Impact

- **`core/lexicon`:** the three club files shrink to helpers and extensions, and `lexicon-overrides.json` gains the club entries. `config/detekt/generated-lexicon.yml` is regenerated.
- **Dependents:** imports, renamed limits and named arguments.
  - `core/data`: clubs, calendar feed (`EventIcs`), export
  - `feature/club/*`, `feature/clubs/*` and `feature/invites/*`
  - `app/common/{api,ui}` and `app/fixtures`
  - `server/appview`: club index, views and routes, `CalendarFeed`
  - `server/segment-importer`, where it uses club types
- **iOS:** `ClubEventCard.swift` changes. Both of the iOS build's Swift-export checks must pass: the stub check and `checkSwiftExportSources`.
- **No behaviour change.** No lexicon JSON changes beyond descriptions that take over KDoc. No AppView migration, no client data change.
