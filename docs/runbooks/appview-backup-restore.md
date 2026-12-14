# AppView database: backup and restore

The AppView (`server/appview`) keeps everything in one Postgres database, migrated by Flyway on start (`db/migration` plus `db/vendor/postgresql`, one version sequence). Production runs on Fly.io ([appview-production.md](appview-production.md)). Steps marked **(host)** say how on Fly; section 8 collects them and the few values the operators still fill in.

## 1. What the database holds

The database holds **private data**: non-public activities, their details, streams and privacy zones by tier, likes, comments and reposts from `interactions` spaces, blocks and mutes, zone-trimmed segment tracks and the efforts, visits and pairs derived from them, gear, club member lists, invites, leaderboard brackets and athletes' preference choices. Every backup is as sensitive as the live database.

Most of it is an index of users' PDSes and can be rebuilt, slowly: public records by Jetstream replay (only as far back as the Jetstream instance retains events) or by an operator's per-account repo reindex (admin site, Accounts), space records by `SpaceSyncer` backfills, and derived rows by the segment matcher. There is no bulk "reindex every account" action, so rebuilding from nothing means one reindex per account. Back everything up; the classes below say what a gap or a stale restore actually loses.

| Class | Tables | Why |
|---|---|---|
| **Must back up** (not in any PDS) | `admin_actions`, `moderation_access` | Audit logs of operator and moderator actions. |
| | `segment_pins` | Operators' status and name pins; kept even when the segment's record is deleted. |
| | `segment_name_proposals`, `trail_detail_suggestions` | Adopted proposals outlive their deleted records (`record_gone`), and current names and trail details derive from them. |
| | `subject_handoffs` | Removed segments and dive sites kept for the importer to republish; their records are gone. |
| | `segment_candidates`, `segment_datasets`, `import_quality` | The importer's staged candidates and each published segment's dataset (never deleted on restaging). Restaging needs the importer's own input files. |
| | `amenities` | OpenStreetMap amenities the importer staged per region (places/amenities): public reference data in no repo, so no reindex brings them back. Without them, rerun `stage-amenities <region>` for every imported region (section 6). |
| | `ingest_failures`, `repo_reindexes` | Which Jetstream events were skipped (to replay), and reindex history. |
| | `jetstream_cursor` | Where ingestion resumes. Without it the consumer starts at the live tail and the gap is lost. |
| | `space_sync` | The only list of the spaces the AppView syncs, with each space's notify token, revision and set hash. Losing a row leaves that space unsynced until its athlete's client announces it again or an operator resyncs the account. |
| | `actors.status` (column) | Takedown/suspension/deactivation, from Jetstream `#account` events; replayable only within Jetstream's retention. |
| | `segment_creations`, `dive_site_creations` | Daily creation limits; deleting a segment doesn't free its slot. Losing them only resets limits for a day. |
| **Rebuildable** from repos (Jetstream or reindex) | `actors`, `activities` (public), `activity_members`, `activity_media`, `posts`, `post_quote_chains`, `likes`, `comments`, `reposts` (public), `follows`, `follow_approvals`, `blocks` (repo origin), `segments`, `segment_cells`, `paths`, `path_cells`, `path_segments`, `path_section_segments`, `path_section_media`, `record_features`, `dive_sites`, `dive_site_cells`, `trail_reports`, `trail_report_tags`, `trail_report_blobs`, `gear_items` / `gear_mounts` / `activity_gear` (repo origin) | Public records, idempotent by AT-URI. |
| **Rebuildable** from spaces (`SpaceSyncer`) | `activities` (non-public), `activity_details`, `activity_streams`, `activity_zones`, `record_shadows`, `comments`, `comment_hides`, `likes`, `reposts`, `blocks`, `mutes`, `segment_name_votes`, `trail_detail_votes`, `segment_tracks`, `segment_track_cells`, `segment_prefs`, `group_prefs`, `leaderboard_brackets`, `activity_invites`, `club_prefs`, `club_prefs_hidden`, `club_prefs_stats_hidden`, gear tables (space origin) | Re-listed by a backfill, provided the space has a `space_sync` row. |
| **Rebuildable** from group hosts | `clubs`, `club_sports`, `club_members`, `club_roles`, `club_rules` | Club discovery and club space syncs. |
| **Rebuildable** derived | `segment_efforts`, `segment_candidate_riders`, `dive_site_visits`, `activity_group_pairs`, `activity_invite_pairs`, `segment_line_fits`, `dataset_quality`, `path_terrain`, `athlete_day_totals`, `athlete_month_totals`, `athlete_stat_totals_built`, segment statuses and elevations | Recomputed by matcher jobs and indexing. `activity_invite_pairs` is only approximately rebuildable (pairs the first copy whose invite was live when indexed). |
| **Rebuildable** external | `labels`, `label_cursors`, `official_status_datasets`, `official_feature_status` | Labeler streams and land-manager polls; an official status's `since` restarts. |
| **Disposable** | `admin_sessions` | Truncate after every restore: operators sign in again. |
| | `segment_match_jobs`, `line_fit_refits`, `segment_job_failures` | Queues and their dead letters; re-fill by bulk requeue (admin site, Queues). |
| | `activity_stream_data`, `activity_stream_fetch_failures`, `bsky_block_backfill_failures` | Caches and retry state. |

