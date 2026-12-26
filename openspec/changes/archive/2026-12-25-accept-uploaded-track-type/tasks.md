# Tasks

## 1. Show the failure in a test (design D3)

- [x] 1.1 Make `FakeAthletePds` and `:app-common-presenter-testing`'s fake PDS report a blob's type from its bytes and refuse a ref with another type; verify that publishing a GPS activity now fails with `LocalInvalidRecord` on the track, as in the real app, and note which other tests break.
- [x] 1.2 Compare the type the local PDS stores with `accept` for every blob the app writes (track, streams, original file, segment track, photos, avatars, club covers); verify each by an upload to the local PDS, and list the results in design.md. If another field doesn't match, stop and ask.

## 2. Accept the stored type (design D1)

- [x] 2.1 Add `application/xml` and `text/xml` to `activityTrack.track` in the lexicon and regenerate the models; verify with `lintLexicons`, both `LexiconMirrorTest`s and validator tests for the three accepted types and a refused `image/png`.
- [x] 2.2 Update the tests that 1.1 broke; verify that publishing a GPS activity writes its track, streams, zones, original file and devices, in `:core-data:jvmTest`.

## 3. Recover what is stuck (design D2)

- [x] 3.1 Expose a fingerprint of the record schemas from `RecordCheck`; verify with a test that it is the same across runs and changes when an `accept` list does.
- [x] 3.2 Send the app's own refusals again at session start when the fingerprint changed; verify with tests for each scenario in `specs/data/outbox`, and that recovered import writes still go after the athlete's own.
- [x] 3.3 Update `data-and-auth.md` with the retry rule and `lexicons.md` with the blob type rule; verify with `scripts/check-agent-sync.sh`.

## 4. Together

- [x] 4.1 On the local stack, publish a GPS activity from the web app and from Android; verify on the PDS that the track, streams, zones, original file and device records exist.
- [x] 4.2 In a browser holding writes refused by the old build, open the new one; verify that Uploads empties and the records appear, before anything is cleared from `scott.test`.
- [x] 4.3 Run `./gradlew check` and, for iOS, `scripts/ios-test.sh`; verify both pass.
