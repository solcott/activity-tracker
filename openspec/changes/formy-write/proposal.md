# Proposal

## Why

Joining for-my.space means our athletes' public workouts show up in Treeline, Kimbia and every other app that reads `space.for-my.activity`, so their history isn't locked in here. The lexicon is public-repo only, and our app is built around tiers and per-category visibility. So writing must publish exactly what the athlete already made public, and never more. It must also follow the shared "one workout, one record" convention, or our records would show up as duplicates in other apps. Depends on `formy-read` for the lexicon models, the sport mapping and the same-workout matcher.

## What Changes

- A new setting, **Share public activities with other apps (for-my.space)**, synced in the athlete's `self` space. It is **off by default** while the lexicon is in beta.
- With it on, every Public activity also gets a `space.for-my.activity` record in the athlete's repo, at the same rkey as its `feed.activity`. The for-my record is projected from the activity's public form. A detail category narrower than Public leaves its fields out: a hidden start writes day precision, a hidden map writes no route or location, and hidden heart rate or power writes no such metrics.
- The for-my record follows the activity through edits, trims and visibility changes. When the activity leaves Public, is deleted, becomes a member of a combined activity, or the setting is turned off, the for-my record is deleted. One workout yields one record: a combined activity writes one, and its members and legacy recordings write none.
- Before saving a new activity, the client checks the athlete's existing `space.for-my.activity` records from other apps with the same-workout rules. On a unique match, the new activity takes that record's rkey and writes no for-my record of its own. Nothing ever edits another app's for-my record.
- Deleting an activity also deletes the for-my record at its rkey, whichever app wrote it, as the for-my.space convention asks.
- Turning the setting on publishes for-my records for existing Public activities. Turning it off deletes the ones we wrote.
- Our OAuth client metadata publishes `space.for-my.activity_url_template`, so other apps can link back to the activity here.

## Capabilities

### New Capabilities
- `feed/formy-mirror`: writing, keeping and removing athletes' public activities as `space.for-my.activity` records, the setting that controls it, and write-time dedup against other apps' records.

### Modified Capabilities
None. Existing visibility, combine and delete requirements keep their meaning. `feed/formy-mirror` adds what happens to the for-my record alongside each of them.

## Impact

- **Lexicons:** a new `actor.sharePrefs` record (in `self`), generated with the `actor` namespace, plus `Nsid`. An optional `sha256` on `feed.activitySource` (in `self`) keeps an import's file hash. The new record joins the athlete space declaration, so a session signed in before this ships must sign in again (the existing grant prompt) before the setting can be turned on.
- **core/data-activity:** a projection from the public layout to `space.for-my.activity` (units, the 1000-point polyline, the altitude encoding, day precision, sport mapping), built on formy-read's `formy` helpers and `TrackMath`.
- **core/data-activity:** a new `syncFormy` outbox operation queued after each create, edit, trim, combine and split; `moveActivity` deletes the for-my record before narrowing; deletes also delete it. There's a new backfill and withdraw operation, and a pre-save lookup of the athlete's for-my records.
- **Settings UI** on Android, desktop, web and iOS, with fixtures and screenshots.
- **The AppView** serves the client metadata, adding the template key. It indexes `actor.sharePrefs` only if a server feature later needs it, which none does now.
- No OAuth scope change: `transition:generic` already covers the collection.
