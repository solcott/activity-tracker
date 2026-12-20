# Design

See proposal.md for why.

## Context

`AtJson` ignores unknown keys, so reading is tolerant. Writing back is not. A generated type keeps undeclared fields only when its def's override sets `keepUnknownFields` (`DefOverride`, `tools/lexicon/.../Overrides.kt`): the generator then adds a `@Transient unknownFields: JsonObject` property and a `KeepUnknownFieldsSerializer` (`LexiconSerializers.kt:46-63`) that decodes undeclared keys into it and writes them back beside the known ones, which win a clash. `MirrorCheck.checkKeepsUnknown` checks that an overridden type really has the property.

Today five defs set it: `goal.goal`, `goal.goal#mark`, the calendar event and RSVP, and `label.record`. Every other record is decoded, changed with `copy` and re-encoded on edit, so the undeclared keys are lost. Activity edits are the clearest case (`ownActivityRecord`, `ActivityRepository.kt:612-617`, then `queuedActivityRecord` for the outbox). The client decodes 27 record types from stored JSON (activities and their details, track, streams, source and devices; profile, private details, share prefs, route trim; goals; gear items and collections; segment tracks and stars; invites and declines; posts, comments, likes, reposts; organization; club pins and event details).

Every `app.activitytracker` namespace is generated (`generated` in `core/lexicon/lexicon-overrides.json`), so the generator is the one place to change.

## Goals / Non-Goals

**Goals:**
- Every record of ours, and every object it holds, round-trips fields it doesn't know.
- A new record lexicon gets this without anyone remembering to.
- Every client write path that changes an existing record starts from the stored record, so there are unknown fields to keep.

**Non-Goals:**
- Showing or editing other apps' fields.
- Views, query outputs and procedure inputs: the AppView builds them and clients never write them back.
- Upstream namespaces: their overrides stay per def, as today.

## Decisions

**A namespace-wide default, not 100 per-def flags.** `Overrides` gains `keepUnknownFields: List<String>`, namespace prefixes like `generated`. In `core/lexicon/lexicon-overrides.json` it lists `app.activitytracker`. For a def in a listed namespace, `keepUnknownFields` defaults to true for every `record` def and every `object` def a record reaches through its fields (refs, arrays, unions with local members), computed once per generation. `DefOverride.keepUnknownFields` becomes `Boolean?`: an explicit `false` opts a type out and needs a `reason` (`needsReason`), and `true` still works for upstream defs. The existing per-def `true` entries on `goal.goal` and `#mark` become redundant and are removed.
*Alternative considered:* a flag on each def. Rejected: about 80 records and more objects, and a new lexicon would drop fields until someone noticed.

**Reachable objects only.** Views like `feed.defs#activityView` aren't written, so they don't get the property. That keeps their Swift surface unchanged. An object def used both by a record and by a view (a shared `defs` object) gets it, which is harmless for the view.

**The check lives in the mirror.** `MirrorCheck` already compares every generated type with its lexicon. It gains a pass over `Nsid.writtenCollections`: for each collection in a namespace the overrides list, the record's class must have `unknownFields`, or its override must say `false` with a reason. A failure names the type. This runs in `LexiconMirrorTest`, so `check` enforces it (dev/lexicon-mirror).

**Write paths start from the stored record.** Each repository that edits an existing record is audited. A path that rebuilds a record from form fields or a view (rather than `copy` on the decoded stored record) is changed to start from the stored or queued record. Paths that already patch stored JSON by field (profile saves, settings records, data/outbox's "A queued change applies to the record as it is when sent") already keep unknown keys. Each gets a test that writes a record with an unknown top-level field and an unknown nested field, runs the edit, and checks the sent JSON still has both.

**A rebuilt record takes the stored record's unknown fields.** Where a path builds a record whole (from a form, a draft or settings) and rewriting it from the stored one would spread through the feature layer, the write carries the stored record's unknown keys onto the built one with `AtJson.keepingUnknown` (`core/lexicon-atproto`): a stored key the built record neither knows nor sets is added, and the same is done inside nested objects present on both sides, never inside list items, which have no identity to match. `writeSelfRecord` does this for every one-record setting it writes (privacy zones, grouping, gear auto-assign). When the stored record can't be read, the save still goes out, losing only those fields.

**Each tier keeps its own fields.** An activity is stored once per visibility tier. A rewrite takes unknown fields only from the record at the same place, never from another tier's copy, so a field written to Only me never reaches Public. A details category that moves to a tier where it had no record starts with none: nothing says which category an unknown field belongs to, so copying it could widen it.

**Exempt by design.** Two kinds of record are restated whole and keep no unknown fields from the record they replace:
- *Derived data records* (`feed.activityStreams`, `feed.activityTrack`, `feed.activityZones`, the segment track) are recalculated from the activity on a combine, trim or recompute. A field another app added describes the calculation being replaced, and the writes are queued before the stored copy is read, at one read per tier per save. Moving zones copies the record as it is, so a move keeps them.
- *Choices restated on each change* (votes, stars, blocks, mutes, vouches, follow approvals and declines, invites, comment hides): a change is a new choice with a new time, and most are created and deleted rather than edited.

**The outbox needs no new storage.** A queued put stores the encoded record (`recordJson`). Encoding now includes `unknownFields`, and decoding a queued record restores them, so retries and rewrites from the queue keep them with no schema change.

## Risks / Trade-offs

- **Swift export surface:** every record and reachable object gains a `JsonObject` property. `goal.goal` already exports one, so Swift export carries the type. The stub check (`checkSwiftExportStubs`) confirms it, and SwiftUI views that build records (if any) pass the default.
- **Equality:** `unknownFields` is part of data-class equality. Code comparing a decoded record with a freshly built one (to skip a no-op write) could now see a difference where there was none. The audit looks for such comparisons and compares the known fields where it must.
- **Size:** a record carrying another app's large fields keeps them on every rewrite. That's what the guideline asks, and the PDS's record size limit applies either way.
- **The AppView decodes the same types:** its indexers read known fields only, and keeping unknown ones costs a map per record. Measured on the indexer benchmark if one exists, otherwise accepted.

## Migration Plan

No data migration: records already on PDSes are untouched until their next edit, which then keeps whatever they hold. Rollback is reverting the generator default.

## Open Questions

None.
