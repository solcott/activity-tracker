# Spec Delta

## ADDED Requirements

### Requirement: A climb's card shows its hardest send
An activity card for a climb whose ticks the viewer may see, with at least one send, SHALL show the hardest send's grade as its first figure, labelled "Hardest", in place of distance, and the tick count as "Routes" when the sport's figures leave room. A climb with ticks but no send, or whose ticks the viewer may not see, SHALL show the sport's usual figures.

#### Scenario: Alice's climb in the feed
- **WHEN** bob's feed shows alice's climb with three sends, the hardest 5.11c, and he may see its ticks
- **THEN** its figures read 5.11c Hardest, 3 Routes and the time

#### Scenario: Ticks hidden
- **WHEN** a viewer not admitted to the climb's Ticks tier sees its card
- **THEN** the card shows the sport's usual figures and nothing of its ticks
