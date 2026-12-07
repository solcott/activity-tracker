# Proposal

## Why

This is the fourth of five feed codegen changes. The first three generated feed's records (the small ones, the places and the activity records) one lexicon at a time, with no serialized change. What's left of feed is `feed.defs` (56 view defs the AppView serves) and the queries. The views' mirror is about 1,700 hand-written lines across eight files. Every field the AppView adds to a view needs a hand edit, and only the drift check catches a slip. The views are also the types the most code reads after the records: `ActivityView` appears in 146 files outside `core/lexicon`, `SegmentView` in 51 and `PostView` in 42.

## What Changes

- **Generated list.** Add `app.activitytracker.feed.defs` to `generated`, and delete its hand-written types:

  | File | Hand-written types for `feed.defs` |
  |---|---|
  | `Views.kt` | `ActivityView`, `ActivityViewerState`, `CommentViewerState`, `DetailsView`, `GroupPartner`, `InviteView`, `InviteeView`, `MemberView`, `RecordingView`, `CommentView`, `ThreadView`, `ElevationProfile`, `SegmentView`, `PathView`, `PathOneWay`, `OfficialStatus`, `OfficialTextView`, `OfficialPhotoView`, `SegmentNameAdoption`, `SegmentNameProposalView`, `SegmentNameViewerVote`, `SegmentViewerState`, `TrailDetailInfo`, `TrailDetailSuggestionView`, `TrailDetailViewerVote`, `SegmentViewBasic`, `EffortView`, `LeaderboardEntry`, `MayorEntry`, `DiveSiteView`, `DiveSiteViewerState`, `DiveSiteViewBasic`, `DiveSiteConditions`, `DiveSiteMonth`, `DiveSiteRegularEntry` |
  | `Posts.kt` | `PostView`, `PostViewerState`, `RepostedPostView`, `ReasonRepost`, the unions `PostEmbedView`, `QuotedPost` and `QuotedPostEmbed` and their members |
  | `TimelineItem.kt` | `ImportCardView`, `SportCount`, `CardRoute` |
  | `ActivityMedia.kt` | the union `ActivityMediaView` and `ActivityMediaView.Image` |
  | `TrailAttributes.kt` | `TrailAttributes`, `TrailSurface` |
  | `TrailDetails.kt` | `TrailSources` |
  | `TrailReports.kt` | `TrailConditions`, `TrailConditionTag`, `TrailReportView`, `TrailPhotoView` |
  | `ClubEvents.kt` | `ActivityClubEvent` |

- **Names stay.** `kotlin` overrides keep every name the convention doesn't give:
  - `feed.defs#viewerState` → `ActivityViewerState`
  - the union members nested in their unions: `PostEmbedView.Proposal`, `PostEmbedView.Quote`, `QuotedPost.Post`, `QuotedPost.Unavailable` and `QuotedPostEmbed.Link`
  - `#imageView` → `ActivityMediaView.Image`, which carries over

  `union` overrides keep the four unions' names: `ActivityMediaView`, `PostEmbedView`, `QuotedPost` and `QuotedPostEmbed`. `PostEmbedView.Proposal` stays a member of both `PostEmbedView` and `QuotedPostEmbed`, as it is today.
- **Constants objects generated** from the views' known values, under their current names where one exists: `InviteStatus`, `OfficialTrailState`, `NotRanked`, `PostProposalStatus`, `TrailSource`, `TrailDetail` and the trail attribute objects (`TrailSurfaces`, `TrailSmoothness`, `TrailSacScale`, `TrailPisteDifficulty`, `TrailPisteGrooming`, `TrailDifficulty`, `TrailVisibility`, `TrailLit`, `TrailDog`, `TrailHorse`, `TrailWheelchair`, `TrailSeason`), and `SegmentStatus` and `SegmentElevationSource`, which leave `SegmentRecords.kt`. Fields whose values a generated object already lists take that object: `Visibility`, `SegmentSportGroup` and `SegmentKind`. A list a UI shows in a particular order keeps that order: the lexicon's `knownValues` take the order the hand-written `all` has, with no schema change.
- **`$type` on every union member.** The generator gives `$type` to a def that any lexicon's union lists, not only a generated one's. Without that, `PostView`, `RepostedPostView` and `ImportCardView` (members of `getTimeline`'s hand-written union) would lose the `$type` they carry today, and the timeline couldn't decode them. **`ActivityView` gains a `$type`** (`app.activitytracker.feed.defs#activityView`), which it is the one member not to write today. This is the change's one serialized difference: JSON gains a field that every client already ignores. `TimelineItem` stays hand-written until the queries change, but its activity member no longer adds the `$type` itself.
- **Helpers become extensions,** beside the types, with call sites reading the same:
  - `visibilityOrPublic` (`ActivityView`, `PostView`, `QuotedPost.Post`)
  - `CommentView.ref`, `SegmentView.groupKey`, `OfficialStatus.closed`, `PostEmbedView.Proposal.isOpen`
  - `SegmentView.currentName` and `DiveSiteView.currentName`
  - `TrailAttributes.isEmpty`, `isMonthDay` and `isWebsite`
  - `TrailSources.of(detail)` and `TrailSources.of(byDetail)`
  - the constants objects' members that aren't constants: `TrailSource.imports`, `TrailDetail.suggestable`, the width constants and `widthKind`, `valueOf`, `replace`, `detailsOf` and `isSuggestion`

  The iOS app reads two of these, `currentName` on segments and dive sites. They also become functions on an exported contract, as `ClubEventTexts.cancelled` did.
- **Limits.** Every limit `TrailAttributes` and `ImportCardView` hold already has its generated name (`MAX_SURFACES`, `MAX_WIDTH_CM`, `MAX_ROUTES`, …), so callers don't change.
- **No other serialized change.** No package, class or property name changes. Positional calls are named by the old parameter order.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `dev/lexicon-mirror`:
  - A def that any lexicon's union lists carries `$type`, whether or not that union is generated yet.
  - A constants object's order is the lexicon's `knownValues` order, so a list shown in a set order states it in the lexicon.
  - A constants object's members that aren't constants become extensions on it.

## Impact

- **`core/lexicon`:**
  - `Views.kt` and `Posts.kt` are deleted, or keep only their extensions.
  - `TimelineItem.kt` keeps only `TimelineItem` and its serializer.
  - `ActivityMedia.kt` is deleted.
  - `TrailAttributes.kt`, `TrailDetails.kt` and `TrailReports.kt` keep their extensions.
  - `lexicon-overrides.json` gains the entries.
  - `config/detekt/generated-lexicon.yml` is regenerated.
- **`tools/lexicon`:** the generator marks every union member typed (a few lines in `Generator.kt`), with a test.
- **Dependents:** imports, named arguments and the `ActivityView` `$type`:
  - `core/data` (about 56 files that build views)
  - `server/appview` (15), `app/fixtures` (11), `server/segment-importer` (7)
  - the segment, record, detail and feed features
  - AppView tests that compare a view's JSON exactly
- **iOS:**
  - `DiveSitePage`, `SegmentPage`, `StarredSegmentsView`, `DiveSiteBrowseView`, `CreateDiveSiteView` and `DesignGallery` read `currentName` through the new exported function.
  - The stub check must stay clean.
- **No behaviour change** beyond `ActivityView`'s `$type`:
  - no lexicon schema change
  - no AppView migration
  - no client data change
