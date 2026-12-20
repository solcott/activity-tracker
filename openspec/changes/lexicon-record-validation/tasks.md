# Tasks

## 1. The validator (design §1)

- [ ] 1.1 Add the schema model and `validate(def, value, path)` to `:core-lexicon-atproto` `commonMain` (`lexicon.validation`), covering required and nullable fields, types, every string format, byte and grapheme lengths (over `graphemeCount`), integer bounds, closed enums and consts, array lengths, blob `accept`/`maxSize`, refs, closed and open unions, and `$type`; return a `RecordViolation(collection, path, rule)` that never holds the value; verify with `RecordValidatorTest` cases for each rule, including what stays accepted (unknown fields, unknown `knownValues`, unknown open-union members), run by `:core-lexicon-atproto:jvmTest` and `iosSimulatorArm64Test`.
- [ ] 1.2 Vendor the atproto interop lexicon data vectors with a pin in `lexicons/upstream.json` (`updateUpstream`), and run every valid and invalid case through the validator; verify `:core-lexicon-atproto:jvmTest` passes and `checkUpstreamPins` is clean.

## 2. Schemas from the JSON (design §2, §3)

- [ ] 2.1 Add `Nsid.writtenCollections`, listing every collection the client and the segment importer write (from `NoDirectPdsWrites`' executors and allowed writes, the outbox operations and `RepoWriter`); verify by reviewing each listed write site against the list.
- [ ] 2.2 Teach the lexicon generator to write `LexiconSchemas.kt` into each lexicon module's `build/generated/lexicon` with the defs reachable from `writtenCollections ∪ indexedCollections`, and to fail on a listed collection without a lexicon; add `RecordSchemas` in `:core-lexicon` joining both modules; verify with a `:tools-lexicon` test (a listed collection without JSON fails, refs across modules resolve) and a `:core-lexicon:jvmTest` that every listed collection has a schema.
- [ ] 2.3 Add `RecordValidationTest` to `:app-fixtures`' JVM tests: for each `writtenCollections` entry, validate the records the app builds from the sample states, the least valid record from `Samples`, and the edge records at every limit (each one-past case must fail with its rule), and fail by name on an entry with no samples; verify `:app-fixtures:jvmTest` passes, fix any real violation it finds in the app's builders, and confirm that temporarily raising a form's text limit past its `maxGraphemes` makes it fail.

## 3. The client gate (design §4, §5)

- [ ] 3.1 Declare `RecordCheck` in `:core-atproto` and run it in `XrpcClient` on `PutRecord`, `CreateRecord` and each create and update in `ApplyWrites`, and in `SpaceClient.putRecord`, throwing `InvalidRecordException` (an `XrpcException`, 400, `LocalInvalidRecord`) before sending and refusing collections outside `writtenCollections`; bind the implementation over `RecordSchemas` in `:app-graph`; verify with `:core-atproto:jvmTest` `MockEngine` tests that an invalid record sends no request and a valid one is sent unchanged.
- [ ] 3.2 Move the `validate` defaults in `Repo.kt` to null and have the gate send null when every collection in a repo write is outside `app.activitytracker` and false otherwise, with the Spaces write keeping false; verify with `MockEngine` tests on the request bodies of an activity put, a for-my mirror `applyWrites`, a mixed batch and a space put.
- [ ] 3.3 Log each refusal with its collection, path and rule only; verify with a test that captures the log of a refused comment and finds no comment text in it.

## 4. The outbox and upload queue (design §7)

- [ ] 4.1 Have `OutboxProcessor` reject a write that throws `InvalidRecordException` (`rejectedAt`, `lastError = LocalInvalidRecord`, same-key holdback) without counting it as transient; verify with `:core-data-base:jvmTest` tests that the activity is rejected unsent, its details wait behind it, an unrelated like goes out, and a retry after the record is fixed sends it.
- [ ] 4.2 Show a `LocalInvalidRecord` rejection in the upload queue as "Couldn't publish this change" instead of "Refused by the server" (strings in `:ui-resources`, `generateIosResources`), in the Compose UI and the iOS app; verify with the upload queue presenter test, a UI test, a new sample in `:app-fixtures` with its screenshot reference, and an iOS snapshot.
- [ ] 4.3 Check that each immediate write (privacy zones, group prefs, club writes, profile setup, photos' records) fails with its existing refused-write error on an `InvalidRecordException`; verify with one repository test per error path that already handles an `XrpcException`.

## 5. The AppView (design §8)

- [ ] 5.1 Validate in `Indexer.commit` before `index(...)`: skip an invalid create, run the delete branch for an invalid update, and log the URI, path and rule; read `APPVIEW_INVALID_RECORDS` (`skip` default, `index`) in `AppViewConfig`; verify with `:server-appview:test` cases for another app's invalid like (not indexed, count unchanged), an indexed comment updated to an over-length one (gone), a repo reindex that skips one invalid activity and indexes the next, and `index` mode indexing it.
- [ ] 5.2 Add the `appview.records.invalid` counter tagged by collection and rule kind to `AppViewMetrics`; verify with a test that scrapes `/metrics` after an invalid record and finds the tagged count.
- [ ] 5.3 Update `privacy-model.md` and the `appview.md` rule's indexer notes to say records are validated before indexing; verify by reading them against design §8.

## 6. The segment importer (design §9)

- [ ] 6.1 Validate each segment in `RepoWriter` before writing and stop the publish run on an invalid one, naming the candidate; verify with a `:server-segment-importer:test` case using an over-length name.

## 7. Integration

- [ ] 7.1 On the local stack, post an activity, a comment, a gear item, a club event RSVP and a for-my mirror sync, and confirm each record and the `validate` value sent (the AppView log and PDS records); then force one invalid record through a debug hook and confirm it shows as couldn't-publish and never reaches the PDS; and run a repo reindex with `APPVIEW_INVALID_RECORDS=index` to read the counter for the local accounts' existing records, fixing any cause it shows.
- [ ] 7.2 Compare the wasm bundle's size before and after and note it in the commit; verify the growth is a few tens of KB.
- [ ] 7.3 Run `./gradlew check` and `scripts/ios-test.sh`; verify both pass.

## Workflow follow-up

- Before production uses `skip`, deploy the AppView with `APPVIEW_INVALID_RECORDS=index`, run a full reindex, read `appview.records.invalid`, and fix what it shows (design, Migration Plan).
- Archive the change with `openspec-archive-change`.