`flyway_schema_history` must come with the data: it is how the AppView knows which migrations the restored schema has.

The local stack's `appview-db` container also holds Ozone's `ozone` database. Ozone (the labeler) is a separate service with its own backup needs, out of scope here.

## 2. Backup policy

- **Point-in-time recovery (PITR).** Continuous WAL archiving with base backups, so the database can be restored to any moment in the retention window. Target RPO: 5 minutes or less. **(host)**: Fly Managed Postgres's own backups and point-in-time restore. Fly doesn't document their schedule or retention; record what the dashboard shows in section 8 when the cluster is made.
- **Daily logical dump.** `pg_dump -Fc` of the AppView database, encrypted before it leaves the database host (`age` to a recipient public key; see `scripts/appview-restore-drill.sh` for the exact pipeline), shipped to storage in a different account or provider from the database, with object lock / write-once retention so a compromised AppView host can't delete it. It survives a provider-level loss that PITR doesn't.
- **Retention.** PITR: 7 days. Daily dumps: 14 days, plus the first of each month for 3 months. Not longer: backups keep private data that users have since deleted (an Only me activity, a block) or that left with an account, so they age out rather than accumulate. A restore must never be used to recover data a user deleted.
- **Encryption.** At rest everywhere (provider encryption for PITR storage, `age` for dumps) and in transit (TLS to the database and to backup storage). Prefer `age` (authenticated encryption) for dumps; the drill's `openssl enc -aes-256-cbc -pbkdf2` fallback is for machines without `age` and has no integrity check.
- **Key custody.** The `age` identity (private key) that decrypts dumps is held offline by the operators only (two named people, **(host)**: named in section 8), in the team's password manager or a hardware token, never on the AppView host, in CI, in the image or in the repo. The AppView host holds only the recipient (public key). Access to PITR restore is limited to the same people. Revoke and re-key when one of them leaves; old dumps stay readable by the old identity until they age out, so keep it until then and destroy it after.

## 3. The signing key (`APPVIEW_SIGNING_KEY`)

A P-256 private scalar, 64 hex chars (`auth/AppViewSigningKey.kt`). The AppView publishes its public key in its `did:web` document (`/.well-known/did.json`, `#atproto`, served by the AppView itself from the configured key) and signs the Spaces delegation tokens it issues as its own DID to join and sync athletes' spaces. Without it the AppView starts, logs that space syncing is disabled, and serves only public data.

- **Where it lives.** A secrets manager, injected as an environment variable at start **(host)**: a Fly secret on the AppView's app, generated by `scripts/fly-setup.sh` straight into Fly and never printed (`flyctl secrets list` shows only its digest). Never in the image, the repo or a backup. `.dockerignore` keeps `docker/.env*` (where the local key lives) and `local.properties` out of the image's build context. It is not in the database, so a database backup doesn't need it and doesn't leak it.
- **What it protects.** The AppView's own DID may read every tier, the `self` space and the `interactions` space of every athlete (`api/SpaceAccess.kt`), so **a leaked key exposes all private data held in spaces**. Treat a leak as an incident: rotate at once.
- **Losing it.** Nothing is encrypted with it, so no data is lost. Generate a new one and rotate (below); syncing resumes.
- **Rotating.**
  1. Generate a new key (the `openssl ecparam -name prime256v1` pipeline in `scripts/dev.sh`, `ensure_signing_key`) and store it in the secrets manager.
  2. Restart the AppView with it. `did.json` publishes only the new key from that moment; there is no overlap window with two keys.
  3. Space syncs whose PDS still has the old DID document cached fail their authorization and back off (up to 1 hour). PDSes re-resolve the document after their cache expires, and the next retry is accepted. Registrations for update notices last 10 minutes, so notices lapse until each space's next successful sync renews them; every space is also reconciled every 5 minutes once syncing works. A space unsynced for more than an hour is backfilled in full, so nothing is missed.
  4. Watch the admin Health page's space sync errors until they clear. Credentials are held in memory only, so the restart already dropped any issued under the old key.

