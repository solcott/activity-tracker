# Design

## Context

The generator (`:tools-lexicon`) writes every namespace except `app.activitytracker.feed`. Its `generated` list matches by NSID prefix (`nsid == it || nsid.startsWith("$it.")`), so an entry such as `app.activitytracker.feed.like` generates that one lexicon file. The pattern from earlier changes is settled:
- `kotlin` overrides keep names the convention doesn't give
- `constants` and `union` overrides name open enums and unions
- helpers become extensions beside the types
- `Nsid` aliases the generated `TYPE`s
- positional calls are named by the old parameter order

Generated refs to hand-written defs already work. Club refers to `feed.activity#image` (`ActivityMedia.Image`) and `feed.defs#imageView` through `kotlin` overrides on those feed defs.

What the survey of the 13 records found:

- **Where they live:**
  - `app/Records.kt`: like, repost, comment and `ReplyRef`, commentHide, segmentStar, segmentNameProposal, segmentNameVote with `SegmentNameVoteDirection`, trailDetailSuggestion, trailDetailVote, activityInvite, activityInviteDecline
  - `app/Posts.kt`: `PostRecord`, `PostEmbed` and its serializer
  - `app/TrailReports.kt`: `TrailReportRecord`, `TrailCondition`
  - `app/TrailDetails.kt`: `TrailDetailVoteDirection`
