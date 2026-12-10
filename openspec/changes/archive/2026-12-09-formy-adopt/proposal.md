# Proposal

## Why

After `formy-read`, an athlete sees their workouts from Treeline or Kimbia here, but only read-only. They can't choose who sees them, match them to segments, add gear or get likes, and moving their history over means re-importing files by hand. After `formy-write`, some activities share an rkey with another app's for-my record. The athlete needs to know when that record stays public in another app, and the activity has to go when they delete it in that app. Depends on `formy-read` (the index and the shared activities) and `formy-write` (the shared-rkey write path and the never-edit-others rule).

## What Changes

- On their own shared activity, an athlete can **Bring it into the app**. It opens the import preview, filled from the for-my record, or from its attached source file when it has one. Saving writes our activity at the shared record's rkey, with the visibility and categories they pick. The other app's record is left as it is, and the shared activity stops being listed separately.
- **Bring in all** (Settings, and on the athlete's activity list when they have shared activities) brings every shared activity in through the batch import flow, with its duplicate checks.
- When an activity's rkey holds another app's public for-my record, Edit and the visibility pickers say that the workout stays public in that app, whatever they choose here.
- When another app's for-my record is deleted and an activity of ours shares its rkey, our activity is deleted too, as the for-my.space convention asks. Before deleting, the client confirms that the record is gone from the athlete's PDS. A switch in Settings, on by default, turns this off.

## Capabilities

### New Capabilities
- `feed/formy-adoption`: bringing shared activities into the app, telling the athlete when another app keeps a public copy, and following other apps' deletes for activities that share their rkey.

### Modified Capabilities
None. `feed/formy-activities` (from `formy-read`) already stops listing a shared activity once an activity of ours shares its rkey, and `feed/formy-mirror` (from `formy-write`) already keeps our app from editing the other app's record.

## Impact

- **Lexicons:** a new owner-only query, `feed.getSharedCoreDeletes` (the athlete's activities whose rkey lost another app's for-my record), a `sharedCore` field on the owner's `activityView.viewer` (the writing app's name, and whether it's public), and a `followDeletes` field on `actor.sharePrefs`.
- **AppView:** keep tombstones for foreign for-my deletes at rkeys that hold one of our activities, the query, and the viewer field.
- **Clients:** the Bring in action and the import preview built from a for-my record or its source blob (`ActivityFileReader`), Bring in all through batch import, the visibility notice in Edit and the pickers, and a session-start sweep that deletes after a confirmed 404. Android, desktop, web and iOS, with fixtures and screenshots.
