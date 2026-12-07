## ADDED Requirements

### Requirement: Organization updates among reports
A trail report MAY name an organization club (`club`). It SHALL be accepted under the same rules as any report, and SHALL be attributed "from <club> (club)" only while its author holds owner, admin or `steward` in that club, else as the author's own. It SHALL count as one rider's report. A steward's tags SHALL lead the conditions summary for 14 days, marked as the steward's (`segments/trail-updates`).

#### Scenario: Steward tags lead
- **WHEN** the steward posted Muddy yesterday and two riders said Dry today
- **THEN** the summary leads with Muddy, per Draper Trail Alliance, and lists Dry · 2
