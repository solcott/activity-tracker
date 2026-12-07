# Spec Delta

## ADDED Requirements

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

## MODIFIED Requirements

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