- **Refs out of the records:**
  - external: `com.atproto.repo.strongRef` (`StrongRef`)
  - hand-written feed: `feed.defs#trailAttributes` (`TrailAttributes`, the convention's name) and `feed.activity#image` (`ActivityMedia.Image`, which already has an override)
- **Open enums:**

  | Field | Values | Kotlin today |
  |---|---|---|
  | `segmentNameVote.direction` | up, down | `SegmentNameVoteDirection` |
  | `trailDetailVote.direction` | up, down, still, changed | `TrailDetailVoteDirection` |
  | `trailReport.conditions[]` | dry … closed (10) | `TrailCondition`, plus `surface`, `onTrail`, `known`, `MAX` |
  | `comment.audience` | public, followers, mutuals, self | `Visibility`, generated from `actor.defs#visibility` |
  | `trailDetailSuggestion.detail` | surface … (17) | `TrailDetail`, with the suggestion rules and `TrailSources` keys |

- **Members no lexicon states:** `ActivityInviteRecord.MAX` (20) and `ActivityInviteRecord.rkey(activityRkey, invitee)`.
- **Limits.** Most hand-written limits already have the generated names: `SegmentNameProposalRecord.MAX_NAME_GRAPHEMES`, `PostRecord.MAX_TEXT_GRAPHEMES`, and `TrailReportRecord`'s `MAX_NOTE_GRAPHEMES`, `MAX_NOTE_LENGTH` and `MAX_IMAGES`. Two don't: `PostRecord.MAX_TEXT_BYTES` and `TrailCondition.MAX`.
- **Field order.** The generator puts required fields first. `CommentRecord`, `TrailDetailVoteRecord` and `PostRecord` already do. `TrailReportRecord` has `createdAt` last, after its optional fields, so positional calls to it change meaning.
- **Empty lists.** `TrailReportRecord.conditions` and `images` are non-null with `emptyList()` defaults. The generator writes optional arrays as `List<T>? = null`.
- **Swift.** No Swift file names any of these types or constants. The iOS trail-report section reads `TrailReportFields` from `feature/segment/api`.

## Goals / Non-Goals

**Goals:**
- Generate the 13 lexicons with no change to any serialized form, class name or package.
- Prove that one lexicon of a hand-written namespace can be generated beside the rest, with the drift check passing for both.
- Keep every Kotlin call site's spelling (with an import added), except the two renamed limits.

**Non-Goals:**
- The other feed lexicons: segment, path, diveSite and segmentTrack; the activity records; `feed.defs`; the queries. Later changes take them.
- Generating `TrailDetail`.
- Generator features. None is expected. If the drift check shows a gap, it is fixed in group 1 with a fixture test, as before.

## Decisions

1. **One `generated` entry per lexicon**, not a `feed.*` prefix. The 13 NSIDs are listed one by one. The later feed changes add theirs. The last change replaces them all with `app.activitytracker.feed`.
   - *Alternative:* a generator option listing excluded lexicons under a `feed` prefix. Rejected: prefix entries already express this, and the list shrinks to one entry at the end.
2. **Names by override.**
   - `comment#replyRef` → `ReplyRef`.
   - `post#proposal` → `PostEmbed.Proposal` and `post#quote` → `PostEmbed.Quote`, nested in the union as today.
   - `post#embed` gets a `union` override naming `PostEmbed`, which keeps its `Unknown` member. The hand-written `PostEmbedSerializer` goes.
   - The drift check's report is the list. Anything else it names gets an override, not a rename at its call sites.
3. **Constants overrides.**
   - `SegmentNameVoteDirection` and `TrailDetailVoteDirection` take their fields' `knownValues`. `TrailDetailVoteDirection`'s per-value KDoc moves into the field's description.
   - `TrailCondition` takes `trailReport.conditions[]`'s values. The generated `all` keeps the lexicon's order, which is today's `surface + onTrail`. `surface`, `onTrail` and `known` become extensions on the generated object, in `TrailReports.kt`. A test asserts `surface + onTrail == all`, so a value added to the lexicon must be placed in one of them.
   - `TrailCondition.MAX` becomes `TrailReportRecord.MAX_CONDITIONS`, and callers follow.
4. **`comment.audience` and `trailDetailSuggestion.detail` get no constants override**, so the generator writes no object for them.
   - `comment.audience`'s values are `Visibility`'s, already generated from `actor.defs#visibility`.
   - `TrailDetail` also names `feed.defs#trailSources` keys, so it is decided with `feed.defs`.
   - Both are already used by name in KDoc and callers, which don't change.
5. **`ActivityInviteRecord`'s members become companion extensions** in `Records.kt`: `val ActivityInviteRecord.Companion.MAX` and `fun ActivityInviteRecord.Companion.rkey(...)`. Callers keep `ActivityInviteRecord.MAX` and `ActivityInviteRecord.rkey(...)`, with an import.
6. **Non-null empty lists.** `default` overrides on `trailReport.conditions` and `images` keep them `List<T> = emptyList()`.
   - A report without them still serializes as before: absent, since `AtJson` doesn't encode defaults.
   - `TrailReportSerializationTest` holds this.
7. **`PostRecord.MAX_TEXT_BYTES` becomes the generated `MAX_TEXT_LENGTH`**, and callers follow. The lexicon's `maxLength` is that limit, and other records use the generated name for it.
8. **Named arguments by the old order.** Every positional call that detekt reports is mapped through the pre-change signatures (`git show <pre-change commit>:<file>`), then checked against the generated names. `TrailReportRecord` is the one type whose order changes. Any call whose meaning changed goes in the commit message as a fixed bug.

## Risks / Trade-offs

- **A mixed namespace.**
  - **Risk:** this is the first time one namespace is part generated and part hand-written. The drift check or the detekt type list could treat the hand-written feed types as stale, or the generated ones as missing.
  - **Mitigation:** group 1 runs the drift check before any dependent changes, and a gap is fixed in the generator with a fixture test. The added scenario in `dev/lexicon-mirror` states the behaviour.
- **Stored records.**
  - **Risk:** likes, comments, votes, invites and posts are already in users' repos and spaces, so a changed serialized form would break reads.
  - **Mitigation:** the generated types keep the serial names and `$type`s. These tests stay and run in `check`: the existing round-trip tests (`TrailReportSerializationTest`, `ActivityInviteRecordsTest`, and the post embed tests for known and unknown members) and the AppView's index tests.
- **Field order.**
  - **Risk:** `TrailReportRecord`'s `createdAt` moves ahead of its optional fields.
  - **Mitigation:** detekt's named-argument check fails any positional call, and decision 8 maps each one.
- **Doc comments.**
  - **Risk:** KDoc on the deleted types says more than some lexicon descriptions. Examples are the rkey rules on `commentHide` and `segmentStar`, and the `audience` rules on `comment`.
  - **Mitigation:** what matters moves into the lexicon `description`s, checked by `lintLexicons`.
