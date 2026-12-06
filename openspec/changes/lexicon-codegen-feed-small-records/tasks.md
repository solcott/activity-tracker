# Tasks

## 1. Generate the 13 lexicons

- [x] 1.1 Add the 13 lexicon NSIDs to `generated` in `lexicon-overrides.json`: `feed.like`, `repost`, `comment`, `commentHide`, `segmentStar`, `segmentNameProposal`, `segmentNameVote`, `trailDetailSuggestion`, `trailDetailVote`, `trailReport`, `activityInvite`, `activityInviteDecline` and `post`. Run `generateLexiconModels` and the drift check. Fix any generator gap a mixed namespace shows, with a fixture test.
- [x] 1.2 Add `kotlin` overrides: `comment#replyRef` → `ReplyRef`, `post#proposal` → `PostEmbed.Proposal`, `post#quote` → `PostEmbed.Quote`, and any other name the drift check reports.
- [x] 1.3 Add a `union` override naming `PostEmbed` on `post#embed`.
- [x] 1.4 Add `constants` overrides: `segmentNameVote.direction` → `SegmentNameVoteDirection`, `trailDetailVote.direction` → `TrailDetailVoteDirection`, and `trailReport.conditions[]` → `TrailCondition`. Give `comment.audience` and `trailDetailSuggestion.detail` none.
- [x] 1.5 Add `default` overrides on `trailReport.conditions` and `images`.

## 2. Replace the hand-written mirror

- [x] 2.1 Delete the 13 record types and `ReplyRef` from `Records.kt`, `Posts.kt` and `TrailReports.kt`. Delete `PostEmbed` and `PostEmbedSerializer` from `Posts.kt`.
- [x] 2.2 Delete `SegmentNameVoteDirection` from `Records.kt` and `TrailDetailVoteDirection` from `TrailDetails.kt`, and replace `TrailCondition` with extensions.
- [x] 2.3 Add the helper extensions:
  - `TrailCondition.surface`, `onTrail` and `known`, in `TrailReports.kt`
  - `ActivityInviteRecord.Companion.MAX` and `rkey`, in `Records.kt`
- [x] 2.4 Point `Nsid`'s 13 `FEED_*` record constants at the generated `TYPE`s.
- [x] 2.5 Move KDoc from the deleted types that says more than the lexicon descriptions into those descriptions: the `audience` rules, the rkey rules, where each record is stored, and `TrailDetailVoteDirection`'s value meanings. Run `lintLexicons`.
- [x] 2.6 Remove overrides the drift check reports as stale until `:core-lexicon:jvmTest` passes.
- [x] 2.7 Add a test that `TrailCondition.surface + TrailCondition.onTrail` equals the generated `TrailCondition.all`.

## 3. Dependents

- [x] 3.1 Add the extension imports across `core/data`, `feature/segment/*`, `feature/invites/*`, `feature/inbox/*`, `app/fixtures` and `server/appview`. Rename `PostRecord.MAX_TEXT_BYTES` → `MAX_TEXT_LENGTH` and `TrailCondition.MAX` → `TrailReportRecord.MAX_CONDITIONS` at their call sites.
- [x] 3.2 Name the arguments of every positional call to the new types that detekt reports, mapping each by the pre-change parameter order (`TrailReportRecord` is the one whose order changes). Record any call whose meaning the new order would have changed.
- [x] 3.3 Extend `GeneratedNsidTest` to the 13 records.

## 4. Docs and verification

- [x] 4.1 Update `.agents/rules/lexicons.md` and `AGENTS.md`: feed is generated per lexicon, starting with these 13, and is otherwise hand-written. Update the `lexicon-change` skill if it says feed is all hand-written.
- [x] 4.2 Run `:core-lexicon:generateLexiconDetektTypes`, then `./gradlew check`. Fix what fails.
- [x] 4.3 Run the iOS `xcodebuild` build to confirm that the stub check is still clean, even though no Swift changes.
