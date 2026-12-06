# Spec Delta

## ADDED Requirements

### Requirement: Array items may be declared nullable
An override SHALL be able to make an array field's items nullable in the generated Kotlin type, for a value the lexicon allows but can't declare, such as a missing sample inside a blob whose contents aren't validated. Items SHALL stay non-null unless such an override names the field's items.

#### Scenario: A blob's array holds a missing sample
- **WHEN** a generated def's integer array field has an override declaring its items nullable, and a document holds `null` among its items
- **THEN** the document decodes with that item as null and encodes back unchanged

#### Scenario: Items without the override
- **WHEN** an array field has no such override
- **THEN** the generated items are non-null, and a document holding `null` among them fails to decode
