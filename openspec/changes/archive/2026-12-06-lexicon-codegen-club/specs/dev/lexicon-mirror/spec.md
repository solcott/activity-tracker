# Spec Delta

## ADDED Requirements

### Requirement: Helpers Swift reads stay reachable from Swift
When a type is generated, a helper that the iOS app read as a member of its hand-written counterpart SHALL stay callable from Swift, through a declaration that Swift export carries. The Kotlin call sites SHALL keep reading it as before, as an extension. The generated output SHALL NOT be edited to add the member.

#### Scenario: A derived property the iOS app reads
- **WHEN** a hand-written view type with a computed property that a SwiftUI view reads (`ClubEventView.cancelled`) is replaced by a generated type
- **THEN** Kotlin callers read the property as an extension, the SwiftUI view reads the same value through an exported contract function, and the iOS build's stub check passes

#### Scenario: A helper only Kotlin reads
- **WHEN** a helper on a generated type has no Swift reader
- **THEN** it becomes an extension in the hand-written file beside the type, and nothing is added for Swift
