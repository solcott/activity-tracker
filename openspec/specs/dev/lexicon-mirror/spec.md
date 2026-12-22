# dev/lexicon-mirror Specification

## Purpose
Keeps the Kotlin mirror of the lexicons true to `lexicons/**.json`, the schema source of truth: the JSON is linted, every def's Kotlin counterpart is checked against it, departures are declared in one place, and the mirror is generated from the JSON where it can be.

## Requirements

### Requirement: Lexicon JSON is linted
The build's `check` SHALL lint every lexicon file under `lexicons/` with a pinned lexicon linter and fail, naming the file and the finding, on any error-level finding. A vendored upstream file MAY be excluded from the lint only by name, with a reason, in one list; the app's own lexicons SHALL NOT be excluded, and a vendored file SHALL NOT be edited to satisfy the linter.

#### Scenario: A malformed lexicon fails the check
- **WHEN** a lexicon file has a def whose `type` is not a lexicon type
- **THEN** `check` fails and names that file and finding

#### Scenario: Clean lexicons pass
- **WHEN** every lexicon file is well formed
- **THEN** the lint step passes and `check` goes on

#### Scenario: An upstream file the linter rejects
- **WHEN** a vendored `com.atproto` lexicon has an error-level finding and is listed in the exclusions with a reason
- **THEN** the lint step passes, and the file is still byte for byte the pinned upstream copy

#### Scenario: Excluding one of ours
- **WHEN** someone lists an `app.activitytracker` lexicon in the lint exclusions
- **THEN** `check` fails and names the file

### Requirement: Lexicon files are consistent with each other
The drift check SHALL fail, naming the file, when a lexicon's `id` does not match its path under `lexicons/`, or when a `ref` or union member names a def that does not exist.

#### Scenario: A dangling ref
- **WHEN** a property is a `ref` to `app.activitytracker.feed.defs#gone` and that def does not exist
- **THEN** `check` fails and names the file and the ref

#### Scenario: An id that doesn't match its path
- **WHEN** `lexicons/app/activitytracker/feed/like.json` has the id `app.activitytracker.feed.likes`
- **THEN** `check` fails and names the file and both names

### Requirement: Every lexicon def has a Kotlin counterpart
The drift check SHALL fail, naming the def, when a record, object, query, procedure, token or string def in `lexicons/` has neither a Kotlin counterpart nor an explicit exclusion in the overrides file.

#### Scenario: A new def without a Kotlin type
- **WHEN** a lexicon gains a new object def and no Kotlin type is mapped to it
- **THEN** the drift check fails and names `<nsid>#<def>`

#### Scenario: An excluded def
- **WHEN** a def is listed as excluded in the overrides file with a reason
- **THEN** the drift check does not ask for its Kotlin counterpart

### Requirement: Kotlin fields match the lexicon
For each mapped object or record, the drift check SHALL fail, naming the def and field, when the serialized field names differ, a required field is nullable or has a default, an optional field is non-nullable without a default, or a field's value kind differs from the lexicon type.

#### Scenario: A field the Kotlin type lacks
- **WHEN** a lexicon object has a property `foo` and its Kotlin type serializes no field named `foo`
- **THEN** the drift check fails and names the def and `foo`

#### Scenario: Required in the lexicon, optional in Kotlin
- **WHEN** a property is in the def's `required` list and the Kotlin field is nullable
- **THEN** the drift check fails and names the def and field

#### Scenario: A string format held as the wrong type
- **WHEN** a property is a string with format `did` and the Kotlin field is a plain string
- **THEN** the drift check fails and names the def, field, format and Kotlin type

### Requirement: Records carry their type
The drift check SHALL fail when a record's Kotlin type does not encode `$type` as the record's NSID by default.

#### Scenario: A record missing its type
- **WHEN** a record's Kotlin type is encoded with no `$type` set explicitly
- **THEN** the encoded JSON's `$type` is the record's NSID, or the drift check fails naming the record

