# Proposal

## Why

Every record the outbox writes goes out with `validate: false` (`Repo.kt`'s `putRecord`, `createRecord` and `applyWrites` default it to `false`, "Our lexicons are unknown to most PDSes"). So nothing checks a record against its lexicon before it lands in a public repo: a field over its `maxGraphemes`, an unknown `knownValues` member we invented, a missing required field or a wrong `$type` is written as is, and every other app that reads it has to cope. The guidelines expect records to match their published schema. The PDS can't validate ours until our lexicons are published under a real namespace (BACKLOG), but the client can: the drift check already proves the Kotlin types match the JSON, and the JSON is in the repo.

## What Changes

- **A record validator built from the lexicon JSON.** A validator checks a record against its lexicon: required fields, types and formats (`did`, `at-uri`, `datetime`, `tid`…), string length and graphemes, integer ranges, array lengths, `const`, closed `enum`s, blob `accept` and `maxSize`, and nested refs and unions (open unions accept unknown members). It covers every collection in `Nsid.writtenCollections`, ours and the community ones we write.
- **Tests write every record kind through it.** A test builds each record kind from `:app-fixtures`' samples and from fuzzed edge cases (longest text, most items, every enum value) and validates the encoded JSON, so a model or UI change that can produce an invalid record fails the build.
- **The outbox validates in debug builds.** Before a `putRecord`, debug builds validate the record and fail loudly (log and a visible error) on a violation; release builds log and send, so an athlete never loses a write to a validator bug.
- **`validate` follows the namespace.** For collections whose lexicons a PDS can resolve (community lexicons now; ours once published), the outbox stops sending `validate: false` and lets the PDS validate (`validate` omitted, the "validate if known" default). Our own collections keep `false` until the namespace change, which flips them.
- **The AppView rejects what doesn't validate.** The indexer validates incoming records with the same validator before indexing, and skips (and counts) ones that fail, instead of each index doing its own partial checks.

Out of scope: publishing our lexicons and choosing the namespace (BACKLOG); changing any lexicon.

## Design round

None. No screen changes beyond a debug-only error.

## Capabilities

### New Capabilities
- `data/record-validation`: what is validated, when (tests, debug outbox, AppView indexer), what a failure does in each place, and when the PDS is asked to validate.

### Modified Capabilities
- `data/outbox`: debug validation before writing, and the `validate` flag per collection.
- `dev/lexicon-mirror`: the validator is generated from (or reads) the same lexicon JSON, and every written collection has validation tests.

## Impact

- **Code:** a validator in `:core-lexicon-atproto` (from `track-upstream-lexicons`) or `:tools-lexicon`, shared by client and AppView; the outbox in `:core-data-base`; the AppView indexer.
- **Library first:** look for a maintained KMP or JVM lexicon validator before writing one (CLAUDE.md "Prefer libraries"); none known with wasmJs today.
- **Tests:** a new validation suite over `:app-fixtures`; AppView indexer tests for rejected records.
- **App behaviour:** none for valid records; debug builds surface invalid ones.
