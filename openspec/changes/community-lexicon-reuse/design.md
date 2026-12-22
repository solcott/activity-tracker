## Context

The app defines about 55 record lexicons under `app.activitytracker`. It already reuses Lexicon Community's calendar (`calendar.event`, `calendar.rsvp`, `calendar.collection`) for club events, with `club.eventDetails`/`club.rsvpDetails` extending them, and writes `space.for-my.activity` copies for other apps. The upstream manifest (`lexicons/upstream.json`, `track-upstream-lexicons`) vendors Lexicon Community's calendar and location lexicons; `oauth-permission-sets` has landed. Only `club.eventDetails`, `club.rsvpDetails` and partly `graph.block` and `club.profile` say in their descriptions why they exist.

Club events already write a `CalendarLocation.Geo` meeting point and keep other locations on edit (`ClubEventRepository`); nothing shows them. Sites store their centre as integers in 1e-7 degrees. Settings has no AI-related page.

## Goals / Non-Goals

**Goals:**
- Every record type carries its reuse decision, checked by a test.
- Sites readable by other apps' place-aware clients.
- The AI preference written, shown and honoured, scoped to our collections.

**Non-Goals:**
- Replacing follows, posts, comments, likes, reposts or profiles with Bluesky's or the community's.
- Cross-posting to Bluesky (decided yes; its own change).
- Proposing our lexicons upstream.
- Any AI feature.

## Decisions

**1. The reuse note lives in each lexicon's description, the table in `lexicons/README.md`, and a test holds it.** `LexiconReuseTest` (`:core-lexicon` jvmTest, beside `LexiconMirrorTest`) reads every `lexicons/app/activitytracker/**.json` whose main def is a `record` and fails without "Reuse:" in its description. Descriptions flow into generated KDoc, so the reason is where developers read the type. Outcomes:

| Records | Outcome | Weighed against | Reason (short) |
|---|---|---|---|
| `feed.activity`, details, streams, zones, track, source, devices | keep ours | `space.for-my.activity` (mirrored), single-app fitness lexicons | tiers, detail categories and streams |
| `actor.profile`, `actor.privateDetails` | keep ours | `app.bsky.actor.profile` | athletic details; name and photo start from Bluesky's |
| `graph.follow`, `followApproval`, `followDecline` | keep ours | `app.bsky.graph.follow` | approval; a Bluesky follow isn't following training |
| `graph.block`, `graph.mute` | keep ours, read Bluesky's blocks | `app.bsky.graph.block` | space-held blocks; Bluesky's already honoured |
| `feed.post`, `comment`, `repost`, `like`, `commentHide` | keep ours | `app.bsky.feed.*`, `interaction.like` | non-public ones live in tier spaces |
| `feed.site` | extend | `location.geo`, `location.place` | integer centre for matching, geo for others |
| `feed.diveSite` | keep (legacy) | — | superseded by `feed.site` |
| `actor.vouch` | keep ours | `app.bsky.graph.verification` | scoped, organization-only |
| `club.*` events and details | extend | `calendar.*` | already |
| gear, goals, segments, paths, routes, reports, votes, other club records, settings records | keep ours | none shared; `world.treeline.*` single-app | — |

**2. `feed.site#location` is a ref to `community.lexicon.location.geo`.** Optional, so old records stay valid and the AppView's matching stays on the integers. Written by `SiteRepository` and the segment importer's publish (`scripts/segment-import`, `tools`), formatted from the integers with seven decimals (no float on the wire: geo's fields are strings). The indexer checks it against the centre and ignores a disagreeing one; nothing is stored, since it's derivable.

**3. Club event places: show, keep.** `club.defs#eventView` carries only the meeting point, not the record's `locations`, so the AppView indexes one line from them (`CalendarEventRecord.placeLine`: the first `Address`'s name, street, locality and region, else its country, or a `Place`'s name) into `club_events.meeting_place` and serves it as `eventView.place`; the page shows it under the meeting point, or alone where there is none, and editing keeps non-geo locations as it does today. It is the record's own public-to-the-event text, served to exactly those who see the event. FSQ and H3 have no readable name and are kept but not shown.

**4. AI preference: vendor, write per collection, index, expose.**
- Vendor `community.lexicon.preference.ai` (bump the Lexicon Community pin through `upstream-lexicon-bump`; generated like the rest of `community.lexicon`).
- `AiPreferenceRepository` (`:core-data-profile`): reads the athlete's records (`listRecords`), writes through the outbox one record per collection in `AiPreferenceCollections` (activities, posts, comments, segments, trail reports, site reports, routes, gear items, goals) with a deterministic rkey per collection so repeats replace, deletes them for No preference, never touches `self`. The settings page derives Allow / Don't allow / Mixed / No preference from the app-written records.
- AppView: indexes the records from repos only for actors it has, into `ai_preferences` (did, collection or `self`, four nullable booleans), `HELD_ROWS`-dropped with the record and account; `effectiveAiPreference(did, collection, use)` in `api/`, used by nothing yet, named by `atproto-guidelines-enforcement`. A new Flyway migration. No query serves it (it's in the athlete's public repo anyway).
- Scopes: a permission set holds only its own namespace, so `repo:community.lexicon.preference.ai` goes in `AppScopes.ATHLETE_SEPARATE_SCOPES` beside `space.for-my.activity`, asked for alongside the athlete set; without permission sets, the default scope's `transition:generic` already covers it.

**5. The page.** `AiUseScreen` in `feature/settings`, a `SettingsPage` beside the list on wide windows: an `AppChoiceList` of three choices, an Advanced strip of four rows each with a two-way segmented control, and an `AppNotice` when a `self` record exists. Save is immediate per choice (like Segments & groups), through single flight. iOS `AiUseView`, a `Form` with `ChoiceList`, `NoticeCard` and `pageTitle`.

## Risks / Trade-offs

- [The community lexicon changes shape] → it's vendored at a pin; the weekly watch reports changes, and the bump goes through the mirror test.
- [Nine records per athlete feel heavy] → they're small and only written on a choice; the alternative, `self`, would change the athlete's whole account.
- [A `location` written with rounding error] → formatted from the integers exactly; the radius tolerance covers other apps' edits.
- [Athletes read "Don't allow" as enforcement] → the page and privacy text say it's a declaration other services may honour.

## Migration Plan

Ship the AppView (migration, indexer, scope accepted) before clients write preference records; clients write `location` on new and edited sites only, with no backfill (the importer adds it on its next publish of a region). Requesting the new scope asks athletes to sign in again only when they first open AI use (`rejectedChanges.retryNeedingSignIn` already handles it).

## Open Questions

None.
