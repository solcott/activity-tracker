# Proposal

## Why

`lexicons/**.json` is the schema source of truth, but its Kotlin mirror in `core/lexicon` (about 10.7k lines, roughly 510 serializable types and 139 XRPC descriptors) is written by hand. Only a manual audit (`lexicon-auditor`) and a few narrow tests stand between a JSON edit and a mirror that disagrees with it. Every feature touches a lexicon, so drift here is a recurring class of bug: a field the client never sends, a required field decoded as optional, or a record the AppView can't decode. We do this before the planned `core-data` split, so the split moves models that are already settled.

## What Changes

- Lint the lexicon JSON in `check` with Bluesky's own lexicon linter, so a malformed or non-idiomatic lexicon fails before any Kotlin is involved.
- Add a structural drift check to `check`. For every def it compares the lexicon with its Kotlin type:
  - field names
  - required vs. optional
  - value kinds (integer, string format, ref, union, array, blob)
  - each record's `$type`
  - each query's or procedure's NSID, params, input and output

  It fails, naming the def and field, when they disagree. Every def needs a Kotlin counterpart or an explicit exclusion.
- Keep the mirror's deliberate departures from the JSON (an integer held as `Long`, a default the JSON lacks, a renamed property) in one reviewed overrides file. The check honours them, and fails on an override that no longer matches anything.
- Add an in-house generator that writes the Kotlin mirror from the JSON and the overrides file, in the house style:
  - `@Serializable` data classes, with `$type` on records
  - open `knownValues` as constants objects
  - open unions with an `Unknown` member that round-trips
  - `XrpcQuery`/`XrpcProcedure` descriptors
  - length-limit constants
  - signatures Swift export can carry
- Switch the vendored namespaces (`org.atgrp.*`, `community.lexicon.*`) to generated code as the pilot. The hand-written `app.activitytracker.*` mirror stays and is guarded by the drift check; moving it over namespace by namespace is follow-up work.

## Capabilities

### New Capabilities
- `dev/lexicon-mirror`: How the Kotlin mirror of the lexicons is kept true to the JSON: lint, the drift check, the overrides file, and generation of the mirror from the JSON.

### Modified Capabilities

## Impact

- **New JVM tool module.** It holds the lexicon parser, the drift comparison and the generator. It uses KotlinPoet (Apache-2.0), not an atproto SDK, so the generated code imports only our own types.
- **`core/lexicon`:**
  - an overrides file
  - a generated source directory for the pilot namespaces, replacing `atgrp/Atgrp.kt` and `community/Calendar.kt`
  - a JVM test that runs the drift check
- **Build:** a pinned `goat` binary added to the non-Kotlin lint tools (`gradle/lint-tools.properties`), wired into `lintNonKotlin` and so into `check`.
- **Docs:** the `lexicons.md` rule, the `lexicon-change` skill and the `lexicon-auditor` agent describe the check and the overrides file.
- **Unchanged:** no wire, database or API changes. Generated types keep the names, package and serialized form of the hand-written ones, so the AppView and the clients compile unchanged.
