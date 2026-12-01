# Spec Delta

## ADDED Requirements

### Requirement: Mapped fields give a difficulty
A mapping MAY give a difficulty table from field values to `easy`, `moderate`, `difficult` or `very_difficult`, read from one field for every sport group or from a field named per sport group. Values SHALL be matched ignoring case and surrounding spaces. A value the table doesn't list, and a blank, SHALL give no difficulty.

#### Scenario: One field for every group
- **WHEN** Draper's mapping reads `Difficulty` for every group, with `Easy`, `Moderate`, `Difficult` and `Very Difficult` as the four values, and a feature has `Difficulty` `Moderate`
- **THEN** its `ride`, `run` and `hike` candidates all count as `moderate`

#### Scenario: A field per group
- **WHEN** a mapping reads `BikeDifficulty` for `ride` and `HikeDifficulty` for `run` and `hike`, and a feature has `BikeDifficulty` `Expert` and `HikeDifficulty` `Intermediate`
- **THEN** its `ride` candidate counts as `very_difficult` and its `run` and `hike` candidates as `moderate`

#### Scenario: Misspelt value in the table
- **WHEN** a mapping's table lists `Beginer` as well as `Beginner` for `easy`, and a feature has `HikeDifficulty` `Beginer`
- **THEN** its `hike` candidate counts as `easy`

#### Scenario: No field for the group
- **WHEN** a mapping reads difficulty only for `ride`, and a feature gives a `hike` candidate
- **THEN** the `hike` candidate has no difficulty
