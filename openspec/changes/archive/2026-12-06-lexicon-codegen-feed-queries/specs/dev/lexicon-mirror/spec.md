# Spec Delta

## RENAMED Requirements

- FROM: `### Requirement: Generated types change three things for dependents`
- TO: `### Requirement: Generated types change only what they must for dependents`

## MODIFIED Requirements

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

## ADDED Requirements

### Requirement: Values kept for older clients aren't offered
A known value that a lexicon keeps only so that older clients' requests are still understood SHALL stay in the lexicon's `knownValues`, after the current values. A client SHALL NOT offer it as a choice. The service SHALL keep accepting it and treat it as the current value it stands for.

#### Scenario: A board period an older client sends
- **WHEN** an older client asks for a segment leaderboard with a period value kept for older clients
- **THEN** the service answers as for the current period it stands for, and no current client lists that value among the periods it offers