### Requirement: XRPC descriptors match the lexicon
For each query and procedure, the drift check SHALL fail when its descriptor's NSID, params, input or output differ from the lexicon, comparing them as it compares objects.

#### Scenario: A query param the descriptor lacks
- **WHEN** a query lexicon has a param `cursor` and its descriptor's params type has no `cursor`
- **THEN** the drift check fails and names the query and `cursor`

#### Scenario: A procedure with the wrong NSID
- **WHEN** a procedure descriptor names an NSID other than its lexicon's id
- **THEN** the drift check fails and names the lexicon's NSID as having no descriptor

### Requirement: Departures from the lexicon are declared
Every deliberate difference between a def and its Kotlin type, such as an integer held as a 64-bit number, a default the lexicon lacks, a renamed property or a hand-written serializer, SHALL be an entry in one overrides file with a reason. The drift check SHALL accept exactly those differences.

#### Scenario: A declared departure passes
- **WHEN** an override says field `distance` of `app.activitytracker.feed.activity` is held as a 64-bit integer
- **THEN** the drift check accepts the `Long` field

#### Scenario: A stale override fails
- **WHEN** an override names a def or field that no longer exists, or a difference that is no longer there
- **THEN** the drift check fails and names the stale override

### Requirement: The mirror is generated for migrated namespaces
For each namespace marked as generated, the build SHALL produce the Kotlin mirror from the lexicon JSON and the overrides file, with no hand-written schema types for that namespace. A lexicon change in such a namespace SHALL need no hand edit to the generated types. A generated namespace MAY refer to defs in a namespace that is still hand-written, and SHALL use that namespace's existing Kotlin types for them.

#### Scenario: A new optional field in a generated namespace
- **WHEN** an optional property is added to a def in a generated namespace
- **THEN** the next build's Kotlin type has that property as a nullable field defaulting to null, and the drift check passes with no other edit

#### Scenario: A generated def refers to a hand-written one
- **WHEN** a query in a generated namespace returns a list of a def from a namespace that is still hand-written
- **THEN** the generated output type holds the existing hand-written type, and the drift check passes for both

### Requirement: A namespace may be generated one lexicon at a time
A single lexicon file SHALL be markable as generated while the rest of its namespace stays hand-written. The build SHALL then produce that lexicon's types from its JSON, with no hand-written schema types for it, and keep the namespace's other lexicons hand-written. A generated lexicon's fields that refer to still hand-written defs, in its own namespace or another, SHALL hold their existing Kotlin types.

#### Scenario: One lexicon of a hand-written namespace is generated
- **WHEN** one record lexicon of a namespace that is otherwise hand-written is marked as generated
- **THEN** the build produces that record's types from its JSON, its other lexicons keep their hand-written types, and the drift check passes for both

#### Scenario: A generated record refers to a def in its own hand-written namespace
- **WHEN** a generated record's field refers to a def in a lexicon of the same namespace that is still hand-written
- **THEN** the generated field holds the existing hand-written type, and its serialized form is unchanged

### Requirement: Array items may be declared nullable
An override SHALL be able to make an array field's items nullable in the generated Kotlin type, for a value the lexicon allows but can't declare, such as a missing sample inside a blob whose contents aren't validated. Items SHALL stay non-null unless such an override names the field's items.

#### Scenario: A blob's array holds a missing sample
- **WHEN** a generated def's integer array field has an override declaring its items nullable, and a document holds `null` among its items
- **THEN** the document decodes with that item as null and encodes back unchanged

#### Scenario: Items without the override
- **WHEN** an array field has no such override
- **THEN** the generated items are non-null, and a document holding `null` among them fails to decode

