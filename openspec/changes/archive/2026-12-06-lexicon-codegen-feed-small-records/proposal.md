# Proposal

## Why

`app.activitytracker.feed` is the last namespace mirrored by hand. It has 61 lexicon files and about 5,000 lines of Kotlin, too much for one change. The generator matches its `generated` list by NSID prefix, so feed can move one lexicon file at a time while the rest stays hand-written. This is the first of five feed changes. It takes the 13 small records that have few dependents and no privacy logic, which proves the per-file approach on feed before the activity records, `feed.defs` and the queries follow.

## What Changes

- **Generated list.** Add these 13 lexicon NSIDs to `generated` in the overrides file, and delete their hand-written types:

  | Lexicon | Current Kotlin type |
  |---|---|
  | `feed.like` | `LikeRecord` |
  | `feed.repost` | `RepostRecord` |
  | `feed.comment` | `CommentRecord`, `ReplyRef` |
  | `feed.commentHide` | `CommentHideRecord` |
  | `feed.segmentStar` | `SegmentStarRecord` |
  | `feed.segmentNameProposal` | `SegmentNameProposalRecord` |
  | `feed.segmentNameVote` | `SegmentNameVoteRecord` |
  | `feed.trailDetailSuggestion` | `TrailDetailSuggestionRecord` |
  | `feed.trailDetailVote` | `TrailDetailVoteRecord` |
  | `feed.trailReport` | `TrailReportRecord` |
  | `feed.activityInvite` | `ActivityInviteRecord` |
  | `feed.activityInviteDecline` | `ActivityInviteDeclineRecord` |
  | `feed.post` | `PostRecord`, `PostEmbed` |

- **Names stay.** `kotlin` overrides keep every class name the convention doesn't give:
  - `comment#replyRef` → `ReplyRef`
  - `post#proposal` and `post#quote` → `PostEmbed.Proposal` and `PostEmbed.Quote`
- **`PostEmbed` stays an open union.** A `union` override names it, it keeps its `Unknown` member, and its hand-written serializer goes.
- **Constants objects.** `SegmentNameVoteDirection`, `TrailDetailVoteDirection` and `TrailCondition` are generated from their fields' `knownValues`.
- **No new constants for two fields:**
  - `comment.audience` gets no constants object of its own: its values are `Visibility`'s, which is already generated from `actor.defs#visibility`.
  - `TrailDetail`, which `trailDetailSuggestion.detail` lists: it also names `feed.defs#trailSources` keys and holds the suggestion rules, so it moves with `feed.defs`.
- **Helpers become extensions**, with call sites reading the same:
  - `TrailCondition`'s `surface`, `onTrail` and `known`
  - `ActivityInviteRecord`'s `MAX` and `rkey`, which no lexicon states
- **Limits.** Limits the lexicon states take the generated names, and callers follow:
  - `PostRecord.MAX_TEXT_BYTES` → `MAX_TEXT_LENGTH`
  - `TrailCondition.MAX` → `TrailReportRecord.MAX_CONDITIONS`
  
  The other limits already have the generated names.
- **Empty lists stay non-null.** `TrailReportRecord.conditions` and `images` keep their empty-list defaults through `default` overrides.
- **`Nsid`.** The 13 `FEED_*` record constants alias the generated `TYPE`s.
- **No serialized change.** No serialized form, package or class name changes. Positional calls are named by the old parameter order.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `dev/lexicon-mirror`: adds that a namespace may be generated one lexicon file at a time, with its other lexicons still hand-written.

## Impact

- **`core/lexicon`:**
  - `Records.kt`, `Posts.kt`, `TrailReports.kt` and `TrailDetails.kt` lose the 13 records, `PostEmbed` and the three constants objects.
  - `lexicon-overrides.json` gains the entries above.
  - `config/detekt/generated-lexicon.yml` is regenerated.
- **Dependents:** imports, two renamed limits and named arguments. They live in:
  - `core/data`: invites, trail reports, segment names, comments, likes, posts
  - `feature/segment/*`, `feature/invites/*` and `feature/inbox/*`
  - `app/fixtures`
  - `server/appview`: the invite, post, trail report, comment and vote indexes and views
  
  The widest-used type, `SegmentNameVoteDirection`, appears in 23 files.
- **iOS:** nothing. No Swift file reads these types.
- **No behaviour change:**
  - no lexicon JSON change beyond descriptions that take over KDoc
  - no AppView migration
  - no client data change
