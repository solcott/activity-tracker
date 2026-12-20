# Spec Delta

## ADDED Requirements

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
