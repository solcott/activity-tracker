# Design

## Context

The generator (`:tools-lexicon`) already writes `actor`, `gear`, `graph`, `importer`, `moderation`, `place`, `space`, `community.lexicon` and `org.atgrp`. The pattern is settled:
- names the convention doesn't give come from `kotlin` overrides
- open enums come from `constants` overrides, which may be shared by several fields (`ModStatus`)
- helpers live as extensions in the hand-written file beside the types
- records carry `TYPE` and methods carry `NSID`, which `Nsid` aliases
- the generator writes the detekt list, and positional calls are named by the old parameter order

What the survey of `club` found:

- **Hand-written mirror.** It spans three files:
  - `app/Clubs.kt` (427 lines): profile, views, member and stats types, the club queries, `notifyClub`
  - `app/ClubEvents.kt` (266 lines): event details, RSVP details, event views and queries, the calendar-feed procedures
  - `app/ClubDiscussions.kt` (309 lines): thread and pin records, the thread embed unions, `RichTextFacet`, the thread view
  
  `ClubStatSport.kt` holds the stat sports and their rules.
- **Refs out of the namespace:**
  - generated: `actor.defs#profileViewBasic`, `moderation.defs#label`, `org.atgrp.mod.defs#reasonType` and the calendar statuses
  - external: `com.atproto.repo.strongRef`, `com.atproto.label.defs#labelValueDefinition`, `app.bsky.richtext.facet` (`RichTextFacet`)
  - hand-written `feed`: `defs#activityView`, `#segmentViewBasic`, `#diveSiteViewBasic` and `#imageView`, and `activity#image` (already `ActivityMedia.Image`)
- **Open enums.** These fields' `knownValues` match an existing constants object:

  | Fields | Object |
  |---|---|
  | `clubViewBasic.kind`, `profile.kind` | `ClubKind` |
  | `clubViewBasic.visibility` | `ClubVisibility` |
  | `clubViewBasic.access` | `ClubAccess` |
  | `clubView.memberListVisibility` | `ClubMemberListVisibility` |
  | `eventView.kind`, `eventDetails.kind` | `ClubEventKind` |
  | `eventRoute.kind` | `ClubEventRouteKind` |
  | `getEvents.when` | `ClubEventsWhen` |
  | `threadView.pin`, `pin.kind` | `ClubPinKind` |
  | `getClubStats.period`, `getClubLeaderboard.period` | `ClubStatsPeriod` (aliases `BoardPeriod` today) |
  | `getClubLeaderboard.rankBy` | `ClubRankBy` |
  | `getClubStats.sport`, `getClubLeaderboard.sport` | `ClubStatSport` |

  Three others take existing objects:
  - `clubViewBasic.joinPolicy` takes `JoinPolicy` (atgrp)
  - `eventView.status` takes `CalendarEventStatus`
  - `eventViewerState.rsvp` and `attendeeView.rsvp` take `CalendarRsvpStatus`
  
  `profile.sports[]` and `ClubRole` match nothing in this list.
- **Behaviour on schema types:**
  - `ClubKind.of`, `ClubEventKind.of` and `ClubPinKind.of`
  - `ClubLabelReason.of`
  - `ClubStatSport`'s rules
  - `ClubEventView`'s computed `cancelled`, `rescheduled`, `full` and `rkey`
  - companion limits such as `ClubProfileRecord.MAX_SPORTS`, `MIN_SPORTS` and `MAX_PLACE_NAME`, `PaceGroup`'s `MAX_*` and `MIN_CAP`, and `ClubThreadRecord`'s `MAX_*`
  - query constants: `GetClub.NOT_FOUND`, `GetClubViews.MAX_CLUBS`, `SearchClubs.MAX_QUERY_LENGTH`, `GetMembers.MAX_ACTORS`, `GetUpcomingEvents.MAX_LIMIT`
- **Shared method shapes.** `GetCalendarFeed` and `ResetCalendarFeed` share one `Input`/`Output` pair by hand.
- **Existing overrides.** `club.defs#area`, `#labelReason`, `#leaderEntry`, `#statsTotal`, `#threadView` and `club.notifyClub` already have overrides (`Long`s, names, a `JsonObject` output), and these carry over.
- **Swift.** The iOS app reads one member off a club schema type: `event.cancelled`, four times in `iosApp/iosApp/Design/ClubEventCard.swift`. Swift export turns a Kotlin extension into a top-level function, not a member, so that read would stop compiling. The card already reads its other derived values from `ClubEventTexts.shared` (`:app-common-api`): `dateBlock(event:)`, `badges(event:)` and `timeSpan(event:)`.

