# Spec Delta

## ADDED Requirements

### Requirement: A text field's cursor reaches its presenter
A screen's text field state SHALL let its presenter read where the cursor is and replace a part of the text, leaving the cursor after it, on every platform. On iOS a native field SHALL report its cursor as the athlete moves it, and SHALL take the place a presenter puts it, counted so that emoji and accented letters are never split.

#### Scenario: The athlete moves the cursor
- **WHEN** an athlete taps in the middle of a Swift field's text
- **THEN** the presenter reads the cursor there

#### Scenario: The presenter replaces a part
- **WHEN** a presenter replaces "@bo" in "Hey @bo, nice" with "@bob.test"
- **THEN** the Swift field reads "Hey @bob.test, nice" with the cursor right after `@bob.test`

#### Scenario: Emoji before the cursor
- **WHEN** the text before the cursor holds "🚵🏽‍♀️"
- **THEN** the presenter and the field agree on the cursor's place, and an edit there leaves the emoji whole
