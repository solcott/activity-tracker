# Proposal

## Why

The atproto product guidelines ask apps reading others' data to ignore fields they don't recognise, and the lexicon style guide's evolution rules add new fields as optional so that older readers keep working. We read correctly: `AtJson` ignores unknown keys. But we write back badly. Editing a record reads it from the PDS, decodes it into its model, changes it and puts it again (`ownActivityRecord`, `ActivityRepository.kt:612-617`). Only five record types keep fields their model doesn't declare (`keepUnknownFields` in the overrides: `goal.goal` and its `mark`, the calendar event and RSVP, and `label.record`). Every other record silently drops them on the next edit. So a field written by a newer version of our own app, on another device or after an update, disappears when an older install edits the record. A field another app adds to one of our records (allowed, since our lexicons are a public API) disappears too. The athlete loses data without being told.

## What Changes

- **Every record we rewrite keeps what it doesn't know.** Each record type the client reads back and writes again (activities and their details, profile, gear, goals, settings records, club records, follows' approvals and the rest of `Nsid.writtenCollections` that is ever edited rather than only created and deleted) is marked `keepUnknownFields` in `core/lexicon/lexicon-overrides.json`, or keeps them by hand where it's hand-written. Unknown fields round-trip unchanged through decode, `copy` and encode.
- **Nested objects too, where an edit rewrites them.** An object def inside a record that an edit rebuilds from the stored one (an activity's laps or a goal's mark) keeps its unknown fields as well. Defs that edits always build from scratch don't need it, and design lists which are which.
- **The outbox keeps them.** A queued put built from a stored record (`queuedActivityRecord`) carries the unknown fields through Room and the retry path, not only the PDS read.
- **A mirror check keeps it true.** `LexiconMirrorTest` (or a sibling check in `:tools-lexicon`) fails when a record in `Nsid.writtenCollections` that some repository reads back and rewrites isn't marked to keep unknown fields, unless the override declares why not.
- **The AppView is unaffected.** It never writes records; its views read only the fields they know.

Out of scope: showing other apps' fields in our UI; the read side (already tolerant); upstream records, which already keep app fields as unknown fields (dev/lexicon-mirror).

## Design round

None. No screen changes.

## Capabilities

### New Capabilities
None.

### Modified Capabilities
- `dev/lexicon-mirror`: records the client rewrites keep unknown fields, and the check that enforces it.
- `data/outbox`: a queued rewrite keeps the stored record's unknown fields.

## Impact

- **Lexicon mirror:** `core/lexicon/lexicon-overrides.json` gains `keepUnknownFields` on the rewritten records; hand-written records get the `KeepUnknownFieldsSerializer` (`LexiconSerializers.kt:46-63`); regenerated namespaces.
- **Client:** the read-modify-write paths in `:core-data-activity`, `:core-data-profile`, `:core-data-gear`, `:core-data-goals`, `:core-data-clubs` and the settings records, with round-trip tests that add an unknown field, edit and check it's still there.
- **Swift export:** generated types gain an unknown-fields property; check the stub (`ios.md`).
- **App behaviour:** none visible; no data lost on edit.
