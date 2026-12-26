# Design

## Context

See proposal.md for why. What shapes the approach:

- The PDS sniffs each upload (`file-type`) and falls back to the sent `Content-Type` only when it recognizes nothing. GPX starts with `<?xml`, so it is stored as `application/xml`. On the local PDS every track blob of both accounts checked is `application/xml`.
- On a write, the PDS requires the record's blob ref to carry the type it stored (`InvalidMimeType` otherwise).
- The queue uploads the blob, puts the returned ref in the record, then `RecordCheck.gate` checks it against the lexicon. The failure is kept as `LocalInvalidRecord`, and every later write with the same hold key waits.
- `RejectedChanges.retryNeedingSignIn` already sends one class of refused writes again at session start, by error prefix.
- The other blob fields the app writes were compared with what the PDS stores: gzip originals are recognized as `application/gzip`, and JSON streams keep the sent `application/json`. `space.for-my` already accepts both XML types.
- `FakeAthletePds` returns the `Content-Type` it was sent, so no test saw the difference.

## Goals / Non-Goals

**Goals:**
- Tracks publish against a PDS that sniffs, and against one that doesn't.
- Writes already stuck on a device recover by themselves.

**Non-Goals:**
- Loosening the check for other fields, or skipping it for blobs.
- Retrying writes the PDS itself refused.

## Decisions

### D1. The lexicon accepts the XML types

`activityTrack.track.accept` becomes `application/gpx+xml`, `application/xml`, `text/xml`. The lexicon is ours and unpublished, and accepting more breaks no record. `text/xml` covers a PDS that reports the older name.

*Alternative: put `application/gpx+xml` back in the ref before the check.* The PDS refuses a ref whose type differs from the stored one.

*Alternative: leave `accept` out of the app's check.* It would hide real mistakes, such as a photo in a format the lexicon doesn't allow.

### D2. Refused writes are tried again once per set of record rules

`RecordCheck` exposes a fingerprint of the schemas it checks against. At session start, `RejectedChanges` compares it with the one saved for the account in `key_value`. When they differ, it clears `rejectedAt` on the writes whose error starts with `LocalInvalidRecord`, saves the new fingerprint, and then the pacer starts and sends them. No fingerprint saved counts as different, so this change's own release recovers what is stuck.

Bulk writes keep their flag, so a recovered import still goes after the athlete's own writes and within the PDS's limits.

*Alternative: retry at every session start, as for sign-in.* Checking a blob record means uploading the blob first, so a record that is truly invalid would upload its file again each time.

*Alternative: retry per app version.* Development builds share a version, and most versions don't change the rules.

### D3. The fake PDS sniffs

Both fake PDSs report `application/xml` for bytes starting with `<?xml`, `application/gzip` for gzip and the image types by signature, and otherwise the sent type. They refuse a ref whose type differs from the stored one.

### Stored types, checked (task 1.2)

One small file of each type uploaded to the local PDS on Dec 25, 2026, beside the blobs its accounts already held:

| Sent as | Stored as | Used by |
|---|---|---|
| `application/gpx+xml` | `application/xml` | track |
| `application/json` | `application/json` | streams, segment track |
| `application/gzip` | `application/gzip` | original file |
| `image/jpeg`, `image/png`, `image/webp` | the same | photos, avatars, club covers |

Only the track's `accept` left out its stored type.

## Risks / Trade-offs

- **[A large recovered queue]** → It is bulk, paced by rate limits, and shows in Uploads as any import does.
- **[Another type is reported by another PDS]** → The same failure would show in Uploads as "Couldn't publish this change", and D2 recovers it once the lexicon accepts the type.
- **[The fingerprint differs between platforms or builds for the same schemas]** → It is computed from the schemas' content in a fixed order. At worst refused writes are tried once more than needed.
- **[Fixing the fakes breaks tests that name the old type]** → Expected. Each is updated to the stored type.

## Migration Plan

Client only. The stuck writes live in the browser or on the device that did the import, so that same browser must open the new build, and its site data must not be cleared before. Reverting leaves published records valid.
