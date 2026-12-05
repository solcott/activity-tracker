## 1. Spike

- [x] 1.1 Check group-host for a denylist that refuses `requestJoin` and invites; record whether bans use it or a `banned` role with no grants (design: Bans)

## 2. Lexicons

- [x] 2.1 Mirror `org.atgrp.mod.*` (`submitReport`, `querySubjects`, `querySubjectHistory`, `updateSubject`, `submitAppeal`, `querySelfHistory`) and `org.atgrp.labeler` in `lexicons/` and `core/lexicon` (`lexicon-change` skill)

## 3. AppView

- [x] 3.1 Index `com.atproto.label.record` records from club spaces through the space sync, stored with `src` = the club DID and the club as scope; ignore any outside the club's spaces (Flyway migration)
- [x] 3.2 Apply club `!takedown`, `!hide` and custom values inside the club only, in thread, comment, event and member views, with the severity from the labeler declaration
- [x] 3.3 Treat a banned member as a non-member everywhere (per 1.1)
- [x] 3.4 Tests: scope, takedown served only to the author, hide, custom value, a label outside the club ignored, bans

## 4. Contracts and texts

- [x] 4.1 `ClubReviewScreen` with its State and Events in `feature/club/api`: the position, the subject, reasons and counts, notes, history, the answers offered, confirmations and the done state
- [x] 4.2 `ClubModerationTexts`: banner and card counts, reasons, the history line, confirmations, the author's notice and appeal states, with unit tests
- [x] 4.3 Report sheet state gains the destination (Club moderators or Activity Tracker) and the club's reasons; the join flow gains the rules sheet

## 5. Presenters

- [x] 5.1 `ClubReviewPresenter` over `mod.querySubjects`, `querySubjectHistory` and `updateSubject` with the group session: oldest first, answer and advance, Skip, confirmations, done
- [x] 5.2 Manage club's People leads with the reports banner for owners, admins and moderators
- [x] 5.3 The Inbox's Club reports section and count: one card per moderated club with open reports, loading and failing on its own
- [x] 5.4 The report sheet sends to the club's host with `submitReport` when Club moderators is chosen
- [x] 5.5 Rules on joining: Join and Request open the rules sheet when the club has rules
- [x] 5.6 The author's notice and appeal (`submitAppeal`, `querySelfHistory`)
- [x] 5.7 Presenter tests for each

## 6. Compose UI

- [x] 6.1 The review page: the muted line, the subject card, reasons, notes strip, history strip, and the pinned answer bar (Keep, Hide, Take down in the error colour, ⋯ with Remove and Ban, Skip), from `ui/adaptive`
- [x] 6.2 The banner on People, the Inbox's Club reports cards (`DecisionCard`, `ClubRow`), the report sheet's Send to, the rules sheet, the taken-down placeholder, the hidden collapse and the author's notice
- [x] 6.3 Wide windows: the open reports in Manage club's side pane beside the review
- [x] 6.4 Accessibility as the design's UI decisions describe; UI tests

## 7. iOS

- [x] 7.1 `ClubReviewView` as a `List` with the answer bar in a bottom `safeAreaInset`; the People banner; the Inbox section with `DecisionAnswers`
- [x] 7.2 The report sheet's Send to, the rules sheet, the placeholder, the hidden collapse, the author's notice and appeal

## 8. Samples, screenshots and snapshots

- [x] 8.1 Samples in `:app-fixtures`: review of a thread, a comment, an event and a member; with history; last report; done; the People banner; the Inbox section; the report sheet in a club; the rules sheet; taken down and appealed
- [x] 8.2 Android screenshots (phone and wide) and iOS snapshot tests on iOS 26.0

## 9. Finish

- [ ] 9.1 `./gradlew check` and the iOS build and tests pass; a live test against the local stack: report, review, take down, appeal
- [x] 9.2 Finish review against `mod-triage.html` and the surface brief; fix what it finds; record the verdict in the brief and DESIGN.md
