# Tasks

## 1. Lexicon mirror

- [ ] 1.1 Copy upstream `activity.json` and `defs.json` into `lexicons/space/for-my/`, with the upstream commit recorded beside the `space.for-my` entry in `core/lexicon/lexicon-overrides.json`. Verify with `./gradlew lintLexicons`.
- [ ] 1.2 Mark `space.for-my` `generated` in `lexicon-overrides.json`, declaring any deliberate differences. Verify that `./gradlew :core-lexicon:generateLexiconModels` emits the `space.for-my.*` models and `LexiconMirrorTest` passes in `:core-lexicon:jvmTest`.
- [ ] 1.3 Add `Nsid.FORMY_ACTIVITY` and put it in `indexedCollections`. Verify with an `Nsid` test asserting that the collection is indexed and the AppView's Jetstream filter includes it.

## 2. Shared decoding, sport mapping and matcher (core/lexicon)

- [ ] 2.1 Add decimal-string parsing (no `+`, no exponent; a bad value becomes absent) and the for-my `altitude` decoder (zigzag, 5-bit, +63, no 1e5 scaling, ignored when its count differs from the polyline's). Verify with unit tests covering the upstream example `[1609, 1612, 1610]` ↔ `"qcBEB"` and rejected strings such as `"1e4"`.
- [ ] 2.2 Add the mapping table between (sport, discipline, environment, motorAssist) and our sport and subSport, in both directions, with an unknown value mapping to a generic activity. Verify with a test that every for-my knownValue pair from `/docs/sports` maps to a catalog sport and back again.
- [ ] 2.3 Implement `FormyMatch` (rules 1 to 4, exact and day precision, unique-both-ways). Verify with unit tests for each rule, the upstream examples (an 8-hour hike containing a summit push is two workouts; a ski day with movingTime only is one) and the two-candidates case.

## 3. AppView storage and indexing

- [ ] 3.1 Add a Flyway migration for `formy_activities` (did, rkey, cid, the decoded fields, createdWith clientId, indexed_at) and `formy_pairs`, in H2-portable SQL. Verify that `./gradlew :server-appview:test` migrates the H2 database cleanly.
- [ ] 3.2 Add `FormyIndex` to `Indexer`: create, update and delete from repo commits only, ignoring space copies and accounts without an `actor.profile`, with the validation from the spec. Verify with AppView tests for each spec scenario under "Index shared activities", "Follow edits and deletes" and "Validate shared records".
- [ ] 3.3 Drop an athlete's shared activities when their profile is deleted, and index existing ones when a profile is first indexed. The backfill reads a verified repo snapshot as `RepoReindexer` does, limited to `space.for-my.activity`, within its parallelism limit. Verify with a test using a stubbed PDS holding 40 records.
- [ ] 3.4 Compute `formy_pairs` whenever either side is indexed or deleted (our activity's public form against the shared record, through `FormyMatch`). Verify with tests: a pair is created and removed as either side comes and goes, and two candidates make no pair.

## 4. Client metadata

- [ ] 4.1 Add a client-metadata fetcher on `Outbound.guarded` (https only, no redirects, a 64 KB cap, raw-JSON read of `client_name`, `client_uri`, `logo_uri` and `space.for-my.activity_url_template`, the five upstream template checks, a 24-hour cache with failures cached for 1 hour). Verify with MockEngine tests for a valid template, a `client_id` mismatch, a template on another origin, a redirect, a private address and the cache hit.

## 5. Serving

- [ ] 5.1 Add `sharedFrom` (`clientId`, `name`, `url`) to `feed.defs#activityView` in the JSON and the generated model, and let `getActivity` accept a `space.for-my.activity` AT-URI. Verify with `LexiconMirrorTest` and a `lexicon-auditor` run with no findings.
- [ ] 5.2 Merge shared activities into `getAuthorActivities` and `getTimeline` by start. Leave out any with an `activities` row at the same (did, rkey) or a pair, and apply blocks and mutes. Serve them only to clients that send the shared-activities feature header. Verify with AppView tests for each scenario under "Never show our own activity twice", "Hide shared activities that repeat one of ours" and "Serve shared activities in feeds", and one showing that an old client gets none.
- [ ] 5.3 Build the shared view: only the record's fields, date only for day precision, no viewer like or counts, and `sharedFrom` from the metadata cache (falling back to "Another app" with no link). Verify with AppView tests for "Show what a shared record holds" and "Name the writing app".

## 6. Clients

- [ ] 6.1 Map `sharedFrom` views in `:core-data-feed`, and send the feature header from `XrpcClient`. Verify with `:core-data:jvmTest` repository tests over MockEngine responses that contain shared activities.
- [ ] 6.2 Draw the shared feed card and activity page in the Compose UI. Name the app, link out through the platform browser, show only the date for day precision, and show no like, comment, segment, gear or group sections. Add sample states to `:app-fixtures`. Verify with the UI tests, `ContentLoadingConformanceTest` and new screenshots updated with `updateDebugScreenshotTestDefaultTestSuite`.
- [ ] 6.3 Draw the same in the iOS SwiftUI views from the shared contracts, adding strings to `strings.xml` and running `generateIosResources`. Verify with the iOS build and snapshot tests on the iOS 26.0 simulator.

## 7. Docs

- [ ] 7.1 Describe in AGENTS.md (`CLAUDE.md`) what the AppView indexes from `space.for-my.activity`, and that it never writes it. Verify by running `rules-check-drift` with no drift reported.

## 8. Integration

- [ ] 8.1 On the local stack (`scripts/dev.sh --seed alice`), write a `space.for-my.activity` to alice's repo with goat, then confirm it appears in a follower's timeline and opens its page. Then write `feed.activity` at the same rkey and confirm the shared one disappears.
- [ ] 8.2 Run `./gradlew check` and confirm it passes.

## Workflow follow-up

- Archive `formy-read` once it is reviewed, so `feed/formy-activities` exists as a main spec before `formy-write` and `formy-adopt` are applied.
