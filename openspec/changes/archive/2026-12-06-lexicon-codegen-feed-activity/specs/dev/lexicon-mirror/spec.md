# Spec Delta

## ADDED Requirements

### Requirement: What a generated type can't hold has a fixed home
When a generated type replaces a hand-written one, a class nested in the hand-written type SHALL become a top-level class under the same simple name. A limit on an array field that the hand-written union or item type held SHALL be read from the record holding the array, as its generated `MAX_<FIELD>`.

#### Scenario: A nested class of a replaced type
- **WHEN** a hand-written type with a nested class is replaced by a generated type
- **THEN** the nested class is top level under the same simple name, and its serialized form, if any, is unchanged

#### Scenario: A union's limit
- **WHEN** a hand-written open union held the maximum number of members a record's array field may list, and the union becomes generated
- **THEN** callers read that maximum as the record's generated `MAX_<FIELD>`, with the same value

#### Scenario: An item type's limit
- **WHEN** a hand-written item type held the maximum length of the array that lists it, and the item type becomes generated
- **THEN** callers read that maximum from the record holding the array, as its generated `MAX_<FIELD>`
