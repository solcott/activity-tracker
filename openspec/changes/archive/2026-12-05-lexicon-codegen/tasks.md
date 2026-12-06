# Tasks

## 1. Lint the lexicon JSON

- [x] 1.1 Pin `goat` in `gradle/lint-tools.properties` (release URL and SHA-256 for each OS and arch the other tools cover, checked against the GitHub release) and verify `LintTools` fetches and runs `goat --version`
- [x] 1.2 Add `lintLexicons` to `LintConventionPlugin` (`goat lex lint --lexicons-dir lexicons`, error-level findings fail, inputs `lexicons/**.json`), wire it into `lintNonKotlin`, and add a TestKit test with a broken lexicon that fails naming the file; verify with `./gradlew -p build-logic :convention:test`
- [x] 1.3 Run `./gradlew lintLexicons` on the repo and fix any real findings in our own lexicons (vendored ones get an ignore rule with the reason); verify it passes

## 2. Lexicon model and drift check

- [x] 2.1 Create `tools/lexicon` (`:tools-lexicon`, `activitytracker.kotlin.jvm`, registered in `settings.gradle.kts`) with the lexicon model (kotlinx.serialization) and a ref resolver; verify a unit test parses every file in `lexicons/` and resolves every `ref`
- [x] 2.2 Add the overrides model (`exclude`, `kotlin`, `long`, `default`, `property`, `keepUnknownFields`, `serializer`, `generated`, each with a `reason`) and an empty `core/lexicon/lexicon-overrides.json`; verify the parser rejects an entry without a reason
- [x] 2.3 Add the descriptor comparison in `:tools-lexicon` (convention lookup, field names, required/optional, nullability, value kind and format type, records' `$type`, descriptors' NSID/params/input/output, stale overrides) with unit tests over small fixture lexicons and Kotlin types, one per spec scenario; verify `./gradlew :tools-lexicon:test`
- [x] 2.4 Add `LexiconMirrorTest` to `core/lexicon`'s `jvmTest`, running the comparison over `lexicons/` and the real mirror and failing with every finding listed as `<nsid>#<def>.<field>: …`; verify it runs under `./gradlew :core-lexicon:jvmTest`
- [x] 2.5 Triage the first run's findings: fix each real mismatch in the Kotlin mirror (with its round-trip test), and declare each deliberate departure in `lexicon-overrides.json` with a reason; verify `LexiconMirrorTest` passes and `./gradlew :server-appview:test` still passes
- [x] 2.6 Fold `AppCollectionsTest`'s and `AthleteSpaceDeclarationTest`'s lexicon reads into the shared parser where it simplifies them, keeping their assertions; verify `./gradlew :core-lexicon:jvmTest` (AppCollectionsTest moved; AthleteSpaceDeclarationTest reads a space def's `collections`, which the model doesn't keep, so it stays)

## 3. Generator

- [x] 3.1 Add KotlinPoet 2.4.0 to `gradle/libs.versions.toml` and `:tools-lexicon`; verify `./gradlew :tools-lexicon:dependencies` resolves it
- [x] 3.2 Move `OpenUnionSerializer` and `KeepUnknownFieldsSerializer` into one shared file in `core/lexicon` (no behaviour change); verify `./gradlew :core-lexicon:jvmTest`
- [x] 3.3 Emit objects and records (field order, `T? = null`, `$type`, `@Immutable`, companions, `MAX_*` limits, `long`/`default`/`property` overrides, KDoc from descriptions) with golden-file tests; verify `./gradlew :tools-lexicon:test`
- [x] 3.4 Emit open values, tokens, unions (open and closed, with the generated `OpenUnionSerializer` subclass) and keep-unknown-fields records, with golden-file tests; verify `./gradlew :tools-lexicon:test`
- [x] 3.5 Emit query and procedure objects (`Params`, `Input`, `Output`, `method` with `XrpcQuery`/`XrpcProcedure`, `NoParams`/`NoOutput`), with golden-file tests; verify `./gradlew :tools-lexicon:test`
- [x] 3.6 Add `generateLexiconModels` (`JavaExec`, cacheable, configuration-cache safe, generating only the namespaces `generated` lists) to `core/lexicon` and register its output as a `commonMain` source directory; verify a run with no generated namespaces leaves an empty output and `./gradlew :core-lexicon:jvmTest --configuration-cache` passes twice with the second run up to date

## 4. Pilot: vendored namespaces

- [x] 4.1 Move the hand logic of `community/Calendar.kt` (status `of` helpers, `Geo` E7 accessors and factory) to top-level or `Companion` extensions, with no behaviour change; verify `./gradlew :core-lexicon:jvmTest` and `:server-appview:test`
- [x] 4.2 Mark `org.atgrp` and `community.lexicon` as `generated`, delete the schema types of `atgrp/Atgrp.kt` and `community/Calendar.kt`, and add any overrides the generated shape needs; verify `LexiconMirrorTest` and the existing atgrp/calendar round-trip tests pass unchanged
- [x] 4.3 Verify dependents compile and pass unchanged: `./gradlew :server-appview:test`, the `core-data` and club feature JVM tests, and the iOS build (`xcodebuild … build`, whose Swift export stub check covers the generated types)

## 5. Docs

- [x] 5.1 Update the `lexicons.md` rule, the `lexicon-change` skill and the `lexicon-auditor` agent: lint and drift check in `check`, the overrides file and when an entry is right, generated namespaces need no Kotlin edit; verify `scripts/check-agent-sync.sh` passes
- [x] 5.2 Add the two commands (`generateLexiconModels`, `lintLexicons`) to CLAUDE.md's command list and `:tools-lexicon` to the build-logic rule's module notes; verify `scripts/check-agent-sync.sh` passes

## 6. Integration

- [x] 6.1 Run `./gradlew check` and verify it passes with the lint step, the drift check and the generated pilot namespaces

## Workflow follow-up

- Archive the change after review.
- Propose follow-up changes moving `app.activitytracker.*` to generated code, one namespace or file at a time, shrinking `lexicon-overrides.json` as they go.
