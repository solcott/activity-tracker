# Tasks

## 1. Vendor the type and check the gate (lands alone)

- [x] 1.1 Vendor `community/lexicon/calendar/collection.json` from tangled.org/lexicon.community/lexicons at the pinned commit into `lexicons/community/lexicon/calendar/`, and note it in that folder's README. Mirror it as the generated `CalendarCollectionSpaceType` with a `kotlin` override if the name differs, and add `Nsid.SPACE_CALENDAR_COLLECTION` aliased to its `NSID`, checked in `GeneratedNsidTest`. Verify: `:core-lexicon:jvmTest` (LexiconMirrorTest) and `lintLexicons` pass.
- [ ] 1.2 Spike: find out whether `lexicon.community` publishes its lexicons as records a PDS can resolve. Then, on the local stack, create a `calendar.collection` space as a test club, sign in a member with `space:community.lexicon.calendar.collection` and write an RSVP into it. Record in design.md which way of resolving works locally: the real authority, or a copy published on `lexicons.test` under the same NSID. Also confirm that a `club.rsvpDetails` write into that space is refused. Verify: the findings and the commands used are in design.md, replacing its open question.
- [ ] 1.3 Ask the Lexicon Community (on the Tangled repo) whether `calendar.collection` will stay a draft, and whether it will allow app extension collections. Record the answer, or that none came, in design.md. If extensions will be allowed, revise design.md decision 1 before group 2. Verify: the link and the answer are in design.md.

## 2. Lexicons and client (only once the gate in design.md decision 4 is open)

- [ ] 2.1 Change `app.activitytracker.space.clubEvents`: drop `calendar.event` and `calendar.rsvp` from its collections, and rewrite its description for its new role, using the `lexicon-change` skill. Keep them readable by the AppView during the move (group 3). Verify: `:core-lexicon:jvmTest`, `lintLexicons`, and `GeneratedNsidTest`'s collection checks pass.
- [ ] 2.2 Add the calendar space to the OAuth scopes: the member grant in `AtprotoConfig` and the club grant in `ClubSpacePolicies`. Extend the `SpaceScopes` checks for event and RSVP writes to need both spaces. Verify: scope tests in `core/atproto` and `core/data` (`GrantStatusTest`, the club repository tests) cover a session without the new grant being refused before any write.
- [ ] 2.3 Write and read events and RSVPs in the calendar space and their details in the details space: `ClubEventRepository`, `clubEventsSpace` and a new `clubCalendarSpace`, club creation (`ClubRepository` provisioning, both spaces, retried as today) and "Turn on events" (creates whichever is missing). Verify: `ClubEventRepositoryTest`, `ClubEventsLiveTest` and the provisioning tests assert each record's space URI.
- [ ] 2.4 Migration on the client: an organiser's client copies the club's events and details, and a member's client copies their own RSVPs, with the same keys. Delete each original only once the AppView lists its copy. Verify: a `core/data` jvmTest covering a crash between copy and delete (both held, listed once), and an RSVP left in the old space.

## 3. AppView

- [ ] 3.1 Sync the calendar space as a club space type: `ClubSpaceTypes` (the club's copy: events; members' copies: RSVPs) and the details space's new sets (details and labels from the club's copy, pace groups from members'). Extend `ClubSpaceTypesTest` so both stay subsets of their generated `collections`. Verify: `ClubEventSyncTest` syncs a club with both spaces end to end.
- [ ] 3.2 Index events and RSVPs from either space during the move. A calendar-space event wins over a details-space one with the same key, an old RSVP counts for its event wherever the event is, and details join by key across the spaces. Drop a space's rows 24 hours after it stops being readable, as today. Verify: `ClubEventsTest` cases for each scenario in the clubs/club-records and clubs/club-events deltas, including "listed once".
- [ ] 3.3 Honour labels in the details space about calendar-space records (`ClubLabelViews`, `ClubLabelIndex`). Verify: `ClubModerationTest` takes down an event in the calendar space by a label in the details space, and ignores the same label written in a member's copy.

## 4. Local stack, docs and checks

- [ ] 4.1 Make the local PDS resolve `community.lexicon.calendar.collection` the way spike 1.2 found (`docker/scripts/publish-lexicons.sh` or its configuration), and say so in the `local-stack` skill and `.agents/rules/docker.md`. Verify: `scripts/dev.sh` on a fresh stack, then a club created in the app has both spaces (`docker/scripts/spaces-smoke.sh` or a new club smoke).
- [ ] 4.2 Update `.agents/rules/appview.md` (club events, labels), `.agents/rules/data-and-auth.md` (scopes) and the `AGENTS.md` architecture paragraph for the two spaces. Verify: `scripts/check-agent-sync.sh` passes, and the `lexicon-auditor` agent reports no mismatch for the changed NSIDs.
- [ ] 4.3 Run `./gradlew check` and the iOS `xcodebuild` build, and fix what fails. Verify: both pass.

## Workflow follow-up

- A later change removes the AppView's dual read and the client migration once every club has moved.