### Requirement: What a generated type can't hold has a fixed home
When a generated type replaces a hand-written one, a class nested in the hand-written type SHALL become a top-level class under the same simple name. A limit on an array field that the hand-written union or item type held SHALL be read from the record holding the array, as its generated `MAX_<FIELD>`. A member of a hand-written constants object that isn't one of its known values (a derived list, a limit, a function) SHALL become an extension on the generated object, read the same way.

#### Scenario: A nested class of a replaced type
- **WHEN** a hand-written type with a nested class is replaced by a generated type
- **THEN** the nested class is top level under the same simple name, and its serialized form, if any, is unchanged

#### Scenario: A union's limit
- **WHEN** a hand-written open union held the maximum number of members a record's array field may list, and the union becomes generated
- **THEN** callers read that maximum as the record's generated `MAX_<FIELD>`, with the same value

#### Scenario: An item type's limit
- **WHEN** a hand-written item type held the maximum length of the array that lists it, and the item type becomes generated
- **THEN** callers read that maximum from the record holding the array, as its generated `MAX_<FIELD>`

#### Scenario: A constants object's other members
- **WHEN** a hand-written constants object that also holds a derived list or a function is replaced by a generated one
- **THEN** that list or function is an extension on the generated object, and callers read it as `<Object>.<name>` as before

### Requirement: NSID names in generated namespaces come from the lexicon
For each record, query and procedure in a generated namespace, the app's named NSID constant SHALL take its value from the generated code, which takes it from the lexicon `id`. A lexicon `id` SHALL be the only place such an NSID is written by hand.

#### Scenario: A lexicon id changes
- **WHEN** a generated namespace's lexicon file changes its `id`
- **THEN** the next build's record `$type`, its XRPC descriptor's NSID and the app's named NSID constant all carry the new id with no other hand edit

#### Scenario: A record's type and its named NSID agree
- **WHEN** a generated record is encoded with no `$type` set explicitly
- **THEN** the encoded `$type` equals the app's named NSID constant for that record

### Requirement: Generated types keep the serialized form
Generated types SHALL serialize and deserialize exactly as the hand-written types they replace, except that a type a union lists gains the `$type` its hand-written counterpart left out. That includes:
- unknown open-enum values and unknown union members round-trip unchanged
- records that keep unknown fields still keep them
- class names, package and property names stay the same.

#### Scenario: An unknown union member round-trips
- **WHEN** a generated union decodes a member whose `$type` it does not know and encodes it again
- **THEN** the encoded JSON equals the decoded JSON

#### Scenario: An unknown open-enum value round-trips
- **WHEN** a field with `knownValues` decodes a value not among them
- **THEN** the value is kept and encoded unchanged

#### Scenario: Unknown record fields are kept
- **WHEN** a record marked to keep unknown fields decodes a field the lexicon does not declare and is encoded again
- **THEN** the field is written back unchanged

#### Scenario: A union member gains its type
- **WHEN** a hand-written view that a union lists encoded no `$type`, and it becomes generated
- **THEN** the generated view encodes `$type`, decodes JSON with or without it, and its other fields encode as before

### Requirement: Generated types change only what they must for dependents
Generated types SHALL change only these things for dependents, and nothing else:
- constructor parameters follow the lexicon's order (required first), so a call names every argument after the first
- helpers the hand-written types held become extensions, so their callers import them
- `MAX_*` limits take the generated names (`MAX_<FIELD>_GRAPHEMES`, `MAX_<FIELD>_LENGTH`, `MAX_<FIELD>`)
- a union that wrapped each member gives way to one the member types implement

#### Scenario: A generated constructor call
- **WHEN** a dependent constructs a generated type
- **THEN** it names every argument after the first, as detekt's `NameGeneratedLexiconArguments` enforces

#### Scenario: A wrapping union is generated
- **WHEN** a hand-written union that held each member inside a wrapper class is replaced by a generated union
- **THEN** each member type implements the union itself, callers build and match the member types with no wrapper, an unknown member still decodes as the union's unknown member, and the union's serialized form is unchanged

