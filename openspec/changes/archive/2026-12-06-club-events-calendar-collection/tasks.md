# Tasks

## 1. Vendor the type and check resolution

- [x] 1.1 Vendor `community/lexicon/calendar/collection.json` from tangled.org/lexicon.community/lexicons at the pinned commit into `lexicons/community/lexicon/calendar/`, and note it in that folder's README. Mirror it as the generated `CalendarCollectionSpaceType` with a `kotlin` override if the name differs, and add `Nsid.SPACE_CALENDAR_COLLECTION` aliased to its `NSID`, checked in `GeneratedNsidTest`. Verify: `:core-lexicon:jvmTest` (LexiconMirrorTest) and `lintLexicons` pass.
- [x] 1.2 Spike: find out whether `lexicon.community` publishes its lexicons as records a PDS can resolve. Then, on the local stack, create a `calendar.collection` space as a test club, sign in a member with `space:community.lexicon.calendar.collection` and write an RSVP into it. Record in design.md which way of resolving works locally: the real authority, or a copy published on `lexicons.test` under the same NSID. Also confirm that a `club.rsvpDetails` write into that space is refused. Verify: the findings and the commands used are in design.md, replacing its open question.
- [x] 1.3 Put the courtesy question to the Lexicon Community (whether our collections beside `calendar.event` and `calendar.rsvp` in a `calendar.collection` space are welcome, and whether a breaking change is planned) on the pre-1.0 checklist, `docs/release-checklist.md`, for asking before launch. Blocks nothing; an objection sends us to decision 1's fallback. Verify: the item is on the checklist, naming this change.

## 2. Lexicons and client

- [x] 2.1 Retire `app.activitytracker.space.clubEvents` with the `lexicon-change` skill: delete its lexicon, so `ClubEventsSpaceType` is no longer generated, point `Nsid.SPACE_CLUB_EVENTS` at `CalendarCollectionSpaceType.NSID`, update `GeneratedNsidTest`, and regenerate the detekt types list. Note in the vendoring README that the space also holds our collections. Verify: `:core-lexicon:jvmTest`, `lintLexicons` and `checkGeneratedLexiconTypes` pass.
- [x] 2.2 Grants for the calendar type naming all five collections: the member grant in `AtprotoConfig` (`calendar.rsvp` and `club.rsvpDetails`) and the club grant in `ClubSpacePolicies` (`calendar.event`, `club.eventDetails`, `com.atproto.label.record`), and the `SpaceScopes` checks for event and RSVP writes. Verify: scope tests in `core/atproto` and `core/data` (`GrantStatusTest`, the club repository tests) cover a session without the new grant being refused before any write.
- [x] 2.3 Point `clubEventsSpace`, club creation (`ClubRepository` provisioning, retried as today) and "Turn on events" at the calendar type. Verify: `ClubEventRepositoryTest`, `ClubEventsLiveTest` and the provisioning tests assert the space URI's type.

## 3. AppView

- [x] 3.1 Sync and index the events space under the calendar type: `ClubSpaceTypes` with the same collection sets as today, and `ClubSpaceTypesTest` reading `CalendarCollectionSpaceType`. Its subset check against the declaration no longer holds for this type: assert instead that the calendar type's declared collections are among those indexed. Verify: `ClubEventSyncTest` syncs a club's calendar space end to end, and an unindexed collection in it is ignored.
- [x] 3.2 Keep labels same-space for the new type (`ClubLabelViews`, `ClubLabelIndex`). Verify: `ClubModerationTest` takes down an event by a label in the club's copy of its calendar space, and ignores the same label in a member's copy.

## 4. Local stack, docs and checks

- [x] 4.1 Confirm the local stack resolves the type on a fresh `scripts/dev.sh` (`publish-lexicons.sh` already publishes it), and note in the `local-stack` skill and `.agents/rules/docker.md` that `lexicons.test` serves the vendored community declaration too and that clubs from before the switch need "Turn on events" or a reset. Verify: a club created in the app has a `community.lexicon.calendar.collection` events space.
- [x] 4.2 Update `.agents/rules/appview.md` (club events), `.agents/rules/data-and-auth.md` (scopes), `.agents/rules/lexicons.md` (a space holding collections its type doesn't declare) and the `AGENTS.md` architecture paragraph. Verify: `scripts/check-agent-sync.sh` passes, and the `lexicon-auditor` agent reports no mismatch for the changed NSIDs.
- [x] 4.3 Run `./gradlew check` and the iOS `xcodebuild` build, and fix what fails. Verify: both pass.
