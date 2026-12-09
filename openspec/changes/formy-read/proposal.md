# Proposal

## Why

for-my.space (`space.for-my.activity`) is a shared, app-neutral atproto lexicon for workouts, started by Treeline and Kimbia and launched 2026-12-08 (Beta v1). Athletes who already log in those apps have public activity history in their repos that our app ignores. Showing it lowers the cost of trying us, and reading is the low-risk half of joining the lexicon: it writes nothing to anyone's repo, so a change to their beta schema costs us only a re-index.

This is the first of three changes (`formy-read`, then `formy-write`, then `formy-adopt`), and it brings in the lexicon models and the shared "same workout" matcher the other two build on.

## What Changes

- Mirror `space.for-my.activity` and `space.for-my.defs` as an external lexicon namespace, generated like `community.lexicon`, and checked by the lexicon mirror test.
- The AppView indexes `space.for-my.activity` records from the repos of athletes who have an `app.activitytracker` profile, from Jetstream and by backfilling their existing records when the profile first appears.
- The AppView serves those records, called "shared activities" here, as read-only activities in the athlete's activity list, their followers' timelines and an activity page. Each one names the app that wrote it and links back to the activity in that app when that app publishes a link template.
- A shared activity is not served on its own when the athlete has one of our activities at the same rkey, or when the for-my.space "same workout" rules pair it with one of their activities. That way our own mirrors (from `formy-write`) and duplicates never show twice.
- Shared activities are public data, so anyone who may see the athlete may see them. They carry no likes, comments, segment efforts, gear or groups.

## Capabilities

### New Capabilities
- `feed/formy-activities`: indexing other apps' `space.for-my.activity` records, matching them against athletes' own activities, and serving them read-only in feeds and on an activity page.

### Modified Capabilities
None. Feeds gain a new kind of entry, which `feed/formy-activities` specifies, without changing any existing requirement.

## Impact

- **Lexicons:** a new `lexicons/space/for-my/` (copies of upstream, pinned), `lexicon-overrides.json` and `Nsid` (`indexedCollections`). `feed.defs#activityView` (or a sibling view) gains the shared-activity fields, and `getActivity`, `getAuthorActivities` and `getTimeline` return them.
- **core/lexicon:** generated `space.for-my.*` models, the for-my sport and discipline mapping to our sport catalog, and the same-workout matcher (pure, shared by AppView and clients).
- **AppView:** a new table and Flyway migration, the indexer, profile-triggered backfill, views and routes, and an SSRF-hardened fetch of the writing app's OAuth client metadata for its name and link template.
- **Clients:** feed cards and an activity page for shared activities on Android, desktop and web (Compose) and on iOS (SwiftUI), plus fixtures and screenshots.
- No OAuth scope change, and nothing new is written to any repo.