### Requirement: Every generated type is checked for named arguments
The named-argument check SHALL cover every type the generator writes, including types generated into a package they share with hand-written types. It SHALL learn those types from the generator's output, so that no hand-kept list has to follow the generated namespaces. A positional argument after the first in a call to any of them SHALL fail `check`, naming the call. Calls to hand-written types in the same package SHALL not be checked.

#### Scenario: A positional call to a type generated into a shared package
- **WHEN** code calls a generated record of `lexicon.app` with its second argument by position
- **THEN** `check` fails and names the call and the type

#### Scenario: A hand-written type in the same package
- **WHEN** code calls a hand-written type of `lexicon.app` with several positional arguments
- **THEN** the named-argument check reports nothing for that call

#### Scenario: A namespace is newly generated
- **WHEN** a namespace is added to the overrides' generated list
- **THEN** `check` fails until the generated types list is regenerated, and after that, with no hand edit to the check's configuration, positional calls to that namespace's types fail the named-argument check

### Requirement: Generated signatures are exportable to Swift
Generated types SHALL use only types Swift export can carry. In particular, no `Pair` or `Triple` and no property or parameter named `self`.

#### Scenario: A lexicon property named self
- **WHEN** a lexicon property is named `self`
- **THEN** the generated Kotlin property has another name, and its serialized name is still `self`

### Requirement: Space types in generated namespaces come from the lexicon
For each space-type def (`"type": "space"`) in a generated namespace, the build SHALL produce a Kotlin declaration holding the space type's NSID, its key and its declared collections, in the lexicon's order. The app's named NSID constant for the space type SHALL take its value from that declaration, and code that needs a space type's collection list SHALL read it from there, so a space type's NSID and collections are written by hand only in its lexicon.

#### Scenario: A collection is added to a space type
- **WHEN** a collection NSID is added to a generated space type's `collections` in its lexicon
- **THEN** the next build's collection list for that space type includes it, with no hand edit to any Kotlin list

#### Scenario: A space type's named NSID agrees with its lexicon
- **WHEN** the app's named NSID constant for a generated space type is compared with the lexicon `id`
- **THEN** they are equal

### Requirement: Helpers Swift reads stay reachable from Swift
When a type is generated, a helper that the iOS app read as a member of its hand-written counterpart SHALL stay callable from Swift, through a declaration that Swift export carries. The Kotlin call sites SHALL keep reading it as before, as an extension. The generated output SHALL NOT be edited to add the member.

#### Scenario: A derived property the iOS app reads
- **WHEN** a hand-written view type with a computed property that a SwiftUI view reads (`ClubEventView.cancelled`) is replaced by a generated type
- **THEN** Kotlin callers read the property as an extension, the SwiftUI view reads the same value through an exported contract function, and the iOS build's stub check passes

#### Scenario: A helper only Kotlin reads
- **WHEN** a helper on a generated type has no Swift reader
- **THEN** it becomes an extension in the hand-written file beside the type, and nothing is added for Swift

### Requirement: Every union member carries its type
A generated object def that any lexicon's union lists SHALL encode `$type` as its def's full name by default. This holds whether the union itself is generated or still hand-written.

#### Scenario: A member of a hand-written union
- **WHEN** a def is generated, and the only union that lists it is in a lexicon that is still hand-written
- **THEN** the generated type encodes `$type` as `<nsid>#<def>`, and the hand-written union decodes it by that `$type`

#### Scenario: A def no union lists
- **WHEN** a generated object def is listed by no union in any lexicon
- **THEN** it encodes no `$type`

### Requirement: Known values keep the lexicon's order
A generated constants object SHALL list its values in the lexicon's `knownValues` order. When a client shows a list of known values in a set order, the lexicon's `knownValues` SHALL state that order.

#### Scenario: A picker's order
- **WHEN** a UI offers a field's known values in the order its constants object lists them
- **THEN** that order is the lexicon's `knownValues` order, and reordering the lexicon reorders the picker

