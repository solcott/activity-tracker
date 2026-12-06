# Spec Delta

## ADDED Requirements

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
