# Spec Delta

## ADDED Requirements

### Requirement: A namespace may be generated one lexicon at a time
A single lexicon file SHALL be markable as generated while the rest of its namespace stays hand-written. The build SHALL then produce that lexicon's types from its JSON, with no hand-written schema types for it, and keep the namespace's other lexicons hand-written. A generated lexicon's fields that refer to still hand-written defs, in its own namespace or another, SHALL hold their existing Kotlin types.

#### Scenario: One lexicon of a hand-written namespace is generated
- **WHEN** one record lexicon of a namespace that is otherwise hand-written is marked as generated
- **THEN** the build produces that record's types from its JSON, its other lexicons keep their hand-written types, and the drift check passes for both

#### Scenario: A generated record refers to a def in its own hand-written namespace
- **WHEN** a generated record's field refers to a def in a lexicon of the same namespace that is still hand-written
- **THEN** the generated field holds the existing hand-written type, and its serialized form is unchanged
