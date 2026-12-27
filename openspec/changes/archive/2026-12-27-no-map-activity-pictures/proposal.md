# Proposal

## Why

An activity with a route opens with a map. One without often opens with nothing: a strength session, a pool swim, yoga or an indoor climb is a title and a figure or two in the feed, though its sets, lengths, heart rate or ticks are stored. The activity page is plainer still, since even a dive whose card shows its depth opens with no picture.

## What Changes

- An activity with no route the viewer may see opens with a picture of the effort, drawn from its own data, on its feed card and its page alike: sets, pool lengths, climbed routes, a ski day's runs, depth, splits, power or heart rate. Photos still lead, with the picture as a tile beside them.
- Only real data is drawn. An activity with nothing to draw gets no picture and no stock art; a lone figure is set larger instead.
- Cards for sports without a pace or speed show average heart rate, calories and sets beside the time, and an indoor ride shows its average power.
- Activity records carry small new summaries (sets, lengths, heart rate, power), each kept to the audience of the data it comes from.
- The feed serves each climbed route's grade and whether it was sent, to viewers who may see the ticks.
- **All** existing activities get the summaries through a one-time upgrade, whose code is removed once it has run. The app isn't in production, so it needs no lasting feature or staged release.
- The athlete's feed card choice gains the new kinds.

Out of scope: new ways to enter data by hand, link preview images, and using a venue's sign as a picture (the card already names the venue under the title, and one board would repeat down the feed).

## Capabilities

### New Capabilities
- `feed/effort-pictures`: which picture stands in for a map, what each draws, the summaries behind them and who may see them.

### Modified Capabilities
- `feed/feed-cards`: a card with no route opens with its effort picture, and what a card with nothing to draw shows.
- `feed/activity-stats`: the figures on cards for sports without a rate and for indoor rides.
- `feed/activity-page-layout`: the page opens with the effort picture, and the chart it shows isn't opened a second time.
- `climbing/route-ticks`: timelines serve each climbed route's grade and result.

## Impact

- **Lexicons:** optional fields on `feed.activity` and `feed.activityDetails`, new `cardPreview` values and a field on `feed.defs#tickSummary`. No breaking change and no new permission.
- **Shared code:** `core/lexicon`, `core/data-activity`, `app/common/api`, `app/common/ui`, `feature/detail`, `app/fixtures`, strings.
- **AppView:** bounds for the new fields, and grades in the tick summary.
- **iOS:** the native card, activity page and import preview.
- **Existing data:** one rewrite of each activity that has something to add.
- **Docs:** DESIGN.md's feed card, the activity page's surface brief and `privacy-model.md`.
