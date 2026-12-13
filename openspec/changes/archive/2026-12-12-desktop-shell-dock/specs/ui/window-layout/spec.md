# Spec Delta

## ADDED Requirements

### Requirement: Desktop keeps its panel at every width
The desktop app SHALL NOT switch to a bottom bar or a navigation rail at any width: its navigation SHALL be the sidebar panel, collapsed to icons under 840dp (`ui/app-shell`). Screens inside it SHALL still pick their compact, medium or wide layout by the width they get.

#### Scenario: A 500dp window
- **WHEN** the athlete narrows the desktop window to 500dp
- **THEN** the icon panel stays at the left, no bottom bar shows, and the activity page shows its compact layout
