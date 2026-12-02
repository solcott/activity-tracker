# Backlog

Planned work that isn't ready to start yet. Add new items at the bottom. Delete an item when it ships, because git history keeps the record.

## Suggest athletes from the user's Bluesky follows

Follows in this app (`app.activitytracker.graph.follow`) are separate from Bluesky follows (`app.bsky.graph.follow`). Both are records in the same repo on the user's PDS, but the AppView indexes only `Nsid.indexedCollections`, so a new user starts with an empty network. Suggest the athletes the user already follows on Bluesky who also use this app, and let them follow those athletes here with one tap.

- **Suggest, don't merge.** Following someone from a suggestion writes our own follow record through `ProfileRepository.follow`. Never write `app.bsky.*` records, and keep this app's follow graph separate from Bluesky's.
- **Source of Bluesky follows.** Prefer having the client list the user's own `app.bsky.graph.follow` records from their PDS with `com.atproto.repo.listRecords`, so the AppView never touches Bluesky data. The descriptor is hand-written in `core/lexicon/.../atproto/Repo.kt`, because client code can't use an atproto SDK.
- **AppView query.** For example `app.activitytracker.graph.getSuggestedFollows`, or a batch `actor.getProfiles`. It takes the candidate DIDs, caps how many it accepts, keeps the ones the AppView knows, and excludes accounts the viewer already follows here.
- **Open questions.** Where suggestions appear: the empty feed, the user's own profile, or a screen of their own. Whether to filter to "has posted an activity" or "has an `actor.profile`".
- **Privacy.** Bluesky follows are already public. Store nothing new beyond the follows the user chooses to create.

## Private activities: what's left

Each activity is Public, Followers, Mutuals or Only me (`add-activity-visibility`): a non-public one is a `feed.activity` in the athlete's tier space for it, the AppView syncs those spaces as a member and serves each activity only to the viewers its tier admits, and new activities start at the athlete's defaults (`actor.activityDefaults`, in their `self` space). What's left:

- **Narrowing can't recall copies.** A Public activity made non-public stays in whatever copied it from the firehose meanwhile. The edit screen warns; there's nothing more to do on our side.
- **Delete-then-write races.** A visibility change writes the new place before deleting the old, and the AppView shows the narrower copy while both exist. A notification lost on both sides is covered by the 15-minute reconcile; tune that (`SpaceSyncer`) once there's real traffic.

## Private profile details in Spaces: what's left

Non-public profile details live in each athlete's `app.activitytracker.space.athlete` tier spaces (`mutuals`, `self`), one `actor.privateDetails` record each, with the AppView as managing app. Spaces are an alpha (August 2026: no security audit, breaking changes weekly, the hosted sandbox will be wiped), so revisit the pinned image and `Space.kt` when they reach a stable release.

- **Real namespace first.** See "Spaces need a real lexicon namespace" below: outside the local stack, nothing can sign in with the `space:` scope until the NSID authority resolves.
- **Hard rule still applies.** Client code can't use an atproto SDK, so the Spaces XRPC calls stay hand-written in `core/atproto`.

## Show activities on real maps

The activity detail screen shows the route on a MapLibre map (`ActivityMap`) on Android, iOS and desktop. Web still draws the Canvas `RoutePreview`. What's left:

