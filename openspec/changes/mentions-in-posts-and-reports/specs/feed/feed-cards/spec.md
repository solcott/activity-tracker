# Spec Delta

## ADDED Requirements

### Requirement: An activity card's description colours its mentions
The mentions in the two lines of description an activity card shows SHALL be coloured and SHALL NOT be links (`feed/mentions`, A text cut short colours its mentions), so the card stays one target.

#### Scenario: A description with a mention
- **WHEN** a card's description reads "Great lap with @carol.test"
- **THEN** "@carol.test" is in the links' colour, and tapping it opens the activity

## MODIFIED Requirements

### Requirement: A post card nests what it carries
A post card SHALL have no picture head. It SHALL show the author line (the name, then muted when it was written, "Today at 7:12 AM", and the visibility badge when it isn't public, as an activity card's), the post's text, whole and with its mentions as links (`feed/mentions`), and what it embeds as an inset tonal tile (A post card's embeds).

A post in the timeline through a repost SHALL say "Reposted by" and the reposter in a muted line above its author line.

#### Scenario: Repost
- **WHEN** alice reposted sam's post and bob's feed shows it
- **THEN** the card starts with "Reposted by Alice Moreno", then sam's author line and text
