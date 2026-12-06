# Spec Delta

## MODIFIED Requirements

### Requirement: The mirror is generated for migrated namespaces
For each namespace marked as generated, the build SHALL produce the Kotlin mirror from the lexicon JSON and the overrides file, with no hand-written schema types for that namespace. A lexicon change in such a namespace SHALL need no hand edit to the generated types. A generated namespace MAY refer to defs in a namespace that is still hand-written, and SHALL use that namespace's existing Kotlin types for them.

#### Scenario: A new optional field in a generated namespace
- **WHEN** an optional property is added to a def in a generated namespace
- **THEN** the next build's Kotlin type has that property as a nullable field defaulting to null, and the drift check passes with no other edit

#### Scenario: A generated def refers to a hand-written one
- **WHEN** a query in a generated namespace returns a list of a def from a namespace that is still hand-written
- **THEN** the generated output type holds the existing hand-written type, and the drift check passes for both

## ADDED Requirements

### Requirement: NSID names in generated namespaces come from the lexicon
For each record, query and procedure in a generated namespace, the app's named NSID constant SHALL take its value from the generated code, which takes it from the lexicon `id`. A lexicon `id` SHALL be the only place such an NSID is written by hand.

#### Scenario: A lexicon id changes
- **WHEN** a generated namespace's lexicon file changes its `id`
- **THEN** the next build's record `$type`, its XRPC descriptor's NSID and the app's named NSID constant all carry the new id with no other hand edit

#### Scenario: A record's type and its named NSID agree
- **WHEN** a generated record is encoded with no `$type` set explicitly
- **THEN** the encoded `$type` equals the app's named NSID constant for that record
