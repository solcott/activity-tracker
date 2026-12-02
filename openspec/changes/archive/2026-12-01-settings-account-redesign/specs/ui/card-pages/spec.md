# Spec Delta

## ADDED Requirements

### Requirement: Choices in a strip
A choice of three or more options, or with any label too long for a phone at the largest text size, SHALL open in its strip as a list: one row per option with its title and a line saying what it means, the current one marked, the whole row the target. A choice of two short options MAY be a segmented control. A segmented control SHALL NOT truncate or wrap its labels.

#### Scenario: Grouping at large text
- **WHEN** an athlete with the largest text size opens the grouping strip
- **THEN** Off, People I follow and Anyone each show in full with their lines, wrapping as needed

### Requirement: Explanations fold under More
A setting's or consent's explanation SHALL be one sentence of its own under its title, with More opening the full text in place. The consequences of a destructive action (what leaving deletes and keeps) SHALL NOT be folded.

#### Scenario: Matching's explanation
- **WHEN** an athlete reads Find segments on my activities
- **THEN** one line says what it shares, and More opens the rest under it

#### Scenario: Leaving
- **WHEN** an athlete opens Leave Activity Tracker
- **THEN** what will be deleted and what stays are listed in full, with nothing behind More
