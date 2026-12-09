# Design

## Context

See proposal.md for why. The upstream lexicon lives at `tangled.org/larakin.systems/for-my` (`lexicons/space/for-my/{activity,defs}.json`, Beta v1, MIT). Its conventions (`/docs/conventions`, `/docs/extending`) define dedup ("lower rkey wins", the same-workout matcher), sidecars (an app's own collection at the same rkey) and the `space.for-my.activity_url_template` client-metadata key. Their units differ from ours: non-integer measures are decimal strings in metres and m/s, with times in seconds and lap times in ms. Ours are integers (metres, mm/s, cm for pool length).

The AppView indexes only `Nsid.indexedCollections` from Jetstream. It already reads repos for backfill and verifies handles, but it never writes.

## Goals / Non-Goals

**Goals:**
- Pinned, generated models for `space.for-my.*`, which `formy-write` and `formy-adopt` reuse.
- One same-workout matcher, defined over for-my records, used by the AppView now and by clients later.
- Shared activities in lists, timelines and a page, without double entries.

**Non-Goals:**
- Writing anything (`formy-write`), or turning a shared activity into ours (`formy-adopt`).
- Likes, comments, segment matching, gear, grouping, clubs or stats over shared activities. Their tracks are public, but segment matching runs only on `feed.segmentTrack`s under the athlete's consent, and a shared activity has none.
- Indexing accounts that never used our app.
- Sidecars other apps write. We don't read Treeline's photos.

## Decisions

**1. Mirror upstream JSON as an external generated namespace.** Copy the two files into `lexicons/space/for-my/`, mark `space.for-my` `generated` in `lexicon-overrides.json`, and let `LexiconMirrorTest` hold the Kotlin to the JSON. Record the upstream commit and licence in `lexicons/space/for-my/README.md`, since the overrides file is JSON and holds no comments. The generator skips fields upstream marks for writers only (`unread`, its `labels` union), which nothing here reads. *Alternative:* hand-write a partial model. Rejected because the repo already generates external namespaces (`community.lexicon`, `org.atgrp`), and a pinned copy makes upstream changes a reviewed diff.

**2. The matcher compares for-my records only.** `FormyMatch` (in core/lexicon, next to the models) implements the upstream rules over two `space.for-my.activity` values. To compare one of our activities, project it to its for-my form first. The AppView compares it at full precision: its exact start and elapsed time from every tier it holds, as for-my.space's rules say to compare the athlete's real workout. None of that is served; only whether a pair exists changes what is listed, and a shared record is public anyway. *Alternative:* a matcher over our `ActivityRecord`. Rejected because it would duplicate the upstream rules in two shapes, and `formy-write` needs the for-my form anyway. Our `feed/import-duplicates` search stays as it is. It answers a different question (combine recordings), with different thresholds.

**3. Suppress at read time, not at index time.** Store every shared record. At query time, leave out a shared row whose (did, rkey) has a row in `activities`, or that is paired with one of ours (`formy_activities.activity_uri` for the same rkey, and `paired_with`, recomputed for the records near a start whenever either side is indexed or deleted; a column suffices, since a unique match pairs each shared record with at most one activity). That way a mirror that arrives before or after our record, or an activity that changes visibility, never needs re-indexing. Same-rkey suppression ignores tier on purpose: a viewer who can't see our Followers activity also doesn't see its public for-my twin listed beside it. That twin can only exist if another app wrote it, and it stays public in that app.

**4. Serving shape.** Add a `sharedFrom` object (`clientId`, `name`, `url`, and `dateOnly` for a day-precision record, so clients show a date with no time) to `feed.defs#activityView`, and let the shared activity's URI be its `space.for-my.activity` AT-URI. `getActivity` accepts that URI and fills only the fields a shared record has. Clients branch on `sharedFrom` to drop interaction sections. *Alternative:* a separate view type in a union. Rejected because every list, card and pager would need a second path, while the card already renders absent fields.

**5. Client metadata.** Fetch it with `Outbound.guarded`, which already refuses private addresses, adding https only, no redirects and a 64 KB cap. Read `client_name`, `client_uri`, `logo_uri` and the template key from the raw JSON. Cache per `clientId` for 24 hours, and cache failures for 1 hour. Apply the five upstream checks for the template.

**6. Sport mapping table** in core/lexicon: (sport, discipline, environment, motorAssist) maps to our sport and subSport, and back. It's the same table `formy-write` uses, so the two directions stay consistent. Unknown values fall back to a generic activity.

## Risks / Trade-offs

- [Upstream Beta v1 changes] → The copy is pinned, and readers ignore unknown fields. A breaking change only needs a re-index, because nothing is written.
- [Other apps don't honour "lower rkey wins", so duplicates appear] → Matcher-based suppression (Decision 3) hides a shared record that repeats one of ours.
- [Backfill load for large histories] → Read the repo the way `RepoReindexer` does (a verified `getRepo` snapshot over the guarded client), limited to `space.for-my.activity`, and keep within its parallelism limit, rather than paging unverified `listRecords`.
- [Fetching third-party metadata is an SSRF surface] → Decision 5. The fetch is the AppView's only outbound call to an arbitrary host.
- [Feeds show activities that can't be liked] → The card says which app it is from, so the missing actions read as intended.

## Migration Plan

One Flyway migration adds `formy_activities` (with its `paired_with` column), `actors.has_profile`, `actors.formy_backfill_queued_at` and `repo_reindexes.collections`. Deploy the AppView, then run the backfill for existing profiles once as a job. Rollback: stop indexing the collection. Old clients ignore `sharedFrom`, but they would show shared rows as plain activities, so the AppView serves shared rows only to clients whose `Activitytracker-Features` header names `shared-activities` (`ClientFeatures`), which this change's clients send; a feature header needs no version scheme and works the same for every platform.

## Open Questions

- How should the feed card mark "from Treeline", as a byline or a badge? This is a UI detail that can be settled when building the card.
