# Design

## Context

The proposal says why: the hand-written mirror drifts from the JSON. Facts about the mirror and the available tools shape how we fix that.

**The mirror** (`core/lexicon/src/commonMain/.../lexicon`):
- **Size.** About 10.7k lines, roughly 510 `@Serializable` types for about 290 lexicon defs (177 object, 58 record, 68 query, 17 procedure, 17 token, 4 string) and 139 `XrpcQuery`/`XrpcProcedure` descriptors. Everything sits in a few flat packages (`lexicon.app`, `lexicon.atgrp`, `lexicon.community`, `lexicon.atproto`).
- **Conventions:**
  - Records are `data class XxxRecord`, with required fields first, optional ones as `T? = null`, and `$type` last as a default.
  - Queries are `object GetX { Params; Output; val method }`.
  - `knownValues` are a `String` field plus an `object` of `const val`s.
  - Unions are a sealed interface, an `Unknown(json)` member and an `OpenUnionSerializer`.
  - String formats are our own value classes (`Did`, `Handle`, `AtUri`, `Cid`, `SpaceUri`) or `Instant`.
  - `blob` is `BlobRef`.
  - `community.lexicon.calendar` records keep unknown fields (`KeepUnknownFieldsSerializer`).
- **Deliberate departures:**
  - Integer width is chosen by hand: 281 of 430 lexicon integers have no `maximum`, and the mirror picks `Long` for distances and energies.
  - About 34 defaults the JSON lacks.
  - `LabelView.value` is `@SerialName("val")`.
- **Logic inside schema types:** `Records.kt` has 41 companions (mostly `MAX_*` limits), plus member helpers such as `publishedTitle` and `channels`.
- **Existing checks:** narrow JVM tests already read `../../lexicons` (`AppCollectionsTest`, `AthleteSpaceDeclarationTest`, `DetailCategoryLexiconTest`). No Gradle task does.

**Tools** (surveyed 2026-12-05):
- **Ozone's generator plugin** (`sh.christian.ozone.generator` 0.3.5, MIT) accepts custom lexicons. Its output imports Ozone's runtime (`AtpEnum`, `JsonContent`, `Timestamp`, `AtpResponse`, Ktor), which is hard-coded in `TypeNames.kt`, and its parser ships only inside the plugin jar.
- **atproto-kotlin** (`io.github.kikin81.atproto`, MIT) publishes no generator and has no wasmJs target.
- **No other Kotlin lexicon generator exists.**
- **KotlinPoet** 2.4.0 (Apache-2.0) is the standard emitter.
- **Bluesky's `goat`** (MIT/Apache-2.0) has `goat lex lint`, which runs offline. It ships prebuilt release binaries and a Homebrew formula.

## Goals / Non-Goals

**Goals:**
- Catch drift in every namespace now, including the hand-written `app.activitytracker.*`.
- Have one generator good enough to replace a namespace's hand-written schema types, proven on the vendored namespaces.
- Keep wire format, class names and packages unchanged, so the AppView and clients compile untouched.

**Non-Goals:**
- Moving `app.activitytracker.*` to generated code. That's follow-up changes, one namespace or file at a time, after the pilot.
- Generating `Nsid.kt`, `AppCollections`, `indexedCollections` or the AppView's routes and indexers.
- Generating XRPC client calls. Descriptors only; `XrpcClient` stays hand-written (CLAUDE.md hard rule).
- Copying lexicon `description`s into KDoc verbatim for hand-written namespaces. Generated namespaces do get them.
- Checking schema evolution (`goat lex breaking`). It resolves the published lexicons over the network.

## Decisions

### 1. An in-house generator on KotlinPoet, in a JVM tool module
A new module `tools/lexicon` (`:tools-lexicon`, applying `activitytracker.kotlin.jvm`) holds the pieces:
- a lexicon model parsed with kotlinx.serialization
- a resolver for cross-file `ref`s
- the drift comparison
- a KotlinPoet emitter

`core/lexicon` runs it through a `JavaExec` task, `generateLexiconModels`. Its inputs are `lexicons/` and the overrides file, and its output is `build/generated/lexicon/commonMain/kotlin`, registered as a `commonMain` source directory.

**Alternatives:**
- **Ozone's plugin, or a fork with `TypeNames` repointed.** Its output style (`AtpEnum`, `JsonContent`, `AtpResponse`) differs from ours, and we'd track a fork. We may read its MIT grammar as a reference.
- **Code in `build-logic`.** That's an included build, so `core/lexicon`'s JVM tests couldn't share the parser for the drift check.
- **JSON Schema codegen.** Lexicons aren't JSON Schema: `$type` unions, `knownValues`, NSID refs and atproto formats would be lost.

### 2. Compare serial descriptors, not source text
The drift check is a JVM test in `core/lexicon` (`LexiconMirrorTest`) that depends on `:tools-lexicon`. For each def it:
1. Resolves the Kotlin type.
2. Walks its `SerialDescriptor`:
   - element names
   - `isElementOptional` (has a default)
   - element nullability
   - kind
   - for value classes and refs, the descriptor's serial name
3. Compares the result with the def.

Descriptors are what goes on the wire, so `@SerialName`, defaults and custom serializers are seen as they really behave. Reading Kotlin source would be fragile and would miss all three.

**How a def finds its Kotlin type:**
1. By convention, through reflection in the namespace's package:
   - an object def becomes its name in PascalCase
   - a record's `main` becomes `<Name>Record`
   - a query or procedure becomes an object named after the method, with a `method` property
2. If that fails, through the overrides file's `kotlin` entry.