## 4. Outage impact and restore-time targets

The AppView is the managing app of every athlete space: athletes' PDSes call its `com.atproto.managedspace.checkAccess` to decide who may read a space. While the AppView (or its database) is down:

- every read of a non-public space by anyone but its athlete fails on the athlete's PDS with `UpstreamFailure`, in any client, not just ours;
- the athlete's own writes to their spaces still succeed (the PDS admits the authority without asking), but their `notifySpace` announcements fail (clients retry next session);
- all `app.activitytracker.*` queries are down: feeds, profiles, segments, leaderboards, clubs;
- the AppView's `did:web` document is unreachable too (it's served by the AppView), so PDSes can't resolve the managing app at all until it is back.

With the API replicated (`APPVIEW_ROLES=api` on two or more processes, one `worker`; dev/appview-roles), one API process restarting changes none of this, and a worker outage alone stops only indexing and the admin site: `checkAccess` and queries keep answering from the database, which grows stale until the worker is back. A database outage still takes everything down.

Targets: **RTO 1 hour, RPO 5 minutes** (decide finally with the host). Keep RTO plus RPO well under the production Jetstream instance's event retention **(host)**: Bluesky's public v2 at US-East keeps a 36-hour cursor lookback, so the restored cursor's replay covers the whole gap; past that, public records written in the gap need per-account reindexes.

## 5. Restore procedure

1. **Declare and freeze.** Note the incident start. Stop every AppView process, the API ones and the worker (scale to zero), so nothing writes to the damaged database. **(host)**: `flyctl scale count 0 --app <app> --yes`, which also closes ingress (no machine serves it).
2. **Pick the restore point.** Latest consistent moment before the damage (PITR), or the newest daily dump if PITR is unavailable. Prefer the newest: an older point restores follows, blocks and approvals that were since removed (see step 9).
3. **Restore into a new database or instance**, never over the damaged one, which stays for forensics until the incident closes. **(host)**: a point-in-time restore of Managed Postgres creates a new cluster (dashboard, or `flyctl mpg` per Fly's current docs); for a dump, a new cluster (`flyctl mpg create`) with `pg_trgm` enabled (`flyctl mpg databases extensions enable pg_trgm --cluster <id> --database <db>`), restored over `flyctl mpg proxy <id>`. For a dump: `age -d -i <identity> appview-<date>.dump.age | pg_restore --no-owner --no-privileges --exit-on-error -d <new db>`. The restore role must be able to create the `pg_trgm` extension (a trusted extension since Postgres 13), or create it first.
4. **Check the schema.** `SELECT version FROM flyway_schema_history WHERE success ORDER BY installed_rank DESC LIMIT 1`. Deploy an AppView build at least that new: an older build fails Flyway validation on start. A newer build migrates forward on start.
5. **Clear sessions.** `TRUNCATE admin_sessions;`
6. **Point the AppView at it** (`DATABASE_URL` and credentials from the secrets manager **(host)**: `flyctl secrets set DATABASE_URL=jdbc:postgresql://direct.<cluster>.flympg.net:5432/<db>?sslmode=require DATABASE_USER=… DATABASE_PASSWORD=… --app <app> --stage`), with the same `APPVIEW_SIGNING_KEY` and the same `APPVIEW_DID` and `APPVIEW_PUBLIC_URL`.
7. **Start the worker alone with public ingress closed** if the host allows it **(host)**: on Fly, release the app's public IPs (`flyctl ips list`, `flyctl ips release`) and scale to one machine with both roles (`flyctl scale count 1 --app <app> --yes`; back to two with `flyctl scale count 2 --app <app> --region iad` once open); allocate them again (`flyctl ips allocate-v6`, `flyctl ips allocate-v4 --shared`) to open ingress (`APPVIEW_ROLES=worker`, or one process with both roles). Jetstream ingestion is outbound only, so it catches up public follows, repo blocks, follow approvals and account statuses before anyone is served. Watch the admin Health page's Jetstream catch-up lag; then start the API processes and open ingress once it's near zero. Space syncing needs ingress (PDSes call `checkAccess` for the AppView's own authorizations), so it starts only then.
8. **Confirm health.** `GET /xrpc/_ready` answers 200; `GET /.well-known/did.json` shows the expected `#atproto` key; Health (on the worker: `/admin` is routed there) shows workers running.
9. **Catch up** (next section), then close the incident and record the restore point and the gap in the audit notes.