- **Web map (blocked upstream).** MapLibre Compose 0.19.0 has no wasmJs target, only Kotlin/JS. Adding one is [maplibre/maplibre-compose#209](https://github.com/maplibre/maplibre-compose/issues/209), labelled `blocked-upstream`: it needs Compose Multiplatform 1.13, which has the API for compositing a WebGL map into Compose UI. That works in CMP 1.13 prereleases (maplibre-compose PR #1081). Once a MapLibre Compose release ships wasmJs, and we're on CMP 1.13:
  - Move `libs.maplibre.compose` from `nonWebMain` to `commonMain` in `composeApp`.
  - Merge `ActivityMap.nonWeb.kt` into `commonMain` and delete the wasmJs actual.
  - Follow the release's web setup steps in `:webApp` (e.g. `installMapLibreCompose()` before `ComposeViewport`).
- **Renderer notes.** Every MapLibre Compose target is still alpha or beta, so MapLibre's API stays inside `ActivityMap`. Keep `RoutePreview` as the fallback. The track is a GeoJSON line layer, so it can later be coloured by speed, HR or elevation. The map's pan and zoom stay off inside the detail list; tapping it (or its expand button) opens `RouteMapScreen`, the full-screen map that pans and zooms (`feed/route-map-viewer`).
- **Android renderer: Vulkan.** Android uses `maplibre-compose-runtime-vulkan-android` (`android-maplibre-vulkan`). It was tested on:
  - the arm64 emulator (SwiftShader), in debug
  - a Pixel 9 Pro XL (Mali), in a minified release build

  On both, the detail map, the full-screen map and the feed cards' snapshotter images render, the page scrolls over the map cleanly, and back from the full-screen map shows no black frame. R8 needs no new keep rule. The emulator logs harmless `dequeueBuffer timed out` warnings under Vulkan only.

  It costs about 3 MB more per ABI than OpenGL (release APK 53.5 to 61.7 MB universal, about +11.5% for an arm64-only download), mostly the glslang shader compiler. No older Mali or Adreno phone has been tried. Go back to OpenGL (`maplibre-compose-runtime-opengl-android`) if a device-specific rendering bug shows up, or if APK size becomes a constraint.
- **Tiles.** Use OpenFreeMap (no key, no limits) by default and in dev. Use MapTiler Outdoor/Topo or Stadia Outdoors for a trail and contour style. Self-hosted Protomaps PMTiles on S3 or R2 behind a CDN is the cost-control option. Keep the style URL in config so providers can change without a release.
- **Avoid.** Google Maps SDK (no wasmJs or desktop target, Google tiles only, billed per load). Mapbox v2+ (proprietary licence, billed per active user). `tile.openstreetmap.org` (its usage policy forbids app traffic). MapKit (iOS only).
- **Feed vs detail.** Use the interactive map only on the activity detail screen. Feed cards show a static map image instead, drawn on the viewer's device by MapLibre's offscreen snapshotter from the route they were served, cached by its own Coil loader and dropped at sign-out (`RouteMapTile`, `feed/feed-route-map`). It falls back to the Canvas polyline while drawing, when it can't draw, and on web.
- **Android Vulkan renderer.** Android ships MapLibre's OpenGL runtime. The Vulkan one draws the same maps and the snapshotter would prefer it, but both runtimes package `libmaplibre-native-c.so` under the same name, so an APK can carry only one and can't choose per device; the Vulkan library is also about 2.5 MB larger per ABI. Switching is a one-line dependency change that needs its own device and emulator testing, or upstream support for one library with both backends.
- **Attribution.** Every OSM-based provider requires "© OpenStreetMap contributors" plus the provider's own credit to be visible. Keep MapLibre's attribution control on, and the credit over each feed map image.

## Keep more of what activity files hold

FIT, GPX, TCX, Shearwater dive XML, and UDDF and Subsurface logbook import (optionally gzipped) works on every client (`:core-activityfile`, `ImportActivityScreen`). Next:

- **Ride data.** Time in each gear and the longest jump's hang time and distance show on the import screen (`ImportedActivity.shifting`, `mtb`), but records don't carry them. Power, cadence, calories, shift counts, jumps, Grit and Flow publish on the activity, training load on its zones record, and laps in its streams.
- **Gear teeth.** FIT gear changes carry teeth from the device's gearing setup, which is often a default: an Edge 840 with SRAM AXS on a 10–52T Eagle bike reports a 39T ring and 10–26T cassette. The import screen shows gear numbers only. Showing teeth needs the athlete's own gearing, for example on a bike in a future gear list.
- **Left out of `store-dive-gas-switches`.** Device alerts, dive computer settings beyond water type, swim lengths, HRV, laps in TCX and GPX exports, and the extra dive data in Shearwater and Subsurface files (only their switch times are in scope). Planned, with what other activity types' files lose, in `keep-remaining-dive-data`, `keep-workout-structure` and `keep-sensor-data` (only their proposals are written so far).
- **Remove `recordingOf`.** Clients no longer write `feed.activity#recordingOf`, and `LegacyGroupMigration` turns each athlete's groups into combined activities at sign-in. Once no unmigrated groups remain, remove its handling from the AppView (`recording_of`, `recordingsOf()`, the `shownInFeeds()` rule), `RecordingsUi`, ungrouping, and the lexicon.
- **Bulk import.** Strava's account export is a zip of gzipped files plus `activities.csv` with titles. Reading the zip and importing many activities at once would reuse `ActivityFileReader`.
- **Re-read stored originals.** Imports keep their file (`feed.activitySource`, in `self`), so a newer parser could re-read an activity's original to fill in data an older import dropped, rather than asking the athlete to import it again.
- **Track blob MIME type.** The local PDS stores the GPX blob of a `feed.activityTrack` as `application/xml`, not the lexicon's `application/gpx+xml`. Check whether a stricter PDS rejects it.

## Before deploying anywhere shared (QA, staging, prod)

Checks that only matter once the AppView runs on a database other than the local Docker one.

- **Search needs `pg_trgm`.** The PostgreSQL-only migration `db/vendor/postgresql/V6__actor_search_trigram_indexes.sql` runs `CREATE EXTENSION IF NOT EXISTS pg_trgm`. Since PostgreSQL 13 it's a trusted extension, so a role that owns the database (or has `CREATE` on it) can create it. That's untested, though: the local `appview` role is a superuser. Check the role on each target, or have an admin create the extension first so the migration's `IF NOT EXISTS` skips it. If it fails, Flyway stops and the AppView doesn't start.
- **Check the search plan at realistic size.** Once `actors` has a realistic number of rows, run `EXPLAIN ANALYZE` on `actor.searchActors`. Trigram indexes serve queries of three or more characters. A one- or two-character query scans `actors`, and deep pages cost more because paging is by offset. If that's too slow, require three characters, or match only handle and name prefixes for shorter queries.
- **Spaces need a real lexicon namespace.** A PDS grants the `space:` OAuth scope only if it can resolve the space type's lexicon declaration. Locally, `PDS_LEXICON_AUTHORITY_DID` points the PDS at `lexicons.test`, which publishes it (`docker/scripts/publish-lexicons.sh`, run by `scripts/dev.sh`). Anywhere else, the NSID authority must resolve through DNS: a `_lexicon` TXT record on the reversed namespace domain pointing at the DID that publishes the `com.atproto.lexicon.schema` records. `Nsid.NAMESPACE` (`app.activitytracker`) is a placeholder, so pick a domain we control first, then rename the namespace across `Nsid`, `lexicons/` and `create-account.sh`.
- **The AppView database holds non-public data.** It syncs athletes' tier spaces and stores their Followers, Mutuals and Only-me activities and streams (and caches their stream data), and their likes and comments on non-public activities. Treat the database and its backups as private: encrypt them at rest, restrict who can read them, and say so in the privacy policy.
- **Pick the clubs' handle domain** (add-clubs-core, Open Questions). The group host's `HANDLE_DOMAIN` is the suffix every club on it takes (`<name>.clubs.example.com`); it's in each club's DID document, so changing it later means moving every club's handle. Choose it with the app's real domain (see the lexicon namespace above). Clubs can still move to a domain of their own later.
- **Certificates for clubs' addresses.** Each club is served at its own address under `HANDLE_DOMAIN`. Since group-host 0.9.0, `/tls/ask` answers 200 for a live club's address, so a proxy in front (Caddy's on-demand TLS) gets each certificate the first time it's asked for, with no wildcard certificate or DNS credentials; the host's `docs/deploying.md` has the Caddyfile. Otherwise get a wildcard certificate for the domain.
- **Club cover size cap.** `club.profile`'s `cover` takes 2 MB (the spec's avatar limit), and the clients send a 1600 px JPEG at quality 80, usually well under 1 MB (`CreateClubLimits`). Once real covers are up, check they look sharp on wide screens and that storage is reasonable, then tune the pixels or the lexicon's `maxSize`.
- **`APPVIEW_SIGNING_KEY` is a secret.** It's the AppView's identity for reading athletes' spaces. Keep it in the deployment's secret store, not `docker/.env`. Rotating it means publishing the new key in `did.json`; PDSes cache DID documents, so syncs fail (and back off) until they refresh.

## More training zone options

Each sport can override the default thresholds (`actor.defs#sportTraining`, `SportZonesScreen`). Run and swim have Friel pace zones; everything else uses heart rate and power. Next:

- **Custom zones.** Let athletes edit zone boundaries and names, as TrainingPeaks does. Store them as explicit boundary arrays (say `heartRateZones`, `powerZones`, `speedZones`) on `#training` and `#sportTraining`, plus a `custom` model token. `Zones.compute` would then read boundaries from the record instead of a `ZoneModel`.
- **Threshold from a test.** Work out threshold pace or power from a test: distance plus time or pace (a 30-minute run, a CSS 400/200 swim), or a 20-minute power test.
- **More pace models.** 80/20, USAT, PZI, CTS and MyProCoach, each from a sourced, published formula. Row pace per 500 m needs a model before `SportZones.kinds` offers it.
- **Zones for recorded activities.** Only imports snapshot the athlete's zones (`importDraft` → `ZoneSnapshots`, then a `feed.activityZones` record). An activity recorded in the app has none, so its charts show no time in zone. Snapshot the training when a recording is saved, as imports do.

## Videos on activities

Activities carry photos (`feed.activity#media`, an open union with `#image` only). Videos join it as a `#video` member, and the code is laid out for that: `ActivityMedia`/`ActivityMediaView` decode an unknown member as `Unknown` and write it back untouched, `MediaItem` (`:app-common-api`) gets a `Video` case whose `when`s then fail to compile wherever they need handling (`MediaRow`, the gallery, the details form), and the AppView's `/img/media/{did}/{cid}` redirect serves any blob an indexed activity lists.

- **Lexicon.** `#video`: a `video/mp4` blob of at most about 50 MB, `aspectRatio`, an optional `thumb` image blob for the feed, and `alt`. The view gets `#videoView` with the video's and the thumbnail's URLs.
- **Compression.** Phones re-encode to 720p H.264/AAC before upload: Media3 Transformer on Android, `AVAssetExportSession` on iOS. Desktop and web have no encoder, so they upload only a file already under the cap and refuse a larger one.
- **Playback.** `ComposeMediaPlayer` (`io.github.kdroidfilter:composemediaplayer`) covers Android, iOS, desktop and web. The feed row shows the poster frame with a play badge, and the gallery plays it.
- **Uploads.** A video is too big to hold as a `ByteArray` in memory or in the Room outbox. Upload from a file path, streamed, and let the outbox carry several file-backed blobs per write, so a video posts even after the app restarts.
- **PDS limit.** The reference PDS caps blobs with `PDS_BLOB_UPLOAD_LIMIT`; `docker/compose.yaml` sets it to 10 MB for imported originals; raise it further and expect other PDSes to refuse large videos with a clear error.

## Loose ends from `store-dive-gas-switches`

Choices made while implementing the change that its tasks didn't settle. Each one works as is; decide whether to keep it.

- **Logbook notes are dropped.** A single file's notes start the import screen's description, but in a logbook batch they're dropped rather than published, because the athlete never sees them before publishing. To keep them, show each dive's notes in the batch list or let the athlete edit them there.
- **Training load rides on `getActivityStreams`.** The AppView serves the zones record's training load as a new `trainingLoad` field on the `getActivityStreams` output (only to viewers the zones record admits), which the change's tasks didn't name. The lexicon has it; add it to the change's spec, or move it to its own query if zones get one.

## Automated content moderation

Reports, labels and takedown come first (`content-moderation`), with a self-hosted Ozone as the labeler. Then the AppView classifies content as it indexes it and emits labels through Ozone, so moderators see a queue instead of only what users report.

- **Images.** Classify each photo and avatar once per CID, because blobs are content-addressed. Map results to the labels clients already act on (`porn`, `nudity`, `graphic-media`, `!hide`).
- **Text.** Classify activity titles and descriptions, comments, profile bios and display names for spam, harassment and slurs.
- **Provider.** A hosted classifier (Hive, AWS Rekognition, Google SafeSearch) or an LLM moderation call. Compare cost per item, latency and how well each handles sport photos (swimwear, injuries).
- **Private content.** Non-public activities live in tier spaces only the AppView reads, so the AppView must send that content to the classifier itself. Pick a provider that doesn't keep or train on it.
- **Video.** Once `feed.activity#media` gains `#video` (see "Videos on activities"), classify sampled frames and the thumbnail.

## Tell a segment's riders when a rename proposal opens

Locals propose new names for segments and other riders vote on them (`segments/segment-names`). Without a nudge, only athletes who happen to open the segment screen will vote, so tell the segment's riders when a proposal opens there.

- **Blocked on notifications.** The app has no notifications of any kind yet. Build those first (in-app at least, push later), then add this as one of their events.
- **Who to tell.** Athletes who could vote: those with at least one effort on the segment, counting efforts of every visibility. Only the athlete themselves learns they were told, so this reveals nothing about their efforts to anyone else.
- **Respect blocks and mutes.** Don't tell an athlete about a proposal from someone they've blocked or muted, or who has blocked them.
