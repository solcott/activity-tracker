# Proposal

## Why

Since records are checked before sending (Dec 20, 2026), the app refuses its own GPS tracks. It uploads a track as `application/gpx+xml`, the PDS works out the type from the bytes and stores `application/xml`, and the lexicon accepts only the first. The refused track then holds back that activity's streams, zones, original file and devices. An import of 1,664 activity records on the local stack left no tracks, 218 with streams and 208 with zones.

## What Changes

- **A track's lexicon accepts the types a PDS may store it as**: `application/xml` and `text/xml` beside `application/gpx+xml`.
- **Changes the app itself refused are tried again after an update.** When the app's record rules change, each change refused by the old rules is sent once more, so the tracks and what waits behind them upload without the athlete pressing Send again on each.
- **Tests use a PDS that decides the type from the bytes**, as the real one does, so a mismatch like this fails a test.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `data/record-validation`: a blob field accepts every type a PDS may report for what the app uploads there.
- `data/outbox`: a write refused by the app's own check is tried again when the app's record rules change, not only when the athlete retries it.

## Impact

- **Lexicon:** `app.activitytracker.feed.activityTrack`, with its generated Kotlin. It only accepts more, so existing records stay valid.
- **Client:** the record check, `RejectedChanges` and the session start in `SessionRunner`, on every platform.
- **Tests:** the fake PDSs in `core/data` and `:app-common-presenter-testing`.
- **Nothing else:** no AppView change (it neither indexes nor serves tracks), no migration, no new permission.

## Later work (not in this change)

- Making imports faster: `faster-bulk-imports`, which builds on this.
- Rebuilding tracks for an activity whose queued writes were discarded or whose site data was cleared. Those need importing again.