## 6. Post-restore catch-up

Verified against `index/JetstreamConsumer.kt`, `sync/SpaceSyncer.kt` and `admin/`:

- **Jetstream** resumes from the restored `jetstream_cursor` minus 5 seconds (`REWIND_US`), whatever its age. Indexing is idempotent by AT-URI, so replay is safe. Jetstream replays only events it still retains; check that the restored cursor (Health page) is inside that window, else reindex the accounts active in the gap. `JETSTREAM_REWIND_MAX` (default 24 hours) bounds only an operator's manual rewind from the Health page, which may move the cursor back but never forward; it doesn't limit the startup resume.
- **Spaces.** A space whose `synced_at` is more than an hour old is backfilled in full on its next sync (every record listed, deletions dropped, set hash rebuilt), so any restore older than an hour backfills every known space. Every restored row is due at once (its `next_attempt_at` is in the past) and the syncer drains them a batch at a time. Spaces first announced after the restore point have no row: they come back when the athlete's client next writes to that tier (announced once per session), or when an operator runs **Resync spaces** for the account (admin site, Accounts), which also announces the standard tier and interactions spaces. There is no bulk resync; for a long gap, resync the accounts active in it.
- **Segment work.** Replayed and resynced records enqueue their own matcher jobs. For anything left behind (efforts, pairs, line fits), use the bulk requeue on the admin site's Queues page.
- **Amenities.** If the restore lacks the `amenities` table or its rows (a restore from before it, or a partial one), rerun the segment importer's `stage-amenities <region>` for each imported region from its `<region>-amenities.ndjson` (rerunning `extract-amenities` first if the file is gone); each run replaces its region's amenities. Until then place pages show no amenities card.
- **Skipped events.** Check the Health page's Skipped events after the replay; replay what's needed with a rewind or a reindex.
- **Privacy window.** Until Jetstream and the space backfills catch up, the AppView decides access from restored state: a follow removed, a block made, or a non-public activity deleted after the restore point may still be honoured or served. Step 7 closes most of this for repo data; interactions-space blocks and mutes and space deletions need the space backfills. Keep the restore point as recent as possible.

## 7. Restore drill

`scripts/appview-restore-drill.sh` runs the backup pipeline end to end against the local Docker stack: an encrypted `pg_dump -Fc` of the `appview` database (`age` if installed, else `openssl enc -aes-256-cbc -pbkdf2` under `APPVIEW_BACKUP_PASSPHRASE`, or a throwaway key or passphrase when none is given), a restore into a scratch database in the same container, checks that Flyway's latest applied migration, the installed extensions and every table's row count match the source, and then drops the scratch database. It is idempotent and leaves no dump behind.

Run it after changing the backup pipeline, after a Postgres major upgrade, and quarterly. Against production, run the same steps quarterly **(host)**: in a throwaway Fly cluster, with the latest dump fetched from the backup bucket: restore the latest PITR point and the latest dump into a throwaway instance in the backup environment, run the same checks, time it against the RTO, and destroy the instance.

## 8. On Fly.io

How each host-specific item is answered (dev/production-deploy). The blanks are filled in by the operators when production is set up.

- **Postgres:** Fly Managed Postgres, Postgres 17, `iad`, Developer plan to start and Basic before launch ([appview-production.md](appview-production.md), section 3). Its backups and point-in-time restore: retention ____, PITR window ____ (from the dashboard; Fly doesn't document them).
- **Daily dump:** the scheduled machine in the `<app>-backup` Fly app (`docker/appview-backup.Dockerfile`, `docker/scripts/appview-backup.sh`), encrypting with `age` inside Fly's network and streaming to `<provider>` bucket ____ with object lock (14 days on `daily/`, 92 on `monthly/`); a missed day alerts through the dead-man's-switch check at ____.
- **Key custodians:** ____ and ____, holding the `age` identity offline; the same two may start a point-in-time restore.
- **Secrets:** Fly secrets on `<app>` (the signing key and database credentials) and `<app>-backup` (database and storage credentials), set by `scripts/fly-setup.sh`; the deploy token in the repository's `production` environment.
- **Stopping, ingress, repointing:** section 5, steps 1, 6 and 7 above.
- **Jetstream:** Bluesky's public v2 at US-East, 36-hour lookback; RTO 1 hour plus RPO 5 minutes fits well inside it.
- **Final RTO and RPO:** ____; quarterly production drill owner ____.
- **`did.json` during an outage:** served only by the AppView for now; serving it from somewhere that outlives an outage stays open.