## Goals / Non-Goals

**Goals:**
- Generate `club` with no change to any serialized form, class name or package.
- Keep every Kotlin call site's spelling (with an import added). Keep every call's meaning by mapping positional arguments by the old order.
- Keep the iOS app building, with the stub check clean.

**Non-Goals:**
- Generating `feed`. That's the last namespace and a later change.
- Generator features. The survey found nothing the generator can't already express. If the drift check shows a gap, it is fixed in group 1 with a fixture test, as before.
- Changing a limit's value, a privacy rule or a club role.

## Decisions

1. **Keep names with `kotlin` overrides.** This covers every def whose current class the convention doesn't name. Examples: `defs#place` → `ClubPlace`, `profile` → `ClubProfileRecord`, `eventDetails#paceGroup` → `ClubEventDetailsRecord.PaceGroup`, `thread#activity` → `ClubThreadEmbed.Activity`. The apply step lists them from the drift check's report, not by hand.
   - Refs into hand-written `feed` defs are named by convention, or by a `kotlin` override on the `feed` def where the class is named otherwise. The drift check ties each override to its def.
2. **The two thread unions stay open unions** through `union` overrides naming `ClubThreadEmbed` and `ClubThreadEmbedView`:
   - each keeps an `Unknown` member
   - `ClubThreadEmbedView.Unavailable` stays a member, because the lexicon declares it
   - the hand-written `OpenUnionSerializer` for `ClubThreadEmbed` goes, since the generator writes its own
3. **Constants overrides for the eleven objects in the table.** `ClubStatsPeriod` becomes generated literals. A test asserts that `ClubStatsPeriod` and `BoardPeriod` still agree, because the AppView's period windows are shared.
   - `ClubStatSport`'s rules become extensions on the generated object, in `ClubStatSport.kt`.
   - `ClubRole` stays hand-written, since no lexicon lists the role keys.
4. **Members become extensions** in the hand-written files: the `of`s, `ClubLabelReason.of`, `ClubEventView`'s four computed properties, and the limits and query constants no field states. Limits a field states take the generated names, and callers follow.
5. **Swift reads `cancelled` through `ClubEventTexts`.**
   - `ClubEventTexts` gains `fun cancelled(event: ClubEventView): Boolean`, which returns the extension's value.
   - `ClubEventCard.swift`'s four reads call `texts.cancelled(event:)`.
   - Only `cancelled` has a Swift reader. `rescheduled`, `full` and `rkey` get no Swift counterpart until one needs it.
   - *Alternative:* a generator option to write computed members into a generated class. Rejected: it puts app logic into generated code for one property.
   - *Alternative:* compute the value in Swift from `event.status`. Rejected: it copies the calendar-status rule into a second language.
6. **`GetCalendarFeed` and `ResetCalendarFeed`.** Each gets its own generated `Input`/`Output` if the lexicons declare them separately, and callers name the one they call. The apply step confirms no shared type is needed.
7. **Named arguments by the old order.** Every positional call that detekt reports is mapped through the pre-change signatures (`git show HEAD:<file>`), then checked against the generated names. Any call whose meaning the new order would have changed goes in the commit message as a fixed bug.

## Risks / Trade-offs

- **Caller churn.**
  - **Risk:** club types are read across `core/data`, five features, the shared UI and the AppView's club index and views.
  - **Mitigation:** helpers keep their spelling, so most edits are imports and limit renames.
- **Union serializer.**
  - **Risk:** the thread embeds are written to members' discussion spaces, and an embed type the generator writes differently would change stored records.
  - **Mitigation:** the existing round-trip tests for known and unknown embeds stay, and the AppView's discussion tests run in `check`.
- **Period agreement.**
  - **Risk:** `ClubStatsPeriod` stops aliasing `BoardPeriod`.
  - **Mitigation:** the agreement test in decision 3.
- **Swift export.**
  - **Risk:** a new signature could fail the export checks.
  - **Mitigation:** generated signatures pass `checkSwiftExportSources` by construction, and the iOS build's stub check covers `ClubEventTexts` and the club contracts.
- **Doc comments.**
  - **Risk:** hand-written KDoc that the descriptions lack would be lost.
  - **Mitigation:** what matters moves into the lexicon `description`s, checked by `lintLexicons`.