### Requirement: Values kept for older clients aren't offered
A known value that a lexicon keeps only so that older clients' requests are still understood SHALL stay in the lexicon's `knownValues`, after the current values. A client SHALL NOT offer it as a choice. The service SHALL keep accepting it and treat it as the current value it stands for.

#### Scenario: A board period an older client sends
- **WHEN** an older client asks for a segment leaderboard with a period value kept for older clients
- **THEN** the service answers as for the current period it stands for, and no current client lists that value among the periods it offers

### Requirement: Vendored lexicons are verbatim copies
Every lexicon file copied from an upstream source SHALL be byte for byte the file at the source's pin, and the manifest SHALL hold each such file's hash. `./gradlew check` SHALL fail, naming the file, when a vendored file's content differs from its manifest hash, when the manifest lists a file that isn't there, or when a file under a vendored source's directory isn't listed. It SHALL need no network access.

#### Scenario: A hand edit to an upstream lexicon
- **WHEN** someone changes a description in `lexicons/community/lexicon/calendar/event.json`
- **THEN** `./gradlew check` fails, names the file and says vendored files are changed only by a bump

#### Scenario: A file added beside the vendored ones
- **WHEN** someone adds `lexicons/org/atgrp/extra.json` and the manifest doesn't list it
- **THEN** `./gradlew check` fails and names the file

#### Scenario: Untouched copies
- **WHEN** every vendored file matches its manifest hash
- **THEN** the check passes, offline

### Requirement: Upstream lexicons the app calls are vendored
The `com.atproto.*` and `app.bsky.*` lexicons the app uses, with the defs they reference, SHALL be vendored verbatim, each namespace from its canonical repository (`bluesky-social/atproto`, `bluesky-social/bsky`) at one pinned commit. The drift check SHALL compare their hand-written Kotlin with them, and SHALL fail, naming the NSID, when the Kotlin describes a `com.atproto.*` or `app.bsky.*` method, record or type that has no vendored lexicon.

#### Scenario: A field missing from a hand-written atproto type
- **WHEN** the vendored `com.atproto.repo.putRecord` has an input property the hand-written descriptor's input lacks, and no override declares it
- **THEN** the drift check fails and names the method and the property

#### Scenario: Calling a method that isn't vendored
- **WHEN** someone adds a hand-written descriptor for `com.atproto.repo.listMissingBlobs` without vendoring its lexicon
- **THEN** the drift check fails and names `com.atproto.repo.listMissingBlobs`

#### Scenario: The atproto Kotlin stays hand-written
- **WHEN** the `com.atproto` lexicons are vendored
- **THEN** their Kotlin is still written by hand, the generator produces nothing for them, and no atproto SDK is added

### Requirement: Vendored lexicons' pins live only in the manifest
A vendored lexicon directory SHALL keep its source's license and point to the manifest for its pin, and no lexicon README, Kotlin comment or other file SHALL name the upstream commit a vendored lexicon was copied from.

#### Scenario: A pin written in Kotlin
- **WHEN** someone opens the Atmosphere Groups Kotlin mirror
- **THEN** its comment points to the manifest and names no commit

#### Scenario: A pin after a bump
- **WHEN** for-my.space is bumped to a new commit
- **THEN** only the manifest's entry changes to name it, and the README is unchanged

### Requirement: Records are checked against the lexicon JSON itself
The lexicons a record is checked against (data/record-validation) SHALL come from `lexicons/**.json` at build time, on every client target and on the AppView, so the check can't drift from the schema source of truth. A lexicon change SHALL change what is checked with no other edit.

#### Scenario: A limit is raised
- **WHEN** a lexicon raises a field's `maxGraphemes` and the app is rebuilt
- **THEN** the client and the AppView accept records up to the new limit

