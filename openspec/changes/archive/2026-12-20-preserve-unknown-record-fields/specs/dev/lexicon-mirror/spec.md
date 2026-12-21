## ADDED Requirements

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
