## 1. Check

- [ ] 1.1 Check on the local group host (0.10.0) that deleting a club label record logs a `labelEvent` with `deleted` in both `querySubjectHistory` and the author's `querySelfHistory`

## 2. Repository

- [ ] 2.1 `ReviewAnswer.REVERSE` in `feature/club/api`; `ClubModerationRepository.answer` deletes the club's live `!takedown`/`!hide` label records on the subject (from `querySubjectHistory`) as the club, then resolves with note `reverse`
- [ ] 2.2 Repository tests: the label deleted in the right space and rkey, the resolve note, no live label, a missing scope

## 3. Texts, presenter and UIs

- [ ] 3.1 `ClubModerationTexts`: Reverse, its confirmation naming the subject, the appeal-aware Keep, the history line "reversed"; strings and the iOS String Catalog (`generateIosResources`)
- [ ] 3.2 `ClubReviewPresenter` offers Reverse only on an appealed subject and confirms it; `ClubModerationNotices.appealState` returns `Reversed`; presenter tests
- [ ] 3.3 Compose `ClubReviewUi.kt` and iOS `ClubReviewView.swift`; an appealed-subject fixture in `:app-fixtures`; UI tests, screenshot and snapshot references

## 4. Verify

- [ ] 4.1 `./gradlew check` and the iOS build
- [ ] 4.2 Live: appeal a takedown, Reverse it, and see the thread back for members and "reversed" on the author's notice