### Requirement: Every written record kind is checked in tests
The build SHALL check, for every collection the app writes, records built the way the app builds them: from the sample records and states the app's tests and screenshots use, and from edge cases at each limit the lexicon sets (the longest text, the most items, every closed enum value, every known value, the smallest and largest integers). A model or UI change that lets the app build a record its lexicon refuses SHALL fail the build, naming the collection, the field's path and the rule.

#### Scenario: A text field outgrows its limit
- **WHEN** a form's character counter is changed to allow more text than its lexicon's `maxGraphemes`
- **THEN** the record validation tests fail and name that field and limit

#### Scenario: A collection without a sample
- **WHEN** the app writes a collection that no validation test builds a record of
- **THEN** the build fails and names the collection

### Requirement: Our records keep fields they don't know
Every record type in a namespace we own, and every object type a record of ours holds, SHALL keep the fields its model doesn't declare. Decoding SHALL hold them, and encoding SHALL write them back unchanged beside the known fields, which win a clash. A type MAY opt out only with a reason declared in its module's overrides.

#### Scenario: A newer field survives an edit
- **WHEN** a client decodes an activity record carrying a field `effort` its model doesn't declare, changes its title and encodes it
- **THEN** the encoded record has the new title and `effort` unchanged

#### Scenario: A field inside a nested object survives
- **WHEN** a record holds an object of ours carrying a field the object's model doesn't declare, and the record is decoded and encoded again
- **THEN** the nested object is written back with that field unchanged

#### Scenario: A known field wins a clash
- **WHEN** a decoded record's unknown fields and its known fields would both write the same name
- **THEN** the known field's value is written

#### Scenario: An opt-out needs a reason
- **WHEN** a record type of ours is declared not to keep unknown fields with no reason given
- **THEN** the mirror check fails naming the type

### Requirement: The mirror check covers every record we write
The mirror check SHALL fail when a record type in the collections the client writes, in a namespace we own, would drop fields its model doesn't declare and declares no reason for it, naming the type.

#### Scenario: A new record type
- **WHEN** a new record lexicon is added in a namespace we own and generated without keeping unknown fields or a declared reason
- **THEN** the mirror check fails naming the record type

#### Scenario: Upstream records are unaffected
- **WHEN** an upstream record we write (a calendar event, a for-my.space activity) keeps unknown fields only as its override says
- **THEN** the mirror check passes, as upstream namespaces aren't ours

### Requirement: Our unions stay open
`./gradlew check` SHALL fail, naming the lexicon, def and field, when one of our own lexicons declares a closed union, so that a later version or another app can add a member. Vendored upstream lexicons SHALL be exempt.

#### Scenario: A closed union of ours
- **WHEN** a change adds `"closed": true` to a union in an `app.activitytracker` lexicon
- **THEN** the check fails, naming the lexicon, def and field

#### Scenario: A closed union upstream
- **WHEN** a vendored lexicon, such as `com.atproto.repo.applyWrites`, declares a closed union
- **THEN** the check passes

### Requirement: Our image fields carry alt text
`./gradlew check` SHALL fail, naming the lexicon, def and field, when an object or record in our own lexicons holds an image blob and has no `alt` text field beside it. A decorative image, such as an avatar or a cover, MAY be exempt only by an entry in the overrides file that gives its reason. An exemption that matches no image field without `alt` SHALL fail as stale.

#### Scenario: A new photo without alt text
- **WHEN** a change adds an object with an image blob and no `alt` field
- **THEN** the check fails, naming the object and field

#### Scenario: A photo that refers to the shared image def
- **WHEN** a record's photo refers to the activity image def, which has `alt`
- **THEN** the check passes with nothing declared on the record

#### Scenario: An avatar
- **WHEN** the profile's avatar has no `alt` field and is declared decorative with a reason
- **THEN** the check passes

#### Scenario: A stale exemption
- **WHEN** a field declared decorative is removed or gains an `alt` field
- **THEN** the check fails, naming the exemption