A record's `$type` default is checked by encoding a minimal instance, built by the test from the descriptor, and reading `$type`. A custom serializer (unions, `KeepUnknownFields`) is checked by its members or by the type it delegates to, as the override names.

### 3. One overrides file, beside the mirror
The overrides file is `core/lexicon/lexicon-overrides.json`, keyed by `<nsid>#<def>` and field. Its entries:
- `exclude` (reason required)
- `kotlin` (type name)
- `long` (64-bit integer)
- `default` (a default the lexicon lacks)
- `property` (Kotlin name ≠ serialized name)
- `keepUnknownFields`
- `serializer` (hand-written)
- `generated` (the namespaces generated)

Every entry needs a `reason`. The drift check fails on an entry that matches nothing or no longer makes a difference. That keeps the file honest as the code moves.

**Alternative: annotations in the lexicon JSON.** Those files are published as-is, so this is rejected. Annotations in Kotlin don't work for generated code.

### 4. Integers are `Int` unless overridden
Most lexicon integers have no `maximum`, so width can't be inferred. A `long` override marks each 64-bit field.

**Alternative: infer from `maximum`.** That would mean adding maximums to published lexicons for no wire reason.

### 5. Generated shape matches the hand-written shape
- **Data classes:** `@Immutable @Serializable` data classes, with required fields first in lexicon order, then optional ones as `T? = null`.
- **`$type`:** records end with `@SerialName("$type") val type: String = Nsid…`.
- **Open values:**
  - `knownValues` become an `object` of `const val`s plus `all`.
  - Closed `enum`s become the same object, with the field kept as `String`.
  - Tokens become a constant.
- **Unions:** a sealed interface with a member per ref, plus `Unknown(json)` unless `closed`, and a generated `OpenUnionSerializer` subclass. `OpenUnionSerializer` and `KeepUnknownFieldsSerializer` move to one shared, hand-written file in `core/lexicon`.
- **Length limits:** `maxLength`, `maxGraphemes` and `maxSize` become `MAX_*` constants in the type's companion.
- **Companions:** every generated type gets a companion, so hand-written code can add `Companion` extensions.
- **Logic:** helpers become top-level extensions in hand-written files beside the generated code.
- **Swift-unsafe names:** a property named `self` gets a Kotlin name from the overrides file (`property`) and keeps its serial name.
- **Names the overrides give** (found while applying the pilot):
  - `kotlin` may nest a type in another generated one (`SpacePolicy.Grant`, or a union member such as `ModEvent.Report`).
  - A field's `union` names its sealed interface.
  - A field's `constants` gives an inline `knownValues` or `enum` its own object, which several fields may share (`ModStatus`).
  - `names` names a constant whose value has no word breaks (`inperson` → `IN_PERSON`).
  - A field `type` naming a class no def has, for a def generated here, generates the def again under that name (`CalendarUri`).
- **Errors:** a method's lexicon `errors` become constants in its object (`SubmitAppeal.NOT_APPEALABLE`).
- **What dependents notice:**
  - Constructor order follows the lexicon, so two positional `Params(...)` calls became named.
  - Helpers moved to extensions need imports.
  - `AboutRecord.MAX_DISPLAY_NAME` became `MAX_DISPLAY_NAME_GRAPHEMES`.
  - The report sheet's reason order stays a hand-written `ModReasonType.ALL` extension beside the generated `all`, which is in lexicon order.

### 6. `goat lex lint` as a pinned lint tool
`goat` is added to `gradle/lint-tools.properties`, with a release-archive URL and SHA-256 per OS and arch, beside ShellCheck and the others. A `lintLexicons` task in `LintConventionPlugin` runs `goat lex lint --lexicons-dir lexicons` and fails on error-level findings. It runs inside `lintNonKotlin`, so it's part of `check` on Linux CI too.

**Alternative: `@atproto/lex-cli` through Node.** That's a heavier toolchain for a lint step.

### 7. Pilot on the vendored namespaces
`org.atgrp.*` and `community.lexicon.*` (38 files, about 600 lines of Kotlin) go generated first:
- They have few helpers to move out: calendar's status `of` functions and the `Geo` E7 accessors.
- They exercise unions, `knownValues`, closed enums and keep-unknown-fields records.
- We don't author them, so their JSON changes only when we re-vendor.

## Risks / Trade-offs

- **The first drift run finds many differences.** Each one is either a real bug (fix the Kotlin) or deliberate (add an override with a reason). We triage them in this change, not baseline them. Expect a long overrides file at first, which then shrinks as namespaces move to generated code.
- **Naming convention misses**, such as two namespaces with a def of the same name in one flat package. A `kotlin` override handles each one; the pilot shows how common they are.
- **A minimal record instance can't be built** from the descriptor, for example a required custom-serialized field. The test builds those from fixtures or JSON instead and decodes them.
- **The generated-sources task affects every build.** It's an ordinary cacheable `JavaExec` with declared inputs and outputs, configuration-cache safe. IDE sync runs it through the source directory's `builtBy`.
- **goat's release asset names and checksums** are confirmed when pinning. If a platform has no binary, the check skips with a warning there (as Swift lint does off macOS) rather than failing.
- **Swift export of generated types:** they reuse shapes the hand-written mirror already exports, and the `:iosExport` stub check still runs on the iOS build.

## Migration Plan

1. Land the lint step.
2. Land the drift check with the triaged overrides file. `check` is green, with bugs fixed and departures declared.
3. Land the generator and its tests.
4. Switch the pilot namespaces to generated code, delete `atgrp/Atgrp.kt` and the schema half of `community/Calendar.kt`, and confirm the round-trip tests, the AppView tests and the iOS build pass.

To roll back, take the pilot namespaces out of `generated` and restore their files from git. The drift check keeps working either way.
