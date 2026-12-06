# Tasks

## 1. Generate the namespace

- [x] 1.1 Add `app.activitytracker.club` to `generated` in `lexicon-overrides.json`. Run `generateLexiconModels`, then fix any generator gap the output shows with a fixture test. None is expected.
- [x] 1.2 Add `kotlin` overrides that keep every current class name the drift check reports. Name refs into hand-written `feed` defs the same way, with an override on the `feed` def where its class isn't the convention's.
- [x] 1.3 Add `union` overrides for `ClubThreadEmbed` and `ClubThreadEmbedView`.
- [x] 1.4 Add `constants` overrides for `ClubKind`, `ClubVisibility`, `ClubAccess`, `ClubMemberListVisibility`, `ClubEventKind`, `ClubEventRouteKind`, `ClubEventsWhen`, `ClubPinKind`, `ClubStatsPeriod`, `ClubRankBy` and `ClubStatSport`.
- [x] 1.5 Point the fields whose values match `JoinPolicy`, `CalendarEventStatus` and `CalendarRsvpStatus` at those objects.

## 2. Replace the hand-written mirror

- [x] 2.1 Delete the schema types, including `ClubThreadEmbed`'s hand-written serializer, from `app/Clubs.kt`, `app/ClubEvents.kt` and `app/ClubDiscussions.kt`.
- [x] 2.2 Move helpers to extensions in those files, with call sites reading the same:
  - `ClubKind.of`, `ClubEventKind.of` and `ClubPinKind.of`
  - `ClubLabelReason.of`
  - `ClubEventView`'s `cancelled`, `rescheduled`, `full` and `rkey`
  - `ClubStatSport`'s rules (in `ClubStatSport.kt`)
  - the query constants and limits no field states

  `ClubRole` stays as it is.
- [x] 2.3 List each hand-picked limit as lexicon-stated (it takes the generated name) or not (it stays an extension under its current name).
- [x] 2.4 Point `Nsid`'s `CLUB_*` constants at the generated `TYPE` and `NSID`.
- [x] 2.5 Move KDoc from the deleted types that says more than the lexicon descriptions into those descriptions, and run `lintLexicons`.
- [x] 2.6 Remove overrides the drift check reports as stale until `:core-lexicon:jvmTest` passes.
- [x] 2.7 Add a test that `ClubStatsPeriod` and `BoardPeriod` hold the same values.

## 3. Dependents

- [x] 3.1 Add the helper-extension imports and update the callers of renamed limits across `core/data`, `feature/club*`, `feature/invites`, `app/common`, `app/fixtures`, `server/appview` and `server/segment-importer`.
- [x] 3.2 Name the arguments of every positional call to the new types that detekt reports, mapping each argument by the old parameter order. Record any call whose meaning the new order would have changed.
- [x] 3.3 Add `ClubEventTexts.cancelled(event:)`, with a test, and switch `ClubEventCard.swift`'s four reads of `event.cancelled` to it.
- [x] 3.4 Extend `GeneratedNsidTest` to every club record and method.

## 4. Docs and verification

- [x] 4.1 Update the generated-namespace list in `.agents/rules/lexicons.md` and `AGENTS.md`, and the `lexicon-change` skill if it names `club` as hand-written.
- [x] 4.2 Run `:core-lexicon:generateLexiconDetektTypes`, then `./gradlew check` and the iOS `xcodebuild` build (the stub check). Fix what fails.
