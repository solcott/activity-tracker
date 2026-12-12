# Spec Delta

## ADDED Requirements

### Requirement: The own feed opens with the athlete's week
The athlete's own feed SHALL show the Your week card (`ui/app-shell`) as its first item on Android, iOS and desktop, above the day headings and cards, scrolling with them. The web's feed SHALL NOT show it.

#### Scenario: The feed's first item
- **WHEN** the athlete opens their feed on Android
- **THEN** the Your week card comes before the first day heading

#### Scenario: Filtered feed
- **WHEN** the athlete narrows their feed to rides this year
- **THEN** the Your week card still heads it, showing the whole week, not only rides
