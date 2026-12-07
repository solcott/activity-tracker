# Design

## Context

The three earlier feed changes generated feed's records one lexicon at a time. None changed a serialized form, and the drift check found every difference. The pattern carries over:
- `kotlin`, `constants`, `union`, `names` and `lenient` overrides
- helpers as extensions beside the types
- named arguments mapped by the old parameter order
- the helpers Swift reads also exposed as functions on an exported contract

`feed.defs` differs from those records in four ways that this design settles.

What the survey of `feed.defs` (56 defs) found:

- **Hand-written mirror.** It is spread over eight files in `core/lexicon/.../app` (the proposal's table). `Views.kt` (623 lines) holds most of it, then `Posts.kt` (248), `TrailDetails.kt` (318, mostly `TrailDetail`'s functions), `TrailAttributes.kt` (218), `TimelineItem.kt` (144), `TrailReports.kt` (137, partly `feed.trailReport`'s extensions), `ActivityMedia.kt` (46) and one class in `ClubEvents.kt`.
- **Existing overrides** carry over unchanged: `long` on the counts, lengths, durations and dive figures (`activityView`, `commentView`, `diveSiteConditions`, `diveSiteMonth`, `effortView`, `importCardView`, `memberView`, `pathView`, `postView`, `reasonRepost`, `segmentView`, `segmentViewBasic`, `sportCount`); `default` on `pathView.groupCount` and `sports`; `kotlin` on `#imageView`.
- **Names the convention doesn't give:**

  | Def | Convention | Kotlin today |
  |---|---|---|
  | `#viewerState` | `ViewerState` | `ActivityViewerState` |
  | `#postProposalEmbedView` | `PostProposalEmbedView` | `PostEmbedView.Proposal` |
  | `#postQuoteEmbedView` | `PostQuoteEmbedView` | `PostEmbedView.Quote` |
  | `#quotedPostView` | `QuotedPostView` | `QuotedPost.Post` |
  | `#quotedPostUnavailable` | `QuotedPostUnavailable` | `QuotedPost.Unavailable` |
  | `#quotedPostLink` | `QuotedPostLink` | `QuotedPostEmbed.Link` |

  The rest match the convention.
- **Unions.** Four open unions, each hand-written as a sealed interface with an `OpenUnionSerializer`:

  | Field | Kotlin | Members |
  |---|---|---|
  | `activityView.media[]` | `ActivityMediaView` | `Image` |
  | `postView.embed` | `PostEmbedView` | `Proposal`, `Quote` |
  | `postQuoteEmbedView.quoted` | `QuotedPost` | `Post`, `Unavailable` |
  | `quotedPostView.embed` | `QuotedPostEmbed` | `PostEmbedView.Proposal`, `Link` |

  `PostEmbedView.Proposal` belongs to two unions. The generator already records each union a member belongs to (`member.unions`), so a member nested by its `kotlin` override in one union and implementing both is the shape `ActivityMedia.Image` already proved.
- **The timeline union is a query's.** `getTimeline#feed` lists `activityView`, `importCardView`, `postView` and `repostedPostView`. It stays hand-written (`TimelineItem`) until the queries change. Today `PostView`, `RepostedPostView` and `ImportCardView` carry `$type`, and `ActivityView` doesn't, so `TimelineItem.Activity` writes it.
  - The generator gives `$type` only to members of unions it generates (`field()` sets `typed`). A generated `PostView` would lose its `$type`, and the timeline would decode every post as `Unknown`.
  - A helper for this already exists: `memberOfAnyUnion(def)` looks across every lexicon, and copies use it.
- **Open enums.** About 25 fields with `knownValues`:

  | Fields | Object |
  |---|---|
  | `activityView.visibility`, `detailsView.visibility`, `commentView.audience`, `postView.visibility`, `quotedPostView.visibility` | `Visibility` (generated) |
  | `inviteeView.status` | `InviteStatus` |
  | `trailAttributes.*` | `TrailSmoothness`, `TrailSacScale`, `TrailPisteDifficulty`, `TrailPisteGrooming`, `TrailDifficulty`, `TrailVisibility`, `TrailLit`, `TrailDog`, `TrailHorse`, `TrailWheelchair`, `TrailSeason` |
  | `trailSurface.surface` | `TrailSurfaces` |
  | `trailDetailInfo.source` (and each `trailSources` field, a subset) | `TrailSource` |
  | `trailDetailInfo.detail` | `TrailDetail` |
  | `trailDetailViewerVote.direction`, `segmentNameViewerVote.direction` | the generated vote direction objects of `feed.trailDetailVote` and `feed.segmentNameVote`, if their values match |
  | `pathOneWay.sport`, `pathView.sports[]`, `segmentViewBasic.sport` | `SegmentSportGroup` (generated) |
  | `segmentViewBasic.kind` | `SegmentKind` (generated); `pathView.kind` takes `PathKind` (generated) |
  | `officialStatus.state` | `OfficialTrailState` |
  | `segmentView.status`, `segmentViewBasic.status`, `diveSiteView.status`, `diveSiteViewBasic.status` | `SegmentStatus` (hand-written in `SegmentRecords.kt` today) |
  | `segmentView.elevationSource` | `SegmentElevationSource` (likewise) |
  | `effortView.notRanked` | `NotRanked` |
  | `postProposalEmbedView.status` | `PostProposalStatus` |

  `pathView.source`, `segmentView.climb` and `pathOneWay.direction` have no Kotlin object today. They get none unless the drift check asks for one.
- **Order.** Several hand-written `all` lists are in display order, not the lexicon's. Examples: `TrailDog.all` is `no, leashed, yes`, where the lexicon has `yes, leashed, no`. `TrailDetail.all` starts with `difficulty`, where the lexicon starts with `surface`. Pickers and the trail details section iterate these lists. A generated object lists values in the lexicon's order.
- **Constants objects with more than constants.**
  - `TrailDetail`: `all`, `suggestable`, the width constants and `widthKind`, `valueOf`, `replace`, `detailsOf`, `isSuggestion`
  - `TrailSource.imports`
  - `TrailAttributes.Companion`: `MONTH_DAY`, `isMonthDay`, `WEBSITE`, `isWebsite`
- **Helpers on the views:**
  - `visibilityOrPublic` (on `ActivityView`, `PostView` and `QuotedPost.Post`)
  - `CommentView.ref`
  - `SegmentView.currentName` and `groupKey`
  - `OfficialStatus.closed`
  - `DiveSiteView.currentName`
  - `PostEmbedView.Proposal.isOpen`
  - `TrailAttributes.isEmpty`
  - `TrailSources.of(detail)` and `TrailSources.Companion.of(byDetail)`

  Swift reads only `currentName`, of segments and dive sites, in six views.
- **Limits.** `TrailAttributes`' ten and `ImportCardView.MAX_ROUTES` already match the generated names.
- **Field order.** Most views list required fields first already. `ImportCardView.postedAt` (required, last today) and `PathView`'s defaulted fields move. The constructors with many positional calls are the small ones: `SportCount`, `TrailSurface`, `PathOneWay`, `TrailConditionTag`, `GroupPartner` and `DetailsView`. Test builders in `app/fixtures` and `core/data` mostly name their arguments.

## Goals / Non-Goals

**Goals:**
- Generate `feed.defs` whole, with every class name kept and every serialized form kept, except `ActivityView`'s added `$type`.
- Keep the timeline, post embeds and media decoding exactly as today.
- Keep every picker and list in its current order.
- Keep the iOS app building, with the stub check clean.

**Non-Goals:**
- The queries, `TimelineItem` among them. The fifth change takes them. Until then `TimelineItem` keeps its wrapper members (`TimelineItem.Activity(view)`), since a generated `ActivityView` can't implement a hand-written interface.
- Changing any lexicon's schema or any limit's value.
- Objects for known values that no Kotlin code names today.

## Decisions

1. **One `generated` entry,** `app.activitytracker.feed.defs`. It is one lexicon file, and `isGenerated` matches it alone.
2. **Every union member is typed.** In the generator, a `DataNode` for a def that `memberOfAnyUnion` finds gets `typed = true`, as copies already do. The `field()` path still sets `typed` and records the union.
   - Effects:
     - `PostView`, `RepostedPostView` and `ImportCardView` keep their `$type`.
     - `ActivityView` gains one.
     - No generated def outside `feed.defs` changes, since a lexicon that's still hand-written can list only feed defs. A generator test pins both cases.
   - `TimelineItem` then encodes its `Activity` member like the others, and its `ACTIVITY_TYPE` aliases `ActivityView.TYPE`. A bare activity view still decodes outside the timeline (`getActivity`), where no union picks it by `$type`. Inside the timeline the union already required the `$type`, which `TimelineItem` wrote.
   - *Alternative:* a `typed: false` override to keep `ActivityView` untyped. Rejected: atproto writes `$type` on union members, the next change generates `getTimeline` where the generated union needs it, and an added field breaks no client.
   - *Alternative:* generate `getTimeline` now. Rejected: it pulls a query, its params and its paging into a change about views.
3. **Names by override,** from the table above. The five post union members are nested by `kotlin` overrides (`PostEmbedView.Proposal`, …), and the four unions are named by `union` overrides on their fields.
4. **Constants overrides** for the objects in the survey's table. Where several fields share an object, each field's override names it. Where a field's known values are a subset of the object's (`trailSources.*` within `TrailSource`), the object takes the superset's field (`trailDetailInfo.source`), and the others name it too. The generator refuses two different lists under one name, so if it does, the subset fields get no `constants` override, and the drift check says which.
   - `SegmentStatus` and `SegmentElevationSource` move from `SegmentRecords.kt` to generated.
   - The `names` overrides are whatever the drift check reports (`very_bad` → `VERY_BAD` follows the convention, so few are expected).
5. **Order goes in the lexicon.** Where a hand-written `all` differs from the lexicon's `knownValues` order, the lexicon's `knownValues` are reordered to the `all` order. That reorders no schema meaning (`knownValues` is a set to every reader but ours), and the new requirement states it.
   - `TrailDetail.all`'s order is the trail details section's, and `trailDetailInfo.detail`'s `knownValues` take it.
   - `lintLexicons` and `LexiconMirrorTest` run after.
   - *Alternative:* hand-written ordered lists beside the objects (`TrailDog.shown`). Rejected: two lists of the same values drift, and the lexicon is where a value's place belongs.
6. **Non-constant members become extensions** on the generated object, in the files that hold them today: `TrailDetails.kt` keeps `TrailDetail`'s functions and lists as `TrailDetail.xxx` extensions, and `TrailAttributes.kt` keeps the companion's month-day and website checks. Call sites read the same.
7. **View helpers become extensions** in the same files (`Views.kt`, `Posts.kt` and `TrailDetails.kt` shrink to their extensions; `ActivityMedia.kt` goes):
   - `visibilityOrPublic` ×3, `ref`, `groupKey`, `closed`, `isOpen` and `isEmpty`
   - `currentName` ×2
   - `TrailSources.of` ×2

   For Swift, `currentName` also becomes `PlaceNameTexts.currentName(segment:)` and `currentName(site:)` in `:app-common-api`, the place-name texts the iOS app already reads. The six Swift views call those, as the "Helpers Swift reads stay reachable from Swift" requirement asks.
8. **Named arguments by the old order,** as before, mapped from the constructors at the commit before this change. The risky ones are calls whose adjacent parameters share a type: `SportCount(sport, count)` is safe, but `ImportCardView`'s two `Instant`s and `PathView`'s strings aren't. The naming script maps strictly by the old order, and any call the new order would have changed goes in the commit message.
9. **Nsid.** `Nsid.FEED_DEFS` stays as it is. The views' `TYPE`s are `${FEED_DEFS}#…` strings generated from the lexicon, and the hand-written `TYPE` constants go with their types.

## Risks / Trade-offs

- **`ActivityView`'s new `$type`.**
  - **Risk:** a test, fixture or AppView golden file compares a view's JSON exactly, and fails. A client that rejects unknown keys would break.
  - **Mitigation:** `AtJson` ignores unknown keys on every client, and the iOS app decodes through it. Tests that compare JSON are updated in the same commit as the generator change, which names them.
- **A post decoded as `Unknown`.**
  - **Risk:** if a member's `$type` were lost, the timeline and post embeds would skip posts silently.
  - **Mitigation:** decision 2, plus the existing timeline and embed round-trip tests. A new test decodes a timeline holding all four kinds and re-encodes it unchanged.
- **Display order.**
  - **Risk:** a picker or the trail details section reorders.
  - **Mitigation:** decision 5 keeps every `all` order. The trail UI tests and the Android screenshot references render them, and must not change.
- **Positional swaps that still compile.**
  - **Risk:** a positional call whose parameters reorder between two of the same type changes meaning silently.
  - **Mitigation:** detekt's `NameGeneratedLexiconArguments` finds every call. The script maps by the old order. Then `check` runs.
- **Swift export.**
  - **Risk:** a contract signature naming a view could be generated as a stub, or a Swift view could lose `currentName`.
  - **Mitigation:** class names don't change, the new `PlaceNameTexts` functions take the generated types, and the iOS build runs the stub check.
- **Size.**
  - **Risk:** about 200 files change, most by an import, and a review can miss a real change among them.
  - **Mitigation:** commit by concern, as before: the generator change and its test; generation, overrides and lexicon order; extensions; imports; named arguments; the Swift calls; docs.
