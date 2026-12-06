# Spec Delta

## ADDED Requirements

### Requirement: Space types in generated namespaces come from the lexicon
For each space-type def (`"type": "space"`) in a generated namespace, the build SHALL produce a Kotlin declaration holding the space type's NSID, its key and its declared collections, in the lexicon's order. The app's named NSID constant for the space type SHALL take its value from that declaration, and code that needs a space type's collection list SHALL read it from there, so a space type's NSID and collections are written by hand only in its lexicon.

#### Scenario: A collection is added to a space type
- **WHEN** a collection NSID is added to a generated space type's `collections` in its lexicon
- **THEN** the next build's collection list for that space type includes it, with no hand edit to any Kotlin list

#### Scenario: A space type's named NSID agrees with its lexicon
- **WHEN** the app's named NSID constant for a generated space type is compared with the lexicon `id`
- **THEN** they are equal
