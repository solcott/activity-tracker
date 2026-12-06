## Why

An author can appeal a club's takedown or hide, and the appeal reopens the subject in the club's review, but the review still offers only Keep, Hide and Take down. Keep resolves the report and leaves the club's label in place, so no answer grants an appeal, and the author's notice can say "waiting" or "upheld" but never reaches `AppealState.Reversed`, which the contracts and texts already carry (`club_appeal_reversed`).

## What Changes

- **Reverse.** When the subject is open because its author appealed (`ReviewDetail.appeal`), the review offers Reverse: it deletes the club's live `!takedown` or `!hide` label record in the subject's space, as the club through `GroupSessions`, and resolves the subject on the host (`mod.updateSubject`, note `reverse`). Reverse asks to confirm, naming the subject.
- **Keep reads as Uphold on an appeal.** On an appealed subject, Keep is labelled "Keep the takedown" (or "Keep it hidden") so the moderator knows it answers the appeal; it resolves with the label kept, as today.
- **The author sees the outcome.** The notice's appeal state reads Reversed when the author's own history (`mod.querySelfHistory`) shows the label deleted after their latest appeal, and Upheld when the subject is resolved after it with the label still live. Status notes are moderator-only, so the outcome is read from the label events, not the note.
- No lexicon, AppView or migration change: the AppView already drops a club label when its record is deleted (`ClubLabelIndex`).

## Capabilities

### New Capabilities

None.

### Modified Capabilities
- `clubs/club-moderation`: the review offers Reverse (and an appeal-aware Keep) on a subject its author appealed, and the author's notice shows a reversal.

## Impact

- `core/data` `ClubModerationRepository.answer`: a `REVERSE` answer that finds the club's live label on the subject from `querySubjectHistory` and deletes that record as the club.
- `feature/club/api`: `ReviewAnswer.REVERSE`, texts for Reverse, its confirmation and the appeal-aware Keep (`ClubModerationTexts`, `strings.xml`, the iOS String Catalog).
- `feature/club/presenter`: `ClubReviewPresenter` offers Reverse only when `appeal != null`; `ClubModerationNotices.appealState` returns `Reversed`.
- Both UIs: Compose `ClubReviewUi.kt`, iOS `ClubReviewView.swift`; fixtures, presenter, repository and UI tests, screenshot and snapshot references.
